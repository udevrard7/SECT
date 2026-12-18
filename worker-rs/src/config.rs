// SECT worker Rust — configuration d'environnement (SECT-RUST-WORKER-1).
//
// Convention de la maison : tout est OPTIONNEL sauf DATABASE_URL, défauts =
// comportement sobre ; les variables de cadence nocturne portent les MÊMES
// noms que le Go (ADR-0013 §11.4 — WORKER_NIGHT_*, WORKER_DAY_MIN_INTERVAL)
// pour être pilotées par le même sect.env sans duplication.
use std::env;

/// Durée au format Go ("5s", "15m", "1h30m") — même sémantique que le
/// getEnvDuration de internal/db/db.go, pour rester lisible dans sect.env.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct GoDuration(pub std::time::Duration);

impl GoDuration {
    pub fn parse(s: &str) -> Option<Self> {
        let mut total = std::time::Duration::ZERO;
        let mut num = String::new();
        let mut unit = String::new();
        let mut matched = false;
        for c in s.chars() {
            if c.is_ascii_digit() {
                if !unit.is_empty() {
                    total += unit_part(&num, &unit)?;
                    num.clear();
                    unit.clear();
                }
                num.push(c);
            } else {
                unit.push(c);
                if matches!(c, 'h' | 'm' | 's') {
                    total += unit_part(&num, &unit)?;
                    num.clear();
                    unit.clear();
                    matched = true;
                }
            }
        }
        if !num.is_empty() || !unit.is_empty() {
            total += unit_part(&num, &unit)?;
            matched = true;
        }
        if !matched {
            return None;
        }
        Some(GoDuration(total))
    }
}

fn unit_part(num: &str, unit: &str) -> Option<std::time::Duration> {
    let n: u64 = num.parse().ok()?;
    let d = match unit.trim() {
        "h" => std::time::Duration::from_secs(n * 3600),
        "m" => std::time::Duration::from_secs(n * 60),
        "s" => std::time::Duration::from_secs(n),
        _ => return None,
    };
    Some(d)
}

fn env_str(key: &str, default: &str) -> String {
    env::var(key).unwrap_or_else(|_| default.to_string())
}

fn env_bool(key: &str, default: bool) -> bool {
    match env::var(key) {
        Ok(v) => match v.trim().to_ascii_lowercase().as_str() {
            "true" | "1" | "yes" | "on" => true,
            "false" | "0" | "no" | "off" => false,
            _ => {
                eprintln!("[config] {key} invalide ({v:?}) → défaut {default}");
                default
            }
        },
        Err(_) => default,
    }
}

fn env_i32(key: &str, default: i32) -> i32 {
    env::var(key)
        .ok()
        .and_then(|v| v.trim().parse().ok())
        .unwrap_or(default)
}

fn env_duration(key: &str, default: &str) -> std::time::Duration {
    let raw = env_str(key, default);
    match GoDuration::parse(&raw) {
        Some(d) => d.0,
        None => {
            eprintln!("[config] {key} invalide ({raw:?}) → défaut {default}");
            GoDuration::parse(default).map(|d| d.0).unwrap_or_default()
        }
    }
}

/// Décalage UTC (secondes) des TZ supportées — la VM2 (Marseille) et les
/// utilisateurs (Côte d'Ivoire) partagent UTC+0 hors DST ; table minimale
/// volontaire (pas de chrono-tz : base TZ embarquée inutile pour 2 fuseaux).
/// TZ inconnue → UTC + warning (comportement conservateur = fenêtres
/// nocturnes évaluées en UTC, sans jamais désactiver le plancher).
fn tz_offset_secs(tz: &str) -> i64 {
    match tz.trim() {
        "" | "UTC" | "UTC+0" | "Africa/Abidjan" | "Etc/UTC" => 0,
        "Europe/Paris" | "Europe/Marseille" => 3600,
        other => {
            eprintln!(
                "[config] WORKER_NIGHT_TZ={other:?} non supporté (table minimale) → UTC+0 ; \
                 ajuster WORKER_NIGHT_TZ_UTC_OFFSET (secondes) si besoin"
            );
            env::var("WORKER_NIGHT_TZ_UTC_OFFSET")
                .ok()
                .and_then(|v| v.trim().parse().ok())
                .unwrap_or(0)
        }
    }
}

#[derive(Debug, Clone)]
pub struct Config {
    /// DSN Neon (pooler sect_app — sslmode=require). Requis.
    pub database_url: String,
    /// Identité du claim (colonne lockedBy) — diagnostic dans la table jobs.
    pub worker_id: String,
    /// Timeout d'exécution d'un job (backstop — cf. finalize/reaper).
    pub job_timeout: std::time::Duration,
    /// Jobs 'processing' orphelins plus vieux que ça → reaper reset 'pending'.
    pub stuck_minutes: i32,
    // ── Cadence (ADR-0013 §11.4 — mêmes noms d'env que le Go) ──
    pub base_poll: std::time::Duration,
    pub night_enabled: bool,
    pub night_start_hour: u32,
    pub night_end_hour: u32,
    pub tz_offset_secs: i64,
    pub night_min_interval: std::time::Duration,
    pub day_min_interval: std::time::Duration,
}

impl Config {
    pub fn from_env() -> Result<Self, String> {
        let database_url = env::var("DATABASE_URL")
            .or_else(|_| env::var("NEON_DATABASE_URL"))
            .map_err(|_| "DATABASE_URL (ou NEON_DATABASE_URL) requis — sect.env NEON_DATABASE_URL".to_string())?;
        let worker_id = env_str(
            "WORKER_ID",
            &format!("sect-worker-rs@{}", env_str("HOSTNAME", "vm")),
        );
        Ok(Config {
            database_url,
            worker_id,
            job_timeout: std::time::Duration::from_secs(env_i32("WORKER_JOB_TIMEOUT_SECS", 300) as u64),
            stuck_minutes: env_i32("WORKER_STUCK_MINUTES", 20),
            base_poll: env_duration("WORKER_RUST_POLL_INTERVAL", "5s"),
            night_enabled: env_bool("WORKER_NIGHT_ENABLED", true),
            night_start_hour: env_i32("WORKER_NIGHT_START_HOUR", 22) as u32,
            night_end_hour: env_i32("WORKER_NIGHT_END_HOUR", 6) as u32,
            tz_offset_secs: tz_offset_secs(&env_str("WORKER_NIGHT_TZ", "Africa/Abidjan")),
            night_min_interval: env_duration("WORKER_NIGHT_MIN_INTERVAL", "15m"),
            day_min_interval: env_duration("WORKER_DAY_MIN_INTERVAL", "0s"),
        })
    }
}
