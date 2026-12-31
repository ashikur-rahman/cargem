# Documentation Changelog

Newest first. Every documentation change names the files it touched and the session that made it.
This is the quick "what changed since last time" view; the full narrative is in `docs/journal/`.


## 2026-12-31 — No email holds up the others or gets lost, refused changes are audited, newer libraries (ADR-166 to ADR-169, user 14:48)

- **Reading emails (`ADR-167`, `INT-R-52`):** each is read in one pass and within limits far above any real email.
- **Emails that cannot be fetched or stored (`ADR-168`, `INT-R-53`)** wait and are tried again at every check while the others go on. After three
  tries that count they are put aside for a person: `COULD_NOT_PROCESS`. `OD-INT-4` answered for the mailbox. The Email intake page says how many
  wait and how many were put aside.
- **Audit (`ADR-169`):** an attempt that the rules for accounts refuse stays in the audit log with `outcome` `DENIED`.
- **Libraries (`ADR-166`):** Spring Boot 3.5.16, Spring Modulith 1.4.14, springdoc 2.8.17, Bouncy Castle 1.87, and newer versions of Tomcat, Jackson, the
  PostgreSQL driver, Log4j and Commons Lang. None added.
- No migration, endpoint, setting or permission.
- Files: `DECISIONS` (`ADR-166…169`, `ADR-004`, `ADR-102`), `SECURITY_DESIGN`, `M-INTEGRATION` (`INT-R-52`, `INT-R-53`), `API_SPECIFICATION`
  (`EP-MAIL-005`), `ERD`, `M365_MAILBOX_SETUP`, `TESTING_STRATEGY`, `WINDOWS-DEVELOPMENT-SETUP`, `HANDOFF`, `SESSION_JOURNAL`,
  `docs/journal/2026-12-31-mail-audit-libraries.md`.

## 2026-12-31 — WhatsApp Intake: a person decides about unknown numbers (ADR-170, user 15:33 and 15:36)

- **Changed:** a WhatsApp message from a number no customer has makes no customer and no lead by itself any more. It waits in **WhatsApp Intake**, a page of
  its own below Inbox, for a Sales Manager, Sales Controller or System Admin. Messages from customers' numbers go on their lead as before.
- **Added:** **Lead** (a form filled in from the chat, which names whoever has the number or email already), **Block User** (at Meta too),
  **Send to Junk**, each to be taken back; in Junk and Blocked **Delete**, by hand and for good. The chats that waited in the Inbox are on this page now.
- **Fixed:** *Someone new* made a second customer without a word when a customer had the number.
- `V22_76` (additive), `EP-WA-015…019` in place of the list of waiting chats (API total 300). No new permission, setting or dependency.
- Files: `DECISIONS` (`ADR-170`, `ADR-160`, `ADR-161`), `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `UI_UX_SPECIFICATION`, `M-CRM` (`CRM-R-122`,
  `CRM-R-124`, `CRM-R-125`, `CRM-R-127…129`), `M-INTEGRATION`, `END_TO_END_FLOW` (1.42), `WHATSAPP_SETUP`, `HANDOFF`, `SESSION_JOURNAL`,
  `docs/journal/2026-12-31-whatsapp-intake.md`.

## 2026-12-31 — Schedule: every car on the lead can be chosen (user 15:44)

- **Fixed:** with the primary registration filled in, the Vehicle box offered only that car, because a browser filters a text box's suggestions by
  what is already in it. With two or more cars Vehicle is now a list of all of them, with **Another registration…** to type one that is not on the lead.
- Front end only: no migration, endpoint, permission or decision number.
- Files: `SCHEDULE-GUIDE`.

## 2026-12-31 — WhatsApp: what staff write on the phone is in Cargem too (ADR-165, user 13:43)

- **Found:** Cargem's number is in WhatsApp Business on a phone and in Cargem at once. That is why Meta refused to register it again and why its
  name can only be changed on the phone, and it is what was missing: what staff type on that phone never reached Cargem.
- **Added:** these messages stand in the chat as **From the phone**, with ticks and files; changed and deleted messages are told; the WhatsApp page says
  that the number is on a phone, what that needs and whether Meta passes its messages on; the bell tells administrators when Meta has cut the
  number off.
- `V22_74` (data only). No new endpoint, permission, setting or dependency. At Meta the field `smb_message_echoes` must be switched on.
- Files: `DECISIONS` (`ADR-165`, `ADR-161`), `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `UI_UX_SPECIFICATION`, `M-CRM` (`CRM-R-126`),
  `M-INTEGRATION`, `WHATSAPP_SETUP`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-31-whatsapp-chats.md`.

## 2026-12-31 — Six fixes after a code review, and the phone search on the board (ADR-162 to ADR-164, user 10:26)

- **Deposits (`ADR-162`):** a reservation email about a payment that is on the lead already adds nothing; a Sales Manager or System Admin takes a
  deposit off a lead with a reason; a stage's pop-up records nothing on a lead it could not read and offers **Try again**.
- **Hidden leads (`ADR-163`)** are back on the board when their customer gets in touch, with a task in the salesperson's bell.
- **Signing in (`ADR-164`):** only wrong sign-ins count, by account and, higher, by address; password resets are limited by account too; behind the
  tunnel the visitor's address is the one Cloudflare gives; `cargemctl` starts the web server afresh after an update.
- **Pages:** closing a message box clears its text; a customer found from a number or email is dropped as soon as that changes; writing a long
  reason no longer closes the hot, warm or cold panel; `07700` finds `+447700` on the board.
- `V22_73` (additive), `EP-LBC-037` (API total 296), three `RATE_LIMIT_…` settings. No new permission or dependency.
- Files: `DECISIONS` (`ADR-162…164`, `ADR-146`), `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `SYSTEM_ARCHITECTURE`, `UI_UX_SPECIFICATION`,
  `USER_STORIES`, `END_TO_END_FLOW` (1.41), `M-LEAD-LIFECYCLE` (`LEAD-R-45`, `LEAD-R-46`), `M-INTEGRATION`, `WINDOWS_SERVER_2022_GUIDE`,
  `LEAD-PAGE-GUIDE`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-31-review-fixes.md`.

## 2026-12-31 — WhatsApp, phase 3: chats on customers and leads (ADR-161, user 09:15)

- **Added:** customers' WhatsApp messages go on their lead, or wait for a person when it is not certain whose they are; staff answer on the
  lead's **WhatsApp** tab and in the **Inbox**, within 24 hours in free text, otherwise with a template Meta approved; ticks, unread counts, the
  bell; photos, PDFs, voice notes and videos are kept and shown; the Inbox searches in every message; **The number at Meta** on the WhatsApp
  page shows what is missing there and connects the number. Templates fill in the name, the registration, the next viewing and the sender. All of
  it is off until the access token is on the server.
- **The number:** Cargem gets `+447414466073` (user, 10:27 and 10:29), registered and paid for at Meta since 10:40 (user's pictures);
  `+447481604200` stays on its phone with its chats. `OD-WA-1` closed.
- New permission `whatsapp.use` (55 in all), `V22_71` and `V22_72` (additive), `EP-WA-004…014` (API total 295), `EP-LBC-023` with `q`. No new
  dependency.
- Files: `DECISIONS` (`ADR-161`, `ADR-160`, `OD-WA-1`), `SECURITY_DESIGN`, `API_SPECIFICATION`, `ERD`, `UI_UX_SPECIFICATION`, `M-CRM`
  (`CRM-R-122…125`), `M-INTEGRATION`, `WHATSAPP_SETUP`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-31-whatsapp-chats.md`,
  `scripts/doc-lint.mjs` (knows the new permission).

## 2026-12-30 — End of day: WhatsApp phase 2 is live, its number is open

- `5c9b65b` is on `main` and `CRM` and on the server; Meta checked the address at 16:44. The number the user gave stays in the WhatsApp
  Business app with all its chats (user, 16:53): `OD-WA-1`, with the choices in `WHATSAPP_SETUP`, section 0.
- Files: `HANDOFF`, `DECISIONS` (`ADR-160` amended, `OD-WA-1`), `WHATSAPP_SETUP`, `SESSION_JOURNAL`, `docs/journal/2026-12-30-end-of-day.md`,
  `docs/journal/2026-12-30-whatsapp-webhook.md`.

## 2026-12-31 — Leads opens faster (user 09:15)

- A click on Leads took about 1.1 s before the cards showed, nearly all of it the browser building date formatters; now about 0.2 s.
- The board is read as the pointer reaches Leads and kept for 30 minutes; the list is no longer drawn on the way to the board; browsers keep the
  built files. No endpoint, permission, table or dependency changed.
- Files: `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-31-leads-speed.md`.

## 2026-12-30 — WhatsApp, phase 2: the connection to Meta (ADR-160, user 16:02)

- **Added:** a public address Meta calls, believed only with Meta's signature; every call is saved before it is answered; **WhatsApp** under
  Administration shows the connection. Off until its settings are on the server. Nothing is put on a lead or sent yet.
- **Security rule changed:** CSRF has its first exclusion, that one address (`AGENTS` §6.7).
- `V22_70` (additive), `EP-WA-001…003` (API total 284). No new permission or dependency.
- Files: `AGENTS`, `DECISIONS` (`ADR-160`, `OD-INT-7`), `SECURITY_DESIGN`, `API_SPECIFICATION`, `ERD`, `UI_UX_SPECIFICATION`, `M-INTEGRATION`,
  `WHATSAPP_SETUP` (new), `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-30-whatsapp-webhook.md`.

## 2026-12-30 — The new lead page is taken into use (ADR-158, user 13:24)

- *"Great Now merge this branch and we will carry forward with this UI."* The page of the four entries on `ADR-158` below, together with
  the deposit at a handover (`ADR-159`) and the Cazoo clean-up (`INT-R-50`). Front end only for the page itself.
- **With the deposit:** the line under the car gives everything paid on the lead, and says *Deposit on 2 cars* when it was paid for
  several. A payment taken with the handover stands on the timeline with that move.
- Files: `DECISIONS` (`ADR-158` accepted), `UI_UX_SPECIFICATION` (11.2), `HANDOFF`, `SESSION_JOURNAL`, `docs/demos/LEAD-PAGE-GUIDE.md`,
  `docs/journal/2026-12-30-left-side.md`.

## 2026-12-30 — One text on the left of the lead page, calling in one place (ADR-158 amended, user 12:58)

- **Top of the page:** no phone icon and no **Call** on a desk or a tablet. **Log a call**, under the tabs, opens the same pop-up and dials
  the number. A phone keeps its large **Call**.
- **Left side:** every line is the same text, 13px regular, 24px from the next. Contact lines were 27px apart, the lines about the car
  34px with bold values. Grey says what a line is about, black or a status colour what it says. Pencils are grey like the copy buttons.
- **Tests:** `LeadPage`; `e2e/lead-workspace` compares the text and height of both kinds of line. Front end only: no migration, endpoint,
  permission or dependency.
- Files: `DECISIONS` (`ADR-158`), `UI_UX_SPECIFICATION` (11.2), `HANDOFF`, `SESSION_JOURNAL`, `docs/demos/LEAD-PAGE-GUIDE.md`,
  `docs/journal/2026-12-30-left-side.md`.

## 2026-12-30 — A tidier left side of the lead page (ADR-158 amended, user 12:15)

- **Customer:** the **Open customer** link is gone, and the name opens the customer's page. **Edit** is a pencil. Every source looks the
  same as the location beside it.
- **Enquiries:** the car is one tile with one fact to a line, always in the same order: **Deposit** (opens **Quotes & deals**),
  **Finance** (opens **Documents**), **Reserved elsewhere**, **Other leads on this car** (their list opens below). They were markers in
  different shapes, one of them a red count without words.
- **Other cars** and **Other enquiries** stand beside their label. Pencils, copy buttons and arrows are in one column.
- **Tests:** `LeadPage`; `e2e/lead-workspace`, `reservation`, `sales-exec`, `documents-idd`, `phone` and four more. Front end only: no
  migration, endpoint, permission or dependency.
- Files: `DECISIONS` (`ADR-158`), `UI_UX_SPECIFICATION` (11.2), `HANDOFF`, `SESSION_JOURNAL`, `docs/demos/LEAD-PAGE-GUIDE.md`,
  `docs/journal/2026-12-30-left-side.md`.

## 2026-12-30 — Finance and shared documents on the lead's timeline (ADR-158 amended, user 09:43)

- **On the timeline:** each finance step with who did it and the note (also in **History**, and after the application is withdrawn);
  a document's link that was copied or opened in WhatsApp; a cancelled document. An email names the document or template it was
  sent from.
- **At once:** a step on the **Documents** tab shows on the timeline, in the temperature and in the history without a reload. Coming
  back to the window, or opening a tab, reads again what the customer may have done meanwhile.
- **Why an email was not sent** is shown in full on a phone, on the lead and in the Inbox. It was cut off at the edge.
- A request for documents sent as a link is called that in *Sent to the customer*, not by its code.
- **Tests:** `leadTimeline`, `LeadPage`, `e2e/documents-idd.spec`. Front end only: no migration, endpoint, permission or dependency.
- Files: `DECISIONS` (`ADR-158`), `UI_UX_SPECIFICATION` (11.2), `M-CRM` (`CRM-R-108`), `M-CUSTOMER-DOCUMENTS` (`FIN-R-2`), `HANDOFF`,
  `SESSION_JOURNAL`, `docs/demos/LEAD-PAGE-GUIDE.md`, `docs/journal/2026-12-30-timeline-finance.md`.

## 2026-12-30 — A deposit with the handover, and the total on the card (ADR-159, user 09:34)

- Moving a lead to **Handover** can record a payment: the amount and how it was received. Optional; cash by a Sales Manager only.
- The £99 marker shows everything paid on the lead: £99 and £401 read £500.
- `EP-LBC-004` takes `deposit` with `HANDOVER`; `reservation` adds `total` and `payments`. No migration, endpoint or permission.
- Files: `DECISIONS`, `M-LEAD-LIFECYCLE`, `API_SPECIFICATION`, `UI_UX_SPECIFICATION`, `END_TO_END_FLOW` 1.40, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-30-handover-deposit.md`.

## 2026-12-29 — The lead page as a workspace, on its own branch (ADR-158, user 14:54)

- **Layout** after the user's picture: a bar with stage, temperature, salesperson and next lead; customer, cars and notes on the
  left; Timeline, WhatsApp, Documents, Appointments and Quotes & deals as tabs on the right; calling and writing at the foot.
- **Nothing is gone:** the old place and the new one of every function are in `docs/demos/LEAD-PAGE-GUIDE.md`.
- **New:** one timeline for messages, notes and history; previous and next lead; **Log a call** (`ACT-R-25`); **Reply** on an email.
- **Honest:** no AI assistant and no quotes exist, and the page says so. WhatsApp and SMS are recorded, not sent.
- **Fix:** an email closed without sending no longer stays in memory for the next one, here and in the Inbox.
- **Tests:** `leadTimeline`, `leadTrail`, `logCall`, `LeadPage`; `e2e/lead-workspace.spec`. Front end only: no migration, endpoint,
  permission or dependency. On the PC at `localhost:8091` beside 8089 (user 16:46) until it was taken into use on 30 December.
- **After the first look there:** the count of other open leads no longer hides its icon, their list opens in sight, and long names
  keep to their place.
- Files: `DECISIONS` (`ADR-158`), `SKILL.md` §0, `UI_UX_SPECIFICATION` (11.2, 8.1, 6), `M-CRM` (`CRM-R-105`), `M-CRM-ACTIVITIES`
  (`ACT-R-25`), `HANDOFF`, `SESSION_JOURNAL`, `docs/demos/LEAD-PAGE-GUIDE.md`, `docs/journal/2026-12-29-lead-page-redesign.md`.

## 2026-12-29 — End of day: handoff for 30 December (user 17:05)

- Where every version runs, what waits for the user, what is decided but not built, and the next steps. No code.
- Files: `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-29-wrap-up.md`.

## 2026-12-29 — Cazoo emails keep only the enquiry (INT-R-50, user 14:13)

- Cazoo's advert button, Trustpilot and social links, notices, "Original Recipients" and "CorrelationID" are removed from the lead's message and Email intake. The original is kept, and the reference is still read.
- No migration, endpoint or permission. Emails already saved need the one-time clean-up (`LEAD_EMAIL_CLEANUP_ENABLED`).
- Files: `M-INTEGRATION`, `SESSION_JOURNAL`, `docs/journal/2026-12-29-cazoo-email-text.md`.

## 2026-12-29 — A lead's history says who did each step (ADR-151, user 12:31)

- Each step ends with "by name (role) · at site", or "by System" and what it came from; older steps too.
- **Sort** on the board and in each stage also offers Hot first, Warm first and Cold first (user 12:34, `ADR-149` point 5).
- `V22_49`, additive. `EP-LBC-002` returns the name, role and site of each stage step. No new endpoint or permission.
- Files: `DECISIONS`, `ERD`, `UI_UX_SPECIFICATION`, `HANDOFF`, `docs/journal/2026-12-29-lead-rules.md`.

## 2026-12-29 — Won's deposit, hot and cold leads, nudges, and the logo (ADR-148 to ADR-150, user 09:49, 10:08)

- **Won** needs £401 or more besides the £99; the pop-up takes what is missing. **Cash** is entered by a Sales Manager only.
- **Hot, warm, cold:** light red, yellow and blue bars at the top of each card that say why and are changed from there (bars since 11:59, a round mark before).
- **Quiet leads:** a nudge after 48 hours, the managers after two missed ones. **Viewings** of one car within 48 hours: a warning.
- **Review emails** older than 7 days are cleared by the system. **The 48-hour review's email** is sent by the server, not the PC (user 12:17); it reaches people once the server's Microsoft 365 sending is on.
- **Logo** at the top of the side menu.
- **API:** `EP-LBC-034…036`; `EP-LBC-004`, `EP-ACT-004`, `EP-ACT-008` amended. `V22_46` to `V22_48`, additive. No new permission or dependency.
- Dealership moves (`C-3`) are recorded only.
- Files: `DECISIONS`, `MANAGEMENT_DECISIONS`, `CLARIFICATION_REGISTER`, `PRODUCT_REQUIREMENTS`, `M-CRM`, `M-CRM-ACTIVITIES`, `M-CRM-ENGAGEMENT`, `M-LEAD-LIFECYCLE`, `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `UI_UX_SPECIFICATION`, `END_TO_END_FLOW` 1.38, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-29-lead-rules.md`.

## 2026-12-29 — Pushed to `main`; six customer names corrected (user 09:42)

- `CRM` and `main` go from `f2d532f` to `dc29843` on both remotes (`ADR-146`, `ADR-147`, `V22_45`). Data only on the PC: no code.
- Files: `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-29-push-and-names.md`.

## 2026-12-28 — End of day: the handoff for 29 December (user 16:52)

- **One list instead of several:** where each version runs, the eleven points that wait for the user, what is decided but not
  built, which documents are behind, known faults, and what must be done before the public domain opens. The 24 December list
  is marked superseded.
- **Corrected:** six customers, not one, carry "Email:" and an address after their name.
- Files: `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-wrap-up.md`. No code.

## 2026-12-28 — Colour schemes, dark mode and white registration plates (ADR-147, user 16:05, 16:10)

- **Theme:** four swatches (Lime, Lilac, Peach, Teal) and a light and dark switch in the top bar, on More on a phone. Kept in the browser. Light Teal stays the default.
- **Plates:** registrations are white with a blue band and black letters; the customer page and the My day list now show them as plates too.
- **Fix:** the count on a bell is readable in dark mode. Printing in dark mode gives a light page.
- **Tests:** `tokens.test` covers all eight combinations; `theme.test`; `e2e/theme.spec`. Frontend only: no migration, endpoint, permission or dependency.
- Files: `DECISIONS` (`ADR-147`), `SKILL.md` §0, `UI_UX_SPECIFICATION`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-colour-themes.md`.

## 2026-12-28 — A mistyped deposit is corrected with a reason (ADR-146, user 16:06)

- **On the lead:** a Sales Manager or System Admin has **Correct deposit** beside the amount of a deposit typed by hand: the amount, how it was paid, and a reason. The first entry and every correction stay in the lead's History and show on the customer's next lead. A payment that a reservation email reported is not corrected.
- **API:** `EP-LBC-033` (`crm.configure`); `EP-LBC-002` and `EP-LBC-028` return `deposits[]`. `V22_45`, additive. No new permission or dependency.
- **Tests:** `DepositCorrectionTest`; `deposits.test`, `CorrectDepositDialog.test`; `e2e/deposit-correction.spec`.
- Files: `DECISIONS` (`ADR-146`; `ADR-145` amended), `M-LEAD-LIFECYCLE` (`LEAD-R-42`, `OD-STAGE-2` closed), `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `UI_UX_SPECIFICATION`, `END_TO_END_FLOW` 1.37, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-deposit-correction.md`.

## 2026-12-28 — The day's board work pushed to `main` on both remotes (user 15:11)

- `CRM` and `main` go from `3f3ea40` to `board-stages-28dec`: `ADR-143`, `ADR-144`, `ADR-145`, `INT-R-51`, `V22_42` to
  `V22_44`. No other branch held anything that it lacks.
- **Tests only:** `e2e/auth`, `crm`, `assignment-notice`, `reservation` and `meeting-review` match today's screens and a
  database with many leads; `meeting-review` runs only against a database named for it.
- Files: `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-stage-details.md`, `docs/journal/2026-12-28-review-emails-tab.md`.

## 2026-12-28 — Tighter board card, stage bars that point to the next stage (user 14:48, 14:51)

- **Card:** the salesperson's short name is between the registration and the source, and the arrow at the right end of the stage and follow-up line; the card has no foot on a PC. A phone's card is unchanged.
- **Stage bars:** each stage's title, count, target and sort sit on a grey bar with a point that fits the next one.
- **Fixes:** **Longest in stage** sorts by the clock hours a card shows (`ADR-143`), not by whole days; the page's buttons keep to one line from 1200px.
- **Tests:** `boardSort.test`, a contrast check in `tokens.test`; `e2e/crm.spec` (the name on a closed card), `e2e/board-order.spec` (brings its own leads). Frontend only: no migration, endpoint, permission or dependency.
- Files: `UI_UX_SPECIFICATION`, `DECISIONS` (`ADR-145` amended), `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-stage-details.md`.

## 2026-12-28 — A stage asks for its details when a lead is moved into it (ADR-145, user 13:41, 13:49, 13:54)

- **Pop-ups:** Commu. Started asks how the customer was contacted (email, SMS, WhatsApp, call) with an optional note; Reserved / Deposit the amount and how it was paid; Viewing and Handover the day and time, booked in the diary for reception. Saved with the move or not at all; shown in the lead's History.
- The booking type Test drive is titled **Test Drive / Viewing**.
- **API:** `EP-LBC-004` takes `contact`, `deposit` or `booking` and refuses a move without what the stage asks for; `EP-LBC-001/002/028` return what was recorded. `V22_44`, additive. No new endpoint, permission or dependency.
- **Fix:** the arrow between two stages in the lead's History is read properly by a screen reader.
- **Tests:** `StageDetailsTest`; `stageDetails.test`, `StageDetailsDialog.test`, `calendar.test`; `e2e/stage-details.spec`, and the specs that move leads.
- Files: `DECISIONS` (`ADR-145`; `ADR-112` §2 superseded, `ADR-141` amended), `M-LEAD-LIFECYCLE` (`LEAD-R-40/41`, `OD-STAGE-2`), `M-CRM-ACTIVITIES` (`ACT-R-24`), `API_SPECIFICATION`, `ERD`, `SECURITY_DESIGN`, `UI_UX_SPECIFICATION`, `MANAGEMENT_DECISIONS` (`C-2`, `MD-16`, `MD-20`), `END_TO_END_FLOW` 1.36, `SCHEDULE-GUIDE`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-stage-details.md`.

## 2026-12-28 — Stage targets in clock hours, stage titles open the list, a History timeline (ADR-143)

- Each lead stage has a target in clock hours (New Lead 48, Commu. Started 48, Booking / Viewing 48, Reserved / Deposit 24, Handover 24; Won none), changed by a System Admin or Sales Manager on the board's **Stage targets** screen (`EP-LBC-031/032`, `V22_42`). Cards show time in stage in hours under two days.
- A stage title on the board opens the Leads list for that stage; everyone now sees the Stage filter there.
- "Qualified — Communication Started" is now "Commu. Started".
- The lead board order is New Lead, Commu. Started, Reserved / Deposit, Booking / Viewing, Handover, Won / Sold (`ADR-144`, `V22_43`, user 13:04). The order can be changed on the Stage targets screen with up and down buttons (user 13:13); Won stays last.
- The lead's History is a timeline grouped by day, with an icon and colour for each kind of event.
- A board card has one forward arrow in the middle and no back arrow; **Mark lost** moved off the card to a button under the names on the lead (user 13:41, `UI_UX_SPECIFICATION`).

## 2026-12-28 — Board without a limit, reopening, follow-ups that follow the lead, one customer per phone (ADR-142, user 10:49)

- Built on branch `crm-fixes-28dec`; not pushed. No migration, no new permission, no new dependency.
- **API:** `EP-LBC-029` (reopen), `EP-LBC-030` (hide or show several), `EP-CUST-010` (who already has this email or phone). `EP-LBC-001` has no limit; hiding needs `crm.assign_lead`.
- **Screens:** Select leads on the board and the list; Reopen lead; a question before Won; New enquiry, walk-in and Add customer details fill from a known customer.
- **Fixes:** the diary's customer search finds a phone as typed; marking a closed lead lost is a plain refusal, not a server error; no customer named "Email:".
- **Tests:** `LeadOutcomeTest`, `CustomerMatchTest`, additions to `LeadEmailParsersTest`; `confirmMove.test`, `customerFill.test`; `e2e/lead-outcome.spec`. Results in the journal.
- Files: `DECISIONS` (`ADR-142`), `API_SPECIFICATION`, `M-LEAD-LIFECYCLE`, `HANDOFF`, `SESSION_JOURNAL`, `docs/journal/2026-12-28-crm-fixes.md`.

## 2026-12-28 — Answers recorded and contradictions corrected; no development (user 10:08, 10:33)

- **Recorded:** deposit before Won (`MD-16`), finance approval marked by the salesperson (`MD-17`), temperature from activity plus manual marking (`MD-18`, thresholds proposed), clearing held lead emails (`MD-19`), viewings with their own record and a 48-hour gap (`MD-20`), Stripe as the source of truth (`MD-21`), `V23` approved (`MD-22`), screen decisions (`MD-23`), 48-hour review in business hours with an email (`MD-07`).
- **Answered:** `Q-004`, `Q-055`, `Q-058`, `Q-068`, `Q-074`, `Q-079`, `OD-013`. `Q-075` was already answered and is now counted so.
- **Corrected to match the system:** controllers see the whole dealership; an enquiry joins the customer's open lead; teams exist; story ids in `MD-03` and `MD-06`; the permission count (54).
- **Still in conflict:** `C-1…C-6` in `MANAGEMENT_DECISIONS`.
- Files: `MANAGEMENT_DECISIONS` (`MD-16…MD-23`, corrections to `MD-03`, `MD-06`, `MD-07`, conflicts `C-1…C-6`), `CLARIFICATION_REGISTER`, `DECISIONS`, `PRODUCT_REQUIREMENTS`, `USER_STORIES`, `M-CRM`, `M-CRM-CONFIG`, `M-CRM-ACTIVITIES`, `M-CRM-ENGAGEMENT`, `M-LEAD-LIFECYCLE`, `M-LEAD-INTAKE-API`, `M-INTEGRATION`, `STAKEHOLDER_REQUIREMENTS_2026-12-09`, `ERD`, `MULTI_TENANCY`, `HANDOFF`, `SESSION_JOURNAL`.

## 2026-12-28 — Review emails have their own tab (INT-R-51, client 13:16)

- Email intake: **Review emails** between Lead emails and Finance emails; Lead emails no longer shows emails in review. Finance emails stay in their tab.
- `EP-MAIL-001` takes `category=LEAD` and `category=REVIEW`. No migration, no permission change. Branch `email-review-tab`, not pushed.
- Docs: M-INTEGRATION, DECISIONS (`ADR-113` amended), API_SPECIFICATION, `docs/journal/2026-12-28-review-emails-tab.md`.

## 2026-12-28 — Lead emails keep only the enquiry (INT-R-50, client 11:01)

- `LeadEmailText` (new) removes the fixed text Click Dealer, Autotrader, CarGurus and AA Cars put around an enquiry; used for the lead's message, Add as lead and the Email intake page. The stored original is unchanged; no migration and no screen change.
- `LeadEmailCleanup` (`LEAD_EMAIL_CLEANUP_ENABLED`, one start only) cleans the messages already on leads from their stored originals (user 11:13).
- Merged with the CRM fixes of 28 Dec (`5fcaf90`) on branch `lead-email-text`, not pushed.
- Docs: M-INTEGRATION (`INT-R-50`), SESSION_JOURNAL, `docs/journal/2026-12-28-lead-email-text.md`.

## 2026-12-24 — End of day: new design live; previous design kept

- `CRM` and `main` = `e9282d7` on both remotes, live on the server (confirmed 16:51): the new Cargem design (`ADR-141`) merged as one revertible commit on top of today's CRM work, the handover edit history (`V22_40`) and `diary.book_for_others` (`V22_41`).
- The previous look is kept as branch `previous-design` (`da5ea2c`); `git revert -m 1 e9282d7` restores it without touching the database.
- Handoff §0 lists what is still open for Monday 28 Dec.

## 2026-12-24 — Lead cards on the board have square corners (client 14:45)

- Branch `ui-redesign`, `board.css` only. The narrower card of 14:32 was withdrawn at the user's request.

## 2026-12-24 — The Cargem look and a phone layout that works like an app (ADR-141, client 12:41)

- Branch `ui-redesign`, front end only: no change to the server, database, permissions or rules, and no new dependency.
- New type, colours and shapes (`tokens.css`); the board's styles moved to `board.css`. Fonts regenerated by `fetch-fonts.mjs`.
- Phones: `phone.css`, `useNarrow`, `TabBar`, `/more`, `MoveStageDialog`, `LeadPhone`, `PhoneFilters`, `MessagesSwitch`, `manifest.webmanifest` and icons.
- Docs: `SKILL.md` §0, `UI_UX_SPECIFICATION` §1, §2, §8, `DECISIONS` (ADR-141).
- **Tests:** see `docs/journal/2026-12-24-ui-redesign.md`.

## 2026-12-24 — Every page starts at the same gap from the menu (client 12:07)

- `.page` no longer centres a 1440 px column: every page starts 24 px from the menu and uses the full width, as Leads, the Diary, Chat and Inbox already did (`page-wide`). Checked in a browser at 1900 px: the title of Dashboard, Chat, My day, Sales performance, Lead assignment, Leads, the board, Diary, Inbox, Users, Customers and My profile all start at x = 252.

## 2026-12-24 — Only reception and managers book for someone else (ADR-140, client 11:32/11:36)

- New capability `diary.book_for_others` (`V22_41`, catalog 53 → 54), granted to Receptionist, Sales Manager, Sales Controller and System Administrator. Only they see the booking form's **With** choice; Logistics, Workshop and everyone else book as themselves (`ActivityService.responsible`).
- **Tests:** `ScheduleTest` 9/9 (new: options and 422 for Logistics, own booking, reception books for a salesperson), `ActivityTest` 7/7, `PermissionsCatalogTest` 5/5, `PermissionMatrixTest` 19/19 (new: exactly four holders).

## 2026-12-24 — Diary card buttons at the top; walk-in beside the Customer label (client 11:24)

- Diary: Customer arrived and Edit sit side by side at the top of a card; Edit is a pencil (titled Edit, named "Edit handover") so both fit a week column.
- Schedule dialog: New walk-in customer sits beside the Customer label as an accent-coloured button.
- **Tests:** `schedule.spec`, `handover-edit.spec` pass on 8089; axe clean on the dialog.

## 2026-12-24 — Ask before a reserved lead goes back before Reserved / Deposit (client 11:12)

- Moving a lead with a reservation (the £99 marker) to a stage before Reserved / Deposit now asks *"This lead has a £99 reservation. Move it back anyway?"* first: by drag, by the card's back arrow and by Move stage on the lead page (`features/crm/confirmMoveBack.ts`). Forward moves and Handover → Reserved do not ask. A browser guard only; the server still accepts the move.
- **Why:** The customer's lead was moved to Reserved by its reservation email at 10:20 and dragged back by hand at 10:21, which hid the marker. It was the only open reserved lead outside Reserved.
- **Tests:** `confirmMoveBack.test.ts` (3); manual browser check on 8089: the back arrow asks and, answered No, the lead stays; Move stage asks and, answered Yes, moves.

## 2026-12-24 — Board opens longest-in-stage first; a dragged card lands where it is dropped (client 10:47)

- **Default order:** every stage opens with the leads that have waited longest first (ties: the older lead first). "Longest in stage" is now the board's default Sort and the first choice in each stage's sort.
- **Drag and drop:** a card dragged into a stage, or within it, lands where it is dropped; a line shows where. The hand-placed order lasts until the board is loaded again (or that stage's sort is changed), then the stage sorts by time in stage again. Nothing is stored.
- **Tests:** new `e2e/board-order.spec.ts` (default order, drop position, order after a reload) passes; vitest 43/43.

## 2026-12-24 — Edit a handover with a reason; every edit kept (ADR-139, client 09:34)

- **Schedule and Diary:** an open vehicle handover has **Edit**: date, start and end time, vehicle and notes, with a required reason. The dialog lists every earlier edit: when, who, why and what changed.
- **Backend:** `EP-ACT-003` takes `reason`, `description` and `vehicleRegistration` (absent = unchanged) and refuses a handover edit without a reason (422); an edit with a reason is kept in `crm_activity_edits` (`V22_40`, additive). New `EP-ACT-012` `GET /crm/activities/{id}/edits` (`crm.manage_activity` or `diary.use`), with a dealership isolation check in `ScheduleTest`.
- **Tests:** `ScheduleTest` 8/8 and `ActivityTest` 7/7; new `e2e/handover-edit.spec.ts` passes, axe clean on the dialog.

## 2026-12-24 — Lead board: faster, sort each stage, follow-ups in days; copy beside every registration (client 09:34)

- **Faster Leads:** a board column draws 30 cards and adds 30 more as its end scrolls into view (or on "Show more"); the list view draws 50 rows at a time the same way. Every lead is still loaded once, so search, filters, counts and sorting cover the whole stage. Locally, 454 cards went from about 26,000 page elements to 5,900 and the first card from about 680 ms to 530 ms. The board, the list and the dashboard now share one board load instead of two. The 500-card limit on the board API is unchanged.
- **Sort each stage:** a small sort beside each stage's target (Newest, Oldest, Longest in stage, Next follow-up, Name A to Z), kept in the address; the board-wide Sort is the default for the rest. Two new board-wide choices: Oldest first and Name A to Z.
- **Follow-ups in days:** a board card says "Overdue 5 days", "Overdue today", "Follow-up tomorrow" or "Follow-up in 2 days" on the London calendar; the date and time show on hover (`relativeDays` in `lib/format.ts`, unit-tested).
- **Copy:** the board copy button already worked over plain http (d4bba81, confirmed by the client 09:43). A shared `CopyButton` now sits beside every registration that had none: lead page plates, vehicles dialog, previous enquiries, assignment notice, arrival banner, Schedule card, Diary, Activities, My day, review list and the sales report. Inbox rows are buttons themselves, so they have none.
- **Tests:** vitest 43/43; `crm.spec` and `lead-dates.spec` pass against the rebuilt stack; axe clean on the board.

## 2026-12-22 — "Reserved elsewhere" back in the lead bar beside History (client 11:42)

- **Lead page:** the £ count button under the name is gone again; "Reserved elsewhere" is back as the button beside History that opens the details, as at 09:22. "Also open" still shows on every open lead.
- **Tests:** `e2e/reservation.spec.ts` uses the bar button and dialog (skips without manual email upload); checked on Kim's real lead, axe clean.

## 2026-12-22 — "Also open" on every open lead; "Reserved on another lead" beside it (client 11:34)

- **Why it was missing:** "Also open" was only worked out for a lead that held a reservation itself, so a lead like Kim's (Booking / Viewing, with two reservations on other leads for its car) showed none.
- **Backend:** `LeadService.openElsewhere` now uses the lead's own registration when it has no reservation; still open leads only, never their customers. ADR-136 row amended.
- **Lead page:** "Reserved on another lead" moved from beside History to the markers under the name, as a £ count button that drops down each reservation (amount, date, who holds it, Open that lead). The old dialog and its styles are gone.
- **Tests:** `LeadReservationTest` 6/6 (an unreserved lead now lists the others); `e2e/reservation.spec.ts` updated for the button (skips without manual email upload); checked on Kim's real lead, axe clean.

## 2026-12-22 — "Also open" as a count button with a drop-down (client 10:21)

- **Lead page:** beside £99, "Also open" is now a small people button with a count that always shows (no mark as read); a click drops down the list of the other open leads on the car, one compact line each, with Reserved where it applies. The shared `BellMenu` takes an icon and a count label for this.
- **Tests:** `e2e/reservation.spec.ts` updated (skips without manual email upload); checked on a real lead with 11 others, axe clean.

## 2026-12-22 — "Also open" as a list going down (client 10:14)

- **Lead page:** beside the £99 marker, the other open leads on the car (ADR-136) are now a box on their own line headed **Also open on <registration> (N)**, one lead per line, each linking to that lead; it scrolls past about nine. Customers are still not named.
- **Tests:** `e2e/reservation.spec.ts` updated for the list (it skips on a server without manual email upload); checked on a real reserved lead with 11 others, axe clean.

## 2026-12-22 — Dashboard warnings in a bell beside the greeting (client 10:09)

- **Screens:** the dashboard's quiet-sources box becomes the same bell as My day, beside the greeting (`Dashboard alerts`): lead sources gone quiet and leads past 48 hours without a reservation or deposit. `MyDayBell` is renamed `LeadAlertsBell` and takes the title; read marks are shared by both pages. The quiet-sources box stays on Leads.
- **Tests:** `e2e/notification-bell.spec.ts` now also covers the dashboard bell, 1/1 passed, axe clean; vitest 40/40.

## 2026-12-22 — My day warnings in a bell beside the title (client 10:04)

- **Screens:** on My day, the **lead sources gone quiet** (ADR-107) and **48 hours without a reservation or deposit** (ADR-118) boxes become a bell beside the title (`My day alerts`, for `crm.assign_lead`). It works like the reminders bell: unread count, list, mark one or all read, Escape or a click outside closes it. A warning counts as unread again when it changes. The quiet-sources box stays on Leads and the dashboard; the unused `ReviewDueNotice` was removed.
- **Code:** the bell is now one shared component, `components/ui/BellMenu.tsx`, with read marks in `lib/readMarks.ts`. The reminders bell uses it too.
- **Tests:** `e2e/notification-bell.spec.ts` covers both bells, 1/1 passed, axe clean; vitest 40/40.
- **Docs:** UI_UX_SPECIFICATION.

## 2026-12-22 — CI: Docker API version for Testcontainers on GitHub (user 09:58)

- The first CI run on `main` (ab916f1, both repos) failed all 178 integration tests in 16 s: GitHub's runner has Docker
  Engine 29, which refuses the API version Testcontainers 1.21.0 asks for (defect `D-012`). `ci.yml` now writes
  `api.version=1.44` to `~/.docker-java.properties` before the backend steps, as on the developer machine. Upgrading
  Testcontainers is the lasting fix and needs a recorded decision (AGENTS §11.2).

## 2026-12-22 — Reminders bell; Reserved elsewhere as a button (client 09:22)

- **Screens:** the follow-up reminder banners above every page (ACT-R-4, ADR-106) become a **bell** beside the user's name: a red count of unread reminders; a click opens the list (overdue or reminder, type, subject, lead, due time), each with a mark-as-read dot, **Mark all as read** and **Open My day**; Escape or a click outside closes it. Read marks are kept in this browser; the follow-up stays on My day until done. `ReminderBanner.tsx` removed; the customer-arrived and assignment notices are unchanged.
- **Lead page:** the yellow **Reserved on another lead** box (ADR-136) becomes a **Reserved elsewhere** button with a count beside History in the overview bar; it opens the details in a dialog. The same reservation listed twice is shown once.
- **Tests:** `e2e/notification-bell.spec.ts` 1/1 passed, axe clean. `crm.spec` updated for the bell, but it now stops earlier at its follow-up step: the Follow-ups card became **Schedule** in 407c287. That is left to the Schedule work.
- **Docs:** UI_UX_SPECIFICATION.

## 2026-12-22 — Lead page: the Schedule button sits in the Customer profile card; Diary contrast (client 09:15)

- The **Schedule** button moved from the lead page header into the **Customer profile** card; the **Schedule** card leaves
  the page body while nothing is booked and appears with the first booking. Finished and cancelled Diary entries are no
  longer faded (an axe contrast failure on the shared data); they take a plain background and a dashed edge.
  The button is also there on a won or lost lead, as the follow-up form was (a handover comes after the sale), and
  `e2e/crm.spec.ts` books its follow-up through it.   UI_UX_SPECIFICATION; `e2e/schedule.spec.ts` passing on the branch's own stack.

## 2026-12-22 — `crm-lead-flow` merged into `CRM` (user 09:06), not pushed

- Rebased onto `b6e6e93`; CHANGELOG, HANDOFF, SESSION_JOURNAL conflicts resolved keeping both; flow entry renumbered
  1.35 (Schedule took 1.34). HANDOFF §0 new position. Shared stack rebuilt (V22.39) after a backup.

## 2026-12-21 — Several reservations on one car: "Reserved by" each holder, "Also open" on a reserved lead (ADR-136 amended)

- User 15:29. Several leads may reserve the same car (already allowed; now tested). Board cards list every other
  reserving lead as **Reserved by** + the first four letters of its salesperson (`reservedElsewhere` is now a list with
  `heldBy`); a reserved lead's page shows **Also open: …** beside £99 (`openElsewhere[]`, new on `EP-LBC-002`).
- Files: `DECISIONS` (ADR-136), `M-LEAD-LIFECYCLE` (LEAD-R-35), `API_SPECIFICATION` (EP-LBC-001/002),
  `UI_UX_SPECIFICATION`, `END_TO_END_FLOW` 1.35, `RESERVATION-MARKER-GUIDE`, journal, `HANDOFF`, `SESSION_JOURNAL`.

## 2026-12-21 — End of day: everything committed, hand-off for 22 December (user 16:57)

- **Committed:** the Schedule follow-ups (`ADR-138`) and the end-of-day documents: journal `2026-12-21-wrap-up.md`, HANDOFF
  §0 rewritten as the start point for 22 December, session journal rows. `schedule` fast-forwarded into `feat/m1-phase4`.
- **Checks on those commits:** backend `spotlessCheck test integrationTest securityTest` 131/190/108, all passing; frontend
  `tsc -b`, `eslint . --max-warnings 0`, vitest 40/40, `vite build`; `e2e/schedule.spec.ts` passing on the branch's own
  stack; doc-lint clean.
- **Not pushed:** `CRM` is ahead of both remotes. Pushing, rebuilding the shared stack and merging `crm-lead-flow` wait for
  the user (journal `2026-12-21-wrap-up.md` §3).

## 2026-12-21 — Schedule: Logistics and Workshop, who is told of an arrival, notes as tasks, walk-ins (ADR-138)

- The user's answers (16:55) on branch `schedule`. `V22_39`: roles `LOGISTICS` and `WORKSHOP` (diary, read-only stock,
  dashboard, chat); capability `diary.arrival_alerts` (catalogue 53) for System Admin and Sales Controller;
  `crm_arrival_seen` so each person's Seen is their own. A booking can be with any diary user; `EP-ACT-009/010` accept the
  diary capabilities. The Note tab saves a task; **New walk-in customer** in the dialog; the banner names who the booking
  is with. Also `vite.config.ts` no longer needs Node types (`tsc -b`). DECISIONS `ADR-138`; M-CRM-ACTIVITIES
  `ACT-R-19…22` (`OD-ACT-4…6` closed); SECURITY_DESIGN §4.2, §4.3, §14.2a; API_SPECIFICATION; ERD; UI_UX; END_TO_END_FLOW
  1.34; demo guide; journal `2026-12-21-schedule.md`.

## 2026-12-21 — Schedule, the shared Diary and "Customer arrived" (ADR-137)

- Branch `schedule`. `V22_38`: test drive and vehicle handover types, "Follow-up call", `activity_types.on_premises`;
  `crm_activities` gains the customer (a lead is optional), end time, description, vehicle, who booked it and the arrival;
  capability `diary.use` (catalogue 52) for System Admin, Sales Manager, Sales Controller and Receptionist.
  `EP-ACT-006…011` (endpoints 271); `EP-ACT-001…003` amended. DECISIONS `ADR-137`, M-CRM-ACTIVITIES `ACT-R-9…18` and
  `OD-ACT-4…6`, API_SPECIFICATION, SECURITY_DESIGN (catalogue, grants, `ACTIVITY_ARRIVAL_RECORDED`), ERD,
  UI_UX_SPECIFICATION (`ROUTE-34`), END_TO_END_FLOW 1.33, HANDOFF, SESSION_JOURNAL, `scripts/doc-lint.mjs` (the `diary`
  permission module); demo guide `docs/demos/SCHEDULE-GUIDE.md`. Journal `2026-12-21-schedule.md`.

## 2026-12-21 — Reservation emails move the lead to Reserved / Deposit; "£99 reserved" and "Reserved elsewhere" (ADR-136)

- Branch `crm-lead-flow`. `V22_37` (`lead_reservations`); email format `CLICKDEALER_RESERVATION` (amount and date read);
  an open lead before Reserved / Deposit moves there (history with no actor and the reason "Reservation email";
  `STATUS_CHANGED` audited); board
  card and lead page marker (amended 14:02 at the user's request: a green "£99", no word, under the customer's name on
  the lead page); other open leads on the registration show "Reserved elsewhere" and a notice. Earlier emails applied
  once (approved 14:07) by `ReservationBackfill` (`RESERVATION_BACKFILL_ENABLED`, `.env.example`,
  `server.env.template`): 37 recorded, 34 leads moved.
  No stock reservation; no new endpoint (total 265). DECISIONS `ADR-136`, M-LEAD-LIFECYCLE `LEAD-R-35`, M-INTEGRATION
  `INT-R-49`, API_SPECIFICATION (`EP-LBC-001/002/025`, email intake rules), ERD, SECURITY_DESIGN, UI_UX_SPECIFICATION,
  LEAD_EMAIL_FORMATS, END_TO_END_FLOW 1.32, HANDOFF, SESSION_JOURNAL; demo guide
  `docs/demos/RESERVATION-MARKER-GUIDE.md`. Journal `2026-12-21-reservation-marker.md`.

## 2026-12-21 — The client's lead flow: one open lead per customer; earlier enquiries on the new lead (ADR-135)

- Branch `crm-lead-flow`. `ADR-135` supersedes `ADR-133`, `ADR-111` §1 and `ADR-134` §2 and §4: a known customer's
  enquiry joins their open lead on every channel (source touch, registration, message; the partner API now keeps the
  message); after a win or a loss a new lead opens on the same profile; the source a lead came in on is its primary
  source (the source choice is removed; reports credit `source_id` again). `EP-LBC-027` takes a registration only;
  `EP-LBC-028` (earlier enquiries, total 265); `EP-LBC-003` outcome `ATTACHED_ELSEWHERE`; email reason
  `SEVERAL_CUSTOMERS`. DECISIONS, API_SPECIFICATION, ERD (`primary_source_id` unused), SECURITY_DESIGN §4.4,
  M-LEAD-LIFECYCLE `LEAD-R-11`, `LEAD-R-33`, `LEAD-R-34`, M-INTEGRATION `INT-R-28`, UI_UX_SPECIFICATION,
  END_TO_END_FLOW 1.31, HANDOFF, SESSION_JOURNAL; demo guide `docs/demos/LEAD-FLOW-GUIDE.md`. Journal
  `2026-12-21-lead-flow.md`.

## 2026-12-21 — Several registrations on a lead; primary registration and source (ADR-134)

- `V22_36` (`lead_registrations`, `leads.intake_vehicle_vrm`, `leads.primary_source_id`), `EP-LBC-026/027` (total 264),
  audit `LEAD_REGISTRATION_ADDED`, `LEAD_PRIMARY_CHANGED`; sales reports credit the primary source. DECISIONS, API_SPECIFICATION,
  ERD, SECURITY_DESIGN, M-LEAD-LIFECYCLE `LEAD-R-33`, UI_UX_SPECIFICATION, END_TO_END_FLOW 1.30. Journal
  `2026-12-21-returning-customers.md`.
## 2026-12-21 — Returning customer's new enquiry is a new lead on the same profile (ADR-133)

- Email intake: a known customer's email about a new registration, or from a new source, opens a new lead on the
  same profile instead of Duplicate. DECISIONS `ADR-133`, M-INTEGRATION `INT-R-28`, API_SPECIFICATION
  `EXISTING_CUSTOMER`; `EmailIngestionTest` updated and extended.
## 2026-12-21 — Lead API gateway built: core and Autotrader sandbox polling (ADR-132)

- **Added:** `ADR-132`; `EP-GW-001…003` (API total 262 with `EP-LBC-025` from the leads-by-date work); `V22_34` (`integration_ingestion.channel`, `.sandbox`; `lead_messages` channel `PORTAL`) and `V22_35` (`UPDATED` outcome); audit `GATEWAY_CONNECTOR_POLLED`; `/settings/integrations/gateway`; `AUTOTRADER_*` settings in compose and `.env.example`.
- **Docs:** M-INTEGRATION §4b and Autotrader readiness, ERD, UI_UX, SECURITY_DESIGN, END_TO_END_FLOW 1.29 (stage 19a-iv), HANDOFF. Journal `2026-12-21-lead-api-gateway-build.md`.

## 2026-12-21 — AA Cars lead emails; lead API gateway plan

- **AA Cars parser** (`LeadEmailParsers`, `AACARS_LEAD`): name, phone, email, postcode, message and an advert summary (vehicle, price, year, mileage, fuel, gearbox, reg); direct and forwarded copies. `LeadCapturePort.EmailEnquiry` gains `postcode`, set only on a customer the email created. LEAD_EMAIL_FORMATS §1–§2 and M-INTEGRATION updated. Backend unit 124/124, integration 160/160. Journal `2026-12-21-aa-cars-email-parser.md`.
- **Lead API gateway:** plan for approval only, no code (`2026-12-21-lead-api-gateway-plan.md`).

## 2026-12-18 — End of day: checks, hand-off, push (owner 16:52)

- **Committed:** the Windows server deployment guide and scripts (`docs/deployment/`); end-of-day journal, HANDOFF §0, session journal row.
- **Checks on the combined branch:** backend `spotlessCheck test integrationTest securityTest --rerun-tasks` 121/160/104, all passing; frontend tsc and eslint clean, vitest 37/37; doc-lint clean.
- **Pushed:** `feat/m1-phase4` as `CRM` to `origin` and `office`. Open items for Monday in `docs/journal/2026-12-18-end-of-day.md`.

## 2026-12-18 — Chat attachments with compression (ADR-131, client 15:41)

- **Added:** `V22_33` (`chat_attachments`, permanent by trigger; a message with files may have no text); `EP-CHAT-015` send a message with up to five JPEG, PNG or PDF files in one request; `EP-CHAT-016` and `EP-CHAT-026` open a file (participant or monitoring), audited `CHAT_ATTACHMENT_OPENED` / `CHAT_CONVERSATION_MONITORED`; EP-CHAT count 23, API total 258.
- **Compression:** photos are scaled to at most 2,000 pixels and re-encoded as JPEG in the browser before upload (the test photo went from 10.7 MB to 202 KB); the server re-encodes again and strips EXIF; PDFs go as they are. Limits 10 MB a file, 20 MB a message.
- **Screens:** Attach button and drag-and-drop in the message box, each file listed with its size before and after; sent photos as thumbnails that open larger, PDFs as download cards; "Sent a file" in the conversation list. Monitoring shows the same files.
- **Checks:** `ChatAttachmentTest` 3/3, `ChatTest` 8/8, `ChatSecurityTest` + permission matrix 23/23, `ModuleBoundaryTest` 5/5; vitest 37/37; Playwright `chat.spec` (attaches a 10.7 MB photo and a PDF) and `chat-monitor.spec` 1/1 each, axe clean; doc-lint clean.

## 2026-12-18 — New leads today counts customers (client 15:44)

- Dashboard **New leads today** counts distinct customer profiles; `EP-LBC-001` cards add `customerPublicId`.
  UI_UX_SPECIFICATION and API_SPECIFICATION updated; `e2e/dashboard-new-leads.spec.ts` added.

## 2026-12-18 — Registrations shown without a space (client 10:13)

- `RegPlate` writes every registration in capitals with no space (`TY14MAZ`) on the lead page, board, Customers list
  and customer page. UI_UX_SPECIFICATION row added; `e2e/crm.spec.ts` and `e2e/customers.spec.ts` updated.

## 2026-12-18 — Customers list for System Admin and Sales Manager (ADR-128)

- **Added:** `customers.directory` (#51, System Admin and Sales Manager, `V22_31`), `EP-CUST-008/009` (total 253),
  `ROUTE-33` `/crm/customers`, `FR-CDIR-001…004`, `US-CDIR-001`, `TST-CDIR-001`. **Amended:** `EP-CUST-002` enquiries
  add `assignedUserName` and `outcome`; SECURITY_DESIGN §4.3 counts; END_TO_END_FLOW 1.28.
  Journal: `2026-12-18-customers-list.md`.

## 2026-12-18 — Internal chat and group messaging (ADR-125…127)

- **Added:** module `chat`; `V22_30` (five tables, triggers that refuse UPDATE and DELETE on messages, history and archives; `chat.use` for every role, `chat.create_group` for System Admin, Sales Manager and Controller, `chat.monitor` for System Admin; catalog 47 → 50); `EP-CHAT-001…014` and `020…025` (count 250); errors `CHAT_NOT_A_MEMBER`, `CHAT_PERSON_UNAVAILABLE`, `CHAT_LAST_MANAGER`; eight `CHAT_*` audit actions; nightly archive index (02:20 London).
- **Screens:** `/chat` (All, Private, Groups, Unread; new conversation; new group; date separators; Read / Read by N; go to a day; group info and management; leave) and `/admin/chat-monitor` (read-only, audited: conversations by type, person, group and day; keyword search; daily archive). Chat in the sidebar with an unread badge, and a notice when a message arrives elsewhere. Updates by polling (4 s open conversation, 15 s list and badge).
- **Message box (client 10:10):** the `ADR-100` editor in compact form (bold, italic, underline, lists, link), Enter to send, Shift+Enter for a new line, a character count near the limit and a Send button with an icon; messages render the formatting; previews drop the marks. Checked: vitest 34/34, Playwright `chat.spec` (now types a bold message) and `chat-monitor.spec` 1/1 each, axe clean.
- **Docs:** M-CHAT (new), FR-CHAT-001…013, US-CHAT-001…006, TST-CHAT-001…006, ROUTE-31/32, ERD §6d, API §2.7g, SECURITY_DESIGN catalog, grants and audit row.
- **Checks:** backend full suite with `--rerun-tasks`: test 117/117, integrationTest 153/153, securityTest 102/102; spotlessCheck clean. Frontend tsc and eslint clean, vitest 33/33. Playwright `chat.spec` 1/1 and `chat-monitor.spec` 1/1, axe clean. doc-lint clean.

## 2026-12-21 — Leads by date, and won, lost and today links (client 10:16)

- **Added:** `EP-LBC-025` `GET /crm/leads/lost` (API total +1, `EP-LBC` 25), with `LostLeadsTest` (2 tests: newest first and scoped to the salesperson; another dealership sees none and finance is refused).
- **Screens:** beside "N unassigned" on the Leads list and board, links **N won**, **N lost** and **N received today**, each opening the list filtered to them. The list gains a **Status** filter (open and won, open, won, lost). The **Received** filter, now shared by the list and the board, gains **On a date**; the board gains it for the first time. Browser test `e2e/lead-dates.spec.ts` 1/1 passed with axe clean.
- **Docs:** API_SPECIFICATION, UI_UX_SPECIFICATION.

## 2026-12-21 — Board card show and hide (client 09:58, on trial)

- Each board card has a small toggle at its top right that shows or hides everything below the name and tags; **New Lead** cards start collapsed. The choice lasts for the page view only. The client will decide after trying it.
- `crm.spec` opens the card before checking it, uses the sidebar link to My day, and hides older reminders left by other runs before looking for its own; 1/1 passed. `assignment-notice.spec` 1/1 passed.

## 2026-12-18 — Board cards and the assignment notice (client 09:19)

- Client 16:27: board card laid out after the client's example: customer initials beside the name, plate, source and site (a pin on the site; the plate and source icons removed at 16:34), IDD and finance markers on their own row, time in stage and follow-up between dividers, the salesperson, then the arrows with a soft red **Mark lost**. Cosmetic only; the example's star and menu were not added (no such features).
- Client 15:18: a **lead overview bar** under the header (stage and days in it; Communication, Documents, Finance, Follow-ups with overdue, Sources and History, each opening its section or the history); Customer profile shows phone, email and address with icons and copy buttons; **Actions** compact, one row per action with an icon (labels kept for screen readers). The message list takes keyboard focus so it can be scrolled (axe `scrollable-region-focusable`).
- Client 14:56: the lead **History** opens in a dialog from a history icon on the Customer profile card (no longer a card of its own); Follow-ups, Sources on this lead and Other enquiries stack under Communication, beside Customer documents and finance. `crm.spec` updated; 1/1 passed.
- Client 14:07: on the lead page the **Enquiry** card moved into the header, beside the customer name, and is titled **Customer profile** (14:12); **Communication** took its place beside Customer documents and finance; History is full width below.
- Client 11:02: **Customers**, **Lead assignment**, **Teams** and **Staff leave** moved under the Administration heading in the sidebar (same permissions; the heading shows for anyone who sees one of them).
- Client 10:59: the **Activities** sidebar item is hidden for everyone (not a needed feature). The page at `/crm/activities` and its route stay; follow-ups are still worked on My day and the lead.
- Board cards: plate, source and short site ("Rai") on one row in smaller type; ← and → arrows at the bottom replace the Move to list (no back arrow on New Lead, none on Won); a card lifts on hover; unassigned leads are flagged for those who assign, and New Lead cards for a salesperson.
- `EP-LBC-024` `GET /crm/assigned-to-me`: leads someone else handed to the caller. A notice on every page tells the salesperson within about 15 seconds, with the count in the tab title. In-app only; no email or push.
- Checks: `AssignedToMeTest` 2/2; vitest 30/30; tsc and eslint clean on the changed files; Playwright `crm.spec` 1/1 and `assignment-notice.spec` 1/1, axe clean.

## 2026-12-17 — Lead page and Email intake layout (client 15:54)

- Lead page: the Enquiry card and the Customer documents and finance card sit side by side, one column each (single column below 1280px).
- Email intake: the State filter sits beside the Lead emails / Finance emails tabs instead of on its own row.
- Checked: tsc, eslint, vitest 30/30, Playwright `crm.spec.ts` 1/1.
- Board restyle: search, Source, Assigned to and Sort above the columns (in the URL); cards show the registration plate, site, next follow-up (overdue marked in words) and assignee initials. EP-LBC-001 cards gained `vehicleRegistration`, `siteName`, `nextFollowUpAt` (additive, no migration). Checked: `LeadScreensTest` 6/6, `ActivityTest`, `CrmDealershipIsolationTest`, `LeadConversationTest` passing; Playwright `crm.spec.ts` + `sales-exec.spec.ts` 2/2; axe clean on the board.
- Activities page (`/crm/activities`): follow-ups by day with When, Status, Type and Person filters. Inbox (`/crm/inbox`, new `EP-LBC-023`): conversations newest first with the lead's Communication panel beside them; WhatsApp and SMS shown as recorded, not delivered. Reports: **Why leads were lost** and **Sold and lost by source** (`EP-CRPT-001` gained `lostReasons` and `bySource`). Checked: CRM integration tests 80/80 (new `InboxTest` 2/2, `SalesReportTest` 7/7); vitest 30/30; Playwright `crm`, `sales-exec`, `meeting-review` 3/3; axe clean on Activities, Inbox and Sales performance.

## 2026-12-17 — Customer documents Phases 3 and 4 (ADR-123, ADR-124)

**Added:** `V22_28` (`documents.view_customer_files`, `documents.verify`; catalog 45 → 47), `V22_29` (document
requests, items, types, customer files, upload links), `FileStorage` on the local volume (magic bytes, EXIF stripped),
the daily expiry job, `EP-DOC-028…030` (count 230) and `EP-DOC-017`, `023…026`, `EP-FILE-005` built, four audit
actions, the lead's *Issue a document* and *Ask the customer for documents*, the profile's document centre tabs, the
public `/u/:token` upload page, `e2e/documents-uploads.spec.ts`, demo guide `DOCUMENTS-PHASE-3-4-GUIDE`. **Amended:**
API_SPECIFICATION, ERD §6c, SECURITY_DESIGN §4.2/§4.3/§7.2, UI_UX, M-CUSTOMER-DOCUMENTS §11, §12, §12.2,
END_TO_END_FLOW 1.27. Journal: `2026-12-17-customer-documents-phase3-4.md`.

## 2026-12-17 — IDD acknowledged or signed, as its template says (ADR-123)

**Added:** `V22_27` (signature strokes), `EP-DOC-022` built, audit `DOCUMENT_SIGNED`, the signing form on `/d/:token`,
`e2e/documents-sign.spec.ts`. **Amended:** API_SPECIFICATION, ERD §6c, SECURITY_DESIGN §7.2, M-CUSTOMER-DOCUMENTS
(`SIG-R-3`, §12, §12.1), END_TO_END_FLOW 1.26, Phase 2 guide. Journal: `2026-12-17-customer-documents-phase2.md`.

## 2026-12-17 — IDD consent and the finance gate built (Phase 2, ADR-120, ADR-122)

**Added:** `V22_26` (issued documents, customer links, deliveries, append-only acknowledgements, finance tracker and
history), `EP-DOC-013…016, 018…021` built and `EP-DOC-027` added (count 226), `IDD_NOT_ACKNOWLEDGED`, seven audit
actions, the lead's *Customer documents and finance* card, the public `/d/:token` page, the profile's *Documents and
consent*, `crm.api.LeadDocumentsPort`, demo guide `DOCUMENTS-PHASE-2-IDD-GUIDE`, `OD-CDOC-9`. **Amended:**
M-CUSTOMER-DOCUMENTS (§12, §12.1), ERD §6c, SECURITY_DESIGN §7.2, UI_UX, END_TO_END_FLOW 1.26; `ADR-123`/`ADR-124`
accepted by the client. Journal: `2026-12-17-customer-documents-phase2.md`.

## 2026-12-17 — Document templates built (Phase 1, ADR-121)

**Added:** `V22_25` (`document_templates`, immutable `document_template_versions`), `EP-DOC-001…005` built, audit
`DOCUMENT_TEMPLATE_CREATED/CHANGED`, Settings → Document templates, demo guide `DOCUMENTS-PHASE-1-TEMPLATES-GUIDE`.
**Amended:** ERD §6c (as built), SECURITY_DESIGN §7.2, UI_UX, M-CUSTOMER-DOCUMENTS §12. Journal:
`2026-12-17-customer-documents-phase1.md`.

## 2026-12-17 — Customer documents, IDD consent, templates and uploads specified (ADR-120…124)

**Added:** `M-CUSTOMER-DOCUMENTS`, `ADR-120…124` (123 and 124 proposed), `FR-DOC-010…019`, `US-DOC-006…012`,
`TST-DOC-006…012`, `EP-DOC-013…026` (count 225), ERD §6c, END_TO_END_FLOW stage 27 (1.25). **Amended:** M-DOCUMENTS
(pointer, `OD-DOC-2`), M-BOOKING (`OD-BOOK-8` answered). No code, no migration. Journal: `2026-12-17-customer-documents-plan.md`.

## 2026-12-17 — Management meeting: 48-hour review, assignment history, customer origin, sidebar, dashboard (ADR-116…119)

**Added:** `ADR-116…119`, `MD-15`, `EP-LBC-021/022`, `EP-CUST-007` (count 211), `V22_22…24`, audit `LEAD_REVIEWED`, the
collapsible icon sidebar, the dashboard, `meeting-review.spec.ts`. **Amended:** `MD-07` approved, `Q-079` partly answered,
ERD, SECURITY_DESIGN, UI_UX, END_TO_END_FLOW 1.24. Client 11:42: an icon beside each lead stage on the board and the dashboard (`features/crm/stageIcons.ts`). Journal: `2026-12-17-meeting-requirements-dashboard.md`.

## 2026-12-17 — Sales executives: Mark lost on the lead page, fill in missing customer details (ADR-115)

**Added:** `ADR-115`, `EP-LBC-020` (count 208). **Amended:** `EP-CUST-003/004` (`customers.manage` fills blanks only),
SECURITY_DESIGN `customers.manage` description, UI_UX lead page row, END_TO_END_FLOW 1.23, M-LEAD-LIFECYCLE `LEAD-R-31/32`
(and `LEAD-R-21` note). No migration, no grant change. Also: the postcode lookup is now the form's one Postcode field
(client report of two fields; recorded in `2026-12-17-crm-fixes.md`).
Journal: `2026-12-17-sales-exec-lead-page.md`.

## 2026-12-17 — End of day: afternoon CRM changes, checks, push

**Amended:** `EP-LBC-003` (customer extras fill blanks), `EP-LBC-007` (`sources`), `EP-MAIL-001` (`received=today`);
UI_UX rows for dates and today. **Updated:** HANDOFF (end-of-day position and open items). Journal:
`2026-12-17-end-of-day.md`.

## 2026-12-17 — Handover stage, Mark lost on the board, Finance emails, postcode lookup (ADR-112/113/114)

**Added:** `ADR-112`, `ADR-113`, `ADR-114`, `EP-ADDR-001` (count 207), `ADDRESS_LOOKUP_UNAVAILABLE`, `V22_19` (Duplicate lost
reason), `V22_20` (Handover stage), `V22_21` (`is_finance`), END_TO_END_FLOW stage 26 (1.22). **Amended:** `EP-MAIL-001`
(`category`), M-CRM-CONFIG §3.0. **Data:** 10 duplicate email leads closed as Lost, Duplicate. Journal: `2026-12-17-crm-fixes.md`.

## 2026-12-16 — Existing customers no longer make duplicate email leads (ADR-111)

**Changed:** automatic email intake holds an enquiry from an existing customer for review (Duplicate) instead of making
a new lead; `LEAD-R-11` and `INT-R-28` amended for email. **Added:** `existingCustomers` on the email detail.

## 2026-12-16 — Sales teams, team chart and staff leave (ADR-110)

**Added:** `ADR-110`, `EP-TEAM-001…005`, `EP-LEAVE-001…006` (count 206), `V22_17`, `V22_18`, six audit actions, Teams and
Staff leave pages, On leave on My profile, Won leads by team chart, `teams-leave.spec.ts`. **Closed:** `OD-014`.

## 2026-12-16 — Email review: better reading, Cazoo and Carwow sources, Delete, Add as lead (ADR-109)

**Added:** `ADR-109`, `EP-MAIL-007/008` (count 195), `V22_16`, `EMAIL_ITEM_DISMISSED`, labelled-field reader, "Lead emails"
menu item, `intake.spec.ts`. **Updated:** API_SPECIFICATION, UI_UX_SPECIFICATION, SECURITY_DESIGN, ERD, M-INTEGRATION,
journal.

## 2026-12-16 — Customer changes in the history

**Added:** `EP-CUST-006` (count 193), `AuditPort.recentFor`; customer changes in the lead History and a Changes card on the
customer page. **Updated:** API_SPECIFICATION, UI_UX_SPECIFICATION, journal.

## 2026-12-16 — Editable source weight; shared drop-down style

**Added:** `EP-LBC-019` (source weight, `ADR-053`; count 192); Weight column on the Lead sources table. **Updated:**
API_SPECIFICATION, UI_UX_SPECIFICATION, journal; every drop-down uses the theme style; sold and lost chart tints.

## 2026-12-16 — Sales performance and analytics

**Added:** `ADR-108`, `FR-CRM-075`, `US-CRM-051`, `TST-CRM-051`, `OD-013`, `OD-014`; `EP-CRPT-001…005` (count 191);
`/crm/reports`; `docs/demos/M2-SALES-PERFORMANCE-GUIDE.md`. **Updated:** API_SPECIFICATION, UI_UX_SPECIFICATION,
TRACEABILITY_MATRIX, CLARIFICATION_REGISTER (`Q-075`), M-METRICS, END_TO_END_FLOW 1.21, HANDOFF, journal.

## 2026-12-16 — Follow-ups, My day, quiet lead sources (M2 phases 3 and 4)

**Added:** `ADR-106`, `ADR-107`; migration `V22_15`; `EP-ACT-001…005` built, `EP-LBC-016…018` (count 186); audit
`ACTIVITY_SCHEDULED/UPDATED/COMPLETED/CANCELLED`; `docs/demos/M2-PHASE-3-4-GUIDE.md`. **Updated:** API_SPECIFICATION,
ERD, SECURITY_DESIGN, UI_UX_SPECIFICATION, HANDOFF, journal.

## 2026-12-16 — Customer editing, several phones and emails, default Leads view (client, 09:25)

**Added:** `ADR-104`, `ADR-105`; migrations `V22_12`–`V22_14`; permission `customers.edit_details` (catalogue 45) for
System Admin, Sales Manager, Sales Controller, Receptionist; `EP-CUST-003…005`, `EP-LBC-014/015` (count 183); audit
`CUSTOMER_UPDATED`; `docs/demos/M2-CLIENT-CHANGES-GUIDE.md`. **Updated:** API_SPECIFICATION, ERD, SECURITY_DESIGN,
UI_UX_SPECIFICATION, journal `2026-12-16-m2-start`.

## 2026-12-16 — Automatic lead assignment (M2 phase 2)

**Added:** `ADR-103`; migration `V22_11` (`crm_assignment_settings`, `lead_routing_turns`); `EP-LBC-011…013` (count 178); audit `LEAD_AUTO_ASSIGNED`; `LeadRoutingService` (weighted round-robin every 10 minutes); *Lead assignment* page; `LeadRoutingTest` (6); guide `M2-PHASE-2-GUIDE.md`. Backend 251/251.

## 2026-12-16 — Milestone M1 demo gate

**Added:** `docs/demos/M1-DEMO.md`, `scripts/verify-m1.mjs` (13/13 passed). M1 is Demonstrated except live Microsoft 365 reading.

## 2026-12-15 — Microsoft 365 lead mailbox read automatically (client, 15:46)

**Added:** `ADR-102`; `EP-MAIL-005/006` (count 175); audit `EMAIL_MAILBOX_CHECKED`; `integration/internal/mailbox` (`GraphMailbox`, `MailboxReader`, `MailboxStatusService`, `M365Settings`, `MailboxSource`); `platform.api.tenancy.CurrentDealership`; *Microsoft 365 mailbox* card with Check now; `docs/engineering/M365_MAILBOX_SETUP.md`; `M365_*` settings in `application.yml`, compose and `.env.example`; tests `GraphMailboxTest` (5), `MailboxReaderTest` (5). **Changed:** one message is one lead across both connectors; the upload card is *Upload emails by hand*. **Fixed:** `OD-INT-2` was reused for the SMS question; it is `OD-INT-7`. **Updated:** `M-INTEGRATION` §4a/§8, `ERD` §6b.5, `SECURITY_DESIGN` §7.2, `UI_UX`, docs index, handoff, journal.

## 2026-12-15 — Controller renamed Sales Controller (client, 15:34)

**Added:** `ADR-101`; `V22_10` (role code `SALES_CONTROLLER`, name Sales Controller, same row, grants and holders). **Updated:** `SECURITY_DESIGN` §4.3 and §14.1, `PRODUCT_REQUIREMENTS` FR-UAM-001, `USER_STORIES`, `MANAGEMENT_DECISIONS` MD-04, tests naming the role, handoff, journal.

## 2026-12-15 — Email editor, buttons and row spacing (client, 15:20)

**Added:** `ADR-100`; formatted email (toolbar editor, server-built HTML, `EmailMarkup` + tests, `lib/rich-text.ts` + tests); `--space-row` token. **Fixed:** send buttons stacked full width; no gap between stacked cards; tall drop-downs in the Actions card. **Updated:** `API_SPECIFICATION` EP-LBC-010, `UI_UX` §11.1, journal, handoff.

## 2026-12-15 — Corrections after the client's phase 5 test

**Added:** `ADR-099`, `OD-INT-7` (first written `OD-INT-2` in error); `V22_9` (`leads.board_hidden_at/by`); `EP-LBC-008…010`, `EP-AUTH-015` (`API_SPECIFICATION`, count 173); audit `LEAD_MESSAGE_SENT`, `LEAD_BOARD_VISIBILITY_CHANGED` (`SECURITY_DESIGN` §7.2); My profile `/account`; Communication panel; list filters; `docs/demos/M1-PHASE-5-CORRECTIONS-GUIDE.md`. **Fixed:** won leads vanished from the board. **Updated:** `ERD`, `UI_UX` §11.1, `M-CRM` §8.1 as built, `HANDOFF` (position and module map), `END_TO_END_FLOW` 1.20, journal.

## 2026-12-15 — M1 phase 5: CRM screens

**Added:** `EP-LBC-007` lead options; assignee names on board, lead and history; `ADR-098` (`openapi-typescript`, `@axe-core/playwright`); generated client `frontend/src/generated/openapi.ts`; lead board `/crm/leads/board`; lead actions and history; customer page tidy-up; `e2e/crm.spec.ts` with axe; `docs/demos/M1-PHASE-5-GUIDE.md`. **Fixed:** §2.7d IDs renamed `EP-LEAD` → `EP-LBC` (clashed with §2.7b), endpoint count 169; grey text below WCAG AA. **Updated:** `API_SPECIFICATION`, `UI_UX_SPECIFICATION` §11.1, `END_TO_END_FLOW` 1.19, `HANDOFF`, journal.

## 2026-12-15 — QR code for authenticator set-up

**Added:** `ADR-097`; `qrcode-generator` 2.0.4; `QrCode` component and test; QR tokens. Local admin unlocked and authenticator cleared (database only).

## 2026-12-15 — Fixes from the user's phase 1–4 test

**Changed:** forwarded lead emails read from the original inside; `EP-MAIL-003` detail and `EP-MAIL-004` retry (`API_SPECIFICATION` §2.7e, count 162); Email intake Details panel; link buttons and role checkboxes styled properly; sign-in title "Cargem"; phase 4 guide updated; journal. QR code held for approval of a new dependency.

## 2026-12-15 — M1 phase 4: lead emails into CRM

**Added:** `V22_8` (`integration_connectors`, `integration_ingestion`, `lead_source_touches.ingestion_id`); `EP-MAIL-001/002` in `API_SPECIFICATION` §2.7e; `integration` module (MIME reader, nine sender formats, ingestion service, staff controller); `crm.api.LeadCapturePort` and `EmailLeadCapture`; Email intake page `/settings/integrations/email`; anonymised fixtures `backend/src/test/resources/lead-emails/`; `docs/demos/M1-PHASE-4-GUIDE.md`. **Changed:** UK phone numbers stored and matched as E.164 (`INT-R-45`); ERD §6b.5 as-built; `UI_UX_SPECIFICATION` §11.1; `M-INTEGRATION` §4 as-built note and the duplicate `INT-R-33…42` defect recorded; `END_TO_END_FLOW` 1.18; `HANDOFF`; journal.

## 2026-12-15 — M1 phase 3: CRM lead model

**Added:** `V22_5` (lead without a customer; intake name; `customer_match`), `V22_6` (`lead_source_touches`, append-only, back-filled), `V22_7` (`v_lead_source_summary`); one capture service for staff and partner leads; customer 360 enquiries and sources; Leads, New enquiry, Lead and Customer pages; `docs/demos/M1-PHASE-3-GUIDE.md`. **Docs:** API_SPECIFICATION §2.7d and EP-CUST-002; ERD; UI_UX §11.1; MD-14 implemented; END_TO_END_FLOW 1.17. **Tests:** 184/184 backend, frontend clean.

## 2026-12-15 — M1 phase 2: access controls

**Added:** `V22_3` (`platform.roles.manage`), `V22_4` (`PENDING` membership), platform permissions in the session, Delete role and Activate access controls, `docs/demos/M1-PHASE-2-GUIDE.md`. **Fixed:** `D-017`. **Changed:** role edit/delete need `platform.roles.manage`; role create refused for everyone; new users wait for activation (`MD-11`, `MD-12`).

## 2026-12-15 — Merged to main; M1 phase 1

**Merged:** `main` = `500af29` on both remotes. **Added:** CI workflow; `.dockerignore`; Invite user screen; account set-up screens (password change, authenticator enrolment); `docs/demos/M1-PHASE-1-GUIDE.md`. **Fixed:** backend Docker build context.

## 2026-12-15 — Initial administrators confirmed; role-editing permission

**Changed:** `MD-13` accounts `ashikur`, `rabbani`; `MD-12` amended with `platform.roles.manage` (designed, not seeded); bootstrap example renamed.

## 2026-12-15 — Decisions MD-11 to MD-14

**Added:** `MD-11` pending membership on invitation; `MD-12` role definitions protected for everyone; `MD-13` initial administrators; `MD-14` lead data model with safeguards (`LEAD-R-29`, `LEAD-R-30`, `INT-R-48`).

## 2026-12-15 — Pre-merge verification report

**Added:** `PRE_MERGE_VERIFICATION_2026-12-15.md` (merge decision, compliance, fixes, readiness, milestone M1, questions F1–F5).

## 2026-12-15 — Lead sources per customer, contact-less leads, multi-vehicle view

**Added (design):** `INT-R-44…47`, `LEAD-R-26…28`, ERD `lead_source_touches`. `LEAD-R-26` amends `LEAD-R-9` (a lead may have no customer until a phone or email is known).

## 2026-12-15 — Lead email formats; WhatsApp Cloud API

**Added:** `docs/legacy/reference/LEAD_EMAIL_FORMATS_2026-12-15.md` (six sources, formats only, no personal data). **Answered:** `Q-050` (Cloud API); `Q-065` partly (AA missing).

## 2026-12-15 — Day start: backup, eligibility placeholder

**Done:** local database backed up (it was empty, never migrated). **Recorded:** interim "eligible for leads" flag, true for everyone, until HR exists (`MD-06`, `Q-081`); `M-INTEGRATION` mailbox provider and proposed auth. **Added:** journal `2026-12-15-day-start`.

## 2026-12-14 (fifteenth) — end-of-day handoff

**Changed:** `HANDOFF` §0.00 "Start here on 2026-12-15": where work stopped, what was answered, the ordered list of what is left, and what is blocked. Branch pushed to both remotes.

## 2026-12-14 (fourteenth) — Q-080 and Q-081 answered

**Answered:** `Q-080` (one deal per lead) and `Q-081` (eligibility: sales role, working today, not on holiday, open-lead cap default 15; exact weights; existing on/off switch). **Changed:** `CLARIFICATION_REGISTER`, `MD-06` (depends on HR rota and holidays, not yet built), `CRM_MODULE_PLAN_2026-12-11`, readiness report.

## 2026-12-14 (thirteenth) — Q-073 and Q-077 answered

**Answered:** `Q-073` (lead → deal at zero balance; deals separate; leads linked to vehicles) and `Q-077` (weight orders, equal weights round-robin, 10-minute re-check when nobody is eligible). **Added:** follow-ups `Q-080`, `Q-081`. **Changed:** `CLARIFICATION_REGISTER`, `MD-06`, `CRM_MODULE_PLAN_2026-12-11`, readiness report.

## 2026-12-14 (twelfth) — D-015 fix, V22_2 yard retirement, platform bootstrap

**Fixed:** `D-015` — a refused sign-in now commits its failure count, attempt row and audit row, so the lockout engages. **Added:** `V22_2__retire_placeholder_yard_areas.sql` (`TQ-5a`: retire); `PlatformBootstrapService`, `PlatformBootstrapInitialiser`, `BOOTSTRAP_PLATFORM_ADMINS`, audit action `PLATFORM_PERMISSION_ASSIGNED` (`TQ-20`); `PlatformBootstrapTest`, `AuthenticationTest.refusalsAreRecordedAndLock`; `READINESS_BEFORE_DEVELOPMENT_2026-12-14.md`. **Changed:** `DEFECT_REGISTER`, `SECURITY_DESIGN` §3.2 and §7.2, `ERD`, `TENANCY_DESIGN_REVIEW`, `MANAGEMENT_DECISIONS`, `CICD_STRATEGY`, `.env.example`, `docker/compose.yml`. Pushed to both remotes.

## 2026-12-14 (eleventh) — V22 dealership contract and V22_1 yard areas

**Added:** migrations `V22__dealership_contract.sql`, `V22_1__yard_areas.sql`; `ADR-096`; `D-015`, `D-016` (fixed), `D-017`; `CrmDealershipIsolationTest`, `IdentityDealershipIsolationTest`, `TenancyContractSchemaTest`, `TenancyContractUpgradeTest`. **Changed:** `MD-09` (V22 approved 15:08, `TQ-5` answered); review §0.7, `TQ-5a`; ERD §3.5, §4.3, §6.0, §7.4, §13 — and §6.0b repaired (the V21 edit had duplicated the first 700 lines); `MULTI_TENANCY` as-built notes; `SECURITY_DESIGN` §3.2, §4.1; `TESTING_STRATEGY` isolation note; `CICD_STRATEGY`, `.env.example`, `docker/compose.yml` (`BOOTSTRAP_ADMIN_DEALERSHIP`).

## 2026-12-14 (tenth) — V21 dealership columns and V21_1 activity log

**Added:** migrations `V21__dealership_columns.sql`, `V21_1__user_activity_log.sql`; `TenancyColumnsTest`, `TenancyColumnsUpgradeTest`; `MD-10`, `ADR-095`. **Changed:** ERD §6.0/§6.0b, §6a/§6b renamed to `dealership_id`; `MD-08`/`MD-09` (usernames, V20 accepted); V20 tests adjusted to the V21 schema.

## 2026-12-14 (ninth) — V20 tenancy foundation

**Added:** migration `V20__tenancy_foundation.sql`; `TenancyFoundationSchemaTest`, `TenancyFoundationUpgradeTest`; `MD-09`. **Changed:** review rev 7 (three mandatory corrections); ERD §6.0; `ADR-094` accepted; `D-011` resolved.

## 2026-12-14 (eighth) — design review revision 6

**Changed:** `TQ-22` approved (`platform.support_access.use`, `platform.audit.view`); `TQ-20` answered (first platform administrators) in the review and `MD-08`. No code changed.

## 2026-12-14 (seventh) — platform authority (`MD-08`), design review revision 5

**Added:** `MD-08` (approved) in `MANAGEMENT_DECISIONS`; `ADR-094` (proposed) in `DECISIONS`; review §11 — separate platform permission catalogue and assignments, permission review, RLS `PLATFORM` mode, API, tests; questions `TQ-20…TQ-26`. No code changed.

## 2026-12-14 (sixth) — tenancy design review, revision 4 (proposal)

**Changed:** `TENANCY_DESIGN_REVIEW_2026-12-14.md` — `TQ-1R` resolved by the user: one dealership per user. One live membership per user, no `is_default`, no member dealership switch; `TQ-18` closed. No code changed.

## 2026-12-14 (fifth) — tenancy design review, revision 3 (proposal)

**Changed:** `TENANCY_DESIGN_REVIEW_2026-12-14.md` §0.3, §8, §9 — answers on sites as vehicle position (lat/long/radius), lead backfill to Rainham, site codes, all-sites access for current users; contradiction `TQ-1R` recorded; new `TQ-19`. No code changed.

## 2026-12-14 (fourth) — tenancy design review, revision 2 (proposal)

**Why:** the user answered `TQ-1`, `TQ-2`, `TQ-12` and part of `TQ-4`, and asked for the concrete design before V20.

**Changed:** `engineering/TENANCY_DESIGN_REVIEW_2026-12-14.md` revision 2 — proposed ERD, membership/site-access/
dealership-role models, DDL with constraints, revised RLS function, cross-dealership handling, backfill
implications, question ledger (4 answered, 10 open, 5 new). **No migration, entity or security code changed.**

## 2026-12-14 (third) — tenancy design review (proposal)

**Why:** the user asked for a full architecture and database scope review before V20.

**Added:** `engineering/TENANCY_DESIGN_REVIEW_2026-12-14.md` — architecture, 40-table classification, membership
and site-access model, configuration tables, ERD changes, V20–V23 dependency plan, backfill, RLS policy, tenant
context, cross-dealership grants, risks, tests, and `TQ-1…TQ-13`. Twelve RLS checks executed in a scratch
database. **No migration, entity or security code changed.**

## 2026-12-14 (second) — Controller and Receptionist roles seeded

**Why:** `MD-02`/`MD-03` approved both roles; neither existed in the database.

**Added:** `ADR-093`; `SECURITY_DESIGN` §4.3 rows `CONTROLLER` (10) and `RECEPTIONIST` (3) and a §14 note;
migration `V19_1__seed_controller_receptionist.sql` (version 19.1, so tenancy keeps `V20–V23`); five
`PermissionMatrixTest` cases. The proposed codes `users.manage_salespeople` and `crm.book_appointment` are **not**
created.

**Fixed:** `D-013` — `POST /crm/leads` for a new customer returned 500 since `V19` (`country` NOT NULL).
**Opened:** `D-014` — lead assignment audited as `ROLE_ASSIGNED`.

**Executed:** `V19_1` applied by Flyway; unit 71/71; security 31/31; `gradlew build` successful; doc-lint passes.

## 2026-12-14 — Phase 0 baseline verified with Docker

**Why:** no migration after `V18` had ever been applied, and the Testcontainers suites had never run.

**Result (executed):** Flyway `V1–V19` apply to a clean PostgreSQL 16; unit 71/71; security 26/26;
`integrationTest` has no tests (`D-011`); frontend build, 13/13 tests and lint clean; doc-lint passes.

**Defects found and fixed:** the application context could not start against PostgreSQL — `D-007` CHAR columns
mapped as VARCHAR (`V18`/`V19`), `D-008` no `IdentityPort` implementation, `D-009` stale JPQL attribute; `D-010`
security fixtures predated username login and TOTP. **Open:** `D-011`, `D-012` (Testcontainers vs Docker 29).

**Files:** `DEFECT_REGISTER.md`, `HANDOFF.md` §0.0, `SESSION_JOURNAL.md`,
`journal/2026-12-14-baseline-verification.md`; backend code and test fixtures listed in the journal.

## 2026-12-11 (fourth) — management decisions reconciled

**Why:** written management answers (`BD-01…BD-07` in the brief) had to become authoritative, traceable
decisions without colliding with the existing `BD-001…BD-010`.

**Added:** `MANAGEMENT_DECISIONS.md` — `MD-01…MD-07` with status, brief reference, impacted modules, requirements,
stories, ADRs, acceptance criteria and open questions.

- `MD-01` tenancy: dealership = **tenant**; multiple sites per dealership; customers shared across sites and
  isolated across tenants; cross-dealership access only by explicit system-administrator grant. **No
  `tenant_id` exists today**; the staged plan `V20–V23` is in the ERD.
- `MD-02` **Controller**: all teams, customers outside the team, assign/reassign, team membership/profile only,
  no user creation, no role change, no cash. Supersedes `Q-072`.
- `MD-03` **Receptionist**: walk-in customers and viewing scheduling; no leads. `Q-071` answered.
- `MD-04` Sales Assistant Manager = `CONTROLLER`; no separate role.
- `MD-05` customers shared within a dealership; **lead ownership separate**; assignment audit.
- `MD-06` manual **and** automatic assignment; admin-controlled mode; algorithm open (`Q-077`).
- `MD-07` 48-hour review **open** (`Q-079`); not built.

**Documentation:** `SECURITY_DESIGN` §14 role matrices and separation rules; ERD §6.0 tenancy; `FR-TEN-001/002`,
`FR-UAM-001/002`, `FR-CRM-071…074`; stories `US-TEN-001/002`, `US-UAM-001/002`, `US-CRM-047…050`; tests and
trace rows; `issues/BACKLOG_2026-12-11.md` (issue-ready, **not** filed — no `gh` access).

**Register:** `Q-071` and `Q-072` answered; `Q-079` added. Totals 28 answered · 43 open · 2 blocked · 6 deferred
= 79.

No code, migration, role or permission seeded. `doc-lint` result recorded after the change.

## 2026-12-11 (third) — customer profile fields

**Why:** the client asked for a full customer profile at creation: identity, driving licence, company, address,
contacts, source and VRM.

**Built:**

- `V19__customer_profile.sql` — adds `type`, `title`, `middle_name`, `date_of_birth`, `place_of_birth`,
  `gender`, `driving_licence_number`, the three licence dates/number, `company_name`,
  `company_registration_number`, `vat_number`, `address_line1/2`, `postcode`, `county`, `city`, `country`,
  `mobile`, `telephone`, `acquisition_source_id`; backfills `mobile` from the legacy `phone`.
- `customer_vehicle_interests` — a VRM is **not** a customer column; one customer may be interested in several
  vehicles, and the vehicle record belongs to inventory.
- `CustomerProfileService` + `CustomerController`: `POST /api/v1/crm/customers`,
  `GET /api/v1/crm/customers/{publicId}`, guarded by the real `customers.manage` / `customers.view` codes.
- Duplicate email or mobile returns `409 DUPLICATE_CUSTOMER`; the profile is unique (`Q-034`).
- Source is a FK to the existing `lead_sources` catalogue, not free text.
- `CustomerProfileRulesTest` covers type, country, VRM, email and phone normalisation.

**Schema alignment:** where the ERD already specified a column (`type`, `address_line1/2`, `postcode`, `country`,
`driving_licence_number`), the migration uses the ERD name rather than a second vocabulary.

**Verification:** `gradlew test` **BUILD SUCCESSFUL**; Spotless applied. **`V19` has not been applied to
PostgreSQL** — Docker is unavailable — so the migration is compiled, not proven.

## 2026-12-11 (second) — client decision answers: refunds, deals, statuses

**Answers recorded in their owning documents.**

- **Refunds:** `BD-004` only the **£99** view/reservation fee is refundable; `BD-001` multiple deposits on one
  vehicle are allowed and the mode may differ; `BD-003` one car sells to **one customer**; `BD-008` refunds are
  submitted automatically, with a manager/admin **Refund** button when several reservations exist.
- **Payment:** `OD-PAY-1` the tax point is the **date of final payment**.
- **Metrics:** `OD-MET-2` a wash is the procedure a car undergoes when bought, sold or before handover.
- **Lifecycle:** `OD-NEWIN-1` **answered 2026-12-11 — keep the stages as described**: New-In, Due-In, In Stock,
  Reserved, Purchase, Sold, Handover. They remain operational labels over the 17-value enum; `Purchase`, `Sold`
  and `Handover` are a display split of values the enum already holds. No status or transition changes;
  `Q-078` is closed. `Archived` is retained as a system label outside the seven.
- **Migration:** `OD-MIG-1` not needed now.

**Provider questions.** `Q-026` answered: a **deal** is a completed lead that resulted in a purchase, stored
separately and carrying its lead count. `Q-028` refined: the message body comes from the API **or the email
body**, scraped into the initial conversation. `Q-031` all advert metrics, `Q-032` all customer history.
`Q-030` still blocked on the endpoint. `Q-035/036/037` deferred — telephony and recordings are not needed now.

**A supersession, recorded not hidden.** `Q-029` previously said telephone leads expose both the tracking number
and caller details. On 2026-12-11 the client corrected it: **only the telephone number** is exposed.
`M-LEAD-ACQUISITION` `ACQ-R-6` and the register both state the supersession and the withdrawn answer.

**Register:** 26 answered · 44 open · 2 blocked · 6 deferred = 78.

No code, migration, role or permission changed.

## 2026-12-11 — CRM module plan: audit, gaps and proposed extension

**Why:** the client supplied a full CRM brief — roles, acquisition, identity, communications, distribution,
dashboards, deal conversion, multi-lead vehicles, vehicle reporting and invoices. The task was reconciliation,
not a rebuild.

**Delivered:** `CRM_MODULE_PLAN_2026-12-11.md` with D1–D12 —

- **D1** audit of 23 CRM features against their owning requirement, with measured implementation status.
- **D2** gap analysis using the seven asked-for classifications.
- **D3/D4** eight new requirements `FR-CRM-061…070` and ten stories `US-CRM-037…046`, **allocated** with
  Given/When/Then criteria, tests and traceability rows.
- **D5** RBAC matrix for Administrator, Sales Manager, Controller, Salesperson and Receptionist, including the
  boundary between **performance visibility** and **customer-data access**.
- **D6** ten Mermaid process diagrams; **D7** data-model impact; **D8** integration status; **D9** reporting
  metric definitions; **D10** decisions; **D11** dependencies; **D12** readiness.

**Defect found:** `FR-CRM-056` cites `crm.view_lead_all` and `FR-CRM-057` cites `crm.customer.manage`, but the
catalogue has only `crm.view_lead`, `crm.move_lead`, `crm.assign_lead`, `crm.manage_activity`, `crm.configure`.
Two requirements name permissions that do not exist.

**What is already covered, deliberately unchanged:** pipeline and stages, Lost as an outcome with a mandatory
reason, reservation queue, invoice gate, lost-lead retention, email sender, templates, SLA. The brief's
requirements were mapped to these rather than duplicated.

**New questions:** `Q-071…Q-077` (Receptionist grants, Controller cross-team scope, deal conversion, viewing
interval, counting definition, name fallback, weighted round-robin). `Q-037/038/039` keep their IDs and status.
Register now 22 answered · 45 open · 6 blocked · 4 deferred = 77.

**No application code, migration, role or permission changed.** HANDOFF §0.2b records the proposal and keeps
`WP-1` (CRM board and lead screen) as the next task.

## 2026-12-10 (seventh) — third-party lead intake API: first slice built

**Decisions closed.** `Q-070` — **API keys**. `Q-069` — **do nothing**: a duplicate enquiry (same customer, same
vehicle, open lead) inserts no lead, no customer and no message; a different vehicle is a new lead.

**Built (backend):**

- `V18__lead_intake_api.sql` — `api_clients`, `api_client_keys`, `lead_intake`, additive `leads.vehicle_vrm`
  and `leads.sandbox`. Additive only.
- `ApiKeyService` — SHA-256 hashes at rest, issue-once plaintext, scopes, revocation by lookup, `last_used_at`.
- `ApiKeyAuthenticationFilter` + `IntegrationApiSecurityConfig` — a separate stateless chain for
  `/api/v1/integration/**`, no session cookie, CSRF disabled for that chain only (`ADR-092`).
- `LeadIntakeService` — idempotency on `externalRef` and `Idempotency-Key`, duplicate suppression, customer
  match on email then phone, lead creation, initial message, audit with the API client as the actor.
- `LeadIntakeController` — `POST /leads` (201, or 200 on replay/duplicate), `GET /leads/{externalRef}`,
  `GET /health`.
- `LeadIntakeRulesTest` — hashing vector, scope parsing, VRM/email/phone normalisation.

**Deliberately not built:** admin key issuance (no endpoint or screen), sandbox reset, rate-limit enforcement,
and the PostgreSQL integration suite. The API is disabled until a client is provisioned; no live key should be
issued yet.

**Verification:** `gradlew test` — **BUILD SUCCESSFUL**; `gradlew spotlessApply` applied. The Testcontainers
integration suite was **not** run because Docker was unavailable, so the migration has not yet been probed
against PostgreSQL.

## 2026-12-10 (sixth) — mailbox answered; third-party lead API specified

**Answers recorded.** `Q-063`/`Q-064`: Microsoft 365, read through **Graph**, **fetch-only** — `sales@cargem.co.uk`
fetches leads and never sends; replies come from the assigned salesperson (`ADR-085`). `Q-006`: **Sales
Controller is a role equivalent to Sales Manager** with a subset of its permissions. `Q-012`: the first report
is a **filterable table with PDF export**; `Q-015`/`Q-016` follow. `Q-065`: email formats are **deferred to
parser development**, so the connector is buildable and the parsers are not.

**New scope — `M-LEAD-INTAKE-API` (`ADR-092`).** Partners may push leads over
`POST /api/v1/integration/leads`: hashed API keys with scopes, rotation and revocation; idempotency on
`externalRef` plus `Idempotency-Key`; customer matching on verified phone/email; initial message stored; a
sandbox selected by the `cgk_test_` prefix with data excluded from the board, reports and outbound delivery;
rate and payload limits; `application/problem+json` errors. The full contract, field rules, data-model impact
and test list are in the module document.

**One deliberate departure, recorded not hidden.** The API path runs on a separate stateless security chain
that accepts no session cookie and disables CSRF **for that chain only**. `AGENTS.md` §6.7 says CSRF stays
enabled with no exclusions; the ADR records why this does not weaken the browser surface and needs sign-off.

**New:** `FR-INT-029…033`, `US-INT-014…016`, `TST-INT-014…016`, trace rows, `EP-INT-001…004`.
**Register:** 20 answered · 40 open · 6 blocked · 4 deferred = 70; `Q-069` (duplicate semantics) and `Q-070`
(auth model) are the two new decisions.

**Not built.** No code, migration or endpoint changed. The build slice is `V18` (`api_clients`,
`api_client_keys`, `lead_intake`, additive `leads.sandbox`), the API-key filter, the intake service and its
tests; it starts once `Q-070` and the CSRF departure are signed off.

## 2026-12-10 (fifth) — end-to-end flow caught up

**Why:** `END_TO_END_FLOW.md` was still at **v1.14 (2026-12-07)** while four commits on 2026-12-10 changed lead
intake, the invoice tab and the lost-lead loop. `AGENTS.md` §8.1 requires the flow to be updated in the same
session as the change; it was not, and the client caught it.

**Changed — v1.15:**

- §1 diagram: lead intake now reads *email to `sales@cargem.co.uk` (six sources), Auto Trader API + email,
  phone, walk-in*.
- §2 stages: **19a** amended to record **source separately from channel**; **19a-i** email intake; **19a-ii**
  Auto Trader API + email yielding one lead; **19b** a returning lost customer is a **new** lead; **25a**
  after-sales. Nothing renumbered.
- A note distinguishing the lead's **provisional invoice tab** (`ADR-090`) from stage **24c**, the only
  statutory invoice (`ADR-077`).
- §5 coverage: lead acquisition and CRM engagement marked specified-not-built; the workflow review marked
  **proposal, not approved**.
- §6: WIP recorded as an open decision (`Q-045`), with its effect on stages 13–14 stated.
- §8: change-log row and version bump.

**Lesson recorded:** the flow document is part of the definition of done, not a summary written afterwards.
A decision recorded in an `ADR` and a module, but absent from the flow, is half-recorded.

## 2026-12-10 (fourth) — email-first lead acquisition

**Why:** the client confirmed the channel position. Only **Auto Trader** provides an API. **CarGurus, AA,
Carwow, Cazoo, eBay Motors Group and ClickDealer** (the Cargem website provider) deliver leads by **email** to
`sales@cargem.co.uk`; Auto Trader also sends an email copy. Email is therefore the primary acquisition channel,
not a fallback — and the six parsers need real messages, not API documentation.

**Decision:** `ADR-091`. Source and channel are recorded separately; parsing is per source and fixture-proven;
an unrecognised format becomes `NEEDS_REVIEW` and is never force-parsed; Auto Trader's API and email copies
yield **one** lead; provider websites are not scraped; the connector sits behind a mailbox abstraction so the
provider is configuration.

**Corrected a real contradiction:** `M-INTEGRATION` §2.1 listed CarGurus, AA Cars and Cazoo as **API** sources
and the website as a form POST. That table now records the seven sources and their actual channels.

**Changed:** `M-INTEGRATION` §2.1 and §4 (new `INT-R-33…37`, seven-source evidence table, nine-item mailbox
checklist); `M-LEAD-ACQUISITION` retitled, `ACQ-R-24…26`, capability sheet split into API and email columns, and
three stale `INT-R-` references fixed; `FR-INT-026…028` added at `MS-R4`; `WORKFLOW_REVIEW_2026-12-10.md` amended
rather than rewritten.

**Register:** `Q-063…Q-068` added. `Q-065` — one real message per source — is what unblocks the parsers;
`Q-063`/`Q-064` connect the mailbox; `Q-066` settles the Auto Trader duplicate rule. Totals now 16 answered ·
1 partial · 44 open · 6 blocked · 1 deferred = 68.

**Build order:** the email connector moves into the CRM slice (`MS-R4`); the remaining API adapters stay
`MS-R6`. Milestone identifiers unchanged (`ADR-061`).

## 2026-12-10 (third) — full workflow review

**Why:** the client described the whole dealership operation — acquisition and OCR, transport and New In,
workshop and WIP, reservations, reporting and AI — not just CRM. The brief asked for a reconciliation and a
dependency-aware plan without changing the CRM priority.

**Input gap, recorded first.** The meeting transcript was **not available**. The analysis is against the
requirement enumeration in the brief, and `R-15` records that any detail beyond it is unanalysed. This is the
report's most important limitation, not a footnote.

**Delivered:** `WORKFLOW_REVIEW_2026-12-10.md` — ten deliverables: executive summary, a 56-row reconciliation
matrix using the brief's seven classifications, a 20-stage end-to-end process, a 16-module impact assessment,
the CRM A/B/C scope split, a data/architecture assessment, 18 new questions, a 17-package roadmap, a 15-risk
register and a handoff proposal.

**The finding that matters:** WIP needs *committed* spend, but `vehicle_costs` records only *incurred* cost and
landed cost is the sum of live rows (`ERD` §5.4, `VAT-8`). Writing committed money into that ledger would
inflate landed cost and every margin. The proposal is a read-only `v_workshop_wip` — a decision, not a
workaround (`Q-045`).

**Register:** `Q-045…Q-062` added (18 questions, four blocking: `Q-045` WIP, `Q-046` HPI settlement, `Q-055`
temperature, `Q-059` business customers). Totals now 16 answered · 1 partial · 38 open · 6 blocked · 1 deferred
= 62. The report used provisional labels; the deferrable set was renumbered sequentially on entry, with the
mapping recorded in D7.

**Unchanged, deliberately:** no requirement, `ADR`, milestone, module boundary, schema or source file. `MS-R4`
is still CRM and `MS-R2` still inventory; CRM remains the current slice under `ADR-087`.

**Files:** `docs/engineering/WORKFLOW_REVIEW_2026-12-10.md` (new),
`docs/engineering/CLARIFICATION_REGISTER.md`, `docs/engineering/HANDOFF.md` (§0.2a), this file, the journal.

## 2026-12-10 (second) — CRM acquisition and engagement requirements

**Why:** the client meeting of 2026-12-10 covered external lead acquisition (Auto Trader, CarGurus), customer
identity across channels, lead ownership, follow-up, lost-lead retention and stock matching, buying signals,
caller identification, call recordings and advert performance.

**The distinction that shaped the work.** The client demonstrated provider **web interfaces**. That proves the
providers hold the data, not that an API exposes it. Every provider field is therefore recorded as *desired*,
not *available* (`ACQ-R-1`), and no connector is enabled until its capability sheet is complete.

**Specified.** New `M-LEAD-ACQUISITION` (23 rules: fields, deal-vs-lead, message body with an availability
state, channels, buying signals, advert metrics, attribution, a per-provider checklist) and `M-CRM-ENGAGEMENT`
(57 rules: multi-contact identity and duplicate review, ownership, follow-up nudges, lost-lead retention and
stock matching, caller lookup, recording references, unified timeline). A consolidated
`CRM_GAP_ANALYSIS_2026-12-10` maps every client requirement to an existing requirement, classifies it and
sequencing the data-model impact.

**Requirements added:** `FR-CRM-052…060`, `US-CRM-028…036`, 27 acceptance criteria, `TST-CRM-028…036`, 9 trace
rows. **Decisions:** `ADR-088` (provider intelligence stays provider data, never blended with CARGEM's score)
and `ADR-089` (lost leads retained and matched, never auto-contacted).

**Handoff rewritten in place:** §0.1 records the new CRM status, §0.2 the repository, build order and next
session, §1 corrects "no code is being written", §2 lists the new modules with **measured** rule counts, §8
carries `Q-026…043` and what each blocks.

**Baseline discrepancy reported, not forced:** the supplied historical figures (60 ADRs / 252 requirements /
136 stories) predate nine walkthroughs. Measured today: 89 ADRs / 427 requirements / 233 stories / 689
criteria / 324 tests / 206 parity rows. No id or count was edited to reconcile them.

**Validation:** `node scripts/doc-lint.mjs` passes; `verify-vat-examples.mjs` 14/14. Documentation only — no
source changed.

**Answers applied after the meeting:** message body **confirmed retrievable by API** (`Q-028`); telephone leads
return both tracking number and caller details (`Q-029`); customer profiles are **unique**, matched on phone or
email (`Q-034`); re-engagement is a **new lead** over the same history, replacing the "reactivate the lost lead"
wording in `ENG-R-32` and `ADR-089` (`Q-040`); match overrides are manager and admin (`Q-041`); a leaver's leads
are transferred from settings (`Q-042`); nudges escalate to sales manager, controller and admin (`Q-043`); the
provisional invoice locks once its mandatory fields are complete (`Q-044`); and the Auto Trader deal-vs-lead
question waits for the provider's reply (`Q-026`, deferred). Register now **16 answered · 1 partial · 20 open ·
6 blocked · 1 deferred**.

## 2026-12-10 — CRM specification completed; CRM core built

**Scope fixed by the client:** *"focus on only Admin panel … and the fully functional CRM"*. Full inventory is
deferred (`ADR-087`) — a build order, not a relabel.

**Four decisions taken:** teams are schema-only for now (`ADR-086`); email is **send-only from the
salesperson's address with replies logged manually** (`ADR-085`), which removed the inbound-mailbox blocker;
a failed stage automation **never blocks the stage move** (`ADR-083`); **Lost is a terminal outcome, not a
column** (`ADR-082`).

**Documentation.** New `M-CRM-AUTOMATION.md` — stage-entry triggers, SMS/email templates with a **closed
placeholder whitelist**, failure and retry, and the stage-ageing clock. Updated `M-CRM-CONFIG` (five working
stages, SLAs, notification toggle, stage visibility), `M-CRM-ACTIVITIES` (`AGE-R-1…10`), `M-LEAD-LIFECYCLE`
(`LEAD-R-20…25`, Lost as an outcome), `M-CRM` (lead detail page `CRM-R-101…110`, and the stale "permissions
(draft)" list corrected). Added `ADR-082…087`, `Q-019…Q-023`, `SR-C-12…18`.

**Built.** Two migrations (V16, V17) creating customers, lead sources, lost reasons, pipeline stages, leads,
lead↔vehicle links, stage history, assignments, teams (reserved), activity types, activity templates, stage
automations, activities, messages, and a per-user `sender_email`. Seeded 10 weighted sources, 7 lost reasons,
5 stages with SLAs, 4 activity types, 2 templates, 1 automation.

`com.cargem.crm` now has the domain, repositories, a pure `StageAgeing` calculator, `LeadService` and
`CrmController` with board, detail, create, move-stage, mark-lost and assign. **Scope comes from capability,
not role name**: `crm.assign_lead` sees the board, everyone else sees their own, and out-of-scope leads return
404 so existence is not disclosed.

**Deliberately deferred and recorded:** no `tenant_id` (the tenancy migration has not landed; adding it to two
tables would half-introduce RLS), no UI, no automation dispatcher, no inbound email, no weighted round-robin.

**Verified.** `./gradlew test` 88 passing (7 new for ageing); `./gradlew build` clean. All 17 migrations
applied on a throwaway PostgreSQL 16 and probed: stage count 5, `LOST` rows 0, won+lost rejected, lost without
reason rejected, email template without subject rejected, malformed sender email rejected, duplicate stage
automation rejected.

## 2026-12-09 (later) — Six clarification answers applied

Six of the blocking questions were answered: `Report` is a **reporting capability, not a status**
(`ADR-080`); a **sales team is a role**, with no `teams` table (`ADR-078`); the **platform issues the customer
invoice** under hard conditions and generates a **gate-pass barcode** on issue (`ADR-077`, supersedes `NG1`); a
**quotation is a Deal Builder document**, not a stage (`ADR-079`, stage renamed `BOOKING_VIEWING`); the
**reservation hold is two-stage** — £99 for two days, £401 plus a signed order form for the deposit
(`ADR-081`); and **a vehicle may hold a reservation queue** (`FR-LIFE-004` corrected).

**What changed:** `WORKFLOWS` §2.2 (six labels, Report removed), `END_TO_END_FLOW` §4, `M-CRM-CONFIG` §3.0,
`PRODUCT_REQUIREMENTS` (`FR-LIFE-004/005`, `NG1`/`NG5` superseded), `DECISIONS` (`ADR-077…081`),
`CLARIFICATION_REGISTER` (six answered, `Q-017`/`Q-018` added), `REQUIREMENTS_RECONCILIATION` (class 6 now
zero; new `SR-E-10`, `SR-G-11…15`), `PRODUCTION_READINESS_ASSESSMENT`, `DOCUMENTATION_DEFECTS` (`DD-03`,
`DD-15` closed).

**Two gaps the answers exposed, recorded not invented:** `invoice.create` is absent from the 44-code catalog;
and there is **no Sales Controller role** among the nine, which `Q-006` must add. The gate-pass barcode is a
new capability with no model — `Q-017`.

**Validation:** `node scripts/doc-lint.mjs` — all checks passed.

## 2026-12-09 — Stakeholder reconciliation, documentation alignment and readiness

**Why:** the client supplied handwritten meeting notes covering user management, inventory, CRM,
communication, accounting, integration, reporting and retention, and asked for them reconciled against the
existing specification and the actual code before any implementation.

**The gap is the finding.** Measured, not estimated: **3 of 20** backend modules, **30 of 156** endpoints,
**20 of ~66** tables, **8 of 32** routes, **21 of 316** documented tests automated, **no CI workflows**, and
no OpenAPI client despite the API document claiming one. Identity/RBAC/TOTP is genuinely built and tested;
inventory is schema only; CRM, deals, documents, reports and integrations have no code at all.

**Four decisions taken.**

| Question | Decision |
|---|---|
| Role count | 9 modelled now, map the 23 legacy sets, stay runtime-editable; more roles arrive as screenshots (`Q-006`) |
| Vehicle statuses | The seven labels are a **display layer over the 17-value lifecycle**; nothing removed (`WORKFLOWS` §2.2) |
| CRM stages | Provisional six: `NEW_LEAD`, `QUALIFIED`, `BOOKING_QUOTE`, `RESERVED_DEPOSIT`, `WON`, `LOST` (`M-CRM-CONFIG` §3.0) |
| Retention | **Four years from the sale date** (`ADR-076`, `SECURITY_DESIGN` §11.1) |

**New documents.** Stakeholder requirements with `SR-` ids; a 13-column reconciliation matrix classifying
every item 1–7; a clarification register of `Q-001…Q-016`; a register of 27 documentation defects; and a
production readiness assessment whose verdict is **not production-ready**.

**Deliberately not done.** No `FR-`/`US-`/`AC-`/`TST-` was invented — an unreconciled stakeholder sentence
is not a requirement yet. No business rule was changed; three cross-document conflicts became questions
(`Q-003` invoicing, `Q-011` reservation multiplicity, `Q-004` `BD-004` status). No role, status, permission
or milestone was added or renumbered.

**A tension found in the retention decision.** Four years for vehicle history against a six-year general
audit period means vehicle audit rows would be deleted two years early. The policy now states four years is
a *minimum for vehicle history, not a maximum for audit*, and no purge may shorten an audit row until the
accountant answers `Q-010`.

**Corrected factually.** `WORKFLOWS` said "16 values" over a 17-row table; its ERD cross-reference pointed at
the wrong section; `END_TO_END_FLOW` §4 omitted `DEPOSIT`. Three documentation defects closed, 24 remain open
— including **DD-18**, where the PRD's "gross profit" formula is gross margin, which `VAT-8` forbids.

**Files:** new — `STAKEHOLDER_REQUIREMENTS_2026-12-09`, `REQUIREMENTS_RECONCILIATION_2026-12-09`,
`CLARIFICATION_REGISTER`, `DOCUMENTATION_DEFECTS`, `PRODUCTION_READINESS_ASSESSMENT`, journal entry.
Changed — `WORKFLOWS`, `END_TO_END_FLOW`, `M-CRM-CONFIG`, `SECURITY_DESIGN`, `DECISIONS` (`ADR-076`),
`README`, `SESSION_JOURNAL`, `CHANGELOG`.

**Validation:** `node scripts/doc-lint.mjs` — all checks passed. Documentation only; no source, schema or
migration touched.

## 2026-12-08 — D-006 approved: administrator-assisted recovery and TOTP

**Why:** the client approved `D-006` and specified the model — no email address required at any point, normal
authentication is company username + password + TOTP, and every recovery action is administrator-assisted and
audited. `ADR-075` records it, supersedes `ADR-027` ("No MFA in MVP") and closes `OD-001`.

### The decision interacted with itself

Every conventional recovery path — invitation, reset link, forgot-password — is email-based. Removing the email
dependency while **adding** a second factor means a user with no address is stranded the first time they forget a
password or drop a phone. So every recovery path gained an administrator-assisted form. That is what was built.

### What exists now

| Concern | Implementation |
|---|---|
| Second factor | `Totp` — RFC 6238 over RFC 4226 HMAC-SHA1, 6 digits, 30 s, ±1 step, replay-protected. **No new dependency** |
| Decision | `LoginPolicy` — pure, exhaustively tested; the service gathers facts, the policy decides |
| Confinement | `RestrictionPolicy` + `RestrictedSessionFilter` — allow-list, **fails closed** on an unknown restriction |
| Recovery | `AccountRecoveryService` — temporary credential, factor reset, enrol, confirm |
| Schema | `V15` — `totp_secret`, `totp_enrolled_at`, `totp_required`, `totp_last_step`, `password_expires_at` |
| API | `EP-AUTH-011…014`; login gains `totpCode`; responses gain `restriction` |
| Audit | `TOTP_ENROLLED`, `TOTP_RESET`, `TOTP_REQUIREMENT_CHANGED`, `TEMPORARY_PASSWORD_ISSUED` — no secret recorded |

**The temporary credential is returned exactly once**, in the issuing response. No endpoint returns it again, it
is never emailed, never logged, never audited. `UserAccountRecoveryTest` asserts it expires at the exact deadline,
is single-use, forces a change, replaces rather than duplicates on re-issue, and clears a lockout.

**Uniform failure is preserved.** A missing or wrong code returns the same `INVALID_CREDENTIALS` as a wrong
password; a distinct "TOTP required" response would confirm a valid password to an attacker.

### Hand-written TOTP, on purpose

RFC 6238 is sixty lines with published vectors, and `AGENTS.md` §2 forbids a new dependency without a record. The
test runs the RFC 4226 vectors for counters 0–9, so the HMAC, dynamic truncation and modulus are proven rather
than assumed.

### Three defects closed

**`D-002` ESLint.** The script had always existed; ESLint never had. Installed a real toolchain and fixed three
genuine findings rather than suppressing them: `formatDate` moved from `UsersPage` to `src/lib/format.ts` as
`AGENTS.md` §7 requires (which also removed a Fast Refresh violation), `autoFocus` removed from the login field,
and Node globals scoped for tooling scripts. `npm run lint` → **0 errors, 0 warnings**.

**`D-004` Checkstyle.** Investigated three ways: no plugin in `build.gradle.kts`, no config file, no task — the
documented command could never have worked. Corrected `AGENTS.md` and recorded that Spotless is the only style
gate. **Adding a Checkstyle ruleset is a separate quality-gate decision and is not claimed as done.**

**`D-006`.** Closed by decision, with the residual limitation stated below.

### What I could not do, stated plainly

> "Record the resolution and test evidence in GitHub. Do not silently close either defect."

There is **no `gh` CLI and no API token** in this environment, so no issue can be filed from here. Rather than
skip it or claim it, each issue body is written verbatim in `docs/engineering/issues/` and the register says
explicitly that **no issue is claimed to exist**. Filing needs a token; the content is complete.

### Residual limitation — do not overlook

The TOTP secret is stored **unencrypted at rest** (`SECURITY_DESIGN` AR-08, `RISK-TOTP-1`). Database or backup
access yields the second factor. Encryption depends on key management (`OD-009`) and is **required before
production**.

### Verification

`./gradlew build` successful · `./gradlew test` **55/55** · `npm run lint` 0/0 · `npm run build` clean ·
`npm test` 13/13 · `doc-lint` passes with 418 FRs, 224 stories, 662 acceptance criteria, 315 tests, 156
endpoints, 38 diagrams.

**Migrations verified on a throwaway `postgres:16-alpine`, not reviewed.** All 15 apply on a fresh database; the
five columns have the right nullability; `totp_required` defaults true; a user with no email and no factor
inserts; `totp_enrolled_at` without a secret is **rejected** by constraint; secret-without-enrolment and both-set
are both accepted; `password_expires_at` round-trips. Container removed afterwards.

### Open

1. `RISK-TOTP-1` / AR-08 — encrypt the secret at rest before production.
2. ROUTE-01a / ROUTE-01b are **specified, not built**. The restriction is enforced server-side today, so a
   restricted user currently meets a 403 rather than the screen that fixes it. This is the next UI task.
3. Integration tests for the new endpoints; role create/delete refusals (`D-005`).

## 2026-12-08 — Username is the sign-in identity; all 44 permissions seeded

**Why:** two client decisions. **B** — "add a username column, allow either; email becomes optional contact
data". **A** — "all 44 now; permissions exist before features".

### Username identity (`ADR-073`)

`V13` adds `username CITEXT NOT NULL UNIQUE` with a format check, backfills it from the email local part, and
makes `email` nullable. The **username is now the principal name**, so the session, revocation key and audit
actor all follow it. Login takes `{identifier, password}`; `login_attempts.email_attempted` became
`identifier_attempted`.

**The constraint that removes a bug.** Forbidding `@` in a username makes the username and email namespaces
**disjoint**, so resolution is username-first with no ambiguity and no precedence rule. A constraint, not a
guard.

**A bug in my own backfill.** The first version sanitised before lowercasing, turning `J.Smith` into `.mith`.
Corrected to lowercase first, then strip, then trim punctuation, then de-duplicate. Verified on seeded rows:
`john.smith`, `john.smith2` (collision), `j.smith`, `user`, `user2`.

**A gap, stated plainly.** An account with no address cannot receive an invitation or reset link. Those
endpoints now return `EMAIL_REQUIRED` (422) rather than mailing nowhere, and `forgot-password` still returns
202 — but self-service recovery does not exist for such an account until TOTP. Filed as `D-006`; it needs a
decision.

### 44 permissions (`ADR-074`)

`V14` seeds the 13 codes `SECURITY_DESIGN §4.2` specified but `V5` never did, and grants them exactly as §4.3
lists: `SYSTEM_ADMIN` 31→44, `SALES_MANAGER` 14→24, `SALES_EXECUTIVE` 6→11, `FINANCE_OFFICER` 10→13. `DIRECTOR`
deliberately unchanged at 29 — it does not take the CRM or documents codes, and that is a business decision
recorded so nobody changes it by accident.

`V5` is applied and was **not** edited. Its "31 codes" comment and its guard are historical; `V14` carries its
own guard so a future divergence fails the migration.

**The Java half is the half that matters.** `Permissions` gained 13 constants and `PermissionsCatalogTest` now
asserts 44. Without it a permission could exist in the database and be unreachable in code, denying everyone
silently with no error anywhere.

### The backend was broken at `HEAD` (`D-001`)

Running the build found `RoleAdminController.delete` calling a service method that never existed. `EP-ROLE-005`
is specified, so the fix was to implement it — 404 / `SYSTEM_ROLE_IMMUTABLE` / `ROLE_IN_USE` / delete + audit —
not to remove the endpoint. **Any earlier claim that the backend was green was wrong.**

### Verified against real PostgreSQL, not reviewed

A throwaway `postgres:16-alpine` ran `V1..V14`. Fresh database: all apply, `permissions=44`, every role count
matches §4.3. Constraints reject `has@at`, `ab`, `UPPER`; a NULL email inserts; a duplicate username is
rejected. The **upgrade path** was tested separately — `V1..V12`, seed realistic users, then `V13..V14` — and
the backfill produced 5/5 distinct usernames, 0 nulls. Container removed afterwards.

### Verification

`./gradlew build` successful · `./gradlew test` 17/17 · `npm run build` clean · `npm test` 13/13 ·
`npx tsc -b` clean · `doc-lint` passes with 44 permissions.

### New defect register

`docs/engineering/DEFECT_REGISTER.md` records six defects with resolution strategies, because there is no `gh`
CLI here to file issues and the governance brief requires one per defect. Notably `D-002` (`npm run lint`
cannot run — ESLint declared but never installed) and `D-004` (`checkstyleMain` does not exist despite
`AGENTS.md`).

**Files** — `V13`, `V14`; 20 backend files including `Permissions`, `PermissionsCatalogTest`, `UserAccount`,
`PasswordService`; 7 frontend files; `ADR-073`, `ADR-074`, ERD §3.1/§3.9, API EP-AUTH-001, SECURITY §4.2/§4.3;
`docker/compose.yml` gained `BOOTSTRAP_ADMIN_USERNAME`.

**Next:** TOTP enrolment (the remaining identity blocker) and the ESLint toolchain decision.

## 2026-12-08 — Ocean Teal implemented; the design conflict resolved

**Why:** the client decided — *"If there is anything conflicted take the final decision from Skill.md file"* —
and that `data-palette="ocean"` (Ocean Teal) is the primary palette.

**`ADR-072` records the decision.** Where the design sources conflict, the `crm-dashboard` skill is
authoritative. The four implemented screens now render in Ocean Teal.

| Before | After |
|---|---|
| Accent `#14413B` deep racing green | `#BDEBF0` pastel teal (`#6FD3E0` dark) |
| Inter | **Schibsted Grotesk** + **Funnel Display** |
| Card radius 14px | **18px** |
| Sidebar 248px | **228px** |
| Single theme | **Light + dark**, pre-paint script, no flash |

**The trap a pastel accent sets.** The old accent was dark with white text; Ocean Teal's highlight is a light
pastel, so white text on it measures about **1.3:1** — unreadable. Accent therefore acquired a role split:
`--color-accent` is a **fill**, `--color-on-accent` is text **on** it, and `--color-accent-text` is
accent-coloured text. Six text usages across `app.css` and `admin.css` were corrected. Without this the build
would have been green and the product illegible.

**Four of the skill's own light-mode colours fail WCAG AA** and were darkened minimally, keeping the hue —
danger 3.54 → 4.56, warning 4.04 → 4.62, success 4.39 → 4.63, muted text 3.19 → 4.64. This corrects the skill
rather than rejecting it: the skill itself asks for `--ink` on `--hl` to reach 4.5:1, so it intends to be
accessible and simply had not measured its status foregrounds. Recorded openly in `ADR-072`.

**Fonts are self-hosted, and the CSP is the reason.** `vite.config.ts` sets `font-src 'self' data:`; a Google
Fonts link would have been blocked and silently fallen back to a system font — looking approximately right and
being quietly wrong. Ten `.woff2` files (158 KB) live in `frontend/public/fonts/`, generated by
`frontend/scripts/fetch-fonts.mjs`. The security control stays and the fonts still load; widening the CSP would
have sent every visitor's IP to Google.

**Two pre-existing defects found.** `npm test` was permanently red because Vitest collected the Playwright specs
in `e2e/` — a test command that is always red trains people to ignore it; fixed with include/exclude.
`npm run lint` **cannot run** — the script exists but `eslint` is not installed and there is no config. Not
fixed: that needs a dependency decision, which the brief forbids making silently.

**Tests that guard the design.** `tokens.test.ts` — 13 tests reading the real `tokens.css`: every contrast pair
meets AA in both themes, text on the accent fill meets AA, and every light token also exists in dark. The last
one caught a genuine asymmetry — dark defines its own shadows, which is legitimate — so the assertion is
one-directional and says why.

**Verified in a browser**, not just a build: Playwright confirms Ocean Teal, Schibsted Grotesk loaded, 18px
radius, 228px sidebar, and dark mode with no flash. Light and dark screenshots both correct.
`npm run build` clean; `npm test` 13/13.

**Files** — `tokens.css` rewritten; `app.css`, `admin.css`, `index.html`, `main.tsx`, `vite.config.ts`,
`tsconfig.json` amended; `fonts.css` + 10 woff2 + `tokens.test.ts` + 3 scripts added; `ADR-072`,
`DESIGN_CONFLICTS` (marked RESOLVED), `UI_UX_SPECIFICATION` §1–2 (superseded with resolution),
`UI_UX_COMPLIANCE_CHECKLIST`, `AGENTS.md` §8c.

**`doc-lint` passes** — 414 FRs, 219 stories, 644 acceptance criteria, 309 tests.

**Still open, and neither is a design question:** the 31-vs-44 permission scope (code has 31, docs specify 44)
and the authentication identity model (code is email-only; the brief requires company usernames, and there is
no 2FA).

## 2026-12-08 — Design references installed, and a three-way conflict recorded

**Why:** the client supplied `DESIGN.md` (visual style guide) and `SKILL.md` (a CRM dashboard build playbook),
and asked for both to be adopted for UI/UX.

**Installed** — `DESIGN_REFERENCE.md` in the architecture set, marked mandatory, and the skill at
`.commandcode/skills/crm-dashboard/` with valid frontmatter (`name` matches directory, description present).

**Added** — `DESIGN_CONFLICTS.md` (the reconciliation and the decision required),
`UI_UX_COMPLIANCE_CHECKLIST.md` (51 rules mapped to 14 Phase 1 screens, conflicts marked), and the `.github/`
templates the governance section required: `feature_request.md`, `bug_report.md`, `pull_request_template.md`.

**A three-way conflict, recorded rather than resolved**

| Aspect | Approved & implemented | `DESIGN.md` | `SKILL.md` |
|---|---|---|---|
| Accent | `#14413B` deep racing green | `#3DBFAA` teal | lime `#E4F58A`, four palettes |
| Body font | **Inter** | Inter or similar | **Schibsted Grotesk** — *"avoid Inter"* |
| Card radius | 14px | 10–12px | 18px |
| Animated counters | **forbidden** | — | **required** |
| Confetti | **forbidden** | — | **required** |

Two are direct contradictions, not preferences: the skill says *"avoid the overused AI defaults (Inter…)"*
while `tokens.css` uses Inter; and `UI_UX_SPECIFICATION` §1 forbids animated counters and confetti that the
skill requires.

**`tokens.css` was deliberately not changed.** It would reverse an approved decision across all four
implemented screens, the two new sources disagree with each other on radius and sidebar anyway, and the brief
says to document conflicts rather than silently choose.

**The screen reality check** — **12 of 14 Phase 1 screens do not exist yet** (2FA, connectors, lead inbox,
lead detail, lead board, deal board, vehicle list, vehicle detail, global settings). The token decision is
therefore cheap now and expensive in a month.

**Recommendation** — adopt the skill's *system* (structure, spacing, radius scale, motion recipes, dark mode,
four palettes) while treating accent and typeface as one separate decision; permit confetti and count-ups but
default them off behind a motion preference; and if both styles are kept, name the two dialects explicitly
(core screens calm and dense, CRM boards card-and-drag) rather than letting them drift.

**`AGENTS.md` gains §8c** so a future session cannot miss it: read both design documents before designing
anything, and never pick a side silently.

**`doc-lint` passes** — 414 FRs, 219 stories, 644 acceptance criteria, 309 tests. No application code, token
file, migration or schema changed.

**One question unblocks UI work** — deep racing green or the supplied teal. Nothing else in the design work
waits on it.

## 2026-12-07 — Session close: planning complete enough to build

**Why:** end of day. All work pushed. Tomorrow resumes with new features, skills and design, and the start of
the system.

**Added — `docs/engineering/DEVELOPMENT_READINESS.md`**, the gap analysis requested before development. Its
findings:

| Area | Readiness | Can start? |
|---|---|---|
| **Admin / user access** (`MS-R1`) | **High** | **Yes — no further answers needed** |
| **Inventory** (`MS-R2`) | High, two gaps | Yes, except the profit column |
| **CRM** (`MS-R4`) | Medium-high | Yes, except live provider connections |

**The gaps, with severity**

- **A1** — the 28 named privilege sets are seeded as *names*, not grants. A blocker for real deployment, not
  for building the mechanism; map from the live system rather than inventing 28 grant sets.
- **I1** — `OD-NEWIN-1`, the real vehicle status list and order. Blocks correct reporting, not the record.
- **I2** — `BD-012`, the dealer margin **base**. Note the scope precisely: VAT is fully specified and verified
  (`VAT-8…14`, both worked examples); what is undefined is the separate dealer margin rate on top.
- **C1/C2** — provider APIs and the mailbox provider. Block live connectors only; mock adapters cover the
  framework.
- **C3** — `OD-CFG-1`, the real sales stages. A board seeded from a SaaS product's stages is reorganised on
  day one.
- **C6** — `OD-ASSIGN-1`, whether a "sales team" is a concept Cargem has today.

**Recommendation recorded: build `MS-R1` first.** Inventory and CRM screens both need `@PreAuthorize`, field
gating and the menu; retrofitting authorisation onto built screens is the most expensive mistake available,
and `MS-R1` is the highest-confidence area so it carries the least rework risk.

**Four questions outstanding, none blocking `MS-R1`** — the real vehicle status list, the margin formula
(accountant, best asked with `BD-019` and `OD-PAY-1`), whether sales teams exist today, and the real sales
stages.

**`HANDOFF.md` gains a §0** pointing a fresh session at the readiness document first, with the current
measured position and the four questions inline.

**Measured at close** — 414 requirements · 219 stories · 644 acceptance criteria · 309 tests · 152 endpoints ·
44 permissions · 71 ADRs · 206 parity rows. `doc-lint` passes; `verify-vat-examples.mjs` passes 14/14.

**No code written.** The planning → design → build sequence is being respected. No accounting blocker was
closed and no provider assumed.

## 2026-12-07 — VAT schemes corrected against the client's worked examples

**Why:** the client supplied confirmed worked examples for the Margin and Standard VAT schemes.

**This was not just adding two examples — reading the authoritative document first found three defects that
would have produced wrong money.**

**Defect 1 — margin-scheme "profit" was actually gross margin.** The formula read
`profit = sale_price − landed_cost`, giving £2,000 on the client's example. The confirmed net profit is
**£1,666.67**, because the £333.33 VAT on the margin must be deducted. Every margin sale overstated profit by
its VAT. The live system already reports `Gross Profit` and `Net Profit` as separate figures — the
documentation disagreed with the software it describes.

**Defect 2 — standard-scheme `vat_payable` was output VAT.** The field held
`sale_price_gross − sale_price_net` = £2,333.33. The HMRC liability is output VAT **less reclaimable input
VAT** = £333.33. A field named `vat_payable` holding output VAT would have been copied into a VAT return.

**Defect 3 — the glossary contradicted the model.** `PRODUCT_REQUIREMENTS` defined Margin as *"Never
VAT-adjusted in MVP"*, directly contradicting `VAT-8`.

**Corrected** — the model is restated around **eight separate financial values** so they cannot be conflated,
with both client worked examples and the formula for each scheme. **`VAT-8…14` are new**, each closing a
specific failure: reporting gross margin as profit, applying 20% to the full sale price on margin stock,
labelling output VAT as the liability, assuming purchase VAT is always reclaimable, merging VAT payable with
profit, applying one formula to all stock, and restating a completed sale when the rate changes.

**The reconciliation matters.** Both examples produce £333.33 VAT payable and £1,666.67 net profit on the same
£2,000 margin, and standard-scheme net profit also equals `sale_ex_vat − purchase_ex_vat`. A test asserting one
scheme proves nothing about the other, so `TST-VAT-003` asserts the cross-check.

**A test family that never existed.** The VAT document claimed its figures were *"asserted by unit tests
(`TST-VAT-*`)"* — **but none had ever been written.** `TST-VAT-001…009` now exist and are traced.
`TST-VAT-004` asserts that applying 20% to the £12,000 sale price (giving £2,400) is **refused** — the error a
well-meaning implementer is most likely to make.

**`scripts/verify-vat-examples.mjs` is new** and parses the figures **out of the document's own tables**, so it
fails if prose and arithmetic diverge: **14 passed, 0 failed**, including both `gross ÷ 6` and `gross × 20/120`
giving the identical £333.33 — which is why both expressions in the client's material are correct.

**New open questions, deliberately not closed** — `OD-VAT-3` (are additional costs net or gross, and is their
VAT reclaimable) and `OD-VAT-4` (does part-exchange affect the margin). `OD-VAT-1` and `OD-VAT-2` remain open.
**No accounting blocker was closed**, as instructed. The examples are illustrations of one vehicle bought and
sold, not a complete policy, and the document now says so explicitly.

**Files** — `VAT_AND_MARGIN_MODEL` (rewritten), `PRODUCT_REQUIREMENTS` §7.2 + glossary, `ERD` `sales` snapshots,
`USER_STORIES` `US-VAT-001…004`, `TESTING_STRATEGY` `TST-VAT-001…009`, `TRACEABILITY_MATRIX` 11 rows,
`AGENTS.md` command list.

**`doc-lint` passes** — 414 FRs, 219 stories, 644 acceptance criteria, 309 tests. **Both VAT examples verified
independently: 14 assertions, 0 failures.** No code, no schema, no unrelated documentation changed.

## 2026-12-07 — Four decisions: framework yes, live access no, accounting pending

**Why:** the client answered `OD-INT-1`, `OD-INT-2`, `OD-STAGE-1` and `OD-CONV-1`.

**The four answers**

| ID | Answer | Effect |
|---|---|---|
| `OD-INT-1` | Provider APIs **unconfirmed** — build the generic framework, keep live marketplaces **disabled** | `INT-R-40…43`; per-provider readiness checklists |
| `OD-INT-2` | Mailbox provider **unconfirmed** — do not assume Microsoft 365 | Email connector written against an abstraction |
| `OD-STAGE-1` | Salesperson may add a stage **within an authorised board's scope** | Stage gains a scope: personal, team, company |
| `OD-CONV-1` | **CRM shape approved; accounting treatment not** | `ADR-071` demoted to **provisional** |

**`ADR-071` had to be un-accepted.** I marked it *Accepted* yesterday; the client's instruction is that it must
not be finalised until an accountant answers. It is now **PROVISIONAL**, with what is safe to build separated
from what is blocked. The design constraint that makes this workable: **each vehicle line can carry its own
invoice reference, tax-point date and financial transaction** (`FR-DEAL-005`), so one invoice per deal or one per
vehicle is a *projection over the lines* rather than a schema change. The CRM layer is buildable now; only the
invoicing projection waits.

**The mock connector is what stops the work stalling.** `INT-R-40` makes it a first-class connector type that
appears in the dashboard and runs the same ingestion path. Without it the framework would be unverifiable until
a marketplace grant arrived, and every defect would surface on the first real lead. With it, normalise → match →
route → notify → log is proven now.

**One connector is blocked by nobody** — the Cargem website form. It is listed with four checklist items and no
third party, making it the first genuinely live connector and a real proof of the pipeline.

**Stage scope is one column, not three mechanisms.** `PERSONAL`, `TEAM` and `COMPANY` coexist, distinguished by a
scope value plus an owner or team reference. The capability split matters: a salesperson may **add** a rung but
not **remove** one (`STAGE-R-2` vs `STAGE-R-4`).

**A documentation defect I caused and caught:** replacing §5 of `M-LEAD-LIFECYCLE` left the old rule table in
place, so `STAGE-R-1…7` each appeared twice — 16 rows for 9 rules. The linter does not check module rule-id
uniqueness, so I found it with my own duplicate scan. **Second time this exact pattern has occurred**; it needs a
check, not more care.

**Requirements** — `FR-INT-021…025`, `FR-STAGE-005…007`, `FR-DEAL-005…006`; 5 stories; 9 acceptance criteria;
5 test cases; 10 traceability rows. Business decisions `BD-016…019`.

**Parity** `PAR-283…287`; **206 rows, measured**.

**`doc-lint` passes** — 414 FRs, 215 stories, 629 acceptance criteria, 300 tests, 152 endpoints, 44 permissions.
Module rule ids verified by script: 50 rules, 0 duplicates. No code, no schema.

**What remains blocked, each with a named owner** — `BD-016` provider documentation, credentials and licensing
(four separate conversations) · `BD-017` who hosts `sales@cargem.co.uk` · `BD-019` four accounting questions, best
asked alongside `OD-PAY-1`, which is the same conversation. `OD-STAGE-1` is closed.

## 2026-12-07 — Automated lead acquisition, and two structural conflicts

**Why:** the client asked for leads to arrive automatically from AutoTrader, CarGurus, AA Cars, Cazoo, the
Cargem website and `sales@cargem.co.uk`, be matched to existing customers and inventory vehicles, distributed
down a sales hierarchy, and converted into multi-vehicle deals.

**Discovery first, as instructed.** The `integration` module boundary already existed in
`SYSTEM_ARCHITECTURE` §3, and `CRM-R-8…12` already required one converged, idempotent intake with the raw
payload stored. There were **no integration requirements at all** — so this work is additive around a boundary
that was already designed, and CRM was not restructured.

**Two real schema conflicts, found before writing any rule**
- **`leads.vehicle_id` holds one vehicle;** an enquiry may name several. Replaced by a `lead_vehicles` join.
- **`sales.vehicle_id` holds one vehicle,** guarded by `ux_sales_live_vehicle`; a deal may contain several.
  `ADR-071` moves the guard to a `sale_vehicles` join **in the same migration as the data**, because otherwise
  a window exists in which one car can be sold twice. The deal header deliberately carries **no** `vehicle_id`
  — such a field becomes the column every report joins on, and multi-vehicle deals would report only their
  first car.

**One client instruction overrode an existing rule, and both survive.** `ADR-068` said pre-set configuration is
deactivated, never deleted. The brief requires a manager to delete a stage after migrating its leads.
`ADR-070` permits deletion **only after migration**, and **retires** the stage row rather than erasing it, so
the funnel still resolves historically. A failed migration changes nothing.

**Three new ADRs** — `ADR-069` adapters behind one gateway with provider capability established first ·
`ADR-070` stage retirement · `ADR-071` multi-vehicle deals.

**Two new module specifications** — `M-INTEGRATION` (39 rules: gateway, connectors, credential handling, email
ingestion with a review queue, one ingestion service, failure states) and `M-LEAD-LIFECYCLE` (46 rules:
lead↔vehicle, customer matching, distribution, stage ownership, conversion with explicit vehicle selection,
deal↔vehicle, navigation).

**Judgements recorded** — one enquiry naming two cars is **one** lead, not two (`LEAD-R-5`); a later phone call
never overwrites the acquisition source (`INT-R-31`); an email is never discarded for lacking detail
(`INT-R-20`); the salesperson **selects** the deal's vehicles, never all of them (`CONV-R-3`).

**A repeated defect, now noted plainly** — for the third session running I wrote a **three-segment** capability
name (`crm.lead.view`), which the linter's `module.action` grammar reads as the unknown `crm.lead`. Renamed to
`crm.view_lead`. The grammar is the convention; a name the linter cannot parse is a name it cannot check.

**Requirements** — `FR-INT-001…020`, `FR-LEAD-001…009`, `FR-ASGN-001…005`, `FR-STAGE-001…004`,
`FR-CONV-001…007`, `FR-DEAL-001…004`, `FR-NAV-001…003`; 20 stories; 20 acceptance-criteria sections;
20 test cases; 52 traceability rows. Capabilities 41–44. 17 endpoints, total **152**.

**Flow v1.14.** **Parity** `PAR-270…282`; **201 rows, measured**.

**`doc-lint` passes** — 404 FRs, 210 stories, 618 acceptance criteria, 295 tests, 152 endpoints,
44 permissions. No code, no schema.

**No provider API is described**, because none was supplied and `INT-R-6` forbids assuming. `OD-INT-1` blocks
Phase 2.

## 2026-12-06 — CRM configuration from reference screens

**Why:** the client supplied Pipedrive and monday.com screenshots showing configurable stages, custom fields,
lost reasons, activity types, labels and saved filters, with one governing rule: *"any new thing they want to
add can add, but **cannot delete pre-set**."*

**That rule became `ADR-068`, and it is the right instinct.** Configuration is **additive**: pre-set items are
renamed, reordered and **deactivated, never deleted**. Deleting the `Proposal Made` stage would silently
rewrite last quarter's conversion funnel, because the deals that passed through it lose their definition.
Deactivation gives the same day-to-day result — gone from the picker — while history stays true. Two rules the
reference implies but does not state: a stage **cannot be deactivated while deals sit in it** (they are moved
first, and the refusal names them), and **a field's type cannot change once data exists**.

**The reference's own warning became a rule.** Pipedrive warns that reordering stages may affect historic
statistics. Rather than forbid reordering — managers need it — `CFG-R-18` keeps the **order in force at the time
of each change**, so a historical funnel is read against the configuration that applied then. The warning stays;
the data stops lying.

**Added** — `M-CRM-CONFIG` (53 rules): custom fields with groups and required/important, stage probability and
rotting days, lost reasons with an optional comment and a free-form toggle, activity types with active toggles,
palette-constrained labels, saved `ALL`/`ANY` filters with visibility, and **one filterable record history**
built from `change_log` and activities rather than a second store.

**Deliberately not copied** — telephony and mailbox integration (`CFG-R-49/50`): logging and composing an email
in-app is in scope with no external account; connecting a mailbox needs a provider the client has not chosen.
Also not copied: the vendor's navigation, three-pane layout and arbitrary label colours — the screenshots are
evidence of **capability**, not a template.

**A defect found in my own earlier work** — `crm.activity.reminder.configure` was a **three-segment** capability
name, invisible to the linter's `module.action` grammar. It was a phantom grant: in the prose, unseen by
validation. Folded into `crm.configure` and removed.

**Requirements** — `FR-CFG-001…017`, `US-CFG-001…009`, 24 acceptance criteria, `TST-CFG-001…009`,
17 traceability rows. Capability 40, 11 configuration endpoints (**none of them DELETE**), 5 UI routes.

**Flow v1.13.** **Parity** `PAR-261…269`; **188 rows, measured**.

**`doc-lint` passes** — 352 FRs, 190 stories, 566 criteria, 275 tests, 135 endpoints, 40 permissions. No code,
no schema.

## 2026-12-06 — Six client decisions integrated, and a missing vehicle status

**Why:** the client confirmed the reservation/deposit/sale lifecycle, distance-sale documents, global VAT and
margin settings, document signatures, internal CRM reminders, and drag-and-drop pipelines.

**Discovery first, and it paid** — the brief said not to assume absence. Two findings changed the work:
- **VAT was already a global setting** (`VAT_AND_MARGIN_MODEL` §2.1, `VAT-3`). This decision **confirms** it;
  no second configuration was added.
- **There was no `DEPOSIT` vehicle status.** The captures showed a Deposit pill and `WORKFLOWS` had 16
  statuses without it, so the whole three-stage progression had nowhere to live. Added status **12a** with
  `TR-014a/b/c`, leaving the existing `RESERVED → SOLD` path intact.

**The three-stage money model** — £99 reserved, a further **£401** to a **£500** total, then full payment.
`PAY-R-24` keeps the two payments as **separate transactions**; `PAY-R-25` derives the £500 for display.
`PAY-R-26` puts **refundability on the transaction**, because the £401 is non-refundable while the £99 follows
its own terms — one flag on the reservation would be wrong the moment stage 2 begins.

**The dealer-margin formula was deliberately not built.** The client confirmed 20% globally but not the base.
`FR-SET-006`/`SET-R-9` store and display the rate while it **consumes nothing** until `BD-012` answers: 20% of
a £12,000 cost is £2,400, 20% of a £600 net profit is £120, and both present as "20% margin". Guessing
produces confident, plausible, wrong money.

**Three new module specifications** — `M-DOCUMENTS` (27 rules: template catalogue, versions, triggers,
evidence-backed signatures, one invoice layout with conditional attachments), `M-CRM-ACTIVITIES` (14 rules:
internal reminders with no calendar dependency, two independent boards, drag as a transition command),
`M-SETTINGS` (11 rules, including why the margin rate is inert).

**Three new ADRs** — `ADR-065` documents, `ADR-066` reminders and boards, `ADR-067` global settings.

**What `doc-lint` caught, all real** — an ungranted capability, an unused one, **three-segment capability names
the `module.action` grammar rejects** (renamed to `documents.read_templates` and similar), and an endpoint
count of 100 against 124 actual rows. Each was a defect, not noise.

**Five business decisions recorded** — `BD-011` deposit timing (**the one the brief itself flagged**),
`BD-012` margin formula, `BD-013` what counts as distance selling, `BD-014` per-document signature defaults,
`BD-015` courtesy-car cards deferred with no card management authorised.

**Requirements** — `FR-PAY-014…020`, `FR-DOC-001…009`, `FR-SET-001…006`, `FR-ACT-001…005`,
`FR-PIPE-001…008`; 21 stories; 41 acceptance criteria; 21 test cases; 35 traceability rows.

**Architecture** — 8 capabilities (31 → **39**), 24 endpoints (100 → **124**), 7 new UI routes, ERD §6b.

**Flow v1.12** — stage 20c, the deposit step. **Parity** `PAR-250…260`; **179 rows, measured**.

**`doc-lint` passes** — 335 FRs, 181 stories, 540 criteria, 266 tests. No code, no schema.

## 2026-12-06 — Ten reservation-queue decisions, and 17 duplicate rule ids fixed

**Why:** the client supplied decisions on promotion expiry, the refund policy, rejoining, Stripe scope and
notifications — plus ten operational rules for the queue.

**The business overruled my recommendation, correctly** — I had written that queue order is *"never editable
by hand"* (`CRM-R-35`). The client: *"Need to have the ability to manually changing the reservation que by
the sales manager. Important."* That rule is **withdrawn**. A manager holding `reservation.queue.reorder` may
reorder, with actor, previous order, new order, reason and timestamp; a representative still may not, and a
**queue history entry** makes the change explainable to a displaced customer. The protection survives without
the obstruction.

**Recorded** — fresh **2-day window** on promotion with the original timestamp preserved (`CRM-R-60/61`);
offer expiry promotes the next (`CRM-R-62`); manager deadline extension (`CRM-R-63`); **full** £99 refund
subject to booking terms (`CRM-R-64`); refunds **idempotent and confirmed before marking** (`CRM-R-65`);
rejoin **at the back only** (`CRM-R-66`); refunded bookings retained (`CRM-R-67`); **Stripe for online refunds
only**, never for a non-Stripe payment (`CRM-R-68/69`); SMS for urgency and email for record, with delivery
tracking and internal salesperson alert (`CRM-R-70…72`); vehicle returns to `In Stock` when all decline
(`CRM-R-74`); individual review of outstanding bookings before any refund on sale (`CRM-R-75`).

**A defect found and fixed** — `M-CRM.md` had **17 duplicated rule ids**: every section after §4 restarted at
`CRM-R-27`, so `CRM-R-30` meant two different things in two places. That breaks `AGENTS.md` §10, and I
introduced it. Renumbered to a single verified sequence: **90 rule ids, 0 duplicates**, with no existing id
changing meaning. `doc-lint` does not check module rule-id uniqueness — a genuine gap, noted rather than
silently accepted.

**Four business decisions closed** — `BD-001`, `BD-004` (the programme's longest-standing blocker),
`BD-008`, `BD-010`.

**Requirements** — `FR-CRM-033…051`, `FR-CRM-030` amended, `US-CRM-018…027`, `AC-US-CRM-018…027` plus
`AC-US-CRM-014-05`, `TST-CRM-018…027`, 19 traceability rows. `ADR-064`.

**Flow** — advance stage amended, manager-reorder stage 20a-ii. **Parity** `PAR-240…249`; **168 rows, measured**.

**`doc-lint` passes** — 300 FRs, 161 stories, 493 criteria, 246 tests. No code, no schema.

## 2026-12-06 — PX evaluation, the reservation queue, and lead temperature

**Why:** the client described part-exchange evaluation and, more importantly, how multiple reservations
actually behave.

**The model changed — and the new one is better**
My `PRIMARY`/`SECONDARY` design (`ADR-055`) recorded that customers were waiting but never said what happened
when the holder declined. The client described the real mechanism: a **dated, first-come-first-served queue**
that advances. Position 1 holds the car; on release, position 2 is promoted, the released £99 is refunded via
**Stripe**, and the remaining customers are told a salesperson will call.

`ADR-062` replaces `hold_rank` with `queue_position`; `ADR-055`'s single-holder guarantee survives as
`ux_reservation_queue_head`. A position beats a rank because promotion becomes "recompute positions" — one
ordered update — instead of flipping one row and hoping nothing else held the slot.

**A rule I added that was not asked for** — appointment **dates** may be moved by a salesperson, but queue
**order** may not (`CRM-R-36/37`). The client wants reps to help an eager buyer; without the separation, a rep
could move a preferred customer to the front and the longest-waiting customer would lose their place silently.

**PX is associated *and* independent** (`ADR-063`) — a PX may reference a booking and a stock vehicle, but is
never a child of one, because a walk-in valuation has no booking and the client's own list contains them.

**Specified from the captures** — the evaluation screen (VRM + `+`, three columns, condition graded 1–5,
service history and logbook as separate questions, MOT history with anomaly flags, full DVLA specification);
the **Modification Log** (which is `ADR-040`'s field-level change log, now proven as a screen rather than a new
mechanism); attributed notes; ten SMS templates with dealer-operational ones distinguished; and lead
**temperature** `COLD`/`WARM`/`HOT`, set by a person and **never derived from the AI score**.

**Requirements** — `FR-BOOK-033…040`, `FR-CRM-025…032`, `US-BOOK-015…018`, `US-CRM-014…017`,
24 acceptance criteria, `TST-BOOK-016…019`, `TST-CRM-014…017`.

**Flow v1.11** — queue stage 20a and the advance stage 20a-i. **Parity** `PAR-230…239`; **158 rows, measured**.

**`doc-lint` passes** — 281 FRs, 151 stories, 465 criteria, 236 tests. No code, no schema.

## 2026-12-06 — Booking and diary extended from the live captures

**Why:** the client supplied the booking flow plus five captures of the live Booking Details, Diary and
Part Exchange Query List screens.

**Corrections to my earlier spec — the valuable part**
- **Categories were partly invented.** `N T U`, `Cancelled` and `Wanted` are not in the live picker. The real
  list is five business-purpose groups: **Enquiry** (Lead, Follow Up, Viewing, Delivery, Customer Called,
  Call Customer), **Appointment** (Appointment, Interview), **Recall** (Dropoff, Pickup), **Workshop**
  (Job To Do, Warranty, Extended Warranty, Non Warranty Work, Service, MOT), **Outcome** (Deposit, Sold).
  The picker renders the separators because the grouping *is* the vocabulary (`BOOK-R-11a`).
- **The dropdown scrolls** — the list ends at `Sold`, so more may exist. Not guessed (`OD-BOOK-11`).
- **Arrival was modelled twice.** "Customer on site" was a boolean *and* a location value. Resolved: arrival
  **sets the location**; one fact, one place (`BOOK-R-23`).
- **Half the diary rows have no customer.** Warranty, MOT, Recall and Job-To-Do entries are about the car. A
  model requiring a customer would refuse to record the workshop's own work (`BOOK-R-24`).

**New screen — PX Query List**
A PX query is **not a field on a booking**: it is a long-lived record that **outlives the appointment**, with
its own monthly list and an outcome (`In Stock`, `Sold`, `Deposit`, `Reserved`) derived from the traded-in
vehicle. `BOOK-R-34…40`, `FR-BOOK-028…031`.

**Also confirmed from the captures** — diary `Open`/`Closed` with closed rows retained and greyed; vehicle
stock status as a pill on the row; time optional; `Filter By Username` independent of the preset; and a
preset narrows the set while category grouping survives **inside** it (two-level, one query).

**Refused to guess** — the red row dot (`OD-BOOK-12`), the categories below `Sold` (`OD-BOOK-11`), whether
`Deposit` on the PX list is the car or the deal (`OD-BOOK-14`), and what `Williams/GardX` entries are
(`OD-BOOK-15`).

**Requirements** — `FR-BOOK-020…032`, `US-BOOK-008…014`, 14 acceptance criteria, `TST-BOOK-009…015`.

**Flow v1.10** — PX query list as stage 22a. **Parity** `PAR-222…229`; **148 rows, measured**.

**`doc-lint` passes** — 265 FRs, 143 stories, 442 criteria, 228 tests. No code, no schema.

## 2026-12-06 — Skills installed, and the design standard set

**Why:** 27 skills were pinned in `skills-lock.json` but none were installed, and `.commandcode/` was
gitignored — so a fresh clone got the lock and no skills.

**Installed** all 27 into `.commandcode/skills/`, each fetched from the immutable commit SHA in the lock.
All 27 validate: frontmatter present, name matches the directory, description present. Includes the four that
matter for UI work — `frontend-ui-engineering`, `accessibility-engineering`, `api-and-interface-design`,
`browser-testing-with-devtools`.

**Integrity limitation, stated rather than glossed** — the lock's `computedHash` could not be reproduced from
the repository contents (tested the file alone, LF/CRLF normalisation, trimmed variants, path-plus-content
concatenations, directory walks and manifest-of-hashes schemes). It most likely hashes a GitHub tarball. The
install therefore pins the **commit**, which cannot change, and the limitation is recorded in the journal and
the script.

**`.gitignore` narrowed** — `.commandcode/*` still ignores taste and local settings, with `skills/`
explicitly un-ignored so they resolve on any machine without a network call.

**Added** `scripts/install-skills.mjs` — re-installs anything missing from the lock, skipping what is present.

## 2026-12-05 — Sequencing correction: identifiers are permanent, priority is a build order

**Why:** the previous session recorded the client's "start with inventory and CRM" by relabelling `MS-R3` as
CRM and `MS-R4` as the deal module — in one table only. That contradicted ~450 references that still meant
`MS-R3` = deal and `MS-R4` = CRM, made the roadmap disagree with itself between §2 and §4/§5, and broke
`AGENTS.md` §10 (*do not renumber an ID*). `doc-lint` did not catch it, because it never cross-checks
milestone numbers.

**The correction.** Identifiers now name a **scope** and are **permanent**. A priority change is a **build
order**, kept in one place. CRM stays `MS-R4`, the deal module stays `MS-R3`, and the deal module is built
after CRM because it depends on it.

**Added**
- `ADR-061` — milestone identifiers are permanent; priority is expressed as a build order.

**Amended**
- `IMPLEMENTATION_ROADMAP.md` — new §1a (the rule and the build-order table), §2 restored to the true scopes
  with a **Build** column and rows sorted by build order, §4 dependency graph corrected to
  `MS-R2 → MS-R4 → MS-R3`, §5 and §8 aligned. Roadmap now agrees with itself.
- `HANDOFF.md` — build-order sentence corrected (`MS-R4` is CRM); `ADR-061` added to the constraining table.
- Also fixed a reused-id defect found while verifying: `OD-PAY-1` had been defined as *payroll compliance* in
  `DECISIONS.md` §5 and rewritten as *tax point* in `M-PAYMENT`. Payroll's question is now **`OD-HR-1`**;
  `OD-PAY-*` belongs solely to the payment module. `PROJECT_PLAN.md` and `M-PAYMENT.md` updated; the
  reattribution is recorded in `DECISIONS.md` §4. No answer had been given against the old id.

**Measured after the change** — 61 ADRs · 252 FRs · 136 stories · 221 tests · 140 parity rows · 128 recorded
decisions. `doc-lint` passes. The requirement chain was **not** renumbered: it was already consistent.

## 2026-12-05 — Session close: saved, pushed, resumable from another machine

**Why:** the work must continue on a different computer. Chat history does not travel between machines; the
repository does — so the repository now carries everything a fresh session needs.

**Added**
- `scripts/session-start.mjs` — one command that prints the position: branch and commit, uncommitted work,
  recent commits, the newest journal entry and its recorded next step, every module specification with its
  rule count, measured totals (ADRs, FRs, stories, tests, parity rows, open decisions), the blocking
  decisions, and the cross-machine procedure. It reads only committed files, so it works straight after
  `git pull`, and it **measures** every number rather than hard-coding one.
- `docs/journal/2026-12-05-session-close.md`.

**Rewritten**
- `docs/engineering/HANDOFF.md` — it claimed 3 modules and commit `85b4612`, which was badly stale. It now
  holds the real position, the eight client answers that override defaults, the constraining ADRs, the
  blocking decisions, the traps, and §10 which is the cross-machine procedure.

**Amended**
- `AGENTS.md` §8.2 now leads with the script and states plainly that uncommitted knowledge does not exist.
- `AGENTS.md` §3 command list includes the briefing.

**Measured at close** — 60 ADRs · 252 FRs · 136 stories · 221 tests · 140 parity rows · 127 recorded
decisions (9 closed) · 10 business decisions awaiting approval.

**`doc-lint` passes. Working tree clean. Everything pushed to `docs/rebaseline`.**

## 2026-12-05 — Settlement, the zero-balance invoice gate, and four answers

**Why:** the client answered five open questions, one of which reverses the usual invoicing order.

**The rule that changes the model** — *"until the due become 0 the invoice will not be created."* Most
dealerships invoice on agreement and collect afterwards; Cargem collects first and invoices when settled.

- `M-PAYMENT.md` — the fixed deduction stack: vehicle price, plus charges, less **PX balance**, less
  **discount**, less **the £99 reservation deposit**, less payments. Every deduction is a **line**, never a
  net total (`PAY-R-10`).
- The invoice command refuses at any balance above zero with `422 BALANCE_OUTSTANDING` naming the amount.
- **Cash and bank transfer** both accepted; several payments per deal; a transfer needs a statement reference
  before it can be marked settled; an overpayment is recorded and surfaced, not refused.
- `ADR-060` records the decision, including the consequence: the **tax point moves to the date of final
  payment**, so it is stored explicitly and `OD-PAY-1` requires the accountant's confirmation.

**Answers closed**
- `OD-JOB-2` — any viewing for a car not at Rainham creates a job immediately; **Rainham is the only viewing
  location**, held as configuration not a hard-coded name (`JOB-R-5/5a`).
- Parts purchase is **initiated by a manager or supervisor**, recorded with initiator and timestamp
  (`NEWIN-R-69a/69b`).
- `OD-MOB-1` — **company phones on a business line**, so background location is a business policy decision.
- `OD-BOOK-1` — the £99 is a **deductible deposit**, not a fee.

**Requirements** — `FR-PAY-001…013`, `FR-JOB-010`, `FR-NEWIN-090`; `EP-PAY`, `US-PAY-001…005`,
`US-JOB-007`, `US-NEWIN-010`; 18 acceptance criteria; `TST-PAY-*`, `TST-JOB-007`, `TST-NEWIN-010`.

**Flow v1.9** — stages 24b (settle the balance) and 24c (invoice only at zero).

**Parity** — `PAR-217…221`; **140 rows, measured** (138 NEW, 1 GREEN, 1 DEFERRED).

**`doc-lint` passes** — 252 FRs, 136 stories, 428 criteria, 221 tests. No code, no schema.

## 2026-12-05 — Mobile apps, automatic jobs, metrics, and build sequencing

**Why:** the client described two mobile apps, automatic job creation from business deadlines, an admin
metrics board, and directed that the build **start with inventory and CRM**.

**Added (3 module specifications)**
- `M-MOBILE.md` — *Cargem Driver* and *Cargem Workshop*, two apps sharing one public API; offline queueing
  with honest sent/queued state; location captured only at job events while a job is active.
- `M-JOBS.md` — a business deadline **creates a job**: a viewing forces a move to Rainham the day before, a
  parts gate releases the car to the workshop, an MOT books a move. One open job per vehicle per destination,
  enforced by a partial unique index.
- `M-METRICS.md` — the admin board: washes, cash recorded in the system, Due-In, cars sold and value, stock
  ageing, failed refunds. One definition each, server-side, drillable.

**Three new ADRs** — `ADR-057` two apps, one API · `ADR-058` deadlines create jobs · `ADR-059` metrics
defined once and drillable.

**Sequencing changed at the client's direction**
- **MS-R3 is now CRM** (was MS-R4) and **MS-R4 is the deal module** (was MS-R3). Inventory stays MS-R2 and is
  therefore first, as the client asked.
- **Mobile apps moved from post-cutover into MS-R5**, because drivers and workshop staff are launch users.

> **Correction 2026-12-05 (same day, later session).** The bullet above was wrong and is superseded. Milestone
> identifiers are permanent (`ADR-061`); the client's priority is a **build order**, not a relabel. CRM is
> `MS-R4` and the deal module is `MS-R3`, exactly as before. The build order is `MS-R2` → `MS-R4` → `MS-R3`.
> See `IMPLEMENTATION_ROADMAP.md` §1a and the correction entry at the top of this changelog.

**Requirement decisions recorded**
- Gross profit on the metrics board **must** come from the VAT model, never `sale − cost` — margin-scheme
  cars would otherwise overstate profit on nearly every sale.
- The cash figure is labelled **"recorded in the system"** with a manual opening balance, because the platform
  does not hold the bank balance (`OD-MET-1`).

**Requirements** — `FR-JOB-001…009`, `FR-MOB-001…009`, `FR-MET-001…008`; `EP-JOB`, `EP-MOB`, `EP-MET`;
16 stories; 38 acceptance criteria; `TST-JOB-*`, `TST-MOB-*`, `TST-MET-*`; 26 traceability rows.

**Parity** — §8c `PAR-207…216`; **135 rows, measured by script** (133 NEW, 1 GREEN, 1 DEFERRED).

**`doc-lint` passes** — 237 FRs, 129 stories, 408 criteria, 215 tests, 36 diagrams. No code, no schema.

## 2026-12-05 — CRM, inventory and reservation package (10 documents)

**Why:** the client supplied a master instruction covering customer CRM, inventory integration,
reservations, deposits, deal conversion and refunds, plus answers to three previously open questions.

**Answers closed** — `OD-CRM-4` (a reservation takes the £99; a viewing takes nothing) · `OD-CRM-5` (WhatsApp
via Twilio or Meta Cloud API) · `OD-CRM-7` (store only the real conversation; AI reviews it only).

**Added** — `docs/product/crm-reservation/`: `README` (findings), `01-BRD`, `02-FSD` (Modules A–L),
`03-TSD`, `04-DATABASE-DESIGN`, `05-WORKFLOWS` (15 Mermaid diagrams), `06-UI-UX-SPEC`, `07-TEST-PLAN`
(67 cases), `08-ROADMAP`, `09-BUSINESS-DECISIONS` (10 `BD-*`), `10-TRACEABILITY`.

**Two requirements contradicted delivered architecture — resolved openly**
- **`ux_reservation_active_vehicle` allowed one active reservation per car.** The client needs several
  customers holding deposits. `ADR-055` adds `hold_rank` and narrows the index to the primary slot, so the
  double-selling guarantee **survives** while multiple deposits become possible. The old index is kept as a
  comment in `ERD` §6.2 beside its replacement. The migration is stated as one-way once a second reservation
  exists.
- **Deposits were "recorded, not accounted".** Modules I and J are therefore **NEW**, not enhancements —
  `payment_transactions` is an append-only ledger with the application role holding no `UPDATE`/`DELETE`.

**Two apparent contradictions shown to be consistent**
- Advertising date vs readiness gate: readiness is *eligibility*, the advertising date is *publication*.
  Advertising an unprepared car is the existing readiness override, not a second path to `PUBLISHED`.
- Twelve proposed reservation statuses mapped onto the four that exist; only three new states are needed.
  Refund progress lives on the refund, not the reservation.

**Amended** — `DECISIONS.md` (`ADR-055`, `ADR-056`) · `ERD.md` §6.2 · `M-CRM.md` §10 · `USER_STORIES.md`
(`AC-US-BOOK-007-03`) · `TESTING_STRATEGY.md` (`TST-BOOK-007/008`) · `END_TO_END_FLOW.md` v1.7 (stages 20a,
20b, 24a) · `docs/README.md`.

**`doc-lint` passes** — 30 documents, 211 FRs, 113 stories, 367 criteria, 199 tests, 36 diagrams.
No code, no schema, no data changed.

## 2026-12-05 — CRM, leads and lead routing

**Why:** the client walked through CRM as the stage between **In Stock** and the sale, supplying five
captures of the live vehicle record.

**Added**
- `docs/product/modules/M-CRM.md` — lead intake from every channel, routing, customer creation,
  conversation store, AI assist, and the eleven vehicle-record tabs.
- `docs/journal/2026-12-05-crm-module.md`.

**Booking corrected (a real conflict, not a wording change)**
- The client confirmed **a car may be booked for viewing by several customers**, which contradicts the
  single-hold booking written on 2026-12-04. Resolved as **two booking kinds**: a *viewing* takes no hold;
  a *reservation* takes the deposit and holds the car. `BOOK-R-1`/`BOOK-R-3` amended in place with a dated
  note; `ADR-052` records the reasoning.

**Three new ADRs** — `ADR-052` booking kinds · `ADR-053` round-robin weighted by lead source ·
`ADR-054` AI conversation insight is advisory only.

**Requirements** — `FR-BOOK-019`, `FR-CRM-001…024`, `US-CRM-001…013`, `US-BOOK-007`,
`AC-US-CRM-*`, `TST-CRM-001…013`, `TST-BOOK-008`, 25 traceability rows.

**Data model** — `ERD.md` §6a: `lead_sources`, `leads`, `lead_assignments`, `lead_messages`,
`customer_vehicles`, plus amendments to `customers`, `vehicle_reservations`, `vehicles`, `price_history`
and `tasks`.

**Flow v1.6** — CRM lane, lead-intake stage 19a, booking split, funded-stock lane with its own 120-day
clock and settlement queue.

**Parity** — `PAR-191…206`; **125 rows, measured by script** (123 NEW, 1 GREEN, 1 DEFERRED).

**Closed** — `OD-DUE-12` in part: the 120-day funding rule now has an operational queue rather than an
abstract deadline.

**`doc-lint` passes** — 211 FRs, 113 stories, 367 criteria, 199 tests, 30 documents. No code, no migration.

## 2026-12-04 — Multi-tenant / multi-site architecture alignment

**Why:** the client supplied a business architecture establishing three levels — platform, dealership
(tenant) and site — and asked for the planning set to be aligned without discarding existing work.

**Added (4 architecture documents + 1 register)**
- `docs/architecture/MULTI_TENANCY.md` — shared schema with `tenant_id` and PostgreSQL RLS, isolation by
  layer, support access, and the additive migration path for the delivered schema.
- `docs/architecture/SITES_AND_OPERATIONS.md` — site vs location area, membership, transfers, reporting.
- `docs/architecture/MODULE_CONFIGURATION.md` — catalogue, tenant entitlement, resolution rule.
- `docs/architecture/LEGAL_ENTITY_AND_FINANCE.md` — ownership separate from location.
- `docs/engineering/ARCHITECTURE_ALIGNMENT.md` — audit, traceability, change register, preservation matrix,
  per-module impact, revised roadmap.

**Seven new ADRs** — `ADR-045` tenancy · `ADR-046` hierarchy · `ADR-047` module catalogue and entitlement ·
`ADR-048` tenant/site-scoped authorisation · `ADR-049` legal entity · `ADR-050` transfers · `ADR-051`
support access.

**Superseded / closed / withdrawn**
- `ADR-010` (no row-level scoping) **superseded** by `ADR-045`; its reasoning preserved.
- `OD-007` (single site) **closed** — multi-site confirmed.
- `AR-02` (accepted risk: no row scoping) **withdrawn** — now a defect, not a risk.
- `ASM-001`, `AGENTS.md` §1, `NG4` amended. `NG4` repurposed to inter-entity accounting.

**Corrected mid-session (my proposal, withdrawn at the client's direction)**
- Site-level module configuration and a `site_modules` table were proposed, then removed: **modules are
  present at every site; restriction is by role and permission.** The resolution rule is three levels, not
  four. Recorded in `ADR-047` and the superseded table rather than quietly edited.

**Preserved** — all 186 FRs, 99 stories, 336 criteria, 185 tests, 109 parity rows and 243 module rules.
`doc-lint` now covers **30 documents**.

**No code, migration or schema change was made.** Awaiting approval.

## 2026-12-04 — Booking, Diary and Part Exchange

**Why:** the client walked through booking, the diary and the part-exchange query.

**Corrected (my misreading)**
- The diary's fifteen tabs are **filters over one list**, not fifteen screens. Recorded as filter presets
  (`BOOK-R-15…21`), which is a fraction of the build and behaves consistently.

**Added**
- `docs/product/modules/M-BOOKING.md` — `BOOK-R-1…33`.
- `FR-BOOK-001…018`, `EP-BOOK`, `US-BOOK-001…006`, `TST-BOOK-001…007`, `PAR-180…190`,
  `OD-BOOK-1…10`. Also added the missing `EP-LOG` row to the epic map.

**Judgements recorded**
- **The £99 and the two-day hold are one transaction**, and the hold **reuses `RESERVED`** rather than
  inventing a "booked" status. A second held-state would mean two ways for a car to be held, and eventually
  a car held twice; the existing unique partial index already prevents that.
- **A part exchange is a vehicle record**, not fields on the deal, because it may become stock. An accepted
  PX creates a **cost row at the agreed value** — without it a traded-in car would enter stock with zero
  cost and show as pure profit.
- **PX keeps a provisional STC value and a final value**, neither overwriting the other. One "PX value"
  field could never answer what was originally offered versus what was actually paid.
- **AutoTrader and WBAC are reference points**, never the price paid — they are what the customer has
  already seen on their phone.
- **Confirmation and attendance are separate flags**; collapsing them loses how many confirmed customers
  actually arrived.

**Conflict flagged** — `OD-BOOK-2`: the booking hold is 2 days while `OD-003` records a 7-day reservation
default. Both need to be settings.

**Flow document** — **v1.4**: booking with £99, viewing and test drive, part exchange with STC, then
reserved, sold, delivered; plus a PX branch feeding stock.

## 2026-12-03 — Close of day

**Why:** end-of-session record and the agenda for the next session.

**Added**
- `docs/journal/2026-12-03-session-close-and-tomorrow.md` — the day's seven commits, what is now
  specified, the three corrections made today, and tomorrow's agenda.

**Tomorrow's two architectural topics, flagged now**
- **Diary and booking** — to be specified; the meaning of each must be confirmed first (the 15-tab diary
  seen on the vehicle record vs customer appointments vs resource bookings).
- **Marketing to other dealers** — turns the product from an internal system into a **multi-tenant
  commercial product**. Tenancy, isolation, branding, billing, onboarding and support all change. Needs its
  own ADR before further module work, because it can change the data model everywhere.
- **Multiple sites** — the docs currently assume single site in `OD-007`, `ADR-010`, `ASM-001` and
  `AGENTS.md` §1. The distinction that matters: extra **locations** within Cargem (already handled — there
  are four) versus separate **dealerships** (a different thing entirely). `OD-007` is already past its
  "Before MS-2" due date.

## 2026-12-03 — A working logistics application already exists

**Why:** the client supplied screenshots of "Cargem Logistics" — a separate, working application with live
driver tracking, jobs, a driver app, a yard map and bodywork management. This is the largest correction to
the planning set so far.

**Corrected**
- **Geo-fencing is not new.** It already works, driven by driver events (`Tapped Start`, `Left yard`,
  `Arrived`), not by passive boundary geometry.
- **The unit is a job, not a trip.** One vehicle, `DELIVERY` or `PICKUP`, an optional driver and any
  number of drop-offs. A transporter load is several jobs, not one object.
- `FR-LOG-009/012/012a/012b` corrected; the superseded trip sections are retained and marked, per the
  client's instruction not to delete.

**Added**
- `docs/legacy/EXISTING_LOGISTICS_APP.md` — full capability inventory as a **parity target**: jobs, live
  map, driver workflow, driving-time allowance, route replay, vehicle appraisal, yard map, bodywork
  kanban, driver rota, app-access roles, site geo-radius, media retention.
- `FR-LOG-016…026`, `US-LOG-007…014`, `TST-LOG-011…018`, `PAR-169…178`.
- `M-LOGISTICS.md` §14 (corrected job model, `LOG-R-44…73`) and §15 (rewritten questions).

**Three ideas worth copying deliberately**
- **Location freshness stated honestly** — *"Last location 14 min ago — phone locked or app in
  background"*. Stale data is shown with its age and cause instead of pretending to be live.
- **Driving time separated from working time** — stops the driver logs are excluded, and excess against
  the map estimate plus allowance is recorded as overtime, not failure.
- **The yard log** — position is an append-only attributed history, not a single field.

**The question this raises:** `OD-LOGAPP-3` — does the new platform replace this application, integrate
with it, or leave it alone? That single answer changes the logistics scope by a large multiple, and
logistics specification work is speculative until it is answered.

**Flow document** — **v1.3**: logistics now shows a job, the driver events, the arrival appraisal and the
yard position.

## 2026-12-03 — Readiness gate, sign-off authority, and parts cost policy

**Why:** the client answered three open decisions and corrected a judgement of mine.

**Corrected (my error)**
- I had called the Notes-vs-Tasks duplication a defect. It is **separation of duties**: the service man who
  inspects writes the fault note; the workshop manager decides what work is done. Different authors,
  different records. `NEWIN-R-62…64`, `FR-NEWIN-024`. A task should still *reference* the note rather than
  restate it, so the two cannot drift.

**Answered**
- `OD-NEWIN-15` — readiness is a **hard gate** on entering In Stock, with an authorised manager override
  for exceptional circumstances such as publishing to AutoTrader early. The overridden vehicle is visibly
  marked and reported. `NEWIN-R-81…81d`, `FR-NEWIN-030a/030b`.
- `OD-NEWIN-17` — **either** the Service Manager or the Workshop Manager may sign off, recording the
  individual. A self-approval by the inspector is allowed but visible. `NEWIN-R-66a`, `68a`.
- `OD-NEWIN-18` — parts cost tracked per vehicle and task; returns and supplier credits recorded on the
  same line; non-returnable or restocking costs stay as **unrecovered** cost; cancelling a task never
  deletes or writes off cost; the four part states are reported separately. `NEWIN-R-71a…71f`.
  A worked example is pinned for the test suite.

**Flow document** — `END_TO_END_FLOW.md` **v1.2**: readiness is now a decision with a visible override
path, and the fault/creation stage names both authors.

**New questions** — `OD-NEWIN-20` (who may grant the override) and `OD-NEWIN-21` (may an overridden,
unprepared vehicle be visible to customers, and does it need a disclaimer).

## 2026-12-03 — Fault report, parts-arrival gate, and the two anchor dates

**Why:** the client described the workshop process end to end and added the purchase and on-site dates.

**Added**
- `M-NEW_IN.md` §8b — `NEWIN-R-62…83`: faults recorded in the car log, service-manager sign-off of the
  task list, parts ordered against signed-off tasks with per-line states, workshop logging parts arrival,
  and the **parts-arrival gate** that stops a car travelling to the workshop until its parts are in.
- `M-NEW_IN.md` §8c — `NEWIN-R-84…88`: the two anchor dates.
- `M-DUE_IN.md` §15.2 — `DUE-R-46…49`: purchase date, which may predate entry into the system.
- `FR-DUE-024`, `FR-NEWIN-024…033`, `US-NEWIN-008/009`, matching acceptance criteria,
  `TST-DUE-013`, `TST-NEWIN-015…019`, `OD-NEWIN-15…19`.

**Judgements recorded**
- **Faults are recorded once and tasks derived from them.** The capture shows the same fault typed twice,
  which is how a workshop does a job twice.
- **The gate has an attributed override.** A hard gate with no escape gets bypassed by staff faking parts
  receipts; an override that reports is safer and yields the bypass rate.
- **Sign-off is the control point** — the moment someone owns the scope of work on that car.
- **"On site" means prepared, not arrived.** Two separate fields: `arrived_on_forecourt` drives the MPI
  clock, `on_site_date` drives cycle time. Conflating them would start the MPI deadline when the car is
  finished.

**Flow document** — `END_TO_END_FLOW.md` updated to **v1.1** in the same session, per the rule in
`AGENTS.md` §8.1: three new stages, a ready-for-stock stage, §6a on the anchor dates, and one dangling
diagram reference fixed.

## 2026-12-03 — Handoff, standing rules, count correction

**Why:** make the project resumable from a cold start, and make the client's flow-document instruction
permanent rather than chat-only.

**Added**
- `docs/engineering/HANDOFF.md` — where the project stands, what is specified, the repeatable
  walkthrough procedure, the blocking decisions, the traps learned so far, and what to do if context is
  lost mid-walkthrough.

**Changed**
- `AGENTS.md` §8.1 — **the flow document is a living document and part of the definition of done**: every
  module walkthrough updates its diagram, stage table, coverage and change log, in the same session.
- `AGENTS.md` §8.2 — resumption order for a session with no context: HANDOFF → journals → flow §5 →
  parity §0.
- `AGENTS.md` ownership table — `END_TO_END_FLOW` added.

**Corrected**
- `PARITY_MATRIX.md` §9 claimed 79 rows; the table held **88**. Nine logistics rows had been added across
  two sessions without updating the summary. This is the second count error in that document, and the
  lesson is now recorded in HANDOFF §7: measure, never estimate.

## 2026-12-03 — End-to-end operational flow (living document)

**Why:** the client built a hand-drawn flow and asked for a Markdown version that will be maintained as
each module is walked through, to give them and the client the bigger picture.

**Added**
- `docs/product/END_TO_END_FLOW.md` v1.0 — the whole-flow Mermaid diagram (Due-In → New In → Stock, with
  logistics overlaid), a 20-row stage reference, a four-sites diagram and table, five separate status
  layers, a coverage table, a table of flow-shaping uncertainties, a maintenance rule, and a change log.

**Three deliberate differences from the client's draft**
- The single `STOCK – NEW IN` box is **split**: New In means "we own it", Stock means "ready to sell".
- **Site movement is shown**, because a car can pass through Beckton, Thames, Prep Centre and Rainham
  and can go out for MOT.
- The linear chain carries **dotted logistics links**, since the physical journey and the system stages
  interleave rather than run in parallel.

**Scope respected:** no existing module, requirement, story, decision or architecture document was
changed. `docs/README.md` was also left untouched, so the flow document is not yet in the index.

## 2026-12-03 — Logistics: trips and boundary-only tracking

**Why:** two client confirmations — no continuous tracking is wanted, and a driver can move several cars
on one transporter.

**Changed (material)**
- **Tracking is now modelled as a trip**, not a per-vehicle assignment. A trip has one driver and device,
  a manifest of one or many vehicles, and ordered stops. A six-car transporter was six assignments in
  the first draft and one trip now.
- **Per-stop unloading.** Each vehicle resolves its location independently at the stop where it was
  unloaded, because transporters are routinely part-loaded.
- New rules `LOG-R-18…20e`, `FR-LOG-009/012a/012b`: manifest capacity, one active trip per vehicle,
  removal-after-departure requiring a reason, and a flag for a car still aboard at the final stop.

**Clarified (privacy)**
- `LOG-R-26a` and `LOG-R-32a`: the device reports **inside/outside boundary facts only**. No continuous
  position is transmitted, stored or reconstructed. The requirement is "in transit" and "arrived", so
  the compliant design is also the simple one.

**Decisions**
- `OD-LOG-3` resolved. Added `OD-LOG-11…13` (transporter capacity, car left aboard at the final stop,
  mid-route driver handover).

## 2026-12-03 — Logistics module

**Why:** the client described the four sites (Beckton intake, Canning Town prep, Rainham sales, Thames
overflow storage) and asked for geo-fenced automatic tracking, which is new — the legacy system only
supports manual location changes.

**Added**
- `docs/product/modules/M-LOGISTICS.md` — `LOG-R-1…43`: the four sites with purpose types, the
  worklist, logistics status kept separate from vehicle status, Current Location vs Move To, manual
  movement by configured route, the `IN_TRANSIT` state with a stall alert, MOT movements, and the
  geo-fencing design.
- `FR-LOG-001…015`, `EP-LOG`, `US-LOG-001…005` with acceptance criteria, `TST-LOG-001…009`,
  `PAR-160…168`, `OD-LOG-1…10`.

**Key judgements recorded**
- **Thames is pure storage** — a car there ages while producing nothing, so time at Thames is reported
  as idle rather than blended with working sites.
- **Logistics status is not vehicle status.** Merging the six values into the lifecycle would corrupt
  every report; they stay separate fields.
- **Geo-fencing needs dwell time and an accuracy floor.** A naive boundary test records every car that
  drives past Thames. Departure and arrival require a dwell period; poor fixes are ignored.
- **Geo-fencing is not a web-app feature.** Reliable background location needs a mobile client, which is
  deferred (ADR-041). The module ships fully on manual movement and geo-fencing is additive.
- **No raw location trails.** Only boundary events and dwell evidence are stored — the requirement is
  "in transit" and "arrived", not a record of everywhere a driver stopped.

## 2026-12-03 — MOT ownership and the Docs Log tab

**Why:** two clarifications — MOT data is retrieved at Due-In with a later append path, and the Docs Log
tab is the purchase document pack.

**Added**
- `M-DUE_IN.md` §15.1 — MOT data ownership: `DUE-R-40…45`. MOT history originates from the paid lookup at
  due-in, is retained independently of the lookup payload, can be appended to but never overwritten, and
  `mot_expiry` derives from the most recent test.
- `M-NEW_IN.md` §8a — Docs Log as the purchase document pack: `NEWIN-R-54…61`, including read-only after
  handover and explicit recording of a missing expected document.
- `FR-DUE-021…023`, `FR-NEWIN-021…023`, matching acceptance criteria, `TST-DUE-011/012`,
  `TST-NEWIN-014`.

**Rationale recorded**
- MOT is the one lookup value that is a **legal record**, not marketing data; pruning the lookup cache
  must not destroy it.
- The digital document pack is the **only lasting evidence** once physical paperwork is handed to the
  customer, so it is captured at arrival and locked at handover.

## 2026-12-03 — Module renamed to New In; inspection detail added

**Why:** the client clarified that this module is **New In** — the vehicle is not prepared for the
forecourt or the customer — and that **Stock is a separate, later module**. Six further inspection and
task captures followed.

**Renamed (a recorded one-time exception to "IDs are permanent")**
- `FR-STK-*` → `FR-NEWIN-*`, `US-STK-*` → `US-NEWIN-*`, `TST-STK-*` → `TST-NEWIN-*`,
  `STK-R-*` → `NEWIN-R-*`, `OD-STK-*` → `OD-NEWIN-*`, `EP-STK` → `EP-NEWIN`, and
  `M-STOCK.md` → `docs/product/modules/M-NEW_IN.md`.
- Reason: a `STK-` prefix would collide with the future Stock module and silently mean two different
  things. Recorded in the module doc and the traceability matrix.

**Added**
- The **complete inspection taxonomy**: Interior, Exterior/Boot and Inspection sections, every line
  item named.
- **Item types**: not everything is a colour — brake pads store millimetres, and three items are free
  text. Each item now declares `TRISTATE`, `MEASUREMENT`, `BOOLEAN` or `FREE_TEXT`.
- The **tyre map**: four corners × outer/centre/inner in millimetres, independent run-flat flags,
  separate front and rear sizes.
- **Service history** as an ordered list with a monotonic-mileage rule.
- **Task categories** with department grouping (Workshop, Valet Bay, Bodyshop) and status filters.
- `FR-NEWIN-017…020`, `US-NEWIN-007`, `AC-US-NEWIN-007-*`, `TST-NEWIN-011…013`, `OD-NEWIN-11…14`.

## 2026-12-03 — Stock module (second walkthrough)

**Why:** the client walked through Stock — brand navigation, the 11-tab vehicle record, Info, Invoice,
the Deal Builder, the New In worklist, the MPI tablet layout — and supplied a written workflow.

**Added**
- `docs/product/modules/M-NEW_IN.md` — `NEWIN-R-1…39`: stock-in effects, three location stages, the
  purchase-to-arrival metric, tab configuration, document storage, the Invoice modification log, the
  Deal Builder and its versioned quote, MPI/Health Check, the 48-working-hour deadline, the no-bypass
  rule, the tablet inspection model, and the worklist.
- `docs/journal/2026-12-03-stock-module.md`.

**Changed**
- `PRODUCT_REQUIREMENTS.md` — `FR-NEWIN-001…016` (§6.15).
- `USER_STORIES.md` — `EP-NEWIN`, `US-NEWIN-001…006`, acceptance criteria.
- `TRACEABILITY_MATRIX.md`, `TESTING_STRATEGY.md` — §13c and `TST-NEWIN-001…010`.
- `PARITY_MATRIX.md` — `PAR-140…151`; counts recalculated to 79 measured rows.
- `DECISIONS.md` — `OD-NEWIN-1…10`.
- `LEGACY_TO_NEW_MAPPING.md` — §3b Stock disposition.

**Flagged, not guessed**
- The live statuses (`New In`, `In Stock`, `Reserved`, `Prep Centre`) do not map cleanly onto the
  16-status enum in `WORKFLOWS §2`. Recorded as `OD-NEWIN-1` rather than inventing a mapping, because
  the lifecycle underpins every report.

## 2026-12-02 — Due-In module, second capture (corrections)

**Why:** the client supplied an annotated Due-In screen, the status picker, the funder list, the
finance-company list, and the Veh Data and Notes tabs.

**Corrected (important)**
- **Status model.** The real enum is `DUE_IN`, `BOOKED`, `DELAYED`, `COMPLETED`, `CANCELLED`. `PAID` is
  not a status but an orthogonal flag; promotion to stock is an action. The first-pass state machine
  was wrong and is retained only as a superseded section.
- **Colour key 1–9.** Previously recommended dropping as decoration; it is a nine-colour tagging system
  and now becomes a configurable label.
- **Performance/dimensions data** is stored and displayed but never required at due-in.

**Added**
- The **120-day funding rule**: computed deadline for externally funded vehicles, warnings, and a
  funding-ageing report; own cash (`Cargem`, `Wallet`) exempt.
- Confirmed funder list and 13-name finance-company list.
- Mandatory-field save gate, with a proposed hard/soft split (`OD-DUE-11`).
- Cancel-requires-reason guard; Pay-unlocks-promotion UI contract; attributed notes.
- `FR-DUE-015…020`, `AC-US-DUE-006-05…07`, `TST-DUE-009/010`, `OD-DUE-11…14`.
- `docs/journal/2026-12-02-due-in-module-2.md`.

## 2026-12-02 — Due-In module (first module walkthrough)

**Why:** the client walked through Due-In, the entry point of the system, and supplied five screens.

**Added**
- `docs/product/modules/M-DUE_IN.md` — module specification: field inventory with P1/P2/P3 business
  priorities, business rules `DUE-R-1…23`, the 20p lookup-reuse requirements, OCR-with-review
  requirements, state machine, draft data model, judgement on what to keep/drop, edge cases,
  permissions, and ten open questions.
- `docs/journal/2026-12-02-due-in-module.md`.

**Changed**
- `PRODUCT_REQUIREMENTS.md` — `FR-DUE-001…014` (§6.14).
- `USER_STORIES.md` — `EP-DUE`, `US-DUE-001…006`, acceptance criteria.
- `TRACEABILITY_MATRIX.md`, `TESTING_STRATEGY.md` — coverage and `TST-DUE-001…008`.
- `PARITY_MATRIX.md` — `PAR-130…137`.
- `DECISIONS.md` — `OD-DUE-1…10`.
- `LEGACY_TO_NEW_MAPPING.md` — §3a Due-In disposition.
- `SESSION_JOURNAL.md`.

**Key requirements captured**
- Total VAT and Grand Total are computed from price plus flagged fees; verified against a real record
  (£14,050 + £492 + £91.33 + £49.80 + £18.27 = £14,701.40).
- The 20p VRM lookup is persisted and reused, refresh is permissioned and cost-visible.
- OCR produces suggestions with confidence and never commits without human confirmation.

## 2026-12-02 — Live FileMaker inspection

**Why:** the client asked for the running system to be reviewed directly rather than relying on the
binary reconstruction. Eight discrepancies were found, two of them material.

**Added**
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md` — legacy table/field disposition, normalisation decisions.
- `docs/legacy/reference/MANIFEST.md` + `screens/` — generated index of 7 verified screenshots.
- `docs/journal/2026-12-02-filemaker-inspection.md`.

**Changed**
- `docs/legacy/LEGACY_SYSTEM_ANALYSIS.md` — new §9: 80 accounts and ~23 privilege sets, the
  Records/Layouts/Scripts model, ~100-table map, `Login` table fields, interface structure,
  unmodelled `Veh Data`/`Leads` fields, per-tab detail, and capabilities N1–N11.
- `docs/product/VAT_AND_MARGIN_MODEL.md` — §5a: the observed gross→VAT→net arithmetic
  (`462.45 → 77.08 → 385.38`), which corrects the margin-scheme assumption; buyer's-fee VAT is not
  reclaimed.
- `docs/engineering/PARITY_MATRIX.md` — added PAR-009…017, PAR-029/030, PAR-125…127; counts now
  measured (59 rows), not estimated.
- `docs/engineering/DECISIONS.md` — OD-PRIV-1 updated with the verified set/account counts.
- `docs/engineering/SESSION_JOURNAL.md` — index entry.

**Key corrections**
- Stock funding (USL/Lombard) and WIP parts costing were missing from the plan entirely.
- Margin-scheme sales are VAT-inclusive with tax on the margin; the earlier example assumed VAT on top.
- The live system has ~23 privilege sets and 80 accounts, not 28 sets.

## 2026-12-02 — Programme re-baseline

**Why:** the planning set assumed no existing system; the client runs a FileMaker Pro 12 dealership
system. The programme was re-baselined from greenfield to replatform, the VAT model was fixed, and the
session/commit process was introduced.

**Added**
- `docs/legacy/LEGACY_SYSTEM_ANALYSIS.md`
- `docs/product/VAT_AND_MARGIN_MODEL.md`
- `docs/engineering/PARITY_MATRIX.md`
- `docs/engineering/SESSION_JOURNAL.md`
- `docs/journal/2026-12-02-rebaseline.md`
- `docs/CHANGELOG.md` (this file)

**Changed**
- `docs/PROJECT_PLAN.md` — replatform premise, delivery model, milestone summary.
- `docs/README.md` — document index, new ID families, status table.
- `AGENTS.md` — replatform premise, scope, module list, session-journal protocol.
- `docs/engineering/DECISIONS.md` — superseded ADR-007/008/012/014; added ADR-029…044; extended the
  open-decision table.
- `docs/engineering/IMPLEMENTATION_ROADMAP.md` — replaced MS-2…MS-8 with MS-R0…MS-R7 and the demo gate.
- `docs/product/PRODUCT_REQUIREMENTS.md` — non-goals updated; FR-HR-001…004 added; §7 money points at
  the VAT model.
- `docs/product/USER_STORIES.md` — EP-HR and US-HR-001…004 with acceptance criteria.
- `docs/TRACEABILITY_MATRIX.md` — HR coverage rows.
- `docs/engineering/TESTING_STRATEGY.md` — TST-HR-001…004.
- `docs/architecture/SYSTEM_ARCHITECTURE.md` — full module map (20 modules), and the base-architecture
  section: module kit, change history, mobile contract, performance budgets.
- `docs/architecture/ERD.md` — `change_log` table, privilege-model tables, corrected a cross-reference.
- `.gitignore` — Playwright artefacts, `.legacy-assets/`.

**Baseline** `f7d8a1c` on branch `docs/rebaseline`.
