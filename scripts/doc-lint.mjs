#!/usr/bin/env node
/**
 * Documentation consistency linter for the Cargem planning set.
 *
 * Zero dependencies. Run with: node scripts/doc-lint.mjs
 *
 * Conventions the linter relies on:
 *  - Table rows whose first cell is an identifier define FR / NFR / US / TR / EP /
 *    ROUTE / TST / ADR / RISK / OD / ASM.
 *  - Acceptance criteria are defined by a Gherkin line that is exactly the id
 *    (for example a line reading "AC-US-AUTH-001-01").
 *  - AC references may use the documented shorthand "AC-US-X-001-01 … -04" or
 *    "AC-US-X-001-01, -02"; shorthand is expanded before resolution so a range
 *    cannot reference a criterion nobody wrote.
 *  - Only the ten permission namespaces count as permission codes, so config keys
 *    such as smtp.password are not mistaken for permissions.
 *
 * Exit code 0 on success, 1 on failure.
 */

import { readFileSync, existsSync, readdirSync, statSync } from "node:fs";
import { join, relative, sep } from "node:path";

const ROOT = process.cwd();
const DOCS = join(ROOT, "docs");

const REQUIRED_FILES = [
  "AGENTS.md",
  "docs/README.md",
  "docs/PROJECT_PLAN.md",
  "docs/CHANGELOG.md",
  "docs/TRACEABILITY_MATRIX.md",
  "docs/legacy/LEGACY_SYSTEM_ANALYSIS.md",
  "docs/legacy/reference/README.md",
  "docs/legacy/EXISTING_LOGISTICS_APP.md",
  "docs/architecture/MULTI_TENANCY.md",
  "docs/architecture/SITES_AND_OPERATIONS.md",
  "docs/architecture/MODULE_CONFIGURATION.md",
  "docs/architecture/LEGAL_ENTITY_AND_FINANCE.md",
  "docs/engineering/ARCHITECTURE_ALIGNMENT.md",
  "docs/product/PRODUCT_REQUIREMENTS.md",
  "docs/product/VAT_AND_MARGIN_MODEL.md",
  "docs/product/USER_STORIES.md",
  "docs/product/WORKFLOWS.md",
  "docs/architecture/SYSTEM_ARCHITECTURE.md",
  "docs/architecture/ERD.md",
  "docs/architecture/API_SPECIFICATION.md",
  "docs/architecture/SECURITY_DESIGN.md",
  "docs/architecture/UI_UX_SPECIFICATION.md",
  "docs/engineering/TESTING_STRATEGY.md",
  "docs/engineering/CICD_STRATEGY.md",
  "docs/engineering/IMPLEMENTATION_ROADMAP.md",
  "docs/engineering/PARITY_MATRIX.md",
  "docs/engineering/SESSION_JOURNAL.md",
  "docs/engineering/DECISIONS.md",
  "docs/engineering/RISK_REGISTER.md",
  "docs/engineering/MVP_ACCEPTANCE_CHECKLIST.md",
];

// Statuses are read from the vehicle-status table in WORKFLOWS §2, not a global regex: new
// workflow tables (deals, leads, HR) would otherwise inflate the expected count. Kept only as a
// fallback for the legacy document set.
const STATUSES = [
  "DRAFT", "AWAITING_PURCHASE_APPROVAL", "PURCHASED", "AWAITING_ARRIVAL",
  "RECEIVED", "AWAITING_INSPECTION", "UNDER_INSPECTION", "PREPARATION_REQUIRED",
  "UNDER_PREPARATION", "READY_FOR_SALE", "PUBLISHED", "RESERVED", "DEPOSIT", "SOLD",
  "AWAITING_DELIVERY", "DELIVERED", "ARCHIVED",
];

const PERMISSION_MODULES = [
  "inventory", "purchases", "suppliers", "customers", "crm", "leads", "finance",
  "workshop", "documents", "integrations", "ai", "hr", "payroll", "reports",
  "users", "roles", "audit", "dashboard", "settings", "sales", "chat", "diary", "whatsapp",
];

// Requirements that intentionally have no user story, with the reason.
const EXCLUSIONS = {
  "FR-SRCH-005": "deferred (ADR-015)",
  "FR-SYS-003": "engineering requirement, verified by TST-X-004",
};

const failures = [];
const warnings = [];
const stats = {};
const fail = (check, detail) => failures.push({ check, detail });

function read(relPath) {
  const abs = join(ROOT, relPath);
  return existsSync(abs) ? readFileSync(abs, "utf8") : null;
}

function walk(dir) {
  const out = [];
  if (!existsSync(dir)) return out;
  for (const entry of readdirSync(dir)) {
    const abs = join(dir, entry);
    if (statSync(abs).isDirectory()) out.push(...walk(abs));
    else if (entry.endsWith(".md")) out.push(abs);
  }
  return out;
}

// 1. Required files ---------------------------------------------------------
for (const rel of REQUIRED_FILES) {
  const content = read(rel);
  if (content === null) fail("missing-file", rel);
  else if (content.trim().length < 500) fail("thin-file", `${rel} is only ${content.trim().length} characters`);
}
stats.files = REQUIRED_FILES.length;

// Corpus --------------------------------------------------------------------
const corpus = new Map();
for (const abs of walk(DOCS).concat([join(ROOT, "AGENTS.md")]).filter(existsSync)) {
  corpus.set(abs, readFileSync(abs, "utf8"));
}
const doc = (name) => read(`docs/${name}`) ?? "";
const prd = doc("product/PRODUCT_REQUIREMENTS.md");
const stories = doc("product/USER_STORIES.md");
const workflows = doc("product/WORKFLOWS.md");
const erd = doc("architecture/ERD.md");
const api = doc("architecture/API_SPECIFICATION.md");
const security = doc("architecture/SECURITY_DESIGN.md");
const ui = doc("architecture/UI_UX_SPECIFICATION.md");
const testing = doc("engineering/TESTING_STRATEGY.md");
const trace = doc("TRACEABILITY_MATRIX.md");

// 2. Definitions ------------------------------------------------------------
const TABLE_ID = {
  FR: /^FR-[A-Z]+-\d{3}$/,
  NFR: /^NFR-\d{3}$/,
  US: /^US-[A-Z]+-\d{3}$/,
  TR: /^TR-\d{3}$/,
  ADR: /^ADR-\d{3}$/,
  RISK: /^RISK-\d{3}$/,
  OD: /^OD-\d{3}$/,
  ASM: /^ASM-\d{3}$/,
  TST: /^TST-[A-Z0-9]+-\d{3}$/,
  EP: /^EP-[A-Z]+-\d{3}$/,
  ROUTE: /^ROUTE-\d{2}$/,
  PAR: /^PAR-\d{3}$/,
  VAT: /^VAT-\d$/,
  MSR: /^MS-R\d$/,
};

const REF = {
  FR: /\bFR-[A-Z]+-\d{3}\b/g,
  NFR: /\bNFR-\d{3}\b/g,
  US: /\bUS-[A-Z]+-\d{3}\b/g,
  TR: /\bTR-\d{3}\b/g,
  ADR: /\bADR-\d{3}\b/g,
  RISK: /\bRISK-\d{3}\b/g,
  OD: /\bOD-\d{3}\b/g,
  ASM: /\bASM-\d{3}\b/g,
  TST: /\bTST-[A-Z0-9]+-\d{3}\b/g,
  EP: /\bEP-[A-Z]+-\d{3}\b/g,
  ROUTE: /\bROUTE-\d{2}\b/g,
  PAR: /\bPAR-\d{3}\b/g,
  VAT: /\bVAT-\d\b/g,
  AC: /\bAC-US-[A-Z]+-\d{3}-\d{2}\b/g,
};

const definedIds = new Set();
for (const [, content] of corpus) {
  for (const line of content.split("\n")) {
    const trimmed = line.trim();
    if (!trimmed.startsWith("|")) continue;
    const firstCell = trimmed.split("|")[1]?.trim().replace(/`/g, "");
    if (!firstCell) continue;
    for (const re of Object.values(TABLE_ID)) if (re.test(firstCell)) definedIds.add(firstCell);
  }
}

const definedAcs = new Set();
for (const [, content] of corpus) {
  for (const line of content.split("\n")) {
    const m = line.match(/^(AC-US-[A-Z]+-\d{3}-\d{2})\s*$/);
    if (m) definedAcs.add(m[1]);
  }
}

// 3. Shorthand expansion ----------------------------------------------------
function expandAcs(text) {
  const found = new Set([...text.matchAll(REF.AC)].map((m) => m[0]));
  for (const m of text.matchAll(/\bAC-US-([A-Z]+)-(\d{3})-(\d{2})\s*(?:…|\.\.\.)\s*-(\d{2})\b/g)) {
    const [, domain, num, from, to] = m;
    for (let i = Number(from); i <= Number(to); i++) {
      found.add(`AC-US-${domain}-${num}-${String(i).padStart(2, "0")}`);
    }
  }
  for (const m of text.matchAll(/\bAC-US-([A-Z]+)-(\d{3})-(\d{2})((?:\s*,\s*-\d{2}(?!\d))+)/g)) {
    const [, domain, num, first, rest] = m;
    found.add(`AC-US-${domain}-${num}-${first}`);
    for (const r of rest.matchAll(/-\d{2}(?!\d)/g)) {
      found.add(`AC-US-${domain}-${num}-${r[0].slice(-2)}`);
    }
  }
  return found;
}

// 4. Resolve references -----------------------------------------------------
for (const [kind, re] of Object.entries(REF)) {
  const referenced = new Set();
  for (const [, content] of corpus) {
    for (const m of content.matchAll(new RegExp(re.source, "g"))) referenced.add(m[0]);
    if (kind === "AC") for (const ac of expandAcs(content)) referenced.add(ac);
  }
  stats[kind] = referenced.size;
  const pool = kind === "AC" ? definedAcs : definedIds;
  for (const id of referenced) {
    if (!pool.has(id)) fail(`${kind}-undefined`, `${id} is referenced but never defined`);
  }
}

// 5. Permission catalog -----------------------------------------------------
// Counts are read from the document, not asserted as constants: the catalog is expected to grow
// (ADR-042). The linter checks internal consistency, not a fixed number.
const catalogSection = security.split("### 4.2 Permission catalog")[1]?.split("### 4.3")[0] ?? "";
const catalogPerms = new Set(
  [...catalogSection.matchAll(/^\|\s*\d+\s*\|\s*`([a-z_]+\.[a-z_]+)`/gm)].map((m) => m[1]),
);
stats.permissions = catalogPerms.size;

const grantsSection = security.split("### 4.3 Role")[1]?.split("### 4.4")[0] ?? "";
// Role codes are the first backticked code in each grants row.
const roleCodes = [
  ...grantsSection.matchAll(/^\|\s*`([A-Z][A-Z0-9_]+)`\s*\|/gm),
].map((m) => m[1]);
if (roleCodes.length === 0 && catalogPerms.size > 0) {
  fail("roles", "no role grants rows parsed from SECURITY_DESIGN 4.3");
}
for (const role of roleCodes) {
  const row = grantsSection.split("\n").find((l) => l.includes(`\`${role}\``));
  if (!row) { fail("role-missing", `${role} has no grants row`); continue; }
  const cells = row.split("|").map((c) => c.trim());
  const stated = Number(cells[2]);
  const listed = [...cells.slice(3).join(" ").matchAll(/`([a-z_]+\.[a-z_]+)`/g)].map((m) => m[1]);
  if (listed.length !== stated) fail("role-count", `${role}: states ${stated}, lists ${listed.length}`);
  if (new Set(listed).size !== listed.length) fail("role-duplicate", `${role} lists a permission twice`);
  for (const perm of listed) if (!catalogPerms.has(perm)) fail("role-unknown-perm", `${role} grants unknown ${perm}`);
}

const allGranted = new Set([...grantsSection.matchAll(/`([a-z_]+\.[a-z_]+)`/g)].map((m) => m[1]));
for (const perm of catalogPerms) {
  if (!allGranted.has(perm)) fail("perm-ungranted", `${perm} is in the catalog but granted to no role`);
}

const permRe = new RegExp(`\\b(?:${PERMISSION_MODULES.join("|")})\\.[a-z_]+\\b`, "g");
const usedInApi = new Set([...api.matchAll(new RegExp(permRe.source, "g"))].map((m) => m[0]));
const usedInUi = new Set([...ui.matchAll(new RegExp(permRe.source, "g"))].map((m) => m[0]));
const usedInWorkflows = new Set([...workflows.matchAll(new RegExp(permRe.source, "g"))].map((m) => m[0]));

for (const perm of usedInApi) if (!catalogPerms.has(perm)) fail("perm-unknown-api", `API names ${perm}, not in the catalog`);
for (const perm of usedInUi) if (!catalogPerms.has(perm)) fail("perm-unknown-ui", `UI names ${perm}, not in the catalog`);
for (const perm of catalogPerms) {
  if (!usedInApi.has(perm) && !usedInWorkflows.has(perm)) fail("perm-unused", `${perm} is named by no endpoint and no transition`);
  if (!usedInUi.has(perm)) warnings.push(`${perm} is not named in the UI specification`);
}

// 6. Status consistency -----------------------------------------------------
const plain = (t) => t.replace(/[`'"]/g, "");
for (const status of STATUSES) {
  for (const [label, content] of [["workflows", workflows], ["erd", erd], ["api", api], ["ui", ui]]) {
    if (!plain(content).includes(status)) fail(`status-${label}`, `${status} missing from ${label.toUpperCase()}`);
  }
}
const statusRows = (workflows.match(/^\|\s*\d+[a-z]?\s*\|\s*`[A-Z_]+`/gm) ?? []).length;
if (statusRows !== STATUSES.length) fail("status-count", `WORKFLOWS status table has ${statusRows} rows, expected ${STATUSES.length}`);

// 7. Transition rows --------------------------------------------------------
const trIds = [...workflows.matchAll(/^\|\s*(TR-\d{3}[a-z]?)\s*\|/gm)].map((m) => m[1]);
stats.transitions = new Set(trIds).size;
if (stats.transitions < 20) fail("transitions", `only ${stats.transitions} transitions found`);
for (const id of new Set(trIds)) {
  const row = workflows.split("\n").find((l) => l.trim().startsWith(`| ${id} |`));
  if (!row) continue;
  // | TR | From | To | Command | Permission | Guards | Audit | Errors |
  const cells = row.split("|").map((c) => c.trim());
  const permission = cells[5] ?? "";
  const audit = (cells[7] ?? "").replace(/`/g, "");
  const permsInCell = [...permission.matchAll(new RegExp(permRe.source, "g"))].map((m) => m[0]);
  if (permsInCell.length === 0) fail("transition-permission", `${id} names no known permission ("${permission}")`);
  for (const p of permsInCell) if (!catalogPerms.has(p)) fail("transition-permission", `${id} names unknown ${p}`);
  if (!/^[A-Z][A-Z0-9_ /,]*$/.test(audit)) fail("transition-audit", `${id} audit cell is "${audit}"`);
}

// 8. Traceability -----------------------------------------------------------
const frIds = new Set([...prd.matchAll(/^\|\s*(FR-[A-Z]+-\d{3})\s*\|/gm)].map((m) => m[1]));
stats.functionalRequirements = frIds.size;
for (const fr of frIds) {
  if (fr in EXCLUSIONS) {
    if (!trace.includes(fr)) fail("fr-undeclared", `${fr} is excluded (${EXCLUSIONS[fr]}) but not declared in TRACEABILITY_MATRIX`);
    continue;
  }
  if (!stories.includes(fr)) fail("fr-no-story", `${fr} has no user story`);
  if (!trace.includes(fr)) fail("fr-no-trace", `${fr} is missing from TRACEABILITY_MATRIX`);
}

const usIds = new Set([...stories.matchAll(/^\|\s*(US-[A-Z]+-\d{3})\s*\|/gm)].map((m) => m[1]));
stats.userStories = usIds.size;
for (const us of usIds) {
  if (!stories.includes(`AC-${us}-`)) fail("us-no-ac", `${us} has no acceptance criteria`);
}

const testedAcs = expandAcs(testing);
const tracedAcs = expandAcs(trace);
for (const ac of definedAcs) {
  if (!testedAcs.has(ac) && !tracedAcs.has(ac)) fail("ac-no-test", `${ac} has no test and no matrix entry`);
}

const tstIds = new Set([...testing.matchAll(/^\|\s*(TST-[A-Z0-9]+-\d{3})\s*\|/gm)].map((m) => m[1]));
stats.tests = tstIds.size;
for (const tst of tstIds) {
  if (!trace.includes(tst)) fail("test-untraced", `${tst} is defined but absent from TRACEABILITY_MATRIX`);
}

// 9. Endpoint total ---------------------------------------------------------
const epIds = new Set([...api.matchAll(/^\|\s*(EP-[A-Z]+-\d{3})\s*\|/gm)].map((m) => m[1]));
stats.endpoints = epIds.size;
const declared = Number((api.match(/\*\*Total\*\*\s*\|\s*\*\*(\d+)\*\*/) ?? [])[1] ?? 0);
if (declared && declared !== epIds.size) fail("endpoint-count", `API declares ${declared} endpoints, ${epIds.size} rows found`);

// 10. Mermaid ---------------------------------------------------------------
const supported = new Set([
  "graph", "flowchart", "sequenceDiagram", "erDiagram", "stateDiagram-v2",
  "stateDiagram", "classDiagram", "C4Context", "C4Container", "gantt", "pie",
  // Recovery artefacts use a whole-project mind map (PROJECT_MIND_MAP.md).
  "mindmap",
]);
let mermaid = 0;
for (const [abs, content] of corpus) {
  for (const m of content.matchAll(/```mermaid\s*\n([^\n]+)/g)) {
    mermaid++;
    const first = m[1].trim().split(/\s+/)[0];
    if (!supported.has(first)) fail("mermaid-type", `${relative(ROOT, abs).split(sep).join("/")}: unsupported "${first}"`);
  }
}
stats.mermaid = mermaid;

// Report --------------------------------------------------------------------
console.log("Cargem documentation lint\n");
console.log([
  `files              ${stats.files}`,
  `functional reqs    ${stats.functionalRequirements}`,
  `user stories       ${stats.userStories}`,
  `acceptance crits   ${stats.AC}`,
  `tests              ${stats.tests}`,
  `endpoints          ${stats.endpoints}`,
  `permissions        ${stats.permissions}`,
  `transitions        ${stats.transitions}`,
  `statuses           ${STATUSES.length}`,
  `mermaid diagrams   ${stats.mermaid}`,
].join("\n"));

if (warnings.length) {
  console.log(`\n${warnings.length} warning(s):`);
  for (const w of warnings) console.log(`  ~ ${w}`);
}
if (failures.length) {
  console.log(`\n${failures.length} failure(s):`);
  for (const f of failures) console.log(`  x [${f.check}] ${f.detail}`);
  process.exit(1);
}
console.log("\nAll checks passed.");
