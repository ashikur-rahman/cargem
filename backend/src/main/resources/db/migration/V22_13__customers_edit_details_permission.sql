-- V22_13: the customers.edit_details capability (ADR-104). Approved by the client 2026-12-16 09:25:
-- a Sales Manager, Sales Controller, Receptionist or System Admin may fill in or correct an existing
-- customer's details. Creating a customer stays customers.manage. Additive: one code, four grants.

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('customers.edit_details', 'sales',
     'Fill in or correct an existing customer''s name, address, email and phones, and add or remove extra phones and emails',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'customers.edit_details'
  AND r.code IN ('SYSTEM_ADMIN', 'SALES_MANAGER', 'SALES_CONTROLLER', 'RECEPTIONIST')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

DO $$
BEGIN
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'customers.edit_details') <> 4 THEN
        RAISE EXCEPTION 'customers.edit_details must be granted to exactly four roles';
    END IF;
END $$;
