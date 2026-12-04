# Module: Automatic Job Creation

> **Owner:** Product & Engineering
> **Canonical artefacts:** job triggers, the deadline rule, de-duplication, the driver handoff
> **Status:** Draft for client review — from the walkthrough on 2026-12-05
> **Related:** [M-LOGISTICS](./M-LOGISTICS.md) · [M-MOBILE](./M-MOBILE.md) · [M-NEW_IN](./M-NEW_IN.md) · [M-BOOKING](./M-BOOKING.md) · [ADR-058](../engineering/DECISIONS.md)

---

## 1. What the client described

> *"Suppose drivers can see the jobs, or tasks that will be created when a car is in Beckton or other place
> but a viewing is booked for tomorrow, that car needs to be in Rainham by today. It will create a job for
> drivers… For the workshop people, they can see the repair tasks and the parts availability… so an automatic
> job will be created for the drivers to collect the car and send it to the repair shop."*

Two triggers, one mechanism:

```
Booking for tomorrow  ──►  car must be at Rainham today  ──►  JOB created
Parts all arrived     ──►  car must go to the workshop   ──►  JOB created
```

The business insight is that **a deadline elsewhere creates a movement obligation**. Today that obligation
lives in someone's head; this module turns it into a job with an owner and a due time.

| ID | Rule |
|---|---|
| JOB-R-1 | A job is created automatically when a business event creates a movement obligation. It is not typed in by an administrator. |
| JOB-R-2 | Every job states **why** it exists, in words a driver understands. |
| JOB-R-3 | A job has a due time derived from the triggering deadline, never guessed. |
| JOB-R-4 | The existing job model is reused — one car, delivery or pickup, optional driver, drop-offs (`M-LOGISTICS` §3). No parallel "task" concept. |

## 2. Trigger 1 — a booking makes a car due at Rainham

| ID | Rule |
|---|---|
| JOB-R-5 | **Confirmed 2026-12-05:** Rainham is the **only viewing location**. When a viewing is recorded and the vehicle is not at Rainham, a move job to Rainham is created immediately. |
| JOB-R-5a | The viewing site is configuration, not a constant — one site is designated for viewings, and the rule reads it rather than naming Rainham in code (`ADR-046`). |
| JOB-R-6 | The job's due date is the **day before** the appointment, at a configured cutoff time — the car must be on the forecourt before the customer arrives. |
| JOB-R-7 | The job's reason reads: *"Viewing booked 12 Dec 11:00 — car must be at Rainham by 11 Dec 17:00."* |
| JOB-R-8 | If the vehicle is already at the viewing site, no job is created. |
| JOB-R-9 | If the appointment is moved, the job's due date moves with it; if the appointment is cancelled, the job is cancelled with a reason. |

**Judgement — the day-before rule, not the same day.** A car that arrives at 09:00 for an 11:00 viewing has
not been valeted, photographed or checked on the forecourt. The business needs the car *ready*, not merely
present, so the deadline is the end of the previous working day. `OD-JOB-1` asks whether that cutoff should be
17:00 or later.

## 3. Trigger 2 — parts arrival releases the car to the workshop

| ID | Rule |
|---|---|
| JOB-R-10 | When every part for every task in a vehicle's planned workshop visit has arrived, the parts-arrival gate opens. |
| JOB-R-11 | Opening the gate creates a move job to the workshop site, with reason *"All parts arrived — ready for workshop."* |
| JOB-R-12 | The job is created only if the vehicle is not already at the workshop site. |
| JOB-R-13 | If a part is subsequently found missing, the job is suspended with a reason rather than deleted. |
| JOB-R-14 | The gate is the **existing** gate specified in `M-NEW_IN` §8b — this module adds the movement, not a second gate. |

**This closes the loop the client described.** Today a car travels to the workshop, some work is done, and it
returns because parts were missing. With `JOB-R-11` the move happens *because* the parts are in, so one visit
finishes the work.

## 4. Trigger 3 — MOT and scheduled work

| ID | Rule |
|---|---|
| JOB-R-15 | A booked MOT creates a move job to the MOT site, due before the appointment slot. |
| JOB-R-16 | A vehicle flagged for photography or valeting away from its current site creates a job on the same rule. |
| JOB-R-17 | A trigger that produces no movement — the car is already in the right place — creates no job and records why. |

## 5. De-duplication — one obligation, one job

The most likely defect in this module is a flood of duplicate jobs: a booking edited three times, a parts
gate that opens and reopens.

| ID | Rule |
|---|---|
| JOB-R-18 | At most **one open job** may exist per vehicle per destination with the same trigger kind. |
| JOB-R-19 | A second trigger that could use an existing open job **updates** it — earliest due date wins — rather than creating another. |
| JOB-R-20 | A completed or cancelled job does not block a new one. |
| JOB-R-21 | De-duplication is enforced by a partial unique index, not by application logic alone. |

`JOB-R-19` is deliberate: if a car is due at Rainham for a Monday viewing and a reservation is added for the
same week, the earlier deadline governs and the driver makes one trip, not two.

## 6. Driver assignment

| ID | Rule |
|---|---|
| JOB-R-22 | A created job enters an unassigned queue visible to a logistics controller. |
| JOB-R-23 | Jobs are assigned to a driver manually, or automatically to the least-loaded driver at the origin site. |
| JOB-R-24 | A driver may be assigned several jobs at once; they appear as a transporter load sharing a driver (`M-LOGISTICS` §3). |
| JOB-R-25 | An unassigned job approaching its due time escalates to the logistics controller. |

**Judgement — unassigned by default, auto-assign as an option.** The existing logistics application allows
assignment to happen later, and that matches how the yard actually works: jobs appear during the day and a
controller groups them by direction. Auto-assigning immediately would produce one trip per job and defeat
the grouping.

## 7. Deadline breach

| ID | Rule |
|---|---|
| JOB-R-26 | A job not started by a configured point before its due time is marked **at risk** and appears in the controller's list. |
| JOB-R-27 | A job past its due time is marked **overdue** and reported. |
| JOB-R-28 | An overdue viewing job notifies the salesperson who owns the booking, so the customer is not surprised. |
| JOB-R-29 | Breach counts by trigger kind form part of the metrics module (`M-METRICS`). |

`JOB-R-28` is the rule that protects the customer relationship: the person who will face the customer is told
before the customer arrives, not after.

## 8. Cancellation

| ID | Rule |
|---|---|
| JOB-R-30 | A job is cancelled with a reason, never deleted. |
| JOB-R-31 | Cancelling the underlying booking or gate cancels the job, unless a driver has already started it — then it becomes **abandoned** and requires a controller's decision. |
| JOB-R-32 | A cancelled job remains visible in history so a pattern of cancelled triggers can be spotted. |

## 9. Data

| Entity | Change |
|---|---|
| `jobs` | **EXISTING** — gains `trigger_kind`, `trigger_ref_type`, `trigger_ref_id`, `due_at`, `reason_text`, `at_risk_at`, `escalated_at` |
| `job_events` | **EXISTING** — no change |
| Unique guard | `ux_jobs_open_vehicle_destination` on `(vehicle_id, to_site_id, trigger_kind) WHERE status IN ('OPEN','ASSIGNED','IN_PROGRESS')` |

**No new job table.** The existing job model already holds one vehicle, a from and to site, an optional
driver and a status; adding triggers is an extension, not a second concept.

## 10. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-JOB-1 | What is the cutoff on the day before a viewing — 17:00, or later? | `JOB-R-6` |
| OD-JOB-2 | Does every viewing create a move, or only viewings at the sales site? | Trigger scope and volume |
| OD-JOB-3 | Should a reservation (not just a booking) also trigger a move? | Volume, and whether a held car sits at Rainham |
| OD-JOB-4 | Who owns the unassigned queue outside working hours? | Escalation path |
| OD-JOB-5 | Should the parts gate create the job automatically, or prompt the workshop manager to confirm? | Automation appetite |
| OD-JOB-6 | Is a transporter load assumed, or is each job a single-car move? | Driver productivity |
