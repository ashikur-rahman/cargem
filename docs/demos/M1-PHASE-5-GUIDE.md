# M1 phase 5: CRM screens (browser test guide)

**What this phase adds.** The lead **board** (one column per stage, cards you can move), **actions on the lead page**
(move stage, mark lost with a reason, assign to a salesperson), a **History** table with names, and a tidier
**customer page**. Assignee names now appear everywhere a lead is shown. Under the hood the screens use types
generated from the API description (`M1-11`), and an automated browser test runs an accessibility check on every
CRM screen (`M1-12`).

**Where.** http://localhost:8089, signed in as `admin`. Admin holds every CRM permission, so you see every lead and
every action. If you still have leads from the phase 3 and 4 tests, the board shows them; otherwise capture one first
(step 1) or upload a test email on **Email intake**.

## Steps and what you should see

1. **Capture a lead.** Leads → **New enquiry**. First name `Jamie`, last name `Board`, phone `07700 900555`,
   source `WEBSITE`, **Save enquiry**.
   - The lead page opens with "New lead created." The line under the name ends **assigned to** your name.
   - An **Actions** card has three parts: **Move stage**, **Assign**, **Mark lost**.
   - **History** shows "Started in New Lead" and "Assigned to …".
2. **The board.** Leads → the **Board** switch at the top right (or go to `/crm/leads/board`).
   - One column per stage (New Lead, Qualified, Booking / Viewing, Reserved / Deposit, Won / Sold), each with a count
     and its target days.
   - Jamie Board's card shows the source chip, "0 days in stage" and your name.
   - A card past its stage's target days shows a red **overdue** badge; within two days of it, an amber **due soon**.
3. **Move on the board.** Either use the card's **Move to** list, or drag the card into another column. The card moves
   and both column counts change.
4. **Assign.** Open the lead. In **Assign**, choose a colleague (the list holds everyone in your dealership whose role
   can see leads) or **Unassigned**, then **Assign**. The line under the name and the History change; a reassignment
   reads "Assigned to B (was A)".
5. **Customer page.** On the lead, **Open customer**. You see email, mobile, telephone, address, vehicles of interest,
   "1 open enquiry", the enquiry with its **stage name** (not a code) and the sources that brought the customer in.
6. **Mark lost.** Back on the lead, in **Mark lost** choose a reason, optionally add a note, **Mark lost**.
   - A red **Lost: reason** badge appears by the name; the Actions card disappears (a closed lead cannot be moved).
   - The lead leaves the board and the list.
7. **No access.** A user without `crm.move_lead` (for example a Finance role) does not see the Board switch, and
   `/crm/leads/board` shows the no-access page. The server refuses the stage and assign commands for such a user
   whatever the screen shows.

## Automated evidence

| Check | Command | Result on 2026-12-15 |
|---|---|---|
| Lead options and names (permission, isolation, names) | `./gradlew integrationTest --tests com.cargem.crm.LeadScreensTest` | 5 passed |
| CRM happy path in Chromium, axe WCAG 2 A/AA on every screen | `npm run e2e -- e2e/crm.spec.ts --trace off` | 1 passed |

The browser test signs in as a **local-only** account, `e2e.sales` (Sales Manager). Create or reset it with
`node e2e/support/seed-e2e-user.mjs` from `frontend/`; its test password and authenticator key are in that file and
open nothing but your own local database. Run the test at most once per 30 seconds: the server refuses an
authenticator code that was already used in its window.

## Known limits

- Dragging works with a mouse; the **Move to** list is the keyboard route and does the same thing.
- The lead pages still show source **codes** (`WEBSITE`, `CARGURUS`), not names; lead source names come with the CRM
  configuration screens.
- Moving to **Won / Sold** closes the lead as won. It does **not** create a deal; conversion to a deal is not built.
