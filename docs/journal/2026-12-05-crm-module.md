# Session 2026-12-05 — CRM, leads and lead routing

> **Goal:** specify CRM as the bridge from **In Stock** to booking and sale.
> **Status:** complete. Documents only — no code, no migration.
> **Trigger:** client walkthrough plus five captures of the live vehicle record.

## 1. The correction that mattered

Yesterday's booking model said **every booking takes £99 and reserves the vehicle**. The client has now
confirmed that **a car may be booked for viewing by several customers**.

Both cannot hold. I resolved it as two booking **kinds** rather than picking a winner:

| Kind | Holds the car? |
|---|---|
| **Viewing** (appointment) | **No** — several per car, car stays for sale |
| **Reservation** (deposit taken) | **Yes** — one active hold, `BOOK-R-1/3` unchanged |

`BOOK-R-1` and `BOOK-R-3` were **amended in place with a dated note**, and `ADR-052` records why. The
alternative — silently rewording the booking doc — would have left two documents disagreeing with no trace
of which is current.

## 2. The design decision I would defend hardest

**Routing is round-robin within a source's weight band, not globally** (`CRM-R-3`, `ADR-053`).

The client said AutoTrader converts ~5 in 10 and eBay ~1 in 10. A single global round-robin would queue a
50% lead behind a 10% lead, which wastes the expensive channel and over-rewards the cheap one. Weighting the
**source** — not the lead's free-text remarks — makes the rule measurable and tunable as real data arrives.

## 3. Customer and vehicle are many-to-many, in both directions

The client described both halves and they are easy to conflate:

- a customer interested in **several cars** → `customer_vehicles`
- a car viewed by **several customers** → many viewings, one reservation

`CRM-R-16` and `CRM-R-19…22` state both. Without the distinction, either the customer timeline loses half its
history or the car becomes unsellable while viewings are scheduled.

## 4. Funded stock closes an open decision

`OD-DUE-12` stood open: when does the 120-day clock matter operationally? The client answered by describing
the queue:

| Situation | Lands in Due-In | Priority |
|---|---|---|
| Funded car **sold** before 120 days | Settlement action | **Highest** — the funder must be paid |
| Funded car **unsold**, near the deadline | Warning | High |
| Funded car **past** 120 days | Overdue | Highest, flagged |

**`CRM-R-47` is the rule that protects the data:** a settlement item is a **task against the existing
vehicle**. Pushing it into "Due-In" must not create a second vehicle or a second purchase — that would
double-count capital and split the car's history in two.

## 5. Files created

- `docs/product/modules/M-CRM.md` — 49 rules, 10 open decisions, data model, permissions
- `docs/journal/2026-12-05-crm-module.md` — this entry

## 6. Files amended

- `DECISIONS.md` — `ADR-052` (booking kinds), `ADR-053` (weighted routing), `ADR-054` (AI advisory only)
- `M-BOOKING.md` — `BOOK-R-1`/`BOOK-R-3` amended with a dated note; `BOOK-R-19`… (cross-reference)
- `PRODUCT_REQUIREMENTS.md` — `FR-BOOK-019`, `FR-CRM-001…024`
- `USER_STORIES.md` — `EP-CRM`, `US-CRM-001…013`, `US-BOOK-007`, `AC-US-CRM-*`, `AC-US-BOOK-007-*`
- `TESTING_STRATEGY.md` — `TST-CRM-001…013`, `TST-BOOK-008`
- `TRACEABILITY_MATRIX.md` — 25 new rows
- `ERD.md` — §6a, five CRM tables plus amendments to four existing tables
- `END_TO_END_FLOW.md` v1.6 — CRM lane, stage 19a, booking split, funded-stock lane
- `PARITY_MATRIX.md` — §8b, `PAR-191…206`; total **125 rows, measured not estimated**
- `docs/README.md` — module index and the four architecture documents from yesterday

## 7. Verified

`doc-lint` passes: 211 FRs, 113 stories, 367 acceptance criteria, 199 tests, 30 documents.
Parity re-counted by script: **125 unique rows** (123 NEW, 1 GREEN, 1 DEFERRED).

## 8. What is not yet specified

The Deal Builder calculation detail beyond the capture, the finance-partner submission process, the Admin
tab's action bar semantics, the Marketing PPC list, and the meaning of "Retail Rating". These are visible in
the captures but the client has not explained the rules behind them.

## 9. Next step

Awaiting the client's answers on the ten `OD-CRM-*` decisions, the three that shape implementation most:

- `OD-CRM-4` — does a **viewing** take the £99 at all, or only a reservation?
- `OD-CRM-5` — WhatsApp via a provider or a manual inbox today?
- `OD-CRM-7` — may AI process conversation content without a DPIA, and what is the retention period?
