-- 000146_flashcard_student_rls.down.sql
-- Restaure les policies Flashcard d'avant la branche étudiant (000024).
DROP POLICY IF EXISTS "Flashcard_modify" ON "Flashcard";
CREATE POLICY "Flashcard_modify" ON "Flashcard" FOR ALL TO PUBLIC
  USING (document_owned_by_me("documentId"))
  WITH CHECK (document_owned_by_me("documentId"));

DROP POLICY IF EXISTS "Flashcard_select" ON "Flashcard";
CREATE POLICY "Flashcard_select" ON "Flashcard" FOR SELECT TO PUBLIC USING (
  "documentId" IS NULL OR document_owned_by_me("documentId")
);
