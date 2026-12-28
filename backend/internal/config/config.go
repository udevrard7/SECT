// Package config centralise le chargement des variables d'environnement
// pour le backend Go SECT.
package config

import (
	"fmt"
	"os"
	"strconv"
	"strings"
	"time"

	"github.com/joho/godotenv"
)

// Config holds all application configuration loaded from environment.
type Config struct {
	// HTTP server
	Port string `env:"PORT" default:"8080"`

	// Neon Postgres (poolé — pour le runtime)
	DatabaseURL string `env:"NEON_DATABASE_URL"`

	// Neon Postgres (direct — pour golang-migrate)
	DirectURL string `env:"NEON_DIRECT_URL"`

	// JWT / Auth
	JWTSecret string `env:"JWT_SECRET"`

	// CORS
	CORSAllowedOrigins []string `env:"CORS_ORIGINS" default:"https://sect-app.vercel.app"`

	// Environment (dev / staging / production)
	Environment string `env:"ENVIRONMENT" default:"development"`

	// SessionIdleTimeout (SESSION-TIMEOUT-1) : déconnexion après inactivité
	// (glissante — chaque refresh réussi repousse la fenêtre). Env
	// SESSION_IDLE_MINUTES, défaut 60 (1 h, SESSION-TIMEOUT-2). 0 = désactivé (retour au comportement
	// pré-000106 : expiration absolue du refresh token 7 j uniquement).
	SessionIdleTimeout time.Duration

	// SMTP (emails transactionnels — mot de passe oublié)
	// Fallback si Resend n'est pas configuré. Si SMTP_HOST est vide, un LogMailer
	// journalise les emails (utile en dev).
	SMTPHost     string
	SMTPPort     string
	SMTPUser     string
	SMTPPassword string
	SMTPFrom     string

	// Resend (recommandé — emails transactionnels via API REST)
	// Si RESEND_API_KEY est non vide, ResendMailer est utilisé en priorité.
	// RESEND_FROM_EMAIL doit être une adresse sur un domaine vérifié dans Resend.
	ResendAPIKey string
	ResendFrom   string

	// AppBaseURL est l'URL publique du frontend (pour construire le lien de
	// reset password). Par défaut l'URL Vercel de production.
	AppBaseURL string

	// GeniusPay (SECT-GENIUSPAY-WAVE) : paiement Wave pour B2C Prof Premium.
	// Clé API (sk_sandbox_... / sk_live_...) pour create_payment + get_payment.
	GeniusPayAPIKey string
	// Secret API (ss_sandbox_... / ss_live_...) — requis pour payouts uniquement
	// (non utilisé pour les paiements entrants, mais stocké pour usage futur).
	GeniusPayAPISecret string
	// Secret webhook (whsec_sandbox_... / whsec_live_...) pour vérifier la
	// signature HMAC-SHA256 des webhooks entrants.
	GeniusPayWebhookSecret string
	// Base URL de l'API GeniusPay (sandbox = https://api.geniuspay.ci/sandbox,
	// production = https://api.geniuspay.ci/v1/merchant).
	GeniusPayBaseURL string

	// SECT-REG-LINK-PHASE2-BACKEND-1 : Cloudflare Turnstile (captcha pour
	// /api/student-signup endpoint public). Si TURNSTILE_SECRET_KEY est vide,
	// la vérification est skipée côté backend (dev mode). Le site key est exposé
	// au frontend via GET /api/turnstile/site-key pour rendre le widget.
	TurnstileSecretKey string
	TurnstileSiteKey   string

	// SECT-NOTIF-VAPID-1 : Web Push (VAPID). Si VAPID_PUBLIC_KEY est vide,
	// le push est désactivé (le dispatcher log seulement). Configurer dans
	// Render dashboard avec les clés générées via `web-push generate-vapid-keys`.
	VAPIDPublicKey  string
	VAPIDPrivateKey string
	VAPIDSubject    string // "mailto:contact@sect.app" ou "https://sect-app.vercel.app"

	// Firebase Cloud Messaging (FCM) for mobile push notifications.
	// If FIREBASE_PROJECT_ID is empty, FCM push is disabled (dev mode).
	// In production, configure via Render environment variables.
	FirebaseProjectID         string
	FirebaseServiceAccountKey string // JSON string of service account key (base64 encoded)

	// SECT-NOTIF-TELEGRAM-1 : canal 7 — bot Telegram PARTAGÉ (remplace le
	// canal Instagram retiré : compte business + page Facebook + app review
	// Meta = coût/complexité rédhibitoires ; la Bot API Telegram est gratuite,
	// sans revue, et un seul bot sert tous les étudiants).
	// Si TELEGRAM_BOT_TOKEN est vide, le canal est désactivé (dev mode).
	TelegramBotToken      string // TELEGRAM_BOT_TOKEN (via @BotFather)
	TelegramWebhookSecret string // TELEGRAM_WEBHOOK_SECRET — header X-Telegram-Bot-Api-Secret-Token (openssl rand -hex 32)
	TelegramWebhookURL    string // TELEGRAM_WEBHOOK_URL — optionnel : si posé, setWebhook automatique au boot (instance primaire seulement)

	// ADR-0012 (monitoring P5) — alerting externe. Les deux sont optionnels :
	// non configurés, les canaux sont journalisés + l'UI indique quoi configurer
	// (jamais de silence feint — cf. channels de GET /api/monitoring/rules).
	SlackWebhookURL string // SLACK_WEBHOOK_URL (incoming webhook Slack)
	AlertingEmailTo string // ALERTING_EMAIL_TO (destinataire dédié des alertes email)
	// SECT-MONITORING-DISCORD-1 : webhook Discord — canal PRINCIPAL de
	// l'alerting externe. Les emails d'alerte sont désactivés par défaut
	// (migration 000134 : notifyEmail=false) pour préserver le quota
	// Resend pour les transactionnels (reset password, invitations, factures).
	DiscordWebhookURL string // DISCORD_WEBHOOK_URL

	// ADR-0015 (SECT-HONEYTOKEN-1) : honeytokens — détection d'exfiltration.
	// Identifiants leurres SYNTHÉTIQUES plantés dans le dépôt ; toute requête
	// qui en présente un contre l'API déclenche une alerte (Discord + email).
	// Format : « label=kind:value » séparé par des virgules, kinds : key
	// (littéral Bearer/cookie) et jwt (faux JWT_SECRET → tokens forgés).
	// Vide = détection désactivée (dev). Cf. internal/security/honeytoken.go.
	HoneytokensRaw string // HONEYTOKENS

	// SECT-OCI-HYBRID-1 : mode standby API-only. L'architecture hybride
	// OCI (primaire, 13 workers actifs) + Render (standby chaud, 0 trafic)
	// exige que l'instance de STANDBY ne fasse PAS tourner les workers
	// de fond (sinon : alertes Discord doublées, courses concurrentes sur
	// breachedSince/lastNotifiedAt, corrections IA traitées deux fois —
	// aucun pg_advisory_lock dans les workers).
	// WORKERS_ENABLED=false → API servie normalement, workers OFF.
	// Défaut true : comportement inchangé (mono-instance Render).
	WorkersEnabled bool

	// SECT-RUST-WORKER-1 : délègue les traitements lourds asynchrones au
	// worker Rust (/opt/sect/bin/sect-worker, systemd sect-worker.service
	// sur VM2 — ADR-0014). Canal : table "jobs" PostgreSQL (migration
	// 000144, JSONB). Le Go reste 100 % responsable du routage HTTP, de
	// l'authentification, du CRUD simple et des connexions clients —
	// seules les tâches DE CALCUL pur (ex : similarité post-exam,
	// trigrammes Jaccard n²/2 paires) partent dans la file.
	// FEATURE FLAG : false (défaut) → traitements 100 % Go, comportement
	// inchangé (Render standby et dev locaux). true → le worker Go
	// similarity enfile des jobs 'similarity.epreuve' traités par Rust.
	// Retour arrière immédiat : sect.env USE_RUST_WORKER=false +
	// systemctl restart sect-api (les jobs en file restent intacts,
	// le path Go reprend au tick suivant).
	UseRustWorker bool

	// SECT-RUST-WORKER-RESILIENCE-1 : disjoncteur de la délégation au worker
	// Rust (internal/jobs/breaker.go). Fermé / ouvert / semi-ouvert ; ouvert
	// → Go prend SEUL ses chemins de repli, semi-ouvert → la prochaine
	// délégation sonde le worker et referme s'il est revenu.
	RustBreakerConsecutiveFailures uint32        // RUST_BREAKER_CONSECUTIVE_FAILURES (défaut 5)
	RustBreakerWindowFailPct       float64       // RUST_BREAKER_WINDOW_FAIL_PCT (défaut 50)
	RustBreakerWindow              time.Duration // RUST_BREAKER_WINDOW (défaut 60 s) — fenêtre « courte »
	RustBreakerOpenTimeout         time.Duration // RUST_BREAKER_OPEN_TIMEOUT (défaut 2 min)
	RustWorkerStall                time.Duration // RUST_WORKER_STALL (défaut 30 min) — sonde de file
	RustProbeTTL                   time.Duration // RUST_PROBE_TTL (défaut 15 s) — cache de sonde

	// SECT-PERF-1 (vigilance 5 + durabilité des corrections, rapport
	// d'audit Phase 1) : file DURABLE pour les corrections IA.
	// false (défaut) → CorrectionQueue (canal Go buf 500 — drop silencieux
	// si pleine, jobs perdus au redémarrage) : comportement inchangé.
	// true → les handlers INSERTENT des jobs 'correction.grade' (table
	// "jobs", migration 000144) consommés par CorrectionWorker (l'exécution
	// reste 100 % Go — IO-bound LLM, failover multi-providers).
	// Retour arrière : sect.env USE_JOBS_CORRECTION=false + restart — le
	// consommateur draine la file résiduelle (claims typés, jamais
	// claimé par Rust : RUST_HANDLED_TYPES exclut correction.grade).
	UseJobsCorrection bool

	// ADR-0013 §6 Phase 3 (SECT-REPLICA-3) — lectures analytiques locales.
	// REPLICA_DATABASE_URL = DSN vers la réplique logique sect_replica sur
	// le cluster local 5433 de la VM OCI (host 172.28.0.1, réseau docker
	// dédié — jamais exposé publiquement, cf. runbook §3.8).
	//
	// FEATURE FLAG : vide (défaut) → flag OFF, comportement 100 % inchangé
	// (toutes les lectures sur Neon). Renseigné → les endpoints analytiques
	// ADMIN lecture-seule sur tables répliquées (GET /api/logs sur AuditLog,
	// GET /api/monitoring/endpoints sur RequestLog) sont servis par la
	// réplique locale avec repli automatique sur Neon en cas d'erreur
	// (0 CU consommé côté Neon pour ces lectures ; RPO ≤ 30 min documenté
	// ADR §16.4). Les écritures et toutes les autres lectures restent sur
	// Neon — la réplique n'est JAMAIS une cible d'écriture hors promotion
	// DR runbook §3.8 (anti-décision 1).
	ReplicaDatabaseURL string

	// SECT-INFRA-MONITOR-1 (11/10, addendum ADR-0012) : monitoring
	// d'infrastructure hybride (console super admin, onglet
	// Infrastructure + règles système 000136).
	InfraBackupStateDir string // SECT_BACKUP_STATE_DIR (défaut /state/backup — montage compose ro du staging backup)
	NeonAPIKey          string // NEON_API_KEY — control plane Neon (OPTIONNEL, lecture seule, ne réveille PAS le compute)
	NeonProjectID       string // NEON_PROJECT_ID — ex. autumn-rain-10233998 (OPTIONNEL)
}

// Load reads configuration from environment variables.
// In development, loads .env file first (if present).
// Returns an error if a required variable is missing.
func Load() (*Config, error) {
	// Charger .env si présent (dev local uniquement)
	_ = godotenv.Load()
	cfg := &Config{
		Port:        getEnv("PORT", "8080"),
		DatabaseURL: getEnv("NEON_DATABASE_URL", ""),
		DirectURL:   getEnv("NEON_DIRECT_URL", ""),
		JWTSecret:   getEnv("JWT_SECRET", ""),
		Environment: getEnv("ENVIRONMENT", "development"),

		// SESSION-TIMEOUT-1 : idle timeout glissant (défaut 30 min).
		SessionIdleTimeout: getSessionIdleTimeout(),

		SMTPHost:     getEnv("SMTP_HOST", ""),
		SMTPPort:     getEnv("SMTP_PORT", "587"),
		SMTPUser:     getEnv("SMTP_USER", ""),
		SMTPPassword: getEnv("SMTP_PASS", ""),
		SMTPFrom:     getEnv("SMTP_FROM", ""),

		ResendAPIKey: getEnv("RESEND_API_KEY", ""),
		ResendFrom:   getEnv("RESEND_FROM_EMAIL", ""),

		AppBaseURL: getEnv("APP_BASE_URL", "https://sect-app.vercel.app"),

		// SECT-GENIUSPAY-WAVE
		GeniusPayAPIKey:        getEnv("GENIUSPAY_API_KEY", ""),
		GeniusPayAPISecret:     getEnv("GENIUSPAY_API_SECRET", ""),
		GeniusPayWebhookSecret: getEnv("GENIUSPAY_WEBHOOK_SECRET", ""),
		// Base URL : défaut sandbox (dev). En prod, set GENIUSPAY_BASE_URL=https://api.geniuspay.ci/v1/merchant
		GeniusPayBaseURL: getEnv("GENIUSPAY_BASE_URL", "https://api.geniuspay.ci"),

		// SECT-REG-LINK-PHASE2-BACKEND-1 : Cloudflare Turnstile.
		// Secrets vides en dev → vérification skipée (TurnstileVerifier.Verify
		// retourne true, nil). En prod, set TURNSTILE_SECRET_KEY + TURNSTILE_SITE_KEY.
		TurnstileSecretKey: getEnv("TURNSTILE_SECRET_KEY", ""),
		TurnstileSiteKey:   getEnv("TURNSTILE_SITE_KEY", ""),

		// SECT-NOTIF-VAPID-1 : Web Push (VAPID).
		VAPIDPublicKey:  getEnv("VAPID_PUBLIC_KEY", ""),
		VAPIDPrivateKey: getEnv("VAPID_PRIVATE_KEY", ""),
		VAPIDSubject:    getEnv("VAPID_SUBJECT", "mailto:contact@sect.app"),

		// Firebase Cloud Messaging (FCM) for mobile push.
		FirebaseProjectID:         getEnv("FIREBASE_PROJECT_ID", ""),
		FirebaseServiceAccountKey: getEnv("FIREBASE_SERVICE_ACCOUNT_KEY", ""),

		// SECT-NOTIF-TELEGRAM-1 : canal 7 — bot Telegram partagé.
		TelegramBotToken:      getEnv("TELEGRAM_BOT_TOKEN", ""),
		TelegramWebhookSecret: getEnv("TELEGRAM_WEBHOOK_SECRET", ""),
		TelegramWebhookURL:    getEnv("TELEGRAM_WEBHOOK_URL", ""),

		// ADR-0012 (monitoring P5) — alerting externe.
		SlackWebhookURL: getEnv("SLACK_WEBHOOK_URL", ""),
		AlertingEmailTo: getEnv("ALERTING_EMAIL_TO", ""),
		// SECT-MONITORING-DISCORD-1 : canal principal de l'alerting.
		DiscordWebhookURL: getEnv("DISCORD_WEBHOOK_URL", ""),

		// ADR-0015 (SECT-HONEYTOKEN-1) : honeytokens (vide = désactivé).
		HoneytokensRaw: getEnv("HONEYTOKENS", ""),

		// SECT-OCI-HYBRID-1 : workers de fond activés par défaut.
		WorkersEnabled: getEnvBool("WORKERS_ENABLED", true),

		// SECT-RUST-WORKER-1 : file jobs PostgreSQL → worker Rust.
		// Défaut false (Render standby et dev locaux inchangés —
		// seed-once sur la VM2 par deploy-oci.yml).
		UseRustWorker: getEnvBool("USE_RUST_WORKER", false),

		// SECT-RUST-WORKER-RESILIENCE-1 : seuils du disjoncteur de délégation.
		// Valeurs nulles = défauts de jobs.DelegationOptions.withDefaults.
		RustBreakerConsecutiveFailures: getEnvUint("RUST_BREAKER_CONSECUTIVE_FAILURES"),
		RustBreakerWindowFailPct:       getEnvFloat("RUST_BREAKER_WINDOW_FAIL_PCT"),
		RustBreakerWindow:              getEnvDuration("RUST_BREAKER_WINDOW"),
		RustBreakerOpenTimeout:         getEnvDuration("RUST_BREAKER_OPEN_TIMEOUT"),
		RustWorkerStall:                getEnvDuration("RUST_WORKER_STALL"),
		RustProbeTTL:                   getEnvDuration("RUST_PROBE_TTL"),

		// SECT-PERF-1 : corrections IA sur file DURABLE (défaut false —
		// comportement inchangé ; activé sur VM2 après validation).
		UseJobsCorrection: getEnvBool("USE_JOBS_CORRECTION", false),

		// ADR-0013 §6 Phase 3 — feature flag lectures analytiques
		// réplique locale (vide = OFF, cf. doc du champ).
		ReplicaDatabaseURL: getEnv("REPLICA_DATABASE_URL", ""),

		// SECT-INFRA-MONITOR-1 : monitoring d'infrastructure.
		InfraBackupStateDir: getEnv("SECT_BACKUP_STATE_DIR", "/state/backup"),
		NeonAPIKey:          getEnv("NEON_API_KEY", ""),
		NeonProjectID:       getEnv("NEON_PROJECT_ID", ""),
	}

	// Parse CORS origins (comma-separated)
	corsRaw := getEnv("CORS_ORIGINS", "https://sect-app.vercel.app")
	cfg.CORSAllowedOrigins = strings.Split(corsRaw, ",")

	// Validate required
	if cfg.DatabaseURL == "" {
		return nil, fmt.Errorf("NEON_DATABASE_URL is required")
	}
	// SECT-AUDIT-2026-12 (M1) : durcissement JWT_SECRET.
	// Avant : le secret par défaut « dev-secret-change-me » était accepté
	// dans TOUT environnement ≠ « production » exactement (staging, prod,
	// environnement oublié → défaut « development ») → forge de JWT ADMIN
	// arbitraires = compromission totale (contournement RLS via claims).
	// Après : fail-closed —
	//   - « development » explicite uniquement : fallback dev toléré
	//     (mais longueur minimale quand même pour les habitudes locales) ;
	//   - tout autre environnement : secret requis, ≥ 32 caractères, et
	//     jamais une valeur connue-faible.
	if cfg.JWTSecret == "" {
		if cfg.Environment == "development" {
			cfg.JWTSecret = "dev-secret-change-me"
		} else {
			return nil, fmt.Errorf("JWT_SECRET is required when ENVIRONMENT=%q", cfg.Environment)
		}
	}
	if cfg.Environment != "development" {
		if len(cfg.JWTSecret) < 32 {
			return nil, fmt.Errorf("JWT_SECRET trop court (%d chars) : minimum 32 caractères requis (environnement %q)", len(cfg.JWTSecret), cfg.Environment)
		}
		if cfg.JWTSecret == "dev-secret-change-me" {
			return nil, fmt.Errorf("JWT_SECRET ne doit jamais être la valeur de développement en environnement %q", cfg.Environment)
		}
	}

	// SECT-AUDIT-2026-12 (M2) : refuser un CORS wildcard en production.
	// La lib go-chi/cors émet simultanément Allow-Origin:* et
	// Allow-Credentials:true — configuration interdite par la spec CORS
	// et par les navigateurs, signe d'une erreur de configuration.
	for _, o := range cfg.CORSAllowedOrigins {
		if strings.TrimSpace(o) == "*" && cfg.Environment == "production" {
			return nil, fmt.Errorf("CORS_ORIGINS contient \"*\" : interdit en production (AllowCredentials=true)")
		}
	}

	return cfg, nil
}

func getEnv(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}

// getEnvBool lit une variable booléenne. Valeurs acceptées pour true :
// "true", "1", "yes", "on" (insensible à la casse). Tout le reste = false.
// SECT-OCI-HYBRID-1 (WORKERS_ENABLED) — défaut géré par l'appelant.
func getEnvBool(key string, fallback bool) bool {
	raw := os.Getenv(key)
	if raw == "" {
		return fallback
	}
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "true", "1", "yes", "on":
		return true
	case "false", "0", "no", "off":
		return false
	default:
		fmt.Printf("[config] %s invalide (%q) → défaut %v\n", key, raw, fallback)
		return fallback
	}
}

// SECT-RUST-WORKER-RESILIENCE-1 : lecteurs optionnels — variable absente
// ou vide → valeur nulle (le défaut vit dans jobs.DelegationOptions, UNE
// seule source) ; valeur présente mais invalide → avertit et garde le
// défaut (jamais un démarrage refusé pour un seuil de disjoncteur).
func getEnvUint(key string) uint32 {
	raw := strings.TrimSpace(os.Getenv(key))
	if raw == "" {
		return 0
	}
	v, err := strconv.ParseUint(raw, 10, 32)
	if err != nil {
		fmt.Printf("[config] %s invalide (%q) → défaut\n", key, raw)
		return 0
	}
	return uint32(v)
}

func getEnvFloat(key string) float64 {
	raw := strings.TrimSpace(os.Getenv(key))
	if raw == "" {
		return 0
	}
	v, err := strconv.ParseFloat(raw, 64)
	if err != nil {
		fmt.Printf("[config] %s invalide (%q) → défaut\n", key, raw)
		return 0
	}
	return v
}

// getEnvDuration accepte la syntaxe Go ("90s", "2m", "1h30m").
func getEnvDuration(key string) time.Duration {
	raw := strings.TrimSpace(os.Getenv(key))
	if raw == "" {
		return 0
	}
	v, err := time.ParseDuration(raw)
	if err != nil || v <= 0 {
		fmt.Printf("[config] %s invalide (%q) → défaut\n", key, raw)
		return 0
	}
	return v
}

// getSessionIdleTimeout lit SESSION_IDLE_MINUTES (défaut 60, 0 = désactivé).
// Valeurs invalides (non numériques, négatives) → fallback 60 min + warning.
func getSessionIdleTimeout() time.Duration {
	raw := os.Getenv("SESSION_IDLE_MINUTES")
	if raw == "" {
		return 60 * time.Minute
	}
	minutes, err := strconv.Atoi(raw)
	if err != nil || minutes < 0 {
		fmt.Printf("[config] SESSION_IDLE_MINUTES invalide (%q) → défaut 60 min\n", raw)
		return 60 * time.Minute
	}
	return time.Duration(minutes) * time.Minute
}
