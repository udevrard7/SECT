// SECT worker Rust — couche PostgreSQL (SECT-RUST-WORKER-1).
//
// Une SEULE connexion client (traitement séquentiel — la VM2 est volontairement
// modeste ; le débit vient du vidage en rafale, pas du parallélisme). Chaque
// opération s'exécute en TRANSACTION avec les claims RLS posés en tête, à
// l'identique du Go (internal/db/db.go SetClaimsTx : SET LOCAL
// app.claims.user_id='system-worker' + app.claims.role='ADMIN' — les policies
// is_system() des tables worker laissent passer, cf. 000074/000108).
//
// Sémantique des transactions (3 phases délibérées, cf. ADR-0014) :
//   1. CLAIM   : UPDATE ... WHERE id = (SELECT ... FOR UPDATE SKIP LOCKED)
//                → 'processing' + attempts+1 + verrou lockedAt/lockedBy ;
//   2. PROCESS : handler métier dans SA PROPRE transaction (rollback en cas
//                d'erreur → AUCUN effet partiel) ;
//   3. FINALIZE: 'done' / 'failed' / retour 'pending' avec backoff.
// Un crash entre 1 et 3 laisse un job 'processing' orphelin → le REAPER le
// repasse en 'pending' après WORKER_STUCK_MINUTES (même mécanique que les
// RecoverInterruptedJobs des workers Go).
//
// Reconnexion paresseuse : une erreur de cycle ferme la connexion ; le cycle
// suivant se reconnecte. La file EST la source de vérité — jamais de perte.
use serde_json::Value;
use tokio_postgres::Transaction;
use tokio_postgres_rustls::MakeRustlsConnect;

/// Un job claimé, prêt à être exécuté.
#[derive(Debug, Clone)]
pub struct ClaimedJob {
    pub id: String,
    pub job_type: String,
    pub payload: Value,
    pub attempts: i32,
    pub max_attempts: i32,
}

/// Backoff linéaire d'un retry : 30 s × tentative (tentative 0 ou 1 → 30 s),
/// plafonné à 600 s (10 min). Fonction pure — testée sans base (SECT-RUST-
/// WORKER-RESILIENCE-1, tâche 5). Tentative 0 (job jamais claimé) est traité
/// comme la tentative 1 : un délai nul serait un spin.
pub fn backoff_secs(attempts: i32) -> i64 {
    (attempts.max(1) as i64 * 30).min(600)
}

/// Décision d'abandon : erreur PERMANENTE, ou tentatives épuisées
/// (attempts ≥ maxAttempts — attempts est incrémenté AU claim). Sinon le
/// job retourne en 'pending' avec backoff. Fonction pure — testée sans base.
pub fn should_give_up(job: &ClaimedJob, permanent: bool) -> bool {
    permanent || job.attempts >= job.max_attempts
}

/// Connexion + reconnexion paresseuse.
pub struct Db {
    url: String,
    client: Option<tokio_postgres::Client>,
}

/// Retire les paramètres de requête que tokio-postgres ne connaît pas
/// (channel_binding) en préservant les autres (sslmode).
fn normalize_dsn(raw: &str) -> String {
    if !raw.contains("channel_binding") {
        return raw.to_string();
    }
    let (base, query) = match raw.split_once('?') {
        Some((b, q)) => (b, q),
        None => return raw.to_string(),
    };
    let kept: Vec<&str> = query
        .split('&')
        .filter(|kv| {
            let key = kv.split('=').next().unwrap_or("");
            let known = matches!(key, "sslmode" | "sslcert" | "sslrootcert" | "sslnegotiation" | "user" | "password" | "dbname" | "application_name" | "options");
            if !known {
                eprintln!("[db] DSN : paramètre {key:?} non supporté par tokio-postgres → retiré");
            }
            known
        })
        .collect();
    if kept.is_empty() {
        base.to_string()
    } else {
        format!("{base}?{}", kept.join("&"))
    }
}

impl Db {
    /// `database_url` : DSN brut de sect.env (NEON_DATABASE_URL). Normalisation :
    /// `channel_binding` est supporté par pgx (Go) mais pas par tokio-postgres
    /// (rustls n'expose pas l'exporter SCRAM) → paramètre retiré silencieusement
    /// pour garder le MÊME sect.env exploitable par Go et Rust (sslmode=require
    /// conservé : TLS obligatoire).
    pub fn new(database_url: &str) -> Self {
        Db { url: normalize_dsn(database_url), client: None }
    }

    /// Ferme la connexion courante (cycle suivant = reconnexion).
    pub fn reset(&mut self) {
        self.client = None;
    }

    #[allow(deprecated)] // builder() choisit l'unique provider activé (ring) — voulu
    fn make_tls() -> MakeRustlsConnect {
        // sslmode=require : rustls + racines webpki (Neon = chaînes publiques).
        // Provider ring exclusif (cross-compile amd64+arm64 maîtrisée en CI).
        let mut roots = rustls::RootCertStore::empty();
        roots.extend(webpki_roots::TLS_SERVER_ROOTS.iter().cloned());
        let config = rustls::ClientConfig::builder()
            .with_root_certificates(roots)
            .with_no_client_auth();
        MakeRustlsConnect::new(config)
    }

    /// Connecte si nécessaire. Échec → Err (le cycle appelant dort jusqu'au
    /// prochain tick — jamais de boucle de reconnexion bloquante : SIGTERM
    /// reste traité entre les cycles).
    pub async fn client(&mut self) -> Result<&mut tokio_postgres::Client, String> {
        if self.client.is_none() {
            let (client, connection) =
                tokio_postgres::connect(&self.url, Self::make_tls())
                    .await
                    .map_err(|e| format!("connexion Postgres : {e}"))?;
            tokio::spawn(async move {
                if let Err(e) = connection.await {
                    eprintln!("[db] connexion Postgres terminée : {e}");
                }
            });
            self.client = Some(client);
        }
        Ok(self.client.as_mut().expect("client présent"))
    }

    /// Claims RLS — IDENTIQUE au Go (SetClaimsTx). Sans ça, deny-by-default
    /// sous sect_app (RLS-ACTUAL-SWITCH-1).
    pub async fn set_claims(tx: &mut Transaction<'_>) -> Result<(), tokio_postgres::Error> {
        for stmt in [
            "SET LOCAL app.claims.user_id = 'system-worker'",
            "SET LOCAL app.claims.role = 'ADMIN'",
        ] {
            tx.execute(stmt, &[]).await?;
        }
        Ok(())
    }

    /// CLAIM : un job 'pending' arrivé à échéance (priorité puis ancienneté),
    /// atomiquement passé en 'processing' (FOR UPDATE SKIP LOCKED — pattern
    /// multi-instance du promotion_worker.go §13).
    ///
    /// SECT-RUST-WORKER-2 : le claim ne porte QUE sur les types que CE worker
    /// sait traiter — les autres types (ex 'document.analyze', consommé par
    /// le worker Go doc_analyzer) restent 'pending' pour leur consommateur
    /// légitime (chaque consommateur filtre par type : jamais de claim
    /// croisé). La liste vit dans RUST_HANDLED_TYPES (main.rs) — tenir à
    /// jour en même temps que handlers.rs (contrat par type de job).
    pub async fn claim_next(&mut self, worker_id: &str, types: &[String]) -> Result<Option<ClaimedJob>, String> {
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("claim : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("claim : claims : {e}"));
        }
        let row = tx
            .query_one(
                r#"
                UPDATE "jobs" SET
                    "status" = 'processing',
                    "attempts" = "attempts" + 1,
                    "lockedAt" = CURRENT_TIMESTAMP,
                    "lockedBy" = $1,
                    "startedAt" = CURRENT_TIMESTAMP,
                    "updatedAt" = CURRENT_TIMESTAMP
                WHERE "id" = (
                    SELECT "id" FROM "jobs"
                    WHERE "status" = 'pending'
                      AND "type" = ANY($2)
                      AND "runAfter" <= CURRENT_TIMESTAMP
                    ORDER BY "priority" ASC, "createdAt" ASC
                    LIMIT 1
                    FOR UPDATE SKIP LOCKED
                )
                RETURNING "id", "type", "payload", "attempts", "maxAttempts"
                "#,
                &[&worker_id, &types],
            )
            .await;
        match row {
            Ok(r) => {
                let job = ClaimedJob {
                    id: r.get::<_, String>(0),
                    job_type: r.get::<_, String>(1),
                    payload: r.get::<_, Value>(2),
                    attempts: r.get::<_, i32>(3),
                    max_attempts: r.get::<_, i32>(4),
                };
                tx.commit().await.map_err(|e| format!("claim : commit : {e}"))?;
                Ok(Some(job))
            }
            Err(_) => {
                // Pas de ligne = file vide (ou doublon verrouillé) : cas nominal.
                tx.rollback().await.map_err(|e| format!("claim : rollback : {e}"))?;
                Ok(None)
            }
        }
    }

    /// FINALIZE OK : 'done' + horodatage de fin.
    pub async fn complete_job(&mut self, job_id: &str) -> Result<(), String> {
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("complete : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("complete : claims : {e}"));
        }
        let n = tx
            .execute(
                r#"UPDATE "jobs" SET "status" = 'done', "finishedAt" = CURRENT_TIMESTAMP,
                        "lastError" = NULL, "updatedAt" = CURRENT_TIMESTAMP
                   WHERE "id" = $1"#,
                &[&job_id],
            )
            .await
            .map_err(|e| format!("complete : {e}"))?;
        tx.commit().await.map_err(|e| format!("complete : commit : {e}"))?;
        if n == 0 {
            eprintln!("[db] complete : job {job_id} introuvable (reaper ?)");
        }
        Ok(())
    }

    /// FINALIZE KO : 'failed' définitif (erreur permanente ou tentatives
    /// épuisées) OU retour 'pending' avec backoff_secs(attempts).
    pub async fn fail_job(&mut self, job: &ClaimedJob, err: &str, permanent: bool) -> Result<(), String> {
        let give_up = should_give_up(job, permanent);
        let backoff_secs = backoff_secs(job.attempts);
        let status_sql = if give_up {
            "'failed', \"finishedAt\" = CURRENT_TIMESTAMP"
        } else {
            "'pending'"
        };
        let run_after_sql = if give_up {
            "\"runAfter\" = CURRENT_TIMESTAMP".to_string()
        } else {
            format!("\"runAfter\" = CURRENT_TIMESTAMP + INTERVAL '{backoff_secs} seconds'")
        };
        let sql = format!(
            r#"UPDATE "jobs" SET "status" = {status_sql}, {run_after_sql},
                    "lastError" = $2, "updatedAt" = CURRENT_TIMESTAMP
               WHERE "id" = $1"#,
        );
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("fail : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("fail : claims : {e}"));
        }
        let _n = tx
            .execute(&sql, &[&job.id, &err])
            .await
            .map_err(|e| format!("fail : {e}"))?;
        tx.commit().await.map_err(|e| format!("fail : commit : {e}"))?;
        if give_up {
            eprintln!("[jobs] job {} → FAILED ({} tentatives) : {}", job.id, job.attempts, err);
        } else {
            eprintln!("[jobs] job {} → retry {}/{} dans {backoff_secs}s : {}",
                job.id, job.attempts, job.max_attempts, err);
        }
        Ok(())
    }

    /// REAPER : jobs 'processing' orphelins (worker mort/suspendu, job
    /// interrompu entre claim et finalize) → repassés 'pending'.
    /// Retourne le nombre de jobs ressuscités (0 = silencieux).
    pub async fn reaper(&mut self, stuck_minutes: i32) -> Result<u64, String> {
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("reaper : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("reaper : claims : {e}"));
        }
        let n = tx
            .execute(
                r#"UPDATE "jobs" SET "status" = 'pending', "lockedAt" = NULL,
                        "lockedBy" = NULL, "updatedAt" = CURRENT_TIMESTAMP
                   WHERE "status" = 'processing'
                     AND "lockedAt" < CURRENT_TIMESTAMP - ($1::INT * INTERVAL '1 minute')"#,
                &[&stuck_minutes],
            )
            .await
            .map_err(|e| format!("reaper : {e}"))?;
        tx.commit().await.map_err(|e| format!("reaper : commit : {e}"))?;
        Ok(n)
    }

    /// Purge opportuniste : 'done' > 7 jours (index jobs_purge_idx) — lancée
    /// une fois par heure côté main, garde la table petite.
    pub async fn purge_done(&mut self, days: i32) -> Result<u64, String> {
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("purge : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("purge : claims : {e}"));
        }
        let n = tx
            .execute(
                r#"DELETE FROM "jobs"
                   WHERE "status" = 'done'
                     AND "finishedAt" < CURRENT_TIMESTAMP - ($1::INT * INTERVAL '1 day')"#,
                &[&days],
            )
            .await
            .map_err(|e| format!("purge : {e}"))?;
        tx.commit().await.map_err(|e| format!("purge : commit : {e}"))?;
        Ok(n)
    }

    /// File d'attente par statut (log de démarrage — visibilité exploitation).
    /// NB : sous claims system (RLS jobs_all_system — une lecture directe
    /// sans claims verrait 0 ligne, deny-by-default sous sect_app).
    pub async fn queue_stats(&mut self) -> Result<String, String> {
        let client = self.client().await?;
        let tx = client.transaction().await.map_err(|e| format!("stats : begin : {e}"))?;
        let mut tx = tx;
        if let Err(e) = Self::set_claims(&mut tx).await {
            let _ = tx.rollback().await;
            return Err(format!("stats : claims : {e}"));
        }
        let row = tx
            .query_one(
                r#"SELECT
                     COUNT(*) FILTER (WHERE "status" = 'pending'),
                     COUNT(*) FILTER (WHERE "status" = 'processing'),
                     COUNT(*) FILTER (WHERE "status" = 'done'),
                     COUNT(*) FILTER (WHERE "status" = 'failed')
                   FROM "jobs""#,
                &[],
            )
            .await
            .map_err(|e| format!("stats : {e}"))?;
        tx.commit().await.map_err(|e| format!("stats : commit : {e}"))?;
        Ok(format!(
            "pending={} processing={} done={} failed={}",
            row.get::<_, i64>(0),
            row.get::<_, i64>(1),
            row.get::<_, i64>(2),
            row.get::<_, i64>(3)
        ))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn job(attempts: i32, max_attempts: i32) -> ClaimedJob {
        ClaimedJob {
            id: "job-test".into(),
            job_type: "rust.echo".into(),
            payload: serde_json::json!({}),
            attempts,
            max_attempts,
        }
    }

    // SECT-RUST-WORKER-RESILIENCE-1 (tâche 5) — calcul du backoff : linéaire
    // 30 s × tentative, jamais en dessous de 30 s, plafond 600 s.
    #[test]
    fn backoff_lineaire_30s_par_tentative() {
        assert_eq!(backoff_secs(1), 30);
        assert_eq!(backoff_secs(2), 60);
        assert_eq!(backoff_secs(5), 150);
        assert_eq!(backoff_secs(20), 600);
    }

    #[test]
    fn backoff_jamais_zero_ni_negatif() {
        assert_eq!(
            backoff_secs(0),
            30,
            "tentative 0 = tentative 1 (pas de spin)"
        );
        assert_eq!(backoff_secs(-3), 30, "valeur aberrante → plancher 30 s");
    }

    #[test]
    fn backoff_plafonne_a_10_minutes() {
        assert_eq!(backoff_secs(21), 600);
        assert_eq!(backoff_secs(1000), 600);
    }

    #[test]
    fn abandon_sur_erreur_permanente_meme_a_la_premiere_tentative() {
        assert!(should_give_up(&job(1, 3), true));
    }

    #[test]
    fn abandon_quand_les_tentatives_sont_epuisees() {
        assert!(!should_give_up(&job(1, 3), false), "1/3 → retry");
        assert!(!should_give_up(&job(2, 3), false), "2/3 → retry");
        assert!(should_give_up(&job(3, 3), false), "3/3 → failed");
        assert!(
            should_give_up(&job(4, 3), false),
            "au-delà → failed (défense)"
        );
    }

    #[test]
    fn abandon_si_max_attempts_incoherent() {
        // maxAttempts 0 ou négatif (ligne corrompue) : jamais de boucle infinie.
        assert!(should_give_up(&job(1, 0), false));
        assert!(should_give_up(&job(1, -1), false));
    }

    #[test]
    fn normalize_dsn_retire_channel_binding_et_garde_le_reste() {
        // DSN Neon de sect.env : pgx (Go) comprend channel_binding,
        // tokio-postgres (rustls) non — retiré, sslmode conservé (TLS obligatoire).
        let raw = "postgresql://u:p@host.neon.tech/db?sslmode=require&channel_binding=require&application_name=sect";
        let n = normalize_dsn(raw);
        assert!(!n.contains("channel_binding"), "{n}");
        assert!(n.contains("sslmode=require"), "{n}");
        assert!(n.contains("application_name=sect"), "{n}");
    }

    #[test]
    fn normalize_dsn_sans_parametre_inconnu_est_inchange() {
        let raw = "postgresql://u:p@host/db?sslmode=require";
        assert_eq!(normalize_dsn(raw), raw);
        let sans_query = "postgresql://u:p@host/db";
        assert_eq!(normalize_dsn(sans_query), sans_query);
    }

    #[test]
    fn normalize_dsn_channel_binding_seul_retire_la_clause_query() {
        let n = normalize_dsn("postgresql://u:p@host/db?channel_binding=require");
        assert_eq!(n, "postgresql://u:p@host/db");
    }
}
