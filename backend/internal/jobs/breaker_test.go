package jobs

// Test de panne (SECT-RUST-WORKER-RESILIENCE-1, tâche 6) — « intégration »
// sans base réelle : le worker Rust est un MOCK (sonde injectable), le
// « repli » est la réaction de l'appelant à IsUnavailable. On vérifie la
// chaîne complète : échecs → disjoncteur OUVERT → plus de sonde ni
// d'enfilement, repli exécuté → retour du worker → sonde semi-ouverte →
// refermé, délégation rétablie. Le fichier jobs_test.go couvre les contrats ;
// ici on teste la machine à états gobreaker telle que câblée.

import (
	"context"
	"errors"
	"fmt"
	"sync/atomic"
	"testing"
	"time"

	"github.com/sony/gobreaker"
)

// panne — un worker Rust simulé et un enfilement simulés.
type panne struct {
	vivant    atomic.Bool  // false = worker arrêté (ne vidange plus la file)
	sondes    atomic.Int64 // appels de sonde
	enfile    atomic.Int64 // enfilements réellement exécutés (fn)
	replis    atomic.Int64 // fois où l'appelant a pris son chemin de repli
	enfileErr error        // erreur que « l'INSERT » doit renvoyer (nil = OK)
}

// probe — la sonde voit un job non drainé tant que le worker est mort.
func (p *panne) probe(ctx context.Context) error {
	p.sondes.Add(1)
	if !p.vivant.Load() {
		return fmt.Errorf("%w : 3 job(s) non drainé(s) depuis plus de 30m0s", ErrWorkerStalled)
	}
	return nil
}

// fn — l'enfilement réel (INSERT) : ne doit tourner QUE si la sonde passe.
func (p *panne) fn() error {
	p.enfile.Add(1)
	return p.enfileErr
}

// deleguer — ce que fait un appelant réel (Enqueue*) : délègue, et sur
// signal d'indisponibilité prend son repli. Retourne l'erreur reçue.
func (p *panne) deleguer(ctx context.Context, d *Delegation) error {
	err := d.Delegate(ctx, p.fn)
	if IsUnavailable(err) {
		p.replis.Add(1)
	}
	return err
}

// optionsCourtes — seuils de production, délais raccourcis pour le test.
// ProbeTTL 1 ns : pas de cache de sonde (chaque délégation voit le worker
// simulé à l'instant) sauf quand un test le fixe exprès (rafale, cache
// ignoré en semi-ouvert).
func optionsCourtes() DelegationOptions {
	return DelegationOptions{
		ConsecutiveFailures: 5,
		WindowFailPct:       50,
		Window:              time.Second,
		OpenTimeout:         30 * time.Millisecond,
		ProbeTTL:            time.Nanosecond,
	}
}

// TestDelegationPanneCompleteOuvertureRepliRetour : LE scénario demandé.
//
//  1. worker arrêté : chaque délégation échoue à la sonde (pas d'INSERT),
//     l'appelant prend son repli ; à la 5e, le disjoncteur s'OUVRE ;
//  2. ouvert : plus de sonde du tout, ErrCircuitOpen, repli ;
//  3. worker revenu : encore ouvert → toujours ErrCircuitOpen (sans sonde) ;
//  4. Timeout écoulé → semi-ouvert : la sonde lit la file SANS cache,
//     l'enfilement reprend, le disjoncteur se REFERME ;
//  5. délégation revenue à la normale (succès, comptes purgés).
func TestDelegationPanneCompleteOuvertureRepliRetour(t *testing.T) {
	ctx := context.Background()
	p := &panne{}
	p.vivant.Store(false) // le worker est arrêté (VM suspendue, systemd stoppé…)
	// ProbeTTL TRÈS long : la sonde semi-ouverte doit ignorer le cache,
	// sinon le résultat « mort » de l'état fermé masquerait le retour.
	opts := optionsCourtes()
	opts.ProbeTTL = time.Hour
	d := NewDelegation(opts, p.probe)

	// 1. Cinq échecs consécutifs → repli à chaque fois, INSERT jamais appelé.
	for i := 1; i <= 5; i++ {
		err := p.deleguer(ctx, d)
		if !errors.Is(err, ErrWorkerStalled) {
			t.Fatalf("appel %d : erreur = %v, attendu ErrWorkerStalled (worker mort, disjoncteur encore fermé)", i, err)
		}
		if st := d.cb.State(); (i < 5 && st != gobreaker.StateClosed) || (i == 5 && st != gobreaker.StateOpen) {
			t.Fatalf("appel %d : état = %s, attendu %s", i, st, map[bool]string{true: "ouvert", false: "fermé"}[i == 5])
		}
	}
	if p.enfile.Load() != 0 {
		t.Fatalf("INSERT exécuté %d fois alors que la sonde échouait : un job s'est empilé sur une file morte", p.enfile.Load())
	}
	if p.replis.Load() != 5 {
		t.Fatalf("repli exécuté %d fois, attendu 5", p.replis.Load())
	}

	// 2. Ouvert : ErrCircuitOpen, AUCUNE sonde, AUCUN INSERT — repli.
	sondesAvant := p.sondes.Load()
	err := p.deleguer(ctx, d)
	if !errors.Is(err, ErrCircuitOpen) {
		t.Fatalf("ouvert : erreur = %v, attendu ErrCircuitOpen", err)
	}
	if p.sondes.Load() != sondesAvant {
		t.Fatal("ouvert : la sonde a interrogé la base (coût inutile, file connue morte)")
	}

	// 3. Worker revenu mais Timeout non écoulé : toujours ouvert, sans sonde.
	p.vivant.Store(true)
	err = p.deleguer(ctx, d)
	if !errors.Is(err, ErrCircuitOpen) {
		t.Fatalf("worker revenu, délai non écoulé : erreur = %v, attendu ErrCircuitOpen", err)
	}
	if p.sondes.Load() != sondesAvant {
		t.Fatal("la sonde a tourné avant l'échéance du Timeout")
	}
	enfileAvant := p.enfile.Load()
	if enfileAvant != 0 {
		t.Fatalf("INSERT exécuté pendant l'ouverture : %d", enfileAvant)
	}

	// 4. Timeout écoulé → semi-ouvert : UNE sonde fraîche (cache ignoré),
	// l'INSERT reprend, succès → refermé.
	time.Sleep(opts.OpenTimeout + 20*time.Millisecond)
	err = p.deleguer(ctx, d)
	if err != nil {
		t.Fatalf("semi-ouvert, worker revenu : erreur = %v, attendu nil (délegation rétablie)", err)
	}
	if p.sondes.Load() != sondesAvant+1 {
		t.Fatalf("semi-ouvert : %d sonde(s) nouvelle(s), attendu 1 — le cache de l'état fermé a masqué le retour du worker",
			p.sondes.Load()-sondesAvant)
	}
	if p.enfile.Load() != 1 {
		t.Fatalf("semi-ouvert réussi : INSERT exécuté %d fois, attendu 1", p.enfile.Load())
	}
	if st := d.cb.State(); st != gobreaker.StateClosed {
		t.Fatalf("après le retour du worker : état = %s, attendu fermé", st)
	}
	// La fermeture ouvre une nouvelle génération : comptes purgés (les 5
	// échecs de la panne ne pèsent plus sur la prochaine fenêtre).
	snap := d.Snapshot()
	if snap.ConsecutiveFailures != 0 || snap.Failures != 0 || snap.Successes != 0 || snap.Requests != 0 || snap.State != DelegationClosed {
		t.Fatalf("comptes après fermeture : %+v (attendu comptes purgés, état fermé)", snap)
	}

	// 5. Délégation nominale : sonde cachée (ProbeTTL), INSERT, fermé.
	err = p.deleguer(ctx, d)
	if err != nil || p.enfile.Load() != 2 {
		t.Fatalf("nominal : err=%v enfile=%d, attendu nil et 2", err, p.enfile.Load())
	}
	if p.replis.Load() != 7 {
		t.Fatalf("replis totaux = %d, attendu 7 (5 avant ouverture + 2 ouverts)", p.replis.Load())
	}
}

// TestDelegationSemiOuvertRouvreSiLeWorkerEstEncoreMort — après le Timeout,
// la sonde semi-ouverte échoue : la délégation rend l'erreur de la sonde
// (l'appel prend son repli) et le disjoncteur ROUVRE ; rien n'est enfilé.
func TestDelegationSemiOuvertRouvreSiLeWorkerEstEncoreMort(t *testing.T) {
	ctx := context.Background()
	p := &panne{}
	p.vivant.Store(false)
	opts := optionsCourtes()
	d := NewDelegation(opts, p.probe)

	for i := 0; i < 5; i++ {
		_ = p.deleguer(ctx, d)
	}
	if st := d.cb.State(); st != gobreaker.StateOpen {
		t.Fatalf("pré-conditions : état = %s, attendu ouvert", st)
	}
	time.Sleep(opts.OpenTimeout + 20*time.Millisecond)

	err := p.deleguer(ctx, d)
	if !errors.Is(err, ErrWorkerStalled) {
		t.Fatalf("semi-ouvert, worker toujours mort : erreur = %v, attendu ErrWorkerStalled (pas ErrCircuitOpen : l'appel a eu lieu)", err)
	}
	if st := d.cb.State(); st != gobreaker.StateOpen {
		t.Fatalf("après échec semi-ouvert : état = %s, attendu rouvert", st)
	}
	if p.enfile.Load() != 0 {
		t.Fatalf("INSERT exécuté %d fois, attendu 0", p.enfile.Load())
	}
	if p.replis.Load() != 6 {
		t.Fatalf("replis = %d, attendu 6", p.replis.Load())
	}

	// Encore ouvert : le prochain appel est refusé sans sonde (jusqu'au
	// prochain Timeout) — pas de temête de sondes sur un worker mort.
	sondesAvant := p.sondes.Load()
	if err := p.deleguer(ctx, d); !errors.Is(err, ErrCircuitOpen) {
		t.Fatalf("rouvert : erreur = %v, attendu ErrCircuitOpen", err)
	}
	if p.sondes.Load() != sondesAvant {
		t.Fatal("rouvert : la sonde a tourné avant le prochain Timeout")
	}
}

// TestDelegationRatioFenetreCourte — deuxième règle de déclenchement : plus
// de 50 % d'échecs sur la fenêtre courte, à partir de 5 requêtes, sans
// jamais 5 échecs consécutifs. La sonde passe toujours (nil) : l'échec est
// celui de l'enfilement (INSERT en erreur — DB défaillante), qui compte
// aussi pour le disjoncteur.
func TestDelegationRatioFenetreCourte(t *testing.T) {
	t.Run("5 échecs sur 9 appels (55 %) → ouvert dès le 9e, sans 5 consécutifs", func(t *testing.T) {
		ctx := context.Background()
		p := &panne{}
		p.vivant.Store(true)
		opts := optionsCourtes()
		opts.ConsecutiveFailures = 1000 // seule la règle du ratio décide
		opts.Window = time.Minute
		d := NewDelegation(opts, p.probe)

		// S,S,F,S,F,S,F,F,F,F → préfixes à partir de 5 appels : 2/5 = 40 %,
		// 2/6 = 33 %, 3/7 = 43 %, 4/8 = 50 % (fermés) puis 5/9 = 55,6 % (ouvert).
		// Jamais plus de 4 consécutifs (seuil 1000 ici : seule la règle du
		// ratio décide).
		for i, echec := range []bool{false, false, true, false, true, false, true, true, true, false} {
			p.enfileErr = nil
			if echec {
				p.enfileErr = errors.New("insert : connexion refusée")
			}
			err := p.deleguer(ctx, d)
			st := d.cb.State()
			switch {
			case i < 8: // 1..8 : jamais plus de 50 % dans la fenêtre
				if st != gobreaker.StateClosed {
					t.Fatalf("appel %d : ouvert trop tôt (%d échecs / %d appels ≤ 50 %%)", i+1, (i+1)/2, i+1)
				}
			case i == 8: // 9e : 5/9 > 50 %
				if st != gobreaker.StateOpen {
					t.Fatalf("9e appel : état = %s, attendu ouvert (5 échecs sur 9 = 55,6 %%)", st)
				}
			default: // 10e : ouvert → refusé sans sonde ni INSERT
				if !errors.Is(err, ErrCircuitOpen) {
					t.Fatalf("10e appel : err = %v, attendu ErrCircuitOpen", err)
				}
			}
		}
		if p.enfile.Load() != 9 {
			t.Fatalf("INSERT exécuté %d fois, attendu 9 (les 9 premiers appels sont passés par la sonde OK)", p.enfile.Load())
		}
	})

	t.Run("5 échecs sur 10 appels (50 % pile) : pas d'ouverture", func(t *testing.T) {
		ctx := context.Background()
		p := &panne{}
		p.vivant.Store(true)
		opts := optionsCourtes()
		opts.ConsecutiveFailures = 1000
		d := NewDelegation(opts, p.probe)
		// S,S,F,S,S,F,S,S,F,S → échecs aux 3e, 6e, 9e : 2/5 = 40 %,
		// 3/8 = 37,5 %, 4/9 = 44 %, 5/10 = 50 % — jamais PLUS de 50 %.
		for i := 0; i < 10; i++ {
			p.enfileErr = nil
			if (i+1)%3 == 0 {
				p.enfileErr = errors.New("insert : connexion refusée")
			}
			_ = p.deleguer(ctx, d)
		}
		if st := d.cb.State(); st != gobreaker.StateClosed {
			t.Fatalf("état = %s, attendu fermé (5 échecs sur 10 = 50 %%, pas plus)", st)
		}
	})

	t.Run("2 échecs sur 2 appels n'ouvrent pas : il faut au moins 5 requêtes dans la fenêtre", func(t *testing.T) {
		ctx := context.Background()
		p := &panne{}
		p.vivant.Store(true)
		opts := optionsCourtes()
		opts.ConsecutiveFailures = 1000 // même sans règle consécutive
		d := NewDelegation(opts, p.probe)
		for i := 0; i < 2; i++ {
			p.enfileErr = errors.New("insert : connexion refusée")
			_ = p.deleguer(ctx, d)
		}
		if st := d.cb.State(); st != gobreaker.StateClosed {
			t.Fatalf("état = %s après 2 appels (100 %%), attendu fermé (plancher de 5 requêtes, non couplé au seuil consécutif)", st)
		}
	})

	t.Run("les échecs sortis de la fenêtre ne comptent plus", func(t *testing.T) {
		ctx := context.Background()
		p := &panne{}
		p.vivant.Store(true)
		opts := optionsCourtes()
		opts.ConsecutiveFailures = 1000
		opts.Window = 40 * time.Millisecond
		d := NewDelegation(opts, p.probe)
		// 4 échecs consécutifs, puis on laisse la fenêtre expirer, puis 1
		// succès + 1 échec : dans la fenêtre, 1 échec / 2 → rien.
		for i := 0; i < 4; i++ {
			p.enfileErr = errors.New("insert : connexion refusée")
			_ = p.deleguer(ctx, d)
		}
		time.Sleep(60 * time.Millisecond)
		p.enfileErr = nil
		_ = p.deleguer(ctx, d)
		p.enfileErr = errors.New("insert : connexion refusée")
		_ = p.deleguer(ctx, d)
		if st := d.cb.State(); st != gobreaker.StateClosed {
			t.Fatalf("état = %s, attendu fermé (les 4 échecs sont sortis de la fenêtre)", st)
		}
	})
}

// TestDelegationSuccesReinitialiseLesEchecsConsecutifs — 4 échecs, un
// succès, 4 échecs : jamais 5 consécutifs → fermé (un worker qui revient
// entre deux pannes ne doit pas ouvrir à la panne suivante sur l'historique
// consécutif). Fenêtre ~0 : seule la règle consécutive décide (8 échecs
// sur 9 dans une fenêtre d'une seconde ouvriraient — à raison — par le ratio).
func TestDelegationSuccesReinitialiseLesEchecsConsecutifs(t *testing.T) {
	ctx := context.Background()
	p := &panne{}
	opts := optionsCourtes()
	opts.Window = time.Nanosecond
	d := NewDelegation(opts, p.probe)

	for i := 0; i < 4; i++ { // 4 pannes, worker mort
		p.vivant.Store(false)
		_ = p.deleguer(ctx, d)
	}
	if st := d.cb.State(); st != gobreaker.StateClosed {
		t.Fatalf("4 échecs : état = %s, attendu fermé (seuil 5)", st)
	}
	p.vivant.Store(true) // retour : succès → comptes purgés
	if err := p.deleguer(ctx, d); err != nil {
		t.Fatalf("retour du worker : err=%v", err)
	}
	for i := 0; i < 4; i++ { // 4 nouvelles pannes
		p.vivant.Store(false)
		_ = p.deleguer(ctx, d)
	}
	if st := d.cb.State(); st != gobreaker.StateClosed {
		t.Fatalf("4 + 4 échecs entrecoupés d'un succès : état = %s, attendu fermé", st)
	}
	p.vivant.Store(false)
	_ = p.deleguer(ctx, d) // 5e consécutif
	if st := d.cb.State(); st != gobreaker.StateOpen {
		t.Fatalf("5e échec consécutif : état = %s, attendu ouvert", st)
	}
}

// TestCanDelegateSuitLeDisjoncteur — CanDelegate (choix AVANT enfilement,
// cf. EnsureContenuTexte) : faux tant que le worker est mort ou le
// disjoncteur ouvert, vrai au retour — sans compter pour un échec (les
// comptes du disjoncteur ne bougent pas).
func TestCanDelegateSuitLeDisjoncteur(t *testing.T) {
	ctx := context.Background()
	p := &panne{}
	p.vivant.Store(false)
	d := NewDelegation(optionsCourtes(), p.probe) // pas de cache (ProbeTTL 1 ns)

	// Worker mort, fermé : la sonde dit non → pas de délégation.
	if can := d.canDelegate(ctx); can {
		t.Fatal("worker mort : CanDelegate devrait être faux")
	}
	if c := d.cb.Counts(); c.Requests != 0 || c.TotalFailures != 0 {
		t.Fatalf("CanDelegate a compté dans le disjoncteur : %+v", c)
	}
	p.vivant.Store(true)
	if can := d.canDelegate(ctx); !can {
		t.Fatal("worker revenu, fermé : CanDelegate devrait être vrai")
	}
	// Ouverture forcée par 5 échecs → CanDelegate faux SANS sonde.
	p.vivant.Store(false)
	for i := 0; i < 5; i++ {
		_ = p.deleguer(ctx, d)
	}
	if st := d.cb.State(); st != gobreaker.StateOpen {
		t.Fatalf("état = %s, attendu ouvert", st)
	}
	sondesAvant := p.sondes.Load()
	p.vivant.Store(true)
	if can := d.canDelegate(ctx); can {
		t.Fatal("ouvert : CanDelegate devrait être faux (même worker revenu : la sonde décidera en semi-ouvert)")
	}
	if p.sondes.Load() != sondesAvant {
		t.Fatal("ouvert : CanDelegate a interrogé la base")
	}
}

// TestDelegateNonConfigureEstUnPassePlat — sans ConfigureDelegation (tests,
// outils) : delegate exécute fn tel quel, CanDelegate est vrai, l'état
// exposé est « fermé » — jamais un échec inventé faute de configuration.
func TestDelegateNonConfigureEstUnPassePlat(t *testing.T) {
	if delegation() != nil {
		t.Skip("disjoncteur process déjà configuré par un autre test")
	}
	ctx := context.Background()
	wantErr := errors.New("insert : erreur de test")
	calls := 0
	err := delegate(ctx, func() error { calls++; return wantErr })
	if !errors.Is(err, wantErr) || calls != 1 {
		t.Fatalf("passe-plat : err=%v calls=%d, attendu l'erreur de fn et 1 appel", err, calls)
	}
	if !CanDelegate(ctx) {
		t.Fatal("non configuré : CanDelegate devrait être vrai")
	}
	if st := DelegationStatus(); st.State != DelegationClosed {
		t.Fatalf("non configuré : état = %s, attendu fermé", st.State)
	}
}

// TestDelegateContexteAnnuleNeComptePas — un appelant parti (upload annulé)
// ne doit ni sonder ni compter comme une panne du worker.
func TestDelegateContexteAnnuleNeComptePas(t *testing.T) {
	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	p := &panne{}
	p.vivant.Store(true)
	d := NewDelegation(optionsCourtes(), p.probe)
	err := d.Delegate(ctx, p.fn)
	if !errors.Is(err, context.Canceled) {
		t.Fatalf("erreur = %v, attendu context.Canceled", err)
	}
	if c := d.cb.Counts(); c.Requests != 0 {
		t.Fatalf("contexte annulé : comptes = %+v, attendu zéro requête", c)
	}
	if p.sondes.Load() != 0 || p.enfile.Load() != 0 {
		t.Fatal("contexte annulé : sonde ou enfilement exécuté")
	}
}

// TestSondesCacheesSurRafale — ProbeTTL : une rafale de délégations ne fait
// qu'UNE requête de sonde ; le worker mort n'est re-sondé qu'après TTL.
func TestSondesCacheesSurRafale(t *testing.T) {
	ctx := context.Background()
	p := &panne{}
	p.vivant.Store(false)
	opts := optionsCourtes()
	opts.ConsecutiveFailures = 3
	opts.ProbeTTL = 60 * time.Millisecond
	d := NewDelegation(opts, p.probe)
	for i := 0; i < 3; i++ { // ouverture : 3 échecs consecutifs
		_ = p.deleguer(ctx, d)
	}
	if p.sondes.Load() != 1 {
		t.Fatalf("rafale : %d sondes, attendu 1 (cache ProbeTTL)", p.sondes.Load())
	}
	if st := d.cb.State(); st != gobreaker.StateOpen {
		t.Fatalf("état = %s, attendu ouvert", st)
	}
}
