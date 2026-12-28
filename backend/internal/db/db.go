// Package db fournit la connexion PostgreSQL (pgxpool) vers Neon
// et des helpers pour poser les claims RLS au début de chaque transaction.
package db

import (
	"context"
	"fmt"
	"os"
	"strconv"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

// --- Context claims ---

type ctxKey int

const claimsCtxKey ctxKey = iota

// WithClaimsContext pose les claims dans le context. Utilisé par le middleware
// d'authentification après validation du JWT.
func WithClaimsContext(ctx context.Context, claims SessionClaims) context.Context {
	return context.WithValue(ctx, claimsCtxKey, claims)
}

// ClaimsFromContext récupère les claims depuis le context.
// Retourne false si aucune claim n'est présente (request non authentifiée).
func ClaimsFromContext(ctx context.Context) (SessionClaims, bool) {
	c, ok := ctx.Value(claimsCtxKey).(SessionClaims)
	return c, ok
}

// New crée un pool de connexions vers Neon Postgres.
// Le pool est thread-safe et gère automatiquement le cycle de vie des connexions.
func New(databaseURL string) (*pgxpool.Pool, error) {
	config, err := pgxpool.ParseConfig(databaseURL)
	if err != nil {
		return nil, fmt.Errorf("parse database URL: %w", err)
	}

	// Configuration du pool — optimisé pour haute charge (BULK-FLUSH-1).
	// Avant : MaxConns=20, insuffisant pour 5000+ étudiants simultanés.
	// Maintenant : MaxConns configurable via DB_MAX_CONNS (défaut 100).
	// Neon pooler (PgBouncer transaction mode) gère le multiplexage côté serveur.
	//
	// Calcul : 5000 sessions / 30s flush = 167 sessions/s × ~20ms/tx = 3.3 connexions
	// + 585 req/s HTTP × ~10ms = 5.85 connexions + marge = ~20 connexions actives.
	// MaxConns=100 donne un buffer confortable pour les pics.
	config.MaxConns = int32(getEnvInt("DB_MAX_CONNS", 100))
	// M1 (ADR-0013 §11.4) : MinConns 5 → 0 par défaut. Avec MinConns=5, le
	// pool recrée indéfiniment des connexions que MaxConnIdleTime referme, et
	// chaque conn idle est health-checkée (Ping) toutes les 30 s
	// (HealthCheckPeriod) → le compute Neon ne suspend JAMAIS, même sans
	// requête applicative. À 0, le pool se vide après inactivité : plus rien
	// ne tient Neon éveillé entre deux ticks espacés.
	config.MinConns = int32(getEnvInt("DB_MIN_CONNS", 0))

	// Health check pour détecter les connexions mortes (Neon cold start)
	config.HealthCheckPeriod = 30 * time.Second

	// Connection max idle time — M1 (ADR-0013 §11.4) : 5 min → 90 s par défaut,
	// configurable. Neon suspend le compute après 300 s d'inactivité : fermer
	// les connexions idle vite (90 s) laisse le temps au compute de dormir
	// ENTRE deux ticks espacés (fenêtre nocturne ≥ 15 min). À 5 min, les conns
	// held + leurs health-checks maintiennent l'éveil (preuve §11.1 : backends
	// pgbouncer idle 7-47 min observés).
	config.MaxConnIdleTime = getEnvDuration("DB_MAX_CONN_IDLE_TIME", 90*time.Second)

	// Connection max lifetime — renouveler les connexions après 30 min
	config.MaxConnLifetime = 30 * time.Minute

	// ConnectTimeout — 10s pour se connecter à Neon (sur ConnConfig)
	config.ConnConfig.ConnectTimeout = 10 * time.Second

	// BUGFIX (SCORES-NORM-1): désactiver les prepared statements car le
	// pooler Neon (PgBouncer) ne les supporte pas correctement → erreur
	// "prepared statement name is already in use (SQLSTATE 08P01)".
	// BUGFIX (EPR-1): QueryExecModeSimpleProtocol causait 0 résultat sur
	// queries complexes (43 colonnes + 3 LEFT JOINs).
	// BUGFIX (RLS-FIX): QueryExecModeExec causait 0 résultat sur les queries
	// avec RLS policies (set_config/SET LOCAL non appliqués pour l'évaluation
	// des policies). QueryExecModeDescExec ajoute une étape Describe qui
	// force le serveur à traiter la query complètement (incluant les SET LOCAL
	// précédents) avant l'exécution.
	config.ConnConfig.DefaultQueryExecMode = pgx.QueryExecModeDescribeExec

	pool, err := pgxpool.NewWithConfig(context.Background(), config)
	if err != nil {
		return nil, fmt.Errorf("create pool: %w", err)
	}

	// Vérifier la connexion
	if err := pool.Ping(context.Background()); err != nil {
		return nil, fmt.Errorf("ping database: %w", err)
	}

	return pool, nil
}

// NewReplica crée le pool de LECTURE vers la réplique logique locale
// sect_replica (cluster 5433 de la VM OCI — ADR-0013 §6 Phase 3).
//
// Différences avec New (pool Neon) — la réplique est un Postgres local :
//   - pool MINUSCULE : MaxConns 4 par défaut (REPLICA_MAX_CONNS) — les
//     endpoints servis sont 2 routes ADMIN analytiques, jamais de charge ;
//   - MinConns 0, idle 60 s : le cluster 5433 ne doit rien consommer au
//     repos (il partage la VM avec mikcloud et postgres 18-main) ;
//   - même QueryExecModeDescribeExec que le pool primaire : les policies
//     RLS de la réplique (mêmes migrations, cf. §16.5 checklist double-cible)
//     exigent la sémantique Describe pour l'évaluation des SET LOCAL
//     app.claims.* — identique au primaire, zéro divergence de comportement.
//
// Le flag est géré par l'appelant (cfg.ReplicaDatabaseURL vide = jamais
// appelé) — ce constructeur n'exécute que lorsque la fonctionnalité est ON.
func NewReplica(databaseURL string) (*pgxpool.Pool, error) {
	config, err := pgxpool.ParseConfig(databaseURL)
	if err != nil {
		return nil, fmt.Errorf("parse replica database URL: %w", err)
	}

	config.MaxConns = int32(getEnvInt("REPLICA_MAX_CONNS", 4))
	config.MinConns = int32(getEnvInt("REPLICA_MIN_CONNS", 0))
	config.MaxConnIdleTime = getEnvDuration("REPLICA_MAX_CONN_IDLE_TIME", 60*time.Second)
	config.MaxConnLifetime = 5 * time.Minute
	config.HealthCheckPeriod = 30 * time.Second
	config.ConnConfig.ConnectTimeout = 3 * time.Second // local : rapide ou rien
	config.ConnConfig.DefaultQueryExecMode = pgx.QueryExecModeDescribeExec

	pool, err := pgxpool.NewWithConfig(context.Background(), config)
	if err != nil {
		return nil, fmt.Errorf("create replica pool: %w", err)
	}

	if err := pool.Ping(context.Background()); err != nil {
		pool.Close()
		return nil, fmt.Errorf("ping replica database: %w", err)
	}

	return pool, nil
}

// getEnvDuration retourne la valeur durée d'une variable d'environnement
// (format Go : "90s", "15m", "1h30m"...), ou le fallback si absente/invalide.
// M1 (ADR-0013 §11.4) : DB_MAX_CONN_IDLE_TIME.
func getEnvDuration(key string, fallback time.Duration) time.Duration {
	if v := os.Getenv(key); v != "" {
		if d, err := time.ParseDuration(v); err == nil {
			return d
		}
	}
	return fallback
}

// getEnvInt retourne la valeur entière d'une variable d'environnement, ou le fallback.
func getEnvInt(key string, fallback int) int {
	if v := os.Getenv(key); v != "" {
		if n, err := strconv.Atoi(v); err == nil {
			return n
		}
	}
	return fallback
}

// SessionClaims représente les claims de session posés pour RLS.
type SessionClaims struct {
	UserID          string // CUID de l'utilisateur courant
	Role            string // ADMIN | RESPONSABLE | ENSEIGNANT | ETUDIANT
	EtablissementID string // CUID de l'établissement ('' pour ADMIN)
	FiliereID       string // CUID de la filière ('' si non applicable)
	// U3 (CRITICAL) : MustChangePwd est propagé dans le JWT pour permettre au
	// middleware RequireAuth d'enforcer le changement de password obligatoire.
	// Avant ce fix, le flag était en DB mais non inclus dans le JWT → un user avec
	// password temporaire pouvait utiliser l'API indéfiniment.
	MustChangePwd bool
	// ACCESS-ASSISTANCE : Email et Name pour le mode assistance (émission de nouveau JWT).
	Email string
	Name  string
}

// SystemClaims retourne des claims "system-worker" pour les opérations backend
// qui doivent bypasser le filtrage RLS par utilisateur (ex: workers IA, compte
// de dépendances cross-tenant après checkOwnership côté usecase, endpoints
// publics de vérification de certificat).
//
// Les policies RLS qui acceptent is_system() (Document_all_system,
// Question_all_system, SessionPassation_all_system, Etablissement_select,
// etc.) laissent passer ces claims. Les policies sans is_system() (User_select,
// Certificat_select, etc.) continuent d'appliquer leur logique — pour celles-ci,
// le system-worker est traité comme un ADMIN (is_admin()=true) ce qui couvre
// la plupart des cas (admin_has_etablissement_access n'étant pas appelé sans
// etablissement_id, les policies ADMIN-only sans subquery laissent passer).
//
// AUDIT-RLS-REPOS-001 : standardise le pattern de bypass worker précédemment
// implémenté in-line dans etablissement_access.go via SELECT set_config(...)
// brut. Préférer SystemClaims() + db.WithTx ou db.SetClaimsTx pour tous les
// nouveaux bypass.
func SystemClaims() SessionClaims {
	return SessionClaims{
		UserID: "system-worker",
		Role:   "ADMIN",
	}
}

// SetClaimsTx pose les claims RLS sur une transaction pgx.
// Les claims sont "local" à la transaction (is_local=true) : ils sont
// automatiquement nettoyés en fin de transaction (commit/rollback).
//
// Usage typique dans un repository :
//
//	tx, _ := pool.BeginTx(ctx, pgx.TxOptions{})
//	defer func() { _ = tx.Rollback(ctx) }()
//	db.SetClaimsTx(ctx, tx, claims)
//	// ... queries ...
//	tx.Commit(ctx)
//
// SetClaimsTx pose les claims RLS (app.claims.*) au début d'une transaction.
// RLS-POOLER-FIX : utilise SET LOCAL au lieu de SELECT set_config(...) car
// pgx + QueryExecModeExec peut ne pas appliquer correctement set_config local
// pour l'évaluation des policies RLS. SET LOCAL est l'équivalent SQL standard
// et est traité différemment par pgx (commande DDL plutôt que SELECT).
//
// VIGILANCE 1 (rapport d'audit Phase 1, SECT-PERF-1) : les 3-5 SET LOCAL
// séparés (un aller-retour chacun) sont remplacés par UN SEUL
// SELECT set_config(..., true)×N — un seul aller-retour par transaction.
// set_config(..., is_local=true) ≡ SET LOCAL (nettoyé en fin de tx), et le
// patron littéral-échappé est déjà prouvé en prod sous ce pool
// (correction_worker.go getQuestionAndReponse — même QueryExecMode). Les
// paramètres bindés restent proscrits (RLS-POOLER-FIX ci-dessus). ~482 sites
// WithTx bénéficient d'office (×4 round-trips en moins sur Neon pooler).
// Sémantique inchangée : user_id/role/etablissement_id toujours posés,
// filiere_id seulement si non vide.
func SetClaimsTx(ctx context.Context, tx pgx.Tx, claims SessionClaims) error {
	setters := fmt.Sprintf(
		"SELECT set_config('app.claims.user_id', '%s', true), "+
			"set_config('app.claims.role', '%s', true), "+
			"set_config('app.claims.etablissement_id', '%s', true)",
		pgEscape(claims.UserID), pgEscape(claims.Role), pgEscape(claims.EtablissementID))
	if claims.FiliereID != "" {
		setters += fmt.Sprintf(", set_config('app.claims.filiere_id', '%s', true)", pgEscape(claims.FiliereID))
	}
	if _, err := tx.Exec(ctx, setters); err != nil {
		return fmt.Errorf("set claims: %w", err)
	}
	return nil
}

// pgEscape échappe une chaîne pour l'inclusion dans un littéral SQL de façon
// sûre (anti-injection). Utilisé pour construire les set_config en un seul Exec
// (les paramètres bindés ne peuvent pas être utilisés pour les noms de
// configuration dans set_config).
func pgEscape(s string) string {
	return strings.ReplaceAll(s, "'", "''")
}

// TxBeginner — le plus petit dénominateur de *pgxpool.Pool requis par WithTx
// et WithSystemTx (ouvrir une transaction). *pgxpool.Pool le satisfait : les
// ~480 appelants sont inchangés. Un mock (pgxmock) le satisfait aussi —
// SECT-RUST-WORKER-RESILIENCE-1 : les chemins SQL de internal/jobs sont
// ainsi testés sans base réelle.
type TxBeginner interface {
	BeginTx(ctx context.Context, opts pgx.TxOptions) (pgx.Tx, error)
}

// WithTx exécute une fonction dans une transaction avec les claims RLS posés.
// Gère automatiquement commit (si la fonction retourne nil) et rollback (si erreur).
//
// Usage :
//
//	err := db.WithTx(ctx, pool, claims, func(tx pgx.Tx) error {
//	    // queries ici, claims déjà posés
//	    return nil
//	})
func WithTx(ctx context.Context, pool TxBeginner, claims SessionClaims, fn func(pgx.Tx) error) error {
	tx, err := pool.BeginTx(ctx, pgx.TxOptions{})
	if err != nil {
		return fmt.Errorf("begin tx: %w", err)
	}
	defer func() { _ = tx.Rollback(ctx) }() // safe à appeler après Commit (no-op)

	if err := SetClaimsTx(ctx, tx, claims); err != nil {
		return err
	}

	if err := fn(tx); err != nil {
		return err
	}

	return tx.Commit(ctx)
}

// WithSystemTx exécute une fonction dans une transaction avec les claims
// système (system-worker / ADMIN) — pour les chemins backend qui doivent
// passer les policies RLS sans identité utilisateur (workers, dispatch de
// notifications, quotas, healthchecks, webhooks paiement). Équivalent court
// de db.WithTx(ctx, pool, db.SystemClaims(), fn).
//
// RLS-ACTUAL-SWITCH-1 : indispensable dès que le runtime se connecte en tant
// que sect_app (NOBYPASSRLS) — une requête exécutée directement sur le pool
// (hors transaction) s'exécute SANS claims et se voit refuser par les
// policies (deny-by-default). Les fonctions SECURITY DEFINER (auth, paiements
// B2C/B2B, invitations…) restent utilisables hors transaction : elles
// s'exécutent en tant que neondb_owner (BYPASSRLS).
func WithSystemTx(ctx context.Context, pool TxBeginner, fn func(pgx.Tx) error) error {
	return WithTx(ctx, pool, SystemClaims(), fn)
}
