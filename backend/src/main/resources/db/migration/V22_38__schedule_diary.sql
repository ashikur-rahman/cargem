-- V22_38: Schedule and the shared diary (ADR-137, user 2026-12-21 16:25).
--
-- Schedule extends the follow-ups (crm_activities, ADR-106) instead of adding a second booking store: a meeting,
-- test drive, follow-up call, vehicle handover or task is one activity row. Additive only:
--   * two activity types (test drive, vehicle handover); the call type is labelled "Follow-up call";
--   * activity_types.on_premises marks the types where the customer comes in, so reception can mark an arrival;
--   * crm_activities gains the customer, an end time, a description, the vehicle, who booked it and the arrival;
--     lead_id becomes optional so reception can book on a customer who has no open lead (one of the two is set);
--   * the diary.use capability: the shared diary of every booking, booking for a colleague, marking an arrival.

ALTER TABLE activity_types ADD COLUMN on_premises BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE activity_types SET label = 'Follow-up call' WHERE code = 'CALL';
UPDATE activity_types SET on_premises = TRUE WHERE code = 'MEETING';

INSERT INTO activity_types (code, label, default_reminder_minutes, on_premises) VALUES
    ('TEST_DRIVE', 'Test drive',       30, TRUE),
    ('HANDOVER',   'Vehicle handover', 60, TRUE);

ALTER TABLE crm_activities ALTER COLUMN lead_id DROP NOT NULL;
ALTER TABLE crm_activities ADD COLUMN customer_id         BIGINT;
ALTER TABLE crm_activities ADD COLUMN ends_at             TIMESTAMPTZ;
ALTER TABLE crm_activities ADD COLUMN description         VARCHAR(2000);
ALTER TABLE crm_activities ADD COLUMN vehicle_registration VARCHAR(12);
ALTER TABLE crm_activities ADD COLUMN vehicle_description VARCHAR(160);
ALTER TABLE crm_activities ADD COLUMN created_by          BIGINT;
ALTER TABLE crm_activities ADD COLUMN arrived_at          TIMESTAMPTZ;
ALTER TABLE crm_activities ADD COLUMN arrived_by          BIGINT;
ALTER TABLE crm_activities ADD COLUMN arrival_seen_at     TIMESTAMPTZ;

ALTER TABLE crm_activities ADD CONSTRAINT fk_crm_activities_customer
    FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE CASCADE;
ALTER TABLE crm_activities ADD CONSTRAINT fk_crm_activities_created_by
    FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE crm_activities ADD CONSTRAINT fk_crm_activities_arrived_by
    FOREIGN KEY (arrived_by) REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE crm_activities ADD CONSTRAINT ck_crm_activities_subject_owner
    CHECK (lead_id IS NOT NULL OR customer_id IS NOT NULL);
ALTER TABLE crm_activities ADD CONSTRAINT ck_crm_activities_ends
    CHECK (ends_at IS NULL OR ends_at > due_at);

-- Existing follow-ups belong to their lead's customer.
UPDATE crm_activities a SET customer_id = l.customer_id
FROM leads l WHERE l.id = a.lead_id AND a.customer_id IS NULL AND l.customer_id IS NOT NULL;

CREATE INDEX ix_crm_activities_diary ON crm_activities (dealership_id, due_at);
CREATE INDEX ix_crm_activities_customer ON crm_activities (customer_id, due_at);
CREATE INDEX ix_crm_activities_vehicle ON crm_activities (dealership_id, vehicle_registration, due_at)
    WHERE status = 'OPEN' AND vehicle_registration IS NOT NULL;

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('diary.use', 'crm',
     'Open the shared diary of every booking (meetings, test drives, handovers, calls, tasks), book for a colleague on any customer, and mark a customer arrived',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'diary.use'
  AND r.code IN ('SYSTEM_ADMIN', 'SALES_MANAGER', 'SALES_CONTROLLER', 'RECEPTIONIST')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

DO $$
BEGIN
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'diary.use') <> 4 THEN
        RAISE EXCEPTION 'diary.use must be granted to exactly four roles';
    END IF;
END $$;
