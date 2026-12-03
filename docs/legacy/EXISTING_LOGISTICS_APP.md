# Existing Logistics Application — Parity Target

> **Owner:** Technical Lead
> **Canonical artefacts:** the capabilities of the client's live logistics app, as observed on 2026-12-03
> **Status:** Observed from screenshots of a working application ("Cargem Logistics · Demo")
> **Related:** [M-LOGISTICS](../product/modules/M-LOGISTICS.md) · [PARITY_MATRIX](../engineering/PARITY_MATRIX.md) · [LEGACY_SYSTEM_ANALYSIS](./LEGACY_SYSTEM_ANALYSIS.md)

---

## 1. Why this document exists

The planning set described logistics as a set of screens **inside the FileMaker system**, with
geo-tracking as a new idea to be designed. That was wrong.

The client already runs a **separate, working logistics web application** — "Cargem Logistics" — which
already does live driver tracking, job dispatch, a driver app with clock-in, a yard map, bodywork
management, appraisals and driver rota. It is far ahead of what I had specified.

**Consequences, recorded plainly:**

1. Logistics is **not a greenfield design**. It is a **parity target**: the new platform must at least
   match it, and can then extend it.
2. Geo-fenced tracking **already exists and works**. It is not a future mobile-app dependency.
3. Several capabilities I had not specified exist and must be added: **jobs**, **driver clock-in**,
   **yard map**, **bodywork**, **appraisals**, **shifts and rota**, **fuel cards**, **arrival photos**,
   **damage marking**, **route replay**, **allowed driving time**.
4. My `M-LOGISTICS` design assumptions about the mobile dependency (§7.4) are **superseded** — see §8.

## 2. The application at a glance

| Tab | Purpose |
|---|---|
| Dashboard | Live map, arrivals today, clocked-in / on-a-job counts, live activity feed |
| Jobs | Create and dispatch jobs; today, tomorrow, planned, waiting |
| Calendar | Month view of jobs per day with outcome counts |
| Appraisals | Vehicle check-in queue, accept / issues / reject, damage marking, CSV export |
| Shifts & rota | Week grid of driver shifts, hours, fuel card, copy last week, print |
| Users | Logins with app-access roles and a first-sign-in code |
| Sites | Sites with geo radius, clock-in, bay number, marshalling, garage/bodyshop tags |
| Settings | Allowed driving time, Google Maps, data deletion policy |
| Find a car | Yard plan with rows and sections, car location, arrival photo |
| Bodywork | Kanban of bodywork providers and their cars, price approval |
| Reports | Reporting |

Bottom-left **"View as"** switcher: `Admin`, `Manager`, `Marshal`, `QC`, `Stock`, `Driver`, `Yard`,
`Yard link`, `Bodyshop`. This is a role-preview tool — an excellent idea worth copying.

## 3. Live tracking — already working

The dashboard map shows **named driver pins on a live map** (`Priya · AH20CL`, `Tom · PY22EIV`,
`Jamal · DW21FBL`, `Daniel · AG17BWT`), with the four sites plotted (`PREP`, `THAMES`, `CAR FIXERS`,
`DIRECT MOTORING GROUP`, `ONYX BODYWORK`).

| Observation | Detail |
|---|---|
| Position | Driver pins update live; a car shows "Location just now" |
| Feed | *"Arrived: Daniel Okafor arrived at Rainham (bay 22) with OM21DOV · 1h 05m"* |
| Per-job timing | total time, driving time, allowed, over allowed, Google said, on site |
| Route replay | A **"Replay route"** button shows the actual path taken on the map |
| Tolerance | *"Google says 35…"* — the app compares actual driving to Google's estimate |

**Key insight:** tracking works because the **driver uses the app** — `Tapped Start`, `Left Beckton yard`,
`Arrived`. It is event-driven from a driver workflow, not passive background GPS. That is a materially
simpler and more reliable design than the one I had proposed.

## 4. Jobs — the core unit of logistics

The app's unit of work is the **job**, not the vehicle.

### 4.1 Add a job

| Field | Notes |
|---|---|
| Driver | Assignable now or `Assign later` |
| For | Date, with `Today` / `Tomorrow` shortcuts |
| Type | `Delivery` or `Pickup` |
| Registration | The vehicle, entered as a reg (`AB12 CDE`) |
| Going to | Destination site |
| Notes for the driver | e.g. *"Keys are in reception. Park in bay 4. Collect Tom on the way"* |
| Drop-offs on the way | Optional list: place, name (e.g. *Car Fixers*), what for, distance tolerance (`150 m`) |
| Add job | *"Driver, date and destination stay selected so you can add several in a row. Leave the driver as 'Assign later' to plan jobs now and give them out later."* |

### 4.2 Job list and states

`Waiting`, `Planned`, `No driver yet`, and from the day view also `Done` and `Over time`.

Each row shows: FOR (today/tomorrow), driver, reg, type, going to (with `via Car Fixers, Prep`), notes,
added time, status, and `Remove`.

### 4.3 Job detail

Timeline of events with timestamps: `Tapped Start` (with *"Car check: 49,698 mi · 1 damage found"*),
`Left Beckton yard` (*"Job clock starts here"*), `Arrived`. Metrics: total time, driving time, allowed,
over allowed, Google said, on site.

## 5. Clock-in and presence

- Sites have an **arrival radius** (250 m, 150 m) shown on a map with a circle.
- **"Drivers can clock in here"** is a per-site toggle.
- `Clock-in` badges appear on sites where it is enabled.
- Dashboard shows **"5 CLOCKED IN"** and **"4 ON A JOB"**.
- Arrival raises a **toast** with a `Photo` button — *"Arrived … with OM21DOV · 1h 05m"*.

## 5a. Location freshness — how the app handles stale GPS honestly

The driver panel does not pretend a position is current. Each driver shows a status and, where relevant,
an explanation:

| Shown | Meaning |
|---|---|
| `Location just now` | A fix within the last moment |
| `Last location 14 min ago — phone locked or app in background` | The app cannot report because the device is asleep |
| `Free · No jobs finished yet today` + `3 jobs waiting` | Available, with workload visible |
| `Clocked in · 15:05` | Present but not yet on a job |
| `On job` | Active |
| `Pickup driver` | Role distinction |

**Judgement — this is the best small detail in the whole application.** Every tracking system eventually
has stale data. The usual failure is to show a pin that *looks* live when it is fifteen minutes old, so a
dispatcher makes a decision on a car that has already moved. This app instead **states the age and the
likely cause**. It costs nothing to build and removes an entire class of wrong decisions.

| ID | Rule |
|---|---|
| LOG-R-67 | A location reading carries its age, and the UI always shows it rather than implying freshness. |
| LOG-R-68 | A stale reading names the likely cause (phone locked, app in background) instead of hiding the gap. |
| LOG-R-69 | Stale data is never used for an automatic location change; only fresh, in-job events move a vehicle. |

## 6. Yard map and "Find a car"

A **plan of the Beckton yard**: prep units, grey areas, rows and sections, health check, valet, stock
areas, staff parking, gate. **242 cars parked**, with counts per section tile.

Tap a section → the cars in it. Search a reg → the car's exact position:

> `CM20WKT` · **PARKED** · Beckton · Row 6 · Section 1 · New in / MPI
> *Dropped by Jamal Hussain · Thu 03 Dec at 14:41 · came from Prep*

With an **arrival photo** and `Open the job`.

### 6a. The yard log — position is a history, not a field

The "Find a car" panel does not just say where a car is; it says **how it got there**:

> **SEEN IN THE STOCK CHECK** · Beckton · Row 6 · Section 2 · New in / MPI
> *Logged by Mo Manager · Thu 03 Dec at 10:54 (4 h ago)*
> *Before that: Beckton · Row 6 · Section 2 · New in / MPI, dropped by Jamal Hussain 6 h ago*

Followed by a **Yard log** of entries (`Row 6 · Section 2 · New in / MPI` — `Mo Manager`,
`Jamal Hussain (dropped off)`) and **Recent moves** with journey and time left.

**Judgement:** this is a genuine improvement on a single `location` field, and it is the same idea as the
field-level change log applied to physical position. A car's yard position is a **sequence of attributed
events**, so "who moved it and when" is always answerable. A `stock check: 242 to find` control suggests
periodic yard audits, where a manager confirms cars are where the system thinks they are.

| ID | Rule |
|---|---|
| LOG-R-70 | A vehicle's yard position is an append-only log of attributed entries — dropped off, moved, seen in a stock check — with actor and time. |
| LOG-R-71 | The current position is the latest entry, and the previous position is shown alongside it, not discarded. |
| LOG-R-72 | A **stock check** records that a manager physically confirmed a car at a position, distinct from a movement. |
| LOG-R-73 | A stock-check view lists vehicles not yet confirmed, so a yard audit can be completed in a pass. |

## 7. Bodywork

A **kanban by bodywork provider** (`Car Fixers`, `Direct Motoring Group`, `LA Motors`, `Onyx Bodywork`)
with cars as cards showing reg, fault (`Rear bumper respray`, `Alloy wheel`, `Dent`, `Paint`,
`Windscreen`, `Smart repair`, `Panel replace`), price and days in.

Counters: `Need a price`, `To approve`, `In work`, `Ready`, `Driver booked`, `On the way`.

Price approval modal: reg, `Price to approve`, provider, job lines with prices (`Rear bumper respray
£220`, `Alloy wheel £65`), `Approve £285` / `Decline` / `+ Add a job to price` / `Remove`, and a
**History** timeline (`Sent in 15:00 Mon 30 Nov · Mo Manager`, `Priced 13:00 Thu 03 Dec`).

Alerts at the top of every screen: *"Onyx Bodywork: WR21KJH is ready to collect"*,
*"Onyx Bodywork priced LK68RTA: £285"* with actions `Send a driver` / `View` / `Look and approve`.

## 8. Appraisals (vehicle check-in)

Delivered cars wait in a **check-in queue** with site, bay and driver, and how long they have waited
(*"arrived 3 h ago"*, *"arrived just now"*).

Filters: period (last 7 days), site, outcome. `Export CSV`.
Stats: `CHECKED IN 48`, `ACCEPTED 37`, `WITH ISSUES 11`, `REJECTED 0`, `DAMAGES MARKED 86`.

**This is the missing half of the "arrival" story in my spec** — a vehicle is not simply "arrived"; it is
checked in, inspected for damage, and accepted or rejected.

## 9. Shifts, rota and drivers

Week grid: driver rows against days, each cell a shift (`07:30–16:30 Beckton`), with **hours per week**
(50.0, 54.0), a **fuel card** tick per driver, `Copy last week`, `Print`, `This week`, and per-day
**"Drivers on"** counts.

Notes under the grid: *"Tap an empty day to add a shift, drag a shift to another driver, or edit in the
driver panel."*

## 10. Users and app access

`Create login` with full name, company role, and **App access**: `Admin`, `Manager`, `Marshal`, `QC`,
`Stock`, `Driver`, `Yard`, `Yard link`, `Bodyshop`. *"They get a 4-digit code for their first sign-in."*

Roles described in the app:

| Role | Described as |
|---|---|
| Admin | Everything a manager can do, plus users, sites, settings, deleting old data |
| Manager | … |
| Marshal | Sees arriving at their site and does the vehicle appraisal |
| QC | … |
| Stock | … |
| Driver | … |
| Yard / Yard link | … |
| Bodyshop | … |

## 11. Settings

- **Allowed driving time** — *"the app asks Google Maps how long it should take with current traffic.
  **Driving time** is the whole journey minus the stops the driver logs (fuel, dropping someone off,
  drop-offs, breaks). Driving time over the allowance counts as **overtime**."* Configured as
  `extra % on top of Google's time` + `plus fixed minutes`. Example: *Google says 30 min → 46 min of
  driving allowed (stops don't count)*.
- **Change history** for settings.
- **Google Maps** integration state.
- **Delete old data** — media older than N days (default 90); *"Keeps every job, time and report figure —
  only the walkaround videos, arrival photos and receipt photos go."*

**Judgement:** the allowed-driving-time rule is a genuinely thoughtful piece of policy. It distinguishes
*driving* from *working*, tolerates stops, and turns the difference into overtime. It is the kind of rule
that prevents the tracking feature from becoming a disciplinary tool by accident.

## 12. What this means for the specification

| My earlier position | Corrected position |
|---|---|
| Geo-fencing is new and needs a mobile app | It **exists and works**, driven by driver app events |
| Track the **trip** with a vehicle manifest | Track the **job** (delivery or pickup) with one vehicle and optional drop-offs |
| `IN_TRANSIT` derived from boundary crossings | States come from **driver actions**: start, leave yard, arrive |
| No continuous tracking needed | The existing app **does** show live driver positions on a map |
| Privacy risk from continuous tracking | The app already does it; the policy question is real but not new |
| Driver assignment per trip | Jobs are **assigned to a driver**, planned ahead or left unassigned |

**The most important correction:** my trip-based model was invented to handle transporters. The existing
app handles the same problem with **jobs plus optional drop-offs**, which is simpler and already proven in
use. Unless the client says a transporter load must be one unit, **job-per-vehicle with drop-offs is the
model to follow**, because it matches the tool the drivers already use.

## 13. Open questions raised

| ID | Question |
|---|---|
| `OD-LOGAPP-1` | Is this logistics app **already live** in production, or a demo/prototype? The title says "Demo". |
| `OD-LOGAPP-2` | Does it write to the FileMaker system, or is it a standalone silo? |
| `OD-LOGAPP-3` | Should the new platform **replace** it, or **integrate** with it? |
| `OD-LOGAPP-4` | Is the source code available to the delivery team? |
| `OD-LOGAPP-5` | Are the drivers' phones/tablets already provisioned for it? |
| `OD-LOGAPP-6` | Who built it, and is there an agreement that constrains what we may reuse? |
