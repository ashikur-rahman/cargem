#!/usr/bin/env node
// Step-by-step check of the Microsoft 365 lead mailbox (ADR-102), outside the application.
//
//   node scripts/m365-check.mjs            reads ./.env
//   node scripts/m365-check.mjs path/.env
//
// Prints each step and where it stops. Never prints the secret, the token, a sender, a subject or
// any message content: only shapes, HTTP statuses, Microsoft error codes, role names and counts.
import fs from "node:fs";

const file = process.argv[2] ?? ".env";
const env = Object.fromEntries(
  fs
    .readFileSync(file, "utf8")
    .split(/\r?\n/)
    .filter((l) => /^M365_[A-Z_]+=/.test(l))
    .map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1).trim().replace(/^["']|["']$/g, "")]),
);
const guid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
let failed = false;
const step = (ok, text) => {
  console.log(`${ok ? "OK  " : "FAIL"} ${text}`);
  if (!ok) failed = true;
  return ok;
};
const stop = () => {
  console.log("\nStopped here. See docs/engineering/M365_MAILBOX_SETUP.md §6 for what each failure means.");
  process.exit(1);
};

console.log(`1. Settings in ${file}`);
step(/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(env.M365_EMAIL ?? ""), "M365_EMAIL looks like an address");
step(guid.test(env.M365_TENANT_ID ?? ""), "M365_TENANT_ID is a GUID (Directory (tenant) ID)");
step(guid.test(env.M365_CLIENT_ID ?? ""), "M365_CLIENT_ID is a GUID (Application (client) ID)");
step(
  (env.M365_CLIENT_SECRET ?? "").length >= 30 && !guid.test(env.M365_CLIENT_SECRET),
  `M365_CLIENT_SECRET is a secret Value, not its ID (${(env.M365_CLIENT_SECRET ?? "").length} characters)`,
);
if (failed) stop();

console.log("\n2. Sign in to Microsoft (client credentials)");
const t = await fetch(`https://login.microsoftonline.com/${env.M365_TENANT_ID}/oauth2/v2.0/token`, {
  method: "POST",
  headers: { "Content-Type": "application/x-www-form-urlencoded" },
  body: new URLSearchParams({
    grant_type: "client_credentials",
    client_id: env.M365_CLIENT_ID,
    client_secret: env.M365_CLIENT_SECRET,
    scope: "https://graph.microsoft.com/.default",
  }),
});
const tj = await t.json();
if (!step(t.ok && tj.access_token, `token: HTTP ${t.status}${tj.error ? ` ${tj.error} AADSTS${tj.error_codes?.[0]}` : ""}`)) stop();
const claims = JSON.parse(Buffer.from(tj.access_token.split(".")[1], "base64url"));
console.log(`     application roles in the token: ${JSON.stringify(claims.roles ?? [])}`);
console.log("     (Exchange RBAC for Applications grants do not appear here; Entra API permissions do.)");

const graph = async (path) => {
  const r = await fetch(`https://graph.microsoft.com/v1.0/${path}`, {
    headers: { Authorization: `Bearer ${tj.access_token}` },
  });
  const j = await r.json().catch(() => ({}));
  return { status: r.status, code: j.error?.code, body: j };
};
const box = encodeURIComponent(env.M365_EMAIL);
const folder = encodeURIComponent(env.M365_FOLDER || "inbox");

console.log("\n3. Read the mailbox");
const list = await graph(`users/${box}/mailFolders/${folder}/messages?$top=1&$select=id`);
if (!step(list.status === 200, `list ${env.M365_FOLDER || "inbox"}: HTTP ${list.status}${list.code ? ` ${list.code}` : ""}`)) {
  if (list.status === 403)
    console.log("     The app signed in but may not read this mailbox: Mail.Read (Exchange RBAC §3 or Entra) is missing or not yet applied.");
  stop();
}
const since = new Date(Date.now() - 24 * 3600 * 1000).toISOString().slice(0, 19) + "Z";
const day = await graph(
  `users/${box}/mailFolders/${folder}/messages?$count=true&$top=1&$select=id&$filter=${encodeURIComponent(`receivedDateTime ge ${since}`)}`,
);
step(day.status === 200, `messages received in the last 24 hours: ${day.body["@odata.count"] ?? "unknown"}`);
console.log("\nThe mailbox is readable. The application reads it a minute after start and then every M365_POLL_INTERVAL.");
