// SECT worker Rust — handler 'similarity.epreuve' (SECT-RUST-WORKER-1).
//
// PORT À L'IDENTIQUE de internal/worker/similarity_worker.go (FIX-5) :
//   - QCU/QCM  : match exact (trim) → 1.0/0.0 ;
//   - QRC/TRS/REFLEXION : Jaccard sur 3-grammes d'OCTETS de la forme
//     normalisée (lowercase + trim + espaces collapsés) — même granularité
//     que le Go (s[i:i+3] = octets), résultats strictement identiques ;
//   - CODE     : Jaccard sur l'ensemble des tokens (split whitespace) ;
//   - global   : moyenne PONDÉRÉE par le barème des questions ;
//   - flagged  : global >= seuilSimilarite (SecuritySettings, défaut 0.85) ;
//   - insert   : ON CONFLICT pair_unique DO NOTHING (idempotent, les
//     paires LEAST/GREATEST normalisent l'ordre).
//
// Amélioration vs Go (audit Phase 1) : réponses chargées en UNE requête
// agrégée (jsonb_object_agg + to_jsonb du contenu) au lieu du N+1
// session-→-reponses — sur une épreuve à 200 copies, 1 requête vs 201.
use std::collections::HashSet;

use serde::Deserialize;
use serde::Serialize;
use serde_json::Value;
use tokio_postgres::Transaction;

/// Résultat d'un handler pour la boucle principale.
pub enum JobOutcome {
    /// Traité avec succès → job 'done'.
    Success,
    /// Erreur PERMANENTE → job 'failed' immédiat (payload invalide,
    /// épreuve disparue, pas assez de copies…) — inutile de réessayer.
    Permanent(String),
    /// Erreur TRANSITOIRE → retry avec backoff jusqu'à maxAttempts.
    Retryable(String),
}

#[derive(Deserialize)]
struct SimilarityPayload {
    #[serde(rename = "epreuveId")]
    epreuve_id: String,
    #[serde(rename = "etablissementId", default)]
    #[allow(dead_code)]
    etablissement_id: Option<String>,
    #[serde(rename = "seuilSimilarite", default = "default_seuil")]
    seuil: f64,
}

fn default_seuil() -> f64 {
    0.85 // parité : COALESCE(ss."seuilSimilarite", 0.85) côté Go
}

#[derive(Serialize)]
struct QuestionSimilarity {
    #[serde(rename = "questionId")]
    question_id: String,
    #[serde(rename = "type")]
    qtype: String,
    similarity: f64,
    #[serde(rename = "answerA")]
    answer_a: String,
    #[serde(rename = "answerB")]
    answer_b: String,
}

struct QuestionInfo {
    id: String,
    qtype: String,
    bareme: f64,
}

struct SessionData {
    id: String,
    etudiant_id: String,
    reponses: serde_json::Map<String, Value>,
}

/// Entrée du handler — exécuté dans SA transaction (claims déjà posés par
/// la boucle principale, cf. main.rs/db.rs).
pub async fn process(tx: &mut Transaction<'_>, payload: &Value) -> JobOutcome {
    let p: SimilarityPayload = match serde_json::from_value(payload.clone()) {
        Ok(p) => p,
        Err(e) => return JobOutcome::Permanent(format!("payload similarity.epreuve invalide : {e}")),
    };
    let epreuve_id = p.epreuve_id;

    // 1. Questions de l'épreuve (barème + type).
    let questions = match fetch_questions(tx, &epreuve_id).await {
        Ok(q) => q,
        Err(e) => return JobOutcome::Retryable(format!("questions : {e}")),
    };
    if questions.is_empty() {
        return JobOutcome::Permanent(format!("épreuve {epreuve_id} sans questions"));
    }

    // 2. Sessions SOUMISES + réponses en UNE requête agrégée (anti-N+1).
    let sessions = match fetch_sessions(tx, &epreuve_id).await {
        Ok(s) => s,
        Err(e) => return JobOutcome::Retryable(format!("sessions : {e}")),
    };
    if sessions.len() < 2 {
        // Parité Go (worker re-essaie au tick) MAIS job marqué échoué
        // permanent : le dédoublonneur Go (status<>'done' < 24 h) évite le
        // re-enqueue immédiat — le churn reste visible dans lastError.
        return JobOutcome::Permanent(format!(
            "épreuve {epreuve_id} : {} session(s) SOUMISEE — comparaison impossible (≥ 2 requises)",
            sessions.len()
        ));
    }

    // 3. Toutes les paires n*(n-1)/2 — LE CALCUL PUR confié à Rust.
    let mut inserted: u64 = 0;
    let mut flagged: u64 = 0;
    let pairs: usize = sessions.len() * (sessions.len() - 1) / 2;
    for i in 0..sessions.len() {
        for j in (i + 1)..sessions.len() {
            let report = match build_report(
                &sessions[i],
                &sessions[j],
                &questions,
                p.seuil,
                &epreuve_id,
            ) {
                Ok(r) => r,
                Err(e) => return JobOutcome::Retryable(format!("comparePair : {e}")),
            };
            let was_flagged = report.0;
            if let Err(e) = insert_report(tx, &report.1).await {
                return JobOutcome::Retryable(format!("insertReport : {e}"));
            }
            inserted += 1;
            if was_flagged {
                flagged += 1;
            }
        }
    }
    println!(
        "[similarity] épreuve {epreuve_id} traitée : {pairs} paires, {inserted} rapports, {flagged} flaggés (seuil {})",
        p.seuil
    );
    JobOutcome::Success
}

async fn fetch_questions(tx: &mut Transaction<'_>, epreuve_id: &str) -> Result<Vec<QuestionInfo>, tokio_postgres::Error> {
    let rows = tx
        .query(
            r#"SELECT q."id", q."type"::text, eq."bareme"
               FROM "EpreuveQuestion" eq
               JOIN "Question" q ON q."id" = eq."questionId"
               WHERE eq."epreuveId" = $1
               ORDER BY eq."ordre" ASC"#,
            &[&epreuve_id],
        )
        .await?;
    Ok(rows
        .into_iter()
        .map(|r| QuestionInfo {
            id: r.get(0),
            qtype: r.get(1),
            bareme: r.get(2),
        })
        .collect())
}

async fn fetch_sessions(tx: &mut Transaction<'_>, epreuve_id: &str) -> Result<Vec<SessionData>, tokio_postgres::Error> {
    let rows = tx
        .query(
            r#"SELECT s."id", s."etudiantId",
                      COALESCE(
                        jsonb_object_agg(r."questionId", to_jsonb(COALESCE(r."contenu", '')))
                          FILTER (WHERE r."questionId" IS NOT NULL),
                        '{}'::jsonb
                      ) AS "reponses"
               FROM "SessionPassation" s
               LEFT JOIN "Reponse" r ON r."sessionId" = s."id"
               WHERE s."epreuveId" = $1 AND s."statut" = 'SOUMISE'
               GROUP BY s."id", s."etudiantId""#,
            &[&epreuve_id],
        )
        .await?;
    Ok(rows
        .into_iter()
        .map(|r| {
            let v: Value = r.get(2);
            SessionData {
                id: r.get(0),
                etudiant_id: r.get(1),
                reponses: v.as_object().cloned().unwrap_or_default(),
            }
        })
        .collect())
}

type Report = (bool, InsertableReport);

struct InsertableReport {
    id: String,
    epreuve_id: String,
    session_a: String,
    session_b: String,
    etudiant_a: String,
    etudiant_b: String,
    global_similarity: f64,
    question_similarities: String,
    flagged: bool,
}

fn build_report(
    a: &SessionData,
    b: &SessionData,
    questions: &[QuestionInfo],
    seuil: f64,
    epreuve_id: &str,
) -> Result<Report, serde_json::Error> {
    let mut sims = Vec::with_capacity(questions.len());
    let mut total_weighted = 0.0f64;
    let mut total_weight = 0.0f64;
    for q in questions {
        let answer_a = answer_of(a, &q.id);
        let answer_b = answer_of(b, &q.id);
        let sim = compute_question_similarity(&q.qtype, answer_a, answer_b);
        sims.push(QuestionSimilarity {
            question_id: q.id.clone(),
            qtype: q.qtype.clone(),
            similarity: sim,
            answer_a: truncate(answer_a, 200),
            answer_b: truncate(answer_b, 200),
        });
        total_weighted += sim * q.bareme;
        total_weight += q.bareme;
    }
    let global = if total_weight > 0.0 {
        total_weighted / total_weight
    } else {
        0.0
    };
    let json = serde_json::to_string(&sims)?;
    Ok((
        global >= seuil,
        InsertableReport {
            id: uuid::Uuid::new_v4().to_string(),
            epreuve_id: epreuve_id.to_string(),
            session_a: a.id.clone(),
            session_b: b.id.clone(),
            etudiant_a: a.etudiant_id.clone(),
            etudiant_b: b.etudiant_id.clone(),
            global_similarity: global,
            question_similarities: json,
            flagged: global >= seuil,
        },
    ))
}

fn answer_of<'a>(session: &'a SessionData, question_id: &str) -> &'a str {
    session
        .reponses
        .get(question_id)
        .and_then(|v| v.as_str())
        .unwrap_or("")
}

async fn insert_report(tx: &mut Transaction<'_>, r: &InsertableReport) -> Result<(), tokio_postgres::Error> {
    tx.execute(
        r#"INSERT INTO "SimilarityReport" (
                "id", "epreuveId", "sessionA", "sessionB",
                "etudiantAId", "etudiantBId", "globalSimilarity",
                "questionSimilarities", "flagged", "createdAt"
           ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, NOW())
           ON CONFLICT ON CONSTRAINT "SimilarityReport_pair_unique" DO NOTHING"#,
        &[
            &r.id, &r.epreuve_id, &r.session_a, &r.session_b,
            &r.etudiant_a, &r.etudiant_b, &r.global_similarity,
            &r.question_similarities, &r.flagged,
        ],
    )
    .await?;
    Ok(())
}

// ──────────────────────────────────────────────────────────────────────────
// Algorithmes — port à l'identique de similarity_worker.go
// ──────────────────────────────────────────────────────────────────────────

fn compute_question_similarity(qtype: &str, a: &str, b: &str) -> f64 {
    match qtype {
        "QCU" | "QCM" => exact_match_similarity(a, b),
        "QRC" | "TRS" | "REFLEXION" => trigram_similarity(a, b),
        "CODE" => token_similarity(a, b),
        _ => trigram_similarity(a, b), // fallback identique au Go
    }
}

/// 1.0 si identique (trim), 0.0 sinon.
fn exact_match_similarity(a: &str, b: &str) -> f64 {
    if a.trim() == b.trim() {
        1.0
    } else {
        0.0
    }
}

/// Jaccard sur les 3-grammes d'OCTETS de la forme normalisée.
fn trigram_similarity(a: &str, b: &str) -> f64 {
    let ta = build_trigram_set(&normalize_text(a));
    let tb = build_trigram_set(&normalize_text(b));
    if ta.is_empty() && tb.is_empty() {
        return 1.0; // les deux vides → identiques (parité Go)
    }
    if ta.is_empty() || tb.is_empty() {
        return 0.0;
    }
    jaccard(&ta, &tb)
}

/// Jaccard sur les ensembles de tokens (split whitespace — parité Go :
/// strings.Fields + TrimSpace + skip vides).
fn token_similarity(a: &str, b: &str) -> f64 {
    let ta = build_token_set(a);
    let tb = build_token_set(b);
    if ta.is_empty() && tb.is_empty() {
        return 1.0;
    }
    if ta.is_empty() || tb.is_empty() {
        return 0.0;
    }
    jaccard(&ta, &tb)
}

fn jaccard<T: std::hash::Hash + Eq>(ta: &HashSet<T>, tb: &HashSet<T>) -> f64 {
    let intersection = ta.intersection(tb).count();
    let union = ta.len() + tb.len() - intersection;
    if union == 0 {
        return 0.0;
    }
    intersection as f64 / union as f64
}

/// Normalisation : lowercase → trim → runs d'espaces/tab/CR/LF en UNE espace
/// (IDENTIQUE au Go : seuls ' ', '\t', '\n', '\r' sont collapsés).
fn normalize_text(s: &str) -> String {
    let lowered = s.to_lowercase();
    let trimmed = lowered.trim();
    let mut out = String::with_capacity(trimmed.len());
    let mut prev_space = false;
    for c in trimmed.chars() {
        if matches!(c, ' ' | '\t' | '\n' | '\r') {
            if !prev_space {
                out.push(' ');
                prev_space = true;
            }
        } else {
            out.push(c);
            prev_space = false;
        }
    }
    out
}

/// 3-grammes d'OCTETS (s[i:i+3] en Go = octets — port byte-level exact ;
/// < 3 octets : la chaîne entière si non vide, parité Go).
fn build_trigram_set(s: &str) -> HashSet<Vec<u8>> {
    let b = s.as_bytes();
    let mut set = HashSet::new();
    if b.len() < 3 {
        if !b.is_empty() {
            set.insert(b.to_vec());
        }
        return set;
    }
    for w in b.windows(3) {
        set.insert(w.to_vec());
    }
    set
}

fn build_token_set(s: &str) -> HashSet<String> {
    s.split_whitespace()
        .map(|t| t.trim())
        .filter(|t| !t.is_empty())
        .map(|t| t.to_string())
        .collect()
}

/// Aperçu tronqué — Go coupe en octets (peut couper un rune UTF-8) ; Rust
/// coupe à la frontière de caractère ≤ max pour garder un JSON UTF-8 valide
/// (seule divergence, sans effet sur le calcul).
fn truncate(s: &str, max: usize) -> String {
    if s.len() <= max {
        return s.to_string();
    }
    let mut end = max;
    while end > 0 && !s.is_char_boundary(end) {
        end -= 1;
    }
    format!("{}…", &s[..end])
}
