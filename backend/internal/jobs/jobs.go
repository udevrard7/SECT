// Package jobs — pont Go → worker Rust (SECT-RUST-WORKER-1).
//
// Canal principal prescrit par l'exploitant : une table "jobs" PostgreSQL
// (migration 000144 — JSONB, pending/processing/done/failed, attempts,
// lastError). Le backend Go INSÈRE (enqueue), le worker Rust consomme
// (claim FOR UPDATE SKIP LOCKED) et écrit les résultats métier dans les
// tables du domaine.
//
// Contrat d'usage :
//   - dépendances Go minimales (pgxpool + uuid ; + gobreaker pour le
//     disjoncteur, seules dépendances runtime du paquet) ;
//   - l'INSERT s'exécute sous claims system (RLS jobs_all_system,
//     is_system()) via db.WithSystemTx ;
//   - chaque type de job définit SON contrat de payload (documenté côté
//     worker-rs/src/handlers) — pas de payload générique non typé ;
//   - dédoublonnage : l'enqueue similarity refuse un doublon si un job du
//     même epreuveId est déjà en attente/en cours/échoué depuis < 24 h
//     (évite le spam de jobs pendant que le worker traite — le tick Go
//     de 5 min ré-inspecte les épreuves qualifiées à chaque cycle).
//
// ─── Classification des capacités : qui a un repli, qui attend ───
//
// SECT-RUST-WORKER-RESILIENCE-1 (tâche 4). Quand le worker Rust ne vidange
// plus la file (disjoncteur ouvert, sonde de file en échec — breaker.go),
// chaque type de job suit SA politique — jamais un « repli général » :
//
//   - document.extract  — REPLI OBLIGATOIRE (capacité critique, visible par
//     l'utilisateur) : l'extraction de texte repart en GO synchrone
//     (usecase.DocumentUseCase.uploadDelegated → fallbackSyncAnalysis à
//     l'upload ; EnsureContenuTexte bascule sur le path Go quand
//     jobs.CanDelegate est faux). Le job non enfilé n'existe pas : rien à
//     annuler, l'utilisateur n'attend pas un worker mort. Rust reprend le
//     relais dès son retour.
//   - correction.grade — REPLI OBLIGATOIRE (critique : une correction perdue
//     est une copie jamais rendue). Consommé par le worker GO
//     (CorrectionWorker.StartJobsConsumer — jamais claimé par Rust,
//     invariant claims typés ADR-0014 §5) : l'échec d'enfilement (DB)
//     retombe sur le canal CorrectionQueue d'origine (handlers certificat et
//     correction_enhanced) — la délégation au worker Rust n'entre pas en jeu
//     et le disjoncteur ne s'applique PAS ici.
//   - similarity.epreuve — LA FILE SUFFIT (calcul post-exam, asynchrone par
//     nature, personne n'attend) : PAS de repli complet. Le tick Go
//     n'enfile rien tant que le worker est indisponible ; les jobs déjà en
//     file attendent le retour du worker (reaper + backoff les remettent en
//     pending) et le prochain cycle réenfile ce qui manque. Le path Go
//     complet de similarity_worker.go reste conservé pour le retour
//     arrière manuel (USE_RUST_WORKER=false), pas comme repli automatique.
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
	"time"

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

// similarityEpreuvePayloadJSON — contrat 'similarity.epreuve' sérialisé.
func similarityEpreuvePayloadJSON(epreuveID, etablissementID string, seuil float64) (string, error) {
	return payloadJSON(similarityEpreuvePayload{
		Version:         ContractVersion,
		EpreuveID:       epreuveID,
		EtablissementID: etablissementID,
		SeuilSimilarite: seuil,
	})
}

// documentExtractPayloadJSON — contrat 'document.extract' sérialisé.
func documentExtractPayloadJSON(documentID, url, filename string, force bool) (string, error) {
	return payloadJSON(documentExtractPayload{
		Version:    ContractVersion,
		DocumentID: documentID,
		URL:        url,
		Filename:   filename,
		Force:      force,
	})
}

// correctionGradePayloadJSON — contrat 'correction.grade' sérialisé.
func correctionGradePayloadJSON(reponseID, sessionID, questionID, enseignantID string) (string, error) {
	return payloadJSON(correctionGradePayload{
		Version:      ContractVersion,
		ReponseID:    reponseID,
		SessionID:    sessionID,
		QuestionID:   questionID,
		EnseignantID: enseignantID,
	})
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
	// Disjoncteur de délégation (breaker.go) : sonde de file AVANT l'INSERT ;
	// ErrCircuitOpen / ErrWorkerStalled = worker indisponible (IsUnavailable).
	payload, err := similarityEpreuvePayloadJSON(epreuveID, etablissementID, seuil)
	if err != nil {
		return false, err
	}
	var jobID string
	err = delegate(ctx, func() error {
		return db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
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
	payload, err := documentExtractPayloadJSON(documentID, url, filename, force)
	if err != nil {
		return false, err
	}
	var jobID string
	err = delegate(ctx, func() error {
		return db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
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
	payload, err := correctionGradePayloadJSON(reponseID, sessionID, questionID, enseignantID)
	if err != nil {
		return err
	}
	return Enqueue(ctx, pool, "correction.grade", payload)
}

// ─── Statut confirmé en base (SECT-RUST-WORKER-RESILIENCE-1, tâche 2) ───
//
// Le traitement d'un job par le worker Rust est ASYNCHRONE : un INSERT
// réussi ne prouve rien sur l'exécution. Go ne considère donc une tâche
// déléguée TERMINÉE qu'après lecture du statut final en base (LookupJob /
// AwaitOutcome), et n'écrit JAMAIS un statut terminal deux fois
// (ConfirmOutcome — idempotent, sans double comptage).

// JobStatus — valeur de la colonne "status" (migration 000144).
type JobStatus string

const (
	JobPending    JobStatus = "pending"
	JobProcessing JobStatus = "processing"
	JobDone       JobStatus = "done"
	JobFailed     JobStatus = "failed"
)

// Terminal — 'done' et 'failed' sont les seuls états finaux : plus aucun
// consommateur ne reprendra le job.
func (s JobStatus) Terminal() bool { return s == JobDone || s == JobFailed }

// ErrJobNotFound — identifiant inconnu de la table "jobs" (purgé ou
// jamais inséré).
var ErrJobNotFound = errors.New("jobs: identifiant de job introuvable")

// JobRecord — état confirmé d'un job, lu en base.
type JobRecord struct {
	ID          string
	Type        string
	Status      JobStatus
	Attempts    int
	MaxAttempts int
	LastError   *string
	CreatedAt   time.Time
	StartedAt   *time.Time
	FinishedAt  *time.Time
}

// LookupJob lit le statut confirmé d'un job par son identifiant (claims
// system — la policy jobs_all_system est system-only). ErrJobNotFound si
// l'identifiant est inconnu.
func LookupJob(ctx context.Context, pool *pgxpool.Pool, jobID string) (JobRecord, error) {
	var rec JobRecord
	err := db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		row := tx.QueryRow(ctx, `
                        SELECT "id", "type", "status", "attempts", "maxAttempts", "lastError",
                               "createdAt", "startedAt", "finishedAt"
                        FROM "jobs"
                        WHERE "id" = $1
                `, jobID)
		if err := row.Scan(&rec.ID, &rec.Type, &rec.Status, &rec.Attempts, &rec.MaxAttempts,
			&rec.LastError, &rec.CreatedAt, &rec.StartedAt, &rec.FinishedAt); err != nil {
			if errors.Is(err, pgx.ErrNoRows) {
				return ErrJobNotFound
			}
			return fmt.Errorf("lookup job %s: %w", jobID, err)
		}
		return nil
	})
	return rec, err
}

// ConfirmOutcome — écrit un statut TERMINAL ('done' / 'failed') UNE SEULE
// fois : le UPDATE ne s'applique que si le job n'est pas déjà terminal.
// Retourne (false, nil) quand le statut était déjà confirmé : un statut
// reçu deux fois est IGNORÉ — pas de second finishedAt, pas de seconde
// écriture de lastError, pas de double comptage.
//
// lastError vide → NULL (un 'done' efface la dernière erreur, parité avec
// complete_job côté Rust) ; pour 'failed' c'est le diagnostic conservé.
// Le worker Rust finalise ses propres jobs (db.rs complete_job / fail_job)
// ; cette fonction est le chemin des consommateurs Go et des replis qui
// concluent un job en base.
func ConfirmOutcome(ctx context.Context, pool *pgxpool.Pool, jobID string, status JobStatus, lastError string) (bool, error) {
	if !status.Terminal() {
		return false, fmt.Errorf("jobs: ConfirmOutcome exige un statut terminal (done/failed), reçu %q", status)
	}
	applied := false
	err := db.WithSystemTx(ctx, pool, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, `
                        UPDATE "jobs"
                        SET "status" = $2,
                            "finishedAt" = CURRENT_TIMESTAMP,
                            "lastError" = NULLIF($3, ''),
                            "updatedAt" = CURRENT_TIMESTAMP
                        WHERE "id" = $1
                          AND "status" NOT IN ('done', 'failed')
                `, jobID, string(status), lastError)
		if err != nil {
			return fmt.Errorf("confirm outcome job %s: %w", jobID, err)
		}
		applied = tag.RowsAffected() == 1
		return nil
	})
	return applied, err
}

// AwaitOutcome — ne considère la tâche terminée qu'après confirmation en
// base : sonde le job jusqu'à statut terminal, ou rend la main sur
// épuisement du contexte (l'appelant borne l'attente — jamais d'attente
// infinie). La lecture est idempotente : un statut terminal lu plusieurs
// fois retourne le même enregistrement, sans double comptage.
func AwaitOutcome(ctx context.Context, pool *pgxpool.Pool, jobID string, poll time.Duration) (JobRecord, error) {
	if poll <= 0 {
		poll = time.Second
	}
	ticker := time.NewTicker(poll)
	defer ticker.Stop()
	for {
		rec, err := LookupJob(ctx, pool, jobID)
		if err != nil {
			return JobRecord{}, err
		}
		if rec.Status.Terminal() {
			return rec, nil
		}
		select {
		case <-ctx.Done():
			return rec, fmt.Errorf("jobs: job %s non confirmé terminal avant l'échéance (dernier statut %q): %w",
				jobID, rec.Status, ctx.Err())
		case <-ticker.C:
		}
	}
}
