-- V19_1: seed the CONTROLLER and RECEPTIONIST roles (MD-02, MD-03, ADR-093).
--
-- Versioned 19.1 so the tenancy series keeps V20-V23 as MD-01 and the ERD state it.
--
-- Grants are SECURITY_DESIGN §4.3 exactly, which takes the EXISTING codes of §14. The proposed codes
-- users.manage_salespeople and crm.book_appointment are deliberately not created: they are unapproved
-- security changes. Neither role is a system role, so an administrator may edit the grants (ADR-042).
-- V5 and V14 are applied and are not edited.

INSERT INTO roles (code, name, description, is_system) VALUES
    ('CONTROLLER',   'Controller',   'All sales teams in the dealership: leads, assignment, customers and cross-team reporting; no user creation, role changes or cash', FALSE),
    ('RECEPTIONIST', 'Receptionist', 'Walk-in customer profiles and contact history; no leads, deals, invoices, payments or deletion', FALSE);

-- CONTROLLER: 10.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'CONTROLLER' AND p.code IN (
    'crm.view_lead','crm.move_lead','crm.assign_lead','crm.manage_activity',
    'customers.view','customers.manage',
    'reports.view','reports.export',
    'users.view','dashboard.view');

-- RECEPTIONIST: 3.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'RECEPTIONIST' AND p.code IN (
    'customers.view','customers.manage','dashboard.view');

-- Guard: counts match SECURITY_DESIGN §4.3, the catalogue is unchanged, and the refusals hold.
DO $$
BEGIN
    IF (SELECT count(*) FROM permissions) <> 44 THEN
        RAISE EXCEPTION 'Permission catalog must still contain 44 codes after V19_1';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'CONTROLLER') <> 10 THEN
        RAISE EXCEPTION 'CONTROLLER must hold 10 permissions';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'RECEPTIONIST') <> 3 THEN
        RAISE EXCEPTION 'RECEPTIONIST must hold 3 permissions';
    END IF;
    IF EXISTS (
        SELECT 1 FROM role_permissions rp
          JOIN roles r ON r.id = rp.role_id
          JOIN permissions p ON p.id = rp.permission_id
        WHERE (r.code = 'CONTROLLER' AND p.code IN ('users.manage','roles.manage'))
           OR (r.code = 'RECEPTIONIST' AND p.code LIKE 'crm.%')) THEN
        RAISE EXCEPTION 'CONTROLLER/RECEPTIONIST hold a refused capability';
    END IF;
END $$;
