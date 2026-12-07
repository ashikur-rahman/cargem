# Session 2026-12-06 — Booking and Diary extended from the live captures

> **Goal:** extend the booking module with the detail the client supplied and five new captures.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. What the captures changed

Four genuine corrections and one entirely new screen.

### 1.1 The category picker — the groups are the insight

An earlier draft of mine grouped categories **from assumption**, and invented `N T U`, `Cancelled` and
`Wanted`, which are **not in the live dropdown**. The real grouping is five business-purpose bands:

| Group | Categories |
|---|---|
| Enquiry | Lead, Follow Up, Viewing, Delivery, Customer Called, Call Customer |
| Appointment | Appointment, Interview |
| Recall | Recall Dropoff, Recall Pickup |
| Workshop | Job To Do, Warranty, Extended Warranty, Non Warranty Work, Service, MOT |
| Outcome | Deposit, Sold |

They are not decoration. They map to **five different things one record type is used for**: a phone call, a
slot in the day, a two-part workshop visit, a booking of the *car* rather than a customer, and how the
enquiry ended. That is why the picker must render separators (`BOOK-R-11a`) — a flat alphabetical list
destroys the distinction the diary filters depend on.

**The dropdown scrolls.** The visible list ends at `Sold`, so more may exist below. I have **not** guessed
them — `OD-BOOK-11` asks.

### 1.2 Two-level grouping in the diary

`+14 Days` shows `Viewing (1)`, `Follow Up (1)` and `Warranty (19)` stacked in one scroll. So a preset
narrows the **set**, and the category grouping is applied **within** it. That is a two-level filter over one
query, not fifteen screens — which confirms the original reading but states the mechanics precisely
(`BOOK-R-27`).

### 1.3 Arrival is a location, not a flag

The Location column contains `Onsite` where the customer has arrived, rendered as large grey text. My spec
had "customer on site" as a boolean *and* the capture showed a location value — two representations of one
fact, which would eventually disagree.

**Resolved (`BOOK-R-23`):** arrival **sets the location**. The boolean stays for confirmation-versus-
attendance, but the display derives from location. One fact, one place.

### 1.4 Roughly half the diary rows have no customer

`Warranty`, `MOT`, `Recall` and `Job To Do` entries are about the **car**. A model that insists on a customer
for every diary row would refuse to record exactly the work the workshop needs in the diary (`BOOK-R-24`).

### 1.5 The new screen: PX Query List

Grouped by month with a count (`December 2026 (2)`, `November 2026 (47)`), showing VRM, make/model/variant,
colour, customer, mobile and an **outcome** of `In Stock`, `Sold`, `Deposit` or `Reserved`.

**This changes the model.** A PX query is not a field on a booking — it is a **long-lived record that outlives
the appointment**, and its outcome tracks the traded-in car's own journey (`BOOK-R-36`, `BOOK-R-40`).
Roughly 50 queries in two months means four to five a day: a report people actually use.

### 1.6 Smaller confirmations

- Diary status is **`Open` / `Closed`**, and closed rows stay visible, greyed (`BOOK-R-21a`).
- The vehicle's **stock status appears as a pill** on the row — `In Stock`, `Reserved`, `Sold`, `Deposit`
  (`BOOK-R-21b`).
- **Time is optional**; many rows are date-only (`BOOK-R-21d`).
- **Filter By Username** sits in the header, independent of the preset (`BOOK-R-26`). This partly answers
  `OD-BOOK-9`: staff ask "show me Danaal's diary" more often than "show me Beckton's".

## 2. What I refused to guess

- **The red row dot.** Some rows carry a red dot where the rest are green. It is clearly an attention signal,
  but whether it means overdue follow-up, unconfirmed booking or an unmet deposit is not visible. `OD-BOOK-12`,
  and `BOOK-R-32` requires the UI to pair it with text so colour is never the only carrier.
- **Categories below `Sold`.** `OD-BOOK-11`.
- **Whether `Deposit` on the PX list is the car or the deal.** `OD-BOOK-14`.
- **What `Williams/GardX` diary entries are.** `OD-BOOK-15` — the only heading still unexplained.

## 3. Files amended

- `docs/product/modules/M-BOOKING.md` — §2.3 rewritten from the capture; §3.1 columns and seven new rules;
  §3.1a the red dot; §3.2 two-level grouping; §3.3 username filter; **§4.5 the PX Query List** (new);
  five new open questions
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-BOOK-020…032`
- `docs/product/USER_STORIES.md` — `US-BOOK-008…014`, `AC-US-BOOK-008…014`
- `docs/engineering/TESTING_STRATEGY.md` — `TST-BOOK-009…015`
- `docs/TRACEABILITY_MATRIX.md` — 13 rows
- `docs/product/END_TO_END_FLOW.md` v1.10 — PX query list as stage 22a
- `docs/engineering/PARITY_MATRIX.md` — `PAR-222…229`; **148 rows, measured**
- `docs/CHANGELOG.md`

## 4. Verified

`doc-lint` passes: **265 FRs, 143 stories, 442 acceptance criteria, 228 tests**, 36 diagrams.
Parity re-counted by script: **148 unique rows** (146 NEW, 1 GREEN, 1 DEFERRED).

## 5. Next step

The booking module is now specified to the level of the live system. Remaining open:

- **`OD-BOOK-11`** — the categories below `Sold` in the scrolling picker. Quickest to answer.
- **`OD-BOOK-12`** — what the red dot means.
- **`BD-004`** — refund eligibility, still the highest-value unanswered question across the programme.

Next module to extend is the client's choice; **Inventory/New In** is the deepest specification and the
one the build starts with.
