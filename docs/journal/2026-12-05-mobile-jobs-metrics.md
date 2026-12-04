# Session 2026-12-05 (third) — mobile apps, automatic jobs, metrics, and a sequencing change

> **Goal:** document the two mobile apps, the automatic job creation the client described, and the admin
> metrics board — plus record that the programme now starts with **inventory and CRM**.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. What the client asked for

> *"Drivers can see the jobs… a viewing is booked for tomorrow, that car needs to be in Rainham by today. It
> will create a job for drivers… For the workshop people, they can see the repair tasks and the parts
> availability… so an automatic job will be created for the drivers to collect the car and send it to the
> repair shop."*

> *"As an admin I want to see all the metrics: how many washes this month, how much cash they have, the Due-In
> list, the number of cars sold and values, and all other important metrics."*

> *"Client wants to start the project with inventory, and CRM related all tasks."*

## 2. The insight that made automatic jobs a module

A business **deadline elsewhere creates a movement obligation**. Today that obligation lives in someone's head.
Two triggers, one mechanism:

```
Viewing tomorrow      → car must be at Rainham today  → JOB
All parts arrived     → car may now go to workshop    → JOB
Booked MOT            → car must reach the MOT site   → JOB
```

The de-duplication rule is what makes it usable (`JOB-R-18/19`): **one open job per vehicle per destination per
trigger kind**, enforced by a partial unique index, and a second trigger *updates* the existing job with the
earliest due date. Without it, editing a booking three times would produce three jobs and the drivers would
stop trusting the list.

Also recorded: an overdue viewing job **notifies the salesperson** (`JOB-R-28`), so the person who will face
the customer knows before the customer arrives.

## 3. Mobile: two apps, not one

`ADR-041` had already prepared the contract (cursor paging, idempotency keys, server-side gating), so this is
mostly specification rather than architecture.

The decision that matters is **two separate apps**, which is the client's own split:

| App | Why separate |
|---|---|
| **Cargem Driver** | Needs background location and offline queueing; works on a phone in a pocket |
| **Cargem Workshop** | Needs neither; runs on a **shared** tablet, so not requesting location is what makes it acceptable |

One app with role-hiding would put a location permission on a workshop tablet and a driver's job list on a
shared screen.

Two rules I would defend: **the UI never shows a queued event as sent** (`MOB-R-15`) — a driver who believes an
arrival is recorded will not chase it; and **the workshop app shows live parts readiness** (`MOB-R-26`), which
is the cheapest possible fix for the client's original complaint about cars travelling to the workshop
half-finished.

## 4. Metrics: the place a dashboard usually fails

Two rules carry this module:

- **One definition, server-side** (`MET-R-1`, `MET-R-5`). The moment a manager finds two screens disagreeing,
  they stop trusting the whole board.
- **Gross profit comes from the VAT model, never `sale − cost`** (`MET-R-4`). Margin-scheme vehicles are
  VAT-inclusive with tax on the margin, so a subtraction overstates profit on nearly every car. This is the
  most likely place for the board to be confidently wrong.

On *"how much cash they have"*: the platform knows deposits in, refunds out and funder settlements — it does
**not** hold the bank balance. `MET-R-6` labels the figure **"cash recorded in the system"** with a manual
opening balance, and `OD-MET-1` asks whether a real balance should be maintained. Presenting a movement total
as a bank balance would be the single most damaging number on the board.

Also noticed: `BRL-006` reappears — enquiry metrics count **distinct customers**, not leads, otherwise one
customer talking to three salespeople inflates the figure by three.

## 5. Sequencing change — recorded, not silent

The client moved **inventory and CRM to the front**. The roadmap was reordered:

| Before | After |
|---|---|
| MS-R2 Inventory | MS-R2 Inventory *(unchanged, now first as intended)* |
| MS-R3 Deal | **MS-R3 CRM** (was MS-R4) |
| MS-R4 CRM | **MS-R4 Deal** (was MS-R3) |
| MS-R5 Workshop, logistics, AI search | MS-R5 Workshop, logistics, **automatic jobs, mobile apps, metrics**, AI search |

The dependency order is unaffected — CRM needs sellable vehicles, and the deal module needs both. **Mobile
moved from post-cutover into MS-R5** because the client named drivers and workshop staff as launch users.

## 6. Files created

- `docs/product/modules/M-MOBILE.md` — 42 rules, two apps, offline behaviour, location policy
- `docs/product/modules/M-JOBS.md` — 32 rules, three triggers, de-duplication, escalation
- `docs/product/modules/M-METRICS.md` — 17 rules, full metric catalogue, drill-through, performance

## 7. Files amended

- `DECISIONS.md` — `ADR-057` (two apps), `ADR-058` (automatic jobs), `ADR-059` (metrics defined once)
- `IMPLEMENTATION_ROADMAP.md` — CRM moved to MS-R3, deal to MS-R4, mobile and metrics into MS-R5
- `PRODUCT_REQUIREMENTS.md` — `FR-JOB-001…009`, `FR-MOB-001…009`, `FR-MET-001…008`
- `USER_STORIES.md` — `EP-JOB`, `EP-MOB`, `EP-MET`, 16 stories, 38 acceptance criteria
- `TESTING_STRATEGY.md` — `TST-JOB-*`, `TST-MOB-*`, `TST-MET-*`
- `TRACEABILITY_MATRIX.md` — 26 rows
- `END_TO_END_FLOW.md` v1.8 — automatic-jobs lane, metrics board, device/role matrix (§2a)
- `PARITY_MATRIX.md` §8c — `PAR-207…216`; total **135, measured**
- `docs/README.md`

## 8. Verified

`doc-lint` passes: 237 FRs, 129 stories, **408 acceptance criteria**, 215 tests, 36 diagrams.
Parity re-counted by script: **135 unique rows** (133 NEW, 1 GREEN, 1 DEFERRED).

## 9. Open questions that shape these modules

- `OD-MOB-1/2` — company phones or personal; how many shared tablets. Decides MDM and consent.
- `OD-JOB-1` — the day-before cutoff time for a viewing move.
- `OD-JOB-5` — does the parts gate create the job automatically, or prompt the workshop manager?
- `OD-MET-1` — real cash balance, or movement record with a manual opening figure?
- `OD-MET-2` — what counts as "a wash" — any completed valeting task, or only a full valet?

## 10. Next step

The client has said the build starts with **inventory and CRM**. Those are MS-R2 and MS-R3, and both are
already specified in detail. The remaining blockers are the four `BD-*` decisions from the reservation
package, of which `BD-004` (refund eligibility) is the highest value, plus `OD-MET-1` and `OD-MET-2` above.
