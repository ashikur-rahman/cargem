# HANDOFF — Resume Here

> **Purpose:** everything a fresh session needs to continue without re-reading the whole planning set.
> **Read this first, then run `node scripts/session-start.mjs`, then the newest `docs/journal/` entry.**
> **Last updated:** 2026-12-31 · WhatsApp chats, the faster Leads page, the review fixes and WhatsApp Intake; the last three review fixes and newer libraries follow · start with the section just below · the script prints the exact commit.

---

## 0. Where to start, right now

### Position 2026-12-31, 17:00

| Place | Version | State |
|---|---|---|
| `main`, both remotes | This version, up to `V22_76` | 11:04 WhatsApp chats and the faster Leads page (`45739b3`); 14:14 the six fixes of the code review and the phone search (`3cbc679`); 14:18 the whole WhatsApp chat on each of a customer's leads, and **connect the number again**, needed after Meta approves a new name; 14:54 what staff write in WhatsApp on the phone (`d7890a9`); 15:47 every car on the lead can be chosen when booking (`cb4931e`); 16:42 WhatsApp Intake (`e1e0927`); then the last three review fixes and newer libraries (16:48, *"live today"*). All at the user's yes |
| `CRM`, both remotes | `cb4931e` | Two commits behind `main`: the user's yes to each of them was about going live |
| The server, `https://crm.dmsonline.co.uk` | It takes this version by itself, about 15 minutes after the push | Live, with the WhatsApp settings for `+447414466073` (user's pictures, 12:13 and 12:20). Staff sign out and in once: `whatsapp.use` is a new permission |
| The PC, port 8089 | The three fixes and the newer libraries on top of `cb4931e`, since 16:10 at the user's yes; without WhatsApp Intake; database `V22.74` | WhatsApp is off there. Way back: the images `cargem-backend-before-review-7-9` and `cargem-frontend-before-review-7-9`, and a dump of the database from just before |
| The PC, port 8092 | WhatsApp Intake, containers `cargem-intake-trial-*` | The trial copy, with a copy of 8089's data and nothing connected. Not needed any more: `bash trial-copy.sh remove` in `build/whatsapp-intake-trial` takes it away |

### 2026-12-31: three more fixes and newer libraries (`ADR-166` to `ADR-169`)

- **Asked for by the user at 14:48:** *"7 to 9 and the library update"*, on a branch of its own (`review-7-9-31dec`), on 8089 first, then live at their word (16:48). Journal
  `2026-12-31-mail-audit-libraries.md`.
- **What changes:** no email holds up the others, and none is lost when the database or Microsoft fails for a while; attempts that the rules for
  accounts refuse stay in the audit log as `DENIED`; Spring Boot 3.5.16 with newer versions of the libraries under it. No migration.
- **What staff notice:** nothing, except on Email intake when an email has to wait or was put aside for them.
- **On 8089 since 16:10.** The first check of the real mailbox, at 16:11, found two emails: one was stored, the other was there already.
- **To look at on the server:** the log names Spring Boot `v3.5.16`, and the line of the mailbox reader has nothing after `waiting`. Way back:
  `cargemctl rollback`; the database stays as it is.
- **After it:** Spring Boot 4, as a change of its own (`ADR-166`, point 3).
- **Next free:** migration `V22_77` (`V22_75` is unused), decision number 171, `CRM-R-130`, `INT-R-54`; the next `EP-WA` endpoint is number 20, the
  next `EP-LBC` number 38.

### 2026-12-31: WhatsApp Intake (`ADR-170`, `V22_76`)

- **The user's wish** (15:33, approved 15:36 with permanent delete): WhatsApp from a number no customer has makes no lead by itself any more. It waits on a page of
  its own, where a Sales Manager, Sales Controller or System Admin presses **Lead**, **Block User** or **Send to Junk**; in Junk and Blocked also
  **Delete**. Journal `2026-12-31-whatsapp-intake.md`.
- **On `main` at the user's yes** (16:39), after a trial copy on the PC. **Open:** on the live server, Lead, Junk, Block and Unblock are tried with a spare phone
  ([WHATSAPP_SETUP](./WHATSAPP_SETUP.md), section 4): only then is it known whether Meta blocks for a number that is on a phone too.
- **Next free:** see the section above.

### 2026-12-31: what staff write in WhatsApp on the phone (`ADR-165`, `V22_74`)

- **Cargem's number is in WhatsApp Business on a phone and in Cargem at once** (found out at 14:19). Never delete the WhatsApp account on that phone; open
  the app there at least every 13 days. [WHATSAPP_SETUP](./WHATSAPP_SETUP.md), section 0; journal `2026-12-31-whatsapp-chats.md`, section 9.
- **Built and tested:** messages written there stand in the chat as *From the phone*; the WhatsApp page says what such a number needs; the bell tells
  administrators when Meta cuts it off.
- **Switched on at Meta** since 14:48 (`smb_message_echoes`, user's picture). Calls that arrive before the update are handled after it.
- **Open:** the user changes the name on the phone to *Cargem* (section 6), and one real message from the phone is to be seen in Cargem.
- **Next free:** see the section above.

### 2026-12-31: six fixes after the code review (`ADR-162`, `ADR-163`, `ADR-164`, `V22_73`)

- **Asked for by the user at 10:26:** *"Fix 1 to 6 and the phone search"*. Journal `2026-12-31-review-fixes.md`. The review itself is a private report,
  not in the repository; what the user did not choose from it stays open there.
- **What staff notice:** a hidden lead comes back when its customer gets in touch, with a task in the bell; **Remove deposit** beside **Correct
  deposit**; a £99 that is typed in and then emailed counts once; `07700` finds `+447700` on the board.
- **What the server notices:** the first update to this version still runs with the old `cargemctl`. It starts the web server afresh anyway, because the
  page changed. From then on every update, `rollback` and `apply` does.
- **To check on the server after the update:** the audit log shows visitors' own addresses, not one and the same for everybody.
- **Leads that have the same £99 twice from before** keep both until a Sales Manager removes one.

### 2026-12-31: Leads opens faster

- From `main` `5c9b65b`, front end and Caddyfiles only. Figures, cause and what is open: `docs/journal/2026-12-31-leads-speed.md`.
- **8089 has it since 09:58**, first the page only, on the server of `909b998`; since 14:10 with everything up to `3cbc679` (table above).

### 2026-12-31: WhatsApp chats on customers and leads (`ADR-161`, `V22_71`, `V22_72`)

- **Built and tested:** messages arrive on the right lead, staff answer from the lead or the Inbox, templates, ticks, customers' files, search, the
  bell. Journal `2026-12-31-whatsapp-chats.md`. **Set up on the server since 12:20,** and the Meta app is published since 12:06.
- **The number is `+447414466073`** (user, 10:27), registered and with a payment method at Meta since 10:40. **`+447481604200` stays on its phone;
  never register, migrate or delete it.**
- **Next free:** see the section above. The vehicle branch must be renumbered from there when it is merged.
- **Both directions work** (user, 13:43). What was missing is what staff write on the phone: the section above.
- **Open** ([WHATSAPP_SETUP](./WHATSAPP_SETUP.md)): the name customers see is still *Sales* and is changed on the phone (section 6). The number has a PIN
  since 13:50; the user has it. Then the second and third template (section 7).
- **Later:** files sent by staff, more than one number.

### Position 2026-12-30, end of day. The user goes on tomorrow, 31 December

**This section replaces "Position 2026-12-29" further down for the versions; the open questions there still stand unless named here.**

| Place | Version | State |
|---|---|---|
| `CRM` and `main`, both remotes | `5c9b65b`, up to `V22_70` | GitHub's checks passed. Pushed at the user's yes (16:24) |
| The server, `https://crm.dmsonline.co.uk` | `5c9b65b` | Live: Meta checked the WhatsApp address there at 16:44. The address may change later (user) |
| The PC, port 8089 | `909b998` | One step behind: without the WhatsApp page. Nothing to do unless the user wants it there |
| Branch `feature-whatsapp` | `5c9b65b` and this handoff | Pushed with `45739b3` on 31 December |
| Branch `vehicle-identity-29dec` | `5064de4` | Unchanged, PC only. **Its `V22_50` to `V22_60` must be renumbered from `V22_75` when it is merged** |

The next free migration and decision number are in the section above (decisions 152 to 157 belong to the vehicle branch).

**WhatsApp** (`ADR-160`, [WHATSAPP_SETUP](./WHATSAPP_SETUP.md), journal `2026-12-30-whatsapp-webhook.md`)

- Phase 2 is live: Meta's address check passed and *messages* is subscribed. Nothing appears on a lead and nothing is sent yet.
- **`+447481604200` is in use in the WhatsApp Business app. The user, 16:53: *"do not delete any chat history"*.** Never press *Register* for it
  in Meta, never ask for its account to be deleted.
- **First step tomorrow:** the user chooses the number for Cargem (`OD-WA-1`). Recommended: a separate new number, so the present one
  stays on its phone as it is.
- **Then:** the last check of phase 2, which the user has not confirmed: *Test* beside *messages* in Meta, and Cargem's WhatsApp page shows
  one more received. It proves the app secret.
- **Then, after the user's yes:** phase 3, messages on customers and leads. It can be built with Meta's test number, before the real
  number is settled.
- Later, from the user: a payment method in Meta, publishing the app, the wording of three templates.
- Never ask for the app secret or a token in chat.

**Waiting for the user, other subjects**

- **FileMaker:** its API answers, but opening the file fails (802 and 20602). It waits for the user's check of port 5003 on the FileMaker
  machine. The vehicle work waits for it.
- **Staff emails** from the PC are refused until Microsoft 365 has the `Mail.Send` permission
  ([M365_MAILBOX_SETUP](./M365_MAILBOX_SETUP.md), 6b).
- **The server's one-time clean-up** of saved Cazoo emails: not known whether it was run (next section).
- **Private repositories:** steps were offered. The server needs its own GitHub access first, or its updates stop.
- Before real customers write by WhatsApp: the Spring Boot update (3.5 has had no free security updates since 30 June 2026).

### 2026-12-30 13:24: the new lead page is taken into use, and everything goes to `main`

- The user, after trying it at `localhost:8091`: *"Great Now merge this branch and we will carry forward with this UI. so 8089 and 8091
  looks same. and push all the changes to main so my server get the updates"*. So `main` gets three things, no migration:
  the new lead page (`ADR-158`), a deposit with the move to Handover and the total paid on the card (`ADR-159`), and the Cazoo email
  clean-up (`INT-R-50`). `vehicle-identity-29dec` stays on its branch (user, 29 December, 16:48).
- **One branch again:** `lead-rules-29dec` holds all of it. `lead-page-with-deposit-30dec` and `feature/redesign-lead-insider-page` have
  done their work; start nothing new from them.
- **The server needs its one-time clean-up** of Cazoo emails already saved on leads: `LEAD_EMAIL_CLEANUP_ENABLED=true` in its `.env` for
  one start, read the log line "Lead email clean-up", then `false` again. Not confirmed by the user yet.
- **Port 8091** is a second front end, container `cargem-lead-page-frontend`, on the server and live data of 8089. It shows the same page
  and can go: `bash /c/cargem-backups/lead-page-redesign/second-front-end.sh remove`.
- Every old function of the lead page and its new place: `docs/demos/LEAD-PAGE-GUIDE.md`, section 1. Journals of the day:
  `2026-12-30-handover-deposit.md`, `2026-12-30-timeline-finance.md`, `2026-12-30-left-side.md`.
- 8089 has it since 13:32; only its front end changed. Way back: the image `cargem-frontend-before-lead-page`, and the dump
  `C:\cargem-backups\cargem-before-lead-page-20261230.dump`.
- **When `vehicle-identity-29dec` is merged:** `DECISIONS`, `SESSION_JOURNAL` and `HANDOFF` clash because both add lines at the same
  place; keeping both sides is right.

### Position 2026-12-29 end of day, brought up to date on 30 December, 13:45

**Where everything is**

| Place | Version | State |
|---|---|---|
| `CRM` and `main`, both remotes | The section above, up to `V22_49` | See GitHub's checks |
| The server | Not known | It installs `main` by itself. **Not confirmed** by the user: ask whether a lead's History there ends each step with "by" and a name |
| The PC, port 8089 | The section above, database `V22.49` | The same as `main` |
| The PC, port 8091 | `5e2b237` | The same page as 8089, on its live data. Can be removed |
| The PC, port 8092, **stopped** | `d5be983` | A copy of the data with the vehicle work and 13 made-up cars. `docker start` on the four `cargem-vehicles-…` containers, postgres first, brings it back |
| Branch `vehicle-identity-29dec` | `5064de4` | Vehicle data, steps 1 to 3 (decisions 152 to 157, defined there). The user leaves it on its branch until the FileMaker step (16:48). Not pushed |

- `vehicle-identity-29dec` starts at `9f3c9dd` and exists on the PC only.
- **The next free migration on `main` was `V22_50` then; see the first section.** The vehicle branch uses `V22_50` to `V22_60`, but they are not reserved: they get
  new numbers when it is merged.
- The PC has little memory: about 1 GB was free with all copies running. Look before a build, and do not run the test suites
  beside one.
- To take the extra copies away, from any checkout: `C:\cargem-backups\lead-page-redesign\second-front-end.sh remove` and
  `C:\cargem-backups\vehicle-identity\second-copy.sh remove` (this one deletes the copied data).

**Waiting for the user** (ask these together)

1. (Answered on 30 December: the new lead page replaces the old one.)
2. Has the server's one-time Cazoo clean-up run? Remove the last lines of
   eBay emails ("Original Recipients", "CorrelationID") too?
3. FileMaker (step 4 of the vehicle plan): their word to start, a view-only account with Data API access, its password in the
   PC's `.env` and never in a document; and VehicleDataGlobal's written storage terms and MOT price.
4. Whether the server shows today's work, and whether Microsoft 365 sending is on there: the 48-hour review email reaches
   people only then.
5. Offered, not answered: the footers of Carwow emails and the extra lines of CarGurus; removing a deposit altogether; a restart
   setting in `compose.yml`; Docker Desktop starting at sign-in on the PC.

**Decided, not built. None of it starts before the user says so.**

- Autotrader live leads: Autotrader gives test deals and production access only with a working webhook, and allows polling only
  for the first load at go-live. Cargem has no receiver yet, and it needs a public https address. The user said not to
  develop it yet.
- Moving between dealerships: only the two named platform administrators, every move logged (`C-3`). It waits with V23.
- What is left of `MD-20` (a viewing report), `MD-21`, `MD-22` and `MD-23`.

**Stays as it is:** the 38 open leads of the test administrator (the user is testing, 12:17).

**Still open from yesterday's section below:** "Documents that are behind" (now also `ADR-148` to `ADR-151`), "Known faults and
limits" (the copy button in Previous enquiries is fixed since `c9acac4`), and all of "Before the public domain opens". Its questions
1 to 9 are answered.

### 2026-12-29 15:00: the Cazoo email clean-up, on the PC only

- `INT-R-50` now covers Cazoo (journal `2026-12-29-cazoo-email-text.md`), on branch `lead-rules-29dec`. All suites pass: 159 + 252 + 118.
  The one-time clean-up ran on the PC: 651 emails read again, 48 lead messages cleaned, each only shortened at its end.
- On 29 December the user chose "My PC only" (14:45); it goes to `main` on 30 December (13:24). The server needs its own one-time clean-up.
- Way back on the PC: images `cargem-backend-before-cazoo-text` and `cargem-frontend-before-cazoo-text`, and the dump
  `C:\cargem-backups\cargem-before-cazoo-text-20261229.dump`.

### 2026-12-29 12:55: history names and hot, warm, cold sorting, on the PC and on `main`

- `ADR-151` (`V22_49`): every step of a lead's history says who, in which role and at which site. The board also sorts Hot first,
  Warm first and Cold first (`ADR-149` point 5). On branch `lead-rules-29dec`. Pushed to `CRM` and
  `main` on both remotes at the user's yes (12:57). The server's update is not confirmed.
- Way back on the PC: images `cargem-backend-before-v22-49` and `cargem-frontend-before-v22-49` (rebuilt from `c9acac4`:
  the build replaced the running images before they were tagged; tag first), and the dump
  `C:\cargem-backups\cargem-before-v22-49-20261229.dump`.

### 2026-12-29 12:20: the eight answers are built, on the PC and on `main`

- Branch `lead-rules-29dec` in `.worktrees/crm-fixes`, from `d67f996`: `ADR-148` (Won and cash), `ADR-149` (hot, warm, cold),
  `ADR-150` (quiet leads, viewings within 48 hours, old review emails, the review email), `V22_46` to `V22_48`, and the logo.
  Pushed to `CRM` and `main` on both remotes at the user's yes (12:17). The server's update is not confirmed.
- Points 2 to 9 of the list below are answered (09:49). Dealership moves (`C-3`) are recorded, not built; they belong with V23.
- The server sends the 48-hour review's email, the PC does not (12:17). It reaches people once `M365_SEND_ENABLED` is true there.
- The 38 open leads of the test administrator stay as they are: the user is testing (12:17).
- Waiting for the user: whether the server shows the Theme switch and the light bars, and point 10's other offers.
- Way back on the PC: images `cargem-backend-before-v22-48` and `cargem-frontend-before-v22-48`, and the dump
  `C:\cargem-backups\cargem-before-v22-48-20261229.dump`.
- Journal: `2026-12-29-lead-rules.md`.

### 2026-12-29 09:45: yesterday's work is on `main`, six customer names corrected

- At the user's word (09:42) `CRM` and `main` went from `f2d532f` to `dc29843` on both remotes: colour schemes, dark mode, white
  plates, the deposit correction (`V22_45`) and yesterday's handoff. In the section below, point 1 and "not pushed" are settled.
- The six customers of point 10 are corrected on the PC's data, through the app, so each has a line in its change history (made
  by the test administrator). One had no email on record; the address from the name was filled in. Backup:
  `C:\cargem-backups\cargem-before-email-names-20261229.dump`. The server's own data was not looked at.
- Still to confirm with the user: that the server shows the Theme switch.
- Journal: `2026-12-29-push-and-names.md`.

### Position 2026-12-28 end of day (superseded by the 29 December section above)

The user closed the day at 16:52. Run `node scripts/session-start.mjs`, read this section, then
`docs/journal/2026-12-28-wrap-up.md`.

**Where everything is**

| Place | Version | State |
|---|---|---|
| `CRM` and `main`, both remotes | `f2d532f`, up to `V22_44` | GitHub's checks are green (15:42) |
| The server | `3f3ea40`, last confirmed 28 Dec 12:26 | It installs `main` by itself. Its step to `f2d532f` (database `V22.41` to `V22.44`) is **not confirmed**: ask the user whether its lead board shows arrow-shaped stage bars |
| The PC, port 8089 | `15b3c49`, branch `themes-and-deposits-28dec`, database `V22.45` | Colour schemes, dark mode and white number plates (`ADR-147`), deposit correction (`ADR-146`). **Not pushed: waits for the user's yes**, asked at 16:51 |
| `previous-design`, both remotes | `da5ea2c` | The look before 24 December |

- `themes-and-deposits-28dec` exists only on the PC (`.worktrees/crm-fixes`), directly on top of `main`; the end-of-day
  documents are its last commit. The resume script prints "unpushed none" for it. That is wrong: the script cannot count a
  branch that has no remote copy.
- It joins `deposit-correction-28dec` (`66b5234`, `V22_45`) and `colour-themes` (`1addd5d`, frontend only). Both start at
  `f2d532f`, so either can go out alone.
- Way back on the PC: images `cargem-backend-before-v22-45` and `cargem-frontend-before-v22-45`, and the dump
  `C:\cargem-backups\cargem-before-v22-45-20261228.dump`.
- The user's own folder stays on `feature/cloudflare-tunnel-deployment` (`aec46cb`, already in `main`). Its local `main` is
  behind and is theirs to pull.

**Waiting for the user's answer** (ask these together)

1. Push the deposit correction and the colour schemes to `CRM` and `main` on both remotes? The server then follows.
2. `C-1`: is the £99 alone enough of a deposit for Won? Proposed: no, it takes the £401 or more.
3. `C-2`: whoever moves a lead into Reserved / Deposit types the money, cash included (answered 13:54). Does cash typed that
   way also allow Won, or only cash that a Sales Manager entered?
4. `C-3`: may only the two named platform administrators move between dealerships? Proposed: yes.
5. `C-4`: two viewings of the same car within 48 hours: warn or refuse? Proposed: warn.
6. `C-5`: which emails held for review does the system clear by itself? Read as: those older than 7 days.
7. `C-6`: which days count as closed for the 48 business hours? Proposed: 2 working days, skipping closed days.
8. `MD-18`: the rules for hot, warm and cold, proposed there.
9. `Q-038`: when does a quiet lead get a nudge, and after how many is a manager told?
10. Offered, not answered:
    - correct the **six** customers whose name ends in "Email:" and an address (website enquiries of 16 to 24 December, on the
      PC's data; the cause is fixed by `ADR-142`). The old follow-ups offered with it need nothing there: no open booking is on
      a lost lead or with a former salesperson (counted 16:56);
    - lead emails: remove the footers of Cazoo, Carwow and eBay and the extra lines of CarGurus, and show a repeated Cazoo
      email only once;
    - remove a deposit altogether, for example one typed on the wrong lead: today it can only be corrected;
    - a restart setting in `compose.yml`: the one set by hand on the PC is lost whenever a container is made again.
11. For the user to do on the PC: Docker Desktop still does not start at sign-in (its setting was off at 16:53).

**Decided, not built. None of it starts before the user says so.** `MD-16` no Won without a deposit; `MD-07` the 48 hours as
business hours, with an email; `MD-18` hot, warm and cold from activity; `MD-19` review emails cleared by the system; `MD-20` a
record and report for viewings, and the 48-hour gap; `MD-21` Stripe decides payment and refund status; `MD-22` separation
between dealerships in the database (V23); `MD-23` narrower form pages, and the alerts in the bell.

**Documents that are behind**

- `PRODUCT_REQUIREMENTS` and `USER_STORIES` got corrections only today (`d5b799c`, 10:52: seven requirements, three stories);
  before that, 18 December. `TRACEABILITY_MATRIX` has not changed since 18 December.
- So the work of `ADR-132` to `ADR-147` has its rules in the module specifications, but no requirement, story or
  traceability row of its own. Neither have `MD-16…MD-23`.
- Not touched either: `PARITY_MATRIX` (7 December), `WORKFLOWS` (11 December), `TESTING_STRATEGY` (18 December).

**Known faults and limits**

- The copy button inside the Previous enquiries heading fails the accessibility test (since 24 December); `lead-flow` stops
  there, on its last line.
- The initials button has no name on a phone. The Inbox has no fixed order for two leads whose last messages carry the same
  time (`LeadConversationService.inbox`). The server logs a browser that leaves before its answer arrives as an unhandled
  error ("Broken pipe"): harmless, but it hides real ones.
- The theme choice is saved per browser, not per account.
- The new phone screens have not been tried on a real phone.
- The other medium findings of the 23 December code review are not done, and their list is not in the repository.
- Four worktrees are merged, clean and can go: `crm-lead-flow`, `main-merge`, `schedule`, `ui-redesign`.

**Before the public domain opens**

- Upgrade the out-of-date libraries: Spring Boot 3.5.16 is built (`ADR-166`, section above); Spring Boot 4 comes after it.
- ~~Check the hard-coded Docker address in `Caddyfile.tunnel`.~~ Gone since 31 December (`ADR-164`).
- Send the pages the `Content-Security-Policy` of `SECURITY_DESIGN` §5: only the API sends it, none of the Caddy files do. The
  start-up script in `index.html` first needs its hash or a file of its own.
- Make both repos private and give the server its own GitHub access.
- Disable the e2e test accounts on the PC and take their details out of the repos.
- Switch off the public JavaScript source map of the production build.
- Put git's `safe.directory` into the server setup guide and make `cargemctl` log a failed update: on 24 December updates
  were missed without a word.
- Make the final copy of the PC's data to the server, after removing the ten test leads of 24 December.

### 2026-12-28 afternoon: lead board stages and pop-ups, pushed to `main` (15:11)

- **Where things are.** `CRM` = `main` = `board-stages-28dec` on both remotes, at the user's word. The PC's 8089
  now runs the later version above. Whether the server has it is not confirmed (table above).
- **What is in it:** stage targets in clock hours, stage titles that open the list, the History timeline
  (`ADR-143`, `V22_42`); the stage order and its buttons (`ADR-144`, `V22_43`); the Review emails tab (`INT-R-51`); one forward
  arrow on the card, Mark lost on the lead, and the pop-ups for contact, deposit, viewing and handover (`ADR-145`,
  `V22_44`); the tighter card and the stage bars that point to the next stage (14:48, 14:51, frontend only).
- **Settled since:** `OD-STAGE-2` (`ADR-146`), and the notification count's contrast in dark mode (`ADR-147`). Open questions and
  small faults are in the end-of-day section above.
- **Browser tests, to save time:** a sign-in limit allows about 10 per account in 5 minutes, and a server restart clears it;
  `auth` and `admin` need an empty database, the `e2e` profile, the `BOOTSTRAP_ADMIN_*` values of `.env.example`, and then
  `must_change_password` and `totp_required` off for that administrator; `meeting-review` needs `E2E_PG_CONTAINER` and
  `E2E_PG_DB`; `chat-monitor` needs `chat` run first on the same database; clear `e2e.sales`' email address before repeating
  `crm`.
- Journals: `2026-12-28-stage-targets.md`, `2026-12-28-stage-details.md`, `2026-12-28-review-emails-tab.md`.

### 2026-12-28 morning: seven CRM fixes, live in `3f3ea40` (`ADR-142`)

- The board has no limit and leads are hidden one or several at a time; reopen after Won or Lost; a question before Won;
  follow-ups move with a reassigned lead and close with a lost one; one customer per email and phone, with forms that fill
  from the record; no customer named "Email:"; the diary search finds a phone as typed. No migration. Tests and results:
  `docs/journal/2026-12-28-crm-fixes.md`.
- Points 3 (the board limit) and 5 ("Email:") of the 24 Dec list below are done here. Records from before
  it are not changed (point 10 above).
- Pushed to `main` at the user's word (12:00), with the lead email text (`INT-R-50`).

### 2026-12-28: answers recorded; `MD-16…MD-23` are not to be built yet

- The user answered most open CRM questions (10:08 and 10:33): `MD-16…MD-23` and `MD-07`. **None of it is to be built until
  the user says so.** That part is documents only.
- Before building any of it, get answers to `C-1…C-6` at the end of `MANAGEMENT_DECISIONS.md`, and to the temperature
  thresholds in `MD-18`. New requirements and stories are still to be written for `MD-16…MD-23`.
- From the list below, item 6 is answered (`MD-23`). Item 5: the cause is an email with the next label on the same line as
  the name ("Name: Email: …", also after a real name), reproduced on a private copy, fixed by `ADR-142`.

### Position 2026-12-24 end of day: `e9282d7` live on the server (superseded 28 December)

Its journal: `docs/journal/2026-12-24-crm-fixes.md`.

- **Branches.** `CRM` and `main` = `e9282d7` on both remotes; the server auto-deployed it and the user confirmed it
  running (16:51). Database at `V22.41` (`V22_40` handover edit history, `V22_41` `diary.book_for_others`).
- **The look.** The new Cargem design (`ADR-141`) is live. The previous look is kept as branch `previous-design`
  (`da5ea2c`, today's features with the old look) on both remotes. `git revert -m 1 e9282d7` brings the old look back;
  the merge is frontend, docs and the design skill only, so the revert keeps the permission and the database.
- **The PC.** Port 8089 still runs `da5ea2c` (old look); 8091 runs the redesign as a separate container
  (`cargem-frontend-redesign`, built from `.worktrees/ui-redesign`). To bring 8089 to `e9282d7`: from
  `.worktrees/crm-fixes` (branch `crm-fixes-24dec` = `e9282d7`) run
  `docker compose --env-file ../../.env -f docker/compose.yml up --build -d frontend`, then remove the extra copy with
  `docker rm -f cargem-frontend-redesign`. The backend on 8089 is already at `V22.41`. Local `feat/m1-phase4` = `e9282d7`.
  The user's own folder stays on their branch `feature/cloudflare-tunnel-deployment` (`aec46cb`, pushed).
- **Built today** (all live): board draws 30 cards per stage as it scrolls and shares one load with Leads; each stage
  sorts on its own and opens longest-in-stage first; a dragged card lands where it is dropped until the next load;
  follow-ups in days; copy beside every registration; a handover is edited with a reason and every edit kept (`ADR-139`);
  moving a reserved lead back before Reserved / Deposit asks first; diary card buttons small, coloured, at the top;
  walk-in beside the Customer label; only reception and managers book for someone else (`ADR-140`); every page starts at
  the same gap from the menu and uses the full width; the new design (`ADR-141`).

**Still open on 24 December.** Superseded: what is left of this list is in the 28 December section at the top.
1. **Before the public domain opens:** upgrade the out-of-date libraries (`ADR-166`); ~~check the hard-coded Docker address in `Caddyfile.tunnel`~~ (gone, `ADR-164`); make both repos private and give the server its
   own GitHub access; disable the e2e test accounts on the PC and take their details out of the repo; make the final copy
   of the PC's data to the server.
2. **Autodeploy silently missed updates** on 24 Dec: git refused the app folder ("dubious ownership") and `cargemctl`
   exits without logging a failure. Fixed on the server with a system-wide git `safe.directory`; the server setup guide
   and `cargemctl` do not cover it yet (add the setting to setup, and make `cargemctl` log the failure).
3. The 23 Dec code review's medium findings are not done (among them the 500-card cap on `EP-LBC-001`).
4. The phone layout has not been confirmed on a real iPhone or Android.
5. One lead has "Email:" and the text after it saved in the customer's name (an intake parsing case); the user was asked
   whether to look into it and has not answered.
6. Unanswered client questions: form pages (Invite user and others) now stretch to the full width, offered to cap only the
   forms; the CARGUR source name; keep New Lead cards collapsed; arrival and assignment alerts into the bell; quiet
   sources on Leads into a bell.
7. Not checked by hand: dragging a reserved lead back (the arrow and the lead page were checked; drag uses the same check).
   Inbox rows have no copy button (the row is itself a button).
8. Test leads left on the PC's database by today's checks ("Reserve Back…", "Drag Test…", "Hana Edit…"); harmless, and the
   PC's data is still to be copied to the server (point 1), so tidy them first.
9. The production build serves a public JavaScript source map; consider switching it off.
10. Spare worktrees: `.worktrees/main-merge` (merged, can go), `.worktrees/ui-redesign` (merged, keep until 8091 is removed).


### Position 2026-12-24: CRM fixes on `crm-fixes-24dec` (`.worktrees/crm-fixes`), committed, not pushed

- The client's 09:34 list is built on `crm-fixes-24dec` = local `CRM` (`feat/m1-phase4`, with the unpushed `8072476`, `7774e2d`) + `origin/main` `1f5bbe8` + `e504f80` (board speed, per-stage sort, follow-ups in days, copy everywhere) + `a3b9dbc` (handover edits, `ADR-139`, `V22_40`, `EP-ACT-012`). Journal: `docs/journal/2026-12-24-crm-fixes.md`.
- The user's own folder `C:\cargem-platform` is on `feature/cloudflare-tunnel-deployment` `aec46cb`, pushed to both remotes at the user's yes (09:39); `main` is still `1f5bbe8` on both.
- The shared stack (8089) runs `crm-fixes-24dec`; the database is at `V22.40`.
- **Pushed 11:4x:** `CRM` and `main` = `bda09fc` on both remotes (CI passed). **Not pushed:** `b841695` (`ADR-140`, `V22_41`, only reception and managers book for someone else); the PC database is at `V22.41`.
- **Next:** on the user's word, push `crm-fixes-24dec` to `CRM` and `main` on both remotes.

### 0.000000000000000000000 Position 2026-12-22 morning: `crm-lead-flow` merged into `CRM` (user 09:06), shared stack rebuilt, not pushed

- At the user's yes (09:06) `crm-lead-flow` was rebased onto `CRM` `b6e6e93` (only CHANGELOG, HANDOFF and SESSION_JOURNAL
  conflicted; both sides kept; its own end-of-day handoff note dropped as superseded by this section; its flow entry
  renumbered 1.35) and `CRM` fast-forwarded to it: `ddcdbd7` several reservations on one car, `17c1967` the lead-page
  style commit. **Not pushed:** the user named only the merge.
- **Tested on the combined code:** backend `spotlessCheck test integrationTest securityTest` 131/191/108 passing; `tsc -b`,
  `eslint`, vitest 40/40; `doc-lint` clean; `e2e/reservation.spec.ts` passing on the rebuilt shared stack.
  `e2e/schedule.spec.ts` **fails at its axe check of the Diary** (line 108): closed entries (`.diary-entry.is-closed`,
  opacity 0.65) give muted text too little contrast. It shows on the shared database because it has closed calls on that
  day; the Schedule branch's own database had none. A Schedule fix, not caused by the merge; the steps after it did not run.
- **Shared stack** rebuilt from `CRM` at 09:1x: `V22_38` and `V22_39` applied (now `V22.39`); backup first:
  `C:\cargem-backups\cargem-before-v22-38-merge-crm-lead-flow-20261222.dump`. `e2e.reception` and friends seeded.
  `MAIL_MOCK_ENABLED` back to the `.env` value (false).

### 0.00000000000000000000 Position 2026-12-21 end of day: everything committed, Schedule (`ADR-137`, `ADR-138`) in `CRM`, nothing new pushed — start here on 22 December

The user closed the day at 16:57 (*"commit everything … update all the handoff docs for tomorrow"*). Start with
`node scripts/session-start.mjs`, then this section, then the journal `docs/journal/2026-12-21-wrap-up.md`.

**Branches, verified with git at the end of the day.**

- `feat/m1-phase4` (`CRM`) is ahead of `office/CRM` and `origin/CRM` (both `793bec5`, pushed 14:2x) by `859a92e`
  (CARGURUS shown as CARGUR on board cards, a smaller salesperson row) and the Schedule commits from `73bd6f5` to the
  end-of-day documentation commit. **Not pushed.** Earlier today `f10b60e` (board card show/hide; New Lead cards start
  collapsed, which the client is trialling) and `4336211` (Received-date filter, won/lost/today links, list Status filter,
  `EP-LBC-025`) were reported as unpushed: they are in `793bec5`, so they are already on both remotes.
- `crm-lead-flow` (tip `1f01f0e`) has three commits not in `CRM`: `72598df` several reservations on one car (`ADR-136`
  amended, user 15:29), `37fda34` days in stage beside £99 and Hide from board in the Actions box (client 15:45), and
  `1f01f0e` its own handoff. It was built on `e83642e`, before the `ADR-138` commits, so it now needs a merge (or a rebase),
  not a fast-forward; the likely conflicts are only in the session documents (HANDOFF, CHANGELOG, SESSION_JOURNAL).
  **Merged 22 Dec 09:1x, see above.**
- `schedule` is wholly in `CRM`; its worktree `.worktrees/schedule` can be removed.

**The shared local stack** (`localhost:8089`; backend 8080; database 55433) is at `V22_37`: it has neither Schedule
migration. Rebuilding it from `CRM` applies `V22_38` and `V22_39`, both additive.

**Schedule as built. Demonstrated (automated browser test `e2e/schedule.spec.ts`, on the branch's own backend and dev
server); backend 131 unit, 190 integration and 108 security tests passing.** One **Schedule** dialog (Meeting, Test drive,
Follow-up call, Vehicle handover, Task, Note) on the lead and the customer profile; bookings stay `crm_activities`. The
**Diary** (`/crm/diary`, `diary.use`) is for System Admin, Sales Manager, Sales Controller, Receptionist, and the new
**Logistics** and **Workshop** roles (no customer profile, no leads). **Customer arrived** alerts the person the booking is
with, the lead's salesperson and holders of `diary.arrival_alerts` (System Admin, Sales Controller), each acknowledging
their own. A note is a task in the diary; reception adds a walk-in customer while booking; a double-booked car warns.
13 roles, catalogue 53. Demo guide `docs/demos/SCHEDULE-GUIDE.md`; journal `docs/journal/2026-12-21-schedule.md`.

**Waiting on the user — ask these first:**

1. Push `CRM` to `office` and `origin`.
2. Rebuild the shared stack at `localhost:8089` from `CRM`.
3. Merge `crm-lead-flow` into `CRM`.
4. The board: keep "CARGUR" as the short name for CARGURUS, and keep New Lead cards collapsed?
5. Carried over: dropping `leads.primary_source_id` needs approval; on the first server deploy with `ADR-136`, run the
   reservation backfill once (the late-afternoon position below says how).

### 0.0000000000000000000 Position 2026-12-21 evening: Schedule and the shared Diary (`ADR-137`) on branch `schedule`

**Demonstrated (automated browser test `e2e/schedule.spec.ts`)** against the branch's own backend and dev server, not the
shared stack. One **Schedule** dialog (Meeting, Test drive, Follow-up call, Vehicle handover, Task, Note) on the lead and
the customer profile; bookings stay `crm_activities`; **Diary** (`/crm/diary`, `diary.use`) for reception and managers;
**Customer arrived** alerts the salesperson. `V22_38` (not yet applied to the shared local DB), `EP-ACT-006…011`,
catalogue 52. Open questions to the user: `OD-ACT-4…6`. Journal `docs/journal/2026-12-21-schedule.md`; demo guide
`docs/demos/SCHEDULE-GUIDE.md`.

### 0.00000000000000000 Position 2026-12-21 late afternoon: reservation emails (`ADR-136`, `V22_37`); `crm-lead-flow` merged into `CRM` and pushed to both remotes

**Demonstrated (automated browser test `e2e/reservation.spec.ts`, local Docker stack with manual upload on).** A
ClickDealer *"A customer made a reservation!"* email is recorded on the lead it lands on (`lead_reservations`), which
moves forward to Reserved / Deposit and shows a green **£99** beside IDD (under the name on the lead page); other open leads on that registration show
**Reserved elsewhere** and a notice. The **37 reservation emails received earlier were applied once** (user's approval
14:07) by `ReservationBackfill` (`RESERVATION_BACKFILL_ENABLED=true` for one start, now off): 34 open leads moved to
Reserved / Deposit, 3 lost leads stay lost. On a server, run it once after deploying this release. Local DB at **V22.37**.
**Merged:** at the user's request (14:07) `crm-lead-flow` (`ADR-133…136`) was merged into `feat/m1-phase4` (a
fast-forward) and pushed as `CRM` to `origin` and `office`, together with today's earlier unpushed `CRM` commits (AA Cars
emails, board card toggle, leads by date, lead API gateway). The branch and its worktree remain; nothing else is on them.
The local stack's `MAIL_MOCK_ENABLED` is back to the user's `.env` value. Journal:
`docs/journal/2026-12-21-reservation-marker.md`; demo guide `docs/demos/RESERVATION-MARKER-GUIDE.md`.

### 0.0000000000000000 Position 2026-12-21 afternoon: the client's lead flow (`ADR-135`) on branch `crm-lead-flow`, committed, not pushed, not merged

**Demonstrated (automated browser tests `e2e/lead-registrations.spec.ts`, `e2e/lead-flow.spec.ts`, local Docker stack).**
The work is on branch `crm-lead-flow` (worktree `.worktrees/crm-lead-flow`), which also carries `ADR-133`/`ADR-134`
from the morning; `feat/m1-phase4` (remote `CRM`) does not have them. Merge into `CRM` only when the user says so.
`ADR-135` supersedes `ADR-133`: a known customer's enquiry joins their open lead on every channel; a new lead opens on
the same profile only after a win or a loss, and the earlier enquiries are read from it (`EP-LBC-028`); the source a
lead came in on is its primary source. `leads.primary_source_id` is unused (dropping it needs approval). Local DB at
**V22.36**; `V22_37` is reserved for this branch. Journal: `docs/journal/2026-12-21-lead-flow.md`.

### 0.000000000000000 Position 2026-12-21: returning customers and several registrations (`ADR-133`, `ADR-134`, `V22_36`), committed, not pushed

**Demonstrated (automated browser test `e2e/lead-registrations.spec.ts`):** a known customer's email about a new car or
from a new source opens a new lead on the same profile; an open lead takes more registrations and the primary
registration and source are chosen; the sales reports credit the primary source. Local DB at **V22.36**. Journal:
`docs/journal/2026-12-21-returning-customers.md`.

### 0.00000000000000 Position 2026-12-21: AA Cars emails and the lead API gateway (G1, G2), committed, not pushed

**AA Cars** lead emails are read by the email intake (`AACARS_LEAD`, journal `2026-12-21-aa-cars-email-parser.md`).
**Lead API gateway** (`ADR-132`, journal `2026-12-21-lead-api-gateway-build.md`): `/settings/integrations/gateway`
pulls Autotrader deals (sandbox while `AUTOTRADER_ENV=sandbox`) into the same lead capture as every other channel; each
deal once, later changes noted on its lead only. Scheduled fetching is off until `AUTOTRADER_POLL_ENABLED=true`; Poll
now works. Authenticated against the real Autotrader sandbox, which has **no deals yet**. Local DB at **V22.35**.
**Start the stack with `docker compose -f docker/compose.yml --env-file .env up -d`**: without `--env-file` every
M365/Autotrader setting is blank. **Next:** sandbox test deals from Autotrader, then G3 CarGurus ADF push or G4 deal
webhooks (owner's choice). Nothing pushed.

### 0.0000000000000 Position 2026-12-18 end of day: everything pushed; Monday is catch-up and open items

**All of today's work is on `CRM` in both remotes** (owner's instruction 16:52). Built today: internal chat with a
formatted message box and photo/PDF attachments compressed in the browser (`ADR-125…127`, `ADR-131`, `V22_30`,
`V22_33`); the Customers list (`ADR-128`, `V22_31`); board card and lead page restyles after the client's examples;
registrations without a space; "New leads today" counts customers; IDD/finance markers on cards and signed PDFs kept
with the customer (`ADR-130`, `V22_32`); staff email as their own Microsoft 365 mailbox (`ADR-129`); the Windows server
deployment guide and scripts in `docs/deployment/`. Local DB at **V22.33**.

**Monday:** run `node scripts/session-start.mjs`, then read `docs/journal/2026-12-18-end-of-day.md`; it lists the
open items: Mail.Send (M365 §6b), ID retention, dealership phone, IDD wording, WhatsApp credentials, AA sample,
chat decisions `OD-CHAT-1…5`, `V23` and merging `CRM` into `main` (each needs approval), and repository visibility.

### 0.000000000000 Position 2026-12-18: Customers list (`ADR-128`, `V22_31`), committed, not pushed

**Demonstrated (automated browser test `e2e/customers.spec.ts`):** a Customers menu and `/crm/customers` for System
Admin and Sales Manager (`customers.directory`): name, address, phones, email, registrations, lead sources, leads,
source filter, search, sort, paging; the customer page's leads show who has them and the outcome. Local DB at
**V22.31**. Journal: `docs/journal/2026-12-18-customers-list.md`.

### 0.00000000000 Position 2026-12-18 09:45: internal chat built (`ADR-125…127`, `V22_30`), committed, not pushed

Private and group chat at `/chat` for every role; groups created by System Admin, Sales Manager and Controller;
messages permanent (database triggers); unread badge; history by day; nightly archive index; read-only, audited
monitoring for the System Administrator at `/admin/chat-monitor`. Catalog 50 codes. Checks: backend 117/153/102 all
passing; vitest 33/33; Playwright `chat.spec` and `chat-monitor.spec` passing (run one at a time; they wait for a new
TOTP step between the two accounts). Local DB at **V22.30** (backup `C:\cargem-backups\cargem-before-chat-20261218.dump`).
Test admin for local only: `node e2e/support/seed-e2e-admin.mjs` (e2e.admin). **Waiting on the owner:** `OD-CHAT-1…5`
in [M-CHAT §7](../product/modules/M-CHAT.md), and an instruction to push. Journal: `docs/journal/2026-12-18-internal-chat.md`.

### 0.0000000000 Position 2026-12-17 end of day: everything pushed; tomorrow is CRM features and bug fixes

**All of today's work is on `CRM` in both remotes** (owner's instruction 16:49). Four threads worked today: CRM fixes
(Handover stage, Mark lost on board cards, Finance emails, postcode lookup, date filters, New enquiry dialog with full
customer details, source drop-downs), sales executives on the lead page (`ADR-115`), the management meeting work and
board restyle with Activities, Inbox and new reports (`ADR-116…119`), and customer documents phases 1–4 (`ADR-120…124`).
Checks on the combined branch: backend 117/143/95 all passing, vitest 30/30, doc-lint clean, ten browser specs passing
one at a time. Local DB at **V22.29**. Local `.env`: `MAIL_MOCK_ENABLED=false` (hand upload off, client 11:44) and
`EASYPOSTCODES_API_KEY` set.

**Tomorrow:** the owner brings new CRM features and bug reports. Start with `node scripts/session-start.mjs`, then
`docs/journal/2026-12-17-end-of-day.md`.

**Waiting on the owner:** ID retention period (`OD-CDOC-5`; nothing deleted until decided); the dealership phone
number for templates (`OD-CDOC-9`); the approved IDD wording (still a draft); WhatsApp credentials (`OD-INT-7`); an
AA Cars sample lead email. **Not built yet:** My Day alerts for signatures and uploads. **Needs its own approval:**
`V23` row-level security (`TQ-7` roles) and merging `CRM` into `main`.

**Testing tip:** run Playwright specs one at a time, re-seed with `node e2e/support/seed-e2e-user.mjs` first and wait
about 30 s between sign-ins; all at once they fail at sign-in.

### 0.000000000 Position 2026-12-17 16:40: customer documents Phases 3 and 4 (`ADR-123`, `ADR-124`)

**Implemented and tested (automated):** reservation, deposit and collection documents issued from the lead and signed
online; send again; staff copy with evidence; nightly expiry; the profile's document centre; document requests, the
customer upload page `/u/:token`, review (accept, reject with reason, re-classify) and the two ID permissions
(`V22_28`, `V22_29`). Browser flow `e2e/documents-uploads.spec.ts` passes. Local DB at **V22.29**. Not yet shown to
the client: guide `docs/demos/DOCUMENTS-PHASE-3-4-GUIDE.md`. Open: `OD-CDOC-5` retention, `OD-CDOC-9`, My Day entries.
Journal: `docs/journal/2026-12-17-customer-documents-phase3-4.md`.

### 0.00000000 Position 2026-12-17 11:20: management meeting requirements, sidebar, dashboard (`ADR-116…119`)

**Demonstrated (automated browser test `e2e/meeting-review.spec.ts`):** the 48-hour review (`MD-07` approved, `ADR-118`,
`EP-LBC-021/022`, `V22_24`): leads held 48 clock hours without reaching Reserved / Deposit are listed for `crm.assign_lead`
holders on My day and the dashboard, never reassigned; complete assignment history with the first assignment, actor role
and site (`ADR-116`, `V22_22`, `EP-CUST-007`); customer creation site and creator (`ADR-117`, `V22_23`); collapsible icon
sidebar and a dashboard on real data (`ADR-119`). Backend 110/138/70, vitest 30/30. Local DB at **V22.24**. Controllers
keep reassignment (client 10:48, `MD-02`). Recorded, not built: invoicing by customer and vehicle-based site routing
(`MD-15`). **Next:** restyle the board, then an activities timeline, an inbox (WhatsApp clearly not connected,
`OD-INT-7`) and reports, after the client's screenshots. Journal: `docs/journal/2026-12-17-meeting-requirements-dashboard.md`.

### 0.0000000 Position 2026-12-17: sales executives on the lead page (client 09:18, `ADR-115`)

**Demonstrated (automated browser test `e2e/sales-exec.spec.ts`):** the lead page's Actions card (Move stage, Mark lost) for `crm.move_lead`; a Sales
Executive fills in **blank** customer details only (`customers.manage` on `EP-CUST-003/004`, server-enforced) and gives
a lead with no phone or email its customer (`EP-LBC-020`). No migration. Journal:
`docs/journal/2026-12-17-sales-exec-lead-page.md`, which lists what still has to run.

### 0.000000 Position 2026-12-17: client fixes of 09:12

**Implemented and tested (automated):** Handover lead stage between Reserved / Deposit and Won (`ADR-112`, `V22_20`),
Mark lost on board cards, Duplicate lost reason (`V22_19`) with the 10 duplicate email leads closed, Finance emails tab
(`ADR-113`, `V22_21`), EasyPostcodes postcode lookup in the customer form (`ADR-114`, `EP-ADDR-001`). The lookup works
only once `EASYPOSTCODES_API_KEY` is in `.env`; until then it says so and the address is typed. Local DB at **V22.21**.
Journal: `docs/journal/2026-12-17-crm-fixes.md`.

### 0.00000 Position 2026-12-16: M1 closed, M2 under way (branch `feat/m1-phase4`, pushed as `CRM` up to 2026-12-15)

M1 demo gate passed (`scripts/verify-m1.mjs` 13/13, `docs/demos/M1-DEMO.md`). **M2, "CRM automatic assignment and
daily work"** (agreed with the client 09:04): phase 2 automatic assignment **built and tested** (`ADR-103`, `V22_11`,
`EP-LBC-011…013`, guide `M2-PHASE-2-GUIDE.md`). Client changes of 09:25 **demonstrated by automated browser test**:
customer editing and several phones and emails (`ADR-104`, `customers.edit_details`), per-person default Leads view
(`ADR-105`), registration and source highlights; guide `M2-CLIENT-CHANGES-GUIDE.md`; backend 261/261. Local DB at
**V22.15**. Phases 3 and 4 **demonstrated by automated browser test**: follow-ups with in-app reminders and My day
(`ADR-106`), quiet lead-source warning (`ADR-107`); guide `M2-PHASE-3-4-GUIDE.md`. **Sales performance and analytics** (client brief 10:19, `ADR-108`,
`EP-CRPT-001…005`, `/crm/reports`) **demonstrated by automated browser test**; guide `M2-SALES-PERFORMANCE-GUIDE.md`;
open `OD-013` (manager scope), `OD-014` (teams). Source weights editable on the Lead sources table (`EP-LBC-019`,
`ADR-053`); one shared drop-down style. Customer profile changes shown in the lead History and on the customer page
(`EP-CUST-006`, read from the existing audit rows). Email review (`ADR-109`): known lead senders read by labelled
fields, Cazoo/Carwow sources (`V22_16`), Delete and Add as lead for managers and controllers, 30 per page. Teams and
staff leave (`ADR-110`): Teams and Staff leave pages, own leave on My profile, Won leads by team chart, automatic
assignment skips people on leave. Next: the client's further changes. Blocked, not today: viewings
(`Q-074`), reservations and deposits (`BD-001/003/004/008`), invoices (`OD-002`). Microsoft 365 waits on the client's
Exchange permission. Journal: `docs/journal/2026-12-16-m2-start.md`.

### 0.0000 Position 2026-12-15 evening — M1 phases 1–5 built, plus the client's phase 5 corrections

**Code.** Local, **unpushed** branches, each built on the last: `feat/m1-phase1` → `phase2` → `phase3` → `feat/m1-phase4`
(which also carries phase 5 and the corrections). `main` = `500af29` on both remotes is still the planning set.
Pushing and pull requests wait for the user's word. Last full run: backend **229/229** (`--rerun-tasks`), vitest 15/15,
Playwright `e2e/crm.spec.ts` 1/1 with axe on every CRM screen. The older `admin.spec.ts`/`auth.spec.ts` still sign in
without an authenticator code and are not run (known, to update).

**Local stack.** `docker compose --env-file .env -f docker/compose.yml up --build -d` → app http://localhost:8089, API
:8080, Mailpit http://localhost:8025 (all local outgoing mail lands there, `application-local.yml`). Database at
**V22.10**. Accounts (local only, made by SQL, no `USER_CREATED` audit rows): `admin` (System Admin; the user's own
password and authenticator), `e2e.sales` (Sales Manager, for the browser test; reset with
`node frontend/e2e/support/seed-e2e-user.mjs`), Sales Executives `sales.jordan`, `sales.priya`, `sales.tom` (temporary
passwords in git-ignored `.tools/sales-test-accounts.txt`).

**What the client asked at 14:43 and what was done (`ADR-099`).** Won leads stay on the board (it was a bug: the
board query showed open leads only); managers hide/show a lead (`EP-LBC-008`, `V22_9`); list filters and newest
first; whole board card opens the lead; lead page re-laid out (Actions for assigners; Enquiry; Sources | Other
enquiries; History | Communication); comment box, Send email (from the salesperson's own address, after commit, to
Mailpit locally), Send SMS / WhatsApp (recorded, **not sent**: no provider, `OD-INT-7`); **My profile** `/account`
for everyone with own email (`EP-AUTH-015`) and change password. Guide: `docs/demos/M1-PHASE-5-CORRECTIONS-GUIDE.md`.
At 15:20 the client asked for a text editor in the email box, buttons side by side and 5px between rows: done
(`ADR-100`: formatting markup, toolbar editor, server-escaped HTML email; `--space-row` token).
At 15:34 the Controller role was renamed **Sales Controller, `SALES_CONTROLLER`** (`ADR-101`, `V22_10`; same row,
grants and holders). Database now at **V22.10**.
At 15:46 the client supplied Microsoft 365 app values in `.env` and asked for automatic reading of
`sales@cargem.co.uk` every 10 minutes beside manual upload: **built** (`ADR-102`, `EP-MAIL-005/006`, setup and
operation in `docs/engineering/M365_MAILBOX_SETUP.md`). **First live check failed at Microsoft sign-in**: the tenant
ID is not a known tenant (AADSTS90002) and, tried with the domain instead, the secret is refused (AADSTS7000215). The
client must correct `M365_TENANT_ID` and `M365_CLIENT_SECRET` (the secret's *Value*), then restrict the app to the
one mailbox (guide §3). Live reading is therefore **not yet demonstrated**.
**17:08 update:** tenant ID and secret now correct (sign-in succeeds); the mailbox returns 403 until the client's
admin completes guide §3 (Exchange RBAC for Applications). Work is on branch `CRM`; resume there.

**Open with the user.** SMS/WhatsApp provider (`OD-INT-7`); whether a Sales Executive should mark lost from the lead
page (the new layout gives Actions to assigners only); `CARWOW`/`CAZOO` lead
sources; an AA Cars sample; the duplicate `INT-R-33…42` IDs; pushing the branches.

#### Module map: what is built and how it connects

Only the modules below have code. Everything else in `AGENTS` §5 (inventory, procurement, sales, finance, workshop,
documents, ai, hr, dashboard, reporting) is **specified only**. Cross-module calls go through `api` packages
(`ModuleBoundaryTest`).

| Module | Owns (tables) | Endpoints | Screens | Calls |
|---|---|---|---|---|
| `platform` | `system_settings` (`dealerships` and `sites` are seed tables read by SQL from `identity`; no entity yet) | `EP-META`, settings | — | — (exposes `EmailPort`, `SettingsPort`, errors, tenancy) |
| `identity` | `users`, `roles`, `permissions`, `role_permissions`, `user_roles`, `dealership_memberships`, tokens, `user_profiles` | `EP-AUTH-001…015`, users, roles | login, account set-up (QR), users, roles, **My profile** | `platform`, `audit`; exposes `IdentityPort` (current user, names, staff with a permission, `emailOf`) |
| `audit` | `audit_logs` (append-only) | — | — | exposes `AuditPort`; every module writes through it |
| `crm` | `leads`, `customers`, `lead_messages`, `lead_stage_history`, `lead_assignments`, `lead_source_touches`, `pipeline_stages`, `lead_sources`, `lost_reasons`, intake and API-client tables | `EP-LBC-001…010`, `EP-CUST`, partner intake `/api/v1/integration/**` | `/crm/leads` list + board, lead page, new enquiry, customer page | `identity` (`IdentityPort`), `platform` (`EmailPort` for lead email, after commit via `LeadEmailSender`), `audit`; exposes `LeadCapturePort` |
| `integration` | `integration_connectors`, `integration_ingestion` | `EP-MAIL-001…006` | `/settings/integrations/email` (Email intake, mailbox card) | `crm` through `LeadCapturePort` (one capture path for staff, partner API, manual upload and the Microsoft 365 reader); Microsoft Graph over HTTPS (`ADR-102`) |

**Flows that cross modules.** (1) Lead email (uploaded, or read from Microsoft 365 every 10 minutes by `MailboxReader` acting as a connector
principal for its dealership) → `integration` parses → `LeadCapturePort` → `crm` capture (match customer,
attach or create lead, source touch). (2) Lead page email → `crm` stores `QUEUED` → after commit `EmailPort.sendAs` →
`SENT`/`FAILED` on the message. (3) Every lead read and write is scoped by `crm.assign_lead` ("sees all") or "own
leads", and by dealership (Hibernate `@TenantId`; native SQL filters `dealership_id`). (4) Names on leads come only
from `IdentityPort.displayNames` inside the dealership.

**Where each fact lives.** Endpoints: `API_SPECIFICATION` §2.7d (`EP-LBC`), §2.7e (`EP-MAIL`), auth table. Tables:
`ERD` §6a.2, §6b.5. Screens: `UI_UX_SPECIFICATION` §11.1. Decisions: `ADR-096…099`. Journal:
`docs/journal/2026-12-15-day-start.md` (every phase and correction, with test results).

### 0.000 Position 2026-12-15 11:20 — milestone M1 phases 1–4 built

**Update phase 5 (afternoon).** M1 phase 5 built on `feat/m1-phase4` (local, unpushed): lead board, lead actions and
history with names, customer page, `EP-LBC-007`, generated client (`ADR-098`), Playwright CRM test with axe. §2.7d IDs
renamed `EP-LBC` (clashed with §2.7b). Guide: `docs/demos/M1-PHASE-5-GUIDE.md`. Test totals are in the journal's phase 5
completion report. QR code done (`ADR-097`). **Next:** the user tests phases 1–5; pushing waits for their word.

**Update 13:00.** The user's test found forwarded emails sent to review; fixed (forwards read from the original;
detail and retry, `EP-MAIL-003/004`), plus button, checkbox and title fixes. **215/215** backend. QR code for the
authenticator waits on the user approving the `qrcode-generator` dependency.

**Update 11:20.** `feat/m1-phase4` (built on phase 3, local, unpushed): email lead intake through a test mailbox
(`EP-MAIL`, `V22_8`), nine sender formats, E.164 phone matching (`INT-R-45`). Full run **210/210** backend
(`--rerun-tasks`), frontend clean; local stack at **V22.8** with the test mailbox on. Guide:
`docs/demos/M1-PHASE-4-GUIDE.md`. **Next:** phase 5, Ocean Teal CRM screens (board, generated client, Playwright).
Open with the user: add `CARWOW` and `CAZOO` lead sources?; an AA Cars sample; the duplicate `INT-R-33…42` IDs in
`M-INTEGRATION` need a renumbering decision. The paragraph below is the 11:00 position.


`main` = `500af29` on both remotes (the planning set). Development is on **local, unpushed** branches, each built on the
last: `feat/m1-phase1` (CI, Invite user, account set-up screens), `feat/m1-phase2` (role protection with
`platform.roles.manage`, pending membership, D-017), `feat/m1-phase3` (CRM lead model, MD-14). Pushing and merging
wait for the user's instruction. Last full run on phase 3: **184/184** backend (`--rerun-tasks`), frontend clean.
Local stack at **V22.7** on http://localhost:8089; only the `admin` account exists. The user has the guides
`docs/demos/M1-PHASE-1-GUIDE.md` to `M1-PHASE-3-GUIDE.md` and has not yet reported results. Detail: the
[2026-12-15 journal](../journal/2026-12-15-day-start.md). **Next:** phase 4, email parsing on anonymised fixtures.

### 0.00 Start here on 2026-12-15 (written at the end of 2026-12-14)

**Where we stopped.** Branch `docs/rebaseline`, pushed to both remotes (`origin` = ashikur-rahman/cargem, `office` =
cargem/cargem). **Not merged to `main`.** Built and tested today: tenancy `V20`, `V21`, `V21_1`, `V22`, `V22_1`, `V22_2`;
the `D-015` sign-in lockout fix; the one-time platform bootstrap (`BOOTSTRAP_PLATFORM_ADMINS=ashikur,rabbani`, MD-13). Last full
run: unit 73/73, integration 41/41, security 51/51, `doc-lint` green. Applied **only to throwaway databases**.

**Answered today, not yet built:** `Q-073` (lead → deal at zero balance), `Q-080` (one deal per lead; a second
purchase needs a new lead), `Q-077` + `Q-081` (automatic assignment: exact source weight sets the order, equal
weights round-robin across sales staff who are working today, not on holiday and under a configurable open-lead cap,
default 15; with nobody eligible, leads wait and are re-checked every 10 minutes; the existing on/off setting stops
it). Recorded in `CLARIFICATION_REGISTER` and `MANAGEMENT_DECISIONS` `MD-06`.

**Left to do, in order** (detail: [READINESS_BEFORE_DEVELOPMENT_2026-12-14](./READINESS_BEFORE_DEVELOPMENT_2026-12-14.md)):

1. User reviews and merges `docs/rebaseline` into `main`.
2. **Done 2026-12-15 09:13:** local `docker_pgdata` backed up to `C:\cargem-backups\cargem-before-v20-2026-12-15.dump`.
   It was **empty** (no tables, never migrated), so starting the app applies V1–V22_2 from scratch; nothing to lose.
3. Create the `ashikur` and `rabbani` accounts (MD-13) so the platform bootstrap can fire.
   Merge waits until the docs are clear, just before CRM and user-access development (user, 2026-12-15 09:12).
4. Browser walkthrough of the tenancy change with a guide in `docs/demos/` (demo gate, `AGENTS` §8b).
5. Enforce `TQ-8` (dealership admins cannot edit global roles) before any second dealership exists.
6. **Feature development (planned for 2026-12-15): CRM core (Phase 2)** on the unblocked parts: manual assignment,
   lead detail, notes and activities, customers; fix `D-017` (lead creation audited as `USER_UPDATED`) first.
   Lead → deal conversion and the lead–vehicle link can now be designed from `Q-073`/`Q-080`.

**Blocked or not authorised:** automatic assignment also needs HR rota and holiday data, which do not exist yet;
`V23` row-level security (needs `TQ-7` owner/app database roles and its own approval); platform APIs and screens;
activity capture (`MD-10`, the user names trigger points); `MD-07` 48-hour review (`Q-079` open). Still open for the
user: `Q-074`, `Q-075`, `Q-079`, `Q-027` (blocked), `Q-065` (deferred), `Q-050`.

### 0.0 Baseline verified 2026-12-14 — read this before anything below

[The 2026-12-14 journal](../journal/2026-12-14-baseline-verification.md) is the current position. **Measured,
executed:** Flyway `V1–V19` apply to a clean PostgreSQL 16 (`V19` included); `./gradlew test` **71/71**;
`./gradlew securityTest` **26/26**; `./gradlew integrationTest` **0 tests — empty suite, not a pass** (`D-011`);
frontend build clean, `npm test` **13/13**, lint clean. The "88 backend tests" below is superseded.

**The application did not start against PostgreSQL before this session** — three boot defects (`D-007` CHAR
mapping, `D-008` missing `IdentityPort` implementation, `D-009` stale JPQL) plus stale security fixtures
(`D-010`). All fixed; see `DEFECT_REGISTER`.

**Machine note:** on Docker Engine 29, Testcontainers 1.21.0 needs `%USERPROFILE%\.docker-java.properties` with
`api.version=1.44` (`D-012`). Without it every `@SpringBootTest` fails with "Could not find a valid Docker
environment".

**Phase 1 slice 1 done (same day):** `CONTROLLER` (10 codes) and `RECEPTIONIST` (3 codes) seeded by `V19_1`
(`ADR-093`), existing §14 codes only — `users.manage_salespeople` and `crm.book_appointment` are still not
created. `PermissionMatrixTest` covers both roles' grants and refusals; `securityTest` **31/31**. It also caught
`D-013` (lead creation 500 since `V19`), now fixed. Tenancy keeps `V20–V23`.

**Tenancy design review written (same day, analysis only):**
[TENANCY_DESIGN_REVIEW_2026-12-14](./TENANCY_DESIGN_REVIEW_2026-12-14.md). Key findings: the app connects as a
superuser, so RLS needs separate owner/app roles (`TQ-7`); `set_config(…, true)` in `doBegin` is pool-safe
(tested); plain FKs cross tenants, so child tables need composite FKs.

**Revision 2 (same day):** direction received on `TQ-1` (multi-membership), `TQ-2` (dealership roles, separate site access), `TQ-12` (`dealership_id`), `TQ-4a` (default site Rainham, configurable; yard mapping to come from the user). Ten questions remain open and five are new (`TQ-14…18`); see the review §9.

**Revision 3 (same day):** site = vehicle position with per-site lat/long/radius; leads backfill to Rainham; codes confirmed; current users all sites. **Revision 4 (13:06):** `TQ-1R` resolved — one dealership per user, many sites per dealership.

**Revision 5 (13:13):** `MD-08` approved — platform authority separate from dealership RBAC; `ADR-094` proposed (own catalogue + per-person assignments); review §11.

**Revision 6 (13:19):** `TQ-22` approved (eight platform codes); `TQ-20` answered (Gulam Rabbani, Ashikur Rahman). Nothing but final approval blocks V20.

**V20 implemented and tested (2026-12-14, `MD-09`).** `V20__tenancy_foundation.sql`: dealerships, sites, memberships, site access, support grants, platform catalogue and assignments; Cargem + four sites, Rainham default; existing users → one Cargem membership, `ALL` sites, status-validated. Tests: integrationTest 18/18, test 71/71, securityTest 31/31, build green. Applied only to throwaway databases. **Not demonstrated** in a browser — nothing user-facing changed.

**V21 + V21_1 implemented and tested (2026-12-14 14:22 authorisation).** `dealership_id` on 24 existing tables with a transitional Cargem default (no row rewrite); `leads.site_id` (Rainham default), `vehicles.current_site_id`, `stock_locations.site_id` (NULL); `audit_logs.support_grant_id`; memberships for users created after V20; `user_activity_log` (partitioned, storage only, `MD-10`). Tests: integrationTest 27/27, test 71/71, securityTest 31/31, build green. Throwaway databases only.

**V22 + V22_1 implemented and tested (approved 2026-12-14 15:08, `ADR-096`).** Every `dealership_id` is required with no default (audit and activity log excepted); composite keys keep child rows and person references inside one dealership; codes, stock ids, registrations and VINs are unique per dealership; `user_roles` and `numbering_sequences` keyed by dealership; all sessions ended. The principal carries the dealership; permissions come only from roles in an `ACTIVE` membership of an active dealership (else sign-in refused, reason `NO_ACTIVE_MEMBERSHIP`); CRM entities scoped by Hibernate `@TenantId`; user administration and recovery limited to the administrator's dealership. Yard areas: Forecourt (Rainham), Prep Site B (Beckton), Prep Site A (Canning Town), Storage Site (Thames). Tests: unit 73/73, integration 41/41, security 46/46, build and doc-lint green. Throwaway databases only; **not demonstrated, not deployed**. Defects: `D-015` (refused sign-ins rolled back, lockout inert; **open, fix awaits approval**), `D-016` (partner intake always 500; fixed), `D-017` (lead creation audit action; open). The ERD's duplicated block from the V21 edit is repaired.

**D-015 fixed, V22_2, platform bootstrap (approved 2026-12-14 16:00).** Refused sign-ins are now recorded and lock the account after five. `V22_2` retires the four `V12` placeholder yard areas (inactive, rows kept). `BOOTSTRAP_PLATFORM_ADMINS=ashikur,rabbani`, MD-13 gives both `platform.admin.manage` once at start-up when both accounts exist and are active (`PlatformBootstrapService`); it confers nothing usable until platform permissions reach the principal and platform APIs exist. Tests: unit 73/73, integration 41/41, security 51/51; doc-lint green. Branch `docs/rebaseline` pushed to both remotes (`origin`, `office`); **not merged to `main`, not deployed, no real database migrated**.

**`Q-073` and `Q-077` answered 16:33** (recorded in `CLARIFICATION_REGISTER`, `MD-06`); follow-ups `Q-080`, `Q-081` answered 16:41. Automatic assignment needs HR rota and holiday data, not yet built.

**Next action:** follow [READINESS_BEFORE_DEVELOPMENT_2026-12-14](./READINESS_BEFORE_DEVELOPMENT_2026-12-14.md) §6. Warning: starting the app from this branch against the local `docker_pgdata` database applies V20–V22_2 automatically; back it up first. Not authorised: V23 (RLS; needs `TQ-7`), platform APIs, activity capture. `TQ-8` must be enforced before a second dealership is created.
authentication/authorisation changes, applying migrations.
