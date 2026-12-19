-- 000147_question_student_rls.down.sql
-- Restaure Question_select d'avant la visibilité entraînement étudiant (000024).
DROP POLICY IF EXISTS "Question_select" ON "Question";
CREATE POLICY "Question_select" ON "Question" FOR SELECT TO PUBLIC USING (
  (is_enseignant() AND (("auteurId" = current_user_id()) OR ("auteurId" IS NULL)))
  OR (is_responsable() AND EXISTS (
    SELECT 1 FROM "EpreuveQuestion" eq
    WHERE eq."questionId" = "Question".id AND epreuve_in_my_etab(eq."epreuveId")
  ))
  OR (is_admin() AND EXISTS (
    SELECT 1 FROM "EpreuveQuestion" eq
    WHERE eq."questionId" = "Question".id AND admin_has_etablissement_access(epreuve_etab_id(eq."epreuveId"))
  ))
  OR (is_etudiant() AND EXISTS (
    SELECT 1 FROM "EpreuveQuestion" eq
    JOIN "SessionPassation" sp ON sp."epreuveId" = eq."epreuveId"
    WHERE eq."questionId" = "Question".id AND sp."etudiantId" = current_user_id()
  ))
);
