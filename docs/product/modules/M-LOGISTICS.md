# Module: Logistics (Vehicle Movement Between Sites)

> **Owner:** Product & Engineering
> **Canonical artefacts:** Logistics module specification, site/geo model, `LOG-R-*` rules, `OD-LOG-*` questions
> **Status:** **Corrected 2026-12-03** — an existing working logistics application was discovered. See §0.
> **Related:** [M-NEW_IN](./M-NEW_IN.md) · [M-DUE_IN](./M-DUE_IN.md) · [EXISTING_LOGISTICS_APP](../../legacy/EXISTING_LOGISTICS_APP.md) · [PRODUCT_REQUIREMENTS §6.16](../PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

---

## 0. Correction: a working logistics application already exists

**Read [EXISTING_LOGISTICS_APP.md](../../legacy/EXISTING_LOGISTICS_APP.md) before this document.**

The client already runs a separate, working "Cargem Logistics" web application with live driver
tracking, job dispatch, a driver app with clock-in, a yard map, bodywork management, vehicle appraisals,
driver rota and settings. It is far ahead of what this document had specified.

**Three things in this document are wrong as a result:**

| Written here | Reality |
|---|---|
| Geo-fencing is new and depends on a future mobile app (§7.4) | It **already works**, driven by driver app events: `Tapped Start`, `Left yard`, `Arrived` |
| The unit of tracking is a **trip** with a vehicle manifest (§7.1) | The existing unit is a **job** — one vehicle, delivery or pickup, with optional drop-offs |
| `IN_TRANSIT` is derived from boundary crossings | Status comes from **explicit driver actions**, which is simpler and already proven |

§§7.1–7.4 below are retained because the client has asked for nothing to be deleted, but they are
**superseded**. The corrected model is in §14.

## 1. What Logistics is

Logistics moves vehicles between sites and records where every car is. It sits across the whole life of
a stock vehicle: after arrival at Beckton, out to prep, back, out to sales, and to MOT.

Today this is **tracked manually in the FileMaker system** — a driver changes the location by clicking a
button — **and in the separate logistics application**, which already provides live tracking and job
dispatch. The new platform must reach parity with that application and can then extend it.

## 2. The four sites (confirmed)

| Site | Role | What happens there |
|---|---|---|
| **Beckton** | Intake | Every car lands here first after auction |
| **Canning Town** / **Prep Centre** | Workshop | Major repair and workshop work |
| **Rainham** | Sales centre | Prepared cars go here after MPI and Health Check |
| **Thames** | Overflow storage | **Nothing is done here.** Cars are held temporarily when Beckton has no space |

**Judgement — Thames is the interesting one.** It is pure storage, so a car sitting at Thames is
**costing money and ageing** while producing nothing. Any logistics report that treats Thames like the
other sites hides that. Thames should have its own ageing metric and appear in "cars parked doing
nothing" reporting.

| ID | Rule |
|---|---|
| LOG-R-1 | Sites are reference data with a code, name, purpose (`INTAKE`, `WORKSHOP`, `SALES`, `STORAGE`, `MOT`) and an optional geo boundary. |
| LOG-R-2 | `Thames` is typed `STORAGE`; time at a storage site is reported separately from time at a working site. |
| LOG-R-3 | `MOT` is a movement destination, not a site with a fixed boundary. |

## 3. The worklist (confirmed from capture)

Grouped by **current location** (`Beckton` shown), with sub-groups by priority status and a count each.

| Column | Note |
|---|---|
| Indicator squares | Two squares: **violet = MPI done**, **green = health check done** |
| Priority group | `Priority (5)`, `In Que (9)`, then the remaining (89) |
| VRM | — |
| MOT expiry | Colour-coded: red = expiring soon, black = fine (§8) |
| Price | — |
| Viewing / Handover / Delivery | Scheduled event flags |
| Current Location | Where the car is now |
| Status | Logistics status (§4) |
| Move To | Where it is destined (§5) |
| Key No. | — |
| Task icon | Lit when the car has open tasks (§9) |

| ID | Rule |
|---|---|
| LOG-R-4 | The worklist groups by current location, then by logistics status, with a count per group. |
| LOG-R-5 | The MPI and health-check indicators are derived from the inspection records, never stored as a display flag. |
| LOG-R-6 | Rows are actionable in place: status and destination change without opening the vehicle. |

## 4. Logistics status — a separate concern from vehicle status

The status picker offers **`Priority`, `Next`, `Handover`, `Delivery`, `Viewing`, `In Que`**.

These are **movement priorities**, not the vehicle's lifecycle status (`New In`, `In Stock`, `Reserved`,
`Sold`). A car can be `In Stock` and `Priority`, or `Reserved` and `Viewing`.

| ID | Rule |
|---|---|
| LOG-R-7 | Logistics status is a **separate field** from vehicle lifecycle status. It must not be merged into it. |
| LOG-R-8 | The six values are reference data, ordered, and drive worklist grouping and sort order. |
| LOG-R-9 | Changing logistics status does not change the vehicle lifecycle status. |

**Judgement:** this is exactly the trap flagged in `OD-NEWIN-1`. If logistics status were folded into
the vehicle status enum, the lifecycle would gain six meaningless states and every downstream report
would need to filter them out. Keeping them separate costs one column and saves the whole reporting
model.

## 5. Current location vs Move To — a fact and an intention

The screen has both, and they mean different things:

| Field | Meaning | Set by |
|---|---|---|
| **Current Location** | Where the car physically is | Arrival detection, or manual location change |
| **Move To** | Where it is meant to go next | Dispatcher / delivery driver |

| ID | Rule |
|---|---|
| LOG-R-10 | `current_location` is a fact and changes only on a recorded movement. |
| LOG-R-11 | `move_to` is an intention and never implies the car has moved. |
| LOG-R-12 | A car whose `move_to` differs from `current_location` is **awaiting movement** and can be listed as such. |
| LOG-R-13 | An arrival at a site not matching `move_to` is accepted but flagged, because it usually means a change of plan nobody entered. |

**Judgement:** the legacy screen already draws this distinction, which is good design. The danger is
reporting on the wrong one — "cars at Rainham" must come from Current Location, never Move To.

## 6. Manual movement (the legacy behaviour)

A **Location Change** action offers one button per route, grouped by destination colour:

| Observed button | Meaning |
|---|---|
| `Beck>Prep` | Beckton → Prep Centre |
| `Thm>Prep` | Thames → Prep Centre |
| `Beck>Thm` | Beckton → Thames |
| `Thm>Beck` | Thames → Beckton |
| `Prep>Beck` | Prep Centre → Beckton |
| `Beck>Rhm` | Beckton → Rainham |
| `Thm>Rhm` | Thames → Rainham |

**The colour encoding is good UX and worth keeping:** blue = destined for Prep, magenta = for Thames,
green = for Beckton, cyan = for Rainham. One glance tells the dispatcher where the car is going, which
matters when eight similar buttons sit in a popup.

| ID | Rule |
|---|---|
| LOG-R-14 | A manual location change records from-site, to-site, actor, timestamp and reason, and appends to location history. |
| LOG-R-15 | Routes are configuration, not hard-coded buttons: a new site or route is data. |
| LOG-R-16 | A movement to `Thames` prompts for the reason (overflow), because storage has a cost implication. |
| LOG-R-17 | A manual change while the vehicle is under a geo-tracked movement closes that movement rather than conflicting with it. |

## 7. Geo-fenced automatic tracking — the new capability

> *"client wants to create a system if a car or driver who is using the application leave with one of the
> car from a certain geo boundaries it will show in transit and if reached one of the designated area it
> will update the location."*

This is a real capability, and a real design problem. Stated plainly:

### 7.1 What is actually being tracked

**The phone is not the car.** The car has no tracker, so the system infers vehicle location from the
**driver's device**. That device must be attached to a **trip**, and the trip carries the cars.

**A driver moves several cars on one transporter** (client-confirmed 2026-12-03). That changes the
model: the unit of tracking is the **trip**, not the vehicle. One trip has one driver, one device, one
route, and **many vehicles**.

| ID | Rule |
|---|---|
| LOG-R-18 | A tracked movement is a **trip**: one driver, one origin, one intended destination, a manifest of vehicles, and a start time. |
| LOG-R-19 | A trip's manifest may hold **one or many vehicles** — the transporter case is first class, not an exception. |
| LOG-R-20 | Each vehicle on a trip is `IN_TRANSIT` individually and resolves to the destination individually, because a transporter can be partially unloaded. |
| LOG-R-20a | A vehicle may be on at most one active trip at a time; a second attempt is refused with a conflict. |
| LOG-R-20b | A vehicle may be **removed from a manifest before departure** (it was loaded in error); after departure, removal requires an explicit reason. |
| LOG-R-20c | A trip records its capacity so a dispatcher cannot list eleven cars on a five-car transporter. |

**Judgement — why per-vehicle assignment would have been wrong.** With one assignment per car, a
transporter moving six cars means six devices or six assignments on one device, and a single arrival
event would have to fan out to six vehicles anyway. Making the **trip** the aggregate gets the reality
right: one movement, one set of boundary events, a manifest of affected cars. It also gives the client
something genuinely useful — a **trip record** showing what was moved where, by whom, and when, which
is exactly what a dispatcher needs when a car is missing.

The partial-unload case is why `LOG-R-20` resolves **per vehicle**. A transporter may drop two cars at
Prep, three at Rainham, and return to Beckton with one. The trip has several **stops**, and each
vehicle's location resolves against the stop where it left the vehicle.

| ID | Rule |
|---|---|
| LOG-R-20d | A trip may have multiple **stops**; each vehicle is resolved to the site of the stop at which it was unloaded. |
| LOG-R-20e | A vehicle still aboard at the final stop is resolved to that final site and flagged, because it was expected elsewhere. |

### 7.2 The three events

The client confirmed the requirement is only **in transit** and **arrived** — not continuous tracking.

| Event | Trigger | Effect |
|---|---|---|
| **Departure** | Device leaves the boundary of the trip's origin site and **dwells outside** for a configured time | Every vehicle on the manifest shows `In Transit` |
| **Arrival** | Device enters the boundary of a designated site and **dwells inside** for a configured time | Vehicles unloaded at that stop resolve to that site |
| **No change** | Movement inside a boundary, or a brief excursion | Nothing recorded |

| ID | Rule |
|---|---|
| LOG-R-21 | A departure is only recognised after the device has been outside the boundary continuously for a dwell period, default **2 minutes**. |
| LOG-R-22 | An arrival is only recognised after the device has been inside the target boundary continuously for a dwell period, default **2 minutes**. |
| LOG-R-23 | GPS fixes below a configured accuracy (default **50 m**) are ignored for boundary decisions. |
| LOG-R-24 | Boundary radius per site is configuration, because Beckton and Thames are not the same size. |
| LOG-R-25 | A boundary crossing never overwrites a `current_location` that was set manually and more recently, unless the crossing has higher confidence. |
| LOG-R-26 | Every automatic change is recorded with `source = GEOFENCE`, the device accuracy, and the dwell evidence, so a disputed update can be explained. |
| LOG-R-26a | **No continuous position is requested, stored or derived.** The device reports only whether it is inside or outside each boundary — the facts the requirement needs and nothing more. |

**Judgement — why dwell time and accuracy matter.** A car driving past Thames on the A13 must not be
recorded as delivered to Thames. GPS in a vehicle in an urban area wanders by tens of metres; a naive
"inside the circle" test produces false arrivals all day. Dwell time plus an accuracy floor is the
difference between a feature staff trust and one they switch off.

### 7.3 `In Transit` is a state, not a gap

Between departure and arrival the vehicle has a genuine status. It is not "unknown".

| ID | Rule |
|---|---|
| LOG-R-27 | A vehicle between departure and arrival is `IN_TRANSIT`, with the origin site, the destination intention, the driver and the departure time. |
| LOG-R-28 | `IN_TRANSIT` appears in the worklist and in location reporting as its own state. |
| LOG-R-29 | A vehicle that has been `IN_TRANSIT` beyond a configured maximum (default **8 hours**) is flagged as **stalled** and listed for a dispatcher. |

`LOG-R-29` matters: without it a movement that never completes silently disappears, and the car is
effectively lost from the worklist.

### 7.4 The dependency nobody should be surprised by

Automatic tracking needs a client that can report location **in the background, reliably, with
permission**. A browser tab in a van does not survive that. Two options:

| Option | Consequence |
|---|---|
| **Progressive web app** with background geolocation | Works on Android; **unreliable on iOS Safari** in practice |
| **Native mobile app** | Reliable on both; this is the mobile app already deferred in ADR-041 |

| ID | Rule |
|---|---|
| LOG-R-30 | Automatic geo-fencing is **not** part of the web SPA. The web screen shows status and allows manual movement. |
| LOG-R-31 | Until a mobile client exists, the module works fully on manual movement — geo-fencing is additive, never a prerequisite. |

**This is the honest constraint.** The client asked for automatic detection today, while the mobile app
is deferred beyond the 16 weeks. So the module must ship and be useful **without** it, and the automatic
behaviour lands when a mobile client does. Raised as `OD-LOG-1` for a decision, not assumed.

### 7.5 Privacy and legal position

Tracking a member of staff's location is **personal data processing**, and in the UK needs a lawful
basis and a transparent policy. The client confirmed the requirement is only **in transit** and
**arrived**, which makes the compliant design the easy one.

| ID | Rule |
|---|---|
| LOG-R-32 | Location is collected **only while a trip is active**, from departure to final arrival, never through the shift. |
| LOG-R-32a | The device reports **inside/outside boundary facts only** — no continuous position is transmitted, stored or reconstructed (`LOG-R-26a`). |
| LOG-R-33 | Raw location trails are **not retained**. The system stores boundary-crossing events, the stop at which vehicles were unloaded, and dwell evidence. |
| LOG-R-34 | The driver sees the trip state and that tracking is active, in the application. |
| LOG-R-35 | Location data is not used for performance monitoring, and that restriction is recorded. |
| LOG-R-36 | Location events are retained per the retention policy and are subject to a data-subject request like any other personal data. |

**Judgement — the client's narrower requirement removed the risk.** Continuous tracking would have needed
a policy conversation, an impact assessment and a much harder argument about proportionality. "In
transit" and "arrived" need only boundary facts. That is less data, less risk, and it is genuinely all
the business needs — nobody has asked where the driver stopped for lunch.

## 8. MOT expiry indicator (confirmed)

MOT expiry dates render in **red** for imminent/lapsed and **black** otherwise.

| ID | Rule |
|---|---|
| LOG-R-37 | The MOT expiry threshold is configuration (default **30 days**), not a hard-coded date test. |
| LOG-R-38 | A lapsed MOT renders distinctly from a soon-to-expire one; they are different problems. |

## 9. Task indicator (confirmed)

A task icon is lit where open tasks exist, with a tooltip: *"this icon means tasks is due for this car"*.
The expanded panel shows vehicle, last service (date and mileage) and its tasks, e.g.
`Pending / Repairs / SOS CALL SYSTEM FAILURE`, `Pending / Repairs / BC BUTTON IN-OPERATION`.

| ID | Rule |
|---|---|
| LOG-R-39 | The task icon is derived from open tasks, not a stored flag. |
| LOG-R-40 | The logistics expanded row shows the vehicle's outstanding tasks so a dispatcher does not send a car with known faults to sales. |

**Judgement:** showing defects on the logistics screen is quietly important. A car with a pending "SOS
call system failure" should not be delivered to a customer because a dispatcher did not see the
workshop's list.

## 10. Movement for MOT

| ID | Rule |
|---|---|
| LOG-R-41 | `MOT` is a movement destination like any site, recorded with departure and return. |
| LOG-R-42 | A vehicle away for MOT is `IN_TRANSIT` and appears in the worklist with its expected return. |
| LOG-R-43 | A completed MOT test may be appended to the vehicle record from the logistics flow (§M-DUE_IN 15.1). |

## 11. Data model (draft)

| Entity | Purpose |
|---|---|
| `sites` | Code, name, purpose, address, geo centre and radius, active |
| `site_boundaries` | Optional polygon override where a radius is too crude |
| `trips` | One transporter movement: driver, origin, intended destination, capacity, started_at, ended_at, status |
| `trip_stops` | Ordered stops on a trip: sequence, site, arrived_at |
| `trip_vehicles` | Manifest: trip, vehicle, loaded_at, unloaded_at, unloaded_at_stop, removed_reason |
| `vehicle_location_history` | Append-only location changes with source and actor |
| `logistics_status` | The six priorities, ordered, as reference data |
| `location_events` | Boundary crossing per trip with accuracy and dwell, no raw trail |

`vehicles.current_location_id` remains the denormalised current fact, written only by a movement or a
trip unload. There is **no per-vehicle assignment table**: the trip is the aggregate, and the manifest
is its membership.

## 12. Permissions (draft)

`logistics.view` · `logistics.move` · `logistics.trip.create` · `logistics.trip.dispatch` ·
`logistics.set_status` · `logistics.geofence.override` · `logistics.report`

## 14. The corrected model — jobs, not trips (2026-12-03)

This section supersedes §7.1–7.4 and is the model to build.

### 14.1 The unit is a job

| Concept | Definition |
|---|---|
| **Job** | One movement of **one vehicle** — `DELIVERY` or `PICKUP` — assigned to a driver and a date |
| **Drop-off** | An optional stop on the way, with place, name, purpose and tolerance |
| **Event** | A driver action with a timestamp: `Tapped Start`, `Left yard`, `Arrived` |

A transporter load is therefore **several jobs sharing a driver and a time window**, not one object. The
existing application already works this way and the drivers already understand it.

| ID | Rule |
|---|---|
| LOG-R-44 | A job is one vehicle, one direction (`DELIVERY` or `PICKUP`), one date, an optional driver and a destination. |
| LOG-R-45 | A job may carry any number of **drop-offs**, each with place, name, purpose and a distance tolerance. |
| LOG-R-46 | Jobs are created with the driver, date and destination retained across additions, so a dispatcher can enter a run in one pass. |
| LOG-R-47 | A job may be created with **no driver yet** (`Assign later`) and assigned afterwards; the worklist shows it as `No driver yet`. |
| LOG-R-48 | Job states: `Waiting`, `Planned`, `No driver yet`, `On the road`, `Done`, `Over time`. |
| LOG-R-49 | The driver's actions — start, leave yard, arrive — set the state and stamp the timeline. Boundary geometry is **not** the primary signal. |

### 14.2 Tracking is event-driven, not passive

The existing app records **`Tapped Start` → `Left Beckton yard` → `Arrived`**, each with a timestamp, and
shows a live map position while the job runs.

| ID | Rule |
|---|---|
| LOG-R-50 | A driver starts a job in the app; the start records the odometer and a damage check. |
| LOG-R-51 | Leaving the origin yard starts the **driving clock**; stops the driver logs are excluded. |
| LOG-R-52 | Arrival records the site, bay and an optional photo, and closes the job. |
| LOG-R-53 | The live map shows driver positions during active jobs, as the existing application does. |

**What remains from my earlier design:** the **accuracy and dwell** ideas are still useful for detecting
arrival automatically as a convenience, but they are no longer the mechanism. The driver's tap is
authoritative; geometry is a helper.

### 14.3 Driving time, stops and overtime

This is the existing app's most thoughtful rule and should be copied exactly:

> *"The app asks Google Maps how long it should take with current traffic. **Driving time** is the whole
> journey minus the stops the driver logs (fuel, dropping someone off, drop-offs, breaks). Driving time
> over the allowance counts as **overtime**."*

Allowance = Google's estimate **+ extra % + fixed minutes** (observed default: +20% and +10 minutes, so
*Google says 30 min → 46 min allowed*).

| ID | Rule |
|---|---|
| LOG-R-54 | Each job compares actual driving time against an allowance derived from the map estimate plus configured percentage and fixed minutes. |
| LOG-R-55 | Driver-logged stops are excluded from driving time, so a fuel stop is not penalised as lateness. |
| LOG-R-56 | Excess over the allowance is recorded as **overtime** on the job and in reports, not as a failure. |
| LOG-R-57 | The allowance is configuration with a change history, because it is a policy the client will tune. |

**Judgement:** this is the difference between a tracking tool and a surveillance tool. By separating
driving from working and tolerating stops, it measures what the business cares about — time on the road —
without punishing a driver for stopping to refuel or help at a drop-off. Any redesign must preserve it.

### 14.4 Capabilities added by this discovery

| Capability | Why it matters |
|---|---|
| **Vehicle appraisal at check-in** | A car is not simply "arrived"; it is checked in, inspected for damage, and accepted, flagged or rejected (`CHECKED IN 48 / ACCEPTED 37 / WITH ISSUES 11 / REJECTED 0 / DAMAGES MARKED 86`) |
| **Yard map with rows and sections** | Finding a specific car among 242 in a yard is a real daily problem; the plan view plus reg search solves it |
| **Arrival photo** | Evidence of condition at handover between sites |
| **Bodywork kanban by provider** | Price approval, jobs per provider, and a history per vehicle (`Sent in` → `Priced` → `Approve`) |
| **Driver rota with hours and fuel cards** | Weekly shifts per driver, total hours, `Copy last week`, `Print` |
| **App-access roles** | `Admin`, `Manager`, `Marshal`, `QC`, `Stock`, `Driver`, `Yard`, `Yard link`, `Bodyshop`, with a first-sign-in 4-digit code |
| **"View as" role switcher** | Lets an admin see the app as another role — worth copying as a support and training tool |
| **Site arrival radius** | 250 m / 150 m circles, clock-in enabled per site, per-site bay numbering |
| **Media retention policy** | Delete media older than N days while keeping every job, time and report figure |

### 14.5 New requirements from the discovery

| ID | Requirement |
|---|---|
| LOG-R-58 | A job records odometer and a damage check at start, and a photo at arrival. |
| LOG-R-59 | Arriving vehicles enter an **appraisal queue** per site with wait time, bay and driver. |
| LOG-R-60 | An appraisal outcome is `ACCEPTED`, `WITH_ISSUES` or `REJECTED`, with damages marked individually. |
| LOG-R-61 | A yard plan records row and section per vehicle, searchable by registration, showing arrival photo and origin. |
| LOG-R-62 | Bodywork jobs are held per external provider with price, status and a per-vehicle history, and require price approval before work starts. |
| LOG-R-63 | Driver shifts are planned weekly with hours totalled, copied from the previous week and printable. |
| LOG-R-64 | App-access roles are assigned per user with a first-sign-in code, distinct from the platform privilege sets. |
| LOG-R-65 | An admin may preview the application as another role without changing their own permissions. |
| LOG-R-66 | Media older than a configured age is deleted on a schedule; job, time and report data is never deleted by that job. |

### 14.6 The question this raises

`OD-LOGAPP-3` is now the most important open question in the programme: **does the new platform replace
this application, integrate with it, or leave it alone?**

- **Replace:** our logistics module must reach parity with everything in §2–§11, which is a much larger
  scope than previously estimated.
- **Integrate:** the new platform exchanges jobs and arrivals with it, and we build far less.
- **Leave alone:** logistics stays a separate system, and the new platform only records locations.

That decision changes the size of this module by a large multiple, and it should be answered before any
logistics code is written.

## 15. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-LOG-1 | Is geo-fenced tracking required for the 16-week delivery, or can it land with the mobile app later? | **Superseded by `OD-LOGAPP-3`** — it already exists |
| OD-LOG-2 | Is there a tablet or phone already in each van we could use, and does it stay with the driver? | The whole tracking model depends on the device |
| OD-LOG-4 | Confirm the site geomap: do we use radius circles or polygons, and at what size? | Existing app uses radius circles (250 m / 150 m) |
| OD-LOG-5 | Is Thames really never worked on, or is minor work sometimes done there? | Whether time-at-Thames is idle time |
| OD-LOG-6 | What are the real MOT warning thresholds (30 days? by band?) | The colour coding |
| OD-LOG-7 | Should a car with open `Repairs` tasks be blocked from moving to Rainham, or only warned? | Whether logistics can override the workshop |
| OD-LOG-8 | Who dispatches — is `Move To` set centrally or by the delivery driver? You said both. | Permission model |
| OD-LOG-9 | Is there a maximum time in transit we should alert on, and who is alerted? | The stall rule |
| OD-LOG-10 | Do drivers consent to location tracking, and is there a policy or union constraint? | Lawful basis |
| OD-LOG-11 | How many cars does the largest transporter carry, and is capacity fixed or per vehicle type? | **Likely moot** — jobs are per vehicle |
| OD-LOG-12 | When a partly loaded transporter returns with a car still aboard, should that car's location revert silently or require confirmation? | **Likely moot** — see above |
| OD-LOG-13 | Can one driver hand a trip to another mid-route, and if so who is tracked? | Becomes "can a job be reassigned mid-run" |
| OD-LOGAPP-1 | Is the logistics app live in production, or a demo? | Determines whether it is a parity target or a prototype |
| OD-LOGAPP-2 | Does it write to FileMaker, or is it a standalone silo? | Integration shape |
| OD-LOGAPP-3 | Replace, integrate, or leave alone? | **Changes this module's scope by a large multiple** |
| OD-LOGAPP-4 | Is the source code available to the delivery team? | Reuse versus rebuild |
| OD-LOGAPP-5 | Are the drivers' devices already provisioned? | Removes the hardware question |
| OD-LOGAPP-6 | Who built it, and does any agreement constrain reuse? | Licensing and continuity |
