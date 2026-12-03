# Session 2026-12-03 — Logistics: trips, not per-vehicle assignments

> **Goal:** apply two client confirmations to the Logistics module.
> **Status:** complete; documentation only.

## 1. Confirmation one: no continuous tracking

> *"so no continuous tracking just keep it in transit and arrived"*

This closes the privacy question I raised rather than leaving it open. The requirement is exactly two
facts per vehicle — **in transit** and **arrived** — and nothing else.

Recorded as `LOG-R-26a` and `LOG-R-32a`:

- The device reports **inside/outside boundary facts only**. No continuous position is requested,
  transmitted, stored or reconstructed.
- Location is collected only while a trip is active, and only at boundary events.

**Why this is a win, not a compromise.** Continuous tracking would have needed a proportionality
argument, an impact assessment and a policy conversation with the drivers. Boundary facts answer the
business question — where is the car — with a fraction of the data. The client's narrower requirement
produced the cleaner design.

## 2. Confirmation two: a driver can move several cars on one transporter

> *"Yes driver can move several cars at one transporter"*

This is the more consequential change. My first draft modelled a **driver-to-vehicle assignment**, which
would have meant one assignment per car — so a six-car transporter needed six assignments on one device,
and one boundary crossing would have to fan out to six rows anyway.

**Corrected model: the trip is the aggregate.**

| Entity | Purpose |
|---|---|
| `trips` | One movement: driver, origin, intended destination, capacity, started/ended |
| `trip_stops` | Ordered stops with the site and arrival time |
| `trip_vehicles` | The manifest: which cars are aboard, when loaded, at which stop unloaded |

New rules `LOG-R-18…20e` and `FR-LOG-009/012a/012b`:

- A trip carries **one or many vehicles** — the transporter case is first class.
- Each vehicle is `IN_TRANSIT` **individually** and resolves **per stop**, because a transporter is
  routinely part-unloaded: two cars at Prep, three at Rainham, one back to Beckton.
- A vehicle may be on only **one active trip**; a second attempt is a conflict.
- A trip records **capacity**, so eleven cars cannot be listed on a five-car transporter.
- A car may be removed from the manifest before departure; afterwards removal needs a reason.
- A car **still aboard at the final stop** is resolved to that site but **flagged**, because it was
  expected elsewhere.

**What this gives the client that they did not ask for:** a **trip record** — what moved, where, by whom,
when, and which cars were on it. That is precisely the document a dispatcher needs when a car cannot be
found, and it falls out of the model for free.

## 3. Open questions changed

- `OD-LOG-3` is **resolved** (transporters are supported). Its remaining sub-question — how many cars the
  largest transporter carries — becomes `OD-LOG-11`.
- Added `OD-LOG-12` (what happens to a car still aboard at the final stop) and `OD-LOG-13` (can a trip
  be handed to another driver mid-route).

## 4. Files changed

Modified:
- `docs/product/modules/M-LOGISTICS.md` — §7.1 rewritten around trips; `LOG-R-18…20e`, `LOG-R-26a`,
  `LOG-R-32a`; §7.5 privacy updated; §11 data model; §12 permissions; `OD-LOG-11…13`.
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-LOG-009` redefined; `FR-LOG-012a/012b` added.
- `docs/product/USER_STORIES.md` — `US-LOG-006`, `AC-US-LOG-006-01…05`.
- `docs/TRACEABILITY_MATRIX.md`, `docs/engineering/TESTING_STRATEGY.md` — `TST-LOG-010`.
- `docs/engineering/DECISIONS.md` — `OD-LOG-3` resolved; `OD-LOG-11…13`.
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`.

## 5. Next step

Awaiting the next module. Logistics remains open on `OD-LOG-1` — whether geo-fencing is inside the
16 weeks or lands with the mobile client — because that decision decides whether a mobile build enters
scope.
