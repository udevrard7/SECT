// SECT worker Rust — point d'entrée (SECT-RUST-WORKER-1, ADR-0014).
//
// Boucle : claim → process (transaction dédiée, timeout) → finalize ; vidage
// en rafale tant que des jobs sont disponibles ; sinon sommeil jusqu'au
// prochain tick aligné (cadence adaptative ADR-0013 §11.4 — mêmes planchers
// nocturnes/jour que les workers Go : le compute Neon peut suspendre).
// SIGTERM/SIGINT : arrêt propre après le job en cours (systemd Restart=always,
// TimeoutStopSec=180 — cf. deploy/oci/sect-worker.service).
mod cadence;
mod config;
mod db;
mod document;
mod handlers;
mod similarity;

use chrono::Utc;
use std::time::{Duration, Instant};
use tokio::signal::unix::{signal, SignalKind};

use config::Config;
use db::{ClaimedJob, Db};
use similarity::JobOutcome;

/// SECT-RUST-WORKER-2 : types de jobs traités par CE worker Rust — le claim
/// (db.rs claim_next) ne porte QUE sur cette liste : les autres types (ex
/// 'document.analyze', consommé par le worker Go doc_analyzer) restent
/// 'pending' pour leur consommateur légitime. À maintenir EN PHASE avec
/// handlers.rs (chaque type y a son handler + son contrat de payload).
const RUST_HANDLED_TYPES: &[&str] = &["similarity.epreuve", "document.extract", "rust.echo"];

fn stamp() -> String {
    Utc::now().format("%Y-%m-%dT%H:%M:%S%.3fZ").to_string()
}

fn log_info(msg: &str) {
    println!("[{}] [info] {msg}", stamp());
}

fn log_err(msg: &str) {
    eprintln!("[{}] [error] {msg}", stamp());
}

/// Résultat d'une tentative d'exécution d'un job claimé.
enum RunOutcome {
    /// Le handler a rendu son verdict (commit/rollback métier déjà géré).
    Verdict(JobOutcome),
    /// Défaillance d'infrastructure (connexion/claims/timeout) — la connexion
    /// est reset par l'appelant, le job reste 'processing' → reaper.
    Infra(String),
}

/// Exécute UN job dans SA transaction (claims RLS + handler + commit si
/// succès / rollback sinon). Isolé en fonction : les borrows client↔Db
/// se terminent au retour, la boucle peut ensuite finaliser via &mut Db.
async fn run_one(database: &mut Db, job: &ClaimedJob, timeout: Duration) -> RunOutcome {
    let client = match database.client().await {
        Ok(c) => c,
        Err(e) => return RunOutcome::Infra(e),
    };
    let tx = match client.transaction().await {
        Ok(t) => t,
        Err(e) => return RunOutcome::Infra(format!("process {} : begin : {e}", job.id)),
    };
    let mut tx = tx;
    if let Err(e) = Db::set_claims(&mut tx).await {
        let _ = tx.rollback().await;
        return RunOutcome::Infra(format!("process {} : claims : {e}", job.id));
    }
    let run = handlers::run(&mut tx, &job.job_type, &job.payload);
    match tokio::time::timeout(timeout, run).await {
        Ok(verdict) => {
            // Succès → COMMIT métier AVANT finalize (l'effet métier survit
            // même si le finalize échoue ; reaper + ON CONFLICT = idempotent).
            if matches!(verdict, JobOutcome::Success) {
                if let Err(e) = tx.commit().await {
                    return RunOutcome::Infra(format!("process {} : commit : {e}", job.id));
                }
            } else {
                let _ = tx.rollback().await;
            }
            RunOutcome::Verdict(verdict)
        }
        Err(_) => {
            let _ = tx.rollback().await;
            RunOutcome::Infra(format!(
                "job {} timeout après {timeout:?} — le reaper le réarmera",
                job.id
            ))
        }
    }
}

#[tokio::main]
async fn main() {
    let cfg = match Config::from_env() {
        Ok(c) => c,
        Err(e) => {
            eprintln!("[{}] [error] configuration invalide : {e}", stamp());
            std::process::exit(1);
        }
    };
    log_info(&format!(
        "sect-worker (worker-rs) démarré — job_timeout={:?}s stuck_minutes={} poll={:?} nuit={}h-{}h offset=+{}s",
        cfg.job_timeout.as_secs(),
        cfg.stuck_minutes,
        cfg.base_poll,
        cfg.night_start_hour,
        cfg.night_end_hour,
        cfg.tz_offset_secs
    ));

    let mut database = Db::new(&cfg.database_url);
    let handled_types: Vec<String> = RUST_HANDLED_TYPES.iter().map(|s| s.to_string()).collect();
    match database.queue_stats().await {
        Ok(stats) => log_info(&format!("file jobs : {stats}")),
        Err(e) => log_info(&format!("file jobs inaccessible (cycle 1) : {e}")),
    }

    let mut sigterm = match signal(SignalKind::terminate()) {
        Ok(s) => s,
        Err(e) => {
            eprintln!("[{}] [error] signal SIGTERM : {e}", stamp());
            std::process::exit(1);
        }
    };
    let mut sigint = match signal(SignalKind::interrupt()) {
        Ok(s) => s,
        Err(e) => {
            eprintln!("[{}] [error] signal SIGINT : {e}", stamp());
            std::process::exit(1);
        }
    };

    let mut last_purge = Instant::now();
    loop {
        // ── Reaper (chaque cycle) + purge opportuniste (heure) ──
        match database.reaper(cfg.stuck_minutes).await {
            Ok(n) if n > 0 => {
                log_info(&format!("reaper : {n} job(s) 'processing' orphelin(s) repassé(s) en 'pending'"))
            }
            Ok(_) => {}
            Err(e) => {
                log_err(&e);
                database.reset();
            }
        }
        if last_purge.elapsed() >= Duration::from_secs(3600) {
            match database.purge_done(7).await {
                Ok(n) if n > 0 => log_info(&format!("purge : {n} job(s) 'done' > 7 j supprimé(s)")),
                Ok(_) => {}
                Err(e) => log_err(&e),
            }
            last_purge = Instant::now();
        }

        // ── Vidage en rafale : tant qu'il y a un job, on enchaîne ──
        let mut processed: u64 = 0;
        loop {
            let job = match database.claim_next(&cfg.worker_id, &handled_types).await {
                Ok(j) => j,
                Err(e) => {
                    log_err(&e);
                    database.reset();
                    break;
                }
            };
            let Some(job) = job else { break }; // file vide

            log_info(&format!(
                "job {} [{}] claimé (tentative {}/{})",
                job.id, job.job_type, job.attempts, job.max_attempts
            ));

            match run_one(&mut database, &job, cfg.job_timeout).await {
                RunOutcome::Verdict(JobOutcome::Success) => {
                    match database.complete_job(&job.id).await {
                        Ok(()) => {
                            log_info(&format!("job {} [{}] → done", job.id, job.job_type));
                            processed += 1;
                        }
                        Err(e) => {
                            log_err(&e);
                            database.reset();
                        }
                    }
                }
                RunOutcome::Verdict(JobOutcome::Permanent(msg)) => {
                    if let Err(e) = database.fail_job(&job, &msg, true).await {
                        log_err(&e);
                        database.reset();
                    }
                }
                RunOutcome::Verdict(JobOutcome::Retryable(msg)) => {
                    if let Err(e) = database.fail_job(&job, &msg, false).await {
                        log_err(&e);
                        database.reset();
                    }
                }
                RunOutcome::Infra(msg) => {
                    log_err(&msg);
                    database.reset();
                    break;
                }
            }
        }
        if processed > 0 {
            log_info(&format!("cycle : {processed} job(s) traité(s)"));
        }

        // ── Sommeil jusqu'au prochain tick aligné (ou arrêt propre) ──
        let next = cadence::next_tick(&cfg, Utc::now());
        let wait = (next - Utc::now())
            .to_std()
            .unwrap_or(Duration::from_secs(1))
            .max(Duration::from_millis(250));
        tokio::select! {
            _ = tokio::time::sleep(wait) => {}
            _ = sigterm.recv() => {
                log_info("SIGTERM — arrêt propre (jobs en file conservés, reprise au redémarrage)");
                break;
            }
            _ = sigint.recv() => {
                log_info("SIGINT — arrêt propre");
                break;
            }
        }
    }
    log_info("sect-worker arrêté");
}
