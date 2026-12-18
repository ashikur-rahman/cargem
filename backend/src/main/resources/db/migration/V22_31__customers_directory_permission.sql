-- V22_31: the customers.directory capability (ADR-128). Asked for by the client 2026-12-18 09:40: a Customers
-- menu listing every customer with contact details, registrations, lead sources and lead counts, for System Admin
-- and Sales Manager. Additive: one code, two grants. An administrator may grant it to other roles (ADR-042).

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('customers.directory', 'sales',
     'Open the Customers list: every customer of the dealership with contact details, registrations, lead sources and lead counts, filtered by source',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'customers.directory'
  AND r.code IN ('SYSTEM_ADMIN', 'SALES_MANAGER')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

DO $$
BEGIN
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'customers.directory') <> 2 THEN
        RAISE EXCEPTION 'customers.directory must be granted to exactly two roles';
    END IF;
END $$;
