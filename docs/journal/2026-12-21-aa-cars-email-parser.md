# 2026-12-21 — AA Cars lead emails in the email intake

> **Status (§9.1):** **Tested** (automated) and **demonstrated** on the local stack (browser, real AA Cars
> emails already in the local intake). Not committed or pushed.

## Requested

Owner, 21 Dec 09:34 (part 2): read the attached AA Cars sample into the existing email intake. Sender
`noreply@theaacars.com`, subject "… you've got a new lead"; also arrives forwarded through `sales@`. Extract
name, phone, email, postcode, message (often an offer), vehicle title, price, year, mileage, fuel, gearbox,
registration; source AA Cars. Keep it apart from the lead API gateway work.

## Inspected

`LeadEmailParsers` (one `Source` per sender, formats by subject, forwarded copies unwrapped), the email fixtures
and tests, `EmailIngestionService`, `LeadCapturePort`/`EmailLeadCapture`, `LeadCaptureService` (customer
creation), `customers.postcode` (`V19`), the `AACARS` lead source (seeded in `V16`), LEAD_EMAIL_FORMATS. The
local intake held **three AA Cars emails in review as `UNKNOWN_SENDER`** (16 Dec, and two on 21 Dec).
Classification before this session: AA Cars was **specified** as a source but **absent** from the parsers.

## Changed

- `LeadEmailParsers`: AA Cars source and format `AACARS_LEAD`. Customer fields by label; the lead's message
  is the customer's words plus a short advert summary (Vehicle, Price, Year, Mileage, Fuel, Gearbox, Reg,
  Postcode) instead of the whole email with the AA's promotional footer (the raw email stays archived).
  Handles the live plain-text layout (`== title ==` that may wrap over two lines, `*£price*`).
  `ParsedEnquiry` gains `postcode` (UK postcode, normalised "CR4 3LA").
- `LeadCapturePort.EmailEnquiry` gains `postcode`; `EmailLeadCapture` sets it on a customer **the email
  itself created** and only if blank. A known customer's details are never changed by an email.
- `EmailIngestionService`: passes the parsed postcode (reviewer's Add as lead passes none).
- Fixtures `aacars-lead.eml` (the live direct layout) and `aacars-forwarded.eml` (the client's double
  forward), both **anonymised**; three new tests in `LeadEmailParsersTest`.
- Docs: LEAD_EMAIL_FORMATS §1 and §2, M-INTEGRATION AA Cars rows.

No migration, no new endpoint, no permission change.

## Tested

- `./gradlew test` — 124/124 passing (includes the three AA Cars tests).
- `./gradlew integrationTest` — 160/160 passing.
- Browser (local stack, `e2e.admin`): the three AA Cars emails in review were re-read through the existing
  retry endpoint and became AA Cars leads with name, phone, email, postcode and registration. The first one
  was re-read before the wrapped-title fix, so its message keeps the older, longer text; the other two show
  the summary. Screenshots kept outside the repository.

## Incomplete / risks

- Postcode is filled only for AA Cars (the only parser that reads it); other sources could follow.
- The Email intake page has no "re-read" button; re-reading a review item is API-only today.
- AA truncates some values in its email (e.g. "Petrol Plug-in Hybri"); we keep what is sent.

## Next step

Owner tests on the local stack; commit and push only on the owner's word.
