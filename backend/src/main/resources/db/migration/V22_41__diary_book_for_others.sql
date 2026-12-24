-- V22_41: who may book a Schedule appointment for someone else (ADR-140, user 2026-12-24 11:32/11:36).
--
-- The booking form's "With" choice is for reception and managers only. Logistics and Workshop also hold
-- diary.use, so the choice needs a capability of its own: diary.book_for_others, granted to Receptionist,
-- Sales Manager, Sales Controller and System Administrator. Everyone else books as themselves. Additive
-- only; an administrator may grant it to another role later (ADR-042).

INSERT INTO permissions (code, module, description, is_dangerous) VALUES
    ('diary.book_for_others', 'crm',
     'Book a Schedule appointment for another member of staff (the booking form''s "With" choice)',
     FALSE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE p.code = 'diary.book_for_others'
  AND r.code IN ('RECEPTIONIST', 'SALES_MANAGER', 'SALES_CONTROLLER', 'SYSTEM_ADMIN')
  AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

DO $$
BEGIN
    IF (SELECT count(*) FROM permissions) <> 54 THEN
        RAISE EXCEPTION 'Permission catalog must contain 54 codes after V22_41';
    END IF;
    IF (SELECT count(*) FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
        WHERE p.code = 'diary.book_for_others') <> 4 THEN
        RAISE EXCEPTION 'diary.book_for_others must be granted to exactly four roles';
    END IF;
END $$;
