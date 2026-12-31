# Session 2026-12-31 — Leads opens faster

> **Goal:** the client waits too long after clicking Leads in the menu; the user measured an LCP of about 1.45 s on the client's test PC
> (user, 31 December, 09:15).
> **Status:** built and tested on `board-speed-31dec`, from `main` `5c9b65b`. On `CRM` and `main` since 11:04 (`45739b3`), with the WhatsApp chats.

## Cause

Measured on a copy of the PC's data (656 leads on the board, a Sales Manager whose Leads opens as the board):

- **The browser, not the server.** The board's request takes about 90 ms. About 1,000 of the 1,090 ms of script after the click was one
  helper, `londonDay`: it built a new date formatter every time it was called, and the *Received* filter called it six times for every
  lead on every drawing, also with no date chosen.
- The first click drew the whole list, then replaced it with the board, because the person's default view was not known yet.
- A return to Leads after five minutes started from nothing.
- Built files had no cache rule.

## Changed (no endpoint, permission, table or dependency)

- `lib/format.ts`: each formatter is built once. Every page that shows dates gains. A test fails if one is built while formatting.
- `LeadBoardPage`, `LeadsPage`: no date is worked out when no date is chosen; the list is drawn only once it is known to be wanted.
- `AppShell`, `features/crm/boardQuery.ts`: the default view is read at the start, and the board as soon as the pointer or the keyboard
  reaches Leads. The board's data is kept for 30 minutes and refreshed behind the cards.
- `features/auth/hooks.ts`: signing in drops whatever the previous person in that browser had read, now that it is kept longer.
- The three Caddyfiles: files under `/assets/` (their names change with their content) are kept by the browser; the page itself is checked
  every time, so a new version shows at once.

Every stage still opens longest in stage first, 30 cards at a time (24 December).

## Measured, click or load to the first card drawn, median of 5 runs before and 3 after

| | Before | After |
|---|---|---|
| Click on Leads, this PC | 1,064 ms | 172 ms |
| Click on Leads, from the dashboard, this PC | 1,276 ms | 66 ms |
| Fresh load of Leads, this PC | 721 ms | 291 ms |
| Click on Leads, processor slowed 4 times, 20 Mbit/s and 40 ms | 6,559 ms | 519 ms |
| Click from the dashboard, slowed the same | 6,818 ms | 424 ms |
| Fresh load, slowed the same | 4,321 ms | 1,206 ms |

These are headless Chromium figures, not the client's PC. LCP misled here: on the slowed browser it was 676 ms before, because it
counted the frame of the page and not the cards.

## Tested

- `vitest` 206/206, `eslint`, `tsc -b`, `doc-lint`: pass. The backend is unchanged; its suites were not run.
- Browser tests on the copied data: `leads-open` (new), `board-order`, `lead-dates`, `crm`, `dashboard-new-leads`, `phone`,
  `stage-details`, `theme`, `lead-workspace`, `lead-outcome`, `lead-temperature`, `sales-exec`, `notification-bell`: pass. `crm`,
  `phone`, `lead-temperature` and `sales-exec` first failed because they look for the stage names *Commu. Started* and *Booking / Viewing*, which staff
  have changed on the PC; they pass with those names put back in the copy. `crm` also needs the test manager's default view to be the list.
- The other browser tests were not run.
- The public and tunnel Caddyfiles pass `caddy validate`; the cache headers were read from a running copy.

## On the PC

8089 runs these changes since 09:58, front end only, on top of `909b998`: its server is still that version, so the WhatsApp page of `main` is
left out there. Checked: the page and the server answer, and the built files carry the new cache rule. Nobody has signed in to it for a test,
because it uses live data; the figures and the browser tests above come from the copy. Way back: the image
`cargem-frontend-before-speed-31dec`.

## Open

- The client's own PC is to be measured after the update.
- All pages are one script of 211 KB (compressed), although `UI_UX_SPECIFICATION` §4 says every route is lazy-loaded. Splitting it would
  help only the first load after an update.

## Next step

Measure it on the client's own PC once the server has `45739b3`.
