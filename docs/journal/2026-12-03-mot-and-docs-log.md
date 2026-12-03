# Session 2026-12-03 — MOT ownership and the Docs Log tab

> **Goal:** place MOT data and the Docs Log tab correctly, per the client's two clarifications.
> **Status:** complete; documentation only.

## 1. MOT belongs to Due-In, not to inspection

> *"MOT data is retrieved during the Due-In phase and if some new MOT is done can add them in the data."*

This corrected my earlier assumption. I had listed MOT history as part of the `Veh Data` tab generally;
in fact its **origin is the paid lookup at Due-In**, and new tests are appended later.

Recorded as `DUE-R-40…45` and `FR-DUE-021…023`:

- MOT history is populated at due-in from the lookup payload and **retained independently** of that
  payload, so pruning the lookup cache cannot destroy a legal record.
- Downstream screens **read** MOT records; they do not re-enter them.
- A new test can be **appended** with date, mileage, result, expiry and station, carrying an actor.
- An appended test **never overwrites** a lookup-sourced test — both coexist, distinguished by source
  (`LOOKUP` vs `MANUAL`).
- `mot_expiry` is **derived** from the most recent test, so the field and the history cannot disagree.
- Mileage-anomaly and odometer-change flags are surfaced prominently, not buried in a tab.

**Why this matters:** MOT is the one place in this module where the lookup returns a **legal record**
rather than marketing data. It affects pricing, the customer declaration, and — if a car were sold with
an undeclared anomaly — the dealership's position. Treating it as "just another lookup field" would
have been a mistake.

## 2. Docs Log is the purchase document pack

> *"Docs log tab will be included some docs or images that a vehicle have during the purchase of the
> vehicle like log and service docs etc."*

So the tab is the **paperwork that came with the car** — V5/V5C, service records, service history, MOT
certificates, purchase invoice — not an audit trail of document events and not the sale paperwork.

Recorded as `NEWIN-R-54…61` and `FR-NEWIN-021…023`.

**The judgement I added.** The client has already said *"original paperwork is eventually handed to the
customer"*. That makes the digital pack the **only lasting evidence** of what the car came with, which
is a consumer-protection matter rather than a filing preference. Two consequences:

1. **Capture at arrival, not at sale** — photograph the pack when the car lands, while it is complete.
2. **Read-only after handover** — once delivered, no document may be quietly added or removed.

I also required that a **missing expected document is recorded as an explicit gap**. Absence and
"nobody checked" look identical in a document list, and they are very different if a customer later
claims the car was sold with a stamped service book.

## 3. Files changed

Modified:
- `docs/product/modules/M-DUE_IN.md` — new §15.1 `DUE-R-40…45`.
- `docs/product/modules/M-NEW_IN.md` — new §8a `NEWIN-R-54…61`; tab registry updated.
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-DUE-021…023`, `FR-NEWIN-021…023`.
- `docs/product/USER_STORIES.md` — `AC-US-DUE-006-08…10`, `AC-US-NEWIN-004-04…06`.
- `docs/TRACEABILITY_MATRIX.md` — rows for the six new requirements.
- `docs/engineering/TESTING_STRATEGY.md` — `TST-DUE-011…012`, `TST-NEWIN-014`.
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`.

## 4. Next step

Awaiting further New In screens. Still open from this module: the deal-builder PDF template details,
and the Marketing/Admin tab metric sets.
