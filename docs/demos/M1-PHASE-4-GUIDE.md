# M1 phase 4: lead emails into CRM (browser test guide)

**What this phase adds.** Lead emails from the marketplaces are read, recognised by sender, and turned into CRM
leads through the same capture as a lead typed by staff (`EP-MAIL`, `M-INTEGRATION` §4). There is no mailbox
connection yet: Microsoft 365 needs credentials. Instead a **test mailbox** on the new **Email intake** page
accepts `.eml` files and runs them through exactly the path a real mailbox will use.

**Where.** http://localhost:8089, signed in as `admin` (System Admin, the only role with `integrations.*`).
The test mailbox is switched on by `MAIL_MOCK_ENABLED=true` in your local `.env`; it is off by default everywhere
else.

**Test emails.** Use the anonymised copies in `backend/src/test/resources/lead-emails/` (every person in them is
invented, with `example.com` addresses and `07700 900xxx` numbers). Do not upload the real samples in
`.legacy-assets/`: the local database is not a place for customer data.

| File | Expected |
|---|---|
| `autotrader-online.eml` | Imported, new lead. Name Riley, registration FX21ATR, no customer (Auto Trader sends no contact details). |
| `cargurus-web.eml` | Imported, new lead, new customer Alex Fixture. |
| `cargurus-phone.eml` | Imported, new lead, new customer with only a phone. |
| `carwow-web.eml` | Imported. Lead source **EMAIL** (there is no Carwow lead source yet), sender format CARWOW_WEB. |
| `carwow-call.eml` | Imported, phone only. |
| `cazoo-enquiry.eml` | Imported. Name Morgan from the subject; phone and email from the links. Lead source EMAIL. |
| `ebay-lead.eml` | Imported, email only (eBay sends no phone). |
| `clickdealer-engage.eml` | Imported (an HTML-only email). Lead source WEBSITE. |
| `clickdealer-website.eml` | Imported (the website reserve form). Lead source WEBSITE. |
| `unknown-sender.eml` | Needs review: "Sender is not a known lead source". No lead. |
| `forwarded-cargurus.eml` | Needs review: "A forwarded copy, not the original". No lead. |
| `cargurus-unexpected-layout.eml` | Needs review: "Known sender, but not a lead format we recognise". No lead. |

## Steps

| # | Do | Expect |
|---|---|---|
| 1 | Sign in as `admin`. In the sidebar under Administration, click **Email intake**. | The page "Email intake" with a **Test mailbox** box and an empty list: "No emails received". |
| 2 | In Test mailbox, choose all twelve files from the folder above at once. | "Upload results" lists each file: nine say **New lead**, three say **needs review** with the reason in the table above. |
| 3 | Look at the list. | Twelve rows, newest first. Columns: Received, Sender (for example CARGURUS, CARWOW, or Unknown), Format (for example CARWOW_WEB), State (Imported or Needs review), Result, Lead source. **No email address, subject or message text appears on this page.** |
| 4 | Change **State** to "Needs review". | Only the three review rows. The address bar shows `?state=NEEDS_REVIEW`. Set it back to All. |
| 5 | On the CARWOW_WEB row, click **New lead**. | The lead page: name Jordan Sample-Smith, registration FX69CWW, Sources on this lead: one row, source **EMAIL**, channel **EMAIL**. The customer's phone shows as **+447700900103**. |
| 6 | Back on Email intake, choose `cargurus-web.eml` again. | Result: "already received; nothing changed". The list still has twelve rows. Leads still has nine leads. |
| 7 | Open **Leads**. | Nine new leads from the emails. None was assigned to anyone (assignment rules are not part of M1). |
| 8 | Open the Cazoo lead (Morgan). | Name Morgan, registration FX67CZO, customer with email `morgan.example@example.com`. |
| 9 | Sign in as a user with only **Sales Manager** (create one on Users if needed). | No **Email intake** in the sidebar. Typing `/settings/integrations/email` shows the 403 page. |

## Phone numbers (corrects the phase 3 guide)

Phone numbers are now stored in the international form (`+44…`), and matching tries `+44…`, `0…` and `44…`, so
`07700 900106`, `447700900106` and `+447700900106` find the same customer, including profiles saved before this
change (`INT-R-45`). An automated test proves it; to try it by hand, use **New enquiry** with `07700 900101` after
step 2: the enquiry matches Alex Fixture's customer.

## Limits of this phase

- No real mailbox yet; the test mailbox is the only way in.
- The review list has no actions yet (retry, resolve, ignore).
- Carwow and Cazoo leads use the **EMAIL** lead source until those sources are added.
- No AA Cars format yet: there was no AA sample in the batch.
- The Auto Trader API and email copies of the same enquiry are not yet merged into one (`INT-R-35`, §4).

## Evidence (automated, executed 2026-12-15)

`./gradlew spotlessApply test integrationTest securityTest build spotlessCheck --continue --rerun-tasks`:
unit 88, integration 59, security 63, **210 passed, 0 failed, 0 skipped**. That includes one parser test per format
(`LeadEmailParsersTest`), the end-to-end tests (`EmailIngestionTest`: every file lands in the right state, re-send is
a no-op, a repeat is attached, three phone forms are one customer, no customer data in the list) and the
permission and dealership-isolation tests (`EmailIntakeSecurityTest`).
