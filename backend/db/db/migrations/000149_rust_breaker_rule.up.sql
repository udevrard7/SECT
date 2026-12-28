-- Migration 000149 — SECT-RUST-WORKER-RESILIENCE-1 (point d'attention
-- « règle d'alerte non seedée ») : règle SYSTÈME du disjoncteur de la
-- délégation au worker Rust.
--
-- Contexte (ADR-0014 §7) : quand le worker Rust ne vidange plus la file
-- « jobs » (service sect-worker arrêté, VM2 suspendue, backlog qui ne
-- recule plus), le backend Go ouvre un DISJONCTEUR (internal/jobs/breaker.go)
-- et bascule SEUL sur ses chemins de repli — extraction de texte en Go
-- synchrone, similarité post-exam en attente de la file. Rien ne casse
-- pour l'utilisateur, mais la plateforme tourne DÉGRADÉE (charge CPU sur le
-- process API, similarité en retard) : c'est exactement ce que l'onglet
-- Alertes doit voir SANS que personne n'ait à créer la règle à la main.
--
-- Métrique rust_breaker_open (catalogue monitoring/rules.go) : 1 quand le
-- disjoncteur est ouvert OU semi-ouvert, 0 sinon — mesurée EN MÉMOIRE,
-- toujours évaluable (jamais « non configurée »). La règle se désarme
-- d'elle-même à la fermeture du disjoncteur.
--
-- Décision exploitant (SECT-RUST-WORKER-RESILIENCE-1) : ERROR (pas
-- CRITICAL — replis actifs, aucune coupure utilisateur) ; canaux in-app +
-- Discord (canal principal, pattern 000134/000135/000136) ; cooldown 6 h
-- (un worker absent des jours ne doit pas spammer, mais doit rappeler).
--
-- NB : claims ADMIN requis pour l'INSERT — FORCE RLS posé par 000133,
-- policy AlertingRule_insert = is_admin() OR is_system() (pattern
-- set_config de 000134/000135/000136). Down : DELETE de la règle.

DO $$
DECLARE
    n_total int; n_rule int; chans_ok boolean;
BEGIN
    PERFORM set_config('app.claims.role', 'ADMIN', true);
    PERFORM set_config('app.claims.user_id', 'migration-000149', true);

    INSERT INTO "AlertingRule" ("id", "code", "label", "description", "metric", "comparator",
        "threshold", "severite", "enabled", "cooldownMinutes",
        "notifyInApp", "notifyDiscord", "notifySlack", "notifyEmail", "isSystem", "createdById")
    VALUES
        ('rule-rust-breaker-ouvert', 'rust-breaker-ouvert',
            'Disjoncteur worker Rust ouvert (Go sur ses replis)',
            'La délégation au worker Rust est suspendue (SECT-RUST-WORKER-RESILIENCE-1) : la file jobs n''a pas été vidangée depuis plus de 30 min (RUST_WORKER_STALL). Causes : service sect-worker arrêté, VM2 suspendue, ou worker débordé. Go traite lui-même l''extraction de texte (synchrone dans l''API) et la similarité post-exam attend. Diagnostics : /overview → rustDelegation (état, échecs consécutifs, seuils) ; sur la VM2 : systemctl status sect-worker puis journalctl -u sect-worker -n 100. La règle se désarme seule à la fermeture du disjoncteur (événement « rust-delegation » résolu dans /monitoring).',
            'rust_breaker_open', 'SUP_EGAL', 1, 'ERROR', true, 360,
            true, true, false, false, true, NULL)
    ON CONFLICT ("code") DO NOTHING;

    -- ASSERTs (pattern 000133/000134/000135/000136)
    SELECT count(*) INTO n_total FROM "AlertingRule" WHERE "code" = 'rust-breaker-ouvert';
    IF n_total <> 1 THEN
        RAISE EXCEPTION 'ASSERT 000149: 1 règle système attendue, % trouvée(s)', n_total;
    END IF;

    SELECT count(*) INTO n_rule FROM "AlertingRule"
        WHERE "code" = 'rust-breaker-ouvert' AND "metric" = 'rust_breaker_open'
          AND "comparator" = 'SUP_EGAL' AND "threshold" = 1 AND "severite" = 'ERROR'
          AND "enabled" = true AND "cooldownMinutes" = 360 AND "isSystem" = true;
    IF n_rule <> 1 THEN
        RAISE EXCEPTION 'ASSERT 000149: paramètres inattendus (%)', n_rule;
    END IF;

    SELECT ("notifyInApp" = true AND "notifyDiscord" = true
            AND "notifySlack" = false AND "notifyEmail" = false)
        INTO chans_ok FROM "AlertingRule" WHERE "code" = 'rust-breaker-ouvert';
    IF NOT chans_ok THEN
        RAISE EXCEPTION 'ASSERT 000149: canaux inattendus (in-app + Discord attendus, pattern 000134/000135)';
    END IF;
END $$;
