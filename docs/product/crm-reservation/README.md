# CRM, Inventory and Reservation — documentation package

> **Owner:** Product & Engineering
> **Status:** Draft for business review — **documentation only**. No source code, schema or production data
> was modified.
> **Basis:** the client's master instruction (2026-12-05) plus the three answers supplied with it.
> **Method:** audit first, then assess, then propose. Existing work is preserved and labelled
> `EXISTING` / `EXISTING – ENHANCEMENT REQUIRED` / `NEW REQUIREMENT` / `BUSINESS DECISION REQUIRED`.

## Documents in this package

| # | Document | Contains |
|---|---|---|
| 1 | [01-BRD](./01-BRD.md) | Executive summary, objectives, stakeholders, scope, risks, `BR-*` |
| 2 | [02-FSD](./02-FSD.md) | Module A–L functional specification, `FR-*`, entry points, validations |
| 3 | [03-TSD](./03-TSD.md) | Architecture, services, transactions, security, `API-*` |
| 4 | [04-DATABASE-DESIGN](./04-DATABASE-DESIGN.md) | Entities, keys, indexes, migration implications, `DB-*` |
| 5 | [05-WORKFLOWS](./05-WORKFLOWS.md) | 15 editable Mermaid diagrams |
| 6 | [06-UI-UX-SPEC](./06-UI-UX-SPEC.md) | Screens, fields, buttons, validation messages |
| 7 | [07-TEST-PLAN](./07-TEST-PLAN.md) | `TC-*` test cases and the 18 acceptance scenarios |
| 8 | [08-ROADMAP](./08-ROADMAP.md) | Four phases, dependencies, risks |
| 9 | [09-BUSINESS-DECISIONS](./09-BUSINESS-DECISIONS.md) | `BD-*` register with options and recommendations |
| 10 | [10-TRACEABILITY](./10-TRACEABILITY.md) | `BR → FR → DB/API → TC` matrix |

## Executive summary of findings

**The planning set is much further along than the instruction assumes.** CRM, leads, booking and the
vehicle record were specified on 2026-12-05; tenancy, sites and modules on 2026-12-04. This package
**extends** those documents rather than replacing them.

Four material findings:

1. **The database actively forbids the core requirement.** `ux_reservation_active_vehicle` is a unique
   partial index allowing **one** active reservation per vehicle. The instruction requires multiple
   reservations against one vehicle, each with its own deposit. This is a schema reversal, not a feature.
   **Resolution proposed** in `04` §3: keep one *primary* holder per vehicle, allow many secondary
   reservations. The double-selling protection survives; the multiple-deposit case becomes possible.
2. **Reservations cannot currently take a real payment.** `vehicle_reservations.deposit_amount` is
   documented as *"recorded, not accounted"*, and a `sale_payments` ledger was explicitly deferred. Modules
   I and J (deposits, refunds, provider confirmation) are therefore **NEW REQUIREMENT**, not an enhancement.
3. **The reservation status list in the instruction does not match the four implemented statuses.** The
   instruction itself forbids conflicting names, so `05` maps every one of its twelve proposed statuses onto
   the existing four plus a small number of new ones, rather than creating a parallel vocabulary.
4. **A read-only premise conflict on inventory.** The instruction says marketing's advertising date moves a
   car from New In to In Stock. `NEWIN-R-81` makes readiness (MPI + health check + repairs) a hard gate.
   **Both stand**: readiness is the gate, the advertising date is a *second* condition that publishes an
   already-ready car. See `02` §D for the reconciliation and the one case where they genuinely collide.

## The three answers supplied

| Question | Answer | Effect |
|---|---|---|
| `OD-CRM-4` — does a viewing take the £99? | *"All reservation will take 99."* | Reservation takes £99; **viewing takes nothing**. `BOOK-R-1` applies to the reservation kind only — as already amended |
| `OD-CRM-5` — WhatsApp provider | Twilio or Meta Cloud API | One `WHATSAPP` adapter, provider chosen by configuration |
| `OD-CRM-7` — conversation content | Store **only the actual conversation**; **AI reviews it only** | No inferred or synthetic history; AI remains advisory (`ADR-054`) |

## What needs a business decision before build

Nine questions are recorded in `09`. Four block implementation:

- `BD-001` — are multiple deposits on one vehicle allowed in **all** cases, or only with manager approval?
- `BD-002` — does a reservation transfer require manager approval?
- `BD-003` — who legally owns a deposit when a different person buys the car?
- `BD-004` — which cancellation conditions make a deposit refundable?

**No code, schema or data was changed by this exercise.**
