-- SECT-AUDIT-2026-12 : rollback de la colonne "statusIA" (000143).

ALTER TABLE "Reponse" DROP COLUMN IF EXISTS "statusIA";
