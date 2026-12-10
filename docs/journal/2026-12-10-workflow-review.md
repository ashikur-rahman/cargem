# 2026-12-10 — Full workflow review (planning only)

## 1. Goal

Reconcile the client's complete business operation — CRM, acquisition and OCR, transport, New In, workshop and
WIP, reservations, reporting and AI — against the existing specification, and produce a dependency-aware plan
**without** changing the immediate CRM delivery or any approved decision.

## 2. What was actually possible

**The transcript was not supplied.** The brief contained a requirement enumeration (§4), not the meeting
transcript. The review is therefore against that enumeration, and the report says so at the top and in the
validation table (`R-15`). Any requirement not named there is unanalysed. This is the report's main
limitation, and the next session should treat the transcript as the missing input if one exists.

No requirement was invented. Every new requirement carries a question rather than an assumed answer.

## 3. What was produced

`docs/engineering/WORKFLOW_REVIEW_2026-12-10.md`, ten deliverables:

1. Executive summary.
2. A 56-row reconciliation matrix using the brief's seven classifications; `EXISTING_IMPLEMENTED` only where
   code was verified.
3. A 20-stage end-to-end process with the cross-module dependency named per stage.
4. A 16-module impact assessment, every item assigned to an existing module — **no new module proposed**.
5. The CRM A/B/C split: A finishes the agreed scope, B follows the first walkthrough, C waits on providers.
6. Data and architecture assessment, including the WIP separation table.
7. Eighteen new questions, `Q-045…Q-062`.
8. A 17-work-package roadmap with dependencies, complexity and execution order.
9. A 15-risk register.
10. A handoff proposal, applied as `HANDOFF.md` §0.2a.

## 4. The decision that mattered

**WIP versus landed cost.** `vehicle_costs` records only *incurred* cost; landed cost is the sum of live rows
(`ERD` §5.4, `VAT-8`). The client wants ordered, allocated, consumed, returned and wasted money visible at any
moment. Adding committed rows to that ledger would inflate landed cost and every margin figure.

Proposal: a **read-only** `v_workshop_wip` over order lines and task costs, separating `committed`,
`received`, `consumed`, `credited`, `unrecovered`. No writes, no new ledger, no change to `vehicle_costs`.

This is `Q-045` and it blocks the WIP build, not CRM.

## 5. What was deliberately not done

- No source, schema, migration, API or frontend change.
- No `ADR`, milestone or requirement changed. `MS-R4` is still CRM, `MS-R2` still inventory.
- No new module. No new dependency. No vector store.
- No GitHub issue created or closed.
- No re-ask of questions an existing `ADR` already answers.

## 6. Questions added

`Q-045…Q-062` in the register. Four block affected builds:

| ID | Question | Blocks |
|---|---|---|
| `Q-045` | WIP at committed cost, incurred cost, or both? | WIP view and reports |
| `Q-046` | HPI/finance settlement: cost line, separate payment, or both? | Due-In guard (`OD-DUE-5`) |
| `Q-055` | Hot/Warm/Cold: manual, derived, or imported? | CRM extension B |
| `Q-059` | Business customer: company record or a name field? | CRM schema (`V18–V20`) |

The deferrable set was renumbered sequentially when entered in the register; the draft-label mapping is in the
report's D7.

## 7. Files changed

| File | Change |
|---|---|
| `docs/engineering/WORKFLOW_REVIEW_2026-12-10.md` | **New** — the full report |
| `docs/engineering/CLARIFICATION_REGISTER.md` | New §4 (`Q-045…Q-062`); summary renumbered to §5 and updated to 62 |
| `docs/engineering/HANDOFF.md` | New §0.2a — proposal, four blockers, CRM unaffected, transcript gap |
| `docs/CHANGELOG.md` | 2026-12-10 (third) entry |
| `docs/engineering/SESSION_JOURNAL.md` | This row |
| `docs/journal/2026-12-10-workflow-review.md` | This entry |

## 8. Open questions and next step

- **Blocking:** `Q-045`, `Q-046`, `Q-055`, `Q-059`.
- **Missing input:** the meeting transcript, if one exists beyond the brief's enumeration.
- **Next step:** answer the four questions, then continue the CRM UI (`WP-1`: `/crm/pipeline` and
  `/crm/leads/:publicId` against the six built endpoints). Do **not** start Due-In, workshop, WIP or AI work.

**Status of this work: Specified / planned only.** Nothing in this review is implemented, tested or
demonstrated. The report is a proposal awaiting answers, not a delivery.
