# Cargem Platform — Project Plan

> **Owner:** Technical Lead
> **Canonical artefacts:** scope map, document index, locked decisions summary, first milestone
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Audience:** Cargem director, delivery team, any engineer or AI agent starting work

---

## 1. Executive summary

Cargem has no inventory system today: stock, costs and sales live in spreadsheets and messaging threads. This project delivers a single internal web application that records the full life of every vehicle — from identification and purchase approval, through inspection and preparation, to publication, reservation, sale and delivery — with role-based access to cost and margin data and an audit trail for every sensitive action.

**What the MVP is:** a secure, fast, pleasant inventory system for 5–30 staff managing 1,000–10,000 vehicles at one site, in GBP, with controlled lifecycle states, trustworthy landed cost and margin, permission-gated financial data, document storage with access control, eight reports with CSV/XLSX export, and a complete audit trail.

**What it deliberately is not:** a CRM, a public marketplace, an invoicing or VAT engine (OD-002), an HR system, an AI product, or a WhatsApp/Auto Trader integration. Those are recorded as non-goals with integration boundaries defined, so they can be added without redesign.

**The single most important design constraint:** a vehicle must never be sold twice, and cost/margin data must never reach an unauthorised role. Both are enforced in the database and the API, not by the interface, and both have dedicated concurrency and permission tests.

## 2. Repository assessment

The repository was inspected before any decisions were made.

| Check | Result |
|---|---|
| Application source code | None |
| `AGENTS.md` (root or nested) | None — created in this phase |
| `.agents/skills/` | None |
| Build files, Docker, CI workflows | None |
| Database migrations | None |
| Git repository | Not initialised |
| Pre-existing documentation | None |
| Existing decisions to preserve | None |

**Conclusion:** greenfield. Every architectural decision in this plan is a first decision, recorded as an ADR in [DECISIONS.md](./engineering/DECISIONS.md). There is no legacy code, no migration constraint and no existing convention to respect — which means the documentation itself *is* the project's convention, and `AGENTS.md` is a first-class deliverable rather than an afterthought.

## 3. Locked decisions

Confirmed with the project owner; full rationale in the ADR records.

| Area | Decision |
|---|---|
| Frontend | React 18 SPA, Vite, TypeScript, Tailwind, shadcn/ui, TanStack Query/Table, Recharts (ADR-003) |
| Backend | Spring Boot 3.5, Java 21, Gradle Kotlin DSL, modular monolith with enforced boundaries (ADR-001, ADR-004) |
| Database | PostgreSQL 16, Flyway forward-only migrations (ADR-005) |
| Authentication | Server-side sessions via Spring Session JDBC, HttpOnly SameSite cookie + CSRF header (ADR-002) |
| Authorization | RBAC with 31 code-managed permissions, endpoint enforcement + field gating, no row-level scoping (ADR-010, ADR-014) |
| Hosting | Single VPS, Docker Compose, Caddy for TLS and static hosting (ADR-006) |
| Files | Local volume outside the web root, streamed only through permission-checked endpoints (ADR-007) |
| Money | GBP only, `NUMERIC(12,2)`/`BigDecimal`, VAT recorded as metadata only (ADR-008) |
| Scale | 1,000–10,000 vehicles, 5–30 internal users, single site |
| Email | SMTP provider; Mailpit locally |

### 3.1 Decisions that changed during design review

The initial brief implied several patterns that the design review rejected. Recording them prevents re-litigating:

| Tempting pattern | Rejected because |
|---|---|
| Separate `vehicle_images` and `vehicle_documents` blob tables | Two upload pipelines, two permission checks, two audit paths that diverge (ADR-016, ADR-023) |
| `purchase_price` column on `vehicles` | A second source of truth that disagrees with the invoice (ADR-018) |
| `UNIQUE(vehicle_id)` on `sales` | Permanently blocks resale after a cancelled sale; replaced by a partial unique index on live sales (ADR-024) |
| Client calls "transition to SOLD" then "create sale" | Two calls permit a sold vehicle with no sale, or two sales; one command owns both (ADR-024) |
| `data_scope` ALL/SELLABLE/OWN on roles | Ambiguous for multi-role users, no owner column on purchases or sales, no business need at one site (ADR-010) |
| Materialised dashboard views | Staleness, refresh scheduling and lock risk for queries that are already fast at this scale (ADR-011) |
| Transactional outbox and message broker | Nothing consumes events in MVP (ADR-012) |
| `permissions.manage` and runtime permission creation | Silent privilege escalation (ADR-014) |
| `inventory.delete` | Archive preserves audit and financial integrity (ADR-013) |

## 4. Document map

Read in this order. Each document owns specific canonical artefacts and must not contradict another.

| # | Document | Owns | Read when |
|---|---|---|---|
| 1 | [PROJECT_PLAN.md](./PROJECT_PLAN.md) | Scope, decisions summary, first milestone | Starting |
| 2 | [product/PRODUCT_REQUIREMENTS.md](./product/PRODUCT_REQUIREMENTS.md) | `FR-*`, `NFR-*`, business rules, glossary | Deciding *what* to build |
| 3 | [product/USER_STORIES.md](./product/USER_STORIES.md) | `US-*`, `AC-US-*` | Writing tests or a ticket |
| 4 | [product/WORKFLOWS.md](./product/WORKFLOWS.md) | Vehicle statuses, `TR-*` transition matrix, workflows | Any status or lifecycle work |
| 5 | [architecture/SECURITY_DESIGN.md](./architecture/SECURITY_DESIGN.md) | Permission catalog, role grants, threats, retention | Any endpoint, field or role |
| 6 | [architecture/ERD.md](./architecture/ERD.md) | Tables, columns, constraints, indexes, migrations | Any schema or query work |
| 7 | [architecture/SYSTEM_ARCHITECTURE.md](./architecture/SYSTEM_ARCHITECTURE.md) | Module map, boundaries, deployment, conventions | Any structural work |
| 8 | [architecture/API_SPECIFICATION.md](./architecture/API_SPECIFICATION.md) | `EP-*` endpoints, DTOs, error codes | Any API or client work |
| 9 | [architecture/UI_UX_SPECIFICATION.md](./architecture/UI_UX_SPECIFICATION.md) | `ROUTE-*` routes, tokens, components, page specs | Any frontend work |
| 10 | [engineering/TESTING_STRATEGY.md](./engineering/TESTING_STRATEGY.md) | `TST-*`, quality gates | Writing tests |
| 11 | [engineering/CICD_STRATEGY.md](./engineering/CICD_STRATEGY.md) | Pipeline, branches, environments, deploy, rollback | Changing delivery |
| 12 | [engineering/IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md) | `MS-*` milestones, sprint content | Planning work |
| 13 | [engineering/DECISIONS.md](./engineering/DECISIONS.md) | `ADR-*`, `OD-*` | Understanding *why*, or changing a decision |
| 14 | [engineering/RISK_REGISTER.md](./engineering/RISK_REGISTER.md) | `RISK-*`, `ASM-*` | Assessing impact |
| 15 | [engineering/MVP_ACCEPTANCE_CHECKLIST.md](./engineering/MVP_ACCEPTANCE_CHECKLIST.md) | Go/no-go gates, sign-off | Releasing |
| 16 | [TRACEABILITY_MATRIX.md](./TRACEABILITY_MATRIX.md) | FR → US → AC → TST links | Verifying coverage |
| 17 | [README.md](./README.md) | Index and conventions | Navigating the set |
| 18 | [../AGENTS.md](../AGENTS.md) | Operating rules for contributors and agents | Before writing code |

## 5. Recommended development order

The order below is deliberate; each step removes a class of risk before the next begins.

1. **Walking skeleton (MS-0).** Browser → TLS → reverse proxy → API → session → database → migration → CI → staging. If this works, every later feature is additive. If it does not, nothing else matters.
2. **Identity and RBAC (MS-1).** No business endpoint is written before the permission mechanism exists, so no endpoint needs retrofitting with authorization.
3. **Vehicle record and media (MS-2).** The entity everything else references, plus the file pipeline where the most serious data-exposure risk lives.
4. **Lifecycle (MS-3).** The state machine and its guards, tested exhaustively while the surface area is small.
5. **Money (MS-4).** Suppliers, purchases and the cost ledger, correct before sales snapshot it.
6. **Commercial operations (MS-5).** Reservations and sales, where double-sale and margin integrity are proven under concurrency.
7. **Insight (MS-6).** Dashboard and reports, reading the same views as everything else.
8. **Hardening (MS-7).** Audit UI, settings, notifications, accessibility, penetration baseline, restore drill.
9. **UAT and release (MS-8).** Real staff, real vehicles, signed acceptance.

## 6. Milestones at a glance

| MS | Theme | Exit signal |
|---|---|---|
| MS-0 | Foundation | `docker compose up` serves a logged-in empty dashboard against a migrated database; CI green |
| MS-1 | Identity & access | Permission matrix green; role change revokes access within 30 s |
| MS-2 | Vehicle core | A vehicle with photos and documents is found by partial VRM; direct file paths 404 |
| MS-3 | Lifecycle | Every transition legal and forbidden is tested; publication guard lists all gaps |
| MS-4 | Procurement & pricing | Landed cost equals the ledger and matches the valuation report |
| MS-5 | Commercial | Concurrent sale yields one 201 and one 409; cancelled sale is resellable |
| MS-6 | Insight | KPIs reconcile with reports; CSV injection neutralised |
| MS-7 | Hardening | Audit immutable; ZAP and axe clean; restore drilled |
| MS-8 | Release | Acceptance checklist signed; production live |

Full detail, dependencies and sprint content: [IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md).

## 7. The exact first development milestone

**MS-0 — Foundation and walking skeleton**, followed immediately by **MS-1 — Identity and RBAC**.

MS-0 is complete when a developer can:

```bash
git clone <repo> && cd cargem-platform
cp .env.example .env
docker compose up --build
```

and then, with no further steps, open `http://localhost:8080`, be redirected to `/login`, sign in with the bootstrap administrator from `.env`, and land on an empty dashboard shell whose sidebar comes from `GET /api/v1/me` and whose data comes from a migrated PostgreSQL database. The same commit must be deployable to staging through CI, with `/actuator/health` reporting `UP` and the pipeline green on lint, unit tests, image build and image scan.

Concretely, MS-0 delivers:

1. Repository layout (`backend/`, `frontend/`, `docker/`, `scripts/`, `.github/workflows/`).
2. Spring Boot skeleton with profiles, problem+json error handling, request-id filter, security headers and actuator.
3. Vite + React + TypeScript + Tailwind + shadcn shell with router, API client and session-expiry handling.
4. Docker Compose with PostgreSQL 16, backend, Caddy and Mailpit, with healthchecks and volumes.
5. Flyway `V1`–`V4`: extensions, identity tables, tokens, Spring Session tables.
6. Bootstrap administrator creation at startup from environment.
7. CI pipeline: lint, unit tests, image build, scan, staging deploy.
8. `scripts/doc-lint.mjs` wired into CI so the planning documents stay consistent.

Do not start MS-2 until MS-1's permission matrix is green. Writing inventory endpoints first would mean every one of them needs authorization retrofitted, which is precisely how permission tests end up incomplete.

## 8. Unresolved decisions

Eleven decisions require business input; all are recorded with owners and defaults in [DECISIONS.md §5](./engineering/DECISIONS.md#5-open-decisions). The four that can block delivery:

| ID | Decision | Blocks |
|---|---|---|
| OD-002 | VAT/invoicing boundary confirmation | MS-4 pricing sign-off |
| OD-004 | Publication gate values | MS-3 exit |
| OD-005 | Who approves below-minimum sales | MS-4 |
| OD-009 | Hosting, domain and SMTP provisioning | MS-0 staging |

## 9. Top risks

Five of the twenty register entries justify executive attention: document exposure (RISK-001, critical), cost/margin leakage (RISK-002), double sale (RISK-003), status drift (RISK-004), and the absence of MFA (RISK-006, accepted with compensating controls). Detail and mitigation: [RISK_REGISTER.md](./engineering/RISK_REGISTER.md).

## 10. Success definition

The MVP succeeds when:

1. Staff enter stock in the system without maintaining a parallel spreadsheet.
2. A sales executive cannot see cost, margin or minimum price anywhere, proven by a test that inspects real network payloads.
3. No vehicle can be sold twice, proven by a concurrency test, not by inspection.
4. The director can state capital tied up in stock and realised margin for the month, and reconcile it to the reports.
5. Every sensitive action is attributable to a person and a time, and the audit record cannot be edited by the application.
6. A restore from backup has been demonstrated, not assumed.
