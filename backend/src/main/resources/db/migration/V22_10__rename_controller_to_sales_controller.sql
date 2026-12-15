-- ADR-101: the client renamed the Controller role to Sales Controller (2026-12-15, 15:34).
-- The row keeps its id, so its grants and every user holding it are unchanged.
UPDATE roles
SET code = 'SALES_CONTROLLER',
    name = 'Sales Controller',
    updated_at = now()
WHERE code = 'CONTROLLER';

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM roles WHERE code = 'CONTROLLER') THEN
    RAISE EXCEPTION 'V22_10: CONTROLLER still exists';
  END IF;
  IF (SELECT count(*) FROM role_permissions rp JOIN roles r ON r.id = rp.role_id
      WHERE r.code = 'SALES_CONTROLLER') <> 10 THEN
    RAISE EXCEPTION 'V22_10: SALES_CONTROLLER must keep its 10 grants';
  END IF;
END $$;
