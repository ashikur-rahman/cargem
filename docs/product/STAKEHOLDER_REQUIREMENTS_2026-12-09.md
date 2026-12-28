# Stakeholder Requirements — Meeting 2026-12-09

> **Owner:** Product
> **Status:** captured and reconciled; four items decided, the rest classified and either traced or raised
> **Source:** handwritten stakeholder meeting notes, supplied as brief sections A–H. **No scanned image was
> in the repository at the time of capture** — the requirements below are the transcribed substance, and the
> original notes should be attached under `docs/legacy/reference/` when available.
> **Related:** [REQUIREMENTS_RECONCILIATION_2026-12-09](../engineering/REQUIREMENTS_RECONCILIATION_2026-12-09.md) ·
> [CLARIFICATION_REGISTER](../engineering/CLARIFICATION_REGISTER.md) ·
> [PRODUCTION_READINESS_ASSESSMENT](../engineering/PRODUCTION_READINESS_ASSESSMENT.md)

---

> **Note 2026-12-28.** This records the meeting of 2026-12-09. Since then teams exist (`ADR-110`) and a Sales Controller
> sees the whole dealership (`MD-02`), so its "no team table" rows are history.

## 1. What this document is

The stakeholder notes are **additional input, not a replacement specification**. Their job here is to be
reconciled against what is already written and what is already built — never to overwrite it silently.

Each requirement carries an `SR-` id. These are **stakeholder-requirement ids, deliberately outside the
linted requirement families** (`FR-`, `US-`, `AC-`, `TST-`). That is the point: a stakeholder sentence is not
a requirement until it has been reconciled, classified and either mapped to an existing `FR-` or approved as
a new one. Creating an `FR-` here would invent a requirement the business has not yet agreed.

Every `SR-` row states **what was asked**, **what already exists**, and **what happens next**.

---

## 2. Decisions taken at this meeting

| # | Question | Decision | Recorded in |
|---|---|---|---|
| 1 | How many roles? | **Nine modelled now.** Map the 23 legacy privilege sets onto them, keep the model runtime-editable, and add the client's further roles when the screenshots arrive. Do not hard-code the count. | `SR-A-01`, `Q-006` |
| 2 | Vehicle statuses | The stakeholder's **six labels are a display layer over the 17-value lifecycle**. No status is removed. | `WORKFLOWS` §2.2 |
| 3 | CRM stages | Provisional six-stage seed: `NEW_LEAD`, `QUALIFIED`, `BOOKING_VIEWING`, `RESERVED_DEPOSIT`, `WON`, `LOST`. | `M-CRM-CONFIG` §3.0 |
| 4 | Retention | **Four years from the sale date**, covering vehicle status history, change log and vehicle audit events. | `ADR-076`, `SECURITY_DESIGN` §11.1 |
| 5 | What is "Report"? | **A functionality, not a status.** Reporting is cross-module: CRM performance/revenue/won/lost and per-member sales graph, inventory status and financial gain, user activity, logistics jobs, workshop parts and work done. | `ADR-080`, `SR-G-11…15` |
| 6 | What is a "sales team"? | **A role in the system**, not an entity. Sales staff hold the sales role; users assigned by the sales manager or sales controller also act as members. No `teams` table. | `ADR-078` |
| 7 | Who issues the customer invoice? | **The platform**, by a sales team member, manager, controller or admin — only when no pending tasks, all physical checks are done, and the balance is zero. A **gate-pass barcode** is generated on issue. | `ADR-077`, `SR-E-10`, `Q-017` |
| 8 | Can a vehicle be reserved more than once? | **Yes** — the `ADR-062` queue stands; position 1 holds the car. | `Q-011`, `DD-03` |
| 9 | How long is a hold? | **Two days at £99** (`RESERVED`); longer at a further **£401 plus a signed order form** (`DEPOSIT`, non-refundable). | `ADR-081` |
| 10 | Is "Quotation" a stage? | **No — a Deal Builder document**, sent to the customer and printable. Stage 3 is `BOOKING_VIEWING`. | `ADR-079` |
| 11 | Do teams exist as an entity? | **Teams later** — the table exists, but membership and routing stay role-derived until a management screen is built. | `ADR-086` |
| 12 | How does email work per salesperson? | **Send-only from the rep's address; replies are logged manually.** No inbound mailbox sync this phase. | `ADR-085` |
| 13 | What if a stage automation fails to send? | **Move the stage, log the failure, retry.** Never block the salesperson. | `ADR-083` |
| 14 | Is `Lost` a board column? | **No — a terminal outcome recorded from the lead**, with a reason. The board shows five working stages. | `ADR-082` |

---

## 3. A — User management and permissions

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-A-01` | User management, role definitions, permission definitions, **clarify the role count and exact definitions** | 9 roles seeded and enforced (`V5`), 44-capability catalog, user/role admin UI and API built | Decision 1. 23→9 mapping recorded in the reconciliation; `Q-006` asks for the screenshots and go-live roles |
| `SR-A-02` | **Dynamic backend-controlled permissions** — not hardcoded in the frontend | Capabilities are code-managed metadata, grants live in the database (`ADR-042`); API enforces via `@PreAuthorize` | Class **2**: four literal permission strings still sit in `App.tsx` instead of the `P` constants map. Documentation defect `DD-14` |
| `SR-A-03` | Module-level access | Module reachability is emergent from capabilities; `MODULE_CONFIGURATION.md` defines platform ∧ tenant ∧ user | Class **2**: entitlement tables (`modules`, `module_actions`) are specified but have no migration |
| `SR-A-04` | Feature-level access | 44 codes across 11 modules; `inventory` is the only module with full CRUD + approve | Class **2**: `inventory.delete` is deliberately absent (archive is the retirement path) |
| `SR-A-05` | Create, read, update, delete and **approval** permissions | view/create/update/archive/approve exist for inventory; approve exists for purchases; sell/reserve exist | Class **2**: deletion is intentionally replaced by archive for inventory; other modules are view/manage only |
| `SR-A-06` | Administrative configuration | `system_settings` built (13 keys), settings read endpoint built; `MODULE_CONFIGURATION.md`, `M-SETTINGS.md` | Class **2**: settings **write** deferred to MS-7; `setting_history` table absent |
| `SR-A-07` | API and account settings | Session, CSRF, rate limits, TOTP, admin-assisted recovery all built and tested | Class **1** for account settings; API-key settings for integrations do not exist (`Q-` integration) |
| `SR-A-08` | Roles must remain dynamic and extensible | Roles are rows, grants are data; `SYSTEM_ADMIN` is the only immutable one | Class **1**. Additional roles are a data change, not a code change |

**Preserved:** the existing 44-code catalog, the 9 roles and their grant counts, and every `ADR-042` rule.
No role is added, renamed or removed by this document.

---

## 4. B — Inventory management

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-B-01` | Proposed statuses: New In, Due In, On Stock, Reserve, Report, Sold, Archived | 17-value enum, 27 transitions, all specified; **no code** | Decision 2. Labels mapped in `WORKFLOWS` §2.2; no enum value removed |
| `SR-B-02` | Status transition rules | `WORKFLOWS` §4 matrix, guards P1–P8, command-only changes, no override | Class **3**: fully specified, zero implementation |
| `SR-B-03` | Vehicle availability | *Available/sellable* = `READY_FOR_SALE`, `PUBLISHED`; defined once in `WORKFLOWS` §2 | Class **3** |
| `SR-B-04` | Vehicle reservations and release | `RESERVED` + reservation row + queue (`ADR-062`); release via TR-016; expiry job specified | **Answered** — queue confirmed (`Q-011`); hold is two-stage (`Q-009`, `ADR-081`) |
| `SR-B-05` | Stock acquisition | Due-In → promotion creates the vehicle; purchase invoice captured atomically (`DUE-R-7`) | Class **3** |
| `SR-B-06` | Vehicle history | `vehicle_status_history` + `change_log` specified, append-only | Class **3**; retention now defined by `ADR-076` |
| `SR-B-07` | Links between vehicles, leads, customers and deals | `lead_vehicles`, `sale_vehicles`, `customer_vehicles` join tables specified; lead and deal each hold many vehicles | Class **3**; ERD still shows single `vehicle_id` columns in places — documentation defect |
| `SR-B-08` | Audit events | Audit catalogue covers vehicle and commercial actions | Class **3**: six transition events named in the matrix are absent from `AuditAction` (schema gap) |
| `SR-B-09` | Historical records | Append-only, retained per `ADR-076` | Class **3** for storage; retention **Decided** |
| `SR-B-10` | `Report` status | **Not a status.** Reporting is a cross-module capability (`Q-001`, `ADR-080`) | **Answered** — removed from the label layer |

**Preserved:** all 17 statuses, all 27 transitions, the publication guards, the reservation queue and the
append-only histories. The label layer is additive.

---

## 5. C — CRM and sales pipeline

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-C-01` | Stages: Lead In, qualification, sales stages, Quotation, Sold/Won, Lost | **No stage names existed**; boards are configurable reference data | Decision 3 seeds six provisional stages |
| `SR-C-02` | Lead creation | Intake via connectors and manual sources specified (`CRM-R-8…12`) | Class **3**; no `POST /leads` endpoint exists |
| `SR-C-03` | Lead ownership, assignment, reassignment | `ASSIGN-R-1…9`, append-only `lead_assignments`, bulk with per-item results | Class **3**; team is **role-derived** (`Q-002`, `ADR-078`), so no team table is needed |
| `SR-C-04` | Employee ownership | Salesperson sees own leads only (`ASSIGN-R-6`) | Class **3** |
| `SR-C-05` | Follow-up activities | `crm_activities`, `ACT-R-1…8`, reminder lead times, overdue, never deleted | Class **3** |
| `SR-C-06` | Communication history | `lead_messages` with SMS/WhatsApp/email/phone-note channels | Class **4**: table specified, **no API**, no adapter |
| `SR-C-07` | Customer history | Customer entity + `customer_vehicles` + activity history | Class **3** |
| `SR-C-08` | Quotation management | **A Deal Builder document**, not a stage — printable, versioned, sent while in communication (`Q-007`, `ADR-079`) | **Answered**; the artefact already exists as `FR-NEWIN-010/011` |
| `SR-C-09` | Deal progression | Configurable deal board, `PIPE-R-*`, conversion command `EP-LEAD-006` | Class **3**; `ADR-071` provisional on multi-vehicle accounting |
| `SR-C-10` | Lost reasons | Configurable list, mandatory reason on lost (`CFG-R-23…27`) | Class **3**; no `lost_reasons` table, reference list unanswered (`OD-CFG-4`) |
| `SR-C-11` | Conversion tracking | Conversion by source, distinct customers, reservations converted | Class **4**: metrics defined; no funnel or by-stage report (`Q-012`) |
| `SR-C-12` | **Stage-entry automations:** predefined SMS or viewing-invitation email when a lead enters a stage; wording editable by the manager; placeholders such as `[customer_name]` filled from the customer and car | Nothing exists | Class **5** — `M-CRM-AUTOMATION`, `ADR-083`; SMS provider `Q-019`, placeholders `Q-020`, capability `Q-023` |
| `SR-C-13` | **Stage ageing:** maximum days per stage, countdown, alert to manager/controller/admin 1–2 days before breach naming salesperson, VIN, stage and days | Nothing exists; `M-METRICS` has no ageing metric | Class **5** — `ADR-084`; channel `Q-021` |
| `SR-C-14` | **Lead screen:** contact details, vehicle of interest, and communication (email, WhatsApp, notes) in one place | `lead_messages` and activities specified; no lead screen spec | Class **3** — `CRM-R-101…110` |
| `SR-C-15` | **Per-salesperson email identity** — mail goes from their address and replies are visible | Nothing; `user_profiles` gains `sender_email` in `V17` | Class **5** — `ADR-085`; inbound sync deferred |
| `SR-C-16` | **Assignment chain:** manager distributes to controllers or members; a controller reassigns within their remit | `ASSIGN-R-1…9` specified; not built | Class **3**; role-derived scope (`ADR-078`) |
| `SR-C-17` | **Sales reporting:** lead distribution and percentages across the team, per-member performance, won/lost counts, stuck leads, graphs and tables | `M-METRICS` §2.4 has no per-member or stuck-lead metric | Class **5** — `SR-G-11…15`, `Q-018` |
| `SR-C-18` | **Settings:** manager manages stages, stage notifications and activity templates; member sets their own name, phone and email; member sees their won-deal report | `M-SETTINGS` covers global settings only | Class **5**; member settings partially exist in `user_profiles` |

**Preserved:** lead boards and deal boards remain independent; dragging a lead never creates a deal
(`PIPE-R-1`); round-robin remains weighted per source (`ADR-053`); conversion is an explicit command.

---

## 6. D — Customer communication

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-D-01` | Customer contact information | `customers` entity with phones/emails, normalised matching | Class **3** |
| `SR-D-02` | SMS | `SMS` channel; SMS for urgent, email for record | Class **4**: channel modelled, no adapter, no endpoint |
| `SR-D-03` | WhatsApp | `WHATSAPP` channel; provider decided — Twilio or Meta Cloud API behind one adapter | Class **4**: decided, not built |
| `SR-D-04` | Email communication | Compose-and-log in app (`CFG-R-46/47`); mailbox connection explicitly out of scope | Class **4**: logging specified, **mailbox blocked** (`BD-017`) |
| `SR-D-05` | Meeting records | Meeting is an **activity type**, not a message channel | Class **3**; modelling distinction recorded so it is not lost |
| `SR-D-06` | Calls | Call logging with type/outcome/duration; telephony explicitly out of scope | Class **3** |
| `SR-D-07` | Invoice communication | Documents module generates and emails an invoice document | Class **3**, and gated by `Q-003` (is an invoice even issued here?) |

**Preserved:** only real conversations are stored; AI reviews, never drives; no third-party provider is
assumed.

---

## 7. E — Accounting and VAT

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-E-01` | Accounting functionality | Invoicing is **in scope** and platform-issued (`ADR-077`); double-entry accounting, ledgers and consolidation remain out (`NG4`, `ADR-049`) | Class **5** for the invoice module; `Q-013` for adjustments |
| `SR-E-02` | VAT calculation and treatment by transaction type | 14 `VAT-*` rules, both schemes, worked examples, verified by script | Class **2**: arithmetic correct; code still uses `vat_flag` rather than `stock_scheme` |
| `SR-E-03` | Purchase invoices | Captured from the supplier: number, date, fees, VAT flags, computed total (`M-DUE_IN`) | Class **3** |
| `SR-E-04` | Sales invoices | **The platform issues them** (`Q-003`, `ADR-077`): zero balance, no pending tasks, physical checks done, issued by a sales role or admin | **Answered** — supersedes `NG1`; `invoice.create` capability still to add |
| `SR-E-05` | Credit notes | Mentioned once as the correction route; **no entity, table, endpoint or rule** | Class **5** — now needed, because invoices are issued internally |
| `SR-E-06` | Financial adjustments | No concept; deductions are lines, not adjustments (`PAY-R-10`) | Class **7** — `Q-013` |
| `SR-E-07` | CRM/accounting and inventory/accounting integration | Not specified; no provider named anywhere | Class **7** — `Q-014` |
| `SR-E-08` | Financial reports | No P&L, no VAT return, no ledger export; 8 operational reports only | Class **5** — `Q-014` |
| `SR-E-09` | Accounting audit history | `change_log` + append-only audit; invoice immutability specified | Class **3**; retention now `ADR-076` |
| `SR-E-10` | **Gate-pass barcode** (new, from the invoice answer) | Nothing exists | Class **5** — generated on invoice issue, scanned at the gate to release the vehicle; mechanics in `Q-017` |

**Preserved:** every VAT formula. No rate, base or scheme is changed here. All unanswered VAT questions are
carried to the clarification register, not guessed.

---

## 8. F — API integration

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-F-01` | API configuration | Connector config model, 9 endpoints, credential-reference rules | Class **3**: zero code |
| `SR-F-02` | Authentication (external) | Only *handling* rules for a secret; **no API-key, OAuth, HMAC or webhook-signature scheme is specified** | Class **5** — significant gap |
| `SR-F-03` | External service integration | Adapter-behind-gateway (`ADR-069`), readiness checklist per provider | Class **3**, all providers blocked |
| `SR-F-04` | Lead ingestion | Idempotent on `(tenant, connector, external_ref)`, six states, review worklist | Class **3** |
| `SR-F-05` | Data synchronisation | Push/pull, polling, webhook acknowledged; **inbound webhook has no endpoint or auth** | Class **4** |
| `SR-F-06` | API monitoring | Connector status, last success/attempt, counters, last error, "never silent" | Class **3**; no alerting rule |
| `SR-F-07` | Logging | Identifiers and outcomes only; never bodies or credentials | Class **3**; no log table |
| `SR-F-08` | Error handling | Six ingestion states, per-item results, replay from stored payload | Class **3** |
| `SR-F-09` | Retry mechanisms | Manual replay specified; **attempt count, backoff and terminal state undefined** (`OD-INT-4`) | Class **4** |
| `SR-F-10` | Permission management | `integrations.view` / `integrations.manage` seeded | Class **1** |
| `SR-F-11` | **Preserve Auto Trader scope** | AutoTrader named in five places; 9-item readiness checklist; nothing descoped | **Preserved.** Blocked on provider docs/credentials, not on us |

**Preserved:** all four marketplaces, the website connector and the `sales@cargem.co.uk` mailbox remain in
scope. Nothing is reduced.

---

## 9. G — Reporting

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-G-01` | Management dashboard | `FR-DASH-001…005`, 16 KPIs, routes, endpoints, caching rules | Class **3**: specified, not built |
| `SR-G-02` | Lead assignment reporting | **Nothing.** Only "lead response time" exists | Class **5** — scope set by `SR-G-11`; `Q-018` for columns |
| `SR-G-03` | Lead conversion reporting | Conversion by source, distinct customers | Class **4**: no funnel or stage reporting (`Q-012`) |
| `SR-G-04` | Individual employee sales reports | **Nothing.** Attribution columns exist; no report | Class **5** — now **required** by `SR-G-11`; `Q-015` for columns |
| `SR-G-05` | Consolidated sales reports | Sold-vehicles report + sales KPIs | Class **4**: row list, not a period consolidation |
| `SR-G-06` | Employee performance | **Nothing.** No target, ranking or per-person metric | Class **5** — performance/revenue graph **required** (`SR-G-11`); targets still `Q-016` |
| `SR-G-07` | Sales pipeline reporting | **No stage, pipeline-value, velocity or win-rate metric** | Class **5** — won/lost counts **required** (`SR-G-11`); `Q-012` for the rest |
| `SR-G-08` | Date-based reporting | Period + as-at, both periods shown, reports take `from`/`to` | Class **4**: custom-range comparison undefined |
| `SR-G-09` | Filtering and export | 8 reports, CSV/XLSX, injection guard, 50k cap, export audit | Class **3**; 5 of 8 reports have no defined columns |
| `SR-G-10` | Clarify "team" and employee assignment | Team is **role-derived** (`Q-002`, `ADR-078`); no `teams` table needed | **Answered** |
| `SR-G-11` | **CRM reports:** sales-team performance, revenue earned, won deals, lost deals, accumulated sales graph for all members; visible to sales manager and admin, with all filters | Conversion-by-source and lead-response metrics exist; no per-member report | Class **5** — the named catalogue; `Q-018` decides runner vs bespoke |
| `SR-G-12` | **Inventory reports:** car status, financial gains | Status report and margin KPIs specified, not built | Class **4** — extra financial-gain view |
| `SR-G-13` | **User activity reports** | `user-activity` report key exists (`FR-RPT-002`) | Class **3** |
| `SR-G-14` | **Logistics job reports** | `M-JOBS`/`M-LOGISTICS` specify moves completed; no report | Class **4** — report undefined |
| `SR-G-15` | **Workshop reports:** parts inventory and work done | Workshop module not specified; `M-NEW_IN` covers tasks and parts ordering | Class **5** — parts-stock reporting is new |

---

## 10. H — Audit history and retention

| SR | What was asked | What exists | Next |
|---|---|---|---|
| `SR-H-01` | Retain vehicle audit logs and related data **four years after sale** | No period existed for `vehicle_status_history` or `change_log` | **Decided** — `ADR-076` |
| `SR-H-02` | Which data must be retained | Status history, field change log, vehicle audit events, linked documents | Defined in `ADR-076`; document scope confirmed in `Q-005` |
| `SR-H-03` | Whether the period starts on the sale date | **Yes** — `sold_at` starts the clock | `ADR-076` |
| `SR-H-04` | Which audit events are included | Vehicle and commercial actions referencing the vehicle | `ADR-076`; the 4-vs-6-year interaction is `Q-010` |
| `SR-H-05` | Archived records remain accessible | Yes, for the period; archiving does not start or stop the clock | `ADR-076` |
| `SR-H-06` | Who can access historical records | Governed by `audit.view` and normal field gating | Existing rules; no new access rule invented |
| `SR-H-07` | Legal and accounting requirements | **No UK statute is cited anywhere in the repository** for any period | `Q-010` — accountant and legal sign-off; `OD-006` stays open |
| `SR-H-08` | Backup and deletion requirements | Backup rotation documented; no automated deletion (`ADR-028`) | Class **3**; deletion remains manual and audited |

---

## 11. Cross-module integration

The notes imply four links that the specification already models, and one it does not:

| Link | State |
|---|---|
| Lead ↔ vehicle (many) | Specified via `lead_vehicles`; ERD still shows a single column in places (defect) |
| Lead → deal (conversion) | Specified, explicit command, multi-vehicle selection |
| Deal ↔ vehicle (many) | Specified via `sale_vehicles`; `ADR-071` provisional on accounting |
| Sale → invoice → accounting | Contradictory (`Q-003`) |
| CRM ↔ accounting | **Absent** — no integration, no export, no provider named (`Q-003`, `Q-014`) |

---

## 12. What this document deliberately does not do

- It does not create an `FR-`, `US-`, `AC-` or `TST-`. Each waits until the question behind it is answered.
- It does not remove, rename or renumber any existing requirement, status, role or permission.
- It does not treat the notes as more authoritative than the specification. Where they conflict, the
  conflict is listed — not silently resolved in the notes' favour.

*Version 1.0 · 2026-12-09 · owner: Product*
