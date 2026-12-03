# Session 2026-12-03 — Fault report, parts gate, and the two anchor dates

> **Goal:** capture the workshop process the client described, and add the purchase and on-site dates.
> **Status:** complete. First session processed under the new HANDOFF procedure.

## 1. The process the client described

> *"After health check is done all faults are written in the car log, a service manager decide which task
> to do or must to do then he signed off that all… workshop manager see the tasks and according to the
> tasks he ordered parts… Client wants to add a feature where he can see that all the parts are ordered and
> arrived in the workshop, then they will send the car to workshop, otherwise currently they do some work
> and some left and car need to take back again to the workshop."*

Modelled as `NEWIN-R-62…83` in a new §8b:

```
Health check → faults in car log → service manager decides and signs off
   → workshop manager orders parts → workshop logs arrival
   → GATE: parts arrived → car moves to workshop
   → every task done in one visit → ready for stock
```

**This is the highest-value process change in the module.** Every workshop round trip costs a driver, a
transporter slot, and days of stock ageing. The gate converts "two or three visits" into one.

## 2. Four judgements worth recording

**Faults should not be duplicated as tasks.** The capture shows *"REAR BOOT LATCH NEEDED AS IT IS NOT
LOCKING"* in the notes area **and again** as a task description. That duplication is how a workshop does
the same job twice. Specified that the fault is recorded once and the task is **derived from** it.

**The gate needs an escape hatch.** A hard gate with no override gets bypassed by staff "receiving" parts
that have not arrived. `NEWIN-R-77` allows an attributed override with a reason, and requires overrides to
appear in reporting — which also yields the metric that matters: how often is the gate bypassed, and why.

**Sign-off is the control point.** It is the moment someone accepts responsibility for the scope of work.
Without it the workshop decides what to fix and nobody can be asked why a £400 job was done on a car that
needed valeting.

**Quick-create task buttons are the workshop's vocabulary.** `Front Pads`, `Rear Pads`, `Disc + Pads`,
`Service A`, `Service B`. Modelling them as templates rather than free text means the business can later
answer "how many brake jobs, at what cost" — which free text can never tell you.

## 3. The two dates

> *"date of purchase the car from auction, and date of onsite… date of onsite will be the date when all
> the MPI and health check is done and all the repair works are done."*

| Date | Set at | Rule |
|---|---|---|
| **Purchase date** | Due-In | May predate entry into the system; never in the future; carried unchanged onto the vehicle (`DUE-R-46…49`) |
| **On-site date** | New In | Set automatically the **first** time the vehicle becomes ready for stock; never hand-entered; immutable (`NEWIN-R-84…88`) |

**The caution I raised.** The client calls the finished-and-ready date "date of onsite", but the car is
physically on site weeks earlier. Two meanings, so **two fields**:

- `arrived_on_forecourt` — physically landed at Beckton; drives the MPI 48-hour clock and delivery performance
- `on_site_date` — fully prepared and sale-ready; drives total cycle time

Conflating them would start the MPI deadline when the car is *finished*. The field is right; the label may
confuse staff, so it is `OD-NEWIN-16`.

**Why these two dates matter:** together they measure how long cash is tied up in a car before it can be
sold. That is the headline efficiency number for the buying and preparation teams.

## 4. Flow document updated in the same session

Per the rule now in `AGENTS.md` §8.1, `END_TO_END_FLOW.md` was updated immediately:

- **v1.1** — diagram gained fault → sign-off → parts → gate boxes and a "ready for stock" box
- Stage table grew from 20 to **23 stages** (new 12, 13, 14, 17; later stages renumbered)
- New **§6a The two anchor dates** with its own diagram
- §6 uncertainty table extended with `OD-NEWIN-15`, `OD-NEWIN-16`
- One dangling reference fixed: the diagram pointed at a `PREP` box that no longer existed

## 5. Files changed

Modified:
- `docs/product/modules/M-NEW_IN.md` — new §8b (faults, sign-off, parts gate, readiness), §8c (anchor dates), `NEWIN-R-62…88`, `OD-NEWIN-15…19`
- `docs/product/modules/M-DUE_IN.md` — §15.2 purchase date, `DUE-R-46…49`
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-DUE-024`, `FR-NEWIN-024…033`
- `docs/product/USER_STORIES.md` — `US-NEWIN-008`, `US-NEWIN-009`, `AC-US-NEWIN-008-*`, `AC-US-NEWIN-009-*`
- `docs/TRACEABILITY_MATRIX.md`, `docs/engineering/TESTING_STRATEGY.md` — `TST-DUE-013`, `TST-NEWIN-015…019`
- `docs/product/END_TO_END_FLOW.md` — **v1.1**
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 6. Next step

Continue module capture. The newly raised questions that affect the flow's shape:

- `OD-NEWIN-15` — is readiness a hard gate before moving to sales, or override-able?
- `OD-NEWIN-16` — confirm the "on site" label.
- `OD-NEWIN-17` — who holds sign-off authority: service manager only, or workshop manager too?
