# Cargem Platform — Documentation Index

> **Owner:** Technical Lead
> **Status:** Approved for build
> **Last updated:** 2026-11-30

This is the entry point for the planning set. Read [PROJECT_PLAN.md](./PROJECT_PLAN.md) first, then the document that owns whatever you are changing.

## 1. Documents

| Document | Purpose | Owns (canonical) | Audience |
|---|---|---|---|
| [PROJECT_PLAN.md](./PROJECT_PLAN.md) | Scope, decisions, development order, first milestone | scope map | Everyone |
| [product/PRODUCT_REQUIREMENTS.md](./product/PRODUCT_REQUIREMENTS.md) | What the product must do | `FR-*`, `NFR-*`, business rules, glossary | Product, QA, all engineers |
| [product/USER_STORIES.md](./product/USER_STORIES.md) | Stories and acceptance criteria | `US-*`, `AC-US-*` | Product, QA, engineers |
| [product/WORKFLOWS.md](./product/WORKFLOWS.md) | Lifecycle, transitions, business workflows | status enum, `TR-*` matrix | Engineers, Product |
| [architecture/SYSTEM_ARCHITECTURE.md](./architecture/SYSTEM_ARCHITECTURE.md) | Modules, boundaries, deployment, conventions | module map, topology | Engineers, DevOps |
| [architecture/ERD.md](./architecture/ERD.md) | Data model | tables, columns, constraints, indexes, migrations | Backend, DB |
| [architecture/API_SPECIFICATION.md](./architecture/API_SPECIFICATION.md) | REST contract | `EP-*`, DTOs, error codes | Backend, Frontend, QA |
| [architecture/SECURITY_DESIGN.md](./architecture/SECURITY_DESIGN.md) | Authentication, RBAC, threats, retention | permission catalog, role grants | All engineers, Security |
| [architecture/UI_UX_SPECIFICATION.md](./architecture/UI_UX_SPECIFICATION.md) | Design system, routes, pages | `ROUTE-*`, tokens, components | Frontend, Design |
| [engineering/TESTING_STRATEGY.md](./engineering/TESTING_STRATEGY.md) | Test levels and gates | `TST-*` | QA, engineers |
| [engineering/CICD_STRATEGY.md](./engineering/CICD_STRATEGY.md) | Pipeline, environments, deploy, rollback | pipeline, environments | DevOps, engineers |
| [engineering/IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md) | Delivery sequence | `MS-*` | Product, engineers |
| [engineering/DECISIONS.md](./engineering/DECISIONS.md) | Why things are the way they are | `ADR-*`, `OD-*` | Everyone |
| [engineering/RISK_REGISTER.md](./engineering/RISK_REGISTER.md) | Risks and mitigations | `RISK-*`, `ASM-*` | Product, Technical Lead |
| [engineering/MVP_ACCEPTANCE_CHECKLIST.md](./engineering/MVP_ACCEPTANCE_CHECKLIST.md) | Release gate | go/no-go items | Product, QA, Director |
| [TRACEABILITY_MATRIX.md](./TRACEABILITY_MATRIX.md) | Requirement-to-test mapping | coverage links | QA, engineers |
| [../AGENTS.md](../AGENTS.md) | Operating rules for anyone (or any agent) writing code | conventions | All contributors |

## 2. Reading order

**New engineer or agent, first day:** PROJECT_PLAN → AGENTS.md → SYSTEM_ARCHITECTURE → ERD → API_SPECIFICATION → UI_UX_SPECIFICATION.

**Building a feature:** the FR in PRODUCT_REQUIREMENTS → the story and criteria in USER_STORIES → the transition in WORKFLOWS if it changes status → the permission in SECURITY_DESIGN → the table in ERD → the endpoint in API_SPECIFICATION → the page in UI_UX_SPECIFICATION → the tests in TESTING_STRATEGY.

**Reviewing a change:** DECISIONS for intent, then the owning document for the specific artefact.

## 3. Where do I add X?

| I need to… | Change this first | Then update |
|---|---|---|
| Add a functional requirement | PRODUCT_REQUIREMENTS (`FR-`) | USER_STORIES, TRACEABILITY_MATRIX, ROADMAP |
| Add a permission | SECURITY_DESIGN §4.2 and §4.3 | ERD seed migration, API, UI permission map, permission-matrix tests |
| Add a role | SECURITY_DESIGN §4.3 | ERD seed, UI, tests |
| Add or change a vehicle status | WORKFLOWS §2 and §4 | ERD enum + check, API enum, UI badges/filters, lifecycle tests |
| Add a table or column | ERD | Flyway migration, API DTOs, views, tests |
| Add an endpoint | API_SPECIFICATION (`EP-`) | SECURITY_DESIGN permission, UI page map, tests, generated client |
| Add a screen | UI_UX_SPECIFICATION (`ROUTE-`) | API endpoint, permission, Playwright spec |
| Record a technical decision | DECISIONS (`ADR-`) | The affected design document |
| Record a risk | RISK_REGISTER (`RISK-`) | Mitigation owner and milestone |
| Change the delivery sequence | IMPLEMENTATION_ROADMAP (`MS-`) | PROJECT_PLAN |

## 4. Conventions across documents

- **IDs are permanent.** `FR-`, `NFR-`, `US-`, `AC-US-`, `TR-`, `EP-`, `ROUTE-`, `TST-`, `ADR-`, `RISK-`, `OD-`, `ASM-`, `MS-`. Never renumber; retire with a reference instead.
- **One definition site per ID.** Every other mention is a bare reference.
- **Canonical ownership.** A fact lives in one document (for example, the permission catalog in SECURITY_DESIGN). If another document states it differently, the owner wins and the other is a defect.
- **Money** is GBP, two decimals, serialised as a string.
- **Dates** are ISO-8601; storage UTC, display Europe/London.
- **Statuses and permissions** are written as code in backticks: `PUBLISHED`, `inventory.view_cost`.
- **English (en-GB)** spelling throughout.
- **Mermaid** diagrams use only `graph`, `flowchart`, `sequenceDiagram`, `erDiagram`, `stateDiagram-v2` or `C4Context`/`C4Container`.

## 5. Verification

`node scripts/doc-lint.mjs` checks that every required document exists, that every ID resolves, that each role's grant count matches its list, that permission codes are known and used, that statuses agree across documents, that every FR has a story, every story has criteria, every criterion has a test, and that Mermaid blocks use a supported type.

Run it before committing any documentation change. CI runs it on every pull request.

## 6. Status of this set

| Area | State |
|---|---|
| Product scope and requirements | Approved for build |
| User stories and acceptance criteria | Approved for build |
| Lifecycle and workflows | Approved for build — frozen before MS-2 |
| Security and permissions | Approved for build — frozen before MS-2 |
| Data model | Approved for build |
| API contract | Approved for build |
| UI specification | Approved for build |
| Testing, CI/CD, roadmap | Approved for build |
| Open business decisions | 11 recorded, 4 blocking (see DECISIONS §5) |
| Application code | **Not started** — this phase is planning only |
