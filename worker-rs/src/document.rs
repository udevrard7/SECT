// SECT worker Rust — handler 'document.extract' (SECT-RUST-WORKER-2, ADR-0014 §5).
//
// PORT de internal/usecase/document_extraction.go (extractTextV2) : le
// calcul d'extraction (qpdf + pdftotext + parsing OOXML zip/XML + normalisation
// jusqu'à 400 k caractères) quitte la requête HTTP Go (budget 45 s en
// SYNCHRONE dans l'upload — le gourmand le plus visible du bottleneck map)
// pour le worker Rust : exactement la catégorie « parsing / traitement massif
// de fichiers » prescrite par l'exploitant.
//
// Payload : {"version": 1, "documentId": TEXT, "url": TEXT (URL présignée
//            R2, 24 h), "filename": TEXT, "force": BOOL}
// SECT-RUST-WORKER-RESILIENCE-1 : "version" = contrat d'enveloppe vérifié
// par handlers::contract_gate (absent = 1) ; le job chaîné ci-dessous
// porte la même enveloppe (source unique : handlers::CONTRACT_VERSION).
//
// Chaîne (le job chaîné est inséré DANS LA MÊME transaction — atomique) :
//   1. GET HTTPS de l'URL présignée (plafond 50 Mo — parité MaxFileSize) ;
//   2. extraction byte-identique au Go (cf. extractTextV2) ;
//   3. UPDATE "Document" (contenuTexte + EN_COURS, ou EN_ATTENTE + note) ;
//   4. INSERT job 'document.analyze' {version, documentId, force} — consommé par le
//      worker Go doc_analyzer_worker (l'analyse IA et son failover de
//      providers restent Go : audit SECT-RUST-WORKER-2, IO-bound) ;
//   5. done.
//
// Parité assumée : les algorithmes sont portés à l'identique (normalisation
// rune-par-rune, ordre des remplacements, troncature %.200s du stderr
// pdftotext, messages de « note » identiques) — un même fichier extrait par
// le path Go (fallback) et le path Rust produit le même contenuTexte.
use std::time::Duration;

use serde::Deserialize;
use serde_json::{json, Value};
use tokio_postgres::Transaction;

use crate::similarity::JobOutcome;

// ── Constantes (parité document_extraction.go) ────────────────────────────
const MAX_FILE_BYTES: usize = 50 * 1024 * 1024; // domain.MaxFileSize
const MAX_CONTENU_CHARS: usize = 400_000; // maxContenuTexteChars
const MIN_ANALYSE_CHARS: usize = 50; // minContenuAnalyseChars
const FETCH_TIMEOUT_SECS: u64 = 90; // GET URL présignée (large)
const QPDF_BUDGET_SECS: u64 = 30; // decryptPDF (budget ctx Go)
const PDFTOTEXT_BUDGET_SECS: u64 = 45; // extractionBudget

#[derive(Deserialize)]
struct DocumentExtractPayload {
    #[serde(rename = "documentId")]
    document_id: String,
    url: String,
    filename: String,
    #[serde(default)]
    force: bool,
}

/// Erreur de téléchargement — discrimine permanent (403/404 : URL présignée
/// expirée — réessayer est vain) vs transitoire (réseau/5xx — retry backoff).
enum FetchErr {
    Permanent(String),
    Retryable(String),
}

/// Issue d'extraction (miroir de extractionResult en Go).
enum Outcome {
    Extracted(String),
    Note(String),
}

/// Entrée du handler — exécuté dans SA transaction (claims déjà posés).
pub async fn process(tx: &mut Transaction<'_>, payload: &Value) -> JobOutcome {
    let p: DocumentExtractPayload = match serde_json::from_value(payload.clone()) {
        Ok(p) => p,
        Err(e) => return JobOutcome::Permanent(format!("payload document.extract invalide : {e}")),
    };

    // 1. Téléchargement (URL présignée R2 — GET HTTPS simple, plafond 50 Mo).
    let bytes = match fetch(&p.url).await {
        Ok(b) => b,
        Err(FetchErr::Permanent(m)) => return JobOutcome::Permanent(m),
        Err(FetchErr::Retryable(m)) => return JobOutcome::Retryable(m),
    };
    if bytes.len() > MAX_FILE_BYTES {
        return JobOutcome::Permanent(format!(
            "fichier > {} Mo — téléchargement interrompu",
            MAX_FILE_BYTES / (1024 * 1024)
        ));
    }

    // 2. Extraction (port extractTextV2).
    let outcome = extract_text(&p.filename, &bytes).await;

    // 3. UPDATE Document (+ job chaîné 'document.analyze') dans la tx.
    match outcome {
        Outcome::Extracted(text) => {
            let n = match tx
                .execute(
                    r#"UPDATE "Document" SET "contenuTexte" = $2, "statutAnalyse" = 'EN_COURS',
                           "erreurAnalyse" = NULL, "updatedAt" = CURRENT_TIMESTAMP
                     WHERE "id" = $1 AND "deletedAt" IS NULL"#,
                    &[&p.document_id, &text],
                )
                .await
            {
                Ok(n) => n,
                Err(e) => return JobOutcome::Retryable(format!("update document : {e}")),
            };
            if n == 0 {
                return JobOutcome::Permanent(format!(
                    "document {} introuvable ou supprimé",
                    p.document_id
                ));
            }
            // 4. Job chaîné (même tx — atomique) : l'analyse IA est consommée
            // par le worker Go (doc_analyzer_worker). force = re-analyse.
            // NB : le payload passe en serde_json::Value (ToSql JSONB natif
            // avec la feature with-serde_json-1 — un String vers $2::jsonb
            // échouerait côté sérialisation).
            // Même enveloppe versionnée que les producteurs Go (uniformité
            // du contrat — absent = 1 côté consommateur, jamais rejeté).
            let chained = json!({
                "version": crate::handlers::CONTRACT_VERSION,
                "documentId": p.document_id,
                "force": p.force,
            });
            let job_id = uuid::Uuid::new_v4().to_string();
            if let Err(e) = tx
                .execute(
                    r#"INSERT INTO "jobs" ("id", "type", "payload", "priority")
                       VALUES ($1, 'document.analyze', $2, 50)"#,
                    &[&job_id, &chained],
                )
                .await
            {
                return JobOutcome::Retryable(format!("insert document.analyze : {e}"));
            }
            println!(
                "[document.extract] {} : {} caractères extraits — job document.analyze chaîné (force={})",
                p.document_id,
                text.chars().count(),
                p.force
            );
            JobOutcome::Success
        }
        Outcome::Note(note) => {
            let n = match tx
                .execute(
                    r#"UPDATE "Document" SET "statutAnalyse" = 'EN_ATTENTE',
                           "erreurAnalyse" = $2, "updatedAt" = CURRENT_TIMESTAMP
                     WHERE "id" = $1 AND "deletedAt" IS NULL"#,
                    &[&p.document_id, &note],
                )
                .await
            {
                Ok(n) => n,
                Err(e) => return JobOutcome::Retryable(format!("update document (note) : {e}")),
            };
            if n == 0 {
                return JobOutcome::Permanent(format!(
                    "document {} introuvable ou supprimé",
                    p.document_id
                ));
            }
            println!(
                "[document.extract] {} : aucun texte exploitable — EN_ATTENTE ({})",
                p.document_id, note
            );
            // Le job d'extraction est RÉUSSI (l'issue « pas de texte » est un
            // résultat légitime, actionnable par l'enseignant — même
            // sémantique que l'upload Go : le dépôt ne échoue jamais).
            JobOutcome::Success
        }
    }
}

// ── Téléchargement ─────────────────────────────────────────────────────────

async fn fetch(url: &str) -> Result<Vec<u8>, FetchErr> {
    let client = reqwest::Client::builder()
        .timeout(Duration::from_secs(FETCH_TIMEOUT_SECS))
        .build()
        .map_err(|e| FetchErr::Retryable(format!("client HTTP : {e}")))?;
    let mut resp = client
        .get(url)
        .send()
        .await
        .map_err(|e| FetchErr::Retryable(format!("téléchargement : {e}")))?;
    let code = resp.status().as_u16();
    if code == 403 || code == 404 {
        return Err(FetchErr::Permanent(format!(
            "téléchargement refusé (HTTP {code}) — URL présignée expirée ou objet absent de R2"
        )));
    }
    if !resp.status().is_success() {
        return Err(FetchErr::Retryable(format!(
            "téléchargement HTTP {code} — réessai"
        )));
    }
    let mut body: Vec<u8> = Vec::new();
    while let Some(chunk) = resp
        .chunk()
        .await
        .map_err(|e| FetchErr::Retryable(format!("lecture corps : {e}")))?
    {
        body.extend_from_slice(&chunk);
        if body.len() > MAX_FILE_BYTES {
            return Err(FetchErr::Permanent(format!(
                "fichier > {} Mo",
                MAX_FILE_BYTES / (1024 * 1024)
            )));
        }
    }
    Ok(body)
}

// ── Extraction (port extractTextV2) ───────────────────────────────────────

async fn extract_text(filename: &str, content: &[u8]) -> Outcome {
    let lower = filename.to_lowercase();
    if lower.ends_with(".txt") || lower.ends_with(".md") || lower.ends_with(".markdown") {
        return finalize(&String::from_utf8_lossy(content));
    }
    if lower.ends_with(".pdf") {
        return extract_pdf(content).await;
    }
    if lower.ends_with(".docx") {
        return match extract_ooxml(content, "word/document.xml") {
            Ok(text) => finalize(&text),
            Err(e) => Outcome::Note(format!("DOCX illisible : {e}")),
        };
    }
    if lower.ends_with(".pptx") {
        return match extract_pptx(content) {
            Ok(text) => finalize(&text),
            Err(e) => Outcome::Note(format!("PPTX illisible : {e}")),
        };
    }
    if lower.ends_with(".doc") || lower.ends_with(".ppt") {
        return Outcome::Note(
            "format binaire legacy (.doc/.ppt) : convertissez le fichier en PDF, DOCX ou PPTX pour activer l'analyse IA"
                .to_string(),
        );
    }
    Outcome::Note("format non pris en charge pour l'extraction de texte".to_string())
}

/// finalize — miroir de finalizeExtraction (Go) : normalise puis valide le
/// volume (≥ 50 caractères sinon « peut-être un scan »).
fn finalize(text: &str) -> Outcome {
    let clean = normalize(text);
    if clean.chars().count() < MIN_ANALYSE_CHARS {
        return Outcome::Note(
            "aucun texte exploitable extrait — le fichier est peut-être un scan (images) ; l'OCR n'est pas encore disponible"
                .to_string(),
        );
    }
    Outcome::Extracted(clean)
}

/// normalize — port INTÉGRAL de normalizeExtractedText (même ordre, mêmes
/// règles) : contrôle <0x20/0x7f sauf \n\t → espace (\r devient donc espace,
/// les ReplaceAll \r\n/\r d'origine sont des no-ops conservés pour la
/// parité), \t → 2 espaces, \n\n\n+ → \n\n, runs de 3+ blancs → 2 espaces,
/// trim, plafond 400 k runes.
fn normalize(s: &str) -> String {
    let mut b = String::with_capacity(s.len());
    for r in s.chars() {
        if r == '\n' || r == '\t' {
            b.push(r);
            continue;
        }
        let c = r as u32;
        if c < 0x20 || c == 0x7f {
            b.push(' ');
            continue;
        }
        b.push(r);
    }
    let mut out = b.replace("\r\n", "\n");
    out = out.replace('\r', "\n");
    out = out.replace('\t', "  ");
    while out.contains("\n\n\n") {
        out = out.replace("\n\n\n", "\n\n");
    }
    out = collapse_blanks(&out);
    let out = out.trim().to_string();
    let count = out.chars().count();
    if count > MAX_CONTENU_CHARS {
        let mut truncated: String = out.chars().take(MAX_CONTENU_CHARS).collect();
        truncated.push_str("\n\n… [texte tronqué]");
        return truncated;
    }
    out
}

/// collapse_blanks — équivalent de la regex Go `[ \t]{3,}` → "  " (les
/// tabulations ont déjà été remplacées par 2 espaces — ne reste que ' ').
fn collapse_blanks(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut run = 0usize;
    for c in s.chars() {
        if c == ' ' || c == '\t' {
            run += 1;
        } else {
            if run >= 3 {
                out.push_str("  ");
            } else {
                for _ in 0..run {
                    out.push(' ');
                }
            }
            run = 0;
            out.push(c);
        }
    }
    if run >= 3 {
        out.push_str("  ");
    } else {
        for _ in 0..run {
            out.push(' ');
        }
    }
    out
}

// ── PDF : qpdf (best-effort) + pdftotext ───────────────────────────────────

async fn extract_pdf(content: &[u8]) -> Outcome {
    // decryptPDF d'abord (parité Go/SECT-BIBLIO-7) : « sécurité standard
    // Acrobat » à mot de passe vide — qpdf --decrypt --password= ; en tout
    // échec/absence → contenu original (dégradation douce).
    let working: Vec<u8> = match decrypt_pdf(content).await {
        Some(dec) => dec,
        None => content.to_vec(),
    };
    match pdftotext(&working).await {
        Ok(text) => finalize(&text),
        Err(note) => Outcome::Note(note),
    }
}

async fn decrypt_pdf(content: &[u8]) -> Option<Vec<u8>> {
    let dir = std::env::temp_dir();
    let in_path = dir.join(format!("sect-doc-{}.pdf", uuid::Uuid::new_v4()));
    let out_path = dir.join(format!("sect-doc-dec-{}.pdf", uuid::Uuid::new_v4()));
    if std::fs::write(&in_path, content).is_err() {
        return None;
    }
    let fut = tokio::process::Command::new("qpdf")
        .arg("--decrypt")
        .arg("--password=")
        .arg(&in_path)
        .arg(&out_path)
        .output();
    let ok = matches!(
        tokio::time::timeout(Duration::from_secs(QPDF_BUDGET_SECS), fut).await,
        Ok(Ok(out)) if out.status.success()
    );
    let dec = if ok { std::fs::read(&out_path).ok() } else { None };
    let _ = std::fs::remove_file(&in_path);
    let _ = std::fs::remove_file(&out_path);
    dec
}

async fn pdftotext(content: &[u8]) -> Result<String, String> {
    let dir = std::env::temp_dir();
    let in_path = dir.join(format!("sect-doc-{}.pdf", uuid::Uuid::new_v4()));
    if let Err(e) = std::fs::write(&in_path, content) {
        return Err(format!("temp in: {e}"));
    }
    // -layout : préserve la mise en page (le découpage IA en sort plus
    // pertinent) ; sortie sur stdout ("-") — parité exacte du Go.
    let fut = tokio::process::Command::new("pdftotext")
        .arg("-layout")
        .arg("-enc")
        .arg("UTF-8")
        .arg(&in_path)
        .arg("-")
        .output();
    let out = match tokio::time::timeout(Duration::from_secs(PDFTOTEXT_BUDGET_SECS), fut).await {
        Ok(Ok(out)) => out,
        Ok(Err(e)) if e.kind() == std::io::ErrorKind::NotFound => {
            let _ = std::fs::remove_file(&in_path);
            return Err(
                "pdftotext absent du serveur (poppler-utils) — dépôt conservé, extraction impossible dans cet environnement"
                    .to_string(),
            );
        }
        Ok(Err(e)) => {
            let _ = std::fs::remove_file(&in_path);
            return Err(format!("pdftotext: {e}"));
        }
        Err(_) => {
            let _ = std::fs::remove_file(&in_path);
            return Err(format!("pdftotext: timeout après {PDFTOTEXT_BUDGET_SECS}s"));
        }
    };
    let _ = std::fs::remove_file(&in_path);
    if !out.status.success() {
        let mut stderr = out.stderr;
        if stderr.len() > 200 {
            stderr.truncate(200); // parité %.200s du Go
        }
        let stderr = String::from_utf8_lossy(&stderr);
        return Err(format!("pdftotext: échec (sortie: {stderr})"));
    }
    Ok(String::from_utf8_lossy(&out.stdout).into_owned())
}

// ── DOCX / PPTX : OOXML (zip + XML), zéro dépendance XML externe ───────────

fn extract_ooxml(content: &[u8], entry: &str) -> Result<String, String> {
    let reader = std::io::Cursor::new(content);
    let mut zip = zip::ZipArchive::new(reader)
        .map_err(|e| format!("archive illisible (fichier corrompu ?) : {e}"))?;
    let mut file = zip
        .by_name(entry)
        .map_err(|_| format!("entrée {entry} introuvable (fichier {entry} non standard"))?;
    let mut xml = Vec::new();
    std::io::Read::read_to_end(&mut file, &mut xml)
        .map_err(|e| format!("ouverture {entry} : {e}"))?;
    Ok(xml_text(&xml))
}

fn extract_pptx(content: &[u8]) -> Result<String, String> {
    let reader = std::io::Cursor::new(content);
    let mut zip = zip::ZipArchive::new(reader)
        .map_err(|e| format!("archive illisible (fichier corrompu ?) : {e}"))?;

    // Diapositives en ordre NUMÉRIQUE (slide10 sinon passe après slide2 avec
    // un tri lexicographique) — parité extractTextFromPptx.
    let names: Vec<String> = zip.file_names().map(|n| n.to_string()).collect();
    let mut slides: Vec<(i64, String)> = names
        .into_iter()
        .filter_map(|name| {
            let rest = name.strip_prefix("ppt/slides/slide")?;
            let num_part = rest.strip_suffix(".xml")?;
            let n: i64 = num_part.parse().ok()?;
            Some((n, name))
        })
        .collect();
    if slides.is_empty() {
        return Err("aucune diapositive dans l'archive".to_string());
    }
    slides.sort_by_key(|(n, _)| *n);

    let mut pages: Vec<String> = Vec::new();
    for (_, name) in slides {
        // Diapositive illisible → on saute, best-effort (parité Go).
        if let Ok(mut file) = zip.by_name(&name) {
            let mut xml = Vec::new();
            if std::io::Read::read_to_end(&mut file, &mut xml).is_ok() {
                let text = xml_text(&xml);
                if !text.trim().is_empty() {
                    pages.push(text);
                }
            }
        }
    }
    Ok(pages.join("\n\n"))
}

/// xml_text — port de xmlTextFromReader (Go encoding/xml tolérant) : les
/// éléments <…:t> (w:t Word, a:t DrawingML) sont concaténés, <…:p> = fin de
/// paragraphe, <…:br>/<…:cr> = saut de ligne, <…:tab> = deux espaces.
///
/// Tokenizer minimal DÉTERMINISTE (l'OOXML est du XML machine-généré — pas
/// besoin d'un parseur complet) : commentaires, CDATA, PI et DOCTYPE gérés ;
/// entités standards et numériques décodées.
fn xml_text(xml: &[u8]) -> String {
    let mut b = String::new();
    let mut in_text = false;

    let mut i = 0usize;
    while i < xml.len() {
        if xml[i] != b'<' {
            // Segment de texte jusqu'au prochain '<'.
            let start = i;
            while i < xml.len() && xml[i] != b'<' {
                i += 1;
            }
            if in_text {
                let seg = decode_entities(&xml[start..i]);
                b.push_str(&seg);
            }
            continue;
        }
        // Balise ouvrante : '<' … '>' (un '>' à l'intérieur d'un commentaire
        // est géré par la branche dédiée ci-dessous).
        let mut j = i + 1;
        while j < xml.len() && xml[j] != b'>' {
            j += 1;
        }
        if j >= xml.len() {
            break; // balise tronquée en fin de flux → tolérant
        }
        let tag = &xml[i + 1..j];
        let after = j + 1;

        if tag.starts_with(b"!--") {
            // Commentaire : se termine par '-->'.
            let mut k = after;
            while k + 2 < xml.len()
                && !(xml[k] == b'-' && xml[k + 1] == b'-' && xml[k + 2] == b'>')
            {
                k += 1;
            }
            i = if k + 2 < xml.len() { k + 3 } else { xml.len() };
            continue;
        }
        if tag.starts_with(b"![CDATA[") {
            // CDATA : le contenu EST du texte (parité CharData du Go).
            let content_start = after - tag.len() + 8; // position après "[CDATA["
            let mut k = content_start;
            while k + 2 < xml.len()
                && !(xml[k] == b']' && xml[k + 1] == b']' && xml[k + 2] == b'>')
            {
                k += 1;
            }
            if in_text {
                let seg = String::from_utf8_lossy(&xml[content_start..k.min(xml.len())]);
                b.push_str(&seg);
            }
            i = if k + 2 < xml.len() { k + 3 } else { xml.len() };
            continue;
        }
        if tag.first() == Some(&b'?') || tag.starts_with(b"!DOCTYPE") {
            i = after; // PI / DOCTYPE : ignorés
            continue;
        }

        // Tag normal : nom, auto-fermante, fermante.
        let is_end = tag.first() == Some(&b'/');
        let is_empty = tag.last() == Some(&b'/');
        let search_from = if is_end { 1 } else { 0 };
        let name_end = tag[search_from..]
            .iter()
            .position(|&c| c == b' ' || c == b'/' || c == b'\t' || c == b'\n')
            .map(|p| p + search_from)
            .unwrap_or(tag.len());
        let raw_name = &tag[search_from..name_end];
        // Local name : après le préfixe de namespace ("w:t" → "t").
        let local: &[u8] = match raw_name.iter().position(|&c| c == b':') {
            Some(pos) => &raw_name[pos + 1..],
            None => raw_name,
        };

        match local {
            b"t" => {
                if is_end {
                    // </…:t> : fin de run + espace (parité EndElement Go).
                    in_text = false;
                    b.push(' ');
                } else {
                    in_text = true;
                    if is_empty {
                        // <…:t/> :StartElement+EndElement immédiats → ' '
                        in_text = false;
                        b.push(' ');
                    }
                }
            }
            b"p" => {
                if !is_end {
                    // <…:p> : fin de paragraphe si du texte est déjà là.
                    if !b.is_empty() && !b.ends_with('\n') {
                        b.push('\n');
                    }
                }
            }
            b"br" | b"cr" => {
                if !is_end {
                    b.push('\n');
                }
            }
            b"tab" => {
                if !is_end {
                    b.push_str("  ");
                }
            }
            _ => {}
        }
        i = after;
    }
    b
}

/// decode_entities — &amp; &lt; &gt; &quot; &apos; &#123; &#x1A; (parité
/// CharData du décodeur Go) ; entité inconnue → conservée telle quelle.
fn decode_entities(raw: &[u8]) -> String {
    let s = String::from_utf8_lossy(raw);
    if !s.contains('&') {
        return s.into_owned();
    }
    let mut out = String::with_capacity(s.len());
    let mut rest = s.as_ref();
    while let Some(pos) = rest.find('&') {
        out.push_str(&rest[..pos]);
        let after = &rest[pos + 1..];
        let Some(end) = after.find(';') else {
            // Pas de ';' : le reste est du texte (tolérant).
            out.push('&');
            rest = after;
            continue;
        };
        if end > 12 {
            out.push('&');
            rest = after;
            continue;
        }
        let entity = &after[..end];
        let decoded = match entity {
            "amp" => Some('&'),
            "lt" => Some('<'),
            "gt" => Some('>'),
            "quot" => Some('"'),
            "apos" => Some('\''),
            _ => {
                if let Some(hex) = entity.strip_prefix("#x") {
                    u32::from_str_radix(hex, 16).ok().and_then(char::from_u32)
                } else if let Some(dec) = entity.strip_prefix('#') {
                    dec.parse::<u32>().ok().and_then(char::from_u32)
                } else {
                    None
                }
            }
        };
        match decoded {
            Some(c) => out.push(c),
            None => {
                out.push('&');
                out.push_str(entity);
                out.push(';');
            }
        }
        rest = &after[end + 1..];
    }
    out.push_str(rest);
    out
}
