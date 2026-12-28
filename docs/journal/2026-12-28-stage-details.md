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
and the diary. The way back: `cargem-before-v22-44-20261228.dump` in `C:\cargem-backups` and the images
`cargem-{backend,frontend}-before-v22-44`. Not pushed; the server still runs `3f3ea40`.

## Later the same day: a tighter card, and stage bars that point to the next stage

**Goal.** At 14:48 the user marked on a picture of a card where the arrow and the salesperson's name should go, with the name
shortened; at 14:51 they sent an example of arrow-shaped stage backgrounds to follow.

**Decisions.** "4 words" was read as the first four letters of the first name, the rule "Reserved by" already uses
(`ADR-136`). The name also shows on a closed card. A lead with nobody keeps the whole word **Unassigned**. A phone keeps
its own card (the whole name beside **Move stage**) and its stage pills. Only the background of the stage titles changed:
the first bar starts straight and the last ends straight. `ADR-145` point 7 is amended; no other decision changes.

**Changed.** Frontend only: `LeadBoardPage`, `board.css`, `phone.css`. Two things found on the way and fixed:
- **Longest in stage** sorted by whole days while the cards show hours since `ADR-143`, so 14 of the cards on the PC's
  board stood out of order within a day. It now sorts by hours (`features/crm/boardSort.ts`, moved out of the page
  so that it can be tested).
- **New enquiry** had wrapped to a second line on a 1440-wide screen since the Stage targets button was added.

**Tested.**
- `tsc -b` and `eslint --max-warnings 0` clean; Vitest 76 of 76 in 18 files, five of them new or changed for this.
- Browser, on a throwaway server and database with made-up leads: `crm`, `phone`, `board-order`, `stage-details`,
  `assignment-notice`, `lead-outcome`, `handover-edit`, `sales-exec` and `schedule` pass on the final code. `crm` run a
  second time on the same database needs the salesperson's email address cleared first. `board-order` used to need leads
  left by other tests; it now brings its own.
- Looked at with the PC's own leads, changing nothing: 142 cards at 1440 wide, no name cut, and one source shortened (a lead
  with nobody, whose word is longer). Light, dark, choosing leads, dragging over a stage and phone size. The accessibility
  scan finds nothing in the card or the bars; it names two older points elsewhere (the notification count's contrast in
  dark mode, the initials button's name on a phone), left as they are.
- The backend is unchanged, so its suites were not run again.

**Deployed.** On the PC only (8089), 15:06, commit `37be788`: the screens alone were replaced; the server and the database
(`V22.44`) kept running. Looked at there without saving anything: every stage in order by hours, the arrow opens the
deposit pop-up, and the same 647 leads, 937 history rows and 77 payments before and after. The way back: the image
`cargem-frontend-before-card-row`. Not pushed.

## Pushed to `main` at the user's word (15:11)

**Asked.** "Yes push it all to main with all the updates from all the branches merge them to main and push it to main branch
of both repos", in answer to "Shall I push it all to main, which also updates your server?".

**What went.** `board-stages-28dec` as it runs on 8089, to `CRM` and `main` on both remotes, fast-forward from `3f3ea40`:
stage targets, stage order, the Review emails tab, the pop-ups, the card and the stage bars, with `V22_42` to `V22_44`.
**All the branches:** after fetching both remotes, no branch there or on the PC held a commit that this one lacks, so nothing
was left to merge. `previous-design` stays as it is (`da5ea2c`).

**Checked first.**
- Every added line, file name and commit message since `3f3ea40`, against the live records and for passwords, keys and network
  addresses: no customer, car or member of staff, and nothing secret that the repos did not already hold. No pictures.
- The database changes on a private copy of the 22 Dec backup (`V22.39`): `V22_40` to `V22_44` ran in 81 ms, and its 479
  leads, 711 history rows, 53 reservations, 36 activities, 363 customers and 529 messages were the same before and after.
  The copy is deleted.
- Browser tests: all 29 files run on the final code, on that copy or, for sign-in and administration, on an empty database.
  28 pass. `lead-flow` passes every step and fails its last line, an accessibility rule: since 24 Dec (`e504f80`, already on
  `main`) the copy button sits inside the Previous enquiries heading. Left as it is.
- Five of those files were out of date and were corrected, tests only. `crm`, `assignment-notice` and `reservation` look for
  their card by name or car, because among many leads a new one is not in the first cards drawn; `reservation` also reads
  the History timeline. `meeting-review` finds the 48-hour warning in the bell, where it moved on 22 Dec, and runs only when
  `E2E_PG_CONTAINER` and `E2E_PG_DB` name its database, so that it cannot touch the live one. `auth` still expected the
  dashboard from before 17 Dec.
- Backend suites from scratch, twice: 153 unit, 232 integration and 118 security tests. The second run passed whole. In the
  first, `InboxTest` failed once; it then passed three times alone. Most likely a tie: Java's clock on this Windows PC moves
  in steps of up to 16 ms, so two messages can carry the same time, and the Inbox gives such leads no fixed order. Nothing in
  this push touches that code; noted in `HANDOFF`.
- Screens: types and lint clean, 76 of 76 unit tests, the build.

**Not known from here:** whether the server has updated. It installs `main` by itself once GitHub's checks pass.

## Next step

Ask the user whether the server shows the new board. Waiting for them: may Sales Managers correct a mistyped deposit, with a
reason (`OD-STAGE-2`)?
