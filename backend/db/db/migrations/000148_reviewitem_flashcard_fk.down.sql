-- 000148_reviewitem_flashcard_fk.down.sql
-- Retire le lien ReviewItem↔Flashcard et le backfill associé.
DELETE FROM "ReviewItem" WHERE "flashcardId" IS NOT NULL AND "id" LIKE 'rfb_%';
DROP INDEX IF EXISTS "ReviewItem_flashcardId_idx";
DROP INDEX IF EXISTS "ReviewItem_userId_flashcardId_key";
ALTER TABLE "ReviewItem" DROP COLUMN IF EXISTS "flashcardId";
