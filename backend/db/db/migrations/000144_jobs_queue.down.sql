-- SECT-RUST-WORKER-1 : rollback de la table "jobs" (000144).
-- NB : supprime la file (et les jobs en cours) — à n'utiliser qu'après
-- bascule USE_RUST_WORKER=false et arrêt du service sect-worker.
DROP TABLE IF EXISTS "jobs";
