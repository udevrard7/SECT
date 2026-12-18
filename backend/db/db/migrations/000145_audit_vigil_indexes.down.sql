-- SECT-PERF-1 (vigilance 3) : rollback des index de 000145.
DROP INDEX "AIFailoverEvent_createdAt_idx";
DROP INDEX "Question_auteurId_idx";
DROP POLICY "AIFailoverEvent_delete_system" ON "AIFailoverEvent";
