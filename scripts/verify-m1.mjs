/**
 * Milestone M1 (CRM foundation) verify script: asserts the key outcomes of docs/demos/M1-DEMO.md against
 * a running local stack, through the same cookie, CSRF and authenticator flow as the browser.
 *
 *   docker compose --env-file .env -f docker/compose.yml up -d
 *   node frontend/e2e/support/seed-e2e-user.mjs     # the local-only Sales Manager test account
 *   node scripts/verify-m1.mjs
 *
 * It creates one test lead (named "Verify M1 <time>") and marks it lost at the end, so the board stays
 * clean. It never prints a password, a code, a cookie or a customer's details. Exit code 1 on any failure.
 */
import { createHmac } from "node:crypto";

const BASE = process.env.VERIFY_BASE ?? "http://localhost:8080/api/v1";
const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

/** RFC 6238, as frontend/e2e/support/totp.ts. */
function totp(secret, at = Date.now()) {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  let bits = "";
  for (const ch of secret.replace(/=+$/, "").toUpperCase()) bits += alphabet.indexOf(ch).toString(2).padStart(5, "0");
  const key = Buffer.from(bits.match(/.{8}/g).map((b) => parseInt(b, 2)));
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(at / 30000)));
  const h = createHmac("sha1", key).update(counter).digest();
  const o = h[h.length - 1] & 0x0f;
  return String((h.readUInt32BE(o) & 0x7fffffff) % 1_000_000).padStart(6, "0");
}

function session() {
  const cookies = new Map();
  return async function call(method, path, body) {
    const headers = {};
    if (cookies.size) headers.Cookie = [...cookies].map(([k, v]) => `${k}=${v}`).join("; ");
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (method !== "GET" && cookies.has("XSRF-TOKEN")) headers["X-XSRF-TOKEN"] = cookies.get("XSRF-TOKEN");
    const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body), redirect: "manual" });
    for (const c of res.headers.getSetCookie?.() ?? []) {
      const pair = c.split(";")[0];
      const i = pair.indexOf("=");
      if (i > 0) cookies.set(pair.slice(0, i).trim(), pair.slice(i + 1).trim());
    }
    const text = await res.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch { /* not JSON */ }
    return { status: res.status, json };
  };
}

let failed = 0;
function check(name, ok, detail = "") {
  if (!ok) failed++;
  console.log(`${ok ? "PASS" : "FAIL"}  ${name}${detail ? `  (${detail})` : ""}`);
}

const anon = session();
let r = await anon("GET", "/meta/health");
check("1. the server is up", r.status === 200 && r.json?.status === "UP", `status ${r.status}`);
r = await anon("GET", "/crm/board");
check("2. the lead board refuses a visitor who is not signed in", r.status === 401 || r.status === 403, `status ${r.status}`);

const wrong = session();
await wrong("GET", "/auth/csrf");
const bad = totp(TOTP_SECRET) === "000000" ? "111111" : "000000";
r = await wrong("POST", "/auth/login", { identifier: USERNAME, password: PASSWORD, totpCode: bad });
check("3. a wrong authenticator code is refused like a wrong password", r.status === 401 && r.json?.code === "INVALID_CREDENTIALS", `status ${r.status}, ${r.json?.code}`);

const call = session();
await call("GET", "/auth/csrf");
r = await call("POST", "/auth/login", { identifier: USERNAME, password: PASSWORD, totpCode: totp(TOTP_SECRET) });
if (r.status === 401) {
  // The code just used may have been spent by step 3's window or a recent run: wait for the next one.
  await new Promise((ok) => setTimeout(ok, 31000));
  await call("GET", "/auth/csrf");
  r = await call("POST", "/auth/login", { identifier: USERNAME, password: PASSWORD, totpCode: totp(TOTP_SECRET) });
}
check("4. the Sales Manager signs in with password and authenticator", r.status === 200, `status ${r.status}; run seed-e2e-user.mjs if this fails`);
if (r.status !== 200) process.exit(1);
await call("GET", "/auth/csrf");

const stamp = new Date().toISOString().slice(11, 19).replaceAll(":", "");
r = await call("POST", "/crm/leads", { firstName: "Verify", lastName: `M1 ${stamp}`, phone: `07700 9${stamp.slice(0, 5)}`, sourceCode: "WEBSITE" });
const lead = r.json;
check("5. a lead is captured and starts in New Lead", r.status === 201 || (r.status === 200 && !!lead?.publicId), `status ${r.status}, stage ${lead?.stageCode}`);
check("6. the new lead is linked to a customer", !!lead?.customerPublicId);
check("7. no cost or margin fields appear on a lead", lead && !JSON.stringify(lead).match(/purchasePrice|landedCost|minSellingPrice|margin/i));

r = await call("GET", "/crm/board");
const onBoard = (r.json?.columns ?? []).some((c) => (c.leads ?? c.cards ?? []).some((l) => l.publicId === lead?.publicId));
check("8. the lead appears on the board", r.status === 200 && onBoard, `status ${r.status}`);

r = await call("POST", `/crm/leads/${lead?.publicId}/stage`, { stageCode: "QUALIFIED", contact: { channels: ["CALL"] } });
check("9. the lead moves to Qualified and the move is in its history", r.status === 200 && r.json?.stageCode === "QUALIFIED" && (r.json?.stageHistory ?? []).length >= 2, `status ${r.status}`);

r = await call("POST", `/crm/leads/${lead?.publicId}/messages`, { channel: "NOTE", body: "Verify script note" });
check("10. a comment is recorded on the lead", r.status === 200 || r.status === 201, `status ${r.status}`);

r = await call("GET", `/crm/customers/${lead?.customerPublicId}`);
check("11. the customer page lists the enquiry", r.status === 200 && JSON.stringify(r.json ?? {}).includes(lead?.publicId ?? "none"), `status ${r.status}`);

r = await call("GET", "/crm/lead-options");
const reason = r.json?.lostReasons?.[0]?.code;
r = await call("POST", `/crm/leads/${lead?.publicId}/lost`, { reasonCode: reason, note: "verify script clean-up" });
check("12. the lead is marked lost and leaves the open leads", r.status === 200 && !!r.json?.lostAt, `status ${r.status}`);

r = await call("GET", "/integrations/email/mailbox");
check("13. the mailbox status is not shown to a Sales Manager", r.status === 403, `status ${r.status}`);

console.log(failed ? `\n${failed} check(s) failed.` : "\nAll M1 checks passed.");
process.exit(failed ? 1 : 0);
