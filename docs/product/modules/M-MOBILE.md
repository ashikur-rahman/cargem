# Module: Mobile Apps (Android and iOS)

> **Owner:** Product & Engineering
> **Canonical artefacts:** the two apps, their screens, the API contract they consume, offline behaviour
> **Status:** Draft for client review — walks through the two apps requested on 2026-12-05
> **Related:** [M-LOGISTICS](./M-LOGISTICS.md) · [M-NEW_IN](./M-NEW_IN.md) · [M-JOBS](./M-JOBS.md) · [M-METRICS](./M-METRICS.md) · [ADR-041](../engineering/DECISIONS.md) · [ADR-057](../engineering/DECISIONS.md)

---

## 1. Two apps, not one app with hiding

The client named two distinct jobs: drivers see **jobs**, workshop staff see **repair tasks and parts
availability**. These are different people, different shifts and different failure modes — a driver works
outdoors on a phone with poor signal; a technician works on a tablet on a ramp, often one-handed and with
gloves on.

| App | Who | Primary device | Works offline? |
|---|---|---|---|
| **Cargem Driver** | Drivers, yard marshals | Phone | **Yes, queue and sync** |
| **Cargem Workshop** | Technicians, workshop managers | Tablet (landscape) | **No — live reads** |

Separate apps, separate build pipelines and separate store listings. Each requests only the permissions it
needs; the workshop app never asks for background location, which is what makes it acceptable on a shared
workshop tablet.

| ID | Rule |
|---|---|
| MOB-R-1 | Two apps, separately distributed. Neither contains the other's screens. |
| MOB-R-2 | Both consume **the same public API** as the web app. No mobile-only endpoint exists. |
| MOB-R-3 | A mobile capability is the same capability in the privilege model; there is no separate mobile permission. |
| MOB-R-4 | Sign-in is per person, never a shared device account. A workshop tablet may remember one session at a time. |
| MOB-R-4a | **Confirmed 2026-12-05:** drivers use **company phones on a business line**. Devices are enrolled and managed by Cargem, so background location is a policy decision the business owns rather than a personal-privacy negotiation. |
| MOB-R-4b | Because the device is company-owned, location history is a business record, not personal data about a private phone — but it is still limited to job events and the retention window (`MOB-R-17…20`). |

## 2. Why this is cheap now, and expensive later

`ADR-041` already made mobile a first-class consumer: cursor paging, idempotency keys and server-side gating
were built into the contract rules **before** any mobile code exists. This module is therefore mostly
specification and UI, not architecture.

**What is genuinely new:** background location and its battery/privacy cost, offline queueing on the driver
app, and push notification delivery.

## 3. Driver app

### 3.1 The job list

The driver sees jobs assigned to them for today, in time order, with a **next job** card at the top.

```
┌──────────────────────────────────────────┐
│  Today · 4 jobs · 2 done                 │
│  ┌────────────────────────────────────┐  │
│  │ NEXT · 10:30                       │  │
│  │ DE71TYF  Hyundai i10               │  │
│  │ Beckton → Rainham                  │  │
│  │ Viewing booked tomorrow 11:00      │  │
│  │ [ Start ]                          │  │
│  └────────────────────────────────────┘  │
│  ── Later ─────────────────────────────  │
│  LM21KTR  VW Golf   → Canning Town       │
└──────────────────────────────────────────┘
```

| ID | Rule |
|---|---|
| MOB-R-5 | The list is server-filtered to the signed-in driver's jobs for the current working day. |
| MOB-R-6 | Each job shows VRM, make and model, from-site and to-site, and the **reason** for the move in plain words — "Viewing booked tomorrow 11:00". |
| MOB-R-7 | The reason is generated from the job's trigger, not typed by an administrator. |
| MOB-R-8 | A job needing action **now** is visually distinct from a job later in the day. |

**`MOB-R-6` matters more than it looks.** A driver who knows *why* a car must move will protect that deadline;
a driver given only a route will take the shortest path, which may be the wrong one. The reason also settles
disputes — "I was told to move it" becomes "the system said a viewing was booked".

### 3.2 Job events

The driver taps three things, and they are the only three:

| Event | Meaning | Effect |
|---|---|---|
| **Start** | Beginning the journey | Job `IN_PROGRESS`; clock-in recorded |
| **Left yard** | Physically departed the origin | Location fact recorded; vehicle `IN_TRANSIT` |
| **Arrived** | Reached the destination | Location fact recorded; arrival appraisal opened |

| ID | Rule |
|---|---|
| MOB-R-9 | Events are appended with device timestamp **and** server timestamp; a discrepancy over a threshold is flagged. |
| MOB-R-10 | An event is idempotent — a double tap or a retry after a dropped connection produces one event. |
| MOB-R-11 | A driver may add a note or photo to any event; the photo attaches to the job and the vehicle. |
| MOB-R-12 | A driver cannot mark a job complete without `Arrived`. |

The device/server timestamp pair exists because phones lie: a driver who forgets to tap "Arrived" until the
evening would otherwise record a five-hour journey. Storing both makes the difference visible instead of
silently wrong.

### 3.3 Offline

| ID | Rule |
|---|---|
| MOB-R-13 | Today's jobs and their vehicle facts are cached, so the list opens with no signal. |
| MOB-R-14 | Queued events replay in order on reconnect, each with its idempotency key. |
| MOB-R-15 | The UI always states whether an event is **sent** or **queued**, never pretending a queued event is sent. |
| MOB-R-16 | A queued event older than a configured age raises a conflict for a human, rather than overwriting newer state. |

**Judgement — never fake a successful send.** A driver who believes an arrival is recorded will not chase it,
and the car will sit in the wrong place with the system insisting it is elsewhere. An honest "queued" badge
is worth more than a tidy UI.

### 3.4 Location

| ID | Rule |
|---|---|
| MOB-R-17 | Location is captured **only** at the three job events and while a job is active. No continuous tracking. |
| MOB-R-18 | Background location is used only to detect a yard boundary crossing while a job is active, and stops when the job ends. |
| MOB-R-19 | The app states plainly when location is active, and the driver may end it by ending the job. |
| MOB-R-20 | Location is retained only while the job is active plus a configured window, then discarded. |

This matches what the existing logistics application already does (`M-LOGISTICS` §7.4): boundary **facts**,
not a continuous trail. Continuous tracking was never requested and would create a data-protection liability
for no operational benefit.

### 3.5 Manual location change

| ID | Rule |
|---|---|
| MOB-R-21 | A driver may correct a vehicle's location by choosing the destination site from a list. |
| MOB-R-22 | A manual change records the driver, the reason and both the previous and the new location. |
| MOB-R-23 | A manual change does **not** fabricate a boundary event; it is recorded as a manual correction. |

## 4. Workshop app

### 4.1 The task list

```
┌────────────────────────────────────────────────────────────┐
│  Canning Town · My tasks · 5 open          Refresh        │
│  ┌──────────────────────────────────────────────────────┐ │
│  │ DE71TYF  i10   Bay 3         WAITING FOR PARTS       │ │
│  │ Brake pads front · 1.5 h    2 of 3 parts arrived     │ │
│  └──────────────────────────────────────────────────────┘ │
│  ┌──────────────────────────────────────────────────────┐ │
│  │ LM21KTR  Golf  Bay 1         READY TO START          │ │
│  │ All parts in stock                       [ Start ]   │ │
│  └──────────────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────────┘
```

| ID | Rule |
|---|---|
| MOB-R-24 | The list shows tasks assigned to the signed-in technician at their assigned sites. |
| MOB-R-25 | Each task shows the vehicle, VRM, bay, task description, estimated hours and **parts readiness**. |
| MOB-R-26 | Parts readiness is live: `READY TO START` only when every part for every task in the visit has arrived. |
| MOB-R-27 | A task blocked on parts is visually distinct and cannot be started. |

**`MOB-R-26` is the whole point of this screen.** The client's complaint was cars travelling to the workshop
half-finished because parts had not arrived. A technician who can see "2 of 3 parts arrived" before walking to
the ramp is the cheapest possible fix for that.

### 4.2 Completing a task

| ID | Rule |
|---|---|
| MOB-R-28 | A technician records completion with time spent, an optional note, and optional photos. |
| MOB-R-29 | Completing a task updates the vehicle's readiness calculation immediately. |
| MOB-R-30 | A technician may record a **fault found** which creates a note for the service manager — never a task directly. |

`MOB-R-30` preserves the separation already specified in `M-NEW_IN`: the person who finds a fault reports it;
the workshop manager decides what to do about it.

### 4.3 Health check and MPI

| ID | Rule |
|---|---|
| MOB-R-31 | The MPI checklist and the health check are available on the tablet, using the item kinds already specified — tri-state, measurement, boolean and free text. |
| MOB-R-32 | The tyre map accepts four corners with three measurements each, and derives the colours rather than storing them. |
| MOB-R-33 | Manual completion of an MPI or health check from an admin screen is restricted, exactly as on the web. |

## 5. Push notifications

| ID | Rule |
|---|---|
| MOB-R-34 | A push informs a driver of a **new or changed** job; it never carries the only copy of the information. |
| MOB-R-35 | A technician is notified when a task becomes ready to start because parts arrived. |
| MOB-R-36 | Notifications are per person and can be muted by type; the list is always the source of truth. |
| MOB-R-37 | A push failing to deliver never blocks the underlying workflow. |

## 6. The API contract these apps need

Already promised by `ADR-041`; this module confirms what must be true.

| ID | Rule |
|---|---|
| MOB-R-38 | Every list endpoint supports cursor paging, never offset paging. |
| MOB-R-39 | Every mutating endpoint accepts an idempotency key. |
| MOB-R-40 | Token authentication is available for mobile clients (`ADR-041`) with short-lived access and rotating refresh. |
| MOB-R-41 | The API refuses any action the user's privileges do not allow, regardless of what the app shows. |
| MOB-R-42 | Payloads are small and shaped for the screen — no endpoint returns a full entity when the app needs three fields. |

## 7. What is explicitly out of scope

- Camera-based damage capture with automated assessment.
- Offline creation of jobs by drivers.
- Customer-facing mobile functionality.
- Signature capture on handover.

## 8. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-MOB-1 | **Answered 2026-12-05:** company phones on a **business line**. Devices are managed by Cargem, so background-location consent and MDM are straightforward. | **Closed** |
| OD-MOB-2 | How many workshop tablets, shared or per-bay? | Session model and whether a shared-device mode is required |
| OD-MOB-3 | Must the driver app work in areas of poor signal — Beckton yard, Thames? | Confirms how much offline support is required |
| OD-MOB-4 | Do drivers use company SIMs, and is there a data allowance limit? | Photo upload sizing |
| OD-MOB-5 | Is a push provider account available (FCM and APNs), and who owns it? | Delivery and store credentials |
| OD-MOB-6 | Should the driver app show the customer's viewing time, or only "viewing booked"? | Personal data minimisation |
