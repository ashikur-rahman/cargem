-- V22 — Contract step: every dealership-scoped row is required to belong to a dealership, and every
-- reference between dealership-scoped rows stays inside one dealership (MD-09; TENANCY_DESIGN_REVIEW
-- 2026-12-14 rev 7 §1.2, §4.2, §8; approved by the user 2026-12-14 15:08).
--
-- Ships with the application version that sets dealership_id from the signed-in dealership (ADR-096).
-- After this migration the previous application version can no longer write: the transitional defaults
-- it relied on are gone. That is the contract step of ADR-026's expand/migrate/contract, as planned.
--
-- Rows are not rewritten. NOT NULL, defaults, keys and constraints change; data does not, except:
--   * users created by the previous version after V21 receive their membership (same rule as V20/V21);
--   * server-side sessions are cleared, because the signed-in principal changes shape (design §8).
--
-- Not in V22: RLS (V23), yard areas (V22_1), platform administrator start-up, NOT NULL on
-- stock_locations.site_id and vehicles.current_site_id (their positions are not all known).

-- 1. Memberships for users the previous application version created after V21.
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
       CASE WHEN u.deleted_at IS NOT NULL THEN 'User deleted before V22' END
FROM users u
CROSS JOIN dealerships d
WHERE d.code = 'CARGEM'
  AND NOT EXISTS (SELECT 1 FROM dealership_memberships m WHERE m.user_id = u.id);

-- 2. Defaults off, NOT NULL on. audit_logs keeps a nullable column: platform events have no dealership
--    (TQ-10). The V21 defaults mean no row can be NULL here; the guard below proves it before and after.
DO $$
DECLARE
    v_table TEXT;
    v_count BIGINT;
    v_tables TEXT[] := ARRAY[
        'user_roles',
        'customers', 'customer_vehicle_interests', 'teams', 'team_members', 'api_clients', 'lead_intake',
        'numbering_sequences', 'stored_files', 'pipeline_stages', 'lead_sources', 'lost_reasons',
        'activity_templates', 'stage_automations',
        'leads', 'vehicles', 'stock_locations',
        'lead_assignments', 'lead_stage_history', 'lead_messages', 'crm_activities', 'lead_vehicles',
        'vehicle_files'
    ];
BEGIN
    FOREACH v_table IN ARRAY v_tables LOOP
        EXECUTE format('SELECT count(*) FROM %I WHERE dealership_id IS NULL', v_table) INTO v_count;
        IF v_count <> 0 THEN
            RAISE EXCEPTION 'V22: % rows of % have no dealership', v_count, v_table;
        END IF;
        EXECUTE format('ALTER TABLE %I ALTER COLUMN dealership_id DROP DEFAULT', v_table);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN dealership_id SET NOT NULL', v_table);
    END LOOP;
END $$;

ALTER TABLE audit_logs ALTER COLUMN dealership_id DROP DEFAULT;

-- Every lead is at a site; the application chooses it (the creator's primary site, else the dealership's
-- default site). The V21 default (Rainham) is removed so that choice can never be skipped silently.
ALTER TABLE leads ALTER COLUMN site_id DROP DEFAULT;
ALTER TABLE leads ALTER COLUMN site_id SET NOT NULL;

-- 3. Parents expose (id, dealership_id) so children can reference both.
ALTER TABLE leads                    ADD CONSTRAINT uq_leads_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE customers                ADD CONSTRAINT uq_customers_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE lead_sources             ADD CONSTRAINT uq_lead_sources_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE pipeline_stages          ADD CONSTRAINT uq_pipeline_stages_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE lost_reasons             ADD CONSTRAINT uq_lost_reasons_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE activity_templates       ADD CONSTRAINT uq_activity_templates_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE api_clients              ADD CONSTRAINT uq_api_clients_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE teams                    ADD CONSTRAINT uq_teams_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE stored_files             ADD CONSTRAINT uq_stored_files_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE vehicles                 ADD CONSTRAINT uq_vehicles_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE stock_locations          ADD CONSTRAINT uq_stock_locations_id_dealership UNIQUE (id, dealership_id);
ALTER TABLE dealership_access_grants ADD CONSTRAINT uq_dag_id_dealership UNIQUE (id, dealership_id);

-- 4. Composite parent/child keys: a child row can only point at a parent in its own dealership. The
--    original single-column keys stay. Delete behaviour matches the original key; SET NULL clears only
--    the reference, never dealership_id (PostgreSQL 15+ column list). Added NOT VALID, then validated.
ALTER TABLE crm_activities ADD CONSTRAINT fk_crm_activities_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE customer_vehicle_interests ADD CONSTRAINT fk_cvi_customer_dealership
    FOREIGN KEY (customer_id, dealership_id) REFERENCES customers (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE customers ADD CONSTRAINT fk_customers_acquisition_source_dealership
    FOREIGN KEY (acquisition_source_id, dealership_id) REFERENCES lead_sources (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE lead_assignments ADD CONSTRAINT fk_lead_assignments_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE lead_intake ADD CONSTRAINT fk_lead_intake_client_dealership
    FOREIGN KEY (client_id, dealership_id) REFERENCES api_clients (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE lead_intake ADD CONSTRAINT fk_lead_intake_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE SET NULL (lead_id) NOT VALID;
ALTER TABLE lead_messages ADD CONSTRAINT fk_lead_messages_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE lead_messages ADD CONSTRAINT fk_lead_messages_template_dealership
    FOREIGN KEY (template_id, dealership_id) REFERENCES activity_templates (id, dealership_id)
    ON DELETE SET NULL (template_id) NOT VALID;
ALTER TABLE lead_stage_history ADD CONSTRAINT fk_lead_stage_history_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE lead_stage_history ADD CONSTRAINT fk_lead_stage_history_from_dealership
    FOREIGN KEY (from_stage_id, dealership_id) REFERENCES pipeline_stages (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE lead_stage_history ADD CONSTRAINT fk_lead_stage_history_to_dealership
    FOREIGN KEY (to_stage_id, dealership_id) REFERENCES pipeline_stages (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE lead_vehicles ADD CONSTRAINT fk_lead_vehicles_lead_dealership
    FOREIGN KEY (lead_id, dealership_id) REFERENCES leads (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE lead_vehicles ADD CONSTRAINT fk_lead_vehicles_vehicle_dealership
    FOREIGN KEY (vehicle_id, dealership_id) REFERENCES vehicles (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE leads ADD CONSTRAINT fk_leads_customer_dealership
    FOREIGN KEY (customer_id, dealership_id) REFERENCES customers (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE leads ADD CONSTRAINT fk_leads_lost_reason_dealership
    FOREIGN KEY (lost_reason_id, dealership_id) REFERENCES lost_reasons (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE leads ADD CONSTRAINT fk_leads_source_dealership
    FOREIGN KEY (source_id, dealership_id) REFERENCES lead_sources (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE leads ADD CONSTRAINT fk_leads_stage_dealership
    FOREIGN KEY (stage_id, dealership_id) REFERENCES pipeline_stages (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE stage_automations ADD CONSTRAINT fk_stage_automations_stage_dealership
    FOREIGN KEY (stage_id, dealership_id) REFERENCES pipeline_stages (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE stage_automations ADD CONSTRAINT fk_stage_automations_template_dealership
    FOREIGN KEY (template_id, dealership_id) REFERENCES activity_templates (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE team_members ADD CONSTRAINT fk_team_members_team_dealership
    FOREIGN KEY (team_id, dealership_id) REFERENCES teams (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE vehicle_files ADD CONSTRAINT fk_vehicle_files_file_dealership
    FOREIGN KEY (file_id, dealership_id) REFERENCES stored_files (id, dealership_id) ON DELETE RESTRICT NOT VALID;
ALTER TABLE vehicle_files ADD CONSTRAINT fk_vehicle_files_vehicle_dealership
    FOREIGN KEY (vehicle_id, dealership_id) REFERENCES vehicles (id, dealership_id) ON DELETE CASCADE NOT VALID;
ALTER TABLE vehicles ADD CONSTRAINT fk_vehicles_location_dealership
    FOREIGN KEY (stock_location_id, dealership_id) REFERENCES stock_locations (id, dealership_id)
    ON DELETE SET NULL (stock_location_id) NOT VALID;
-- An action taken under a support grant is recorded against the grant's own dealership. Rows without a
-- grant (almost all) or without a dealership (platform events) are not checked (MATCH SIMPLE).
ALTER TABLE audit_logs ADD CONSTRAINT fk_audit_logs_support_grant_dealership
    FOREIGN KEY (support_grant_id, dealership_id) REFERENCES dealership_access_grants (id, dealership_id)
    ON DELETE RESTRICT NOT VALID;

-- 5. People who hold a dealership's records must be members of that dealership (§4.2). A membership row
--    is never deleted — it is ENDED — so historical holders stay valid. Actor columns (created_by,
--    actor_user_id) are history and are not constrained.
ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_membership
    FOREIGN KEY (user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE team_members ADD CONSTRAINT fk_team_members_membership
    FOREIGN KEY (user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE leads ADD CONSTRAINT fk_leads_assigned_membership
    FOREIGN KEY (assigned_user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE lead_assignments ADD CONSTRAINT fk_lead_assignments_to_membership
    FOREIGN KEY (to_user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE vehicles ADD CONSTRAINT fk_vehicles_assigned_membership
    FOREIGN KEY (assigned_user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;
ALTER TABLE crm_activities ADD CONSTRAINT fk_crm_activities_responsible_membership
    FOREIGN KEY (responsible_user_id, dealership_id) REFERENCES dealership_memberships (user_id, dealership_id)
    ON DELETE RESTRICT NOT VALID;

DO $$
DECLARE
    v_name TEXT;
    v_table TEXT;
BEGIN
    FOR v_table, v_name IN
        SELECT conrelid::regclass::text, conname FROM pg_constraint
        WHERE contype = 'f' AND NOT convalidated AND connamespace = 'public'::regnamespace
    LOOP
        EXECUTE format('ALTER TABLE %I VALIDATE CONSTRAINT %I', v_table, v_name);
    END LOOP;
END $$;

-- 6. Roles are held per dealership (TQ-2): the key includes the dealership.
ALTER TABLE user_roles DROP CONSTRAINT user_roles_pkey;
ALTER TABLE user_roles ADD CONSTRAINT user_roles_pkey PRIMARY KEY (user_id, dealership_id, role_id);

-- 7. Codes and references are unique within a dealership, not across all of them. Two dealerships may
--    each have a "WEBSITE" source or hold the same registration; neither learns that the other does.
--    Each new index exists before the global one it replaces is dropped.
ALTER TABLE lead_sources ADD CONSTRAINT uq_lead_sources_dealership_code UNIQUE (dealership_id, code);
ALTER TABLE lead_sources DROP CONSTRAINT uq_lead_sources_code;
ALTER TABLE lost_reasons ADD CONSTRAINT uq_lost_reasons_dealership_code UNIQUE (dealership_id, code);
ALTER TABLE lost_reasons DROP CONSTRAINT uq_lost_reasons_code;
ALTER TABLE activity_templates ADD CONSTRAINT uq_activity_templates_dealership_code UNIQUE (dealership_id, code);
ALTER TABLE activity_templates DROP CONSTRAINT uq_activity_templates_code;
ALTER TABLE pipeline_stages ADD CONSTRAINT uq_pipeline_stages_dealership_board_code
    UNIQUE (dealership_id, board, code);
ALTER TABLE pipeline_stages DROP CONSTRAINT uq_pipeline_stages_board_code;
ALTER TABLE teams ADD CONSTRAINT uq_teams_dealership_code UNIQUE (dealership_id, code);
ALTER TABLE teams DROP CONSTRAINT uq_teams_code;
ALTER TABLE stock_locations ADD CONSTRAINT uq_stock_locations_dealership_code UNIQUE (dealership_id, code);
ALTER TABLE stock_locations DROP CONSTRAINT uq_stock_locations_code;
ALTER TABLE vehicles ADD CONSTRAINT uq_vehicles_dealership_stock_id UNIQUE (dealership_id, stock_id);
ALTER TABLE vehicles DROP CONSTRAINT uq_vehicles_stock_id;
CREATE UNIQUE INDEX uq_vehicles_dealership_registration ON vehicles (dealership_id, registration_number)
    WHERE deleted_at IS NULL AND registration_number IS NOT NULL;
DROP INDEX uq_vehicles_registration;
CREATE UNIQUE INDEX uq_vehicles_dealership_vin ON vehicles (dealership_id, vin)
    WHERE deleted_at IS NULL AND vin IS NOT NULL;
DROP INDEX uq_vehicles_vin;

-- Each dealership numbers its own stock.
ALTER TABLE numbering_sequences DROP CONSTRAINT numbering_sequences_pkey;
ALTER TABLE numbering_sequences ADD CONSTRAINT numbering_sequences_pkey PRIMARY KEY (dealership_id, key);

-- 8. The signed-in principal now carries its dealership, so sessions serialised by the previous version
--    cannot be read. Everyone signs in once (design §8). Attributes are removed by ON DELETE CASCADE.
DELETE FROM spring_session;

-- Guard.
DO $$
DECLARE
    v_count BIGINT;
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND column_name = 'dealership_id'
                 AND column_default IS NOT NULL) THEN
        RAISE EXCEPTION 'V22 guard: a transitional dealership default remains';
    END IF;
    SELECT count(*) INTO v_count FROM information_schema.columns
    WHERE table_schema = 'public' AND column_name = 'dealership_id' AND is_nullable = 'YES';
    -- audit_logs (TQ-10) and user_activity_log (V21_1, best effort) are the only nullable ones.
    IF v_count <> 3 THEN
        RAISE EXCEPTION 'V22 guard: expected nullable dealership_id only on audit_logs and the activity log, found %',
            v_count;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_constraint WHERE NOT convalidated AND connamespace = 'public'::regnamespace) THEN
        RAISE EXCEPTION 'V22 guard: a constraint is not validated';
    END IF;
    IF EXISTS (SELECT 1 FROM users u
               WHERE NOT EXISTS (SELECT 1 FROM dealership_memberships m WHERE m.user_id = u.id)) THEN
        RAISE EXCEPTION 'V22 guard: a user has no dealership membership';
    END IF;
    IF EXISTS (SELECT 1 FROM leads WHERE site_id IS NULL) THEN
        RAISE EXCEPTION 'V22 guard: a lead has no site';
    END IF;
    IF EXISTS (SELECT 1 FROM stock_locations WHERE site_id IS NOT NULL)
       OR EXISTS (SELECT 1 FROM vehicles WHERE current_site_id IS NOT NULL) THEN
        RAISE EXCEPTION 'V22 guard: no yard area or vehicle may be placed at a site by V22';
    END IF;
    IF (SELECT count(*) FROM platform_permission_assignments) <> 0 THEN
        RAISE EXCEPTION 'V22 guard: no platform permission may be assigned by a migration';
    END IF;
END $$;
