# M2 phase 2: automatic lead assignment (browser test guide)

**What this adds.** A **Lead assignment** page (menu, under Leads) where a Sales Manager switches automatic assignment
on or off and sets the most open leads one salesperson may hold (15 by default). While it is on, every 10 minutes new
unassigned leads go to salespeople: leads from higher-weight sources first (AutoTrader 5, CarGurus 4, Website and most
others 3, eBay 2), and salespeople take turns within each weight. Decision `ADR-103`; rules you answered in `Q-077`,
`Q-081`.

**Where.** http://localhost:8089 as `admin`. The Sales Executives `sales.jordan`, `sales.priya` and `sales.tom` are the
salespeople who can receive leads. Managers and controllers never receive automatic leads.

## Steps and what you should see

1. **The page.** Menu → **Lead assignment**. Badge **Manual**; Status "Off"; the open-lead limit; how many leads are
   waiting; a table of Jordan, Priya and Tom with their open leads and "Yes".
2. **Make leads wait.** Upload two or three test emails on **Email intake** (they arrive unassigned), or open a lead and
   choose **Unassigned** in Assign. Back on Lead assignment, "Waiting for a salesperson" counts them.
3. **Switch on.** Press **Switch on**. The badge turns **Automatic**, the waiting count drops to 0, "Last run" shows the
   time and how many were assigned, and each salesperson's open leads go up. Open one of those leads: History shows
   "Assigned to …" with the note "Automatic, weight N".
4. **Turns.** Make two more leads from the same source wait, press **Assign now**: they go to two different people,
   starting with whoever waited longest.
5. **The limit.** Set the limit to a number at or below everyone's open leads, **Save limit**, make a lead wait and press
   **Assign now**: the lead stays waiting, the page says every salesperson has reached the limit, and the table shows
   "No, at the limit". Raise the limit again: the waiting lead is assigned.
6. **Switch off.** Press **Switch off**: badge **Manual**; leads wait until a manager assigns them by hand.
7. **Who may do what.** A Sales Controller sees the page and *Assign now* but no switch; a Sales Executive does not see
   the menu item, and the server refuses the page and the commands.

## Automated evidence (2026-12-16)

- `LeadRoutingTest` (6, integration): manual never assigns and switching on assigns; weight order then round-robin;
  full is skipped but keeps their turn; managers and controllers never receive leads; permissions (anonymous,
  executive 403, controller read-only, stale version 412, limit 0 refused 422); two dealerships stay apart.
- Full backend run `--rerun-tasks`: unit 100, integration 88, security 63, **251 passed, 0 failed**.
- `frontend/e2e/crm.spec.ts`: the page in a real browser with an accessibility (axe) check: **passed**.
