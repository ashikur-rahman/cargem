-- V14: extend the permission catalog from 31 to 44 codes.
--
-- Decision (2026-12-08): seed all 44 capabilities now, before the features that consume them. The
-- catalog is metadata; grants remain data (ADR-042). Seeding early means an administrator can
-- configure grants against the real catalog instead of waiting for a later migration.
--
-- The 13 added codes are the ones SECURITY_DESIGN §4.2 already specifies but V5 never seeded. The
-- grants below reproduce SECURITY_DESIGN §4.3 exactly. Note that V5's in-file comment and its guard
-- block still describe 31 codes; V5 is applied and must never be edited, so this migration is the
-- authoritative extension and carries its own guard.

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('documents.read_templates',   'documents',    'Read document templates and their versions',                                   FALSE),
    ('documents.manage_templates', 'documents',    'Create, edit and version document templates',                                  TRUE),
    ('documents.generate',         'documents',    'Generate a document for a transaction',                                        FALSE),
    ('documents.acknowledge',      'documents',    'Record that a customer signed or acknowledged a document, with evidence',       FALSE),
    ('crm.move_lead',              'crm',          'Move a lead between pipeline stages',                                           FALSE),
    ('sales.move_deal',            'sales',        'Move a deal between sales stages',                                              FALSE),
    ('crm.manage_activity',        'crm',          'Create and complete CRM activities',                                             FALSE),
    ('sales.reorder_queue',        'sales',        'Change reservation queue order',                                                 TRUE),
    ('crm.configure',              'crm',          'Add, rename, reorder and deactivate CRM stages, fields, lost reasons, activity types and labels', TRUE),
    ('integrations.manage',        'integrations', 'Configure connectors, credentials, mappings and read integration logs',          TRUE),
    ('integrations.view',          'integrations', 'Read connector status and integration logs',                                      FALSE),
    ('crm.view_lead',              'crm',          'Read leads within the actor''s authorised scope',                                FALSE),
    ('crm.assign_lead',            'crm',          'Assign and reassign leads, including bulk assignment',                           FALSE);

-- SYSTEM_ADMIN holds everything, by construction. 44.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'SYSTEM_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- SALES_MANAGER gains the sales-side pipeline, documents and queue reordering. 14 -> 24.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'SALES_MANAGER' AND p.code IN (
    'documents.generate','documents.read_templates','documents.acknowledge',
    'sales.move_deal','sales.reorder_queue',
    'crm.move_lead','crm.manage_activity','crm.configure','crm.view_lead','crm.assign_lead')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- SALES_EXECUTIVE gains documents and the leads they work. 6 -> 11. No queue reordering, no config.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'SALES_EXECUTIVE' AND p.code IN (
    'documents.generate','documents.read_templates',
    'crm.move_lead','crm.manage_activity','crm.view_lead')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- FINANCE_OFFICER gains the documents they have to issue and acknowledge. 10 -> 13.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'FINANCE_OFFICER' AND p.code IN (
    'documents.generate','documents.read_templates','documents.acknowledge')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- DIRECTOR, INVENTORY_MANAGER, STOCK_CONTROLLER, HR_MANAGER and EMPLOYEE intentionally gain nothing:
-- SECURITY_DESIGN §4.3 lists their sets unchanged at 29, 26, 14, 3 and 2.

-- Guard: the catalog and every role's count must match SECURITY_DESIGN §4.2/§4.3.
DO $$
DECLARE
    catalog INT;
    counts  TEXT;
BEGIN
    SELECT count(*) INTO catalog FROM permissions;
    IF catalog <> 44 THEN
        RAISE EXCEPTION 'Permission catalog must contain 44 codes after V14, found %', catalog;
    END IF;

    SELECT string_agg(r.code || '=' || c, ', ' ORDER BY r.code) INTO counts
    FROM (
        SELECT rp.role_id, count(*) AS c
        FROM role_permissions rp GROUP BY rp.role_id
    ) x JOIN roles r ON r.id = x.role_id;

    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'SYSTEM_ADMIN') <> 44 THEN
        RAISE EXCEPTION 'SYSTEM_ADMIN must hold 44 permissions (found %)', counts;
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'DIRECTOR') <> 29 THEN
        RAISE EXCEPTION 'DIRECTOR must hold 29 permissions (found %)', counts;
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'SALES_MANAGER') <> 24 THEN
        RAISE EXCEPTION 'SALES_MANAGER must hold 24 permissions (found %)', counts;
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'SALES_EXECUTIVE') <> 11 THEN
        RAISE EXCEPTION 'SALES_EXECUTIVE must hold 11 permissions (found %)', counts;
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
        WHERE r.code = 'FINANCE_OFFICER') <> 13 THEN
        RAISE EXCEPTION 'FINANCE_OFFICER must hold 13 permissions (found %)', counts;
    END IF;
END $$;
