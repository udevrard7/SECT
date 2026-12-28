package jobs

// Tests SQL sans base réelle (SECT-RUST-WORKER-RESILIENCE-1, point « pas de
// mock pgx »). pgxmock (dernière version v4.9.0) ne compile pas avec pgx
// v5.13 (dérive d'interfaces : Rows.TypeMap, BatchResults.Tx) — on teste
// donc sur la couture db.TxBeginner avec un DOUBLE MINIMAL écrit ici : une
// fausse transaction pgx qui VÉRIFIE, dans l'ordre, chaque requête exécutée
// (fragment du SQL, arguments), le résultat simulé (lignes, lignes touchées,
// erreur) et commit/rollback. Même valeur que pgxmock : le SQL RÉELLEMENT
// envoyé — pas une reconstruction du test. Les chemins purs restent couverts
// par jobs_test.go et breaker_test.go.

import (
	"context"
	"errors"
	"reflect"
	"strings"
	"sync"
	"testing"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/sony/gobreaker"
)

// ─── Double minimal : pool → transaction scriptée ───

// op — une opération ATTENDUE (consommée dans l'ordre) : exec (résultat :
// lignes touchées ou erreur), queryRow (lignes scannables ou erreur),
// commit, rollback. contient : fragment obligatoire du SQL exécuté.
// args : attendus positionnels — valeur exacte, ou prédicat func(any) bool.
type op struct {
	kind     string
	contient string
	args     []any
	tag      pgconn.CommandTag
	lignes   [][]any // queryRow : 0 ligne = ErrNoRows, sinon 1 ligne
	err      error
}

// fauxTx — implémente pgx.Tx (les méthodes non utilisées par le paquet
// paniquent : un jour où un chemin les emprunterait, le test le dit).
type fauxTx struct {
	t   *testing.T
	ops *[]op
}

// fauxPool — implémente db.TxBeginner.
type fauxPool struct {
	t   *testing.T
	ops []op
}

func nouveauFaux(t *testing.T, ops ...op) *fauxPool {
	p := &fauxPool{t: t, ops: ops}
	t.Cleanup(func() {
		if n := len(p.ops); n > 0 {
			t.Errorf("%d opération(s) ATTENDUE(s) jamais exécutée(s) — la première attendait %q", n, p.ops[0].contient)
		}
	})
	return p
}

func (p *fauxPool) BeginTx(_ context.Context, _ pgx.TxOptions) (pgx.Tx, error) {
	return &fauxTx{t: p.t, ops: &p.ops}, nil
}

// prochain — consomme l'opération attendue et vérifie le SQL.
func (x *fauxTx) prochain(kind, sql string, args []any) *op {
	head := *x.ops
	if len(head) == 0 {
		x.t.Fatalf("%s inattendu (aucune opération restante) : %s", kind, condense(sql))
	}
	o := head[0]
	*x.ops = head[1:]
	if o.kind != kind {
		x.t.Fatalf("opération %s attendue, %s exécuté : %s", o.kind, kind, condense(sql))
	}
	// Comparaison insensible aux blancs (le SQL est un raw string indenté).
	if !strings.Contains(condense(sql), condense(o.contient)) {
		x.t.Fatalf("SQL %s : %q absent de %s", kind, condense(o.contient), condense(sql))
	}
	x.verifierArgs(o, args)
	return &o
}

func (x *fauxTx) verifierArgs(o op, args []any) {
	if len(args) != len(o.args) {
		x.t.Fatalf("%s : %d argument(s) (%v), attendu %d (%v)", o.kind, len(args), args, len(o.args), o.args)
	}
	for i, want := range o.args {
		if pred, ok := want.(func(any) bool); ok {
			if !pred(args[i]) {
				x.t.Fatalf("argument %d = %v, prédicat non satisfait", i, args[i])
			}
			continue
		}
		if !reflect.DeepEqual(args[i], want) {
			x.t.Fatalf("argument %d = %v (%T), attendu %v (%T)", i, args[i], args[i], want, want)
		}
	}
}

func condense(sql string) string {
	return strings.Join(strings.Fields(sql), " ")
}

func (x *fauxTx) Exec(_ context.Context, sql string, args ...any) (pgconn.CommandTag, error) {
	o := x.prochain("exec", sql, args)
	if o.err != nil {
		return pgconn.CommandTag{}, o.err
	}
	return o.tag, nil
}

func (x *fauxTx) QueryRow(_ context.Context, sql string, args ...any) pgx.Row {
	o := x.prochain("queryRow", sql, args)
	return &fausseRow{t: x.t, o: o}
}

func (x *fauxTx) Commit(context.Context) error {
	x.prochain("commit", "", nil)
	return nil
}

func (x *fauxTx) Rollback(context.Context) error {
	if len(*x.ops) == 0 {
		return nil // rollback différé de WithTx après un commit : no-op
	}
	if (*x.ops)[0].kind == "rollback" {
		x.prochain("rollback", "", nil)
	}
	return nil
}

func (x *fauxTx) nonImplantee(nom string) {
	x.t.Fatalf("fausseTx.%s : chemin non prévu par ces tests", nom)
}

func (x *fauxTx) Begin(context.Context) (pgx.Tx, error) { x.nonImplantee("Begin"); return nil, nil }
func (x *fauxTx) Query(context.Context, string, ...any) (pgx.Rows, error) {
	x.nonImplantee("Query")
	return nil, nil
}
func (x *fauxTx) CopyFrom(context.Context, pgx.Identifier, []string, pgx.CopyFromSource) (int64, error) {
	x.nonImplantee("CopyFrom")
	return 0, nil
}
func (x *fauxTx) SendBatch(context.Context, *pgx.Batch) pgx.BatchResults {
	x.nonImplantee("SendBatch")
	return nil
}
func (x *fauxTx) LargeObjects() pgx.LargeObjects {
	x.nonImplantee("LargeObjects")
	return pgx.LargeObjects{}
}
func (x *fauxTx) Prepare(context.Context, string, string) (*pgconn.StatementDescription, error) {
	x.nonImplantee("Prepare")
	return nil, nil
}
func (x *fauxTx) Conn() *pgx.Conn { x.nonImplantee("Conn"); return nil }

// fausseRow — Scan affecte la ligne scriptée dans les destinations
// (pointeurs nuls → pointeur vers nil pour les NULL ; types nommés acceptés
// par genre reflect — ex. JobStatus).
type fausseRow struct {
	t *testing.T
	o *op
}

func (r *fausseRow) Scan(dest ...any) error {
	if r.o.err != nil {
		return r.o.err
	}
	if len(r.o.lignes) == 0 {
		return pgx.ErrNoRows
	}
	valeurs := r.o.lignes[0]
	if len(valeurs) != len(dest) {
		r.t.Fatalf("Scan : %d valeurs pour %d destinations", len(valeurs), len(dest))
	}
	for i, v := range valeurs {
		if err := affecter(dest[i], v); err != nil {
			r.t.Fatalf("Scan colonne %d (%v → %T) : %v", i, v, dest[i], err)
		}
	}
	return nil
}

func affecter(dest, v any) error {
	rv := reflect.ValueOf(dest)
	if rv.Kind() != reflect.Pointer {
		return errors.New("destination non pointeur")
	}
	cible := rv.Elem()
	if v == nil {
		if cible.Kind() != reflect.Pointer {
			return errors.New("NULL dans une destination non pointeur")
		}
		cible.Set(reflect.Zero(cible.Type()))
		return nil
	}
	// Destination **T (ex. *time.Time, *string) → allouer puis remplir.
	if cible.Kind() == reflect.Pointer {
		if cible.IsNil() {
			cible.Set(reflect.New(cible.Type().Elem()))
		}
		cible = cible.Elem()
	}
	vv := reflect.ValueOf(v)
	if !vv.Type().AssignableTo(cible.Type()) {
		if vv.Type().ConvertibleTo(cible.Type()) && cible.Kind() != reflect.Struct {
			cible.Set(vv.Convert(cible.Type()))
			return nil
		}
		return errors.New("type " + vv.Type().String() + " non affectable à " + cible.Type().String())
	}
	cible.Set(vv)
	return nil
}

// ─── Helpers d'attentes ───

// systeme — tout chemin du paquet pose d'abord les claims RLS.
func systeme() op {
	return op{kind: "exec", contient: "SELECT set_config", tag: pgconn.NewCommandTag("SELECT 1")}
}

func commit() op   { return op{kind: "commit"} }
func rollback() op { return op{kind: "rollback"} }

// contient — prédicat d'argument texte (le payload RÉELLEMENT envoyé).
func contient(fragment string) func(any) bool {
	return func(v any) bool {
		s, ok := v.(string)
		return ok && strings.Contains(s, fragment)
	}
}

// exact — pas de prédicat (comparaison stricte par reflect.DeepEqual).
func nimporte() func(any) bool { return func(any) bool { return true } }

func ligneJob(id, typ, status string, attempts, max int, lastErr any, cree time.Time, debute, fin any) []any {
	return []any{id, typ, status, attempts, max, lastErr, cree, debute, fin}
}

// ─── Les tests ───

// TestLookupJobLitLeStatutConfirmeEnBase — la tâche déléguée n'est terminée
// qu'après LECTURE du statut en base : 'done' + horodatages + tentative.
func TestLookupJobLitLeStatutConfirmeEnBase(t *testing.T) {
	fin := time.Date(2026, 12, 28, 1, 0, 0, 0, time.UTC)
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"job-42"}, lignes: [][]any{
			ligneJob("job-42", "document.extract", "done", 1, 3, nil, fin, fin, fin)}},
		commit())

	rec, err := LookupJob(context.Background(), pool, "job-42")
	if err != nil {
		t.Fatalf("LookupJob : %v", err)
	}
	if rec.ID != "job-42" || rec.Type != "document.extract" || rec.Status != JobDone {
		t.Fatalf("enregistrement altéré : %+v", rec)
	}
	if rec.Attempts != 1 || rec.MaxAttempts != 3 || rec.LastError != nil {
		t.Errorf("attempts/maxAttempts/lastError : %+v", rec)
	}
	if rec.FinishedAt == nil || !rec.FinishedAt.Equal(fin) {
		t.Errorf("finishedAt non relu : %v", rec.FinishedAt)
	}
}

// TestLookupJobInconnuRendErrJobNotFound — identifiant inconnu : erreur
// explicite (jamais un « pending » inventé), transaction annulée.
func TestLookupJobInconnuRendErrJobNotFound(t *testing.T) {
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"absent"}, lignes: nil},
		rollback())

	_, err := LookupJob(context.Background(), pool, "absent")
	if !errors.Is(err, ErrJobNotFound) {
		t.Fatalf("erreur = %v, attendu ErrJobNotFound", err)
	}
}

// TestConfirmOutcomeNecritJamaisDeuxFois — la GARDE SQL (statut non
// terminal) fait l'idempotence : première réception → 1 ligne touchée →
// applied=true ; statut reçu une seconde fois → 0 ligne → applied=false,
// pas de second finishedAt, pas de double comptage.
func TestConfirmOutcomeNecritJamaisDeuxFois(t *testing.T) {
	ctx := context.Background()
	pool := nouveauFaux(t,
		// 1re réception : job 'processing' → l'UPDATE s'applique.
		systeme(),
		op{kind: "exec", contient: "UPDATE", args: []any{"job-7", "done", ""}, tag: pgconn.NewCommandTag("UPDATE 1")},
		commit(),
		// 2e réception : job déjà 'done' → la garde filtre → 0 ligne.
		systeme(),
		op{kind: "exec", contient: "UPDATE", args: []any{"job-7", "done", ""}, tag: pgconn.NewCommandTag("UPDATE 0")},
		commit(),
		// 'failed' porte son diagnostic (dernier argument non vide).
		systeme(),
		op{kind: "exec", contient: "UPDATE", args: []any{"job-8", "failed", "épreuve sans questions"}, tag: pgconn.NewCommandTag("UPDATE 1")},
		commit())

	if applied, err := ConfirmOutcome(ctx, pool, "job-7", JobDone, ""); err != nil || !applied {
		t.Fatalf("1re réception : applied=%v err=%v, attendu true/nil", applied, err)
	}
	if applied, err := ConfirmOutcome(ctx, pool, "job-7", JobDone, ""); err != nil || applied {
		t.Fatalf("2e réception : applied=%v err=%v, attendu false/nil (ignorée, pas de double comptage)", applied, err)
	}
	if applied, err := ConfirmOutcome(ctx, pool, "job-8", JobFailed, "épreuve sans questions"); err != nil || !applied {
		t.Fatalf("failed : applied=%v err=%v, attendu true/nil", applied, err)
	}
}

// TestConfirmOutcomeRequeteGardeeContreDoubleComptage — le TEXTE même de
// l'UPDATE porte la garde : un futur refactor qui l'oublierait rouvrirait
// le double comptage sans que le test précédent (qui simule la base) le voie.
func TestConfirmOutcomeRequeteGardeeContreDoubleComptage(t *testing.T) {
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "exec", contient: `WHERE "id" = $1 AND "status" NOT IN ('done', 'failed')`, args: []any{"j", "done", ""}, tag: pgconn.NewCommandTag("UPDATE 1")},
		commit())
	if _, err := ConfirmOutcome(context.Background(), pool, "j", JobDone, ""); err != nil {
		t.Fatalf("Update attendu avec garde : %v", err)
	}
}

// TestAwaitOutcomeNeRendLaMainQuAuStatutTerminal — deux lectures :
// 'processing' → on attend ; 'done' → on rend l'enregistrement confirmé.
func TestAwaitOutcomeNeRendLaMainQuAuStatutTerminal(t *testing.T) {
	maintenant := time.Now()
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"job-3"},
			lignes: [][]any{ligneJob("job-3", "similarity.epreuve", "processing", 1, 3, nil, maintenant, maintenant, nil)}},
		commit(),
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"job-3"},
			lignes: [][]any{ligneJob("job-3", "similarity.epreuve", "done", 1, 3, nil, maintenant, maintenant, maintenant)}},
		commit())

	rec, err := AwaitOutcome(context.Background(), pool, "job-3", time.Millisecond)
	if err != nil {
		t.Fatalf("AwaitOutcome : %v", err)
	}
	if rec.Status != JobDone {
		t.Fatalf("statut rendu = %q, attendu done (un 'processing' ne conclut rien)", rec.Status)
	}
}

// TestAwaitOutcomeRendLaMainSurEchecDeLecture — base muette en cours de
// sonde : erreur rendue — jamais un statut inventé, jamais d'attente infinie.
func TestAwaitOutcomeRendLaMainSurEchecDeLecture(t *testing.T) {
	maintenant := time.Now()
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"job-4"},
			lignes: [][]any{ligneJob("job-4", "similarity.epreuve", "pending", 0, 3, nil, maintenant, nil, nil)}},
		commit(),
		systeme(),
		op{kind: "queryRow", contient: `FROM "jobs"`, args: []any{"job-4"}, err: errors.New("connexion fermée")},
		rollback())

	_, err := AwaitOutcome(context.Background(), pool, "job-4", time.Millisecond)
	if err == nil {
		t.Fatal("base muette : attendu une erreur, pas un statut inventé")
	}
}

// TestCountStalledNeCibleQueLesTypesRust — la sonde regarde UNIQUEMENT les
// types traités par le worker Rust (jamais correction.grade ni
// document.analyze, consommés par Go), avec le délai de staleness demandé.
func TestCountStalledNeCibleQueLesTypesRust(t *testing.T) {
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `"type" = ANY($1::text[]) AND ( ("status" = 'pending' AND "runAfter"`, args: []any{RustHandledTypes, 1800},
			lignes: [][]any{{int64(2)}}},
		commit())

	n, err := CountStalled(context.Background(), pool, 30*time.Minute)
	if err != nil || n != 2 {
		t.Fatalf("CountStalled = %d, %v ; attendu 2, nil", n, err)
	}
}

// TestStallProbeRendFauxNegatifQuandBaseMuette — base indisponible : la
// sonde rend l'erreur (la délégation compte pour un échec), JAMAIS un
// « 0 en attente » qui laisserait croire le worker en bonne santé.
func TestStallProbeRendFauxNegatifQuandBaseMuette(t *testing.T) {
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `SELECT COUNT(*)`, args: []any{RustHandledTypes, 60}, err: errors.New("connexion fermée")},
		rollback())

	err := stallProbe(pool, time.Minute)(context.Background())
	if err == nil || errors.Is(err, ErrWorkerStalled) || errors.Is(err, ErrCircuitOpen) || !strings.Contains(err.Error(), "connexion fermée") {
		t.Fatalf("base muette : err = %v, attendu l'erreur de la base enveloppée (pas un compte, pas un 0 silencieux)", err)
	}
}

// TestEnqueueSimilarityInsereLePayloadVersionnePuisDeduploque — premier
// appel : INSERT (avec \"version\":1 et l'épreuve) → inséré ; même épreuve
// pendant la fenêtre : dédoublonné (aucune ligne rendue) → false, nil.
func TestEnqueueSimilarityInsereLePayloadVersionnePuisDeduploque(t *testing.T) {
	ctx := context.Background()
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `INSERT INTO "jobs"`, args: []any{nimporte(), contient(`"version":1,"epreuveId":"ep-9"`), "ep-9"},
			lignes: [][]any{{"job-1"}}},
		commit(),
		systeme(),
		op{kind: "queryRow", contient: `"status" <> 'done' AND "createdAt" > CURRENT_TIMESTAMP - INTERVAL '24 hours'`, args: []any{nimporte(), nimporte(), "ep-9"},
			lignes: nil},
		commit())

	if inserted, err := EnqueueSimilarityEpreuve(ctx, pool, "ep-9", "etab-1", 0.85); err != nil || !inserted {
		t.Fatalf("1er enqueue : inserted=%v err=%v", inserted, err)
	}
	if inserted, err := EnqueueSimilarityEpreuve(ctx, pool, "ep-9", "etab-1", 0.85); err != nil || inserted {
		t.Fatalf("doublon : inserted=%v err=%v, attendu false/nil", inserted, err)
	}
}

// TestEnqueueDocumentExtractInsereLePayloadVersionneEtDeduploque — même
// contrat pour document.extract : payload versionné, priorité 50,
// dédoublonnage sur pending/processing uniquement.
func TestEnqueueDocumentExtractInsereLePayloadVersionneEtDeduploque(t *testing.T) {
	ctx := context.Background()
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "queryRow", contient: `SELECT $1, 'document.extract', $2::jsonb, 50`, args: []any{nimporte(), contient(`"version":1,"documentId":"doc-1","url":"https://r2/x"`), "doc-1"},
			lignes: [][]any{{"job-2"}}},
		commit(),
		systeme(),
		op{kind: "queryRow", contient: `AND "status" IN ('pending', 'processing')`, args: []any{nimporte(), nimporte(), "doc-1"},
			lignes: nil},
		commit())

	if inserted, err := EnqueueDocumentExtract(ctx, pool, "doc-1", "https://r2/x", "c.pdf", false); err != nil || !inserted {
		t.Fatalf("1er enqueue : inserted=%v err=%v", inserted, err)
	}
	if inserted, err := EnqueueDocumentExtract(ctx, pool, "doc-1", "https://r2/x", "c.pdf", false); err != nil || inserted {
		t.Fatalf("doublon : inserted=%v err=%v, attendu false/nil", inserted, err)
	}
}

// TestEnqueueCorrectionInsereLePayloadVersionne — correction.grade : EXEC
// simple (pas de dédoublonnage, par conception) avec \"version\":1.
func TestEnqueueCorrectionInsereLePayloadVersionne(t *testing.T) {
	pool := nouveauFaux(t,
		systeme(),
		op{kind: "exec", contient: `INSERT INTO "jobs" ("id", "type", "payload")`,
			args: []any{nimporte(), "correction.grade", contient(`"version":1,"reponseId":"rep-1","sessionId":"ses-1","questionId":"q-1","enseignantId":"ens-1"`)},
			tag:  pgconn.NewCommandTag("INSERT 0 1")},
		commit())

	if err := EnqueueCorrection(context.Background(), pool, "rep-1", "ses-1", "q-1", "ens-1"); err != nil {
		t.Fatalf("EnqueueCorrection : %v", err)
	}
}

// TestEnqueueSousDisjoncteurNexecutePasLInsertQuandLeWorkerEstMort —
// chaîne complète : 5 délégations avec sonde en échec → OUVERT sans qu'UNE
// seule insertion n'ait été émise, ErrCircuitOpen ensuite.
func TestEnqueueSousDisjoncteurNexecutePasLInsertQuandLeWorkerEstMort(t *testing.T) {
	ctx := context.Background()
	// Aucun pool factice : la sonde injectée échoue AVANT toute requête —
	// la preuve que rien n'atteint la base est `appels` (l'enfilement).
	d := NewDelegation(DelegationOptions{ConsecutiveFailures: 5, ProbeTTL: time.Nanosecond, OpenTimeout: time.Minute},
		func(context.Context) error { return ErrWorkerStalled })
	appels := 0
	fn := func() error { appels++; return nil }
	for i := 0; i < 5; i++ {
		if err := d.Delegate(ctx, fn); !errors.Is(err, ErrWorkerStalled) {
			t.Fatalf("appel %d : err=%v", i+1, err)
		}
	}
	if d.cb.State() != gobreaker.StateOpen {
		t.Fatal("attendu ouvert après 5 échecs consécutifs")
	}
	if err := d.Delegate(ctx, fn); !errors.Is(err, ErrCircuitOpen) {
		t.Fatalf("ouvert : err=%v", err)
	}
	if appels != 0 {
		t.Fatalf("l'enfilement a été exécuté %d fois alors que la sonde échouait", appels)
	}
}

// ─── Transitions → événements de monitoring (visibilité, résolution) ───

// observateurFactice — note les appels de l'observateur.
type observateurFactice struct {
	mu           sync.Mutex
	warns, infos []string
	resolutions  map[string]string // source → resoluPar
}

func (o *observateurFactice) RecordWarning(_, message, _ string) {
	o.mu.Lock()
	defer o.mu.Unlock()
	o.warns = append(o.warns, message)
}
func (o *observateurFactice) RecordInfo(_, message, _ string) {
	o.mu.Lock()
	defer o.mu.Unlock()
	o.infos = append(o.infos, message)
}
func (o *observateurFactice) ResolveSource(source, par string) error {
	o.mu.Lock()
	defer o.mu.Unlock()
	if o.resolutions == nil {
		o.resolutions = map[string]string{}
	}
	o.resolutions[source] = par
	return nil
}

// état — copie cohérente pour les assertions (la résolution arrive d'une
// goroutine distincte).
func (o *observateurFactice) état() ([]string, []string, map[string]string) {
	o.mu.Lock()
	defer o.mu.Unlock()
	res := map[string]string{}
	for k, v := range o.resolutions {
		res[k] = v
	}
	return append([]string(nil), o.warns...), append([]string(nil), o.infos...), res
}

// TestTransitionsProduisentUnEvenementALouvertureEtLeResolventALaFermeture —
// l'ouverture dépose UN WARNING (source rust-delegation) ; la fermeture
// dépose UN INFO et résout automatiquement les événements ACTIF de cette
// source (un disjoncteur refermé ne pèse plus sur warnings_actifs). Le
// premier passage à « fermé » au démarrage ne produit rien.
func TestTransitionsProduisentUnEvenementALouvertureEtLeResolventALaFermeture(t *testing.T) {
	ctx := context.Background()
	obs := &observateurFactice{}
	vivant := false
	d := NewDelegation(DelegationOptions{ConsecutiveFailures: 2, OpenTimeout: time.Nanosecond, ProbeTTL: time.Nanosecond},
		func(context.Context) error {
			if !vivant {
				return ErrWorkerStalled
			}
			return nil
		}).WithObserver(obs)

	for i := 0; i < 2; i++ {
		_ = d.Delegate(ctx, func() error { return nil })
	}
	warns, infos, res := obs.état()
	if len(warns) != 1 || !strings.Contains(warns[0], "OUVERT") {
		t.Fatalf("ouverture : warnings = %v, attendu 1 message « OUVERT »", warns)
	}
	if len(infos) != 0 || len(res) != 0 {
		t.Fatalf("rien à résoudre à l'ouverture : %v %v", infos, res)
	}

	vivant = true
	if err := d.Delegate(ctx, func() error { return nil }); err != nil {
		t.Fatalf("retour du worker : %v", err)
	}
	if d.cb.State() != gobreaker.StateClosed {
		t.Fatal("attendu refermé")
	}
	// La résolution part dans une goroutine : on la laisse faire.
	deadline := time.Now().Add(2 * time.Second)
	for time.Now().Before(deadline) {
		_, infos, res = obs.état()
		if len(res) > 0 {
			break
		}
		time.Sleep(time.Millisecond)
	}
	if len(infos) != 1 || !strings.Contains(infos[0], "refermé") {
		t.Fatalf("fermeture : infos = %v, attendu 1 message « refermé »", infos)
	}
	if par, ok := res[DelegationSource]; !ok || par == "" {
		t.Fatalf("fermeture : résolution de la source %q attendue, %v", DelegationSource, res)
	}
}

// TestOuvertureSansObservateurResteSilencieuse — pas d'observateur (tests,
// outils) : transitions sans panique, logs seuls.
func TestOuvertureSansObservateurResteSilencieuse(t *testing.T) {
	ctx := context.Background()
	d := NewDelegation(DelegationOptions{ConsecutiveFailures: 1, OpenTimeout: time.Hour},
		func(context.Context) error { return ErrWorkerStalled })
	if err := d.Delegate(ctx, func() error { return nil }); !errors.Is(err, ErrWorkerStalled) {
		t.Fatalf("err=%v", err)
	}
	if d.cb.State() != gobreaker.StateOpen {
		t.Fatal("attendu ouvert")
	}
}
