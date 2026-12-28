# 2026-12-28 — A Sales Manager corrects a mistyped deposit, with a reason

**Goal.** At 16:06 the user answered yes to "shall I let Sales Managers correct a mistyped deposit, with a reason?", the
question left open by this afternoon's stage pop-ups (`OD-STAGE-2`).

**Inspected.** `lead_reservations` and everything that writes or shows a deposit (the lead, its board card, other leads on the
same car, the Reserved / Deposit pop-up, the History, Previous enquiries); the handover edit (`ADR-139`) and reopening a lead
(`ADR-142`) as the patterns to follow; who holds `crm.configure`; and the live database, read only: 76 payments reported by
emails, 2 typed by hand, one lead with more than one payment. Classification: the payment, its line in the History and a
capability only managers hold existed and are reused; a correction was absent.

**Decisions.** `ADR-146` (`LEAD-R-42`), closing `OD-STAGE-2`. Chosen here, and told to the user: System Admins can correct
too, because the same two roles reopen a lead; it also works on a won or lost lead; a payment that a reservation email
reported is not corrected; the board, the lead and other leads on the car show the corrected figure.

**Changed.** Branch `deposit-correction-28dec`, from `f2d532f`; the commit that adds this entry.
- Backend: `V22_45` (additive: `lead_reservations.version`, `lead_reservation_edits`), `EP-LBC-033`,
  `StageDetailsService.correctDeposit`, `LeadReservationService` and its repository, `deposits` on a lead and on its earlier
  enquiries, audit action `LEAD_DEPOSIT_CORRECTED`.
- Frontend: `CorrectDepositDialog` and `deposits.ts`; `DepositFields` and `StageForm`, taken out of the stage pop-up so that both
  ask for a deposit the same way; the button on the lead, the History and Previous enquiries; the API client regenerated.

**Tested.**
- Backend, from scratch (`spotlessCheck test integrationTest securityTest --rerun-tasks`): 153 unit, 241 integration and 118
  security tests, 0 failures, 0 skipped. `DepositCorrectionTest` is 9 of them: who may and who may not, another
  dealership, an email's payment, a second person's stale correction, several deposits, a lead moved back, won and lost, and
  the customer's next lead.
- Frontend: `tsc -b` and `eslint --max-warnings 0` clean; Vitest 85 of 85 in 20 files; the build and `doc-lint` pass.
- Browser, on throwaway servers and databases with made-up leads: `deposit-correction` (new), `stage-details` and the 17 other
  files that open leads. All pass but `lead-flow`, which stops at its last line, on the copy button inside the Previous
  enquiries heading (known since 24 Dec). The accessibility scan finds nothing in the pop-up, on a PC or a phone, or in the
  History.
- `V22_45` on a private copy of the live data: 50 ms; 650 leads, 944 history rows, 79 payments and their total the same before
  and after. One of the two deposits typed there was corrected on screen. The copy was deleted.

**Joined with the colour schemes** (`ADR-147`) on branch `themes-and-deposits-28dec`, merge `4763b6e`. The server code is the
same as in the deposit commit, so its suites were not repeated.
- Types, lint, build and `doc-lint` clean; Vitest 156 of 156 in 21 files.
- axe on the lead, the correction pop-up, the History and the board in all eight looks, 1440px wide: nothing found.
- All 31 browser files: 30 pass, `lead-flow` as above. `theme` failed at first because it measured colours that were still
  fading; it now waits for them (`67b8a70`). `chat-monitor` and `reports` passed on a repeat: the first needs `chat` before it,
  the second had met the sign-in limit of the test server.

**On the PC's 8089 since 16:46.** Backup and image tags first; `V22_45` took 47 ms. The same before and after: 651 leads, 946
history rows, 80 payments and their total, 492 customers, 60 activities, 12 users. Looked at with every changing request
stopped in the browser: each scheme in light and dark, kept after a reload, with nothing found by axe on the board; 86
plates on 102 cards, none cut off; **Correct deposit** on both leads with a typed deposit, its pop-up opened and cancelled;
none on a lead whose payment came by email. No correction was saved there. Not pushed.

**Open.** Removing a deposit, for example one typed on the wrong lead, was not part of the question and is not built. `C-1`
(which money allows Won) is still the user's.
