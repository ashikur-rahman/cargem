-- V22_28: documents.view_customer_files and documents.verify (ADR-124). Approved by the client
-- 2026-12-17 13:20 ("Uploaded ID access yes"). Uploaded driving licences and proof of address are
-- seen only by these holders, never by customers.view alone. Additive: two codes, nine grants.

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('documents.view_customer_files', 'documents',
     'List and open documents uploaded by customers, such as a driving licence or proof of address; every view is audited',
     FALSE),
    ('documents.verify', 'documents',
     'Accept or reject a document uploaded by a customer, or change its type',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code IN ('documents.view_customer_files', 'documents.verify')
  AND r.code IN ('SYSTEM_ADMIN', 'SALES_MANAGER', 'SALES_CONTROLLER', 'FINANCE_OFFICER')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- A sales executive views (for customers on leads they can see, enforced by the service) and does
-- not verify (OD-CDOC-4).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'documents.view_customer_files'
  AND r.code = 'SALES_EXECUTIVE'
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

DO $$
BEGIN
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'documents.view_customer_files') <> 5 THEN
        RAISE EXCEPTION 'documents.view_customer_files must be granted to exactly five roles';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'documents.verify') <> 4 THEN
        RAISE EXCEPTION 'documents.verify must be granted to exactly four roles';
    END IF;
END $$;
