# 2026-12-28 — Lead emails keep only the enquiry

**Owner:** Claude ("Clean up lead email text" thread), on the user's request of 11:01. **Branch:** `lead-email-text`, from
`13bad03`. Not pushed.

## Goal

Keep only the enquiry from the emails of Click Dealer, Autotrader, CarGurus and AA Cars; drop the text the user pasted.

## Inspected first (§1a)

- The body was cleaned only of link targets (`LeadEmailParsers.messageText`). AA Cars alone built its own message
  without the footer, but an AA email with no price line ran on into it.
- Staff see the text in two places: the lead's message (stored at capture) and Email intake (read from the original each
  time, so emails already received show clean there at once).

## Decisions

- `INT-R-50`: remove known wording per source; never keep-only-known-fields, which would lose a customer's words the
  day a layout changes. The original stays stored (`INT-R-21`).
- A phone number just above a notice is removed only with the dealer's website: alone, it may be the customer's.

## Files changed

- `LeadEmailText` (new), `LeadEmailTextTest` (new), `LeadEmailParsers` (`enquiry`, `aaCars`, `readableText`),
  `EmailIngestionService` (`addLead`, `detail`); M-INTEGRATION, CHANGELOG, SESSION_JOURNAL.
- Clean-up of saved messages: `LeadEmailCleanup` (new), `LeadEmailCleanupTest` (new), `earlierTexts`, `cleanSavedText`,
  `LeadCapturePort.replaceEmailText`, `LeadMessage.replaceBody`; `application.yml`, `compose.yml`, `.env.example`,
  `server.env.template`.

## Tested

- All unit tests, and the integration module's tests against PostgreSQL.
- Privately, on the five real Click Dealer, Autotrader and CarGurus samples of 15 Dec (kept outside Git). They showed two
  layouts the pasted text did not: Autotrader's picture names and "Manage email preferences", and a logo in Click
  Dealer's block. Both are covered.

## Open

- The user chose to clean the messages already on leads (11:13). Not run on any real database yet: start the PC, and
  later the server, once with `LEAD_EMAIL_CLEANUP_ENABLED=true`, after a backup, then set it back to `false`.

## Next step

Merged here with the 28 Dec CRM fixes (`5fcaf90`). Push at the user's word, then the one-time clean-up.
