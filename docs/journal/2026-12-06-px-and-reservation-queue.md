# Session 2026-12-06 (third) — PX evaluation, the reservation queue, and lead temperature

> **Goal:** extend CRM and booking with part-exchange evaluation, the reservation queue and lead temperature.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. The change that matters most — the queue replaces my rank model

Yesterday I designed reservations as `PRIMARY` plus any number of `SECONDARY` (`ADR-055`). It solved the
double-selling problem but left a gap I did not notice: it said the secondaries were *waiting*, and never
said **what happened when the primary declined**. The model recorded a wait-list and never ran it.

The client has described the actual mechanism:

```
A reserves (queue 1) — holds the car, £99 taken
B reserves (queue 2) — £99 taken, waiting
C reserves (queue 3) — £99 taken, waiting

A views, not interested
  → A leaves the queue, £99 refunded via Stripe
  → B is promoted to position 1 and holds the car
  → C is told a salesperson will contact them soon
```

**`ADR-062` replaces `hold_rank` with `queue_position`.** `ADR-055`'s guarantee survives, better expressed:
position 1 is unique per vehicle, enforced by `ux_reservation_queue_head`.

**Why a position beats a rank.** A rank says what a row *is*; a position says where it *stands*, and standing
is what changes. Promotion becomes "recompute positions" — one ordered update — instead of flipping one row
from SECONDARY to PRIMARY and hoping nothing else was PRIMARY, which is a two-step change with a window in
which a vehicle could briefly have two holders.

### 1.1 The rule I added that the client did not ask for

**Appointment dates may be moved; queue positions may not** (`CRM-R-36/37`).

The client wants reps to be able to move an eager buyer to an earlier date — *"the main target is to sell the
car"*. That is right, and I kept it. But if rescheduling also reordered the queue, a rep could quietly move a
preferred customer to the front by booking them an earlier slot, and the customer who has waited longest would
lose their place without ever knowing. Separating *when they view* from *where they stand* gives the
flexibility and keeps the promise the queue makes.

## 2. PX is associated **and** independent

> *"Part Exchange or PX is an associated as well as an independent feature of CRM modules."*

Both halves are real and the live system shows both: a booking carries "PX's related to this vehicle", and a
separate PX Query List holds every query taken — including ones with no booking. So a PX **may** reference a
booking and a stock vehicle, but is never a child of one (`ADR-063`). Modelling it as a child would make a
walk-in valuation unrecordable; modelling it as standalone would lose the attachment the screen shows.

## 3. The evaluation screen, specified from the capture

Enter a VRM, press **+**: the vehicle is fetched by API if unknown, and the evaluation page opens with three
columns — vehicle facts and the related stock vehicle on the left, the customer questionnaire in the middle,
MOT history and the full DVLA-style specification on the right (`BOOK-R-41…46`).

Two details worth calling out:

- **Condition is graded 1–5** (`2 (Good)` in the capture). It is the single most important input to the
  valuation, so it must be a controlled scale, not free text.
- **Service History and Logbook are separate questions.** A car can have full history and no V5C. Conflating
  them would lose the fact that stops a sale.

## 4. The Modification Log — an existing requirement, now proven

The capture shows every field change with actor and timestamp: `Mileage 65000`, `Condition 2 (Good)`,
`Warning Lights No`, `Service History Full`, each `by rajut` at a time. Three different people touched this one
PX record in days.

This is the field-level `change_log` already specified in `ADR-040`, surfaced as a screen. **No new mechanism
is needed** — it is the existing log, exposed. The business wants to know who changed the condition grade and
the mileage because those two move the valuation.

## 5. Lead temperature is human, not derived

`COLD`, `WARM`, `HOT`, set by a person with actor and timestamp (`CRM-R-40…43`).

The AI conversion likelihood already exists (`ADR-054`). If temperature were derived from it, the two would be
confused and the human judgement — the more reliable one — would disappear. **Temperature is a person's
assessment; the AI score is a hint beside it.**

## 6. Also confirmed from the captures

- The individual booking screen: vehicle rail, appointment block with `Created By` and `Assigned To`,
  confirmation and on-site each with actor and timestamp, **ten SMS templates** with send state, sale
  conversion, notes, and the PX box with **`PX's related to this vehicle`**.
- **Every note carries its author and timestamp** — `23/11/2026 09:12:03 Julia`.
- `Aftersales Confirmation` and `Prep Centre Address` are **dealer-operational** SMS templates, not customer
  sales messages; distinguishing them keeps "did we confirm the viewing?" answerable.
- The four PX destinations are on the evaluation page: **Add to Stock**, **Add to PX**, **Purchase**, **SOR**.

## 7. Files amended

- `docs/product/modules/M-CRM.md` — §4.1 amended; **§4.1a the queue**, **§4.1b dates vs order**,
  **§4.1c temperature**; `CRM-R-25…43`
- `docs/product/modules/M-BOOKING.md` — **§2.2a the booking screen**, **§4.1a the evaluation screen**,
  **§4.1b the Modification Log**; `BOOK-R-41…56`
- `docs/product/crm-reservation/04-DATABASE-DESIGN.md` — §3.2 replaced with `queue_position`, index and
  compaction SQL, `DB-030…034`
- `docs/engineering/DECISIONS.md` — `ADR-062`, `ADR-063`
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-BOOK-033…040`, `FR-CRM-025…032`
- `docs/product/USER_STORIES.md` — `US-BOOK-015…018`, `US-CRM-014…017`, 24 acceptance criteria
- `docs/engineering/TESTING_STRATEGY.md` — `TST-BOOK-016…019`, `TST-CRM-014…017`
- `docs/TRACEABILITY_MATRIX.md` — 17 rows
- `docs/product/END_TO_END_FLOW.md` v1.11 — queue stage 20a and the advance stage 20a-i
- `docs/engineering/PARITY_MATRIX.md` — `PAR-230…239`; **158 rows, measured**
- `docs/CHANGELOG.md`

## 8. Verified

`doc-lint` passes: **281 FRs, 151 stories, 465 acceptance criteria, 236 tests.**
Parity re-counted by script: **158 unique rows** (156 NEW, 1 GREEN, 1 DEFERRED).

## 9. Open questions this raised

| ID | Question |
|---|---|
| `OD-RSV-1` | When the queue advances, does the promoted customer get a fresh 2-day hold, or keep their original expiry? |
| `OD-RSV-2` | Is the £99 refunded in full when the *first* customer declines, or does the business keep a fee? Ties to `BD-004`. |
| `OD-RSV-3` | If a customer declines, do they leave the queue permanently, or can they rejoin at the back? |
| `OD-RSV-4` | Stripe is named — is it the provider for deposits as well as refunds, or refunds only? |
| `OD-BOOK-16` | Are notification messages to the waiting queue SMS, email, or both? |

## 10. Next step

The queue is the highest-value addition today because it makes selling work without staff remembering. The
immediate questions are `OD-RSV-1…4`: the hold duration on promotion, and whether the refund is always full.

`BD-004` — which cancellations make a deposit refundable — is now blocking the queue's refund path directly,
not just the refund module.
