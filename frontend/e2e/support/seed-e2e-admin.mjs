// Creates (or resets) the LOCAL-ONLY System Administrator test account used by e2e/chat-monitor.spec.ts.
//
// The same test password and authenticator secret as e2e.sales (see seed-e2e-user.mjs): they open
// nothing but a developer's own local database. The script talks only to the local Docker container
// "cargem-postgres"; it never runs against any other host. It assigns an existing role; it creates
// no role or permission.
//
//   username   e2e.admin   (System Administrator in the first dealership)
//
// Run from frontend/:  node e2e/support/seed-e2e-admin.mjs
/* global console */
import { execFileSync } from "node:child_process";

const HASH =
  "$argon2id$v=19$m=19456,t=2,p=1$OBrv8RAVRzjpOQ7BrXWmoA$IFF9L+D+xThyBgTLSBo4b3P6rIsP+2fzGJmFaqoWsmc";
const TOTP_SECRET = "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

const sql = `
WITH d AS (SELECT id FROM dealerships ORDER BY id LIMIT 1),
u AS (
  INSERT INTO users (username, email, password_hash, first_name, last_name, status,
                     totp_secret, totp_enrolled_at, totp_required, must_change_password)
  VALUES ('e2e.admin', NULL, '${HASH}', 'E2E', 'Admin', 'ACTIVE', '${TOTP_SECRET}', now(), true, false)
  ON CONFLICT (username) DO UPDATE SET password_hash = EXCLUDED.password_hash, status = 'ACTIVE',
    totp_secret = EXCLUDED.totp_secret, totp_enrolled_at = now(), totp_last_step = NULL,
    failed_attempts = 0, locked_until = NULL, must_change_password = false, deleted_at = NULL,
    email = NULL
  RETURNING id
),
m AS (
  INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)
  SELECT u.id, d.id, 'ACTIVE', 'ALL' FROM u, d
  ON CONFLICT (user_id, dealership_id) DO UPDATE SET status = 'ACTIVE', ended_at = NULL
  RETURNING user_id
)
INSERT INTO user_roles (user_id, dealership_id, role_id)
SELECT m.user_id, d.id, r.id FROM m, d, roles r WHERE r.code = 'SYSTEM_ADMIN'
ON CONFLICT DO NOTHING;
`;

execFileSync(
  "docker",
  [
    "exec",
    "-i",
    "cargem-postgres",
    "psql",
    "-v",
    "ON_ERROR_STOP=1",
    "-U",
    "cargem",
    "-d",
    "cargem",
  ],
  {
    input: sql,
    stdio: ["pipe", "inherit", "inherit"],
  },
);
console.log("e2e.admin is ready in the local database.");
