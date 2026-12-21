// Creates (or resets) the LOCAL-ONLY end-to-end accounts used by e2e/schedule.spec.ts (ADR-137):
//
//   e2e.sales      Sales Manager
//   e2e.exec       Sales Executive
//   e2e.reception  Receptionist
//
// Test values, published here on purpose (the same as seed-e2e-user.mjs): password
// e2e-crm-password-2026, TOTP ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5. The script talks only to a local
// Docker container: "cargem-postgres" / database "cargem" unless E2E_PG_CONTAINER and E2E_PG_DB
// name another local one (for a second worktree's throwaway database).
//
// Run from frontend/:  node e2e/support/seed-e2e-reception.mjs
/* global console, process */
import { execFileSync } from "node:child_process";

const HASH = "$argon2id$v=19$m=19456,t=2,p=1$OBrv8RAVRzjpOQ7BrXWmoA$IFF9L+D+xThyBgTLSBo4b3P6rIsP+2fzGJmFaqoWsmc";
const TOTP = "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const CONTAINER = process.env.E2E_PG_CONTAINER ?? "cargem-postgres";
const DB = process.env.E2E_PG_DB ?? "cargem";

const account = (username, first, last, role) => `
WITH d AS (SELECT id FROM dealerships ORDER BY id LIMIT 1),
u AS (
  INSERT INTO users (username, email, password_hash, first_name, last_name, status,
                     totp_secret, totp_enrolled_at, totp_required, must_change_password)
  VALUES ('${username}', NULL, '${HASH}', '${first}', '${last}', 'ACTIVE', '${TOTP}', now(), true, false)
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
SELECT m.user_id, d.id, r.id FROM m, d, roles r WHERE r.code = '${role}'
ON CONFLICT DO NOTHING;
`;

const sql = [
  account("e2e.sales", "E2E", "Sales", "SALES_MANAGER"),
  account("e2e.exec", "E2E", "Executive", "SALES_EXECUTIVE"),
  account("e2e.reception", "E2E", "Reception", "RECEPTIONIST"),
  account("e2e.logistics", "E2E", "Logistics", "LOGISTICS"),
].join("\n");

execFileSync("docker", ["exec", "-i", CONTAINER, "psql", "-U", "cargem", "-d", DB, "-v", "ON_ERROR_STOP=1"], {
  input: sql,
  stdio: ["pipe", "inherit", "inherit"],
});
console.log(`e2e.sales, e2e.exec, e2e.reception and e2e.logistics are ready in ${CONTAINER}/${DB}.`);
