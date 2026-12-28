// breaker.go — disjoncteur de la délégation Go → worker Rust
// (SECT-RUST-WORKER-RESILIENCE-1, tâche 3).
//
// Objet : quand le worker Rust ne vidange plus la file (processus arrêté,
// VM suspendue, backlog qui ne recule plus), Go doit basculer SEUL sur son
// chemin de repli — sans attendre un humain — puis rétablir la délégation
// dès le retour du worker. Machine à états gobreaker (github.com/sony/
// gobreaker, aucune implémentation maison) : fermé / ouvert / semi-ouvert.
//
// Signal de panne : SONDAGE DE LA FILE (aucun heartbeat Rust, aucun
// schéma neuf). Avant chaque enfilement, une requête indexée vérifie
// qu'aucun job des types traités par Rust n'est « en attente anormale » :
// pending dont runAfter est passé depuis > StallAfter, ou processing
// démarré depuis > StallAfter. Un worker vivant n'en laisse JAMAIS (poll
// ≤ 15 min, job_timeout 300 s, reaper 20 min). Sonde en échec = échec de
// la délégation : l'INSERT n'a PAS lieu (rien ne s'empile sur une file
// morte) et l'appelant prend immédiatement son repli.
//
// Déclenchement (ReadyToTrip — deux règles configurables) :
//   - N échecs consécutifs (défaut 5) : les comptes gobreaker ne sont pas
//     purgés (Interval 0) pour traverser des appels espacés de 5-15 min ;
//   - plus de P % d'échecs sur une fenêtre courte W (défaut 60 s), à partir
//     de N requêtes dans la fenêtre — tenue localement (gobreaker n'a pas
//     de ratio) par un tampon borné d'horodatages.
//
// Ouvert : plus aucune sonde ni INSERT pendant OpenTimeout (ErrCircuitOpen
// → repli). Semi-ouvert : la prochaine délégation est LA sonde — un appel
// réussi referme (comptes purgés), un échec rouvre. Pas de boucle de fond :
// la sonde est portée par les appels de délégation eux-mêmes (tick
// similarity 5-15 min + uploads) pour ne pas empêcher Neon de suspendre
// (ADR-0013 §11.4). Résultat de sonde mis en cache ProbeTTL (15 s) : une
// rafale d'uploads ne coûte qu'UNE requête.
//
// Aucun changement de chemin : USE_RUST_WORKER=false → aucune délégation,
// ce fichier ne fait rien ; l'appelant traite ErrCircuitOpen comme n'importe
// quel échec d'enfilement (repli déjà en place côté document ; la file
// suffit pour la similarité, cf. en-tête de jobs.go).
package jobs

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"sync"
	"sync/atomic"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/sony/gobreaker"

	"github.com/udevrard7/sect/backend/internal/db"
)

// RustHandledTypes — types de jobs claimés par le worker Rust (miroir
// exact de RUST_HANDLED_TYPES, worker-rs/src/main.rs — à tenir en phase).
var RustHandledTypes = []string{"similarity.epreuve", "document.extract", "rust.echo"}

// DelegationOptions — réglages du disjoncteur (tous surchargeables par
// variables d'environnement, cf. config.Config). Les zéros prennent les
// défauts withDefaults.
type DelegationOptions struct {
	ConsecutiveFailures uint32        // RUST_BREAKER_CONSECUTIVE_FAILURES (5)
	WindowFailPct       float64       // RUST_BREAKER_WINDOW_FAIL_PCT (50)
	Window              time.Duration // RUST_BREAKER_WINDOW (60 s) — fenêtre « courte » du ratio
	OpenTimeout         time.Duration // RUST_BREAKER_OPEN_TIMEOUT (2 min) — ouvert → semi-ouvert
	StallAfter          time.Duration // RUST_WORKER_STALL (30 min) — âge max d'un job Rust non drainé
	ProbeTTL            time.Duration // RUST_PROBE_TTL (15 s) — cache du résultat de sonde
}

// withDefaults — complète les zéros (et borne le ratio à ]0, 100]).
func (o DelegationOptions) withDefaults() DelegationOptions {
	if o.ConsecutiveFailures == 0 {
		o.ConsecutiveFailures = 5
	}
	if o.WindowFailPct <= 0 || o.WindowFailPct > 100 {
		o.WindowFailPct = 50
	}
	if o.Window <= 0 {
		o.Window = 60 * time.Second
	}
	if o.OpenTimeout <= 0 {
		o.OpenTimeout = 2 * time.Minute
	}
	if o.StallAfter <= 0 {
		o.StallAfter = 30 * time.Minute
	}
	if o.ProbeTTL <= 0 {
		o.ProbeTTL = 15 * time.Second
	}
	return o
}

// ErrCircuitOpen — le disjoncteur est ouvert : la délégation est suspendue
// jusqu'au retour du worker. À distinguer d'un échec ponctuel d'enfilement
// (repli immédiat, la délégation continue). errors.Is partout.
var ErrCircuitOpen = errors.New("jobs: disjoncteur de délégation ouvert — worker Rust indisponible")

// ErrWorkerStalled — la sonde a trouvé des jobs Rust que le worker aurait
// dû prendre depuis longtemps (il ne vidange plus la file).
var ErrWorkerStalled = errors.New("worker Rust ne vidange plus la file")

// IsUnavailable — l'erreur signifie-t-elle « worker indisponible » (sonde
// en échec OU disjoncteur ouvert) ? C'est un signal de fond, pas un bug
// d'un job : l'appelant consigne une seule fois et passe son chemin.
func IsUnavailable(err error) bool {
	return errors.Is(err, ErrCircuitOpen) || errors.Is(err, ErrWorkerStalled)
}

// DelegationState — état lisible du disjoncteur (exposé dans monitoring).
type DelegationState string

const (
	DelegationClosed   DelegationState = "closed"
	DelegationOpen     DelegationState = "open"
	DelegationHalfOpen DelegationState = "half-open"
)

// DelegationSnapshot — état du disjoncteur pour /monitoring (sérialisé
// tel quel dans /overview : "rustDelegation") : état, comptes depuis la
// dernière fermeture (ou le démarrage) et seuils EFFECTIVEMENT appliqués —
// l'exploitant voit en un regard la décision de production sans relire
// sect.env.
type DelegationSnapshot struct {
	State               DelegationState `json:"state"`
	Requests            uint32          `json:"requests"`
	Successes           uint32          `json:"successes"`
	Failures            uint32          `json:"failures"`
	ConsecutiveFailures uint32          `json:"consecutiveFailures"`

	ConsecutiveFailuresToOpen uint32  `json:"consecutiveFailuresToOpen"`
	WindowFailPct             float64 `json:"windowFailPct"`
	Window                    string  `json:"window"`
	OpenTimeout               string  `json:"openTimeout"`
	StallAfter                string  `json:"stallAfter"`
	ProbeTTL                  string  `json:"probeTTL"`
}

// DelegationSource — « source » des MonitoringEvent du disjoncteur (vue
// Événements de /monitoring ; résolue automatiquement à la fermeture).
const DelegationSource = "rust-delegation"

// StateObserver — reçoit les transitions du disjoncteur : WARNING à
// l'ouverture (l'exploitant voit la panne dans l'historique des événements,
// avec son horodatage), INFO à la fermeture, puis résolution AUTOMATIQUE des
// événements ACTIF de la même source (un signal revenu à la normale ne doit
// pas rester « actif » à vie dans warnings_actifs). Branché sur
// monitoring.Recorder dans main.go — jobs ne dépend pas de monitoring
// (cycle d'imports). Nil = logs seuls.
type StateObserver interface {
	RecordWarning(eventType, message, source string)
	RecordInfo(eventType, message, source string)
	ResolveSource(source, resoluPar string) error
}

// Delegation — le disjoncteur autour des appels qui délèguent au worker Rust.
type Delegation struct {
	cb       *gobreaker.CircuitBreaker
	obs      StateObserver
	opts     DelegationOptions
	probe    func(ctx context.Context) error // nil = pas de sonde (tests, dev sans base)
	probeMu  sync.Mutex                      // single-flight + cache du résultat de sonde
	probeAt  time.Time
	probeErr error

	mu     sync.Mutex // garde window
	window []outcome  // résultats horodatés de la fenêtre courte (borné)
}

// outcome — un résultat de délégation, horodaté pour la fenêtre du ratio.
type outcome struct {
	at   time.Time
	fail bool
}

// windowCap — borne mémoire du tampon du ratio (une rafale d'uploads ne
// dépasse pas quelques dizaines d'appels par minute).
const windowCap = 256

// NewDelegation — construit le disjoncteur. probe nil → pas de sonde.
// Exporté pour les tests de panne (mock de worker indisponible).
func NewDelegation(opts DelegationOptions, probe func(ctx context.Context) error) *Delegation {
	opts = opts.withDefaults()
	d := &Delegation{opts: opts, probe: probe}
	d.cb = gobreaker.NewCircuitBreaker(gobreaker.Settings{
		Name: "rust-delegation",
		// Semi-ouvert : UNE sonde — celle qui décide refermer ou rouvrir.
		MaxRequests: 1,
		// Interval 0 : comptes jamais purgés — « N échecs consécutifs » doit
		// traverser des appels espacés de 5-15 min (ticks adaptatifs), une
		// fenêtre gobreaker les remettrait à zéro avant d'atteindre N.
		Interval: 0,
		// Ouvert → semi-ouvert après OpenTimeout : la délégation se rend
		// toute seule quand le worker est revenu.
		Timeout:       opts.OpenTimeout,
		ReadyToTrip:   d.readyToTrip,
		OnStateChange: d.onStateChange,
	})
	return d
}

// WithObserver — pose l'observateur des transitions (nil-safe).
func (d *Delegation) WithObserver(o StateObserver) *Delegation {
	d.obs = o
	return d
}

// readyToTrip — déclenche l'ouverture : N échecs consécutifs OU plus de
// P % d'échecs sur la fenêtre courte (à partir de N requêtes dans la
// fenêtre — pas de déclenchement sur 1 ou 2 appels).
// Appelé par gobreaker sous son verrou, APRÈS un échec (état fermé).
func (d *Delegation) readyToTrip(counts gobreaker.Counts) bool {
	if counts.ConsecutiveFailures >= d.opts.ConsecutiveFailures {
		return true
	}
	d.mu.Lock()
	defer d.mu.Unlock()
	cutoff := time.Now().Add(-d.opts.Window)
	var req, fail uint32
	for _, o := range d.window {
		if o.at.After(cutoff) {
			req++
			if o.fail {
				fail++
			}
		}
	}
	if req < windowMinRequests {
		return false
	}
	return float64(fail)*100 > d.opts.WindowFailPct*float64(req)
}

// windowMinRequests — plancher de requêtes dans la fenêtre avant d'appliquer
// la règle du ratio : jamais d'ouverture sur 1-2 appels (100 % de 2).
// Constante de sécurité, volontairement non couplée au seuil consécutif
// (un exploitant qui relâcherait ce seuil ne doit pas rendre le ratio
// nerveux) — ni configurable : le seuil « de départ » est le même 5.
const windowMinRequests = 5

// onStateChange — journalisation + événements de monitoring. Appelé sous
// le verrou gobreaker : AUCUNE requête SQL ici — l'ouverture ne fait que
// déposer dans la file async du Recorder, la résolution part dans une
// goroutine. Aucune métrique écrite : l'état se LIT dans monitoring
// (DelegationSnapshot, rust_breaker_open).
func (d *Delegation) onStateChange(name string, from, to gobreaker.State) {
	switch to {
	case gobreaker.StateOpen:
		slog.Warn("SECT-RUST-WORKER-RESILIENCE-1 : disjoncteur de délégation OUVERT — Go sur ses chemins de repli",
			"breaker", name, "from", from.String(), "stallAfter", d.opts.StallAfter.String(),
			"openTimeout", d.opts.OpenTimeout.String())
		if o := d.obs; o != nil {
			o.RecordWarning("SYSTEM",
				fmt.Sprintf("Disjoncteur de délégation au worker Rust OUVERT — Go bascule sur ses chemins de repli (extraction de texte en Go synchrone ; similarité post-exam : la file attend le retour du worker). Sonde semi-ouverte dans %s.", d.opts.OpenTimeout),
				DelegationSource)
		}
	case gobreaker.StateHalfOpen:
		slog.Info("SECT-RUST-WORKER-RESILIENCE-1 : disjoncteur SEMI-OUVERT — la prochaine délégation sonde le worker",
			"breaker", name)
	case gobreaker.StateClosed:
		slog.Info("SECT-RUST-WORKER-RESILIENCE-1 : disjoncteur refermé — délégation au worker Rust rétablie",
			"breaker", name, "from", from.String())
		// Refermé APRÈS une ouverture : l'événement « ouvert » devient RESOLU
		// (durée de panne lisible dans l'historique des événements).
		if o := d.obs; o != nil && from != gobreaker.StateClosed {
			o.RecordInfo("SYSTEM",
				"Disjoncteur de délégation au worker Rust refermé — délégation rétablie, replis Go abandonnés",
				DelegationSource)
			go func() {
				if err := o.ResolveSource(DelegationSource, "systeme:disjoncteur-rust"); err != nil {
					slog.Error("SECT-RUST-WORKER-RESILIENCE-1 : résolution des événements du disjoncteur échouée", "error", err)
				}
			}()
		}
	}
}

// record — note le résultat dans la fenêtre du ratio (appelé par le
// goroutine de la délégation, jamais sous le verrou gobreaker).
func (d *Delegation) record(fail bool) {
	d.mu.Lock()
	defer d.mu.Unlock()
	now := time.Now()
	cutoff := now.Add(-d.opts.Window)
	kept := d.window[:0]
	for _, o := range d.window {
		if o.at.After(cutoff) {
			kept = append(kept, o)
		}
	}
	if len(kept) >= windowCap {
		kept = kept[len(kept)-windowCap+1:]
	}
	d.window = append(kept, outcome{at: now, fail: fail})
}

// probeCached — sonde avec single-flight + cache ProbeTTL. force ignore le
// cache : la sonde SEMI-OUVERTE doit lire la file maintenant (un worker
// revenu ne peut pas rester « mort » derrière un résultat cache de l'état
// fermé — sinon le disjoncteur ne se refermerait qu'après ProbeTTL). Une
// erreur de contexte (appelant parti) n'est JAMAIS mise en cache : elle ne
// dit rien du worker.
func (d *Delegation) probeCached(ctx context.Context, force bool) error {
	if d.probe == nil {
		return nil
	}
	d.probeMu.Lock()
	defer d.probeMu.Unlock()
	if !force && !d.probeAt.IsZero() && time.Since(d.probeAt) < d.opts.ProbeTTL {
		return d.probeErr
	}
	err := d.probe(ctx)
	d.probeErr = err
	if errors.Is(err, context.Canceled) || errors.Is(err, context.DeadlineExceeded) {
		d.probeAt = time.Time{} // pas de cache d'une erreur de contexte
	} else {
		d.probeAt = time.Now()
	}
	return err
}

// Delegate — exécute fn (l'enfilement réel) sous le disjoncteur. Ordre :
// sonde PUIS fn — worker indisponible → fn n'est pas appelé et l'appel
// compte pour un échec ; disjoncteur ouvert → ErrCircuitOpen sans aucune
// requête. Les autres erreurs sont celles de la sonde ou de fn.
func (d *Delegation) Delegate(ctx context.Context, fn func() error) error {
	if err := ctx.Err(); err != nil {
		return err // appelant parti : ni sonde, ni comptage
	}
	// Semi-ouvert (State fait aussi passer ouvert → semi-ouvert à échéance
	// du Timeout, comme le ferait Execute) : la sonde est LA décision —
	// elle ignore le cache de l'état fermé.
	uncached := d.cb.State() == gobreaker.StateHalfOpen
	_, err := d.cb.Execute(func() (any, error) {
		err := d.probeCached(ctx, uncached)
		if err == nil {
			err = fn()
		}
		d.record(err != nil)
		return nil, err
	})
	if errors.Is(err, gobreaker.ErrOpenState) || errors.Is(err, gobreaker.ErrTooManyRequests) {
		return ErrCircuitOpen
	}
	return err
}

// Snapshot — état du disjoncteur (métriques monitoring). Nil-safe.
func (d *Delegation) Snapshot() DelegationSnapshot {
	if d == nil {
		return DelegationSnapshot{State: DelegationClosed}
	}
	counts := d.cb.Counts()
	state := DelegationState(d.cb.State().String())
	return DelegationSnapshot{
		State:               state,
		Requests:            counts.Requests,
		Successes:           counts.TotalSuccesses,
		Failures:            counts.TotalFailures,
		ConsecutiveFailures: counts.ConsecutiveFailures,

		ConsecutiveFailuresToOpen: d.opts.ConsecutiveFailures,
		WindowFailPct:             d.opts.WindowFailPct,
		Window:                    d.opts.Window.String(),
		OpenTimeout:               d.opts.OpenTimeout.String(),
		StallAfter:                d.opts.StallAfter.String(),
		ProbeTTL:                  d.opts.ProbeTTL.String(),
	}
}

// CountStalled — nombre de jobs Rust « en attente anormale » : pending dont
// runAfter est passé de plus de stall, ou processing démarré depuis plus
// de stall (claims system — la policy jobs_all_system est system-only).
func CountStalled(ctx context.Context, pool db.TxBeginner, stall time.Duration) (int, error) {
	var n int
	err := db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, `
                        SELECT COUNT(*) FROM "jobs"
                        WHERE "type" = ANY($1::text[])
                          AND (
                                ("status" = 'pending'
                                 AND "runAfter" <= CURRENT_TIMESTAMP - ($2::INT * INTERVAL '1 second'))
                             OR ("status" = 'processing'
                                 AND "startedAt" <= CURRENT_TIMESTAMP - ($2::INT * INTERVAL '1 second'))
                          )
                `, RustHandledTypes, int(stall.Seconds())).Scan(&n)
	})
	return n, err
}

// StallProbe — sonde par défaut : la file des types Rust montre-t-elle un
// job que le worker aurait dû prendre depuis longtemps ? pool nil → pas de
// sonde (jamais un échec inventé faute de base).
func StallProbe(pool *pgxpool.Pool, stall time.Duration) func(ctx context.Context) error {
	if pool == nil {
		return nil
	}
	return stallProbe(pool, stall)
}

// stallProbe — la sonde sur toute source de transactions (le pool réel ou
// un mock de test).
func stallProbe(pool db.TxBeginner, stall time.Duration) func(ctx context.Context) error {
	return func(ctx context.Context) error {
		n, err := CountStalled(ctx, pool, stall)
		if err != nil {
			return fmt.Errorf("sonde worker Rust : %w", err)
		}
		if n > 0 {
			return fmt.Errorf("%w : %d job(s) non drainé(s) depuis plus de %s", ErrWorkerStalled, n, stall)
		}
		return nil
	}
}

// ─── Instance process-wide (posée au démarrage par main.go) ───

var defaultDelegation atomic.Pointer[Delegation]

// ConfigureDelegation — pose le disjoncteur du process (pool + seuils de
// config, observateur nil-safe). À appeler une fois au démarrage. Les
// seuils EFFECTIFS sont journalisés à cette occasion : les defaults
// prennent le relais des variables absentes, l'exploitant lit la décision
// de production réelle dans le journal du service sans relire sect.env.
func ConfigureDelegation(pool *pgxpool.Pool, opts DelegationOptions, observer StateObserver) {
	opts = opts.withDefaults()
	slog.Info("SECT-RUST-WORKER-RESILIENCE-1 : disjoncteur de délégation au worker Rust configuré",
		"echecsConsecutifs", opts.ConsecutiveFailures,
		"fenetreRatio", fmt.Sprintf("%s / > %.0f %% à partir de %d requêtes", opts.Window, opts.WindowFailPct, windowMinRequests),
		"ouvertVersSemiOuvert", opts.OpenTimeout.String(),
		"stalenessSonde", opts.StallAfter.String(),
		"cacheSonde", opts.ProbeTTL.String())
	defaultDelegation.Store(NewDelegation(opts, StallProbe(pool, opts.StallAfter)).WithObserver(observer))
}

// delegation — disjoncteur du process ; nil tant que non configuré (tests,
// outil sans démarrage complet) → delegate passera fn tel quel.
func delegation() *Delegation { return defaultDelegation.Load() }

// delegate — enfilement sous le disjoncteur du process. Non configuré =
// passe-plat exact d'avant (aucun échec inventé).
func delegate(ctx context.Context, fn func() error) error {
	d := delegation()
	if d == nil {
		return fn()
	}
	return d.Delegate(ctx, fn)
}

// CanDelegate — la délégation est-elle possible MAINTENANT (sans compter
// pour un succès/échec) : disjoncteur non ouvert ET sonde OK. Sert aux
// chemins qui choisissent AVANT d'enfiler (EnsureContenuTexte : extraire en
// Go ou laisser Rust faire). Non configuré → true.
func CanDelegate(ctx context.Context) bool {
	d := delegation()
	if d == nil {
		return true
	}
	return d.canDelegate(ctx)
}

// canDelegate — CanDelegate sur CE disjoncteur : ouvert → non (sans sonde) ;
// semi-ouvert → sonde fraîche (ignore le cache) ; fermé → sonde cachée.
func (d *Delegation) canDelegate(ctx context.Context) bool {
	switch d.cb.State() {
	case gobreaker.StateOpen:
		return false
	case gobreaker.StateHalfOpen:
		return d.probeCached(ctx, true) == nil
	}
	return d.probeCached(ctx, false) == nil
}

// DelegationStatus — état du disjoncteur pour le monitoring (non configuré
// = fermé, jamais configuré : la délégation n'a pas de disjoncteur).
func DelegationStatus() DelegationSnapshot {
	return delegation().Snapshot()
}

// StalledJobs — jobs Rust en attente anormale pour la métrique
// monitoring ; ok=false si la base ne répond pas (jamais un 0 silencieux).
// Non configuré : par défaut StallAfter 30 min.
func StalledJobs(ctx context.Context, pool *pgxpool.Pool) (int, bool) {
	stall := DelegationOptions{}.withDefaults().StallAfter
	if d := delegation(); d != nil {
		stall = d.opts.StallAfter
	}
	n, err := CountStalled(ctx, pool, stall)
	return n, err == nil
}
