# Session 2026-12-03 — Logistics module

> **Goal:** specify the Logistics module — movement between the four sites, and the client's new
> geo-fenced tracking request.
> **Status:** complete; documentation only.

## 1. The four sites and their meaning

| Site | Purpose |
|---|---|
| **Beckton** | Intake; every car lands here after auction |
| **Canning Town / Prep Centre** | Workshop and major repair |
| **Rainham** | Sales centre; cars arrive after MPI and health check |
| **Thames** | Overflow storage only — **nothing is done here** |

**Judgement:** Thames is the site that matters most for reporting and is easiest to miss. It is pure
storage, so a car there is ageing and costing money while producing nothing. Modelled with a purpose
type (`STORAGE`) so "time at Thames" can be reported as idle time rather than blended into time at a
working site.

## 2. The separation that protects the whole data model

The legacy screen has a **logistics status** picker — `Priority`, `Next`, `Handover`, `Delivery`,
`Viewing`, `In Que` — which is *not* the vehicle's lifecycle status. A car can be `In Stock` and
`Priority`, or `Reserved` and `Viewing`.

I made this an explicit rule (`LOG-R-7…9`). Folding these six values into the vehicle status enum would
add six meaningless lifecycle states and force every downstream report to filter them out. This is the
same trap already flagged as `OD-NEWIN-1`; here it is avoidable at no cost.

Likewise the screen distinguishes **Current Location** (a fact) from **Move To** (an intention). That
distinction is preserved (`LOG-R-10…13`), because "cars at Rainham" must never be computed from an
intention.

## 3. Geo-fencing — the honest assessment

The client's request: if a car or driver leaves a site's boundary it shows **in transit**, and on
arriving at a designated area the location updates automatically. This has **no legacy equivalent** and
is the module's only genuinely new capability.

### What it really requires

**The phone is not the car.** There is no tracker in the vehicle, so location is inferred from the
**driver's device** — which means the driver must be explicitly **assigned** to the vehicle. Without an
assignment, a phone at Rainham says nothing about which car it is. That became `LOG-R-18…20`.

### Why dwell time and accuracy are not optional

A car driving past Thames on the A13 must not be recorded as delivered there. Urban GPS wanders by tens
of metres, so a naive "inside the circle" test produces false arrivals continuously. The design
therefore requires:

- a **dwell period** (default 2 minutes) outside for departure and inside for arrival,
- an **accuracy floor** (default 50 m) below which fixes are ignored,
- per-site configurable boundaries, because Beckton and Thames are not the same size.

This is the difference between a feature staff trust and one they switch off.

### The dependency that must be stated

Background location reporting needs a client that survives a shift in a van. A browser tab does not. The
realistic options are a PWA with background geolocation (works on Android, unreliable on iOS Safari) or a
**native app** — which is the mobile app already deferred in ADR-041.

So `LOG-R-30/31` say plainly: **geo-fencing is not part of the web SPA**, and the module must work fully
on manual movement while geo-fencing is additive. This is raised as **OD-LOG-1** for a decision rather
than quietly assumed into the 16 weeks.

### Privacy

Tracking a member of staff is personal-data processing. The rules I recorded (`LOG-R-32…36`):

- collect only **while an assignment is active**, not through the shift;
- store **boundary events and dwell evidence, never a raw location trail**;
- make the tracking state visible to the driver;
- record that the data is not for performance monitoring.

Storing raw GPS trails would pass the client's test and fail a regulator's. Boundary events achieve
exactly what was asked — "in transit" and "arrived" — with far less data.

## 4. Two smaller judgements

**Open tasks on the logistics row.** The capture shows a task icon and an expanded panel listing
`Pending / Repairs / SOS CALL SYSTEM FAILURE`. Showing defects on the dispatch screen is quietly
important: a car with a known fault should not reach a customer because a dispatcher never saw the
workshop list.

**Colour-coded route buttons.** Eight similar buttons in a popup is poor UX, but grouping them by
destination colour (blue → Prep, magenta → Thames, green → Beckton, cyan → Rainham) makes it workable.
Kept, because the encoding carries real information.

## 5. Files changed

Added:
- `docs/product/modules/M-LOGISTICS.md`
- `docs/journal/2026-12-03-logistics-module.md`

Modified:
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-LOG-001…015` (§6.16)
- `docs/product/USER_STORIES.md` — `EP-LOG`, `US-LOG-001…005`, acceptance criteria
- `docs/TRACEABILITY_MATRIX.md` — §13d
- `docs/engineering/TESTING_STRATEGY.md` — `TST-LOG-001…009`
- `docs/engineering/PARITY_MATRIX.md` — `PAR-160…168`; module index
- `docs/engineering/DECISIONS.md` — `OD-LOG-1…10`
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md` — §3c
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 6. Open questions raised

Ten, `OD-LOG-1…10`. The three that decide whether this module can be built as specified:

- **OD-LOG-1** — is geo-fencing in the 16 weeks, or does it land with the mobile app?
- **OD-LOG-2** — is there a device in each van that stays with the driver?
- **OD-LOG-3** — can a driver hold several cars at once (a transporter moving three)?
