# Session 2026-12-30 — A deposit with the handover, and the total on the card

> **Goal:** the user's first point of the day (09:34), on the PC's 8089 to try.
> **Status:** implemented and tested; on the PC's 8089; not pushed.

## 1. Requested

In the Handover pop-up, a box for the deposit amount and a list for how it was received; on the card, the accumulated deposit where
£99 is shown.

## 2. Inspected first (`AGENTS.md` §1a)

Partially there. Payments, the four ways of paying, cash for managers only (`ADR-148`) and corrections (`ADR-146`) exist, and Won
already adds the payments up. Missing: Handover refused a deposit, and the marker showed only the latest payment.

## 3. Changed (`ADR-159`)

- `StageDetailsService` keeps a payment with a handover's booking, in the move's own transaction, by the same rules.
- `LeadReservationRepository` returns the total and the number of payments; other leads on the car are told that car's total.
- `HandoverDeposit`, `DepositAmount` and `useDepositMethods` in the front end; `ReservationMarkers` shows the total.
- No migration, endpoint, permission or dependency.

## 4. Tested

- Automated: backend 159 + 253 + 118, none failed or skipped; `tsc`, `eslint`, vitest 167 and `doc-lint` pass. In a browser, on a
  throwaway database: `stage-details` (with the new steps and the accessibility check), `crm`, `deposit-correction`,
  `reservation`, `lead-temperature` and `meeting-review`. The other browser tests were not run.
- By hand on 8089, looking only: the pop-up has both fields; the board shows 88 deposit markers, 87 of £99 and one of £198. No payment
  was recorded on the live data, and the phone layout was not looked at.

## 5. To know

- Our reading, not the user's words: both fields are optional, and one without the other is refused.
- One lead on the PC had two payments before this: £99 for each of two cars. Its card changes from £99 to £198.
- The new lead page on 8091 does not have this yet.

## 6. Next step

Ask the user how it works for them on 8089, then whether to push it.
