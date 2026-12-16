# Sales performance and analytics: test guide

Decision: `ADR-108` (counting definitions). Requirement `FR-CRM-075`, story `US-CRM-051`, endpoints `EP-CRPT-001…005`.

Start the system, open http://localhost:8089 and **sign out and back in**. Sign in as a **Sales Manager**, **Sales
Controller** or **System Admin**: the menu shows **Sales performance**. A Sales Executive, Receptionist or Director does
not see it, and the server refuses its data to them (403).

## What each section counts

| Section | Counts | Period |
|---|---|---|
| Leads per sales executive | Open leads (not won or lost) each sales executive holds now. Below the chart: unassigned, and held by managers or other staff, so the numbers add up | Now |
| Leads by pipeline stage | Open leads by the stage they are in now, with count and % | Now |
| Pipeline: one person | The same for one sales executive; type a name to pick | Now |
| Slowest-moving leads | Open leads with no salesperson action in the last 24 hours, longest first. Actions: a message, a note, a stage move, a completed follow-up. Assignment and incoming emails do not count. "Never contacted" leads are counted from when they arrived | Rolling 24 h |
| Sold and lost | Leads won, and leads lost, in the period. Open leads are in neither | From and To |
| Monthly performance | Per sales executive: leads given to them in the month; won and lost in the month while theirs; open and theirs at month end (or now, for this month). The total counts a reassigned lead once | Month and year |

"Sales executive" means someone who works leads and does not assign them, as for automatic assignment (`ADR-103`).

## Steps

1. **Click a bar** in Leads per sales executive. **Expected:** a list of that person's open leads; the count at the top
   equals the bar.
2. **Click a stage** in the donut or its legend. **Expected:** the leads in that stage; the count equals the slice.
3. In Pipeline, **type a name** and pick it. **Expected:** the heading and bars change to that person.
4. In Slowest-moving leads, **open a lead** by its name.
5. In Monthly performance, choose a month and year, **click a column heading** to sort, type in **Find a salesperson**,
   and **click a number** to see its leads. A zero is shown grey and opens nothing; "No team" means no team is set.
6. Choose a **Lead source**, a **Sales executive** or dates. **Expected:** the address bar and the line under the title
   show the filters; every section follows them (the period only affects Sold and lost).
7. **Print** on any section prints only that section, with the filters, period and time it was generated. **Print all**
   prints every section without the menu or buttons. In the print dialog choose "Save as PDF" for a file.

## Known limits

- **Teams** (`OD-014`): no teams exist yet and there is no screen to create them, so the Team filter offers only "All
  teams" and the Team column shows "No team".
- **Manager scope** (`OD-013`): managers see the whole dealership, as on the board today.
- Leads assigned before assignment history was kept count for their current holder.

## Automated evidence

- `SalesReportTest` (7): figures equal their drill-down lists; a reassigned lead is assigned once to each and once in the
  total; wins go to the holder at the moment; London month edges; 24-hour inactivity; filters, paging and invalid input
  (422); permissions (403 for Sales Executive, Receptionist, Director); another dealership never appears.
- `frontend/e2e/reports.spec.ts`: bar, stage and monthly figures equal their lists in the browser; the picker, sorting,
  a filter in the URL, single-section and whole-page printing; axe on the page.
