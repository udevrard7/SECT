-- SECT-PERF-1 (vigilance 3 du rapport d'audit Phase 1) : deux index
-- manquants sur des tables chaudes.
--
--   1. "AIFailoverEvent"("createdAt") — table append-only SANS index ni
--      purge (pire constat de l'audit) : toute lecture récente = seq scan
--      complet sur une table qui ne fait que croître. L'index couvre le
--      filtre temporel standard des consultations (failover récents).
--   2. "Question"("auteurId") — filtre chaud côté enseignant (mes
--      questions par auteur) sans index.
--
-- Convention du projet : CREATE INDEX simple (transactionnel, cohérent
-- avec 000003_create_indexes) ; tables petites/moyennes, build rapide.
-- La purge de rétention AIFailoverEvent (90 j) est implémentée côté Go
-- (cleanup_worker.go, même cycle 24 h que les purges users).

CREATE INDEX "AIFailoverEvent_createdAt_idx" ON "AIFailoverEvent"("createdAt");
CREATE INDEX "Question_auteurId_idx" ON "Question"("auteurId");

-- Purge de rétention (côté Go, cleanup_worker) : policy DELETE system-only,
-- même patron que jobs_all_system (000144). Auparavant AIFailoverEvent
-- n'avait AUCUNE policy DELETE → purge impossible sous RLS (append-only
-- à vie). Les autres rôles ne peuvent toujours pas supprimer d'événements.
ALTER TABLE "AIFailoverEvent" ENABLE ROW LEVEL SECURITY;
CREATE POLICY "AIFailoverEvent_delete_system" ON "AIFailoverEvent"
    FOR DELETE TO PUBLIC
    USING (is_system());
