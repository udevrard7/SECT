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
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/udevrard7/sect/backend/internal/db"
)

// Enqueue insère un job brut dans la file. jobType identifie le handler
// côté worker Rust ; payloadJSON est le contrat JSONB du type (déjà
// sérialisé par l'appelant typé — cf. EnqueueSimilarityEpreuve).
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

// EnqueueSimilarityEpreuve délègue l'analyse de similarité d'une épreuve
// au worker Rust (type 'similarity.epreuve', handler
// worker-rs/src/handlers/similarity.rs — port à l'identique de
// similarity_worker.go : trigrammes Jaccard / tokens / QCU-QCM exact).
//
// Payload : {"epreuveId","etablissementId","seuilSimilarite"}.
//
// Dédoublonnage : n'insère PAS si un job similarity.epreuve existe déjà
// pour ce même epreuveId dans un état non-terminal (pending/processing/
// failed) créé il y a moins de 24 h — le tick de 5 min du worker Go ne
// peut donc pas empiler N jobs identiques pendant que Rust traite.
// Retourne true si le job a été inséré, false si dédoublonné.
func EnqueueSimilarityEpreuve(ctx context.Context, pool *pgxpool.Pool, epreuveID, etablissementID string, seuil float64) (bool, error) {
	var jobID string
	err := db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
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
                `, uuid.NewString(), fmt.Sprintf(
			`{"epreuveId":%q,"etablissementId":%q,"seuilSimilarite":%g}`,
			epreuveID, etablissementID, seuil,
		), epreuveID).Scan(&jobID)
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
// Payload : {"documentId","url" (URL présignée R2, 24 h),"filename","force"}.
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
	var jobID string
	err := db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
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
                `, uuid.NewString(), fmt.Sprintf(
			`{"documentId":%q,"url":%q,"filename":%q,"force":%t}`,
			documentID, url, filename, force,
		), documentID).Scan(&jobID)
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
// Payload : {"reponseId","sessionId","questionId","enseignantId"}.
// L'exécution reste 100 % Go (IO-bound LLM, failover multi-providers) :
// le consommateur est CorrectionWorker.StartJobsConsumer (claim TYPÉ
// 'correction.grade' — jamais claimé par le worker Rust,
// RUST_HANDLED_TYPES l'exclut ; invariant claims typés ADR-0014 §5).
//
// Pas de dédoublonnage : le handler ne sélectionne que les réponses avec
// noteIA IS NULL (re-quérir ne re-corrige pas les déjà-corrigées) — même
// sémantique que l'ancien push canal.
func EnqueueCorrection(ctx context.Context, pool *pgxpool.Pool, reponseID, sessionID, questionID, enseignantID string) error {
	payload := fmt.Sprintf(
		`{"reponseId":%q,"sessionId":%q,"questionId":%q,"enseignantId":%q}`,
		reponseID, sessionID, questionID, enseignantID,
	)
	return Enqueue(ctx, pool, "correction.grade", payload)
}
