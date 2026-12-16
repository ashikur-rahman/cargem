# M2 phases 3 and 4 — follow-ups, My day, quiet lead sources: test guide

Start the system (`docker compose --env-file .env -f docker/compose.yml up -d --build`), open http://localhost:8089 and
**sign out and back in** so your session picks up today's changes. Decisions: `ADR-106` (follow-ups, My day),
`ADR-107` (quiet sources).

## Follow-ups on a lead (Sales Executive, Sales Manager, Sales Controller, System Admin)

1. Open a lead. Below the Enquiry card is **Follow-ups**.
2. Choose a type (Call, Meeting, Email, Task), type what to do, pick a time and, if you like, a reminder ("Usual for the
   type" is 10 minutes for a call, 15 for a meeting). A manager can also choose **For** to give it to a salesperson.
   **Schedule**. **Expected:** it is listed with its time.
3. When its reminder time comes, a yellow **Reminder** banner appears at the top of every page, with a link to the lead.
   **Hide** hides it for this browser session. After its time it shows as **Overdue** in red.
4. **Done** (with an optional outcome) or **Cancel** (a reason is required). It moves to "Done and cancelled"; nothing
   is ever deleted.
5. A Sales Executive can only schedule on their own leads and only for themselves.

## My day (menu: My day)

**Expected:** four numbers, each saying what it counts: **Open leads** (assigned now, not won or lost), **New today**
(leads given to you today), **Overdue**, **Due today**. Below: overdue and today's follow-ups with **Done**, open leads
by the stage they are in now, and the next 7 days. A Sales Manager, Sales Controller or System Admin can choose **Whose
day** to see a salesperson's day with the same numbers.

## Quiet lead sources (Sales Manager, Sales Controller, System Admin)

1. Open **Lead assignment**. At the bottom, **Lead sources** lists each source, its last lead that arrived by email or
   API, leads in the last 7 days, the warning window and the status (Receiving, Quiet, Not watched).
2. A Sales Manager or System Admin can change **Warn after** per source (6 hours to 7 days, or Do not watch). The
   default is 48 hours for any source that has ever sent an automatic lead; phone and walk-in are not watched.
3. Set eBay to 6 hours. **Expected:** eBay shows **Quiet**, and Leads and My day show "A lead source has gone quiet".
   Put it back to Default.

Leads typed in by staff never count as the source working, so a phoned-in AutoTrader enquiry cannot hide a broken
AutoTrader feed. While the Microsoft 365 mailbox is blocked, AutoTrader, CarGurus and eBay will turn Quiet around
12:25–13:05 on 17 Dec, 48 hours after their last emailed lead on 15 Dec.

## Automated evidence

- `ActivityTest` (7), `SourceHealthTest` (5), with permission and dealership-isolation tests: passing.
- Full backend run: unit 100, integration 109, security 64, all passing.
- `frontend/e2e/crm.spec.ts` schedules an overdue follow-up, sees the reminder and My day, marks it done, and makes a
  source quiet, with axe on each page: passing.
