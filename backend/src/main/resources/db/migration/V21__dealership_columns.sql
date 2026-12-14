-- V21 — Expand step: dealership and site columns on existing tables (MD-09, MD-10;
-- TENANCY_DESIGN_REVIEW_2026-12-14 rev 7 §5 and §8; authorised by the user 2026-12-14 14:22).
--
-- Additive and backward compatible (AGENTS.md §6.6). Each column is added WITH a transitional DEFAULT
-- equal to Cargem's id (looked up by code, never a literal). PostgreSQL stores a constant default in the
-- catalogue, so existing rows read Cargem immediately without being rewritten: no UPDATE runs, the
-- append-only trigger on audit_logs never fires, and the migration is instant on large tables. The
-- previous application version keeps inserting, and its rows land in Cargem through the default.
--
-- Not in V21: NOT NULL, dropping the defaults, composite parent/child FKs, per-dealership unique indexes,
-- the user_roles primary key, and every application change (V22); RLS (V23). No yard area is assigned
-- to a site (TQ-5): stock_locations.site_id and vehicles.current_site_id stay NULL.

DO $$
DECLARE
    v_cargem  BIGINT;
    v_default BIGINT;
    v_table   TEXT;
    -- §5 classification: every table that carries dealership_id. Children are listed with their parents;
    -- at V21 every parent and child is Cargem's, so parent/child agreement holds by construction.
    v_tables  TEXT[] := ARRAY[
        -- identity-scoped
        'user_roles',
        -- shared across a dealership's sites
        'customers', 'customer_vehicle_interests', 'teams', 'team_members', 'api_clients', 'lead_intake',
        'numbering_sequences', 'stored_files', 'pipeline_stages', 'lead_sources', 'lost_reasons',
        'activity_templates', 'stage_automations',
        -- operational
        'leads', 'vehicles', 'stock_locations',
        -- children
        'lead_assignments', 'lead_stage_history', 'lead_messages', 'crm_activities', 'lead_vehicles',
        'vehicle_files',
        -- audit (nullable for platform events once V22 removes the default, TQ-10)
        'audit_logs'
    ];
BEGIN
    SELECT id, default_site_id INTO v_cargem, v_default FROM dealerships WHERE code = 'CARGEM';
    IF v_cargem IS NULL OR v_default IS NULL THEN
        RAISE EXCEPTION 'V21: dealership CARGEM or its default site is missing (V20 not applied?)';
    END IF;

    FOREACH v_table IN ARRAY v_tables LOOP
        EXECUTE format('ALTER TABLE %I ADD COLUMN dealership_id BIGINT DEFAULT %s', v_table, v_cargem);
        EXECUTE format(
            'ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (dealership_id) REFERENCES dealerships (id)'
            || ' ON DELETE RESTRICT NOT VALID',
            v_table, 'fk_' || v_table || '_dealership');
        EXECUTE format('ALTER TABLE %I VALIDATE CONSTRAINT %I', v_table, 'fk_' || v_table || '_dealership');
    END LOOP;

    -- Leads: every existing lead, and any lead the previous application version creates before V22, is at
    -- the dealership's default site (TQ-4b) — Rainham, read from default_site_id.
    EXECUTE format('ALTER TABLE leads ADD COLUMN site_id BIGINT DEFAULT %s', v_default);
END $$;

-- Site columns. The composite FKs keep each site inside the row's own dealership.
ALTER TABLE leads
    ADD CONSTRAINT fk_leads_site
        FOREIGN KEY (site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT;
CREATE INDEX ix_leads_site ON leads (site_id);

-- A vehicle's live position (TQ-3a). Unknown for existing vehicles: left NULL, never defaulted.
ALTER TABLE vehicles ADD COLUMN current_site_id BIGINT;
ALTER TABLE vehicles
    ADD CONSTRAINT fk_vehicles_current_site
        FOREIGN KEY (current_site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT;
CREATE INDEX ix_vehicles_current_site ON vehicles (current_site_id);

-- Yard areas belong to a site; the mapping comes from the user (TQ-5). Left NULL.
ALTER TABLE stock_locations ADD COLUMN site_id BIGINT;
ALTER TABLE stock_locations
    ADD CONSTRAINT fk_stock_locations_site
        FOREIGN KEY (site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT;
CREATE INDEX ix_stock_locations_site ON stock_locations (site_id);

-- Support access is traceable in the audit trail (MD-08): which grant an action was taken under.
ALTER TABLE audit_logs ADD COLUMN support_grant_id BIGINT;
ALTER TABLE audit_logs
    ADD CONSTRAINT fk_audit_logs_support_grant
        FOREIGN KEY (support_grant_id) REFERENCES dealership_access_grants (id) ON DELETE RESTRICT;
CREATE INDEX ix_audit_support_grant ON audit_logs (support_grant_id) WHERE support_grant_id IS NOT NULL;

-- Users created after V20 (the start-up administrator, or anyone added through the application) have no
-- membership yet. Same status validation as V20.
INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope, ended_at, end_reason)
SELECT u.id,
       d.id,
       CASE
           WHEN u.deleted_at IS NOT NULL THEN 'ENDED'
           WHEN u.status = 'ACTIVE'      THEN 'ACTIVE'
           ELSE 'SUSPENDED'
       END,
       'ALL',
       u.deleted_at,
       CASE WHEN u.deleted_at IS NOT NULL THEN 'User deleted before V21' END
FROM users u
CROSS JOIN dealerships d
WHERE d.code = 'CARGEM'
  AND NOT EXISTS (SELECT 1 FROM dealership_memberships m WHERE m.user_id = u.id);

-- Guard.
DO $$
DECLARE
    v_cargem  BIGINT;
    v_default BIGINT;
    v_table   TEXT;
    v_count   BIGINT;
BEGIN
    SELECT id, default_site_id INTO v_cargem, v_default FROM dealerships WHERE code = 'CARGEM';

    FOR v_table IN
        SELECT c.table_name FROM information_schema.columns c
        WHERE c.table_schema = 'public' AND c.column_name = 'dealership_id'
          AND c.table_name NOT IN ('sites', 'dealership_memberships', 'user_sites', 'dealership_access_grants')
    LOOP
        EXECUTE format('SELECT count(*) FROM %I WHERE dealership_id IS DISTINCT FROM %s', v_table, v_cargem)
            INTO v_count;
        IF v_count <> 0 THEN
            RAISE EXCEPTION 'V21 guard: % rows of % are not Cargem''s', v_count, v_table;
        END IF;
    END LOOP;

    IF (SELECT count(*) FROM information_schema.columns
        WHERE table_schema = 'public' AND column_name = 'dealership_id') <> 28 THEN
        RAISE EXCEPTION 'V21 guard: expected dealership_id on 24 existing + 4 V20 tables';
    END IF;

    IF EXISTS (SELECT 1 FROM leads WHERE site_id IS DISTINCT FROM v_default) THEN
        RAISE EXCEPTION 'V21 guard: a lead is not at the default site';
    END IF;
    IF EXISTS (SELECT 1 FROM stock_locations WHERE site_id IS NOT NULL)
       OR EXISTS (SELECT 1 FROM vehicles WHERE current_site_id IS NOT NULL) THEN
        RAISE EXCEPTION 'V21 guard: no yard area or vehicle may be placed at a site by migration';
    END IF;
    IF EXISTS (SELECT 1 FROM users u
               WHERE NOT EXISTS (SELECT 1 FROM dealership_memberships m WHERE m.user_id = u.id)) THEN
        RAISE EXCEPTION 'V21 guard: a user has no dealership membership';
    END IF;
    IF EXISTS (SELECT 1 FROM user_roles r
               WHERE NOT EXISTS (SELECT 1 FROM dealership_memberships m
                                 WHERE m.user_id = r.user_id AND m.dealership_id = r.dealership_id)) THEN
        RAISE EXCEPTION 'V21 guard: a role assignment has no membership in its dealership';
    END IF;
    IF (SELECT count(*) FROM platform_permission_assignments) <> 0 THEN
        RAISE EXCEPTION 'V21 guard: no platform permission may be assigned by a migration';
    END IF;
END $$;
