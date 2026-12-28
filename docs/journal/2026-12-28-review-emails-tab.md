# 2026-12-28 — Review emails in their own tab

**Owner:** Claude ("Clean up lead email text" thread), on the user's request of 13:16. **Branch:** `email-review-tab`,
from `3f3ea40`. Pushed to `main` with the board work the same day (15:11).

## Goal

A Review emails tab on Email intake that holds every email in the Review state.

## Decisions

- `INT-R-51`: Review emails = `NEEDS_REVIEW` that are not finance emails; Lead emails leaves them out. Finance emails stay
  in the Finance tab, because nearly all of them are in review and that tab would be empty otherwise.
- The server filters by tab (`EP-MAIL-001` `category`), so pages and totals stay right. The Review tab's State list offers
  All waiting and Received today. An old link with `state=NEEDS_REVIEW` opens the Review tab.

## Files changed

- `EmailIntakePage.tsx`, `crm.css` (tabs on a phone), `features/integrations/api.ts`, `e2e/intake.spec.ts`; `EmailIngestionService.list`,
  `EmailIntakeController`, `IngestionItemRepository`, `EmailIngestionTest`; M-INTEGRATION, DECISIONS, API_SPECIFICATION,
  CHANGELOG, SESSION_JOURNAL.

## Tested

- Backend unit and integration-module tests; vitest, `tsc`, `eslint`; the page in a browser with made-up emails, wide and
  phone widths. `e2e/intake.spec.ts` was first run before the push, and passes.

## Next step

None. It is on 8089 and on `main` with the board changes.
