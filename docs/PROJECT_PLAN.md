# Cargem Platform — Project Plan

> **Owner:** Technical Lead
> **Canonical artefacts:** scope map, document index, locked decisions summary, first milestone
> **Status:** Re-baselined for replatform — see [CHANGELOG.md](./CHANGELOG.md)
> **Last updated:** 2026-12-02
> **Audience:** Cargem director, delivery team, any engineer or AI agent starting work

---

## 1. Executive summary

Cargem **already runs an in-house dealership system** built on FileMaker Pro 12: one live system
covering stock, deals, finance, part-exchange, workshop, payroll and rota, with ~286,000 vehicle
records in a single denormalised table and per-field change logging. It is slow when used off-site and
has accumulated data-quality and modelling problems that cannot be fixed inside FileMaker.

This project **replaces that system** with a fast, well-modelled web application, and then **extends**
it with CRM, lead generation, integrations and a reduced HR set. It is a **replatform plus scope
expansion**, not a greenfield build.

**What the programme delivers:** a secure, fast, highly responsive internal application on a flexible
core architecture — a metadata-driven module kit, a runtime-editable privilege model with ~28 named
privilege sets, indexed field-level change history, and an API contract ready for a future mobile app.
The legacy FileMaker system runs in parallel until parity is signed off, then is retired.

**The single most important design constraints:** the system must be **fast on large data from any
location**, and **an administrator must be able to control every module, action, menu and field per
role from the admin panel**. Both are architectural, enforced and tested, not UI features.

## 2. Repository assessment

The repository was inspected before the re-baseline. Two milestones are already delivered.

| Check | Result |
|---|---|
| Application source code | Present — MS-0 walking skeleton, MS-1 identity/RBAC/audit/settings |
| Backend | Spring Boot 3.5, Java 21, Gradle Kotlin DSL; modules `platform`, `identity`, `audit` |
| Migrations | Flyway `V1`–`V12` |
| Frontend | Vite + React + TypeScript; login, dashboard shell, admin users/roles |
| Tests | 26 security + 12 unit/architecture green at last run |
| Planning documents | Complete set (this `docs/` tree) |
| Legacy system | FileMaker Pro 12, described in [legacy/LEGACY_SYSTEM_ANALYSIS.md](./legacy/LEGACY_SYSTEM_ANALYSIS.md) |
| Git | Baseline commit created on `docs/rebaseline` before documentation changes |

**Conclusion:** not greenfield. The delivered foundation is reused, never rebuilt. The legacy system is
the functional baseline, tracked in [engineering/PARITY_MATRIX.md](./engineering/PARITY_MATRIX.md).

## 3. Locked decisions

Confirmed with the project owner; full rationale in the ADR records.

| Area | Decision |
|---|---|
| Frontend | React 18 SPA, Vite, TypeScript, Tailwind, shadcn/ui, TanStack Query/Table, Recharts (ADR-003) |
| Backend | Spring Boot 3.5, Java 21, Gradle Kotlin DSL, modular monolith with enforced boundaries (ADR-001, ADR-004) |
| Database | PostgreSQL 16, Flyway forward-only migrations (ADR-005) |
| Authentication (web) | Server-side sessions via Spring Session JDBC, HttpOnly SameSite cookie + CSRF header (ADR-002) |
| Authentication (mobile) | Contract prepared now (bearer-ready, versioned, idempotent); token issuance deferred (ADR-041) |
| Authorization | Runtime-editable privilege sets: module x action matrix plus menu visibility, ~28 seeded sets (ADR-042, ADR-043) |
| Modules | Metadata-driven module kit; generated CRUD, custom services for real business rules (ADR-039) |
| Change history | Append-only audit events plus field-level indexed `change_log` (ADR-040) |
| Hosting | Single VPS, Docker Compose, Caddy for TLS and static hosting (ADR-006) |
| Files | Object storage behind an interface; proxied and audited downloads (ADR-031) |
| Money | GBP only, `NUMERIC(12,2)`/`BigDecimal`; VAT by stock scheme (ADR-030, VAT model) |
| Scale | ~286,000 legacy vehicle records; 5–30 internal users, single site; designed for growth |
| Delivery | 16 weeks, core slice per module, browser demo and test guide at each milestone (ADR-044) |
| Email | SMTP provider; Mailpit locally |

### 3.1 Decisions that changed during design review

The initial brief implied several patterns that the design review rejected. Recording them prevents re-litigating:

| Tempting pattern | Rejected because |
|---|---|
| Separate `vehicle_images` and `vehicle_documents` blob tables | Two upload pipelines, two permission checks, two audit paths that diverge (ADR-016, ADR-023) |
| `purchase_price` column on `vehicles` | A second source of truth that disagrees with the invoice (ADR-018) |
| `UNIQUE(vehicle_id)` on `sales` | Permanently blocks resale after a cancelled sale; replaced by a partial unique index on live sales (ADR-024) |
| Client calls "transition to SOLD" then "create sale" | Two calls permit a sold vehicle with no sale, or two sales; one command owns both (ADR-024) |
| Materialised dashboard views | Staleness, refresh scheduling and lock risk for queries that are already fast at this scale (ADR-011) |
| `inventory.delete` | Archive preserves audit and financial integrity (ADR-013) |
| **Copying the 209-field vehicle record into one new table** | Repeats the legacy defect; the mapping splits it into normalised entities (LEGACY_TO_NEW_MAPPING) |
| **A fixed, code-only permission list** | The client requires runtime control of every action and menu per role; superseded by ADR-042 |
| **Building each module by hand, one at a time** | Impossible for 1–2 developers in 16 weeks; replaced by a metadata-driven module kit (ADR-039) |
| **Assuming hosting fixes the legacy slowness** | It is protocol-bound, not hardware-bound; fixed by server-side paging and indexed queries |

## 4. Document map

Read in this order. Each document owns specific canonical artefacts and must not contradict another.

| # | Document | Owns | Read when |
|---|---|---|---|
| 1 | [PROJECT_PLAN.md](./PROJECT_PLAN.md) | Scope, decisions summary, delivery model | Starting |
| 2 | [legacy/LEGACY_SYSTEM_ANALYSIS.md](./legacy/LEGACY_SYSTEM_ANALYSIS.md) | Legacy platform facts, defects, integrations | Understanding what we replace |
| 3 | [product/PRODUCT_REQUIREMENTS.md](./product/PRODUCT_REQUIREMENTS.md) | `FR-*`, `NFR-*`, business rules, glossary | Deciding *what* to build |
| 4 | [product/VAT_AND_MARGIN_MODEL.md](./product/VAT_AND_MARGIN_MODEL.md) | `VAT-*` rules, schemes, profit formulas | Any money or margin work |
| 5 | [product/USER_STORIES.md](./product/USER_STORIES.md) | `US-*`, `AC-US-*` | Writing tests or a ticket |
| 6 | [product/WORKFLOWS.md](./product/WORKFLOWS.md) | Vehicle statuses, `TR-*` matrix, workflows | Any status or lifecycle work |
| 7 | [architecture/SECURITY_DESIGN.md](./architecture/SECURITY_DESIGN.md) | Privilege sets, capability catalog, threats | Any endpoint, field or role |
| 8 | [architecture/ERD.md](./architecture/ERD.md) | Tables, columns, constraints, indexes, migrations | Any schema or query work |
| 9 | [architecture/SYSTEM_ARCHITECTURE.md](./architecture/SYSTEM_ARCHITECTURE.md) | Modules, module kit, deployment, conventions | Any structural work |
| 10 | [architecture/API_SPECIFICATION.md](./architecture/API_SPECIFICATION.md) | `EP-*` endpoints, DTOs, error codes | Any API or client work |
| 11 | [architecture/UI_UX_SPECIFICATION.md](./architecture/UI_UX_SPECIFICATION.md) | `ROUTE-*` routes, tokens, components, page specs | Any frontend work |
| 12 | [engineering/TESTING_STRATEGY.md](./engineering/TESTING_STRATEGY.md) | `TST-*`, quality gates, authorization matrix suite | Writing tests |
| 13 | [engineering/CICD_STRATEGY.md](./engineering/CICD_STRATEGY.md) | Pipeline, branches, environments, deploy, rollback | Changing delivery |
| 14 | [engineering/IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md) | `MS-R*` milestones, sprint content, demo gates | Planning work |
| 15 | [engineering/PARITY_MATRIX.md](./engineering/PARITY_MATRIX.md) | `PAR-*` legacy-to-new coverage | Checking nothing was left undone |
| 16 | [engineering/DECISIONS.md](./engineering/DECISIONS.md) | `ADR-*`, `OD-*` | Understanding *why*, or changing a decision |
| 17 | [engineering/RISK_REGISTER.md](./engineering/RISK_REGISTER.md) | `RISK-*`, `ASM-*` | Assessing impact |
| 18 | [engineering/SESSION_JOURNAL.md](./engineering/SESSION_JOURNAL.md) | Session index | Continuing from a previous session |
| 19 | [CHANGELOG.md](./CHANGELOG.md) | Documentation changes | Catching up |
| 20 | [README.md](./README.md) | Index and conventions | Navigating the set |
| 21 | [../AGENTS.md](../AGENTS.md) | Operating rules for contributors and agents | Before writing code |

## 5. Delivery model

Sixteen weeks, one to two developers, every module delivered as a **core slice** and demonstrated in a
browser at each milestone. The model is chosen because a conventional module-by-module build does not
fit the time available.

1. **Re-baseline and migration harness (MS-R0).** Prove we can extract and reconcile the legacy data
   before building anything that depends on it.
2. **Module kit, change history and authorization core (MS-R1).** The single most important
   milestone: everything after it is generated or thin.
3. **Stock and pricing parity (MS-R2).** Vehicles, costs, VAT, MOT, inspection, documents.
4. **Deals and commercial parity (MS-R3).** Customers, part-exchange, finance, commissions, sales.
5. **CRM and leads (MS-R4).** Interactions, tasks, pipeline, AI-assisted qualification.
6. **Workshop, logistics and AI search (MS-R5).** Job cards, parts, documents, semantic search.
7. **Integrations and finance admin (MS-R6).** Adapters, listings, SMS, cashflow.
8. **HR and hardening (MS-R7).** Employees, rota, holidays and absence; then parallel run and cutover.

Each milestone ends with a runnable browser demo and a written test guide (see the roadmap). Payroll,
full HR depth, the mobile app itself and non-priority integration adapters are explicitly post-cutover.

Full detail: [IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md).

## 6. Milestones at a glance

| MS | Weeks | Theme | Exit signal |
|---|---|---|---|
| MS-R0 | 1–2 | Re-baseline and migration harness | 100% of legacy rows extracted, zero unexplained deltas |
| MS-R1 | 3–4 | Module kit, change history, authorization core | A generated module screen with instant change history; all 28 privilege sets enforced |
| MS-R2 | 5–6 | Stock and pricing parity | Margin correct for Margin and Standard schemes |
| MS-R3 | 7–8 | Deal and commercial parity | A full multi-scenario deal end-to-end; commissions reconcile |
| MS-R4 | 9–10 | CRM and lead generation | Lead-to-sale funnel works; AI suggestions are explainable |
| MS-R5 | 11–12 | Workshop, logistics and AI search | Find a document by description; job card priced into landed cost |
| MS-R6 | 13 | Integrations and finance admin | Listing publish and identity check proven |
| MS-R7 | 14–16 | HR and hardening | Rota, holiday and absence end-to-end; parity signed off; rollback drilled |

Delivered foundations **MS-0** (walking skeleton) and **MS-1** (identity/RBAC/audit/settings) are
reused, not rebuilt.

## 7. Starting point and the critical milestone

The walking skeleton (**MS-0**) and identity/RBAC/audit/settings (**MS-1**) are **already delivered
and green**. They are the foundation, not the work ahead. The programme starts at **MS-R0**, whose
first job is to prove the legacy data can be extracted and reconciled.

The critical milestone is **MS-R1 — module kit, change history and authorization core**. Everything
after it is generated or thin. It must deliver:

1. **Metadata-driven module kit** — an entity descriptor produces list, detail, create/edit, filters,
   pagination and validation, so a module screen costs hours, not weeks.
2. **Runtime-editable privilege model** — the ~28 named privilege sets, a module × action matrix and
   menu visibility, all editable from the admin panel; enforced identically by the API and the UI.
3. **Field-level change history** — an indexed `change_log`, per-record history and a cross-record
   Change Explorer that stays fast at hundreds of thousands of rows.
4. **Mobile-ready API contract** — resource-oriented, cursor-paginated, idempotent, versioned and
   field-gated server-side, so a native client is a later addition rather than a redesign.
5. **A browser demo and a written test guide** for the milestone.

Do not start MS-R2 until MS-R1's authorization matrix suite is green for all 28 privilege sets.

## 8. Unresolved decisions

Business decisions are recorded with owners and interim positions in
[DECISIONS.md §5](./engineering/DECISIONS.md#5-open-decisions). Those that can block delivery:

| ID | Decision | Blocks |
|---|---|---|
| OD-PRIV-1 | The real per-set grants behind the 28 privilege sets | MS-R1 |
| OD-VAT-1 | Margin-scheme invoice presentation | MS-R3 |
| OD-VAT-2 | VAT rate and reclaim confirmation | MS-R2 |
| OD-MIG-1 | FileMaker extraction method and cutover window | MS-R0 |
| OD-009 | Hosting, domain and SMTP provisioning | Staging |
| OD-INT-1 | Which provider accounts are active and their limits | MS-R6 |
| OD-AI-1 | AI provider, residency and data-protection assessment | MS-R4/R5 |
| OD-PAY-1 | Payroll compliance scope (deferred) | Post-cutover |

## 9. Top risks

Six register entries justify executive attention: legacy data extraction (RISK-R2), the delivery
scale against one to two developers (RISK-R1), "core slice" scope drift (RISK-R3), large-data
performance being unproven (RISK-R11), runtime-editable grants weakening security (RISK-R10), and
document exposure or cost leakage carried from the original register (RISK-001, RISK-002). Detail and
mitigation: [RISK_REGISTER.md](./engineering/RISK_REGISTER.md).

## 10. Success definition

The programme succeeds when:

1. Staff do their daily work in the new system with no parallel spreadsheet and no FileMaker window.
2. Every capability in [PARITY_MATRIX.md](./engineering/PARITY_MATRIX.md) is green or explicitly
   deferred by agreement.
3. A restricted privilege set cannot see a hidden module in the menu **and** is refused by the API,
   proven by a generated authorization matrix test.
4. Any administrator can change a role's access to any module, action or menu from the admin panel,
   and the change takes effect without a deploy.
5. Any field change is visible with actor, timestamp and before/after values, and searchable across
   records, within the latency budget.
6. List, search and history meet the NFR budgets at large data volume, from a remote browser.
7. The legacy FileMaker system is retired only after a parallel run and a signed parity acceptance.
8. A restore from backup has been demonstrated, not assumed.
