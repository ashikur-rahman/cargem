# Session 2026-12-04 — Booking, Diary and Part Exchange

> **Goal:** specify the booking and diary module, including the £99 hold and the part-exchange valuation.
> **Status:** complete. Flow document at v1.4.

## 1. The correction I had to make first

I had recorded the diary's fifteen tabs as **separate screens**. The client corrected this:

> *"they can see the list as a diary, and the top headings are some filters not separate things"*

One list, fifteen filter presets. That matters for build — fifteen screens is fifteen sets of loading,
empty, error and permission states; one list with a filter bar is a fraction of the work.

## 2. The £99 booking and the two-day hold

> *"book for a date and time to review the car for £99 and they put the car in reserve for 2 days"*

This is the first place in the programme where **money and a state change happen together**, so it needed
care (`BOOK-R-1…5`):

- Payment and hold in **one transaction**; a failed payment creates no reservation.
- The hold reuses the **existing `RESERVED` mechanism** — same expiry job, same release path, same
  concurrency guard.
- Amount and duration are **configuration**, not literals.

**Judgement — do not invent a "booked" status.** A booking is a *reservation with a short expiry and a
payment attached*. A second held-state would mean two ways for a car to be held, and eventually a car held
twice. The existing unique partial index already prevents that; reusing it keeps the guarantee.

**A conflict to resolve (`OD-BOOK-2`):** `OD-003` records a **7-day** reservation default; a booking holds
for **2 days**. Both must be settings — the shorter one belongs to the booking path.

## 3. Part exchange — three figures, not one

The capture shows **STC £**, **Autorader** and **WBAC** side by side, and that is the right design:

| Field | Role |
|---|---|
| **STC £** | What we offer, **subject to contract** — provisional until the physical check |
| **AutoTrader** | Market reference |
| **WBAC** | The benchmark the customer will quote back |

`BOOK-R-22…27`. The rule that matters: a PX keeps a **provisional** value and a **final** value, and
neither overwrites the other. A single "PX value" field could never answer *"what did we originally offer,
and what did we actually pay?"* — which is exactly the number that shows whether the desk is
over-promising.

## 4. The most consequential decision: a PX is a vehicle

In the legacy system, part-exchange details are **fields on the vehicle record**. Here a PX is a car that
may become stock, so it must be a **vehicle record** (`BOOK-R-28`).

That decision is what makes *"what did we make on the car we took in part exchange"* answerable at all. And
it produces the rule that protects the margin: **an accepted PX creates a cost row at the agreed value**
(`BOOK-R-29`). Without it, a traded-in car would enter stock with zero cost and show as pure profit —
the kind of error that makes a dealership believe it is doing better than it is.

`BOOK-R-31` is the counterpart: a PX that is merely *attached* to a booking creates no vehicle and no cost
until it is accepted.

## 5. Smaller judgements

- **Confirmation and attendance are separate** (`BOOK-R-7`). Collapsing them loses the number a sales
  manager actually needs: how many confirmed customers turned up.
- **The category list mixes appointments and outcomes.** `Viewing` and `Interview` are appointments;
  `Service` and `MOT` are workshop; `Deposit`, `Sold`, `N T U` are outcomes. Kept as categories for parity,
  but funnel counts must filter by group (`OD-BOOK-5`).
- **The advert-source list is the marketing measurement system** (`BOOK-R-14`). Without it, spend on
  AutoTrader or TikTok cannot be judged. P1, not cosmetic.

## 6. Files changed

Added:
- `docs/product/modules/M-BOOKING.md`
- `docs/journal/2026-12-04-booking-module.md`

Modified:
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-BOOK-001…018` (§6.17)
- `docs/product/USER_STORIES.md` — `EP-BOOK`, `US-BOOK-001…006`, `AC-US-BOOK-*`; also added the missing
  `EP-LOG` row to the epic map
- `docs/TRACEABILITY_MATRIX.md` — §13e
- `docs/engineering/TESTING_STRATEGY.md` — `TST-BOOK-001…007`
- `docs/engineering/PARITY_MATRIX.md` — `PAR-180…190`; counts to 109
- `docs/engineering/DECISIONS.md` — `OD-BOOK-1…10`
- `docs/product/END_TO_END_FLOW.md` — **v1.4**
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 7. Next step

The client flagged two large topics for tomorrow:

1. **Marketing the platform to other dealers** — a multi-tenant commercial product, which changes tenancy,
   isolation, branding, billing and onboarding. Needs its own ADR before more module work.
2. **Multiple sites** — `OD-007` is already past its "Before MS-2" due date, and `ADR-010`, `ASM-001` and
   `AGENTS.md` §1 all assume single site.

Also still open from the logistics discovery: **`OD-LOGAPP-3`** — replace, integrate with, or leave alone
the existing logistics application.
