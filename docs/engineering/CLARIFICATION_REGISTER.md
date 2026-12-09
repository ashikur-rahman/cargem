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
| **Approval** | **OPEN** — client / stock manager |

### Q-002 — Is a sales "team" a real Cargem concept today?

| | |
|---|---|
| **Affected** | `SR-C-03`, `SR-G-10`, `FR-ASGN-001/004`, `FR-CRM-007`, `ASSIGN-R-2/7`, `STAGE-R-3/5`, `OD-ASSIGN-1` |
| **Why it is needed** | Three requirement families assume a team — lead assignment, controller visibility, and stage scope `PERSONAL`/`TEAM`/`COMPANY`. There is **no `teams` table and no `team_id` column anywhere**, and no existing structure to map to |
| **Interpretations** | (a) Teams exist informally and can be modelled as a `teams` table with membership; (b) "team" means *everyone under a manager*, derivable from the role hierarchy with no new table; (c) teams do not exist and the distribution model is manager → salesperson only |
| **Recommendation** | **(b)** — it needs no schema and matches the manager → controller → representative hierarchy the client described. Promote to (a) only if a person can belong to more than one team |
| **Impact if wrong** | Assignment, team filtering and every per-team report change shape; a wrong choice is a migration, not a rename |
| **Dependency** | Blocks the whole distribution model; `OD-ASSIGN-1` is the same question |
| **Approval** | **OPEN** — client (already raised as one of the four outstanding questions) |

### Q-003 — Invoicing: external accounting system, or platform-issued invoice?

| | |
|---|---|
| **Affected** | `SR-E-01`, `SR-E-04`, `SR-E-05`, `SR-E-07`, `NG1`, `OD-002`, `ADR-060`, `M-PAYMENT`, `FR-PAY-001…013` |
| **Why it is needed** | Two documents state opposite positions. `PRODUCT_REQUIREMENTS` §3 NG1 and `OD-002` say the customer invoice **stays in the accounting system**. `ADR-060` and `M-PAYMENT` specify an **internal** invoice command with a zero-balance gate, immutability and a tax point. There is no invoice table and `invoice.create` is not in the 44-code catalog |
| **Interpretations** | (a) External only — the platform records the tax point and settlement, the accountant issues the document; (b) internal only — the platform issues and stores the invoice; (c) both — internal pre-invoice, external statutory invoice, linked by reference |
| **Recommendation** | **(a)**, which is what `NG1` and `OD-002` already say, with the zero-balance gate kept as a *business* rule that blocks the external invoice request. This preserves `ADR-060`'s arithmetic and removes the contradiction |
| **Impact if wrong** | If (b) or (c): an invoice entity, numbering, immutability, credit notes, a permission and a tax-point model are all added to scope, and the accountant's numbering series is duplicated |
| **Dependency** | `BD-019` (accounting treatment) and `OD-PAY-1` (tax point) are the same conversation |
| **Approval** | **OPEN** — accountant and director |

### Q-004 — Which `BD-004` refund status is current?

| | |
|---|---|
| **Affected** | `SR-C-*`, reservation refunds, `FR-PAY-016`, `CRM-R-64` |
| **Why it is needed** | `09-BUSINESS-DECISIONS.md` says `APPROVED 2026-12-06 — full £99 refund` in the body, and `OPEN` in its own summary table. The same inconsistency affects `BD-001`, `BD-008` and `BD-010`, and the summary omits `BD-011…019` entirely |
| **Interpretations** | (a) The body is current and the summary is stale; (b) the summary is current and the body is aspirational |
| **Recommendation** | **(a)** — the bodies carry dates and reasoning; the summary is evidently unmaintained |
| **Impact if wrong** | Refund automation and the secondary-reservation rules are built on a status nobody agreed |
| **Dependency** | Blocks the refund module |
| **Approval** | **OPEN** — client confirmation of the four statuses, then the summary is corrected |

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
| **Approval** | **PARTIALLY ANSWERED 2026-12-09** — model stays dynamic; list outstanding |

### Q-007 — Is "Quotation" a board stage, a document, or both?

| | |
|---|---|
| **Affected** | `SR-C-08`, `M-CRM-CONFIG` §3.0, `FR-NEWIN-010/011`, `NEWIN-R-20`, `PIPE-R-1` |
| **Why it is needed** | The seed stage `BOOKING_QUOTE` records that a quote conversation happened. The printable, versioned quote is a separate Deal Builder artefact, and `NEWIN-R-20` says a quote **creates no obligation** |
| **Interpretations** | (a) Stage only — a position on the board; (b) document only — the existing Deal Builder quote; (c) both, linked |
| **Recommendation** | **(c)** — the stage records progress, the document records what was offered, and a link makes the stage drillable. This does not change `NEWIN-R-20` |
| **Impact if wrong** | A stage with no artefact is unverifiable; an artefact with no stage is invisible on the board |
| **Dependency** | `Q-003` is unrelated; this can be answered independently |
| **Approval** | **OPEN** — client |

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
| **Approval** | **OPEN** — client |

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
| **Approval** | **ANSWERED in ADR-062; the requirements were never corrected** — this is a documentation defect to close, `DD-03` |

### Q-012 — What pipeline reporting is wanted?

| | |
|---|---|
| **Affected** | `SR-G-03`, `SR-G-07` |
| **Why it is needed** | `M-METRICS` §2.4 is titled "CRM and pipeline" but defines **no** stage, pipeline-value, velocity or win-rate metric. There is no funnel report |
| **Interpretations** | (a) conversion by source only (already specified); (b) plus deals-by-stage and pipeline value; (c) plus stage ageing, velocity and win rate |
| **Recommendation** | **(b)** at launch — it uses the stage configuration and the stage history that already exist |
| **Impact if wrong** | Management cannot see the pipeline they described wanting |
| **Dependency** | `OD-CFG-2` (probability), `OD-CFG-3` (rotting) |
| **Approval** | **OPEN** — client |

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
| **Approval** | **OPEN** — client |

### Q-016 — What does "employee performance" mean, and is it wanted?

| | |
|---|---|
| **Affected** | `SR-G-06` |
| **Why it is needed** | There is no target, quota, attainment, ranking or leaderboard anywhere in the specification. `OD-MET-4` already asks whether targets exist |
| **Interpretations** | (a) Actuals only, per employee, no targets; (b) targets and attainment; (c) ranking/leaderboard |
| **Recommendation** | **(a)** at launch. Targets and ranking are a management policy with employment implications and should be a deliberate decision, not an inferred feature |
| **Impact if wrong** | A ranking becomes a de-facto performance-management tool that nobody designed or approved |
| **Dependency** | `Q-015`, `OD-MET-4` |
| **Approval** | **OPEN** — director |

---

## 3. Summary

| Status | Count | Questions |
|---|---|---|
| OPEN | 13 | Q-001, Q-002, Q-003, Q-004, Q-005, Q-007, Q-008, Q-009, Q-010, Q-012, Q-013, Q-014, Q-015, Q-016 |
| PARTIALLY ANSWERED | 1 | Q-006 |
| ANSWERED | 1 | Q-011 (`ADR-062`); the *requirements* still need correcting |
| DEFERRED | 0 | — |

**Four questions gate the majority of the build:** `Q-001` (status meaning), `Q-002` (team), `Q-003`
(invoice boundary), `Q-011` (reservation multiplicity). `Q-010` gates any retention tooling.

**Answer-owners by role:** client — Q-001, Q-002, Q-004, Q-005, Q-006, Q-007, Q-008, Q-009, Q-012, Q-015,
Q-016 · accountant — Q-003, Q-010, Q-013, Q-014. The accountant's queue should be sent as one conversation,
alongside `OD-PAY-1`, `BD-019` and `BD-012`, which are the same subject.

*Version 1.0 · 2026-12-09 · owner: Product*
