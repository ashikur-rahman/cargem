# AGENTS.md — Cargem Platform Operating Rules

This file is the entry contract for anyone — human or AI agent — writing code in this repository. Read it fully before your first change. It is deliberately prescriptive: the product replaces a **live** system with real users and real data, so these rules *are* the convention.

Start with [docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md). The full planning set is indexed in [docs/README.md](docs/README.md).

**Current state:** both delivered foundations (MS-0 walking skeleton, MS-1 identity/RBAC/audit/settings)
and the full planning set exist. The product is a **replatform of a live FileMaker Pro 12 dealership
system**, not a greenfield build; §1a governs how to work on it. Development resumes at MS-R0; see
[docs/engineering/IMPLEMENTATION_ROADMAP.md](docs/engineering/IMPLEMENTATION_ROADMAP.md). Before relying on any
status in this file, read [HANDOFF.md](docs/engineering/HANDOFF.md) — it is updated every session and this
contract is not.

---

## 1. What this product is

An internal dealership management application for Cargem (Hiltop Motors Ltd), a UK car dealership.
Staff record vehicles from purchase through inspection, preparation, publication, reservation and sale,
with cost and margin visible only to authorised roles — plus CRM, lead generation, workshop, finance,
integrations and a reduced HR set. It **replaces an existing FileMaker Pro 12 system** described in
[docs/legacy/LEGACY_SYSTEM_ANALYSIS.md](docs/legacy/LEGACY_SYSTEM_ANALYSIS.md).

**Users:** 5–30 internal staff across ~28 named privilege sets. **Scale:** ~286,000 legacy vehicle
records; **multi-tenant** (many dealerships) and **multi-site** (Cargem operates four: Rainham, Beckton,
Canning Town, Thames). GBP only. **Deployment:** one VPS, Docker Compose, Caddy.

**In scope now (this programme):** inventory, procurement, deals, customers, part-exchange, finance
and commissions, workshop, CRM/leads, AI document search, integrations, and HR (employees, rota,
holidays, absence).

**Explicit non-goals — do not build these without a recorded decision:** payroll (deferred, boundary
reserved), a public customer portal, the mobile app itself (the API contract only), and any AI feature
that auto-commits a business change. See [PRODUCT_REQUIREMENTS §3](docs/product/PRODUCT_REQUIREMENTS.md)
and [DECISIONS.md](docs/engineering/DECISIONS.md).

### 1a. This is a replatform — inspect before you build

The product replaces a **live FileMaker Pro 12 system** with real users, real data and years of established
practice (`ADR-029`). Most "new" features already exist in some form. **Do not assume a capability is absent
because it is not visible in the current frontend** — the frontend is four screens; the legacy system is ~100
tables.

Before implementing anything, in this order:

1. **Inspect what exists.** Read the relevant modules under `backend/src/main/java/com/cargem/` and
   `frontend/src/`, the tables in the [ERD](docs/architecture/ERD.md), the migrations, and any script or job that
   already does part of the work.
2. **Follow the process end to end.** Read [END_TO_END_FLOW](docs/product/END_TO_END_FLOW.md) §1–§3 to see where
   the feature sits, what runs before it and what receives its output.
3. **Check the parity position.** [PARITY_MATRIX](docs/engineering/PARITY_MATRIX.md) §0 lists every module
   walked through so far and §1 defines what "replaced" means; [IMPLEMENTATION_ROADMAP](docs/engineering/IMPLEMENTATION_ROADMAP.md)
   §5 places it in a milestone.
4. **Read the owning module specification** under `docs/product/modules/` and the decisions in
   [DECISIONS.md](docs/engineering/DECISIONS.md) that shape it.
5. **Classify what you found** — already exists and works, partially implemented, specified but not built, or
   absent — and state that classification in the session journal (§8a), which is where the next session looks.

**Extend, do not duplicate.** Reuse the existing module, service, endpoint, table, component and rule. Creating
a second one, even a better one, splits the source of truth and is how a replatform turns back into two systems.
§10 applies: do not invent a module, table, endpoint or field that already exists under another name.

**Preserve existing behaviour unless an approved requirement changes it.** A difference from the legacy system is
a **decision**, not a refactor: record what the legacy system did, what the new one does, the business impact and
why, in the module specification and — if it changes a contract — in [DECISIONS.md](docs/engineering/DECISIONS.md).

**Do not rebuild, simplify or delete working functionality because a different approach looks easier.** Where the
legacy behaviour is unclear, investigate and record the uncertainty as `OD-` (§11.3–§11.4); do not assume.

## 2. Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, TypeScript 5, Vite, React Router 6, TanStack Query 5, TanStack Table 8, React Hook Form + Zod, Tailwind, shadcn/ui (Radix), Recharts, Lucide, Sonner |
| Backend | Java 21, Spring Boot 3.5, Spring Security, Spring Session JDBC, Spring Data JPA, Spring Modulith, Gradle Kotlin DSL |
| Database | PostgreSQL 16, Flyway |
| Files | Local volume via a `FileStorage` interface, served only by Spring |
| Docs | springdoc-openapi 3.1, generated TypeScript client |
| Tests | JUnit 5, AssertJ, Testcontainers, MockMvc, Vitest, RTL, Playwright, axe |
| Delivery | GitHub Actions, Docker, Caddy, single VPS |

Do not add a dependency without a recorded decision in [docs/engineering/DECISIONS.md](docs/engineering/DECISIONS.md). No ORMs beyond JPA, no state-management library beyond TanStack Query plus React state, no UI kit beyond shadcn/Radix, no Redis, no message broker, no vector database.

A stack change is an approval-gated decision, not a judgement call at the keyboard: see §11.2 before adding,
removing or replacing any dependency.

## 3. Commands

These are the only sanctioned entry points. Do not invent alternatives.

```bash
# Local environment (from repo root)
docker compose up --build          # Postgres, backend, frontend, Caddy, Mailpit
docker compose down -v             # Destroy local data

# Backend (from backend/)
./gradlew bootRun                  # Run against local Postgres
./gradlew test                     # Unit tests
./gradlew integrationTest          # Testcontainers integration tests
./gradlew securityTest             # Permission matrix, lifecycle, concurrency
./gradlew spotlessApply            # Format (googleJavaFormat). This is the only style gate configured
./gradlew spotlessCheck
./gradlew build                    # Full build

# Frontend (from frontend/)
pnpm install
pnpm dev                           # Vite dev server (proxies /api)
pnpm build
pnpm test                          # Vitest
pnpm lint
pnpm e2e                           # Playwright
pnpm openapi:generate              # Regenerate the TS client from /v3/api-docs

# Database
docker compose run --rm migrate    # Apply Flyway migrations
./gradlew flywayInfo               # Inspect migration state

# Documentation
node scripts/doc-lint.mjs          # Must pass before every commit
node scripts/session-start.mjs     # Resume briefing: where we stopped, measured
node scripts/verify-vat-examples.mjs  # Recomputes both client VAT examples from the document itself
```

Mailpit web UI: `http://localhost:8025`. API docs (non-production): `http://localhost:8080/v3/api-docs`.

## 4. Repository layout

```
cargem-platform/
├── AGENTS.md                    # this file
├── docs/                        # planning set (see docs/README.md)
├── scripts/
│   ├── doc-lint.mjs             # documentation consistency check
│   ├── backup.sh
│   ├── restore-drill.sh
│   └── smoke.sh
├── backend/
│   ├── build.gradle.kts
│   ├── src/main/java/com/cargem/<module>/…
│   ├── src/main/resources/application*.yml
│   ├── src/main/resources/db/migration/V*.sql
│   └── src/test/java/…
├── frontend/
│   ├── src/app/                 # shell, router, providers
│   ├── src/routes/              # one folder per page
│   ├── src/features/<domain>/   # api, components, schemas
│   ├── src/components/          # ui, data-table, layout, feedback
│   ├── src/lib/                 # api-client, permissions, format
│   ├── src/generated/           # OpenAPI client (committed, never hand-edited)
│   └── e2e/
├── docker/
│   ├── Dockerfile.backend, Dockerfile.frontend
│   ├── Caddyfile
│   └── compose.yml
└── .github/workflows/
```

## 5. Backend module boundaries

Modules: `platform`, `identity`, `authz`, `inventory`, `procurement`, `sales`, `finance`, `crm`, `leads`, `workshop`, `documents`, `integration`, `ai`, `hr`, `dashboard`, `reporting`, `audit`, `notification`. **Reserved and empty:** `payroll`.

Hard rules, enforced by Spring Modulith `verify()` and ArchUnit in CI:

1. Cross-module access **only** through the target module's `api` package (`@NamedInterface`). Never import `..internal..`.
2. `platform` depends on nothing internal. `identity`, `inventory`, `sales`, `procurement`, `audit`, `notification` may depend on `platform.api`; `procurement` and `sales` may depend on `inventory.api`.
3. `dashboard` and `reporting` read through named `v_*` views with read-only SQL and may not import other modules' internals or write anything.
4. No module cycles. If you need one, the boundary is wrong — redesign.
5. Controllers never call repositories. The path is controller → service (`@Transactional`) → repository.
6. Non-transactional side effects (email, notifications, cache eviction) go through `@TransactionalEventListener(AFTER_COMMIT)`.

## 6. Non-negotiable rules

### 6.1 Authorization

- **Authentication is username + password + TOTP** (`ADR-075`). An email address is optional contact data and is
  never required to create, sign in or recover an account (`ADR-073`).
- **A missing or wrong second factor returns the same `INVALID_CREDENTIALS` as a wrong password.** Do not add a
  distinct "TOTP required" response: it confirms a valid password to an attacker. The reason belongs in the audit
  trail only.
- **A restricted session is not a full session.** `RestrictionPolicy` is an allow-list and the filter denies by
  default; if you add an endpoint, assume it is already denied to a restricted session unless you deliberately
  add it.
- **Recovery is administrator-assisted and audited.** A temporary credential is returned **once**, never emailed,
  never logged and never audited; it is single-use, expires, and forces a change. A second-factor reset never
  grants access — it moves the user to the enrolment restriction.
- Every endpoint carries an explicit capability check — `@PreAuthorize("@authz.has('module','ACTION')")` — or is explicitly public (login, forgot/reset password, accept invitation, CSRF bootstrap, token seam, WhatsApp webhook). The build fails on an unannotated mutating endpoint.
- **Capabilities** are defined in module metadata; **grants** live in the database and are editable at runtime by an administrator ([SECURITY_DESIGN](docs/architecture/SECURITY_DESIGN.md), ADR-042). Never hard-code an access decision from a role name; never accept a capability from the client for a decision.
- A role change is a security change: metadata + migration + API + UI map + the generated authorization-matrix tests, in one pull request. The matrix must pass for all 28 privilege sets.
- **Field gating** is mandatory. Without the cost capability, `purchasePrice`, `additionalCosts`, `landedCost`, `minSellingPrice` and cost arrays must be **absent** from the response — not null. Without the profit capability, margin fields are absent. Use the single `FieldAccessPolicy` for JSON and export columns.
- The frontend never enforces security. Hiding a button or menu is UX; the API is the boundary. Anything hidden in the UI must still be refused by the API.

### 6.1a Tenancy and sites

- **No query executes without a tenant scope.** The data layer refuses rather than defaulting to "all
  tenants" (ADR-045). Every business table carries `tenant_id`; RLS is enforced, not merely intended.
- **Tenant comes from the authenticated principal**, never from a header, query parameter or request body.
- **Sites are data.** Never hard-code Rainham, Beckton, Canning Town or Thames in application logic; they
  are seed records (ADR-046).
- **Modules are not configured per site.** All modules exist at every site; access is decided by role and
  permission (ADR-047). Never branch on a site name to show or hide a module.
- **Never create a duplicate vehicle for a transfer.** A transfer is a movement record; the vehicle keeps
  one row, one purchase and its full history (ADR-050).
- **Platform support access is a grant**, never standing access: time-boxed, reason recorded, audited, and
  visible to the tenant (ADR-051).
- Every new tenant-scoped endpoint needs an **isolation test** proving tenant A cannot reach tenant B.

### 6.2 Vehicle lifecycle

- `vehicles.status` changes **only** through `POST /vehicles/{publicId}/transitions` or the reservation/sale/delivery commands. Never through a `PATCH`, never through a repository save, never in a migration.
- Only transitions in the [WORKFLOWS §4 matrix](docs/product/WORKFLOWS.md) exist. There is no override, force or admin bypass.
- Guards are evaluated **after** `SELECT … FOR UPDATE` inside the same transaction as the write.
- Every transition appends `vehicle_status_history` and emits an audit event. Both are mandatory; neither is an option flag.
- Reservation and sale each perform their own status change in one transaction. Never split into two client calls.
- Lock order is always vehicle → reservation → sale → costs. Do not acquire them in another order.

### 6.3 Data and money

- Money is `BigDecimal` scale 2, `NUMERIC(12,2)`, serialised as a **string** (`"15995.00"`). Never `double`, never `float`, never a JSON number.
- Every vehicle has a **stock scheme** (`MARGIN`, `STANDARD`, `EXEMPT`) and every profit and VAT figure is computed by the formulas in [VAT_AND_MARGIN_MODEL](docs/product/VAT_AND_MARGIN_MODEL.md). Never compute VAT inline in a screen or report; never hard-code the rate.
- `landed_cost` is derived by query from `vehicle_costs`. Never store it on `vehicles`.
- Cost rows are written by exactly one source with `UNIQUE (source_type, source_id)`. Posting is idempotent (upsert), never insert-on-complete.
- Sale snapshots (`sale_price_snapshot`, `landed_cost_snapshot`) are written once and never updated.
- Soft delete only where the ERD says so. `audit_logs` and `vehicle_status_history` are append-only; the application role has no `UPDATE`/`DELETE` on them.
- Every mutable business table has `version` and uses optimistic locking on `PATCH`.
- No `SELECT *` in new native queries. No string-concatenated SQL. Sort and filter fields come from a whitelist.
- Store timestamps UTC; format with `en-GB` and `Europe/London`.

### 6.4 Files

- Files live outside the web root; the only read path is `GET /api/v1/files/{publicId}` with a permission and visibility check.
- Storage keys are random and generated. Never derive a path from a user-provided filename.
- Validate by magic bytes, not by extension or declared type. Re-encode images to strip EXIF/GPS.
- Downloads always send `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-store`, and are audited.

### 6.5 Audit

- Emit an audit event for every action in the catalog in [SECURITY_DESIGN §7.2](docs/architecture/SECURITY_DESIGN.md).
- Audit rows contain no passwords, hashes, tokens, session ids or file contents, and no customer contact details. Free text is recorded as `{"changed": true}`.
- Audit writes for state changes happen in the same transaction as the change.

### 6.6 Migrations

- Flyway, forward-only. **Never edit an applied migration file.** Add a new one.
- Additive and backward compatible with the previous application version (expand/migrate/contract). Destructive changes require two releases.
- One concern per migration. Explicit `ON DELETE` on every foreign key. Constraint and index names follow `uq_`/`ck_`/`ix_`/`fx_` conventions from the ERD.
- A migration must apply in under 60 seconds on production-sized data.

### 6.7 Security

- No secrets in the repository, in images, or in `system_settings` for credentials. Environment variables only.
- CSRF stays enabled. The one exclusion is the WhatsApp webhook `/api/v1/webhooks/whatsapp`, which ignores sessions and is protected by
  Meta's signature (`ADR-160`); another needs its own ADR. CORS is not configured (same origin only).
- Never disable a security control to make a test pass. If a control blocks you, the design is wrong — raise it.
- Never log request bodies on auth endpoints, credentials, tokens or personal data.
- Parameterised queries only. React escapes by default; never use `dangerouslySetInnerHTML`.
- No new endpoint without a permission and a permission-matrix test.

## 7. Conventions

**Backend packages:** `com.cargem.<module>.{api, internal.{domain,service,repo,web}, config}`.
**Entities** are never returned from controllers; every endpoint has request/response DTOs.
**Validation** lives in request records (Jakarta Validation) plus service-level business rules. Controllers do not contain business logic.
**Errors** are `application/problem+json` with a stable `code` from [API_SPECIFICATION §1.2](docs/architecture/API_SPECIFICATION.md). Map unique-index violations to a specific 409; never let them surface as 500.
**Transactions** are declared on service methods, not on controllers or repositories.
**Nullability** is explicit; prefer `Optional` in repositories and non-null return types in services.
**Tests** are named for behaviour. One assertion theme per test. No `Thread.sleep`.

**Frontend:** feature-first folders; server state only in TanStack Query; filters and pagination in the URL; forms with RHF + Zod; every page implements loading, empty, error and 403 states; permission checks via `<Can>` and `<RequirePermission>`; no raw hex colours; formatting via `src/lib/format.ts`.
**Components:** if a pattern is used twice, it becomes a shared component. Never restyle a raw `<table>`, `<input>` or `<button>` in a page.

## 8. Documentation discipline

Each fact lives in exactly one document. Change the owning document first, then the code.

| You are changing… | Update first |
|---|---|
| A requirement | [PRODUCT_REQUIREMENTS](docs/product/PRODUCT_REQUIREMENTS.md) |
| A VAT rule, stock scheme or margin formula | [VAT_AND_MARGIN_MODEL](docs/product/VAT_AND_MARGIN_MODEL.md) |
| A status or transition | [WORKFLOWS](docs/product/WORKFLOWS.md) |
| A capability, privilege set or menu rule | [SECURITY_DESIGN](docs/architecture/SECURITY_DESIGN.md) |
| A table or column | [ERD](docs/architecture/ERD.md) |
| An endpoint | [API_SPECIFICATION](docs/architecture/API_SPECIFICATION.md) |
| A screen or route | [UI_UX_SPECIFICATION](docs/architecture/UI_UX_SPECIFICATION.md) |
| A test approach | [TESTING_STRATEGY](docs/engineering/TESTING_STRATEGY.md) |
| A decision | [DECISIONS](docs/engineering/DECISIONS.md) — never silently |
| Legacy behaviour or a supplied reference | [LEGACY_SYSTEM_ANALYSIS](docs/legacy/LEGACY_SYSTEM_ANALYSIS.md) and the parity matrix |
| Anything supplied by the client | `docs/legacy/reference/` then run `node scripts/ingest-legacy.mjs` |
| The end-to-end process picture | [END_TO_END_FLOW](docs/product/END_TO_END_FLOW.md) |

A document states **what is required and what was decided**; it does not, by existing, prove that anything is
built. Whenever a document records progress, qualify it with the vocabulary in §9.1 and point at the evidence.
Where a status in `AGENTS.md` and a status in a dated document disagree, the dated document wins — and the
disagreement is a defect to fix, not a discrepancy to tolerate.

### 8.1 The flow document is mandatory, every time

`docs/product/END_TO_END_FLOW.md` is a **living document** and part of the definition of done. Whenever a
module or feature is walked through with the client:

1. Update §1 the whole-flow diagram and §2 the stage table (append stages, never renumber).
2. Update §3 if a site, route or handover step changed.
3. Update §5 the coverage table and §8 the change log, and bump the version line.
4. Commit it in the same session as the module change — never in a later one.

Never delete a stage to simplify the picture; mark it superseded with a date. Where the flow document and
a module document disagree, the module document wins and the flow is corrected — it is a view, not a
source of truth.

### 8.2 Resuming after lost context

If a session loses its context, starts fresh, or the earlier conversation is unavailable, do not guess at
progress. Run this first — it prints the position, recent commits, the last session's recorded next step,
the specification coverage, measured counts and the blocking decisions:

```bash
node scripts/session-start.mjs
```

Then read, in this order:

1. `docs/engineering/HANDOFF.md` — current position, what is specified, what is next.
2. The latest entries in `docs/journal/` (newest first) — decisions and corrections per session.
3. `docs/product/END_TO_END_FLOW.md` §5 — what is specified versus not yet walked through.
4. `docs/engineering/PARITY_MATRIX.md` §0 — the module walkthrough register.

Then continue from the "Next step" in the latest journal entry. Do not re-walk a module that is already
specified unless the client supplies new screens or corrections. If the journal claims work is complete, check
the §9.1 status it states and whether the evidence is there — resume from the **verified** position, not from
the most optimistic sentence in the file.

**Chat history never travels between machines or sessions; the repository does.** If something is not
written into `docs/` and committed, it did not happen. This is why every session ends with a journal entry,
a CHANGELOG entry and a push — and why `HANDOFF.md` is the first file a new session reads.

Run `node scripts/doc-lint.mjs` before committing documentation. It fails on a broken ID, an unknown
capability, a mismatched grant, an inconsistent status, or an untraceable requirement.

## 8a. Session protocol (continue every day)

Every working session must leave a durable record so the next one can resume:

1. Write `docs/journal/YYYY-MM-DD-<slug>.md`: goal, decisions, **files changed**, open questions, next step.
2. Add its row to [SESSION_JOURNAL.md](docs/engineering/SESSION_JOURNAL.md) and an entry to
   [CHANGELOG.md](docs/CHANGELOG.md).
3. Commit at the end of the session with a message naming it. Never leave documentation changes
   uncommitted.
4. Raw chat transcripts are not committed; the journal entry is the record.
5. Before any milestone, check `docs/journal/` for the latest entry so context is not lost.
6. Produce the completion report in §9.2 for any substantial task, and use the status vocabulary in §9.1 — a
   journal entry is a record of what happened, not a placeholder for "done".

### 8a.1 Parallel work, ownership and integration

More than one session, agent or specialist may work on this repository at once. Parallelism is allowed;
uncoordinated parallelism is not. These rules are deliberately small — they are meant to fit the Git and
documentation workflow above, not to add a management layer.

**Ownership.** Every substantial task has one named owner and one journal entry (§8a). State its scope, expected
output, affected modules, dependencies and acceptance criteria **before** work starts. Do not hand two agents
overlapping implementation responsibility for the same area without saying, in writing, who integrates.

**Before starting.** Identify the shared surface: the same files, migrations, endpoints, DTOs, design tokens and
documents. If two tasks touch the same critical file, sequence them or split the file's ownership — do not let
both edit it concurrently. Use a separate branch or worktree per task (§3, ADR-025) when the work is long-running
or touches a shared module.

**While working.** Each agent records what it inspected, what it changed, what it tested (with the result), what
it left unresolved, and any assumption or decision that needs human approval (§11). An assumption buried in code
is invisible to the integrating agent and to the next session.

**Integrating.** Read the actual diff, not the summary. Check it against §5 module boundaries, §6 rules and §7
conventions. Resolve a conflict deliberately — take neither side by default — and re-run the combined checks
afterwards. The integrating agent owns the merged result: "it passed in my branch" is not evidence for `main`.

**Quality gate.** A delegated task is not done because the agent reports success. It is done when the changes
have been reviewed, the relevant tests have actually run, and the owning documents agree (§9, §9.2).

## 8b. Demo gate

A milestone is not complete until it is demonstrable in a browser with a written test guide (ADR-044).
Provide the URL, the logins for the key privilege sets, and step-by-step expected outcomes; keep the
guide in `docs/demos/` and assert its key outcomes with a verify script.

## 8c. Design sources — the skill wins

**Resolved 2026-12-08 (`ADR-072`).** Where the design sources conflict, `.commandcode/skills/crm-dashboard/SKILL.md`
is **authoritative**, and **Ocean Teal is the primary palette**.

Before designing **any** interface:

1. Read [DESIGN_REFERENCE.md](docs/architecture/DESIGN_REFERENCE.md) — the client's visual style guide.
2. Read [DESIGN_CONFLICTS.md](docs/architecture/DESIGN_CONFLICTS.md) — how the three sources compared and how
   the conflict was resolved. It is now a **record**, not an open question.
3. Follow `frontend/src/styles/tokens.css`. **Never** hardcode a colour, font, radius or shadow outside it.

**The live decisions:** Ocean Teal, `data-palette="ocean"` + `data-theme="light|dark"`; Schibsted Grotesk and
Funnel Display (Inter is forbidden by the skill); cards 18px, pills 10px, chips 7px; sidebar 228px; animated
counters and confetti **permitted**.

**Two rules that are easy to get wrong.** `--color-accent` is a **fill** — it is a pastel, so use
`--color-on-accent` for text on it and `--color-accent-text` for accent-coloured text. And **four of the skill's
light-mode foregrounds were darkened to reach WCAG AA**; `frontend/src/styles/tokens.test.ts` asserts every
contrast pair, so a careless palette edit fails the build rather than shipping unreadable text.

**Fonts are self-hosted** in `frontend/public/fonts/` because the CSP sets `font-src 'self' data:`. Do not link a
third-party font host, and do not widen the CSP to allow one.

## 9. Definition of done

A change is not done until every line below is true **and evidenced** — a claim without the command output,
test result or commit it refers to is not evidence.

- [ ] Code reviewed with at least one approval
- [ ] Unit, integration and permission-matrix tests **executed and passing**; new endpoint added to the matrix
- [ ] Field gating tested negatively where the change touches cost, profit, price or documents
- [ ] Audit event emitted for any sensitive action, and tested
- [ ] Migration added (never edited) and tested against existing data
- [ ] OpenAPI regenerated; TypeScript client regenerated and committed
- [ ] UI states implemented: loading, empty, error, 403
- [ ] Accessibility verified for new routes (axe, keyboard)
- [ ] Owning document updated and `doc-lint` passing
- [ ] No new secrets, no disabled security control, no commented-out code

### 9.1 Status vocabulary — one word, one meaning

Documentation, code, tests and deployment are **different kinds of evidence**. Use these words precisely in
journal entries, handoffs, milestone reports and replies; never let one stand in for another.

| Status | Means | Evidence required |
|---|---|---|
| **Specified** | Requirements or expected behaviour are written down. | A requirement, story or acceptance criterion in the owning document. |
| **Designed** | The architecture, workflow or approach is chosen. | An `ADR` or a design section. |
| **Implemented** | Code or configuration exists. | The files and the commit. |
| **Tested** | The relevant tests were **run** and passed. | The command and its result — a suite that was skipped is not tested. |
| **Demonstrated** | Exercised successfully in a representative environment. | URL, screenshots, or a verify script's output (§8b). |
| **Deployed** | Released to its intended environment **and verified there**. | A deployment record and a post-deploy check. |

Consequences that are easy to get wrong:

- A document that describes a feature does not make it **implemented**; a design does not make it **tested**.
- Passing unit tests do not make something **demonstrated**; a browser gate does (§8b).
- "It builds" is not "it runs". "It merged" is not "it is deployed".
- Say **automated** or **manual**, and name which. A hand-clicked check is real evidence, but it is not a test run.

The [PARITY_MATRIX](docs/engineering/PARITY_MATRIX.md) keeps its own four values because it tracks a different
question — whether a *legacy capability* has been replaced. Its `GREEN` means **Demonstrated** here, not merely
Tested: the matrix requires the requirement, the passing test and a browser walkthrough together.

When reporting, state the **lowest** status that is actually true, then name what is missing. A half-built
feature reported as "implemented" is worse than a half-built feature reported honestly, because the next person
stops checking. Also report: failed or skipped tests, incomplete paths, known limitations, open risks, and
anything still awaiting human approval (§11).

### 9.2 Completion report for a substantial task

End the task with this, in the reply and in the journal entry. Keep it short — headings, not prose.

1. **Requested** — what was asked.
2. **Inspected** — what was read before changing anything (§1a).
3. **Changed** — files and modules, with the commit reference.
4. **Tested** — the exact commands run and their **actual** result, including failures.
5. **Incomplete** — what remains, and why.
6. **Risks and dependencies** — what could break, what this waits on, which documents are now stale.
7. **Approval** — whether a human decision is still required (§11.2), and for what.
8. **Status** — the highest §9.1 status **actually** reached, with the evidence beside it.

Update [HANDOFF.md](docs/engineering/HANDOFF.md), the journal and the `CHANGELOG` whenever that status changes;
an outdated handoff is worse than no handoff, because it is trusted.

## 10. Do not

- Do not invent endpoints, statuses, permissions, roles, tables or fields. If it is not in the documents, propose a change to the documents first.
- Do not renumber, reuse or recycle an ID.
- Do not add a `status` update outside the transition command.
- Do not store money as a floating-point number.
- Do not return an entity from a controller, or expose a cost field without the permission check.
- Do not serve files statically, or from a path derived from user input.
- Do not edit an applied migration, or bypass the migration job in a deploy.
- Do not commit `.env`, credentials, tokens, dumps or customer data.
- Do not add microservices, queues, caches, vector stores, AI services or new frameworks without an ADR.
- Do not implement VAT, invoicing, CRM, HR or any other non-goal.
- Do not weaken a test, skip a security check, or use `--no-verify` to get a build green.
- Do not delete or rewrite planning documents silently; supersede them with a recorded decision.
- Do not implement an approval-gated change from §11.2. If you are unsure whether a change is gated, treat it as gated.
- Do not rebuild, rename or replace working functionality because a different approach looks cleaner (§1a).

## 11. When uncertain

1. Read the owning document; it usually answers the question.
2. Check [DECISIONS.md](docs/engineering/DECISIONS.md) for the rationale behind the current shape.
3. If the answer affects security, data integrity or the lifecycle, stop and raise it rather than choosing an unrecorded default.
4. If a decision is genuinely open, record it as `OD-` with an owner and a proposed default instead of guessing in code.
5. Prefer the boring solution. This product's value is reliability and clarity, not novelty.

### 11.1 What an agent may decide alone

Routine implementation inside architecture and requirements that are **already approved** needs no approval.
Add a field to an existing endpoint, write the test, fix the failing query, follow an `ADR` that already answers
the question — proceed.

Investigate, analyse and draft a recommendation at any time. Those are always allowed.

### 11.2 What requires explicit human approval first

Do not implement any of the following on your own initiative. Prepare the recommendation (§11.3), then wait.

- A **major architectural or stack change**: a new module, a new framework, a datastore, a queue, a cache, a
  vector store, or replacing one of the approved choices in §2.
- A change to an **established business rule, workflow or financial calculation**: VAT and margin formulas,
  status transitions, reservation/deposit rules, commission, or any figure a report or invoice depends on.
- A **database schema change with data-loss or significant-migration implications**: dropping or retyping a
  column, rewriting rows, a non-additive migration, or anything that cannot be rolled back by redeploying the
  previous image (§6.6).
- A **destructive or restructuring operation**: deleting, overwriting or reorganising existing data, files,
  modules or documented functionality.
- A change to **authentication, authorisation, permissions or a security policy** — including the capability
  catalog, the grant matrix, the second-factor and recovery model (§6.1), or the CSP and other browser controls.
- A change to **agreed scope, milestone definitions or product direction** — including anything listed as a
  non-goal in §1, and any new `ADR` that reverses an accepted one.
- A **third-party integration, licensing commitment or infrastructure cost**: a paid service, a provider
  account, a contract, or a change to hosting that carries spend (`OD-009`).

### 11.3 How to prepare a decision for approval

State, in the journal entry and in the message asking for approval:

1. **The problem** and why it cannot be resolved from the existing documents.
2. **The options**, including doing nothing.
3. **The impact** of each option: modules, tables, endpoints, screens, migration and rollback.
4. **The risks** — security, data integrity, cost, schedule, and what breaks if the choice is wrong.
5. **Your recommendation** and the reasoning.

Then record the outcome as an `ADR` when it is accepted, or as an `OD-` when it is deferred.
`DECISIONS.md` §1 governs the format; an accepted `ADR` is immutable and is superseded, never edited.

### 11.4 Boundaries of an approval

- **Silence is not approval.** Neither is an unanswered question, an assumption recorded in a document, or
  approval of a *different* decision earlier. Approval names the specific change.
- **An approval covers what it names and nothing else.** "Approved the VAT formula" does not approve a schema
  change that stores its result differently.
- **A documented decision that already resolves the question is the approval.** Follow it; do not re-ask.
- **Approval is needed once per decision, not once per edit.** After it is recorded, implement normally.
- If work must pause for approval, record the blocker as `OD-` with an owner and proposed default, and continue
  on what is not blocked.

## 12. Open items to be aware of

Eleven business decisions remain open (see [DECISIONS §5](docs/engineering/DECISIONS.md)). The four that can block work: OD-002 (VAT/invoicing boundary, blocks MS-4), OD-004 (publication gate values, blocks MS-3), OD-005 (discount approver, blocks MS-4), OD-009 (hosting/domain/SMTP, blocks staging). Do not resolve these by assumption.

---

*Last verified: 2026-12-08 · Applies to the whole repository · Supersedes nothing (first version).*

**This file is the standing contract, not a status report.** Dated facts — counts, milestone position, which
feature is built — live in [HANDOFF.md](docs/engineering/HANDOFF.md) and the newest journal entry, and are
superseded there. When the two disagree about status, the handoff wins; when they disagree about a rule, this
file wins, and the discrepancy is a defect to raise. Change a rule here only with a recorded decision (§11), and
update the "Last verified" line when you do.
