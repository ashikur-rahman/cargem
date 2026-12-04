#!/usr/bin/env node
/**
 * Print a resume briefing for a fresh session on any machine.
 *
 * Usage:  node scripts/session-start.mjs
 *
 * Reads only committed files, so it works immediately after `git pull`.
 * It does not talk to the network: git status is local, which is deliberate —
 * a briefing that needs connectivity is a briefing that fails when you need it.
 */

import { readFileSync, readdirSync, existsSync } from "node:fs";
import { execSync } from "node:child_process";
import { join } from "node:path";

const ROOT = process.cwd();
const line = (c = "─") => console.log(c.repeat(72));
const run = (cmd) => {
  try {
    return execSync(cmd, { cwd: ROOT, encoding: "utf8", stdio: ["ignore", "pipe", "ignore"] }).trim();
  } catch {
    return "";
  }
};

console.log("");
line("═");
console.log("  CARGEM DMS — RESUME BRIEFING");
line("═");

/* ── 1. Repository state ─────────────────────────────────────────── */
console.log("\n■ REPOSITORY\n");
const branch = run("git rev-parse --abbrev-ref HEAD") || "(unknown)";
const head = run("git log -1 --format=%h") || "(none)";
const headMsg = run("git log -1 --format=%s") || "";
const dirty = run("git status --porcelain");
const ahead = run(`git rev-list --count origin/${branch}..HEAD 2>nul`) || "0";

console.log(`  branch     ${branch}`);
console.log(`  HEAD       ${head}  ${headMsg.slice(0, 56)}`);
console.log(`  unpushed   ${ahead === "0" ? "none" : `${ahead} commit(s) — run: git push origin ${branch}`}`);
console.log(`  working    ${dirty ? "UNCOMMITTED CHANGES PRESENT" : "clean"}`);

if (dirty) {
  console.log("\n  Files with uncommitted work:");
  for (const l of dirty.split("\n").slice(0, 12)) console.log(`    ${l}`);
  console.log("\n  → Commit or discard before starting new work, or you will lose it.");
}

/* ── 2. Recent history ───────────────────────────────────────────── */
console.log("\n■ RECENT COMMITS\n");
for (const l of (run("git log --oneline -8") || "").split("\n")) console.log(`  ${l}`);

/* ── 3. Latest session ───────────────────────────────────────────── */
console.log("\n■ LAST SESSION\n");
const journalDir = join(ROOT, "docs", "journal");
let latest = null;
let latestName = null;
if (existsSync(journalDir)) {
  const files = readdirSync(journalDir).filter((f) => f.endsWith(".md")).sort();
  latestName = files.at(-1);
  if (latestName) latest = readFileSync(join(journalDir, latestName), "utf8");
}

if (latest) {
  console.log(`  ${latestName}`);
  const goal = latest.match(/^>\s*\*\*Goal:\*\*\s*(.+)$/m);
  const status = latest.match(/^>\s*\*\*Status:\*\*\s*(.+)$/m);
  if (goal) console.log(`  goal     ${goal[1].trim()}`);
  if (status) console.log(`  status   ${status[1].trim()}`);

  const nextIdx = latest.search(/^## \d+\.\s*Next step/im);
  if (nextIdx !== -1) {
    const block = latest.slice(nextIdx).split("\n## ")[0];
    const body = block.split("\n").slice(1).join("\n").trim();
    console.log("\n  Next step, as recorded:");
    for (const l of body.split("\n").slice(0, 10)) console.log(`    ${l.trim()}`);
  } else {
    const m = latest.match(/^## \d+\.\s*(.+)$/gm);
    console.log(`\n  sections: ${(m || []).map((s) => s.replace(/^## \d+\.\s*/, "")).join(" · ")}`);
  }
} else {
  console.log("  (no journal entries found)");
}

/* ── 4. What is specified ────────────────────────────────────────── */
console.log("\n■ SPECIFICATION COVERAGE\n");
const flowPath = join(ROOT, "docs", "product", "END_TO_END_FLOW.md");
if (existsSync(flowPath)) {
  const flow = readFileSync(flowPath, "utf8");
  const ver = flow.match(/^>\s*\*\*Version:\*\*\s*([^·]+)/m);
  console.log(`  END_TO_END_FLOW  ${ver ? ver[1].trim() : "version unknown"}`);
}

const modDir = join(ROOT, "docs", "product", "modules");
if (existsSync(modDir)) {
  const mods = readdirSync(modDir).filter((f) => f.endsWith(".md")).sort();
  console.log(`  module specs     ${mods.length}`);
  for (const f of mods) {
    const text = readFileSync(join(modDir, f), "utf8");
    const rules = new Set([...text.matchAll(/^\|\s*([A-Z]+-R-\d+[a-z]?)\s*\|/gm)].map((m) => m[1]));
    console.log(`    ${f.replace(".md", "").padEnd(16)} ${String(rules.size).padStart(3)} rules`);
  }
}

/* ── 5. Measured counts ──────────────────────────────────────────── */
console.log("\n■ MEASURED STATE\n");
console.log("  (counts read from the documents, never estimated)\n");

const count = (file, re) => {
  const p = join(ROOT, file);
  if (!existsSync(p)) return null;
  return [...readFileSync(p, "utf8").matchAll(re)].length;
};
const uniq = (file, re) => {
  const p = join(ROOT, file);
  if (!existsSync(p)) return null;
  return new Set([...readFileSync(p, "utf8").matchAll(re)].map((m) => m[1])).size;
};

const frs = uniq("docs/product/PRODUCT_REQUIREMENTS.md", /^\|\s*(FR-[A-Z]+-\d{3})\s*\|/gm);
const stories = uniq("docs/product/USER_STORIES.md", /^\|\s*(US-[A-Z]+-\d{3})\s*\|/gm);
const tests = uniq("docs/engineering/TESTING_STRATEGY.md", /^\|\s*(TST-[A-Z0-9]+-\d{3})\s*\|/gm);
const parity = uniq("docs/engineering/PARITY_MATRIX.md", /^\|\s*(PAR-\d{3})\s*\|/gm);
const adrs = uniq("docs/engineering/DECISIONS.md", /^\|\s*(ADR-\d{3})\s*\|/gm);

const rows = (file, re) => {
  const p = join(ROOT, file);
  if (!existsSync(p)) return [];
  return [...readFileSync(p, "utf8").matchAll(re)].map((m) => ({ id: m[1], body: m[2] }));
};

/* Decisions: DECISIONS.md plus every module doc, de-duplicated by id. */
const odFiles = [join(ROOT, "docs", "engineering", "DECISIONS.md")];
if (existsSync(modDir)) {
  for (const f of readdirSync(modDir).filter((f) => f.endsWith(".md"))) odFiles.push(join(modDir, f));
}
const odMap = new Map();
for (const p of odFiles) {
  if (!existsSync(p)) continue;
  for (const r of rows(p.replace(ROOT + "\\", "").replace(ROOT + "/", ""), /^\|\s*(OD-[A-Z0-9-]+)\s*\|(.+)$/gm)) {
    const closed = /(Closed|Answered)/i.test(r.body);
    if (!odMap.has(r.id) || closed) odMap.set(r.id, closed);
  }
}
const odOpen = [...odMap.values()].filter((c) => !c).length;

const bdPath = join(ROOT, "docs", "product", "crm-reservation", "09-BUSINESS-DECISIONS.md");
let bdOpen = 0;
let bdTotal = 0;
if (existsSync(bdPath)) {
  const t = readFileSync(bdPath, "utf8");
  const ids = [...t.matchAll(/^## (BD-\d{3})/gm)];
  bdTotal = ids.length;
  for (const m of ids) {
    const start = m.index;
    const nextIdx = t.indexOf("\n## ", start + 1);
    const block = t.slice(start, nextIdx === -1 ? undefined : nextIdx);
    if (!/\*\*Approval:\*\*\s*`?APPROVED`?/i.test(block)) bdOpen++;
  }
}

const row = (label, v) => console.log(`  ${label.padEnd(22)} ${v}`);
row("ADRs", adrs);
row("functional reqs", frs);
row("user stories", stories);
row("tests", tests);
row("parity rows", parity);
row("open decisions", `${odOpen} of ${odMap.size}`);
if (bdTotal) row("business decisions", `${bdOpen} of ${bdTotal} awaiting approval`);

/* ── 6. Blocking questions ───────────────────────────────────────── */
console.log("\n■ BLOCKING DECISIONS\n");
const blockers = [
  ["BD-004", "Which cancellations make a deposit refundable — decides whether refunds auto-pay, never pay, or always ask"],
  ["BD-001", "Are multiple deposits on one vehicle allowed unconditionally, or manager-approved"],
  ["BD-003", "Who owns the deposit when a different person buys the car"],
  ["BD-008", "Approve refunds before submission, or auto-submit"],
  ["OD-PAY-1", "Is the tax point the date of final payment — needs the accountant, not the delivery team"],
  ["OD-MET-1", "Real cash balance, or movement record with a manual opening figure"],
];
for (const [id, text] of blockers) console.log(`  ${id.padEnd(9)} ${text}`);

/* ── 7. How to verify ────────────────────────────────────────────── */
console.log("\n■ BEFORE YOU COMMIT\n");
console.log("  node scripts/doc-lint.mjs       # the whole requirement chain must pass");
console.log("  node scripts/session-start.mjs  # this briefing");
console.log("  git push origin " + branch);

console.log("\n■ THE RULE THAT MATTERS\n");
console.log("  Chat history does not travel between machines. The repository does.");
console.log("  If it is not written into docs/ and committed, it did not happen.\n");

console.log("  Start a new session with:  \"Read docs/engineering/HANDOFF.md and run");
console.log("  node scripts/session-start.mjs, then continue from the recorded next step.\"\n");
line("═");
console.log("");
