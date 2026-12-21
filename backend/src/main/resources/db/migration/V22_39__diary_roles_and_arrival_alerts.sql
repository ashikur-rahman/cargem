-- V22_39: Logistics and Workshop roles, and who is told a customer arrived (ADR-138, user 2026-12-21 16:55).
--
-- The user's answers to the Schedule questions:
--   * Logistics and Workshop staff share the diary: two roles, each with the diary and read-only stock, nothing
--     on leads, customers' details, costs or money. Neither is a system role, so an administrator may edit them
--     (ADR-042).
--   * The arrival alert goes to the booking's owner, the lead's salesperson, and the Sales Controller and System
--     Admin: the capability diary.arrival_alerts is how the last two are told, never a role name in code.
--   * Several people now see one arrival, so each person's "Seen" is a row of its own. crm_activities.
--     arrival_seen_at (V22_38) is no longer read; it is kept, not dropped (additive only, AGENTS §6.6).

INSERT INTO roles (code, name, description, is_system) VALUES
    ('LOGISTICS', 'Logistics', 'Shared diary of bookings and handovers, read-only stock and chat; no leads, customer details, costs or money', FALSE),
    ('WORKSHOP',  'Workshop',  'Shared diary of bookings, read-only stock and chat; no leads, customer details, costs or money', FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code IN ('LOGISTICS', 'WORKSHOP')
  AND p.code IN ('dashboard.view', 'inventory.view', 'chat.use', 'diary.use');

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('diary.arrival_alerts', 'crm',
     'Be told when any customer with a booking arrives, not only their own customers',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'diary.arrival_alerts' AND r.code IN ('SYSTEM_ADMIN', 'SALES_CONTROLLER')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

CREATE TABLE crm_arrival_seen (
    activity_id BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    seen_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_crm_arrival_seen PRIMARY KEY (activity_id, user_id),
    CONSTRAINT fk_crm_arrival_seen_activity FOREIGN KEY (activity_id)
        REFERENCES crm_activities (id) ON DELETE CASCADE,
    CONSTRAINT fk_crm_arrival_seen_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- An arrival the booking's owner already acknowledged stays acknowledged for them.
INSERT INTO crm_arrival_seen (activity_id, user_id, seen_at)
SELECT id, responsible_user_id, arrival_seen_at FROM crm_activities WHERE arrival_seen_at IS NOT NULL;

DO $$
BEGIN
    IF (SELECT count(*) FROM permissions) <> 53 THEN
        RAISE EXCEPTION 'Permission catalog must contain 53 codes after V22_39';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code IN ('LOGISTICS', 'WORKSHOP')) <> 8 THEN
        RAISE EXCEPTION 'LOGISTICS and WORKSHOP must hold 4 permissions each';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'diary.arrival_alerts') <> 2 THEN
        RAISE EXCEPTION 'diary.arrival_alerts must be granted to exactly two roles';
    END IF;
END $$;
