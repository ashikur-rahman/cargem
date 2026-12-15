# M1 phase 3 — browser test guide: CRM lead model

**Branch:** `feat/m1-phase3` (local). **Application:** http://localhost:8089. **Decision:** `MD-14`.
**Sign in as:** `admin` (or `ashikur` / `rabbani` once created in phase 1). Any user with `crm.view_lead` works.

One demo stock vehicle exists in the local database for step 5: registration **DE21 MOP** (stock id `DEMO-P3`).
It was added directly to the local database because there is no inventory screen yet.

Use made-up names, emails and phone numbers. Never type a real customer's details into this local copy.

| # | Do this | You should see |
|---|---|---|
| 1 | Sign in. In the left menu click **Leads**. | A Leads page. It may be empty ("No open leads"). |
| 2 | Click **New enquiry**. Enter only First name `Sam` and Registration `ab12 cde`, Source `AUTOTRADER`. Save. | The lead page, with "New lead created". Name as received: Sam. Registration as received: **AB12CDE**. Customer: "No customer yet: the enquiry had no phone or email". Sources on this lead: one row, AUTOTRADER, STAFF. |
| 3 | New enquiry: First name `Alex`, Email `alex.test@example.com`, Registration `XY34 ZZZ`, Source `CARGURUS`. Save. | Customer: "New customer created from this enquiry", with an **Open customer** link. "All enquiries from this customer" lists one row (this lead). |
| 4 | New enquiry: First name `Alex`, Email `ALEX.TEST@example.com` (capitals on purpose), Registration `XY34ZZZ`, Source `WEBSITE`. Save. | The **same** lead as step 3 opens, with the notice "This enquiry repeats an open lead…". First source is still **CARGURUS**. Sources on this lead now shows **CARGURUS** and **WEBSITE**. The Leads list still has only one Alex lead. |
| 5 | New enquiry: First name `Alex`, Email `alex.test@example.com`, Registration `DE21 MOP`, Source `PHONE`. Save. | A **new** lead (a different vehicle), "Matched to an existing customer". In stock: **Linked to a stock vehicle**. "All enquiries from this customer" lists **two** leads: XY34ZZZ and DE21MOP. |
| 6 | On that lead click **Open customer**. | The customer page: vehicles of interest XY34ZZZ and DE21MOP; Enquiries: two rows; Sources: CARGURUS, WEBSITE, PHONE, with how many times and when. |
| 7 | New enquiry: First name `Jo`, Email `jo.one@example.com`, Phone `07700 900111`. Save. Then another: First name `Kim`, Email `kim.two@example.com`, Phone `07700 900222`. Save. | Two new customers, one per enquiry. |
| 8 | New enquiry: First name `Who`, Email `jo.one@example.com`, Phone `07700 900222`. Save. | Customer: "**No customer linked: the details matched more than one customer**". Nothing was merged: open the Jo and Kim leads and each still shows its own email and phone. |
| 9 | New enquiry with every field empty. Save. | The form refuses: "Enter at least a phone number, an email, a first name or a registration." |
| 10 | On the Sam lead from step 2, check In stock. | "No stock match": AB12CDE is not in stock, so no vehicle and no link were created. |

**Optional (needs a second user):** a user with only the Finance Officer role can open a customer page but sees no
Enquiries or Sources sections, because those need `crm.view_lead`. The API leaves those fields out entirely.

## What is not in this phase

- The lead board (columns, drag to move), filters, and the Ocean Teal CRM screens: phase 5.
- Email leads: phase 4 feeds parsed emails into this same capture path.
- A review queue for ambiguous leads: they are visible on the Leads list and lead page, flagged as above.
- Phone numbers are matched as typed digits: `07700 900111` and `+44 7700 900111` are not yet treated as the same.

## Evidence (automated)

`./gradlew spotlessApply test integrationTest securityTest build spotlessCheck --continue --rerun-tasks` on
2026-12-15: 184 passed, 0 failed, 0 skipped (unit 73, integration 51, security 60). The behaviour above is covered by
`LeadCaptureTest` (11 tests) and `CrmDealershipIsolationTest.captureNeverMatchesAcrossDealerships`.
