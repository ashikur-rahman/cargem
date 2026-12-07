# Session 2026-12-06 (fourth) — Queue decisions recorded, and a duplicate-ID defect fixed

> **Goal:** record ten business decisions on the reservation queue, and keep traceability intact.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. The business overruled me, correctly

I had written that queue order is **"never editable by hand"** (`CRM-R-35`), on the argument that a
representative could quietly promote a preferred customer. The client's answer:

> *"Need to have the ability to manually changing the reservation que by the sales manager. **Important.**"*

That is right, and my rule was wrong in an important way: the person accountable for selling the car must be
able to prioritise, and a rule the business does not want gets worked around invisibly — which is worse than
recording it.

**`CRM-R-35` is withdrawn.** What replaces it keeps the protection without the obstruction:

| Who | May move a date | May reorder the queue |
|---|---|---|
| Representative | Yes | **No** |
| Sales manager (`reservation.queue.reorder`) | Yes | **Yes**, with actor, previous order, new order, reason and timestamp |

And `CRM-R-82` adds the piece that makes the override safe: a reorder produces a **queue history entry** and
the displaced customer's new position is shown. The manager can do it; it is never silent.

## 2. The nine other decisions

| Decision | Rule |
|---|---|
| Promotion expiry | **Fresh 2-day window** from the offer notification; the original queue timestamp is preserved, so "how long they waited" and "how long they have" stay separate facts (`CRM-R-60/61`) |
| No response | The offer **expires** and the next customer is promoted (`CRM-R-62`) |
| Deadline extension | A manager may extend, with a reason recorded (`CRM-R-63`) |
| £99 refund | **Full**, subject to booking terms, no administrative deduction unless a separate policy permits it (`CRM-R-64`) |
| Refund safety | **Idempotent**, and marked refunded **only after Stripe confirms** (`CRM-R-65`) |
| Rejoining | **At the back only** — new booking, new £99, new timestamp; priority never restored (`CRM-R-66`) |
| History | A refunded booking is **never deleted** (`CRM-R-67`) |
| Stripe scope | **Online £99 refunds only.** A non-Stripe payment is never refunded through Stripe (`CRM-R-68/69`) |
| Notifications | **SMS for urgency, email for record**, preferences honoured, delivery tracked, salesperson alerted (`CRM-R-70…72`) |

## 3. A defect I found while doing this — 17 duplicate rule IDs

Adding rules exposed something worse than a missing requirement: **`M-CRM.md` had 17 duplicated rule IDs.**
Every section after §4 restarted numbering at `CRM-R-27`, so `CRM-R-30` meant *"advance the queue"* in one
section and *"AI is advisory"* in another. Six rules existed at two different line numbers each.

This project's own rule (`AGENTS.md` §10) is that **ids are permanent and never reused**. I broke it by
appending sections without continuing the sequence.

**Fixed**: every rule now has a unique id in a single sequence, verified by script — **90 rules, 0
duplicates**. Where a later section needed a number, it took the next free one; no existing id changed
meaning, so no external reference broke.

**Why the linter did not catch it:** `doc-lint` validates `FR-`, `US-`, `AC-`, `TST-` and `PAR-` chains, but
it does not check module-level `*-R-*` ids for uniqueness. That is a genuine gap. Recorded as a candidate
improvement rather than silently accepted — but not added now, because a naive duplicate check would need to
distinguish "repeated in a summary table" from "defined twice", which is the same trap that stopped a
duplicate `OD-` check earlier.

## 4. The four BD decisions this closed

| ID | Was | Now |
|---|---|---|
| `BD-001` — multiple deposits per vehicle | OPEN | **APPROVED**, with a manager-controlled queue |
| `BD-004` — refund eligibility | OPEN | **APPROVED** — full refund on decline, subject to booking terms |
| `BD-008` — auto-submit or approve refunds | OPEN | **APPROVED** — Stripe for online, out-of-band otherwise, confirmed before marking |
| `BD-010` — secondary deposits | OPEN | **APPROVED** — every queue member pays their own £99 |

`BD-004` had been the highest-value unanswered question in the programme for two sessions. It is now answered.

## 5. Files amended

- `docs/product/modules/M-CRM.md` — §4.1a-i queue rules `CRM-R-60…78`; §4.1b reorder rules `CRM-R-79…84`;
  `CRM-R-35` withdrawn; **17 duplicate ids renumbered**; §4.1c temperature
- `docs/engineering/DECISIONS.md` — **`ADR-064`**, including why my recommendation was overruled
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-CRM-033…051`; `FR-CRM-030` amended to point at the reorder rule
- `docs/product/USER_STORIES.md` — `US-CRM-018…027`, `AC-US-CRM-018…027`, `AC-US-CRM-014-05`
- `docs/engineering/TESTING_STRATEGY.md` — `TST-CRM-018…027`
- `docs/TRACEABILITY_MATRIX.md` — 19 rows
- `docs/product/crm-reservation/09-BUSINESS-DECISIONS.md` — `BD-001`, `BD-004`, `BD-008`, `BD-010` approved
- `docs/product/END_TO_END_FLOW.md` — advance stage amended, manager-reorder stage 20a-ii added
- `docs/engineering/PARITY_MATRIX.md` — `PAR-240…249`; **168 rows, measured**
- `docs/CHANGELOG.md`

## 6. Verified

`doc-lint` passes: **300 FRs, 161 stories, 493 acceptance criteria, 246 tests.**
Rule-id uniqueness verified by script: **90 rule ids, 0 duplicates.**
Parity re-counted by script: **168 unique rows** (166 NEW, 1 GREEN, 1 DEFERRED).

## 7. Next step

Four decisions remain open, and three of them are the same question from different angles:

- **`OD-RSV-1`** is now answered (fresh window). **`OD-RSV-2/3/4`** are answered.
- **`OD-MET-1`** — real cash balance, or a movement record with a manual opening figure.
- **`OD-MET-2`** — what counts as "a wash".
- **`OD-PAY-1`** — is the tax point the date of final payment? Still needs the accountant.
- **`OD-BOOK-11`** — the categories below `Sold` in the scrolling picker. One screenshot answers it.

The reservation queue is now fully specified and no longer blocked by any business decision.
