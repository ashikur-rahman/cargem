# 2026-12-21 — Reservation emails move the lead to Reserved / Deposit; "£99 reserved" and "Reserved elsewhere"

**Owner:** thread "Rework lead flow and reservation markers". **Branch:** `crm-lead-flow` (worktree
`.worktrees/crm-lead-flow`), on top of `ADR-135` (`fca9369`). Not pushed, not merged into `CRM`.

**Request (user 13:05, in the project chat, after reading the email intake):** the intake already puts ClickDealer's
*"A customer made a reservation!"* emails onto the customer's open lead. When a lead is traced to a reservation, push it
to the reserve stage automatically and mark it **"£99 reserved"**, like the IDD marker but different and with a pound
icon, only when it is reserved. Other leads working on the same registration should see that another lead has a
reservation for it.

## Inspected (§1a)

- `LeadEmailParsers`: the ClickDealer ClickEngage sender's reservation email was read as `CLICKDEALER_OTHER` (the
  labelled reader): customer and registration only; **Reservation Amount** and **Reservation Date** were ignored. The
  local intake holds 37 of them (32 *Added to an open lead*, 4 *New lead*, 1 in review). Reading the reservation:
  **absent**.
- Stages (`pipeline_stages`, board `LEAD`): **Reserved / Deposit** exists (position 4, before Handover and Won) and is
  the stage the 48-hour review counts as secured (`ADR-118`, `LeadReviewService.QUALIFYING_STAGE`). Moving a lead there
  automatically: **absent** (only staff moves, `EP-LBC-005`).
- Board card markers: `DocMarkers` (IDD and finance, `ADR-130`) from the documents card summary. A reservation marker:
  **absent**.
- `lead_registrations` (`ADR-134`) holds every registration on a lead, so "other leads on the same registration" can be
  found. A notice on other leads: **absent**.
- Stock reservations (`vehicle_reservations`, WORKFLOWS §4, MS-4): **specified, not built**, and not asked for here.

## Decisions

- `ADR-136` (adds `LEAD-R-35`, `INT-R-49`): format `CLICKDEALER_RESERVATION` (amount required, above £0; date in London
  time, the email's time when absent); the reservation is recorded on the lead the email lands on (`lead_reservations`,
  one row per email); an open lead before Reserved / Deposit moves there (history reason *"Reservation email"*, no
  actor, `STATUS_CHANGED` audited), never backwards and never a won or lost lead; "reserved" means a recorded
  reservation, not lost, at Reserved / Deposit or later; other open leads with that registration (primary or not) are
  told, without the other customer's name, with a link only for whoever may open that lead. No stock reservation.
- The automatic stage move is a workflow change (AGENTS §11.2); the user's request is its approval.
- **Only new emails.** The 37 reservation emails already received are not applied: doing so would move existing leads
  (a bulk change of existing data, §11.2). The capture port (`LeadCapturePort.recordReservation`) is written so a one-off
  backfill can reuse it if the user approves.
- Requests to reserve without payment (Auto Trader "Reservation request", the website's "Application to reserve", eBay's
  reserve box) stay ordinary enquiries.

## Files changed

- Backend: `V22_37__lead_reservations.sql` (new), `LeadReservationRepository` and `LeadReservationService` (new),
  `LeadEmailParsers` (`CLICKDEALER_RESERVATION`, `reservation()`, London dates), `LeadCapturePort`
  (`recordReservation`), `EmailLeadCapture`, `EmailIngestionService` (automatic intake, Try again, Add as lead),
  `LeadService` (card and detail markers), `CrmDtos` (`ReservationItem`, `ReservedElsewhere`). Tests:
  `LeadReservationTest` (new), `LeadEmailParsersTest`, `CrmDealershipIsolationTest`.
- Frontend: `ReservationMarkers.tsx` (new), `LeadBoardPage.tsx`, `LeadPage.tsx` (header marker, notice),
  `PreviousEnquiries.tsx` (a system move's reason), `types.ts`, `format.ts` (`formatMoney`) and `format.test.ts` (new),
  `crm.css`, `generated/openapi.ts`; `e2e/reservation.spec.ts` (new).
- Docs: DECISIONS (`ADR-136`), M-LEAD-LIFECYCLE (`LEAD-R-35`), M-INTEGRATION (`INT-R-49`), API_SPECIFICATION
  (`EP-LBC-001`, `002`, `025`, email intake rules; total unchanged at 265), ERD (`lead_reservations`), SECURITY_DESIGN
  (§4.4, audit), UI_UX_SPECIFICATION, LEAD_EMAIL_FORMATS, END_TO_END_FLOW 1.32, CHANGELOG, SESSION_JOURNAL, HANDOFF,
  `docs/demos/RESERVATION-MARKER-GUIDE.md` (new), this entry.

## Tested

- Server, automated: `./gradlew spotlessCheck test integrationTest securityTest --rerun-tasks --continue`: BUILD
  SUCCESSFUL; unit 131/131, integration 182/182, security 105/105 (new: `LeadReservationTest` 4, the reservation
  parser tests, `CrmDealershipIsolationTest.reservationsStayInTheirDealership`). `spotlessCheck` again after a
  comment edit: passed.
- Front end, automated: `tsc -b --force` clean, `eslint . --max-warnings 0` clean, `vitest run` 40/40 (new:
  `format.test.ts` for `formatMoney`). The generated client was regenerated from the running backend (18 added
  lines: `ReservationItem`, `ReservedElsewhere` and the card and detail fields). `node scripts/doc-lint.mjs`: all
  checks passed (265 endpoints, unchanged).
- Browser, automated (Playwright, local Docker stack running this branch, the backend recreated with
  `MAIL_MOCK_ENABLED=true` for the upload and put back to the `.env` value afterwards): `reservation` passed, including
  axe on the notice and the cards; then, one a minute apart, `lead-flow`, `crm`, `meeting-review`,
  `assignment-notice`, `lead-dates`: passed. `reservation` passed again after collapsed cards were made to keep the
  reservation markers.
- Screenshots (`E2E_SHOTS`): the reserved lead's header, the History dialog, the other lead's notice, both board cards.

## Completion report (§9.2)

1. **Requested:** a reservation email moves its lead to the reserve stage with a "£99 reserved" marker beside IDD;
   other leads on that registration are told.
2. **Inspected:** as above.
3. **Changed:** as above; commit on `crm-lead-flow` (see the branch log), not pushed, not merged.
4. **Tested:** as above.
5. **Incomplete:** the 37 reservation emails already received are not applied (needs approval). No pop-up notice for the
   other leads' salespeople: the card marker and the lead page notice are the notification.
6. **Risks and dependencies:** depends on ClickDealer keeping its labels (*Reservation Amount*, *Reservation Date*); an
   email without an amount is an ordinary enquiry. A lead moved by an email drops off the 48-hour review list, as if
   staff had moved it. The local database is at `V22_37`, which only this branch has: running `feat/m1-phase4` against
   it needs this branch merged first (as with `V22_36`).
7. **Approval:** applying the earlier reservation emails; merging `crm-lead-flow` into `CRM` and pushing.
8. **Status:** **Demonstrated** (automated browser test against the local Docker stack). Not pushed, not deployed.

## Amendment (user 14:02)

The user asked, with a screenshot of the lead page: put the marker under the customer's name, show only "£99" and
colour it green, without the word "reserved". Done for the lead page (under the name and status line, out of the header
buttons) and, to match, the board card. The accessible name and tooltip still say "Reserved: £99 on {registration},
{date}". Colours from the palette (`--color-success` on `--color-success-soft`, a pair `tokens.test.ts` checks for
contrast). Files: `ReservationMarkers.tsx`, `LeadPage.tsx`, `crm.css`, `e2e/reservation.spec.ts`; DECISIONS (a dated
note on `ADR-136`), M-LEAD-LIFECYCLE `LEAD-R-35`, UI_UX_SPECIFICATION, the demo guide, CHANGELOG, HANDOFF,
SESSION_JOURNAL, END_TO_END_FLOW. Tested: `tsc -b`, eslint and `vitest run` 40/40 clean; `reservation.spec.ts` passed
again against the rebuilt local stack (uploads switched on for the run, then back to the `.env` value). No server change.

## Next step

The user reviews on localhost:8089, then says whether to apply the 37 earlier reservation emails and whether to merge
`crm-lead-flow` into `CRM` and push.
