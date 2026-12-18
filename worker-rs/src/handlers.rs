// SECT worker Rust — registre des handlers par type de job (SECT-RUST-WORKER-1).
//
// Un type de job = UN contrat de payload documenté ici. Inconnu → 'failed'
// permanent (typo de producteur détectable immédiatement, pas de retry à l'infini).
use serde_json::Value;
use tokio_postgres::Transaction;

use crate::document;
use crate::similarity::{self, JobOutcome};

/// Dispatch d'un job claimé. La transaction est fournie avec les claims RLS
/// système déjà posés (cf. db.rs set_claims) — chaque handler écrit ses
/// résultats métier DANS cette transaction (rollback = aucun effet partiel).
pub async fn run(tx: &mut Transaction<'_>, job_type: &str, payload: &Value) -> JobOutcome {
    match job_type {
        // Détection de similarité post-exam (port intégral de
        // similarity_worker.go) — payload :
        //   {"epreuveId": TEXT, "etablissementId": TEXT?, "seuilSimilarite": FLOAT}
        "similarity.epreuve" => similarity::process(tx, payload).await,

        // SECT-RUST-WORKER-2 : extraction de texte d'un document (port de
        // extractTextV2 — qpdf/pdftotext/OOXML) — payload :
        //   {"documentId": TEXT, "url": TEXT (présignée R2 24 h),
        //    "filename": TEXT, "force": BOOL}
        // Chaîne 'document.analyze' (consommé par le worker Go).
        "document.extract" => document::process(tx, payload).await,

        // Sonde E2E (validation du pipeline claim→process→done) — payload libre.
        "rust.echo" => {
            println!("[rust.echo] payload = {payload}");
            JobOutcome::Success
        }

        other => JobOutcome::Permanent(format!("type de job inconnu : {other:?}")),
    }
}
