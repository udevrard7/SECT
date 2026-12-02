-- SECT-AUDIT-2026-12 : la colonne "statusIA" était utilisée par le code Go
-- (correction_worker.go — UPDATE "Reponse" SET "statusIA" = …) mais N'EXISTAIT
-- NI en base, NI dans aucune migration : chaque correction IA échouait
-- silencieusement à la persistance (« Failed to update reponse IA » en log,
-- noteIA JAMAIS sauvée). Ajout de la colonne manquante.
--
-- Valeurs utilisées par le code : 'EN_COURS' | 'TERMINE' | 'ERREUR'
-- (TEXT volontairement non contraint — même style que "Soumission"."statutIA"
-- qui est un TEXT, pas un enum, pour rester tolérant aux évolutions).

ALTER TABLE "Reponse" ADD COLUMN "statusIA" TEXT;
