# Session 2026-12-29 — The eight answers built, and the logo

> **Goal:** build what the user answered at 09:49, and put their logo in the menu (10:08). On the PC first; no push until they
> have tried it.
> **Status:** built, tested, installed on the PC (8089, `V22.48`), and pushed to `CRM` and `main` at the user's yes (12:17).

## 1. Requested

Won's deposit and who enters cash; who moves between dealerships; two viewings of one car; old review emails; 48 clock hours;
hot, warm and cold as a small colour on each card, changed from there; when a quiet lead nudges; the logo.

## 2. Inspected first (`AGENTS.md` §1a)

- Exists and works: the 48-hour review in clock hours (`ADR-118`), the viewing overlap warning (`ACT-R-18`), deleting a review
  email (`ADR-109`), the stage pop-ups and the deposit (`ADR-145`), My day and both bells. All extended, none copied.
- Partly there: `leads.temperature`, shown in the Leads list and never worked out.
- Absent: nudges for a quiet lead, a call marked as not answered, clearing by the system, any email from the 48-hour review.

## 3. Changed

- **Decisions:** `ADR-148` (Won and cash), `ADR-149` (temperature), `ADR-150` (quiet leads, viewings, review emails, the email).
  `C-1` to `C-6`, `Q-038` and `MD-18` are settled. `C-3` (dealership moves) is recorded only and belongs with V23.
- **Server:** `LeadTemperatureService`, `QuietLeadService`, `LeadReviewEmailJob`, `ReviewEmailClearing`, `FinanceProgressPort` with
  its adapter in `documents`; `StageDetailsService` for Won and cash; `V22_46` to `V22_48`, additive; `EP-LBC-034…036`.
- **Screens:** `TemperatureMark`, `QuietLeadsCard`, the Won pop-up, **Customer did not answer**, the 48-hour warning, "Cleared by
  the system" in Email intake, the logo. `confirmMove.ts` is gone: the Won pop-up replaced its question.

## 4. Tested

Automated, 29 December:

- Backend, all suites rerun: `test` 156, `integrationTest` 251, `securityTest` 118. None failed or skipped. `spotlessCheck` clean.
- Frontend: `tsc`, `eslint`, `vitest` 161, `vite build`. `doc-lint` passes.
- Browser, on an empty throwaway database with made-up leads: 18 tests in 15 files pass, among them the new `lead-temperature.spec`.
- That run also showed an older fault: on a customer's earlier enquiries the copy button sat inside the line that opens them,
  which a screen reader cannot use. The button is gone from that line; the opened enquiry has it.

By hand, on aged made-up leads: Quiet leads for a salesperson, Missed nudges for a manager, the logo in light, dark and collapsed.

**12:00, user:** the round mark became three light bars at the top of the card (`ADR-149` point 4). Frontend only; `vitest` 161 and
`lead-temperature`, `phone`, `theme` and `crm` in the browser pass.

**12:31 and 12:34, user:** every history step says who did it (`ADR-151`, `V22_49`), and the board sorts by hot, warm or cold. The
person had been recorded for all 418 steps made by people on the PC, and the audit trail had the role for every one of them; the
screen did not show it. The steps without a person are the system's: enquiry emails, reservation emails and one from the lead API.
Results: backend 156 + 252 + 118 pass, none failed or skipped; `tsc`, `eslint`, vitest 165 and `doc-lint` pass. In the browser, on a
throwaway database, twelve tests pass; two of them and `lead-temperature` were changed for the new wording and options, and `crm`
failed once on a board that had not yet shown the won lead, and passed when run again. `V22_49` was first tried on a private copy
of the PC's data (989 rows, under a second), since deleted.

## 5. Not built, and to know

- Snoozing a nudge, an interval per stage, a viewing report, moving between dealerships.
- The server sends the review email (user 12:17); the PC does not. People receive it once `M365_SEND_ENABLED` is true there,
  which the server guide keeps for switch-over day. Whether it is true already is not known here.
- 38 open leads belong to the test administrator. The user keeps them as they are, for testing (12:17).
- The first clearing after an install takes every lead email older than 7 days: 271 on the PC at 10:35, none younger. They can
  still be found. 275 older finance emails stay for a person, by the rule in `ADR-150`.
- An email that a customer sends to a person's own mailbox is not seen, so silence there does not count towards Cold.

## 6. Next step

Ask the user whether the server shows the light bars and the logo.
