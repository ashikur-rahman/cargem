# Session 2026-12-03 — Stock module walkthrough

> **Goal:** capture the Stock module — brand navigation, the tabbed vehicle record, Info, Invoice, the
> Deal Builder, and the arrival/preparation workflow — into a reviewed specification.
> **Status:** complete; documentation only.

## 1. What the client explained

**Stock starts where Due-In ends** — a car arrives through the atomic *Add to Stock & Create Purchase
Invoice* action. Three navigation views: brand grid, brand stock list grouped by model family, and the
vehicle record.

The client's framing that shaped the whole module:

> *"Stock-In does not mean the vehicle is ready for sale."*

`New In` means "we own it", not "we can sell it". That is why location and status are separate from
sellable state.

### Workflow as given

1. **Add Stock** creates the vehicle record, **one default Valeting task**, and status `New In`.
2. Three location stages: Stock-In (auction), In Transit, Arrived (Beckton).
3. **Auction In** records the Arrived on Forecourt date and sets location to Beckton.
4. Purchase → Arrival supports **delivery-performance reporting**.
5. Admin paperwork, then **Vehicle Data Entry Completed** records date, time and employee.
6. Documents per vehicle, multi-page, service history prioritised.
7. **MPI** — 48 working hours excluding weekends, visual + test drive, technician tablet only.
8. **HC** — detailed ramp check, tablet only, never from the admin screen.
9. MPI and HC are **fields on the vehicle**, not duplicate records.
10. Completion **cannot be bypassed** from administrative screens.

### The three tabs specified

- **Info** — vehicle detail cards, documents, service history, registration-on-trade.
- **Invoice** — pricing, deductions, payments, customer, add-ons, PX, print actions, and a
  **modification log** visible only to super admin or an assigned person.
- **DB / Deal Builder** — a negotiation and quotation playground: add-ons, deposit, finance at three
  terms, printable for the customer.

## 2. What I judged to matter

- **Delivery performance (purchase → arrival)** is one of the highest-value outputs in the system;
  buying-team performance is judged on it. Made a derived, reported metric with a stated definition.
- **The modification log** is a staff-facing control, not just a technical audit — it gets its own
  capability, and reuses `change_log` rather than creating a second store.
- **MPI's 48 working hours** is a claim deadline. Made it computed, overdue-surfaced, and unit-testable.
- **The no-bypass rule** must be enforced in the API with a denial test, because staff will test it.
- **The Deal Builder quote** is customer-facing, so it must be **versioned** — re-printing a quote must
  not show today's price on yesterday's promise.

## 3. The thing I flagged rather than guessed

The live statuses (`New In`, `In Stock`, `Reserved`, `Prep Centre`, `Cancelled`) do **not** map cleanly
onto the 16-status enum in `WORKFLOWS §2`, which starts at `DRAFT`/`AWAITING_PURCHASE_APPROVAL` and
reaches `RECEIVED`. In particular `In Stock` may mean "displayed" rather than "prepared".

I recorded the legacy statuses as operational truth and raised **OD-NEWIN-1** instead of inventing a
mapping. The lifecycle is the backbone of every report, so guessing here would corrupt numbers quietly.

## 4. Files changed

Added:
- `docs/product/modules/M-NEW_IN.md`
- `docs/journal/2026-12-03-stock-module.md`

Modified:
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-NEWIN-001…016` (§6.15)
- `docs/product/USER_STORIES.md` — `EP-NEWIN`, `US-NEWIN-001…006`, `AC-US-NEWIN-*`
- `docs/TRACEABILITY_MATRIX.md` — §13c
- `docs/engineering/TESTING_STRATEGY.md` — `TST-NEWIN-001…010`
- `docs/engineering/PARITY_MATRIX.md` — `PAR-140…151`; counts recalculated (79 rows)
- `docs/engineering/DECISIONS.md` — `OD-NEWIN-1…10`
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md` — §3b Stock disposition
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 5. Open questions raised

Ten, as `OD-NEWIN-1…10`. The two that block build:

- **OD-NEWIN-1** — the real status list and order; what `In Stock` actually means.
- **OD-NEWIN-3** — whether 48 hours means 48 elapsed working hours or 48 clock hours counted on working
  days. My reading of the Friday-12:00 example is the latter, but it changes the deadline by days.

The remainder are surface and policy questions (tab grouping, what `Live on Trade` means, whether a
reserved car leaves the stock list, who may see the modification log).

## 6. Next step

Awaiting the next module. Deferred detail already noted: the Docs Log tab, the Marketing tab's full
metric set, the Admin tab action row, and the remaining tabs the client said they would cover later.
