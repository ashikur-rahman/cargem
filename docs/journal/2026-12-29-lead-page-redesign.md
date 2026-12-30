# Session 2026-12-29 — The lead page as a workspace

> **Goal:** redesign the lead page after the user's picture (14:54), on its own branch, without losing anything it did.
> **Status:** built and tested on `feature/redesign-lead-insider-page`, from `main` `9f3c9dd`. On the PC since 16:49 at
> `localhost:8091`, beside 8089 (user's yes, 16:46). Accepted for `main` and 8089 on 2026-12-30 (user, 13:24).

## 1. Requested

The user's words: *"closely follow the reference layout, significantly improve usability, and retain every existing capability
without regression"*; a separate branch; an audit before any change; no change to the database, the server or its API; tests,
screenshots and documentation; *"Do not merge into any other branch or deploy without approval."*

## 2. Inspected first (`AGENTS.md` §1a)

- The old `LeadPage` with every component, query, permission and pop-up it used: 18 groups of functions, listed with their new
  place in [LEAD-PAGE-GUIDE](../demos/LEAD-PAGE-GUIDE.md) section 1.
- **Exists and works**, so it is moved, not rewritten: the stage pop-ups, lost, reopen, hide and assign, temperature, the schedule
  dialog and card, customer documents and finance, deposit correction, registrations, earlier enquiries, the email editor.
- **Partly there:** messages and history in two places; the board has the order that *Next lead* needs, and the site.
- **Absent:** an AI assistant, quotes, tags, voice notes, editing of notes, WhatsApp and SMS sending, a car's make, year and photo.
  Not imitated (`ADR-158` point 5).

## 3. Changed

Front end only. `git diff main -- backend` is empty; no dependency, endpoint, permission or migration.

- **Page:** `LeadPage` is the frame; its parts are in `features/crm/components/lead/`. `LeadActions` and `LeadOverview` are gone:
  the pills and the tabs do their work. `PreviousEnquiries` is `lead/OtherEnquiries`.
- **Logic with its own tests:** `leadTimeline` (one order for everything), `leadTrail` (previous and next lead), `logCall` (`ACT-R-25`),
  `history` (moved out of the page).
- **Shared pieces:** `components/ui/Tabs`, `PillMenu`, `LongText`; `lib/useMedia`; `MessageTimeline`, `ComposeDialog`, `StageList` and
  `SendStatusBadge`, taken out of the components they were part of, so the Inbox and the lead page use the same ones.
- **Styles:** `styles/lead.css`. The rules of the old page are out of `crm.css`, `phone.css` and `temperature.css`.
- **Leads list and board** pass the order they show to the lead they open.
- **A fault from before, fixed:** an email closed without sending stayed in memory while the form looked empty, so the next email to
  the same customer could have carried the old text. The Inbox had it too.

## 4. Tested

- Baseline first: the 32 browser specs on the old page. `meeting-review` and `intake` had skipped themselves there, because the test
  database had no received emails; they really ran on the new page.
- `tsc` and `eslint` clean; `vitest` 190 in 26 files (25 new); `vite build`. `doc-lint` passes.
- Browser: all 33 specs, 51 tests, none skipped, on throwaway databases. 16 specs were changed for the new places of things, with a
  helper (`e2e/support/lead-page.ts`); what they check is the same. `lead-workspace.spec` is new. `theme` failed once at sign-in: the
  same account had signed in more than 10 times in 5 minutes, which the server refuses; run again later, it passed.
- Axe (WCAG 2.2 A and AA) on every tab, menu and pop-up in all four schemes, light and dark, on a phone, a tablet and a desk: 256
  checks. Two faults found and corrected (a count too faint in dark mode, a menu wider than a tablet), none left.
- Every server call and text of the old page was looked up in the new one by script: none is missing.
- Not run: the server's own tests, because nothing there changed. Not tried: a real phone, Safari.

## 5. To know

- The decision numbers 152 to 157 and `V22_50` to `V22_60` belong to `vehicle-identity-29dec`. Both branches start at `9f3c9dd`; their
  code joins without a clash, and the documents clash only where both add a line at the same place.
- The page asks for the board once, for the next lead and the site. On a dealership with many open leads that is its largest call;
  it is kept for 5 minutes and is not repeated when something on the lead is saved.
- `leads` carries no site of its own in `EP-LBC-002`; one field there would spare that call. The server was not to be touched.

## 6. After the first look on the PC

A second front end shows the page at `localhost:8091` on the server and the live data of 8089. The first real lead showed a fault,
and a lead filled to the brim (long names, eight cars, 60 messages, 19 other leads on the car) showed the rest:

- **The count of other open leads hid its icon** from two digits on. It now stands beside the icon.
- **The list of those leads** could open below what the left column shows. It is shorter now and scrolls into sight (`BellMenu`).
- **A long name** of the customer was broken over four lines beside its buttons, and one of the salesperson pushed the page wider on a
  narrow phone. The buttons go under the name now, and the pill cuts its text short.

Corrected on the branch (`ee09a5d`); the copy at `localhost:8091` gets it on 30 December. Checked again: `tsc`, `eslint`, `vitest`
190, axe on a desk, a tablet and a phone (256 checks, none failed), all 33 browser specs. Three of them (`chat`, `documents`, `lead-dates`) failed in the
first run because of how it was run, and passed after: several specs signed in within the same 30 seconds with one code, and more
leads had piled up in one stage than the board loads at first.

## 7. Next step

The user stopped for the day at 17:05 and goes on on 30 December. First the corrected version goes to `localhost:8091`, then the user
tries it. After that: changes, or their yes to merge.
