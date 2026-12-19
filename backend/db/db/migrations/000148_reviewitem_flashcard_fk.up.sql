-- 000148_reviewitem_flashcard_fk.up.sql
-- ============================================================================
-- Fix HIGHLIGHT-FLASHCARD-1 : les flashcards créées n'apparaissent PAS dans
-- l'onglet Flashcards (et la révision SRS des flashcards n'a jamais fonctionné).
--
-- Cause racine (schéma) :
-- La convention HIGHLIGHT-FLASHCARD-1 stocke l'ID de la FLASHCARD dans
-- ReviewItem."questionId" — or cette colonne porte une FK vers "Question" :
-- tout INSERT échoue sur « violates foreign key constraint
-- "ReviewItem_questionId_fkey" ». L'échec était AVALÉ (best-effort côté
-- usecase) : la flashcard était créée mais sans ReviewItem → invisible dans
-- ListFlashcards (JOIN ReviewItem) et hors file SRS. La feature n'a donc
-- JAMAIS marché en production.
--
-- Fix (additif, sans toucher aux ReviewItems de chapitres existants) :
--   1. Colonne "flashcardId" NULLABLE + FK vers "Flashcard"(id).
--   2. UNIQUE ("userId", "flashcardId") WHERE NOT NULL — un ReviewItem SRS
--      par couple user×flashcard (idempotence) ; les ReviewItems de chapitres
--      (flashcardId NULL) restent hors contrainte.
--   3. Index sur "flashcardId" (jointure ListFlashcards).
--   4. Backfill des flashcards existantes :
--      - la flashcard réelle 551499b0 (19/12 02:29, IP 18.171.56.98)
--        → étudiant ffd4cf3d (même IP que sa practice/generate de 02:38) ;
--      - les 12 flashcards seed (seedflash_001..012, données démo) →
--        l'étudiante démo cmq2fllwf000loev7steneiqk (propriétaire des
--        ReviewItems seed — cohérent avec l'intention des seeds).
-- ============================================================================

ALTER TABLE "ReviewItem" ADD COLUMN "flashcardId" text REFERENCES "Flashcard"("id") ON DELETE CASCADE;

CREATE UNIQUE INDEX "ReviewItem_userId_flashcardId_key"
  ON "ReviewItem"("userId", "flashcardId")
  WHERE "flashcardId" IS NOT NULL;

CREATE INDEX "ReviewItem_flashcardId_idx" ON "ReviewItem"("flashcardId");

-- Backfill 1 : flashcard réelle (créée via l'API avant ce fix).
INSERT INTO "ReviewItem" ("id", "userId", "chapterId", "questionId", "flashcardId",
        "interval", "easeFactor", "repetitions", "nextReviewAt",
        "lastReviewedAt", "createdAt", "updatedAt")
SELECT 'rfb_' || f."id", 'ffd4cf3d-79b1-4cfa-b728-48f1857a6077', NULL, NULL, f."id",
        0, 2.5, 0,
        CURRENT_TIMESTAMP, NULL, f."createdAt", CURRENT_TIMESTAMP
FROM "Flashcard" f
WHERE f."id" = '551499b0-ed9f-466d-83ee-7b7915607c03'
  AND NOT EXISTS (SELECT 1 FROM "ReviewItem" r WHERE r."flashcardId" = f."id");

-- Backfill 2 : flashcards seed → étudiante démo.
INSERT INTO "ReviewItem" ("id", "userId", "chapterId", "questionId", "flashcardId",
        "interval", "easeFactor", "repetitions", "nextReviewAt",
        "lastReviewedAt", "createdAt", "updatedAt")
SELECT 'rfb_' || f."id", 'cmq2fllwf000loev7steneiqk', NULL, NULL, f."id",
        0, 2.5, 0,
        CURRENT_TIMESTAMP, NULL, f."createdAt", CURRENT_TIMESTAMP
FROM "Flashcard" f
WHERE f."id" LIKE 'seedflash_%'
  AND NOT EXISTS (SELECT 1 FROM "ReviewItem" r WHERE r."flashcardId" = f."id");
