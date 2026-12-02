-- V5: seed the permission catalog and system roles.
--
-- This file is the executable form of docs/architecture/SECURITY_DESIGN.md §4.2 and §4.3.
-- scripts/doc-lint.mjs reconciles the 31 codes and each role's grant count against those tables;
-- a change to one without the other fails CI.

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('inventory.view',                'inventory',   'Read vehicles, file metadata and history',           FALSE),
    ('inventory.create',              'inventory',   'Create vehicles and submit for approval',            FALSE),
    ('inventory.update',              'inventory',   'Edit identification, condition and inventory fields',FALSE),
    ('inventory.approve',             'inventory',   'Approve below-minimum pricing and sale discounts',   TRUE),
    ('inventory.publish',             'inventory',   'Publish and unpublish vehicles',                     FALSE),
    ('inventory.archive',             'inventory',   'Archive and unarchive vehicles',                     FALSE),
    ('inventory.view_cost',           'inventory',   'See purchase price, costs and landed cost',          TRUE),
    ('inventory.view_profit',         'inventory',   'See expected and realised margin',                   TRUE),
    ('inventory.update_pricing',      'inventory',   'Change selling price, minimum price and margin',     TRUE),
    ('inventory.manage_documents',    'inventory',   'Upload, reorder, delete and download documents',     FALSE),
    ('inventory.manage_inspection',   'inventory',   'Record inspections and inspection transitions',      FALSE),
    ('inventory.manage_preparation',  'inventory',   'Manage preparation tasks',                           FALSE),
    ('inventory.reserve',             'inventory',   'Reserve and release vehicles',                       FALSE),
    ('inventory.sell',                'inventory',   'Record sales, delivery and cancellation',            FALSE),
    ('purchases.view',                'procurement', 'Read purchases and costs',                           TRUE),
    ('purchases.manage',              'procurement', 'Create purchases, lines and additional costs',       TRUE),
    ('purchases.approve',             'procurement', 'Approve purchases',                                  TRUE),
    ('suppliers.view',                'procurement', 'Read suppliers',                                     FALSE),
    ('suppliers.manage',              'procurement', 'Create and edit suppliers',                          FALSE),
    ('customers.view',                'sales',       'Read customer records',                              TRUE),
    ('customers.manage',              'sales',       'Create and edit customer records',                   TRUE),
    ('reports.view',                  'reporting',   'Run reports',                                        FALSE),
    ('reports.export',                'reporting',   'Export reports as CSV or XLSX',                      TRUE),
    ('users.view',                    'identity',    'List and read users',                                FALSE),
    ('users.manage',                  'identity',    'Create, edit, invite, reset and assign roles',       TRUE),
    ('roles.view',                    'identity',    'Read roles and the permission catalog',              FALSE),
    ('roles.manage',                  'identity',    'Edit role permission grants',                        TRUE),
    ('audit.view',                    'audit',       'Read audit events',                                  TRUE),
    ('dashboard.view',                'dashboard',   'Access the dashboard',                               FALSE),
    ('settings.view',                 'platform',    'Read system settings',                               FALSE),
    ('settings.manage',               'platform',    'Change system settings',                             TRUE);

INSERT INTO roles (code, name, description, is_system) VALUES
    ('SYSTEM_ADMIN',      'System Administrator', 'Full technical access; grants are immutable', TRUE),
    ('DIRECTOR',          'Director / Owner',     'Business owner: visibility and approval across stock', FALSE),
    ('INVENTORY_MANAGER', 'Inventory Manager',    'Owns stock accuracy, purchasing, preparation and publication', FALSE),
    ('STOCK_CONTROLLER',  'Stock Controller',     'Intake, inspection, preparation, media and publishing', FALSE),
    ('SALES_MANAGER',     'Sales Manager',        'Reservations, sales, discounts and sales reporting', FALSE),
    ('SALES_EXECUTIVE',   'Sales Executive',      'Reserve and sell; no cost, margin or minimum price', FALSE),
    ('FINANCE_OFFICER',   'Finance Officer',      'Purchase approval, valuation and margin reporting', FALSE),
    ('HR_MANAGER',        'HR Manager',           'Reserved for the future HR module; read-only today', FALSE),
    ('EMPLOYEE',          'Employee',             'Reserved for future general staff; read-only today', FALSE);

-- Grants: SYSTEM_ADMIN holds all 31.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p WHERE r.code = 'SYSTEM_ADMIN';

-- DIRECTOR: all except roles.manage and settings.manage (29).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'DIRECTOR' AND p.code NOT IN ('roles.manage', 'settings.manage');

-- INVENTORY_MANAGER: 26 grants.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'INVENTORY_MANAGER' AND p.code IN (
    'inventory.view','inventory.create','inventory.update','inventory.approve','inventory.publish',
    'inventory.archive','inventory.view_cost','inventory.view_profit','inventory.update_pricing',
    'inventory.manage_documents','inventory.manage_inspection','inventory.manage_preparation',
    'inventory.reserve','inventory.sell',
    'purchases.view','purchases.manage','purchases.approve',
    'suppliers.view','suppliers.manage','customers.view',
    'reports.view','reports.export','users.view','audit.view','dashboard.view','settings.view');

-- STOCK_CONTROLLER: 14 grants. Sees cost, not profit; cannot price.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'STOCK_CONTROLLER' AND p.code IN (
    'inventory.view','inventory.create','inventory.update','inventory.publish','inventory.view_cost',
    'inventory.manage_documents','inventory.manage_inspection','inventory.manage_preparation',
    'purchases.view','purchases.manage','suppliers.view','suppliers.manage',
    'reports.view','dashboard.view');

-- SALES_MANAGER: 14 grants. Can approve discounts and publish; cannot archive or edit pricing.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'SALES_MANAGER' AND p.code IN (
    'inventory.view','inventory.update','inventory.approve','inventory.publish',
    'inventory.view_cost','inventory.view_profit','inventory.manage_documents',
    'inventory.reserve','inventory.sell',
    'customers.view','customers.manage',
    'reports.view','reports.export','dashboard.view');

-- SALES_EXECUTIVE: 6 grants. No cost, no profit, no minimum price.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'SALES_EXECUTIVE' AND p.code IN (
    'inventory.view','inventory.reserve','inventory.sell',
    'customers.view','customers.manage','dashboard.view');

-- FINANCE_OFFICER: 10 grants. Approves purchases; cannot edit stock or sell.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'FINANCE_OFFICER' AND p.code IN (
    'inventory.view','inventory.view_cost','inventory.view_profit',
    'purchases.view','purchases.approve',
    'customers.view','reports.view','reports.export','audit.view','dashboard.view');

-- HR_MANAGER: 3 grants (reserved).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'HR_MANAGER' AND p.code IN ('dashboard.view','users.view','settings.view');

-- EMPLOYEE: 2 grants (reserved).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'EMPLOYEE' AND p.code IN ('dashboard.view','inventory.view');

-- Sanity guard: the seed must produce exactly the documented counts.
DO $$
DECLARE
    admin_count INT;
    director_count INT;
BEGIN
    SELECT count(*) INTO admin_count
    FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
    WHERE r.code = 'SYSTEM_ADMIN';
    SELECT count(*) INTO director_count
    FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
    WHERE r.code = 'DIRECTOR';
    IF admin_count <> 31 THEN
        RAISE EXCEPTION 'SYSTEM_ADMIN must hold 31 permissions, seed produced %', admin_count;
    END IF;
    IF director_count <> 29 THEN
        RAISE EXCEPTION 'DIRECTOR must hold 29 permissions, seed produced %', director_count;
    END IF;
    IF (SELECT count(*) FROM permissions) <> 31 THEN
        RAISE EXCEPTION 'Permission catalog must contain 31 codes';
    END IF;
    IF (SELECT count(*) FROM roles) <> 9 THEN
        RAISE EXCEPTION 'Exactly 9 system roles must be seeded';
    END IF;
END $$;
