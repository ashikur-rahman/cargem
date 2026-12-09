# Requirements Reconciliation — 2026-12-09

> **Owner:** Product & Engineering
> **Purpose:** one traceable row per stakeholder requirement, showing what exists, what is missing, and what
> happens next. The evidence base for the [production readiness assessment](./PRODUCTION_READINESS_ASSESSMENT.md).
> **Related:** [STAKEHOLDER_REQUIREMENTS](../product/STAKEHOLDER_REQUIREMENTS_2026-12-09.md) ·
> [CLARIFICATION_REGISTER](./CLARIFICATION_REGISTER.md)

---

## 1. Classification

| Class | Meaning | Consequence |
|---|---|---|
| **1** | **Implemented and documented** — code exists and the owning document agrees | Nothing to do |
| **2** | **Implemented but documentation incomplete or wrong** | Correct the document; no new build |
| **3** | **Documented but not implemented** | It is backlog, not a defect. Build in its milestone |
| **4** | **Partially implemented** | Name the missing part explicitly |
| **5** | **New requirement** — not in the specification at all | Needs a new `FR-` after approval |
| **6** | **Conflicting requirement** — two documents disagree | Must be resolved before build; `Q-` id raised |
| **7** | **Requires stakeholder clarification** — cannot be specified without an answer | Blocked; `Q-` id raised |

**Nothing in class 6 or 7 may be implemented.** A row is only class 3 when the specification is
unambiguous and only the code is missing.

**Update 2026-12-09 (later):** six questions were answered — Q-001, Q-002, Q-003, Q-007, Q-009, Q-011. Rows
below are updated to reflect the answers; the answers themselves are in the
[clarification register](./CLARIFICATION_REGISTER.md). Class 6 dropped from 3 to 0; class 7 from 5 to 3.

---

## 2. Measured baseline

| Dimension | Documented | Built | Evidence |
|---|---|---|---|
| Backend modules | 20 | 3 | `platform`, `identity`, `audit` only |
| Endpoints | 156 | 30 | 5 controllers |
| ERD tables | ~66 | 20 | `V1`–`V15` |
| ERD read views | 7 | 0 | no `CREATE VIEW` |
| UI routes | 32 | 8 | `App.tsx` |
| `TST-` definitions | 316 | 21 automated | 81 backend + 13 frontend test methods |
| CI workflows | described | 0 | `.github/` has templates only |
| OpenAPI + TS client | claimed | absent | no generator, no annotations |

---

## 3. Traceability matrix

Columns: **SR** stakeholder requirement · **Existing requirement / story** · **Architecture component** ·
**Implementation** · **Tests** · **Doc gap** · **Functional gap** · **Dependency** · **Class** · **Resolution**.

### 3.1 User management and permissions

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-A-01 | `FR-RBAC-001…011`, `US-RBAC-001…007` | `identity` module, `V5`/`V14` seeds | **Built** — 9 roles, 44 codes, admin API + UI | `PermissionsCatalogTest`, `PermissionMatrixTest`, `EscalationTest` | "~28 privilege sets" in AGENTS/PROJECT_PLAN/ERD/ROADMAP; 31-vs-44 in two headers | More roles to seed when screenshots arrive | Client screenshots | **2** | Correct the count claims; keep roles data-driven |
| SR-A-02 | `ADR-042`, `SECURITY_DESIGN` §4.4 | `@PreAuthorize`, `useCan`, `P` map | **Built**, with 4 literal strings in `App.tsx` | `PermissionMatrixTest` (API) | `<Can>` claimed but absent | Replace 4 literals with `P` constants | — | **2** | `DD-14` defect |
| SR-A-03 | `MOD-R-1…26` | `MODULE_CONFIGURATION.md` | **Not built** — no `modules` table | — | — | Entitlement model unimplemented | MS-R1 | **3** | Backlog |
| SR-A-04 | `FR-RBAC-010` | capability catalog | **Built** | catalog tests | `inventory` is the only full CRUD module | — | — | **2** | Document the asymmetry as deliberate |
| SR-A-05 | `FR-RBAC-010` | catalog | **Built** | catalog tests | — | No `inventory.delete` (by design) | — | **1** | — |
| SR-A-06 | `FR-SET-001…006` | `system_settings` (`V8`) | Read built; **write deferred to MS-7** | — | `setting_history` table absent | Settings write | MS-7 | **4** | Name the missing write path |
| SR-A-07 | `ADR-073`, `ADR-075` | auth stack | **Built** — username, TOTP, recovery | 21 auth tests | — | — | — | **1** | — |
| SR-A-08 | `ADR-042`, `ADR-070` | role tables | **Built** — roles are rows | `RoleAdminService` | — | — | — | **1** | — |

### 3.2 Inventory

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-B-01 | `WORKFLOWS` §2, §4 | `vehicles` (`V10`) | **Schema only**; DB check has 16 values, doc has 17 | none | Heading said 16 over a 17-row table (fixed) | Whole state machine | MS-R2/MS-R3 | **3** | Labels added (`WORKFLOWS` §2.2); `Q-001` for Report |
| SR-B-02 | 27 `TR-` rows | transition command | **Not built** | none | `DEPOSIT` edges missing from the diagram | Command, guards, history | MS-R3 | **3** | Backlog |
| SR-B-03 | `WORKFLOWS` §2 query classes | views | **Not built** | none | — | — | MS-R2 | **3** | — |
| SR-B-04 | `ADR-052`, `ADR-055`, `ADR-062` | reservations | **Not built** | none | ERD still shows `hold_rank`; `FR-LIFE-004` forbids the queue | Whole reservation model | MS-R4 | **6** | `Q-011` (multiplicity), `Q-009` (hold length) |
| SR-B-05 | `FR-DUE-001…014` | Due-In, purchase lines | **Not built** | none | — | — | MS-R4 | **3** | — |
| SR-B-06 | `ERD` §4.7, §7.2 | history tables | **Not built**, tables absent | none | No retention before `ADR-076` | Tables + writer | MS-R3 | **3** | Retention decided |
| SR-B-07 | `ERD` §6a.5, §6b.5 | join tables | **Not built** | none | ERD still shows single `vehicle_id` in places | Join tables | MS-R4/R3 | **4** | `DD-08` defect |
| SR-B-08 | `SECURITY_DESIGN` §7.2 | `AuditAction` | Enum exists | `PermissionsCatalogTest` only | 6 transition events named in WORKFLOWS absent from the enum | Emit them | MS-R3 | **4** | Add to enum when the transitions are built |
| SR-B-09 | `ADR-076` | — | **Not built** | none | — | Purge command + index | post-MVP | **3** | Manual process documented |
| SR-B-10 | none | reporting (`ADR-080`) | — | — | "Report" is not a status | Reporting capability, per module | MS-R6 | **5** | **ANSWERED** `Q-001` — build as reporting, not a status |

### 3.3 CRM and sales pipeline

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-C-01 | `CFG-R-1…22`, `PIPE-R-1…17` | `pipeline_stages` | **Not built**; no stage names existed | none | — | Stage seed + CRUD | MS-R4 | **5** | Six provisional stages seeded in `M-CRM-CONFIG` §3.0 |
| SR-C-02 | `CRM-R-8…12` | `leads` | **Not built** | none | No `POST /leads` endpoint | Intake only via connectors | MS-R4 | **4** | Note the missing endpoint |
| SR-C-03 | `ASSIGN-R-1…9`, `FR-ASGN-001…005` | `lead_assignments` | **Not built** | none | — | Whole assignment model | MS-R4 | **3** | **ANSWERED** `Q-002` — team is role-derived (`ADR-078`), no table |
| SR-C-04 | `ASSIGN-R-6` | assignment | **Not built** | none | — | — | MS-R4 | **3** | — |
| SR-C-05 | `ACT-R-1…8` | `crm_activities` | **Not built**; type table absent | none | `crm_activities.type` has no types table | Whole activity model | MS-R4 | **3** | — |
| SR-C-06 | `CRM-R-96/97` | `lead_messages` | **Not built**; **no endpoints at all** | none | No `EP-MSG` group | Message API + adapters | MS-R4 | **4** | Significant gap |
| SR-C-07 | `FR-CRM-*`, customers | `customers` | **Not built** | none | — | — | MS-R3 | **3** | — |
| SR-C-08 | `FR-NEWIN-010/011` | Deal Builder | **Not built** | none | "Quotation" appears once, in a journal | Send/print the quote | approval | **5** | **ANSWERED** `Q-007` — document, not a stage (`ADR-079`) |
| SR-C-09 | `CONV-R-1…9`, `EP-LEAD-006` | `sales`, `sale_vehicles` | **Not built** | none | deal vs sale naming split | — | MS-R3 | **3** | `ADR-071` provisional |
| SR-C-10 | `CFG-R-23…27` | `lost_reasons` | **Not built**, table absent | none | No `lost_reasons` table | Table + reference list | MS-R4 | **4** | `OD-CFG-4` |
| SR-C-11 | `M-METRICS` §2.4 | reporting | **Not built** | none | No funnel/by-stage metric | Funnel report | MS-R6 | **4** | `Q-012` |

### 3.4 Communication

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-D-01 | customers, `lead_vehicles` | `customers` | **Not built** | none | — | — | MS-R3 | **3** | — |
| SR-D-02 | `FR-CRM-041` | `lead_messages` | **Not built** | none | — | SMS adapter | MS-R4 | **4** | — |
| SR-D-03 | `CRM-R-97`, `OD-CRM-5` closed | adapter | **Not built** | none | — | WhatsApp adapter | MS-R4 | **4** | Provider decided |
| SR-D-04 | `CFG-R-46/47/50`, `BD-017` | email | **Not built** | none | — | Mailbox connection | blocked | **4** | `BD-017` blocked |
| SR-D-05 | `ACT-R-1` | activities | **Not built** | none | Meeting ≠ channel | — | MS-R4 | **3** | Modelling distinction recorded |
| SR-D-06 | `CFG-R-48/49` | activities | **Not built** | none | — | — | MS-R4 | **3** | — |
| SR-D-07 | `DOC-R-*` | documents | **Not built** | none | — | — | MS-R3 | **3** | `Q-003` gates invoicing |

### 3.5 Accounting and VAT

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-E-01 | `NG1` (corrected), `NG4` | payment module | **None**; invoicing in scope per `ADR-077`, ledgers still out | none | `NG1` corrected | Invoice module | accountant (VAT presentation) | **5** | **ANSWERED** `Q-003` — invoice in scope, accounting still out |
| SR-E-02 | `VAT-1…14` | VAT model | **Arithmetic specified and verified**; code uses `vat_flag` | `verify-vat-examples.mjs` (14 checks); no unit test | ERD says `vat_flag` is "metadata only" | No engine code | MS-R2 | **2** | Correct the ERD annotation; implement later |
| SR-E-03 | `FR-PROC-*`, `M-DUE_IN` | procurement | **Not built** | none | — | — | MS-R4 | **3** | — |
| SR-E-04 | `FR-PAY-001…013`, `ADR-060` | payment module | **None**; no invoice table | none | `NG1` contradicted this — now corrected | Invoice command + table | `invoice.create` capability | **5** | **ANSWERED** `Q-003` — platform issues (`ADR-077`); NG1 superseded |
| SR-E-05 | `FR-PAY-012` (one sentence) | — | **None** | none | No entity anywhere | Credit-note model | `Q-003` answered — now required | **5** | Needed because invoices are internal |
| SR-E-06 | `PAY-R-10` | — | **None** | none | No concept | Adjustment model | accountant | **7** | `Q-013` |
| SR-E-07 | none | — | **None** | none | No provider named | CRM↔accounting integration | accountant | **7** | `Q-014` |
| SR-E-08 | `FR-RPT-002` (8 reports) | reporting | **Not built** | none | No P&L, VAT return or ledger export | Financial reporting set | accountant | **5** | `Q-014` |
| SR-E-09 | `ADR-040`, audit | `change_log`, `audit_logs` | Audit writer built; `change_log` absent | `AuditService` | Invoice immutability unimplemented | — | MS-R3 | **3** | Retention `ADR-076` |
| SR-E-10 | none | gate/security | **None** | none | Gate pass unspecified | Barcode + scan | `Q-017` | **5** | New; mechanics in `Q-017` |

### 3.6 API and integration

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-F-01 | `EP-INT-001…009` | `integration` | **None** — two permission strings only | `PermissionsCatalogTest` | `EP-INT-*` have no schemas or error codes | Whole connector module | MS-R6 | **3** | — |
| SR-F-02 | `INT-R-14…18` | adapter auth | **None** | none | **No API-key/OAuth/HMAC/webhook-signature scheme specified** | External auth design | MS-R6 | **5** | New requirement; needs design |
| SR-F-03 | `ADR-069`, §8b checklists | gateway | **None** | none | CarGurus/AA/Cazoo have no itemised checklist | Adapters | providers | **3** | `BD-016` blocked |
| SR-F-04 | `INT-R-26…32` | `integration_ingestion` | **None**; table absent | none | — | Ingestion service | MS-R6 | **3** | — |
| SR-F-05 | `INT-R-5`, `connector_type` | sync | **None** | none | **No inbound webhook endpoint or contract** | Webhook receiver | MS-R6 | **4** | Gap |
| SR-F-06 | `INT-R-9…11`, `38` | dashboard | **None** | none | No alerting rule or threshold | Monitoring UI | MS-R6 | **3** | `OD-INT-5` |
| SR-F-07 | `INT-R-39`, `EP-INT-009` | logs | **None**; no log table | none | No retention for integration logs | Log store | MS-R6 | **3** | — |
| SR-F-08 | `INT-R-32…36` | ingestion states | **None** | none | — | — | MS-R6 | **3** | — |
| SR-F-09 | `INT-R-32` | retry | **None** | none | No attempt count, backoff or terminal state | Retry policy | `OD-INT-4` | **4** | `OD-INT-4` open |
| SR-F-10 | catalog #41/#42 | permissions | **Built** | catalog tests | — | — | — | **1** | — |
| SR-F-11 | `M-INTEGRATION` §2.1, §8b | AutoTrader | **None**, blocked at 0/9 | none | `OD-011` still says "post-MVP"; `MS-R6` says integrations | Adapter | provider | **3** | **Scope preserved**; correct `OD-011` |

### 3.7 Reporting

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-G-01 | `FR-DASH-001…005`, `EP-DASH-*` | `dashboard` | **Not built** — placeholder page only | none | KPI definitions are §7.4, not §7.3 (mis-cited in places) | Whole dashboard | MS-R6 | **3** | — |
| SR-G-02 | none | reporting | **None** | none | No assignment report or metric | New report | `Q-018` (scope from `SR-G-11`) | **5** | Required by `SR-G-11` |
| SR-G-03 | `M-METRICS` §2.4 | reporting | **Not built** | none | No funnel/by-stage metric | Funnel report | MS-R6 | **4** | `Q-012` |
| SR-G-04 | attribution columns only | reporting | **None** | none | No per-employee report | New report | `Q-018` | **5** | **ANSWERED** — required by `SR-G-11` |
| SR-G-05 | `FR-RPT-002` sold report | reporting | **Not built** | none | Row list, not a consolidation | — | MS-R6 | **4** | — |
| SR-G-06 | none | — | **None** | none | No target/attainment concept | Performance graph required; targets not | `Q-016` (targets only) | **5** | **ANSWERED** for performance/revenue graph |
| SR-G-07 | none | — | **None** | none | No pipeline metric | Won/lost required; stage metrics open | `Q-012` | **5** | **PARTIALLY ANSWERED** — won/lost counts confirmed |
| SR-G-08 | `MET-R-3/8`, `from`/`to` | reporting | **Not built** | none | Custom-range "previous period" undefined; two different period selectors | — | MS-R6 | **4** | Document the comparison rule |
| SR-G-09 | `FR-RPT-001…005` | reporting | **Not built** | none | 5 of 8 reports have no columns | — | MS-R6 | **3** | — |
| SR-G-10 | none | roles (`ADR-078`) | **None needed** | none | Team is role-derived, not an entity | Query over grants | — | **2** | **ANSWERED** `Q-002` — no `teams` table |
| SR-G-11 | `M-METRICS` §2.4 | reporting | **None** | none | No per-member performance/revenue report | Named CRM report set | `Q-018` | **5** | New; from `Q-001` |
| SR-G-12 | `FR-RPT-002` status report | reporting | **Not built** | none | No financial-gain view | — | MS-R6 | **4** | New detail |
| SR-G-13 | `FR-RPT-002` user-activity | reporting | **Not built** | none | — | — | MS-R6 | **3** | Already a report key |
| SR-G-14 | `M-JOBS`, `M-LOGISTICS` | reporting | **None** | none | No logistics-jobs report | — | MS-R5 | **4** | New detail |
| SR-G-15 | `M-NEW_IN` parts ordering | workshop | **None** | none | Workshop module unspecified; no parts stock | Parts inventory + work-done report | workshop spec | **5** | New |

### 3.8 Audit and retention

| SR | Existing | Component | Implementation | Tests | Doc gap | Functional gap | Dependency | Class | Resolution |
|---|---|---|---|---|---|---|---|---|---|
| SR-H-01 | none before this meeting | — | **Not built** | none | No period existed | Purge process | `ADR-076` | **5** | **Decided** |
| SR-H-02 | `ERD` §4.7, §7.2 | history tables | Tables absent | none | — | Tables | MS-R3 | **3** | Scope in `Q-005` |
| SR-H-03 | `ADR-076` | — | — | — | — | — | — | **5** | `sold_at` starts the clock |
| SR-H-04 | `SECURITY_DESIGN` §11.1 | `audit_logs` | Writer built | `AuditService` | 4-year vs 6-year audit interaction | — | accountant | **6** | `Q-010` |
| SR-H-05 | `ADR-013`, `ADR-076` | archive | Schema only | none | — | — | MS-R3 | **3** | — |
| SR-H-06 | `audit.view` | audit read | **Not built** — no controller | none | — | Audit UI/API | MS-R7 | **3** | — |
| SR-H-07 | none | — | — | — | **No statute cited anywhere** | — | accountant/legal | **7** | `Q-010` |
| SR-H-08 | `ADR-028`, backup rotation | ops | Manual | — | — | Automated purge | post-MVP | **3** | — |

---

## 4. Summary by class

| Class | Count | Meaning for the programme |
|---|---|---|
| **1** Implemented + documented | 4 | Identity, RBAC catalog, integrations permissions, dynamic roles |
| **2** Implemented, doc wrong | 7 | Counts, `<Can>`, `vat_flag`, settings, module-level, CRUD asymmetry, team-as-roles |
| **3** Documented, not built | 35 | The bulk of the specification — backlog, not breakage |
| **4** Partially implemented | 12 | Message API, history tables, webhook, retry, reporting gaps |
| **5** New requirement | 15 | Retention, invoice+gate pass, credit notes, financial reports, named report set, external auth |
| **6** Conflicting | 0 | **All three resolved on 2026-12-09** — invoice (`ADR-077`), multiplicity (`Q-011`), retention (`ADR-076` + `Q-010` for the remainder) |
| **7** Needs clarification | 3 | Accounting scope, financial adjustments, legal basis |

**Read this honestly:** the largest bucket is class 3, which is expected for a project in requirements
capture. The six answers moved three rows out of class 6 entirely; the remaining class 7 rows are all
accounting questions, which is one conversation with the accountant.

---

## 5. What must not be built until answered

| Question | Blocks |
|---|---|
| `Q-004` `BD-004` status | Refund automation and secondary reservations |
| `Q-010` retention interaction | Any purge tooling |
| `Q-017` gate-pass mechanics | The invoice → release path |
| `Q-018` report catalogue shape | The named report set |
| `Q-013`/`Q-014` accountant | Adjustments, financial reports, accounting integration |
| `Q-006` role list | The Sales Controller needed by `Q-003`, and the final role set |

**Resolved on 2026-12-09 and no longer blocking:** `Q-001` (`ADR-080`), `Q-002` (`ADR-078`), `Q-003`
(`ADR-077`), `Q-007` (`ADR-079`), `Q-009` (`ADR-081`), `Q-011` (queue confirmed).

*Version 1.0 · 2026-12-09 · owner: Product & Engineering*
