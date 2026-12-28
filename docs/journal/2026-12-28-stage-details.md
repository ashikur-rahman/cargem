# 2026-12-28 — A stage asks for its details when a lead is moved into it

**Goal.** The user asked for six things on the lead board before anything more goes to `main` (13:41 and 13:49, questions
answered 13:54): one forward arrow on the card and **Mark lost** inside the lead; a pop-up for how the customer was contacted
(into Commu. Started), for the deposit (into Reserved / Deposit), and for the day and time of the viewing and of the handover;
and both bookings in the diary for reception.

**Inspected.** `LeadService.moveStage`, `lead_stage_history`, `lead_reservations` (`ADR-136`), Schedule and the Diary
(`ADR-137…140`), `confirmMove`, the board card, the lead page and the phone's Move stage; `MD-15`, `MD-16`, `MD-20`, `MD-21`,
`C-1`, `C-2`. Classification: the diary, the booking types, the payment marker and the History existed and are reused; the
pop-ups, a typed deposit and a recorded contact were absent.

**Decisions.** `ADR-145` (`LEAD-R-40/41`, `ACT-R-24`). The pop-up belongs to the stage a lead lands in, by its code. Settled by
the user at 13:54: dragging back stays; only the landing stage asks; card machine, bank transfer, Stripe link or cash, any
amount above £0; a reservation email skips the pop-up; a viewing is a test drive, titled Test Drive / Viewing; a phone opens
the same pop-ups. Chosen here and to be told to the user: a payment or booking already there is shown and not asked for again;
a viewing is 30 minutes and a handover 60; it is with the lead's salesperson, or whoever moves a lead that has none; a past
time and a car already booked are warnings.

**Changed.** Branch `board-stages-28dec`. The card: `87268b8`, `5b80645`. The pop-ups: the commit that adds this entry.
- Backend: `V22_44` (additive), `StageDetailsService`, `ActivityService.bookForStage` (one place writes a booking),
  `LeadReservationService.recordTyped`, `EP-LBC-004` and its DTOs.
- Frontend: `useStageMove` (one path for the arrow, a drag, the lead's page and a phone), `StageDetailsDialog`, `Calendar` and
  `ChoiceTiles` (our own; no dependency added), `VehicleClashNotice` shared with Schedule.
- Fixed on the way: the arrow between two stages in the History carried a label screen readers may not use there (from
  `ADR-143`); three browser tests signed in twice with one code.

**Tested.**
- Backend, from scratch (`test integrationTest securityTest --rerun-tasks`): 153 unit, 232 integration and 118 security tests,
  0 failures, 0 skipped. `StageDetailsTest` is 9 of them.
- Frontend: `tsc -b` and `eslint --max-warnings 0` clean; Vitest 71 of 71 in 17 files. `doc-lint` passes.
- Browser, on a throwaway server and database with made-up leads: `stage-details` (new), `crm`, `phone`, `lead-outcome`,
  `board-order`, `handover-edit`, `sales-exec`, `schedule` and `assignment-notice` pass. `reservation.spec` skips itself there.
  The accessibility scan of the pop-ups finds nothing; they were looked at on a PC and at phone size, light and dark.
- `V22_44` on a private copy of the live data: applied in under 30 ms; 645 leads, 931 history rows and 75 reservations before
  and the same after. The copy was deleted.

**Open.** `OD-STAGE-2`: a deposit typed wrongly cannot be corrected on screen. `C-1` (which money allows Won) and the rest of
`C-2` (a typed amount against Stripe). A deposit is not required before Won.

**Deployed.** On the PC only (8089), 14:39: database `V22.44`, healthy after 19 seconds; 646 leads, 933 history rows, 76 payments and
56 bookings before and after. Looked at there without changing anything: the card, **Mark lost** on the lead, the four pop-ups
and the diary. The way back: `cargem-before-v22-44-20261228.dump` in `C:\\cargem-backups` and the images
`cargem-{backend,frontend}-before-v22-44`. Not pushed; the server still runs `3f3ea40`.

## Next step

The user tries items 1 to 6 on 8089. Push `board-stages-28dec` only when they ask.
