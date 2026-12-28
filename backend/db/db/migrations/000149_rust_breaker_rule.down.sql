-- Down 000149 — retire la règle système du disjoncteur de délégation au
-- worker Rust (SECT-RUST-WORKER-RESILIENCE-1). Claims ADMIN requis (FORCE
-- RLS, pattern 000136-down). Ne touche ni aux règles créées à la main ni
-- aux autres règles système.

DO $$
DECLARE
    n_left int;
BEGIN
    PERFORM set_config('app.claims.role', 'ADMIN', true);
    PERFORM set_config('app.claims.user_id', 'migration-000149-down', true);

    DELETE FROM "AlertingRule"
        WHERE "code" = 'rust-breaker-ouvert' AND "isSystem" = true;

    SELECT count(*) INTO n_left FROM "AlertingRule"
        WHERE "code" = 'rust-breaker-ouvert';
    IF n_left <> 0 THEN
        RAISE EXCEPTION 'ASSERT 000149-down: règle résiduelle (%)', n_left;
    END IF;
END $$;
