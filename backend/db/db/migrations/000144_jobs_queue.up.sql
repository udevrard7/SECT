-- SECT-RUST-WORKER-1 : table "jobs" — file d'attente générique PostgreSQL
-- pour le worker Rust (worker-rs/), canal principal prescrit par l'exploitant :
-- une table jobs (JSONB, pending/processing/done/failed, attempts, lastError).
--
-- Producteurs : le backend Go (internal/jobs — enqueue sous claims system via
-- db.WithSystemTx). Consommateur : le worker Rust (/opt/sect/bin/sect-worker,
-- systemd sect-worker.service sur VM2) qui claim via
-- SELECT ... FOR UPDATE SKIP LOCKED (pattern promotion_worker.go §13).
--
-- Conventions du projet : identifiants TEXT fournis par le client (uuid v4),
-- horodatages TIMESTAMP(3), camelCase quoté, RLS activée + policy system-only
-- (identique à SimilarityReport_modify_system, migration 000108 : FOR ALL TO
-- PUBLIC USING is_system() WITH CHECK is_system() — le propriétaire
-- neondb_owner n'est pas soumis à la RLS, l'exploitant peut inspecter la file).
--
-- Champs :
--   type        : discriminant du handler Rust ('similarity.epreuve', 'rust.echo'…)
--   payload     : JSONB libre (contrat propre à chaque type)
--   status      : 'pending' | 'processing' | 'done' | 'failed'
--   priority    : plus petit = plus prioritaire (défaut 100)
--   attempts    : incrémenté AU CLAIM (même sémantique que maxAttempts)
--   maxAttempts : au-delà d'échecs, status='failed' définitif
--   lastError   : dernière erreur rencontrée (diagnostic)
--   runAfter    : anti-départ + backoff exponentiel des retries
--   lockedAt/lockedBy : verrou du claim — jobs 'processing' orphelins repris
--                 par le reaper du worker Rust (reset en 'pending').

CREATE TABLE "jobs" (
    "id" TEXT NOT NULL,
    "type" TEXT NOT NULL,
    "payload" JSONB NOT NULL DEFAULT '{}',
    "status" TEXT NOT NULL DEFAULT 'pending',
    "priority" INT NOT NULL DEFAULT 100,
    "attempts" INT NOT NULL DEFAULT 0,
    "maxAttempts" INT NOT NULL DEFAULT 3,
    "lastError" TEXT,
    "runAfter" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "lockedAt" TIMESTAMP(3),
    "lockedBy" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "startedAt" TIMESTAMP(3),
    "finishedAt" TIMESTAMP(3),
    CONSTRAINT "jobs_pkey" PRIMARY KEY ("id")
);

-- Claim : pending arrivés à échéance, priorité puis ancienneté (FIFO).
CREATE INDEX "jobs_claim_idx" ON "jobs" ("status", "priority", "createdAt");
-- Reaper : reset des 'processing' orphelins (lockedAt ancien).
CREATE INDEX "jobs_reaper_idx" ON "jobs" ("lockedAt") WHERE "status" = 'processing';
-- Purge : les 'done' vieux de 7 jours sont supprimables.
CREATE INDEX "jobs_purge_idx" ON "jobs" ("finishedAt") WHERE "status" = 'done';

-- RLS : system-only (Go = WithSystemTx, Rust = SET LOCAL app.claims.*).
ALTER TABLE "jobs" ENABLE ROW LEVEL SECURITY;
CREATE POLICY "jobs_all_system" ON "jobs"
    FOR ALL TO PUBLIC
    USING (is_system())
    WITH CHECK (is_system());
