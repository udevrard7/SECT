// SECT worker Rust — registre des handlers par type de job (SECT-RUST-WORKER-1).
//
// Un type de job = UN contrat de payload documenté ici. Inconnu → 'failed'
// permanent (typo de producteur détectable immédiatement, pas de retry à l'infini).
//
// SECT-RUST-WORKER-RESILIENCE-1 — contrat VERSIONNÉ : chaque payload porte
// la version de son contrat dans un champ entier "version" (miroir de
// jobs.ContractVersion côté Go, backend/internal/jobs/jobs.go). Le gate
// ci-dessous s'exécute AVANT tout dispatch : une version inconnue est un
// échec PERMANENT explicite (jamais de retry : un contrat incompris ne
// deviendra pas compréhensible en réessayant — le diagnostic tombe dans
// lastError dès la première tentative). Transition sans rupture : un
// payload SANS "version" (jobs en file pendant un déploiement croisé
// Go/Rust) est lu comme version 1.
use serde_json::Value;
use tokio_postgres::Transaction;

use crate::document;
use crate::similarity::{self, JobOutcome};

/// Version COURANTE du contrat d'enveloppe (champ "version" des payloads).
/// Même valeur que jobs.ContractVersion côté Go — la source de vérité est le
/// producteur ; ce worker accepte la sienne et refuse le reste.
pub const CONTRACT_VERSION: u32 = 1;

/// contract_gate — lit et valide la version de contrat de l'enveloppe AVANT
/// tout dispatch. Retourne la version lue (absent / null = 1), ou le
/// message d'un échec PERMANENT (version non supportée, champ illisible).
pub fn contract_gate(payload: &Value) -> Result<u32, String> {
    match payload.get("version") {
        // Payload pré-versionné : lu comme version 1 (transition Go/Rust).
        None | Some(Value::Null) => Ok(1),
        Some(v) => match v.as_u64() {
            Some(n) if n == u64::from(CONTRACT_VERSION) => Ok(CONTRACT_VERSION),
            Some(n) => Err(format!(
                "version de contrat {n} non supportée par ce worker (version courante : {CONTRACT_VERSION})"
            )),
            // Chaîne, flottant, négatif, booléen… : le champ doit être un entier.
            None => Err(format!("champ \"version\" illisible : {v:?} — entier attendu")),
        },
    }
}

/// Dispatch d'un job claimé. La transaction est fournie avec les claims RLS
/// système déjà posés (cf. db.rs set_claims) — chaque handler écrit ses
/// résultats métier DANS cette transaction (rollback = aucun effet partiel).
pub async fn run(tx: &mut Transaction<'_>, job_type: &str, payload: &Value) -> JobOutcome {
    // Gate de contrat : TOUS les types passent ici, même 'rust.echo' (une
    // sonde au contrat incompris ne prouve rien).
    if let Err(msg) = contract_gate(payload) {
        return JobOutcome::Permanent(format!("contrat de payload {job_type:?} refusé : {msg}"));
    }
    match job_type {
        // Détection de similarité post-exam (port intégral de
        // similarity_worker.go) — payload :
        //   {"version": 1, "epreuveId": TEXT, "etablissementId": TEXT?,
        //    "seuilSimilarite": FLOAT}
        "similarity.epreuve" => similarity::process(tx, payload).await,

        // SECT-RUST-WORKER-2 : extraction de texte d'un document (port de
        // extractTextV2 — qpdf/pdftotext/OOXML) — payload :
        //   {"version": 1, "documentId": TEXT, "url": TEXT (présignée R2 24 h),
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

#[cfg(test)]
mod tests {
    use super::*;

    fn v(s: &str) -> Value {
        serde_json::from_str(s).expect("JSON de test valide")
    }

    // SECT-RUST-WORKER-RESILIENCE-1 (tâche 5) — le gate accepte la version 1.
    #[test]
    fn gate_accepte_la_version_courante() {
        assert_eq!(
            contract_gate(&v(r#"{"version":1,"epreuveId":"e"}"#)).unwrap(),
            1
        );
        // Un payload sans champs métier mais versionné reste lisible par le gate.
        assert_eq!(
            contract_gate(&v(r#"{"version":1}"#)).unwrap(),
            CONTRACT_VERSION as u32
        );
    }

    // Transition sans rupture : un payload pré-versionné = version 1.
    #[test]
    fn gate_lit_absence_et_null_comme_version_1() {
        assert_eq!(contract_gate(&v(r#"{"epreuveId":"e"}"#)).unwrap(), 1);
        assert_eq!(
            contract_gate(&v(r#"{"version":null,"epreuveId":"e"}"#)).unwrap(),
            1
        );
        assert_eq!(contract_gate(&v("{}")).unwrap(), 1);
    }

    // Version inconnue → Permanent explicite (jamais de retry à l'infini).
    #[test]
    fn gate_refuse_les_versions_inconnues() {
        for payload in [
            r#"{"version":2,"documentId":"d"}"#,
            r#"{"version":0}"#,
            r#"{"version":99,"epreuveId":"e"}"#,
        ] {
            let err = contract_gate(&v(payload)).expect_err("version inconnue refusée");
            assert!(err.contains("non supportée"), "{payload} → {err}");
            assert!(
                err.contains(&format!("version courante : {CONTRACT_VERSION}")),
                "{err}"
            );
        }
    }

    // Champ illisible (chaîne, flottant, booléen, objet) → refus, pas de
    // devinettes : le contrat exige un ENTIER.
    #[test]
    fn gate_refuse_un_champ_version_illisible() {
        for payload in [
            r#"{"version":"1"}"#,
            r#"{"version":1.0}"#,
            r#"{"version":-1}"#,
            r#"{"version":true}"#,
            r#"{"version":{"n":1}}"#,
            r#"{"version":[1]}"#,
        ] {
            let err = contract_gate(&v(payload)).expect_err("champ illisible refusé");
            assert!(err.contains("entier attendu"), "{payload} → {err}");
        }
    }

    // Le message d'erreur de run porte le type de job : diagnostic dans
    // lastError dès la première tentative, côté exploitation.
    #[test]
    fn message_de_refus_est_explicite() {
        let err = contract_gate(&v(r#"{"version":7}"#)).unwrap_err();
        assert!(err.starts_with("version de contrat 7"), "{err}");
    }
}
