# Cargem Platform — Documentation Index

> **Owner:** Technical Lead
> **Status:** Re-baselined 2026-12-02 (replatform) — see [CHANGELOG.md](./CHANGELOG.md)
> **Last updated:** 2026-12-02

This is the entry point for the planning set. Read [PROJECT_PLAN.md](./PROJECT_PLAN.md) first, then the document that owns whatever you are changing.

## 1. Documents

| Document | Purpose | Owns (canonical) | Audience |
|---|---|---|---|
| [PROJECT_PLAN.md](./PROJECT_PLAN.md) | Scope, decisions, delivery model | scope map | Everyone |
| [legacy/LEGACY_SYSTEM_ANALYSIS.md](./legacy/LEGACY_SYSTEM_ANALYSIS.md) | The FileMaker system we replace | legacy facts, defects, integrations | Product, engineers |
| [product/PRODUCT_REQUIREMENTS.md](./product/PRODUCT_REQUIREMENTS.md) | What the product must do | `FR-*`, `NFR-*`, business rules, glossary | Product, QA, all engineers |
| [product/VAT_AND_MARGIN_MODEL.md](./product/VAT_AND_MARGIN_MODEL.md) | Margin vs Standard schemes and profit | `VAT-*`, profit formulas | Product, Finance, engineers |
| [product/USER_STORIES.md](./product/USER_STORIES.md) | Stories and acceptance criteria | `US-*`, `AC-US-*` | Product, QA, engineers |
| [product/WORKFLOWS.md](./product/WORKFLOWS.md) | Lifecycle, transitions, business workflows | status enum, `TR-*` matrix | Engineers, Product |
| [product/END_TO_END_FLOW.md](./product/END_TO_END_FLOW.md) | The whole vehicle journey on one page | stages, site movement, coverage | Client, everyone |
| [product/modules/](./product/modules) | Module specifications (`M-DUE_IN`, `M-NEW_IN`, `M-LOGISTICS`, `M-BOOKING`, `M-CRM`, `M-CRM-ACTIVITIES`, `M-CRM-CONFIG`, `M-LEAD-LIFECYCLE`, `M-INTEGRATION`, `M-PAYMENT`, `M-DOCUMENTS`, `M-SETTINGS`, `M-JOBS`, `M-MOBILE`, `M-METRICS`) | `*-R-*` rules, module `OD-*` | Product, engineers |
| [product/crm-reservation/](./product/crm-reservation) | CRM, inventory and reservation package: BRD, FSD, TSD, database, workflows, UI, tests, roadmap, decisions | `BR-*`, `FR-RSV-*`, `DB-*`, `API-*`, `TC-*`, `BD-*` | Product, Backend, QA, client |
| [architecture/MULTI_TENANCY.md](./architecture/MULTI_TENANCY.md) | Tenants, isolation, RLS, support access | tenancy model, ADR-045/051 | Backend, Security |
| [architecture/SITES_AND_OPERATIONS.md](./architecture/SITES_AND_OPERATIONS.md) | Sites, location areas, transfers | site model, ADR-046/050 | All engineers |
| [architecture/MODULE_CONFIGURATION.md](./architecture/MODULE_CONFIGURATION.md) | Module catalogue and entitlements | resolution rule, ADR-047 | Product, Backend |
| [architecture/LEGAL_ENTITY_AND_FINANCE.md](./architecture/LEGAL_ENTITY_AND_FINANCE.md) | Legal entities and financial ownership | entity model, ADR-049 | Finance, Backend |
| [architecture/SYSTEM_ARCHITECTURE.md](./architecture/SYSTEM_ARCHITECTURE.md) | Modules, module kit, boundaries, deployment | module map, topology | Engineers, DevOps |
| [architecture/ERD.md](./architecture/ERD.md) | Data model | tables, columns, constraints, indexes, migrations | Backend, DB |
| [architecture/API_SPECIFICATION.md](./architecture/API_SPECIFICATION.md) | REST contract | `EP-*`, DTOs, error codes | Backend, Frontend, QA |
| [architecture/SECURITY_DESIGN.md](./architecture/SECURITY_DESIGN.md) | Privilege sets, capability catalog, threats | privilege sets, grants, gating | All engineers, Security |
| [architecture/UI_UX_SPECIFICATION.md](./architecture/UI_UX_SPECIFICATION.md) | Design system, routes, pages | `ROUTE-*`, tokens, components | Frontend, Design |
| [architecture/DESIGN_REFERENCE.md](./architecture/DESIGN_REFERENCE.md) | **Client-supplied visual style guide — mandatory** | palette, typography, components | Frontend, Design |
| [architecture/DESIGN_CONFLICTS.md](./architecture/DESIGN_CONFLICTS.md) | Where the three design sources disagree, and the decision required | conflicts, options, recommendation | Client, Design |
| [architecture/UI_UX_COMPLIANCE_CHECKLIST.md](./architecture/UI_UX_COMPLIANCE_CHECKLIST.md) | Every design rule mapped to the screens that must obey it | rules, screen matrix, blocked items | Frontend, QA |
| [engineering/TESTING_STRATEGY.md](./engineering/TESTING_STRATEGY.md) | Test levels and gates | `TST-*`, authorization matrix | QA, engineers |
| [engineering/M365_MAILBOX_SETUP.md](./engineering/M365_MAILBOX_SETUP.md) | Microsoft 365 lead mailbox: settings, restricting the app to one mailbox, operation, troubleshooting | `ADR-102`, `EP-MAIL-005/006` | Admin, engineers |
| [engineering/CICD_STRATEGY.md](./engineering/CICD_STRATEGY.md) | Pipeline, environments, deploy, rollback | pipeline, environments | DevOps, engineers |
| [engineering/IMPLEMENTATION_ROADMAP.md](./engineering/IMPLEMENTATION_ROADMAP.md) | Delivery sequence and demo gates | `MS-R*` | Product, engineers |
| [engineering/DEVELOPMENT_READINESS.md](./engineering/DEVELOPMENT_READINESS.md) | What is ready to build, per area, and what blocks it | readiness, gaps, four open questions | Client, engineering |
| [engineering/PARITY_MATRIX.md](./engineering/PARITY_MATRIX.md) | Legacy-to-new coverage | `PAR-*` | Product, QA |
| [engineering/DECISIONS.md](./engineering/DECISIONS.md) | Why things are the way they are | `ADR-*`, `OD-*` | Everyone |
| [engineering/RISK_REGISTER.md](./engineering/RISK_REGISTER.md) | Risks and mitigations | `RISK-*`, `ASM-*` | Product, Technical Lead |
| [engineering/SESSION_JOURNAL.md](./engineering/SESSION_JOURNAL.md) | Index of working sessions | session records | Everyone |
| [CHANGELOG.md](./CHANGELOG.md) | Documentation change log | doc history | Everyone |
| [engineering/MVP_ACCEPTANCE_CHECKLIST.md](./engineering/MVP_ACCEPTANCE_CHECKLIST.md) | Release gate | go/no-go items | Product, QA, Director |
| [product/STAKEHOLDER_REQUIREMENTS_2026-12-09.md](./product/STAKEHOLDER_REQUIREMENTS_2026-12-09.md) | Stakeholder meeting notes, reconciled | `SR-*` | Product, client |
| [engineering/REQUIREMENTS_RECONCILIATION_2026-12-09.md](./engineering/REQUIREMENTS_RECONCILIATION_2026-12-09.md) | Every stakeholder requirement traced and classified | classification 1–7 | Product, engineering |
| [engineering/CLARIFICATION_REGISTER.md](./engineering/CLARIFICATION_REGISTER.md) | Questions that cannot be answered from the documents | `Q-*` | Client, accountant, Product |
| [engineering/DOCUMENTATION_DEFECTS.md](./engineering/DOCUMENTATION_DEFECTS.md) | Where documents contradict themselves or the code | `DD-*` | Technical Lead |
| [engineering/PRODUCTION_READINESS_ASSESSMENT.md](./engineering/PRODUCTION_READINESS_ASSESSMENT.md) | What is ready, what blocks go-live | readiness, blockers | Director, Product, engineering |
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

- **IDs are permanent.** `FR-`, `NFR-`, `US-`, `AC-US-`, `TR-`, `EP-`, `ROUTE-`, `TST-`, `ADR-`, `RISK-`, `OD-`, `ASM-`, `AT-`, `MS-R`, `PAR-`, `VAT-`. Never renumber; retire with a reference instead.
- **One definition site per ID.** Every other mention is a bare reference.
- **Canonical ownership.** A fact lives in one document (for example, the privilege sets in SECURITY_DESIGN, or the VAT formulas in VAT_AND_MARGIN_MODEL). If another document states it differently, the owner wins and the other is a defect.
- **Money** is GBP, two decimals, serialised as a string.
- **Dates** are ISO-8601; storage UTC, display Europe/London.
- **Statuses and permissions** are written as code in backticks: `PUBLISHED`, `sales.approve`.
- **English (en-GB)** spelling throughout.
- **Mermaid** diagrams use only `graph`, `flowchart`, `sequenceDiagram`, `erDiagram`, `stateDiagram-v2` or `C4Context`/`C4Container`.

## 5. Verification

`node scripts/doc-lint.mjs` checks that every required document exists, that every ID resolves, that each role's grant count matches its list, that permission codes are known and used, that statuses agree across documents, that every FR has a story, every story has criteria, every criterion has a test, and that Mermaid blocks use a supported type.

Run it before committing any documentation change. CI runs it on every pull request.

## 6. Status of this set

| Area | State |
|---|---|
| Product scope and requirements | Re-baselined for replatform |
| Legacy analysis and parity matrix | Established 2026-12-02 |
| VAT and margin model | Agreed; invoice presentation open (OD-VAT-1) |
| Privilege model | Runtime-editable design approved; implementation at MS-R1 |
| Lifecycle and workflows | Vehicle lifecycle frozen; deal/CRM/HR flows to add per milestone |
| Data model | Legacy-mapped; HR/payroll and new modules to add |
| API contract | Delivered part unchanged; new groups per milestone |
| UI specification | Delivered part unchanged; new routes per milestone |
| Testing, CI/CD, roadmap | Re-planned to 16 weeks with demo gates |
| Open business decisions | See [DECISIONS §5](./engineering/DECISIONS.md#5-open-decisions) |
| Application code | MS-0 and MS-1 delivered; resumes at MS-R0 |
