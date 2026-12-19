-- 000146_flashcard_student_rls.up.sql
-- ============================================================================
-- Fix EXAM-PREP-FLASHCARD-RLS : « create flashcard: ERROR: new row violates
-- row-level security policy for table "Flashcard" (SQLSTATE 42501) » —
-- la création de flashcards échoue en « erreur interne » sur /exam-prep.
--
-- Cause racine (couche DB) :
-- Les policies Flashcard (migration 000024) s'appuient exclusivement sur
-- document_owned_by_me("documentId") — or un étudiant n'est JAMAIS owner
-- d'un document (ce sont les enseignants qui uploadent). L'INSERT échoue
-- donc pour 100 % des étudiants, alors que la migration 000034 a déjà
-- corrigé ce même défaut pour Document_select et Chapter_select
-- (visibilité via l'UE de la filière de l'étudiant).
--
-- Fix :
-- On ajoute la même branche is_etudiant() que 000034 : un étudiant peut
-- INSÉRER/SELECT des Flashcard dont le document appartient à une UE de sa
-- filière. L'appartenance personnelle reste assurée par ReviewItem
-- (userId = current_user_id(), policy ReviewItem_all_owner) : l'API ne
-- liste que les flashcards de l'utilisateur (JOIN ReviewItem).
--
-- Compatibilité : is_etudiant() (000006) et current_user_filiere_id()
-- (000020) existent déjà. Aucune nouvelle fonction nécessaire.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Flashcard_modify : branche is_etudiant() (INSERT/UPDATE/DELETE)
-- ----------------------------------------------------------------------------
DROP POLICY IF EXISTS "Flashcard_modify" ON "Flashcard";
CREATE POLICY "Flashcard_modify" ON "Flashcard" FOR ALL TO PUBLIC
  USING (
    document_owned_by_me("documentId")
    OR (is_etudiant() AND EXISTS (
      SELECT 1 FROM "Document" d
      JOIN "UniteEnseignement" ue ON ue."id" = d."uniteEnseignementId"
      WHERE d."id" = "Flashcard"."documentId"
        AND ue."filiereId" = current_user_filiere_id()
    ))
  )
  WITH CHECK (
    document_owned_by_me("documentId")
    OR (is_etudiant() AND EXISTS (
      SELECT 1 FROM "Document" d
      JOIN "UniteEnseignement" ue ON ue."id" = d."uniteEnseignementId"
      WHERE d."id" = "Flashcard"."documentId"
        AND ue."filiereId" = current_user_filiere_id()
    ))
  );

-- ----------------------------------------------------------------------------
-- Flashcard_select : même branche is_etudiant()
-- (sinon l'étudiant ne pourrait pas relire ses propres flashcards)
-- ----------------------------------------------------------------------------
DROP POLICY IF EXISTS "Flashcard_select" ON "Flashcard";
CREATE POLICY "Flashcard_select" ON "Flashcard" FOR SELECT TO PUBLIC USING (
  ("documentId" IS NULL)
  OR document_owned_by_me("documentId")
  OR (is_etudiant() AND EXISTS (
    SELECT 1 FROM "Document" d
    JOIN "UniteEnseignement" ue ON ue."id" = d."uniteEnseignementId"
    WHERE d."id" = "Flashcard"."documentId"
      AND ue."filiereId" = current_user_filiere_id()
  ))
);
