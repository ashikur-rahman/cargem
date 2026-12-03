# Session 2026-12-03 — The existing logistics application

> **Goal:** capture the working logistics application the client revealed, and correct the module spec.
> **Status:** complete. This is the largest correction to date.

## 1. What was discovered

The client already runs a **separate, working web application** — "Cargem Logistics" — with:

- **Live driver tracking on a map** with named pins, last-seen ages and per-driver status
- **Jobs** — delivery or pickup per vehicle, with optional drop-offs, assignable later
- **A driver app workflow** — `Tapped Start` (odometer + damage check), `Left yard`, `Arrived`
- **Driving-time allowance** vs Google's estimate, stops excluded, excess as overtime
- **Route replay** of the path actually taken
- **Vehicle appraisal** at check-in — accepted, with issues, or rejected, with damages marked
- **A yard map** with rows and sections, reg search, arrival photo and a yard history log
- **Bodywork kanban** per provider with price approval and per-vehicle history
- **Driver shifts and rota** with hours, fuel cards, copy-last-week, print
- **App-access roles** with first-sign-in codes and a "View as" role preview
- **Site geo-radius** with per-site clock-in, bay numbers and marshalling

## 2. What this corrects

| I had specified | The truth |
|---|---|
| Geo-fencing is new, needs a mobile app, deferred | It **already works**, event-driven from the driver app |
| Track a **trip** with a vehicle manifest | Track a **job** — one vehicle, one direction, plus drop-offs |
| Boundary geometry determines arrival | The **driver's tap** determines arrival; geometry is a helper |
| Transporter load is one object | A transporter load is **several jobs** sharing a driver |
| No continuous tracking needed | The existing app **does** show live positions |

The trip model was invented to handle transporters. The existing app solves the same problem with
**jobs plus drop-offs**, which is simpler and already in daily use. Unless the client says otherwise, the
job model is the one to follow — it matches the tool drivers already understand.

## 3. The three best ideas in the existing app

**Location freshness, stated honestly.** *"Last location 14 min ago — phone locked or app in background."*
Every tracking system has stale data; the usual failure is showing a pin that looks live when it is not,
so a dispatcher decides on a car that has already moved. This app states the age and the cause. Cost to
build: nothing. `LOG-R-67…69`.

**Driving time separated from working time.** *"Driving time is the whole journey minus the stops the
driver logs (fuel, dropping someone off, drop-offs, breaks). Driving time over the allowance counts as
overtime."* This is the difference between a tracking tool and a surveillance tool: it measures time on
the road without punishing a driver for refuelling. `LOG-R-54…57`.

**The yard log.** Position is not a field, it is an append-only history — dropped by Jamal, later seen in
a stock check by Mo Manager, with the previous position retained. It is the same idea as the field-level
change log applied to physical location, and it makes "who moved it and when" always answerable.
`LOG-R-70…73`.

## 4. The question this raises

`OD-LOGAPP-3` is now the largest open question in the programme: **replace, integrate, or leave alone?**

- **Replace** — our logistics module must match everything in §2 of the new document. Far larger scope.
- **Integrate** — exchange jobs and arrivals with the existing app, and build much less.
- **Leave alone** — logistics stays separate; the new platform only records locations.

This changes the size of the logistics module by a large multiple. It should be answered before any
logistics code is written — and it may make the whole module largely unnecessary.

I have not assumed an answer. The module doc keeps its specification but marks the superseded sections,
per the client's "do not delete" instruction.

## 5. Files changed

Added:
- `docs/legacy/EXISTING_LOGISTICS_APP.md` — the full capability inventory, as a parity target
- `docs/journal/2026-12-03-existing-logistics-app.md`

Modified:
- `docs/product/modules/M-LOGISTICS.md` — new §0 correction, §14 corrected job model (`LOG-R-44…73`),
  §15 rewritten open questions; the superseded trip sections retained and marked
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-LOG-009/012/012a/012b` corrected to the job model;
  `FR-LOG-016…026` added
- `docs/product/USER_STORIES.md` — `US-LOG-007…014` with acceptance criteria
- `docs/TRACEABILITY_MATRIX.md`, `docs/engineering/TESTING_STRATEGY.md` — `TST-LOG-011…018`
- `docs/engineering/PARITY_MATRIX.md` — `PAR-169…178`; counts to 98
- `docs/product/END_TO_END_FLOW.md` — **v1.3**
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 6. Next step

The client should answer `OD-LOGAPP-1…6`, above all whether the existing application is live in
production and whether it is to be replaced. Until then, logistics specification work is speculative.
