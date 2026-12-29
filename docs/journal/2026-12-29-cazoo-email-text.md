# 2026-12-29 — Cazoo emails keep only the enquiry

**Owner:** Claude ("Clean up lead email text" thread), on the user's request of 14:13. **Branch:** `cazoo-email-text`,
from `9f3c9dd`. Not pushed.

## Goal

Drop the text the user pasted from Cazoo's lead emails. `INT-R-50` covered four other sources, not Cazoo.

## Decisions

- Same rule as the others: only Cazoo's known wording goes, and the stored original stays (`INT-R-21`).
- The advert button and links go only as one block ending in Cazoo's notice, so a customer's own link stays.
- The CorrelationID is hidden from staff but still read as the lead's reference.

## Files changed

- `LeadEmailText`, `LeadEmailTextTest`; M-INTEGRATION, CHANGELOG, SESSION_JOURNAL.

## Tested

- The email unit tests, and the email intake and clean-up tests against PostgreSQL.
- Privately, on the real Cazoo sample of 15 Dec (kept outside Git), which has the second layout: picture names and links
  in angle brackets.

## Open

- Emails already saved on leads keep the old text until the one-time clean-up runs again on each machine
  (`LEAD_EMAIL_CLEANUP_ENABLED=true` for one start, then false). Email intake shows them clean without it.
- Not covered, not asked for: Carwow and eBay.
