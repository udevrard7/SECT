// Package jobs — pont Go → worker Rust (SECT-RUST-WORKER-1).
//
// Canal principal prescrit par l'exploitant : une table "jobs" PostgreSQL
// (migration 000144 — JSONB, pending/processing/done/failed, attempts,
// lastError). Le backend Go INSÈRE (enqueue), le worker Rust consomme
// (claim FOR UPDATE SKIP LOCKED) et écrit les résultats métier dans les
// tables du domaine.
//
// Contrat d'usage :
//   - zéro dépendance Go nouvelle (pgxpool + uuid seulement) ;
//   - l'INSERT s'exécute sous claims system (RLS jobs_all_system,
//     is_system()) via db.WithSystemTx ;
//   - chaque type de job définit SON contrat de payload (documenté côté
//     worker-rs/src/handlers) — pas de payload générique non typé ;
//   - dédoublonnage : l'enqueue similarity refuse un doublon si un job du
//     même epreuveId est déjà en attente/en cours/échoué depuis < 24 h
//     (évite le spam de jobs pendant que le worker traite — le tick Go
//     de 5 min ré-inspecte les épreuves qualifiées à chaque cycle).
//
// FEATURE FLAG : l'appelant ne délègue au worker Rust QUE si
// USE_RUST_WORKER=true (config.Config.UseRustWorker). À false (défaut),
// les traitements restent 100 % Go — retour arrière immédiat :
// sect.env USE_RUST_WORKER=false + systemctl restart sect-api.
package jobs

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/udevrard7/sect/backend/internal/db"
)

// Enqueue insère un job brut dans la file. jobType identifie le handler
// côté worker Rust ; payloadJSON est le contrat JSONB du type (déjà
// sérialisé par un constructeur TYPÉ ci-dessous, qui pose toujours
// "version" — cf. ContractVersion).
func Enqueue(ctx context.Context, pool *pgxpool.Pool, jobType, payloadJSON string) error {
	return db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx, `
                        INSERT INTO "jobs" ("id", "type", "payload")
                        VALUES ($1, $2, $3::jsonb)
                `, uuid.NewString(), jobType, payloadJSON)
		if err != nil {
			return fmt.Errorf("insert job %s: %w", jobType, err)
		}
		return nil
	})
}

// ─── Contrat versionné d'enveloppe (SECT-RUST-WORKER-RESILIENCE-1) ───
//
// Chaque payload de job porte la version de SON contrat dans un champ
// "version" (entier). Le producteur Go écrit TOUJOURS ContractVersion ; le
// consommateur Rust (worker-rs/src/handlers.rs, CONTRACT_VERSION +
// contract_gate) refuse toute version inconnue en échec PERMANENT
// explicite (un contrat incompris ne se retry pas à l'infini — le
// diagnostic est dans lastError dès la première tentative).
//
// Transition sans rupture : un payload SANS "version" (jobs en file
// pendant un déploiement croisé Go/Rust) est lu comme version 1 des deux
// côtés. Incrémenter ContractVersion quand un contrat EXISTANT change de
// façon incompatible ; un nouveau type de job ou un champ optionnel
// n'exige PAS de nouvelle version.
const ContractVersion = 1

// similarityEpreuvePayload — contrat de 'similarity.epreuve' (documenté
// côté worker-rs/src/handlers.rs → similarity.rs).
type similarityEpreuvePayload struct {
	Version         int     `json:"version"`
	EpreuveID       string  `json:"epreuveId"`
	EtablissementID string  `json:"etablissementId"`
	SeuilSimilarite float64 `json:"seuilSimilarite"`
}

// documentExtractPayload — contrat de 'document.extract' (handlers.rs →
// document.rs). url : présignée R2 (24 h) — encodage JSON strict via
// encoding/json (un %q Go n'est pas de l'échappement JSON : les caractères
// non imprimables donneraient un JSONB invalide).
type documentExtractPayload struct {
	Version    int    `json:"version"`
	DocumentID string `json:"documentId"`
	URL        string `json:"url"`
	Filename   string `json:"filename"`
	Force      bool   `json:"force"`
}

// correctionGradePayload — contrat de 'correction.grade' (consommateur Go
// CorrectionWorker.StartJobsConsumer — jamais claimé par Rust).
type correctionGradePayload struct {
	Version      int    `json:"version"`
	ReponseID    string `json:"reponseId"`
	SessionID    string `json:"sessionId"`
	QuestionID   string `json:"questionId"`
	EnseignantID string `json:"enseignantId"`
}

// payloadJSON sérialise un contrat typé (échec théoriquement impossible
// pour ces structs simples — remonté quand même, jamais masqué).
func payloadJSON(v any) (string, error) {
	b, err := json.Marshal(v)
	if err != nil {
		return "", fmt.Errorf("sérialisation payload job: %w", err)
	}
	return string(b), nil
}

// EnqueueSimilarityEpreuve délègue l'analyse de similarité d'une épreuve
// au worker Rust (type 'similarity.epreuve', handler
// worker-rs/src/handlers/similarity.rs — port à l'identique de
// similarity_worker.go : trigrammes Jaccard / tokens / QCU-QCM exact).
//
// Payload : {"version","epreuveId","etablissementId","seuilSimilarite"}.
//
// Dédoublonnage : n'insère PAS si un job similarity.epreuve existe déjà
// pour ce même epreuveId dans un état non-terminal (pending/processing/
// failed) créé il y a moins de 24 h — le tick de 5 min du worker Go ne
// peut donc pas empiler N jobs identiques pendant que Rust traite.
// Retourne true si le job a été inséré, false si dédoublonné.
func EnqueueSimilarityEpreuve(ctx context.Context, pool *pgxpool.Pool, epreuveID, etablissementID string, seuil float64) (bool, error) {
	payload, err := payloadJSON(similarityEpreuvePayload{
		Version:         ContractVersion,
		EpreuveID:       epreuveID,
		EtablissementID: etablissementID,
		SeuilSimilarite: seuil,
	})
	if err != nil {
		return false, err
	}
	var jobID string
	err = db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		err := tx.QueryRow(ctx, `
                        INSERT INTO "jobs" ("id", "type", "payload")
                        SELECT $1, 'similarity.epreuve', $2::jsonb
                        WHERE NOT EXISTS (
                                SELECT 1 FROM "jobs"
                                WHERE "type" = 'similarity.epreuve'
                                  AND "payload"->>'epreuveId' = $3
                                  AND "status" <> 'done'
                                  AND "createdAt" > CURRENT_TIMESTAMP - INTERVAL '24 hours'
                        )
                        RETURNING "id"
                `, uuid.NewString(), payload, epreuveID).Scan(&jobID)
		if errors.Is(err, pgx.ErrNoRows) {
			return nil // doublon dédoublonné — cas nominal, pas une erreur
		}
		if err != nil {
			return fmt.Errorf("insert similarity.epreuve job: %w", err)
		}
		return nil
	})
	return jobID != "", err
}

// EnqueueDocumentExtract — SECT-RUST-WORKER-2 : délègue l'extraction de
// texte d'un document au worker Rust (type 'document.extract', handler
// worker-rs/src/document.rs — port byte-identique de extractTextV2 :
// qpdf + pdftotext + parsing OOXML + normalisation). C'est le gourmand le
// plus visible du bottleneck map : il tournait en SYNCHRONE dans la
// requête HTTP d'upload (budget 45 s, sous-processus + parsing 50 Mo).
//
// Payload : {"version","documentId","url" (URL présignée R2, 24 h),"filename","force"}.
// Rust chaîne ensuite 'document.analyze' (DANS SA transaction) — consommé
// par le worker Go doc_analyzer_worker (l'IA et son failover restent Go,
// audit SECT-RUST-WORKER-2 : IO-bound).
//
// Dédoublonnage 24 h (miroir de EnqueueSimilarityEpreuve) : un clic répété
// sur « Analyser » ne peut pas empiler des jobs pour le même document
// pendant que l'extraction est en cours. Retourne true si le job a été
// inséré, false si dédoublonné.
// Dédoublonnage (SECT-RUST-WORKER-2, distinct de similarity) : ne bloque
// QUE si un job est réellement en attente/en cours (pending/processing) —
// un job 'failed' (ex URL présignée expirée) ne doit JAMAIS bloquer le
// retry utilisateur pendant 24 h.
func EnqueueDocumentExtract(ctx context.Context, pool *pgxpool.Pool, documentID, url, filename string, force bool) (bool, error) {
	payload, err := payloadJSON(documentExtractPayload{
		Version:    ContractVersion,
		DocumentID: documentID,
		URL:        url,
		Filename:   filename,
		Force:      force,
	})
	if err != nil {
		return false, err
	}
	var jobID string
	err = db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		err := tx.QueryRow(ctx, `
                        INSERT INTO "jobs" ("id", "type", "payload", "priority")
                        SELECT $1, 'document.extract', $2::jsonb, 50
                        WHERE NOT EXISTS (
                                SELECT 1 FROM "jobs"
                                WHERE "type" = 'document.extract'
                                  AND "payload"->>'documentId' = $3
                                  AND "status" IN ('pending', 'processing')
                        )
                        RETURNING "id"
                `, uuid.NewString(), payload, documentID).Scan(&jobID)
		if errors.Is(err, pgx.ErrNoRows) {
			return nil // doublon dédoublonné — cas nominal, pas une erreur
		}
		if err != nil {
			return fmt.Errorf("insert document.extract job: %w", err)
		}
		return nil
	})
	return jobID != "", err
}

// EnqueueCorrection — SECT-PERF-1 (vigilance 5 + durabilité, rapport
// d'audit Phase 1) : file DURABLE pour les corrections IA. L'INSERT
// remplace le push canal (CorrectionQueue buf 500 — drop silencieux si
// pleine, jobs perdus au redémarrage) : un INSERT échoue VISIBLEMENT et
// survit aux redémarrages.
//
// Payload : {"version","reponseId","sessionId","questionId","enseignantId"}.
// L'exécution reste 100 % Go (IO-bound LLM, failover multi-providers) :
// le consommateur est CorrectionWorker.StartJobsConsumer (claim TYPÉ
// 'correction.grade' — jamais claimé par le worker Rust,
// RUST_HANDLED_TYPES l'exclut ; invariant claims typés ADR-0014 §5).
//
// Pas de dédoublonnage : le handler ne sélectionne que les réponses avec
// noteIA IS NULL (re-quérir ne re-corrige pas les déjà-corrigées) — même
// sémantique que l'ancien push canal.
func EnqueueCorrection(ctx context.Context, pool *pgxpool.Pool, reponseID, sessionID, questionID, enseignantID string) error {
	payload, err := payloadJSON(correctionGradePayload{
		Version:      ContractVersion,
		ReponseID:    reponseID,
		SessionID:    sessionID,
		QuestionID:   questionID,
		EnseignantID: enseignantID,
	})
	if err != nil {
		return err
	}
	return Enqueue(ctx, pool, "correction.grade", payload)
}
