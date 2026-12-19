-- 000147_question_student_rls.up.sql
-- ============================================================================
-- Fix EXAM-PREP-PRACTICE-VISIBILITY : suite de 000146. Après la génération
-- d'entraînement (insérée avec claims system-worker), l'étudiant ne voit
-- AUCUNE question : /api/exam-prep/question-bank renvoie 200 + 0 questions.
--
-- Cause racine (couche DB) :
-- Question_select (migration 000024) ne contient, pour is_etudiant(), QUE la
-- branche « question rattachée à une SessionPassation de l'étudiant » (les
-- questions d'épreuve). Les questions d'entraînement générées pour un
-- document (auteurId = l'étudiant, ou un camarade de la filière — banque
-- partagée QUESTION-BANK-1) ne satisfont aucune branche → invisibles.
-- Conséquence aggravante : le cache QUESTION-BANK-1 (GetCachedQuestions,
-- claims étudiant) ne voit rien non plus → chaque demande paie un appel IA
-- pour un résultat que l'étudiant ne peut pas consulter.
--
-- Fix :
-- On ajoute à la branche is_etudiant() :
--   a) ses propres questions ("auteurId" = current_user_id()) — symétrique
--      de la branche is_enseignant() ;
--   b) les questions des documents dont l'UE appartient à sa filière
--      (même règle de visibilité que Document_select/Chapter_select 000034
--      et Flashcard 000146 — banque d'entraînement partagée par document).
--
-- Compatibilité : is_etudiant() (000006), current_user_filiere_id() (000020).
-- ============================================================================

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
  OR (is_etudiant() AND (
    ("auteurId" = current_user_id())
    OR EXISTS (
      SELECT 1 FROM "Document" d
      JOIN "UniteEnseignement" ue ON ue."id" = d."uniteEnseignementId"
      WHERE d."id" = "Question"."documentId"
        AND ue."filiereId" = current_user_filiere_id()
    )
    OR EXISTS (
      SELECT 1 FROM "EpreuveQuestion" eq
      JOIN "SessionPassation" sp ON sp."epreuveId" = eq."epreuveId"
      WHERE eq."questionId" = "Question".id AND sp."etudiantId" = current_user_id()
    )
  ))
);
