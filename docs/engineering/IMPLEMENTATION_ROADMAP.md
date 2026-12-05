# Cargem Platform — Implementation Roadmap

> **Owner:** Technical Lead
> **Canonical artefacts:** milestone definitions (`MS-R*`), delivery sequence, demo gates, post-cutover backlog
> **Status:** Re-baselined 2026-12-02 for the 16-week replatform programme
> **Last updated:** 2026-12-05
> **Related:** [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX.md](./PARITY_MATRIX.md) · [DECISIONS.md](./DECISIONS.md) · [PROJECT_PLAN.md](../PROJECT_PLAN.md)

---

## 0. Status of the earlier milestones

`MS-0` (walking skeleton) and `MS-1` (identity, RBAC, audit, settings) are **delivered and green** and
are reused, never rebuilt. `MS-2`…`MS-8` are **superseded** by the `MS-R*` series below: they assumed
a greenfield build and a module-by-module cadence that does not fit a 16-week, one-to-two developer
programme. They are not renumbered and never reused.

## 1. Sequencing principles

1. **Prove the data before building on it.** MS-R0 extracts and reconciles the legacy records; nothing
   depends on unmigrated data.
2. **Build the factory before the products.** MS-R1 delivers the module kit, the privilege model and
   the change log; every later module is thin.
3. **Parity before expansion.** The legacy capability is reproduced (MS-R2, MS-R3) before CRM, AI and
   HR are added.
4. **A milestone is demonstrable, not merely merged.** Each ends with a browser demo and a written,
   script-verified test guide (ADR-044).
5. **Depth is backlogged deliberately.** "Core slice" is defined per module; extra depth is not dropped,
   it is scheduled after cutover.

### 1a. Build order is separate from milestone numbering

**Milestone identifiers are permanent and are never renumbered, reused or recycled** (`AGENTS.md` §10,
`ADR-061`). Each `MS-R*` id names a *scope*: `MS-R2` is inventory, `MS-R3` is the deal module, `MS-R4` is
CRM. That meaning holds everywhere it is referenced — the requirement chain, the parity matrix, the
dependency graph in §4.

When the client wishes to change **when** work happens, the answer is a **build order**, not a relabel.
On 2026-12-05 the client asked that the programme start with inventory and then CRM. That is expressed
here, and nowhere else:

| Build position | Milestone | Theme |
|---|---|---|
| 1 | `MS-R2` | Inventory and pricing parity |
| 2 | `MS-R4` | CRM, leads and customer identity |
| 3 | `MS-R3` | Deal and commercial parity |
| 4 | `MS-R5` … | Workshop, logistics, mobile, metrics, then integrations and HR |

`MS-R4` is therefore built before `MS-R3`. This is legal because the dependency order still runs the right
way: CRM needs sellable vehicles (from `MS-R2`), and the deal module needs both. A build order is a
schedule; the identifiers are a contract.

## 2. Milestones

| MS | Build | Weeks | Theme | Core slice | Demo / exit signal |
|---|---|---|---|---|---|
| **MS-R0** | 1 | 1–2 | Re-baseline, migration harness, legacy intake | Baseline commit; `doc-lint` parameterised; legacy extraction and reconciliation harness; `scripts/ingest-legacy.mjs`; persistent dev DB | 100% of legacy rows extracted with zero unexplained deltas; every supplied reference indexed |
| **MS-R1** | 2 | 3-4 | Module kit, change history, authorization core, **tenancy foundation** | Entity descriptors and generated CRUD; `change_log` engine; schema-driven UI; runtime-editable privilege sets and menu tree; mobile-ready contract; **`tenants` + `tenant_id` + RLS on every business table; `sites` and site membership; module catalogue and tenant entitlement; tenant- and site-scoped authorisation; isolation test suite** | A generated module screen with instant per-record and cross-field change search; all 28 privilege sets enforced by a generated matrix test; **tenant A provably cannot reach tenant B on every endpoint** |
| **MS-R2** | **3** | 5–6 | **Inventory and pricing parity** (client-prioritised first) | Vehicles, stock scheme, cost ledger, VAT profit engine, MOT/MPI, documents | Intake, price and sell-view with margin correct for Margin and Standard schemes |
| **MS-R4** | **4** | 7–8 | **CRM, leads and customer identity** (client-prioritised second) | Customer identity and contacts, duplicate detection, lead pipeline and weighted routing, conversations, AI-assisted qualification, reservation and deposit core | Lead-to-sale funnel works; a returning customer is recognised by phone; duplicate profiles prevented |
| **MS-R3** | **5** | 9–10 | Deal and commercial parity | Part-exchange, finance, commissions, warranty/add-ons, sales, declarations, SOR, courtesy car, refunds | A multi-scenario deal end-to-end; commission totals reconcile |
| **MS-R5** | 6 | 11–12 | Workshop, logistics, automatic jobs, **mobile apps**, metrics | Repairs, parts, due-in/transport, key-tag, **automatic job creation** (`M-JOBS`), **driver and workshop apps** (`M-MOBILE`), **admin metrics board** (`M-METRICS`), OCR and hybrid search | A booking creates a driver job; a technician sees parts readiness; the board shows washes, cash and sales |
| **MS-R6** | 7 | 13 | Integrations and finance admin | Gateway and outbox; listings, identity check, SMS, auctions; cashflow and overhead | Listing publish and identity check proven; cashflow matches the ledger |
| **MS-R7** | 8 | 14–16 | HR and hardening | Employees, rota, holidays, absence; performance pass, UAT, cutover rehearsal | Rota, holiday and absence end-to-end; parity signed off; rollback drilled |
| **MS-R8** | Post-cutover | Post-cutover | **Platform administration** | Tenant lifecycle, subscription plans, module catalogue and entitlements, support access grants, platform health | A second dealership can be created, entitled and isolated from Cargem |

**The rows above are sorted by build order, not by identifier** (`ADR-061`). `MS-R2` is built first among the
module milestones, then `MS-R4` (CRM), then `MS-R3` (deal). The identifiers keep the scope they have always
had: **`MS-R3` is the deal module, `MS-R4` is CRM.** §1a states the rule; this table is its schedule.

**Priority change, 2026-12-05, at the client's direction:** the programme **starts with inventory and CRM**.
Inventory was already `MS-R2`. CRM is `MS-R4` and the deal module is `MS-R3`; the change is that CRM is built
*before* the deal module. The reason the client gave is sound — inventory and CRM are the modules that
produce revenue and the two the staff touch most. The dependency order is unaffected: CRM needs sellable
vehicles, and the deal module needs both.

Payroll, full HR depth, non-priority integration adapters and deeper HR reporting remain **post-cutover**.
**Mobile apps are now in scope at MS-R5**, not post-cutover, because the client named drivers and workshop
staff as launch users.

**MS-R1 is the critical milestone.** It now carries tenancy as well as the module kit and authorisation
core, because every later table inherits the tenant scope. Building MS-R2 onward without it and
retrofitting `tenant_id` afterwards is the expensive path — see
[ARCHITECTURE_ALIGNMENT](./ARCHITECTURE_ALIGNMENT.md) §7.

## 3. Demo gate (applies to every milestone)

A milestone is complete only when all of the following are true (ADR-044):

1. `docker compose up` serves the milestone from a clean checkout with seeded demo data.
2. The demo URL and logins for the key privilege sets are provided in chat **and** recorded in
   `docs/demos/MS-R*.md`.
3. A written test guide lists, step by step, what to click and what to expect.
4. The guide's key outcomes are asserted by `scripts/demo-verify.mjs`, so "the demo passes" is
   machine-checked.
5. Every guide includes a role-restriction check, a change-history check and a speed check.
6. Large-data speed is demonstrated at `DEMO_SCALE=large` (`~50,000` vehicles, `~500,000` history rows).

## 4. Milestone dependencies

The graph shows **real dependency**, which is not the build order. CRM (`MS-R4`) is built before the deal
module (`MS-R3`), and the deal module depends on both inventory and CRM. The dependency edges flow
`MS-R2 → MS-R4 → MS-R3`, which is why the build order is legal.

```mermaid
graph TD
    R0[MS-R0 harness] --> R1[MS-R1 kit + authz + history]
    R1 --> R2[MS-R2 stock]
    R2 --> R4[MS-R4 crm + leads]
    R4 --> R3[MS-R3 deals]
    R3 --> R5[MS-R5 workshop + search]
    R5 --> R6[MS-R6 integrations]
    R6 --> R7[MS-R7 hr + hardening]
```

## 5. Work breakdown per milestone

Sections are in identifier order. **The order they are built in is the build column in §2**: `MS-R0`,
`MS-R1`, `MS-R2`, `MS-R4` (CRM), `MS-R3` (deal), `MS-R5`, `MS-R6`, `MS-R7`.

### MS-R0 — Re-baseline and migration harness

| Task | Notes |
|---|---|
| Baseline commit and branch | Done 2026-12-02 on `docs/rebaseline` |
| Parameterise `doc-lint.mjs` | Capability catalog generated from module metadata |
| Legacy extraction | Export rows from the FileMaker solution; hash and count |
| Reconciliation harness | `MI-*` counts per table; zero unexplained deltas |
| `scripts/ingest-legacy.mjs` | Hashed manifest and per-screen ledgers from `.legacy-assets/` |
| Persistent dev database | Compose Postgres; apply V1–V12 |

### MS-R1 — Module kit, change history, authorization core

Backend: `metadata` module and entity descriptors; generic query/CRUD service; `AuthorizationEvaluator`
and `@authz.has`; `change_log` table and `ChangeRecorder`; privilege-set/grant/menu tables; the 28
seeded sets; `/me` matrix and menu tree; generated authorization matrix suite; latency budgets.

Frontend: `SchemaTable`, `SchemaForm`, `SchemaDetail`, `ChangeHistoryPanel`, Change Explorer; install
TanStack Table, RHF + Zod, Tailwind, shadcn/Radix, Recharts, Sonner, Lucide, axe; server-driven menu.

### MS-R2 — Inventory and pricing parity

Vehicles, stock scheme, cost ledger, VAT engine (both schemes), MOT and MPI, documents with object
storage, inventory search. Tests: VAT unit tests against the worked examples, cost-gating tests.

### MS-R3 — Deal and commercial parity

Customers, part-exchange, finance applications, commissions, add-ons, reservations, sales, declarations,
SOR, courtesy car, refunds. Tests: deal lifecycle, commission reconciliation, double-sale concurrency.

### MS-R4 — CRM and lead generation

Contacts, interactions, tasks, appointments, notes, lead pipeline and sources, AI qualification (suggest
only). Tests: permission-gated CRM, AI never auto-commits.

### MS-R5 — Workshop, logistics and AI search

Repairs, service invoices/products, parts, expenses, due-in/transport, key-tag; OCR ingest and hybrid
pgvector + full-text search with citations and permission-aware filtering. Tests: cost posting once,
search never returns a document the actor may not see.

### MS-R6 — Integrations and finance admin

Integration gateway with outbox; listing, identity-check, SMS and auction adapters; cashflow and
overhead. Tests: provider contract tests, idempotent retries.

### MS-R7 — HR and hardening

Employees and contracts, shift patterns and rota, holiday entitlement/requests/approvals, absence;
performance pass, UAT, cutover rehearsal. Tests: rota conflict rules, holiday balance, absence overlap.

## 6. Definition of done per milestone

1. In-scope `Must` requirements traced to passing tests.
2. Every new endpoint in the authorization matrix, with both an allowed and a denied test per set.
3. Change history recorded for every mutable entity and searchable.
4. Field gating tested negatively for cost, profit, HR and payroll data.
5. OpenAPI regenerated; TypeScript client regenerated and committed.
6. UI states implemented: loading, empty, error, 403.
7. Accessibility verified for new routes.
8. Owning documents updated and `doc-lint` passing.
9. Demo and test guide delivered and machine-verified.
10. No S1/S2 defects in scope.

## 7. Post-cutover backlog

Ordered by likely value. None is designed here; each needs an ADR before build.

| # | Item | Notes |
|---|---|---|
| 1 | Payroll | Deferred (ADR-038); PAYE/NI, pension, RTI, statutory pay |
| 2 | Full HR depth | Appraisals, recruitment, training records |
| 3 | Mobile app | New client over the prepared contract (ADR-041) |
| 4 | Remaining integration adapters | Auction and finance providers beyond priority set |
| 5 | Record-level scoping | If a privilege set needs "own records only" (OD-PRIV-2) |
| 6 | MFA (TOTP) | Closes RISK-006 |
| 7 | Bulk import UI and saved filters | Convenience, not parity |
| 8 | Automated retention purge | OD-006 sign-off |
| 9 | Reporting designer | Beyond the fixed report set |
| 10 | Public inventory feed | Read-only projection and rate limiting |

## 8. Immediate next steps

1. Deliver the MS-R0 harness: extraction, reconciliation and the reference intake script.
2. Build MS-R1: module kit, change log, privilege model, mobile-ready contract.
3. Hold the demo gate; do not begin MS-R2 until the authorization matrix is green for all 28 sets.
4. Build in the §2 build order: **MS-R2 inventory, then MS-R4 CRM, then MS-R3 deal.** The identifiers are
   fixed; the schedule is not (`ADR-061`).
