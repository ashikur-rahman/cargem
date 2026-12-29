# Clarification Register

> **Owner:** Product (each question has a named answer-owner)
> **Purpose:** every question that cannot be answered from the existing documentation, with the
> interpretations considered and the impact of getting it wrong. **Silence is not an answer** (`AGENTS.md`
> §11.4). Nothing in this register may be resolved by assumption.
> **Status vocabulary:** `OPEN` · `PARTIALLY ANSWERED` · `ANSWERED` · `DEFERRED`
> **Related:** [REQUIREMENTS_RECONCILIATION](./REQUIREMENTS_RECONCILIATION_2026-12-09.md) ·
> [DECISIONS §5](./DECISIONS.md) (the pre-existing `OD-`/`BD-` registers)

---

## 1. How to use this register

The pre-existing `OD-` and `BD-` registers already hold ~150 open decisions. **This register does not
duplicate them.** It holds the questions the 2026-12-09 stakeholder notes raised or exposed, plus the
cross-document contradictions that block a build. Where an existing `OD-`/`BD-` already covers the question,
that id is cited rather than a new one invented.

Ordered by blast radius: architecture and money first, presentation last.

---

## 2. Questions

### Q-001 — What does `Report` mean as a vehicle status?

| | |
|---|---|
| **Affected** | `SR-B-01`, `SR-B-10`, `WORKFLOWS` §2.2, every status-filtered report |
| **Why it is needed** | The stakeholder listed `Report` among seven statuses. There is **no equivalent** in the 17-value enum, the database check constraint, the legacy lifecycle (`New In → In Stock → Reserved/Deposit → Sold`, plus Non Retail / Non Runner / Rejection), or any module. The nearest constructs are the §8b *fault report* note-and-sign-off artefact and the `vehicle_inspections` record — neither is a lifecycle status |
| **Interpretations** | (a) A **workshop report** artefact — the fault/MPI write-up — not a status; (b) a **vehicle-to-be-reported** checkpoint before publication; (c) a **non-retail disposal** state (trade sale, non-runner); (d) a representation of an existing status under another name |
| **Recommendation** | **(a) or (d)** — the evidence in the module specs points to a report *artefact*, not a state. Do not add a status without a transition matrix |
| **Impact if wrong** | A new enum value with no transitions and no guards; every report that filters status has to be re-specified; the DB check constraint and the UI palette change |
| **Dependency** | `OD-NEWIN-1` (the real status list). This is narrower and can be answered independently |
| **Approval** | **ANSWERED 2026-12-09** |

**Answer.** `Report` is **a functionality, not a vehicle status.** It is a cross-module reporting capability
present in every module, and it must be removed from the status/label layer entirely.

The requested report set, in the client's words:

- **CRM** — sales-team performance, revenue earned, lost deals, won deals, and an accumulated sales graph for
  all members, so a sales manager and an administrator can see every member's sales and lead status. All
  filters.
- **Inventory** — car status, financial gains.
- **Users** — user activity.
- **Logistics** — jobs.
- **Workshop** — parts inventory and work done.

Recorded as `ADR-080`; `WORKFLOWS` §2.2 no longer lists `Report` as a label. The detailed report catalogue is
tracked under `Q-012`/`Q-015` and `SR-G-11…15`.

### Q-002 — Is a sales "team" a real Cargem concept today?

| | |
|---|---|
| **Affected** | `SR-C-03`, `SR-G-10`, `FR-ASGN-001/004`, `FR-CRM-007`, `ASSIGN-R-2/7`, `STAGE-R-3/5`, `OD-ASSIGN-1` |
| **Why it is needed** | Three requirement families assume a team — lead assignment, controller visibility, and stage scope `PERSONAL`/`TEAM`/`COMPANY`. There is **no `teams` table and no `team_id` column anywhere**, and no existing structure to map to |
| **Interpretations** | (a) Teams exist informally and can be modelled as a `teams` table with membership; (b) "team" means *everyone under a manager*, derivable from the role hierarchy with no new table; (c) teams do not exist and the distribution model is manager → salesperson only |
| **Recommendation** | **(b)** — it needs no schema and matches the manager → controller → representative hierarchy the client described. Promote to (a) only if a person can belong to more than one team |
| **Impact if wrong** | Assignment, team filtering and every per-team report change shape; a wrong choice is a migration, not a rename |
| **Dependency** | Blocks the whole distribution model; `OD-ASSIGN-1` is the same question |
| **Approval** | **ANSWERED 2026-12-09** |

**Answer.** A **"sales team" / "sales team member" is a role in the system**, not a separate organisation
entity. The members of sales hold the sales role, and users assigned by the **sales manager or sales
controller** can act as sales team members too.

> **Superseded 2026-12-16 (`ADR-110`), confirmed by the user 2026-12-28:** teams exist. Managers create them in the
> application and add sales executives. Visibility still comes from the role, not the team. The paragraph below is history.

There is therefore **no `teams` table and no `team_id`**. Team membership is derived from the roles and grants
that already exist, which is exactly what `ASSIGN-R-2` requires ("expressed through existing user, role and
team structures"). Recorded as `ADR-078`. The residual is the role list itself: the nine modelled roles do not
include a **Sales Controller**, which `Q-006` must settle when the screenshots arrive.

### Q-003 — Invoicing: external accounting system, or platform-issued invoice?

| | |
|---|---|
| **Affected** | `SR-E-01`, `SR-E-04`, `SR-E-05`, `SR-E-07`, `NG1`, `OD-002`, `ADR-060`, `M-PAYMENT`, `FR-PAY-001…013` |
| **Why it is needed** | Two documents state opposite positions. `PRODUCT_REQUIREMENTS` §3 NG1 and `OD-002` say the customer invoice **stays in the accounting system**. `ADR-060` and `M-PAYMENT` specify an **internal** invoice command with a zero-balance gate, immutability and a tax point. There is no invoice table and `invoice.create` is not in the 44-code catalog |
| **Interpretations** | (a) External only — the platform records the tax point and settlement, the accountant issues the document; (b) internal only — the platform issues and stores the invoice; (c) both — internal pre-invoice, external statutory invoice, linked by reference |
| **Recommendation** | **(a)**, which is what `NG1` and `OD-002` already say, with the zero-balance gate kept as a *business* rule that blocks the external invoice request. This preserves `ADR-060`'s arithmetic and removes the contradiction |
| **Impact if wrong** | If (b) or (c): an invoice entity, numbering, immutability, credit notes, a permission and a tax-point model are all added to scope, and the accountant's numbering series is duplicated |
| **Dependency** | `BD-019` (accounting treatment) and `OD-PAY-1` (tax point) are the same conversation |
| **Approval** | **ANSWERED 2026-12-09** |

**Answer — Cargem issues the invoice itself (interpretation (b)), under hard conditions.**

- **Who may issue:** a **sales team member, sales manager, sales controller, or administrator**.
- **When:** only when **no pending tasks remain**, all **physical checks are complete**, and there is **no
  outstanding balance**. The client restated the rule: *"by any means the due will be zero while invoice is
  generating."*
- **What the balance may include:** part exchange, deposit, reservation, cash and bank transfer — the deduction
  stack already specified in `M-PAYMENT`.
- **On issue:** the system **generates a barcode** used at the gate to clear the vehicle from the yard —
  "pass the barricade or gate".

Recorded as `ADR-077`. This **supersedes `NG1`**, which said the customer invoice remained in the accounting
system. `OD-002` is answered for the invoice-issuing question; `OD-VAT-1` (how a margin-scheme invoice presents
tax) and `OD-PAY-1` (the tax point) remain with the accountant.

**Two consequences that are not yet build-ready, and are not invented here:**

1. **The permission does not exist.** `invoice.create` is cited by six requirements but is absent from the
   44-code catalog; `SECURITY_DESIGN` §4.2 must gain it, with a documented grant set, in a migration and the
   permission matrix.
2. **There is no Sales Controller role** among the nine modelled roles. `Q-006` must add it or map the client's
   "sales controller" onto an existing role.
3. **The gate-pass barcode is a new capability** with no specification at all — see `Q-017`.

### Q-004 — Which `BD-004` refund status is current?

| | |
|---|---|
| **Affected** | `SR-C-*`, reservation refunds, `FR-PAY-016`, `CRM-R-64` |
| **Why it is needed** | `09-BUSINESS-DECISIONS.md` says `APPROVED 2026-12-06 — full £99 refund` in the body, and `OPEN` in its own summary table. The same inconsistency affects `BD-001`, `BD-008` and `BD-010`, and the summary omits `BD-011…019` entirely |
| **Interpretations** | (a) The body is current and the summary is stale; (b) the summary is current and the body is aspirational |
| **Recommendation** | **(a)** — the bodies carry dates and reasoning; the summary is evidently unmaintained |
| **Impact if wrong** | Refund automation and the secondary-reservation rules are built on a status nobody agreed |
| **Dependency** | Blocks the refund module |
| **Approval** | **ANSWERED** — eligibility 2026-12-11: only the £99 is refundable (`BD-004`). Status 2026-12-28 (`MD-21`): Stripe is the source of truth; a refund is *Succeeded* only when Stripe confirms it, and pending and failed stay distinguishable |

### Q-005 — Exactly which records does the four-year retention cover?

| | |
|---|---|
| **Affected** | `SR-H-02`, `ADR-076`, `SECURITY_DESIGN` §11.1 |
| **Why it is needed** | `ADR-076` names status history, change log and vehicle audit events. "Related data" in the notes could also include stored documents, generated documents and customer contacts |
| **Interpretations** | (a) The three history/audit tables only; (b) those plus documents attached to the vehicle; (c) those plus the customer record linked to the sale |
| **Recommendation** | **(b)** — documents are evidence of the transaction and are already retained "life of vehicle + 1 year", which is longer, so no conflict |
| **Impact if wrong** | Either an audit gap (records deleted too early) or a data-protection exposure (kept without basis) |
| **Dependency** | `Q-010` |
| **Approval** | **OPEN** — director |

### Q-006 — The full role list, and which roles are needed at go-live

| | |
|---|---|
| **Affected** | `SR-A-01`, `SR-A-08`, `SECURITY_DESIGN` §4.3 |
| **Why it is needed** | The code models **9** roles, the legacy system has **23** privilege sets, and five documents claim **28**. The client has said more roles will follow with screenshots |
| **Interpretations** | (a) The 9 cover every job function (mapping the 23); (b) several of the 23 are genuinely distinct and must be seeded before go-live; (c) the 28-name list is authoritative |
| **Recommendation** | **(a) with (b) as exceptions** — map the 23 onto the 9, seed only the ones that carry a distinct grant set, and keep roles data-driven so the rest are a configuration change |
| **Impact if wrong** | Too few roles forces permission sharing between job functions; too many inflates the permission matrix and the test surface |
| **Dependency** | Screenshots and the 28-name list from the client |
| **Approval** | **ANSWERED 2026-12-10** — the nine modelled roles stand; **Sales Controller is a role equivalent to Sales Manager** with a subset of its permissions, and some settings remain Sales-Manager-only. The exact grant set is described later |

### Q-007 — Is "Quotation" a board stage, a document, or both?

| | |
|---|---|
| **Affected** | `SR-C-08`, `M-CRM-CONFIG` §3.0, `FR-NEWIN-010/011`, `NEWIN-R-20`, `PIPE-R-1` |
| **Why it is needed** | The seed stage `BOOKING_QUOTE` records that a quote conversation happened. The printable, versioned quote is a separate Deal Builder artefact, and `NEWIN-R-20` says a quote **creates no obligation** |
| **Interpretations** | (a) Stage only — a position on the board; (b) document only — the existing Deal Builder quote; (c) both, linked |
| **Recommendation** | **(c)** — the stage records progress, the document records what was offered, and a link makes the stage drillable. This does not change `NEWIN-R-20` |
| **Impact if wrong** | A stage with no artefact is unverifiable; an artefact with no stage is invisible on the board |
| **Dependency** | `Q-003` is unrelated; this can be answered independently |
| **Approval** | **ANSWERED 2026-12-09** |

**Answer — quotation is a document, not a stage.** It is produced by the **Deal Builder** feature and sent to
the customer while a sales team member is in communication with them. It can also be printed.

Recorded as `ADR-079`. The provisional stage `BOOKING_QUOTE` is renamed `BOOKING_VIEWING` ("Booking / Viewing")
and no longer implies a quotation; the quotation is the existing versioned Deal Builder artefact
(`FR-NEWIN-010/011`), sent through the communication channel. `NEWIN-R-20` still holds — a quotation is not a
sale and creates no obligation.

### Q-008 — Which command moves a vehicle to `SOLD`?

| | |
|---|---|
| **Affected** | `SR-B-02`, `TR-017`/`TR-018`, `PAY-R-28` |
| **Why it is needed** | `WORKFLOWS` says the **sale command** moves the vehicle to `SOLD` (TR-017/TR-018) and then TR-019 schedules delivery. `M-PAYMENT` PAY-R-28 says **full payment** moves it to `SOLD`. Two different triggers for one transition |
| **Interpretations** | (a) Sale agreement (`record-sale`) sets `SOLD`; payment status is orthogonal; (b) full settlement sets `SOLD`; (c) `SOLD` at agreement, `DELIVERED` at handover — which is what `WORKFLOWS` already says |
| **Recommendation** | **(a)/(c)** — `WORKFLOWS` is the owning document for lifecycle, and the sale/payment distinction already exists as `payment_status` |
| **Impact if wrong** | The lifecycle and the payment module disagree; a sale could be "sold but not sold" |
| **Dependency** | `Q-003`, `BD-011` |
| **Approval** | **OPEN** — client / accountant |

### Q-009 — Is a reservation hold two days or seven?

| | |
|---|---|
| **Affected** | `SR-B-04`, `BOOK-R-1`, `FR-LIFE-005`, `OD-BOOK-2`, `OD-003` |
| **Why it is needed** | `M-BOOKING` says a reservation holds the car for **two days**. `FR-LIFE-005` and the seeded setting say **seven**. Both are normative documents |
| **Interpretations** | (a) Two days, with a manager extension; (b) seven days; (c) configurable, with the client choosing the default |
| **Recommendation** | **(c) with a two-day default** — it is already a setting, so only the default is in dispute |
| **Impact if wrong** | Every reservation expiry and every queue promotion fires at the wrong time |
| **Dependency** | `Q-011` |
| **Approval** | **ANSWERED 2026-12-09** |

**Answer.** **Two days at the £99 reservation**, which sets `RESERVED`. The hold extends when the customer pays
a further **£401** — making the £500 total — **and signs an order form**; that is the `DEPOSIT` status and it is
**non-refundable**.

So the two figures are not in conflict: `BOOK-R-1`'s two days and `FR-LIFE-005`'s seven days describe different
stages. Recorded as `ADR-081`; `FR-LIFE-005` must be rewritten to state the two-stage hold rather than a single
"configured period".

### Q-010 — Does four years satisfy the dealership's legal and accounting obligations?

| | |
|---|---|
| **Affected** | `SR-H-01`, `SR-H-04`, `SR-H-07`, `ADR-076`, `OD-006` |
| **Why it is needed** | **No UK statute is cited anywhere in the repository** for any retention period. `ADR-076` now sets four years for vehicle history, but the general audit period is six, and vehicle audit rows would be deleted two years earlier |
| **Interpretations** | (a) Four years is sufficient and the audit period may be reduced for vehicle rows; (b) vehicle rows must follow the general six; (c) a different period applies to financial records |
| **Recommendation** | **(b) until the accountant says otherwise** — the `ADR-076` text already states that no purge may shorten an audit row below six years until this is answered |
| **Impact if wrong** | Deleting evidence HMRC expects, or retaining personal data without a basis |
| **Dependency** | `OD-006` sign-off; the accountant already has an outstanding queue (`Q-003`, `OD-PAY-1`, `BD-012`) |
| **Approval** | **OPEN** — accountant and director |

### Q-011 — May a vehicle carry more than one active reservation?

| | |
|---|---|
| **Affected** | `SR-B-04`, `FR-LIFE-004`, `WORKFLOWS` TR-014, `ADR-055`, `ADR-062`, `FR-CRM-025/026` |
| **Why it is needed** | `FR-LIFE-004` says "at most one active reservation", and the TR-014 guard refuses a second. `ADR-062` replaces this with a **dated queue** where position 1 holds the car and 2..n wait. The single-holder rule was never withdrawn from the requirements |
| **Interpretations** | (a) Queue — many reservations, position 1 holds; (b) one active reservation only |
| **Recommendation** | **(a)** — it is the later decision and the client described first-come-first-served queueing explicitly |
| **Impact if wrong** | Either the queue cannot exist, or a second customer is told they may have a car that is already held |
| **Dependency** | `Q-009` |
| **Approval** | **ANSWERED 2026-12-09 — yes** |

**Answer.** **Yes** — more than one customer may reserve the same vehicle; the queue model in `ADR-062`
stands, with position 1 holding the car. `FR-LIFE-004` and the TR-014 guard text must be corrected to "position
1 is unique per vehicle" (`DD-03`).

### Q-012 — What pipeline reporting is wanted?

| | |
|---|---|
| **Affected** | `SR-G-03`, `SR-G-07` |
| **Why it is needed** | `M-METRICS` §2.4 is titled "CRM and pipeline" but defines **no** stage, pipeline-value, velocity or win-rate metric. There is no funnel report |
| **Interpretations** | (a) conversion by source only (already specified); (b) plus deals-by-stage and pipeline value; (c) plus stage ageing, velocity and win rate |
| **Recommendation** | **(b)** at launch — it uses the stage configuration and the stage history that already exist |
| **Impact if wrong** | Management cannot see the pipeline they described wanting |
| **Dependency** | `OD-CFG-2` (probability), `OD-CFG-3` (rotting) |
| **Approval** | **ANSWERED 2026-12-10** — for initial development, a **report table filterable by any parameter, downloadable as PDF**; individual report definitions follow later |

### Q-013 — Are "financial adjustments" a thing?

| | |
|---|---|
| **Affected** | `SR-E-06`, `PAY-R-10` |
| **Why it is needed** | The notes ask for financial adjustments. The specification deliberately models **deductions as lines**, not adjustments (`PAY-R-10`), and has no journal or adjustment concept |
| **Interpretations** | (a) Deduction lines already are the mechanism; (b) a manual adjustment entry with reason and approval; (c) an accounting-side concern, out of scope |
| **Recommendation** | **(a) with (c)** — no new concept until the accountant says the books need one |
| **Impact if wrong** | An adjustment mechanism that bypasses the line-level audit trail |
| **Dependency** | `Q-003` |
| **Approval** | **OPEN** — accountant |

### Q-014 — Which financial reports?

| | |
|---|---|
| **Affected** | `SR-E-08`, `FR-RPT-002` |
| **Why it is needed** | The report catalogue is eight **operational** reports. There is no P&L, VAT return, margin report by period, or ledger export, and `FR-FIN-*` is cited by eight parity rows but **defined nowhere** |
| **Interpretations** | (a) The accountant produces all financial reports externally from an export; (b) the platform must produce a margin/profit report and a VAT summary; (c) full financial statements |
| **Recommendation** | **(b)** — a sold-vehicles margin report and a VAT-period summary are directly computable from the snapshots the model already stores; full statements belong to the accountant |
| **Impact if wrong** | Either a missing management report or a second set of books |
| **Dependency** | `Q-003`, `BD-012` |
| **Approval** | **OPEN** — accountant and director |

### Q-015 — Employee and assignment reporting: what is actually wanted?

| | |
|---|---|
| **Affected** | `SR-G-02`, `SR-G-04` |
| **Why it is needed** | No per-employee sales report, no assignment report, and no metric keyed on a user exists. Only attribution columns and "lead response time" |
| **Interpretations** | (a) Sales by salesperson for a period; (b) plus leads received/assigned/converted per person; (c) plus fairness/load balancing |
| **Recommendation** | **(b)** — it answers both the sales and the assignment questions from data the model already holds (`sales.salesperson_user_id`, `lead_assignments`) |
| **Impact if wrong** | A report nobody trusts, or a per-person ranking the business did not ask for |
| **Dependency** | `Q-002` (team), `Q-016` (performance) |
| **Approval** | **DEFERRED 2026-12-10** — report definitions follow with `Q-012` |

### Q-016 — What does "employee performance" mean, and is it wanted?

| | |
|---|---|
| **Affected** | `SR-G-06` |
| **Why it is needed** | There is no target, quota, attainment, ranking or leaderboard anywhere in the specification. `OD-MET-4` already asks whether targets exist |
| **Interpretations** | (a) Actuals only, per employee, no targets; (b) targets and attainment; (c) ranking/leaderboard |
| **Recommendation** | **(a)** at launch. Targets and ranking are a management policy with employment implications and should be a deliberate decision, not an inferred feature |
| **Impact if wrong** | A ranking becomes a de-facto performance-management tool that nobody designed or approved |
| **Dependency** | `Q-015`, `OD-MET-4` |
| **Approval** | **DEFERRED 2026-12-10** — report definitions follow with `Q-012` |

### Q-017 — What exactly is the gate-pass barcode, and how does it work?

| | |
|---|---|
| **Affected** | `SR-E-10` (new), `ADR-077`, vehicle release, gate/security |
| **Why it is needed** | The client introduced it with the invoice decision: *"after the invoice generates it creates a barcode to check at gates to clear the car from the yard or pass the barricade or gate."* Nothing in the specification models vehicle release, gate checks, scanning or offline operation |
| **Interpretations** | (a) The barcode encodes the **sale or invoice reference**, scanned by a gate device against the live record; (b) it encodes the **vehicle VRM**; (c) it is a **one-time pass token** with an expiry, so a reprinted barcode cannot release a second car |
| **Recommendation** | **(a) plus (c)** — the barcode carries an opaque, single-use pass token tied to the invoice and vehicle, with an expiry and a recorded scan. That prevents the obvious abuse: a photographed barcode reused to move another car |
| **Impact if wrong** | Either the gate cannot verify anything meaningful, or a copied barcode releases a car that is not paid for |
| **Dependency** | `Q-003` (invoice), and a decision on what device scans it (the mobile apps already exist in `M-MOBILE`) |
| **Approval** | **OPEN** — client, plus a short design pass |

### Q-018 — Which report is "the" report, and who may see each?

| | |
|---|---|
| **Affected** | `SR-G-11…15`, `Q-012`, `Q-015`, `Q-016`, `OD-MET-3` |
| **Why it is needed** | `Q-001` established that reporting is a cross-module capability and named the areas. It did not fix each report's columns, filters or audience — and `OD-MET-3` already asks which metrics a manager may see versus a director |
| **Interpretations** | (a) Build a generic report runner over existing views with a fixed catalogue; (b) build each named report individually; (c) generic runner first, named reports as saved configurations of it |
| **Recommendation** | **(c)** — the report runner, export rules and field gating already exist as requirements; the named reports become configuration, not code |
| **Impact if wrong** | Either a bespoke screen per report, or a runner nobody can find the report in |
| **Dependency** | `OD-MET-3`, `Q-012` |
| **Approval** | **OPEN** — client |

### Q-019 — Which SMS provider, and is it the same account as the due-in flow?

| | |
|---|---|
| **Affected** | `SR-C-12`, `M-CRM-AUTOMATION` §2.2 |
| **Why it is needed** | Stage automations send SMS. Twilio is used by the legacy due-in flow; no provider account or sender ID has been confirmed for CRM |
| **Interpretations** | (a) reuse the due-in Twilio account; (b) a separate CRM sender; (c) the provider is configuration behind one adapter |
| **Recommendation** | **(c) with (a)** — one SMS adapter, configured per tenant, defaulting to the existing account |
| **Approval** | **OPEN** — client |

### Q-020 — Is the placeholder whitelist complete?

| | |
|---|---|
| **Affected** | `SR-C-12`, `M-CRM-AUTOMATION` §2.3 |
| **Why it is needed** | The seven placeholders were inferred from the client's `[customer_name]` example. A missing one means the manager cannot write the message they want; an extra one means rendering can fail |
| **Interpretations** | (a) the seven listed are enough; (b) add vehicle price; (c) add stage/days for customer-facing messages |
| **Recommendation** | **(a)**, with a rule that adding a placeholder later is a code change, not a template edit |
| **Approval** | **OPEN** — client |

### Q-021 — Where does the stage-breach alert go, and how often?

| | |
|---|---|
| **Affected** | `SR-C-13`, `AGE-R-6` |
| **Why it is needed** | The alert currently defaults to in-app. The client named manager, controller and admin as recipients but not the channel |
| **Interpretations** | (a) in-app only; (b) in-app plus a daily email digest; (c) in-app plus an immediate email per breach |
| **Recommendation** | **(b)** — immediate in-app, one digest to avoid alert fatigue |
| **Approval** | **OPEN** — client |

### Q-022 — May anyone other than `crm.configure` edit templates?

| | |
|---|---|
| **Affected** | `SR-C-12`, `M-CRM-AUTOMATION` §2.5 |
| **Why it is needed** | Templates reach customers. If a controller can edit them, a typo is customer-visible |
| **Interpretations** | (a) `crm.configure` only; (b) controllers and above; (c) per-template ownership |
| **Recommendation** | **(a)** — the same capability that governs stages governs the words sent from them |
| **Approval** | **OPEN** — client |

### Q-023 — Which capability governs sending a message to a customer?

| | |
|---|---|
| **Affected** | `SR-C-12`, `M-CRM-AUTOMATION` §2.5 |
| **Why it is needed** | `crm.manage_activity` covers activities, not outbound customer messages. The 44-code catalog has no send capability |
| **Interpretations** | (a) reuse `crm.manage_activity`; (b) add `crm.send_message` with a documented grant set |
| **Recommendation** | **(b)** — sending to a customer is a distinct, auditable act; the catalog change is one migration plus matrix tests |
| **Approval** | **OPEN** — client / security. **Until answered the build gates sending on `crm.manage_activity`** |

### Q-024 — Where does an email signature live, and is it shared?

| | |
|---|---|
| **Affected** | `SR-C-14`, `CRM-R-115` |
| **Why it is needed** | The composer shows a signature block. It could be per user, per team or per dealership, and it may contain job titles |
| **Interpretations** | (a) per user, editable in their profile; (b) per team; (c) one dealership signature with the rep's name merged in |
| **Recommendation** | **(a)** — the mail goes from the rep's address, so the signature should be theirs; a shared block follows when teams are managed |
| **Approval** | **ANSWERED 2026-12-10** |

**Answer — the signature belongs to the user.** Each salesperson's signature is theirs, held on their profile and
editable there (`CRM-R-115`). It follows the sender address: mail goes from the rep's address, so the block
under it is the rep's. A shared or dealership-level signature would put one person's name on another's mail.

### Q-025 — What fills the Invoices tab on a lead?

| | |
|---|---|
| **Affected** | `SR-C-14`, `CRM-R-112`, `CRM-R-117…120` |
| **Why it is needed** | The history tabs include Invoices, but invoicing is a later module (`ADR-077`) and no invoice entity exists yet |
| **Interpretations** | (a) hide the tab until invoicing exists; (b) show quotations only; (c) show documents of type INVOICE |
| **Recommendation** | **(a)** — an empty tab implies a feature that is not there |
| **Approval** | **ANSWERED 2026-12-10** |

**Answer — show the car and the customer, let the amounts be typed, and generate a PDF.** The tab shows the
**vehicle VRM** and the **customer details** from the lead, plus three editable fields — **vehicle price**,
**total deposit** and **total due** — and a **Generate PDF** action.

Recorded as `ADR-090`. The tab is a **provisional payment summary**, clearly labelled: it is not the statutory
invoice, which still requires a zero balance and the payment module (`ADR-077`, `ADR-060`). The typed amounts are
an explicit, attributed exception to "prices come from inventory", and they become read-only once the statutory
invoice exists (`Q-044`).

### Q-044 — When do the provisional invoice fields stop being typed?

| | |
|---|---|
| **Affected** | `CRM-R-118`, `ADR-090`, `ADR-077` |
| **Why it is needed** | The tab exists to unblock the sales team now. Without a defined hand-over, typed figures and computed figures will both exist and disagree — the exact defect the VAT model was corrected for |
| **Interpretations** | (a) when the payment module lands, the fields become read-only and computed; (b) both exist with the typed value marked "manual"; (c) the tab is retired entirely |
| **Recommendation** | **(a)** — one figure, one source; the provisional tab is a bridge, not a second pricing path |
| **Impact if wrong** | A salesperson quotes one number and the system reports another |
| **Dependency** | `ADR-077`, `ADR-060`, `BD-011` |
| **Approval** | **ANSWERED 2026-12-10** |

**Answer — the fields lock when the mandatory set is complete.** The provisional document may be edited until
its **mandatory fields** are filled: customer name, address, phone, **vehicle price** and **due date** (and the
deposit/due figures). Once those are present and the document is generated, the amounts become **read-only**;
a later change is a new version, not an edit (`CRM-R-121`).

**Why this is the right shape.** A typed figure that can change after the customer has been given a PDF is worse
than no figure at all — the two documents disagree and nobody knows which is current. Locking on completion
makes the document a record rather than a draft.

**What this does not settle:** the *statutory* invoice still replaces these typed amounts with computed ones
when the payment module lands (`ADR-077`, `ADR-060`). That hand-over is a build task under `ADR-090`, not an
open question.

---

## 3. Acquisition and engagement questions (2026-12-10)

Raised by the lead-acquisition and engagement requirements
([M-LEAD-ACQUISITION](../product/modules/M-LEAD-ACQUISITION.md),
[M-CRM-ENGAGEMENT](../product/modules/M-CRM-ENGAGEMENT.md)). Categories are deliberate: a **business** question
waits for the client, an **external API** question waits for provider documentation, a **technical** question is
ours to investigate with the client's infrastructure, and a **blocked** item cannot progress at all yet.

| ID | Question | Category | Priority | Owner | Status | Related |
|---|---|---|---|---|---|---|
| `Q-026` | Is an Auto Trader "deal" the same object as a CARGEM lead, or a different entity? | Business decision | High | Client | **ANSWERED 2026-12-11** — a **deal** is a lead whose life cycle is complete and the customer has **purchased** the vehicle. It is stored separately and keeps the count of leads that produced it, so the best-selling product can be seen. Narrows `Q-073` | `FR-CRM-052`, `ACQ-R-2` |
| `Q-027` | Which of the desired lead fields does each provider actually return? | External API confirmation | High | Client → provider | **BLOCKED** (no API docs) | `FR-CRM-052` |
| `Q-028` | Can the message body be retrieved, and by which mechanism — list, detail endpoint, or conversation reference? | External API confirmation | High | Client → provider | **ANSWERED 2026-12-11 (refined)** — where the provider includes the message, it comes from the API **or the email body**; it is scraped into the **initial conversation** field and reflected in the activity list. The 2026-12-10 API answer stands where an API exists | `FR-CRM-052`, `ACQ-R-4` |
| `Q-029` | Do telephone enquiries expose customer details, or only a tracking number? | External API confirmation | High | Client → provider | **ANSWERED 2026-12-11, supersedes 2026-12-10** — telephone leads expose **only the telephone number**; the profile is created from it. The earlier "retrieve both" answer is withdrawn | `ACQ-R-6…7` |
| `Q-030` | Which endpoints expose buying signals, and is the intent score available? | External API confirmation | Medium | Client → provider | **BLOCKED 2026-12-11** — the client ties buying intelligence to **deposit paid and all dues paid**, not to an endpoint. Which endpoint exposes it remains unknown | `FR-CRM-053` |
| `Q-031` | Are advert metrics on a separate endpoint, and what period do they describe? | External API confirmation | Low | Client → provider | **ANSWERED 2026-12-11** — fetch **all** the metrics and attach them to the vehicle later | `FR-CRM-060` |
| `Q-032` | How much history is available on first connection — days, months, or all? | External API confirmation | Medium | Client → provider | **ANSWERED 2026-12-11** — **all** history with that customer | `ACQ-R-23` |
| `Q-033` | Does either provider support webhooks, and with what signature scheme? | Technical investigation | Medium | Engineering + client | **OPEN** | `ACQ-R-22` |
| `Q-034` | How are duplicate customers reviewed — who merges, and what evidence is shown? | Business decision | High | Client | **ANSWERED 2026-12-10** — match on **phone or email**; the profile is unique, so a known customer gets the new vehicle interest and **no second profile**. Confirmed again 2026-12-11: multiple phones and emails are allowed, duplicates are not | `FR-CRM-057`, `ENG-R-1…6` |
| `Q-035` | Which telephony system runs the central number, and which integration path does it support (PBX, SIP, CTI, provider API)? | Technical investigation | High | Client + telephony provider | **DEFERRED 2026-12-11** — client: *"no need now"* | `FR-CRM-058` |
| `Q-036` | Can call recordings be retrieved by API, and with what identifiers? | External API confirmation | Medium | Client → provider | **DEFERRED 2026-12-11** — client: *"no need now"* | `FR-CRM-059` |
| `Q-037` | What is the lawful basis and retention period for recordings linked to a customer profile? | Business decision | High | Director + DPO | **DEFERRED 2026-12-11** — not applicable in this phase | `FR-CRM-059`, `ENG-R-48…50` |
| `Q-038` | What follow-up interval applies per stage, and after how many nudges does it escalate? | Business decision | Medium | Client | **ANSWERED 2026-12-29** — 48 clock hours for every stage, the managers after two missed nudges (`ADR-150`) | `FR-CRM-054`, `ENG-R-20…24` |
| `Q-039` | What weights and score threshold should stock matching seed with? | Business decision | Medium | Client | **OPEN** | `FR-CRM-056`, `ENG-R-36…42` |
| `Q-040` | When a lost customer re-engages, is that a new lead or a reactivation of the lost one? | Business decision | Medium | Client | **ANSWERED 2026-12-10** — **a new lead**; the previous details remain and are visible in the activity timeline | `ENG-R-32`, `ACQ-R-20` |
| `Q-041` | Who may override a suppressed stock match, and is it manager-only? | Business decision | Low | Client | **ANSWERED 2026-12-10** — **manager and admin** | `ENG-R-40` |
| `Q-042` | When a salesperson leaves, do their open leads go to the manager, the team, or the customer's original owner? | Business decision | High | Client | **ANSWERED 2026-12-10** — the **admin or sales manager transfers them from settings**, assigning a new salesperson; transfer is configuration | `ENG-R-18` |
| `Q-043` | Which line manager receives an escalated nudge, and is it in-app only? | Business decision | Low | Client | **ANSWERED 2026-12-10** — **sales manager, sales controller and admin**, for every nudge | `ENG-R-24` |

**Already resolved by existing decisions, recorded here so they are not re-asked:** adapters behind one gateway
(`ADR-069`), source survives later contact (`FR-INT-018`), never auto-merge customers (`FR-LEAD-008`), Lost is
terminal (`ADR-082`), provider intelligence kept distinct (`ADR-088`), lost leads never auto-contacted
(`ADR-089`).

---

## 4. Workflow review questions (2026-12-10)

These 18 questions come from [WORKFLOW_REVIEW_2026-12-10](./WORKFLOW_REVIEW_2026-12-10.md), which reconciles
the client's full business operation against the specification. They are **new**; none duplicates `Q-001…Q-044`.
The blocking ones still open are `Q-045`, `Q-046` and `Q-059` (`Q-055` was answered 2026-12-28).

| ID | Question | Category | Priority | Owner | Status | Related |
|---|---|---|---|---|---|---|
| `Q-045` | Is WIP valued at **committed** (ordered) cost, **incurred** cost, or both side by side? | Business decision | High | Client + accountant | **OPEN** | `NEWIN-R-71a…f`, `ERD` §5.4 |
| `Q-046` | With outstanding finance, is settlement a **cost line on the vehicle**, a **separate payment**, or both? | Business decision | High | Client + accountant | **OPEN** | `OD-DUE-5`, `DUE-R-*` |
| `Q-047` | Must MOT be valid **before reservation**, before **deposit**, or only before handover? | Business decision | High | Client | **OPEN** | `MS-R2`, publication gate |
| `Q-048` | What OCR confidence threshold applies, and must **every** extracted field be confirmed by a human? | Business decision | High | Client | **OPEN** | `M-DUE_IN` OCR, `§6.4` |
| `Q-049` | Confirm SMS is **disabled at launch** while templates remain configured. | Scope confirmation | Low | Client | **OPEN** | `M-CRM-AUTOMATION`, `Q-019` |
| `Q-050` | WhatsApp: Cloud API, Business app, or click-to-chat only? | Technical investigation | Medium | Client + provider | **ANSWERED 2026-12-15 09:22** — WhatsApp **Cloud API**. Needs the Meta business details and a public webhook address (hosting, `OD-009`) | `ENG-R-*`, `Q-019` |
| `Q-051` | Which vehicle-lookup API (DVLA VES, HPI, CAP) and at what cost? | Technical investigation | Medium | Client | **OPEN** | `DUE-R-*` |
| `Q-052` | Is in-transit tracking **manual**, provider-fed, or out of scope? | Business decision | Low | Client | **OPEN** | `M-TRANSPORT` |
| `Q-053` | What tolerance makes a delivery **overdue**? | Business decision | Medium | Client | **OPEN** | `M-TRANSPORT` |
| `Q-054` | Does "allocated" mean a distinct parts state, or assignment to a task? | Business decision | High | Client + workshop | **OPEN** | `NEWIN-R-71…71f` |
| `Q-055` | Is Hot/Warm/Cold set **manually**, derived from activity, or imported from the provider? | Business decision | Medium | Client | **ANSWERED 2026-12-28** (`MD-18`) — worked out from the lead's activity, with manual marking kept; thresholds proposed, awaiting approval | `ADR-088`, `FR-CRM-053` |
| `Q-056` | Who may **set or change a selling price**, and is a second approver required? | Business decision | High | Client | **OPEN** | `SECURITY_DESIGN`, `MS-R2` |
| `Q-057` | Are body repairs and alloy refurb **subcontracted** (supplier invoice) or internal labour? | Business decision | Medium | Client | **OPEN** | `M-WORKSHOP`, `NEWIN-R-*` |
| `Q-058` | Is a **viewing** recorded as an activity only, or does it need its own record and report? | Business decision | Medium | Client | **ANSWERED 2026-12-28** (`MD-20`) — its own record and its own report | `WORKFLOWS` §4, `M-CRM-ACTIVITIES` |
| `Q-059` | Is a **business customer** a company record with its own history, or a person with a company-name field? | Business decision | High | Client | **OPEN** | `ENG-R-9…12`, ERD `customers` |
| `Q-060` | How is **preparation priority** ordered when two reservations compete? | Business decision | Medium | Client + workshop | **OPEN** | `ADR-081`, `M-NEW_IN` |
| `Q-061` | What is the **funding settlement deadline** rule — days from purchase, or per funder? | Business decision | High | Client + accountant | **OPEN** | funding tables, `M-FINANCE` |
| `Q-062` | AI assistant: corpus, out-of-hours behaviour, escalation route, and may it quote a price? | Business decision + architecture | Low | Client + Director | **OPEN** | `ai` module, `OD-009` |

**Not asked again, because a decision already answers them:** invoicing conditions and gate pass (`ADR-077`),
hold amounts (`ADR-081`), quotation form (`ADR-079`), reporting scope (`ADR-080`), retention (`ADR-076`),
lost-lead matching (`ADR-089`), match override (`Q-041`), leaver transfer (`Q-042`), escalation recipients
(`Q-043`).

---

## 4a. Email-first acquisition questions (2026-12-10)

The client confirmed that **only Auto Trader exposes an API**; the other six sources deliver to
`sales@cargem.co.uk` (`ADR-091`). Email parsing cannot be built from a description — it needs the mailbox and
one real message per source. These six questions are the complete unblocking set.

| ID | Question | Category | Priority | Owner | Status | Related |
|---|---|---|---|---|---|---|
| `Q-063` | Which mailbox provider and authentication serves `sales@cargem.co.uk` — Microsoft 365/Graph, Google Workspace, or IMAP? | Technical investigation | High | Client + IT | **ANSWERED 2026-12-10** — **Microsoft 365, read through Graph** | `INT-R-19`, `OD-INT-2` |
| `Q-064` | Do we read the **live shared inbox**, or does a forwarding rule feed a dedicated address (e.g. `leads@`)? | Business / data protection | High | Client + DPO | **ANSWERED 2026-12-10** — read **`sales@cargem.co.uk` directly**, used **only to fetch leads**. Replies are sent from the assigned salesperson's address (`ADR-085`) | `INT-R-19`, `INT-R-36` |
| `Q-065` | Can you supply **one real message per source** — Auto Trader, CarGurus, AA, Carwow, Cazoo, eBay Motors Group, ClickDealer (one per form) — including any with attachments? | Evidence | Critical | Client | **PARTLY ANSWERED 2026-12-15 09:22** — nine real samples for six sources (Auto Trader, CarGurus ×2, Carwow ×2, Cazoo, eBay Motors Group, ClickDealer ×2); formats in `docs/legacy/reference/LEAD_EMAIL_FORMATS_2026-12-15.md`, raw files kept outside Git. **AA still needed** | `INT-R-34`, `ACQ-R-26` |
| `Q-066` | For Auto Trader, do we use the **API only**, the **email only**, or **both with dedupe**? | Business decision | High | Client | **OPEN** | `INT-R-35`, `FR-INT-028` |
| `Q-067` | How long are raw sales emails and their attachments retained, and on what lawful basis? | Business / legal | High | Director + DPO | **OPEN** | `INT-R-21`, `ADR-076` |
| `Q-068` | Who triages the `NEEDS_REVIEW` queue (unrecognised format or incomplete message), and within what time? | Business decision | Medium | Client | **ANSWERED 2026-12-28** (`MD-19`) — Sales Manager, Sales Controller or System Admin; the system clears what is left after 7 days (reading to confirm, `C-5`) | `INT-R-20`, `INT-R-22` |
| `Q-069` | When a known customer emails about a vehicle **they already have an open lead for**, does "discard" mean no new lead (message archived on the existing lead) or deleting the message entirely? | Business decision / data protection | High | Client | **ANSWERED 2026-12-10** — **do nothing**: the duplicate lead is **not inserted**. The customer already exists and is not duplicated. A new enquiry about a **different** vehicle is a new lead | `INT-R-39`, `LI-R-13` |
| `Q-070` | Which authentication model for the third-party lead API — hashed API keys per client, or OAuth2 client credentials? | Security decision | High | Client + Engineering | **ANSWERED 2026-12-10** — **API keys** (`ADR-092`) | `ADR-092`, `M-LEAD-INTAKE-API` |

**`Q-065` is the builder.** `Q-063` and `Q-064` connect the mailbox; the six parsers cannot be written without
real messages, and inventing formats would produce code that looks finished and fails on the first live lead.

**What this unblocks:** of the six questions, `Q-063` and `Q-064` connect the mailbox; `Q-065` enables the
parsers; `Q-066` settles the Auto Trader duplicate rule. `Q-067` and `Q-068` can follow without blocking the
first build.

---

## 4b. CRM module questions (2026-12-11)

From [CRM_MODULE_PLAN_2026-12-11](./CRM_MODULE_PLAN_2026-12-11.md). Existing `Q-037`, `Q-038` and `Q-039`
keep their IDs and status; these seven are new.

| ID | Question | Category | Priority | Owner | Status | Related |
|---|---|---|---|---|---|---|
| `Q-071` | What is the Receptionist's exact grant set, and does the role exist per site? | Security / business | High | Client + Director | **ANSWERED 2026-12-11** — `MD-03`: create walk-in customers, schedule/reschedule viewings, view authorised contact history; **no** lead create/assign, no deals/invoices/payments. Role is per dealership, not per site | `FR-CRM-061`, `FR-CRM-062` |
| `Q-072` | May a Controller see another team's **aggregate performance only**, or staff-level rows too? Customer data is excluded either way. | Business / security | High | Client | **ANSWERED 2026-12-11 — superseded by `MD-02`**: a Controller may read customer records outside their team **within the dealership**, view all teams, assign/reassign and manage team membership; no cash entry | `FR-CRM-064`, `MD-02` |
| `Q-073` | Which single event converts a lead to a deal — deposit, zero balance, handover or Won — and can a lead have more than one deal? | Business | High | Client + Director | **ANSWERED 2026-12-14 16:33 (first half)** — a lead becomes a deal when the customer has paid a deposit, bought the car and **nothing is left to pay** (zero balance). The deal is stored in its own table. A link between leads and inventory vehicles is kept, so admins and managers can see how many leads each car or kind of car attracted and use that for purchasing decisions (planned as `lead_vehicles`, ERD §6.1a; consistent with `Q-026`). Whether one lead can have more than one deal was not answered: `Q-080` | `FR-CRM-066`, `ADR-071` |
| `Q-074` | Is the two-day viewing gap calendar days, business days or 48 hours, and measured from the viewing date or the booking date? | Business | High | Client | **ANSWERED 2026-12-28** (`MD-20`) — counted in hours, so 48 hours; a warning, measured between the two starts (`ADR-150`, 2026-12-29) | `FR-CRM-065`, `ADR-052` |
| `Q-075` | Does the performance matrix count leads **currently** in a stage or leads that **ever reached** it? | Business / reporting | High | Client | **ANSWERED for the 2026-12-16 analytics brief: currently in** (`ADR-108`) | `FR-CRM-068`, `M-METRICS` |
| `Q-076` | Is a single `full_name` fallback acceptable, or must title and middle name always be captured? | Business | Medium | Client | **OPEN** | `FR-CRM-063` |
| `Q-077` | In weighted round-robin, does source weight change **eligibility order** or only **frequency**, and what happens when eligible staff run out? | Business | High | Client + Sales Manager | **ANSWERED 2026-12-14 16:33** — each source carries a weight (its importance). Weight changes the **order**, not the frequency: higher-weight leads are assigned first, and leads of the same weight are shared round-robin among the sales team. When nobody eligible is left, assignment stops and the leads wait unassigned. The dispatcher checks for waiting and incoming leads **every 10 minutes**, until a manager stops automatic assignment. Details still open: `Q-081` | `ADR-053`, `US-CRM-045` |
| `Q-078` | How do the client's vehicle labels — New-In, Due-In, In Stock, Reserved, Purchase, Sold, Handover — map to the 17-value lifecycle? Is "Purchase" a status, and is "Handover" `DELIVERED`? | Business | High | Client | **ANSWERED 2026-12-11** — **keep the stages as described**. The seven labels are the operational stage list; they remain a display layer over the 17-value enum, and no status value or transition changes | `OD-NEWIN-1`, `WORKFLOWS` §2 |
| `Q-079` | Is the 48-hour lead review rule approved? If so, what counts as inactivity, is the interval clock or business hours, and who is notified? | Business | Medium | Client | **ANSWERED 2026-12-28** (`MD-07`) — approved 2026-12-17: inactivity = no reservation or deposit, management notified, no automatic reassignment. The 48 hours count business hours, and an email is sent too. Built so far as `ADR-118` with clock hours and in-app notice only; the definition of business hours is `C-6` | `MD-07` |
| `Q-080` | Can one lead produce more than one deal (e.g. the same customer comes back and buys a second car from the same enquiry), or does a second purchase always need a new lead? | Business | High | Client | **ANSWERED 2026-12-14 16:41** — no: a second purchase always needs a new lead. One lead produces at most one deal | `FR-CRM-066`, `Q-073` |
| `Q-081` | Weighted round-robin details: (a) who counts as eligible (role, on shift today, not on holiday, a maximum number of open leads?); (b) do "similar" weights mean exactly equal weights, or bands (e.g. 1–3, 4–6, 7–10)?; (c) is "the manager stops the procedure" the existing on/off setting for automatic assignment (`MD-06`)? | Business | High | Client + Sales Manager | **ANSWERED 2026-12-14 16:41** — (a) eligible = sales role only, working today, not on holiday, and below a maximum of open leads per user (15 by default, configurable by an administrator); (b) exactly equal weights, no bands; (c) yes, the existing on/off setting for automatic assignment (`MD-06`). **2026-12-15 09:12:** until HR exists, a placeholder eligibility flag (true for everyone) replaces the rota and holiday checks | `ADR-053`, `MD-06`, `Q-077` |

---

## 5. Summary

| Status | Count | Questions |
|---|---|---|
| ANSWERED | 40 | Q-001, Q-002, Q-003, **Q-004**, Q-006, Q-007, Q-009, Q-011, Q-012, Q-024, Q-025, Q-026, Q-028, Q-029, Q-031, Q-032, Q-034, Q-040, Q-041, Q-042, Q-043, Q-044, Q-050, **Q-055**, **Q-058**, Q-063, Q-064, **Q-068**, Q-069, Q-070, Q-071, Q-072, Q-073, **Q-074**, **Q-075**, Q-077, Q-078, **Q-079**, Q-080, Q-081 |
| OPEN | 32 | Q-005, Q-008, Q-010, Q-013, Q-014, Q-017…Q-023, Q-033, Q-039, **Q-045…Q-049**, **Q-051…Q-054**, **Q-056**, **Q-057**, **Q-059…Q-062**, **Q-066**, **Q-067**, **Q-076** |
| BLOCKED (external API or unknown infrastructure) | 2 | Q-027, Q-030 |
| DEFERRED | 6 | Q-015, Q-016, Q-035, Q-036, Q-037, Q-065 |
| **Total** | **81** | — |

**What the answers have settled so far:** reporting is a cross-module capability (`Q-001`); sales teams
exist and managers set them up (`Q-002`, replaced by `ADR-110`); the platform issues the invoice with a gate-pass barcode (`Q-003`); a quotation is a
document (`Q-007`); the hold is two-stage (`Q-009`); reservations queue (`Q-011`); the signature is the user's
(`Q-024`); the invoice tab is a provisional typed summary (`Q-025`); the message body **is** retrievable by API
(`Q-028`); telephone leads yield both tracking number and customer details where the API allows (`Q-029`);
customer identity is unique and matched on phone or email (`Q-034`); re-engagement is a **new lead** over the
same history (`Q-040`); match overrides are manager and admin (`Q-041`); a leaver's leads are transferred from
settings (`Q-042`); escalations go to sales manager, controller and admin (`Q-043`); and the provisional
invoice locks once its mandatory fields are complete (`Q-044`).

**What still gates the most work:** the conflicts `C-1…C-6` in MANAGEMENT_DECISIONS (2026-12-28), `Q-010`
(retention legal sign-off), `Q-017` (gate-pass mechanics — this is new build), and the accountant's batch
`Q-013`/`Q-014`. `Q-006` (role list) gates the Sales Controller needed by `Q-003`. From the workflow review,
**`Q-045`, `Q-046` and `Q-059` block the affected builds** (WIP, HPI settlement and the
business-customer model) — none of them blocks the CRM slice.

**Answer-owners by role:** client — Q-005, Q-006, Q-008, Q-012, Q-015, Q-016, Q-017, Q-018 ·
accountant — Q-010, Q-013, Q-014 (and the tax-point/presentation decisions `OD-VAT-1`, `OD-PAY-1`). The
accountant's queue should be sent as one conversation, alongside `BD-019` and `BD-012`.

*Version 1.0 · 2026-12-09 · owner: Product*
