# 2026-12-17 — Management meeting requirements, sidebar and dashboard

**Owner:** thread "CRM redesign and management-meeting requirements" (client brief 10:45, four reference screenshots:
pipeline board, activities timeline, inbox, reports). Sidebar delegated to a worker with file ownership limited to
`AppShell.tsx`, `Icon.tsx`, the shell block of `app.css` and a new `AppShell.test.tsx`; integrated and re-checked here.

## Requested

The brief asks to continue the active milestone (M2), implement the management meeting's requirements (§9.3 48-hour
monitoring, §9.4 assignment history, §9.6 customer invoicing, §9.7 universal customer profiles, §9.8 vehicle-based site
routing) and restyle the whole CRM after the screenshots. §9.1, §9.2, §9.5 and a fifth screenshot were absent; the client
said at 10:48 they are not needed. The brief contradicted itself on Controllers reassigning; the client confirmed at
10:48 that **Controllers can reassign** (`MD-02` stands).

## Inspected (§1a) and classification

| Item | Found | Classification |
|---|---|---|
| §9.3 48-hour monitoring | `MD-07` / `Q-079` open, nothing built; Reserved / Deposit is lead stage position 4 | **Absent**, approved by this brief |
| §9.4 assignment history | `lead_assignments` (V16) has from, to, actor, reason, time; the creator's first assignment wrote no row; no role, no site; no customer view | **Partially implemented** |
| §9.6 invoicing by customer | `OD-002` open, finance module not built | **Blocked** |
| §9.7 universal profiles | One profile per dealership across sites (`MD-01/05`, V22); `created_at` exists; no creation site or creator | **Partially implemented** |
| §9.8 vehicle-based routing | `vehicles.current_site_id` (V21), lead site set at capture; inventory not built | **Blocked**, prepared |
| Sidebar | Text links, permission-gated | **Partially implemented** (no icons, no collapse) |
| Dashboard | Placeholder listing roles and permissions | **Absent** |
| Board, activities, inbox, reports | Board, My day, lead communication and `/crm/reports` exist in Ocean Teal | **Implemented**, restyle not done |

## Decisions

`ADR-116` (assignment history), `ADR-117` (customer origin), `ADR-118` (48-hour review, clock hours, in-app notice to
`crm.assign_lead` holders, computed on read, never reassigns), `ADR-119` (inline Lucide icons, no dependency; dashboard
from existing endpoints only). `MD-07` approved; `MD-15` records §9.6 and §9.8 as not built. `Q-079` partly answered.

## Files changed

- Migrations: `V22_22__assignment_context.sql`, `V22_23__customer_origin.sql`, `V22_24__lead_reviews.sql` (all additive,
  no row rewritten).
- Backend: `LeadAssignment`, `Customer` (origin), `LeadService` (CREATED row, role and site, `customerAssignments`,
  `siteIdsOfCustomer`), `LeadCaptureService` (`Enquiry.staffUserId`, origin), `LeadRoutingService` (site on automatic
  rows), `CustomerProfileService` (origin, `assignments`), new `LeadReviewService`, new `LeadReviewController`,
  `CustomerController` (`EP-CUST-007`), `CrmDtos`, `CustomerDtos`, `LeadAssignmentRepository`, `IdentityPort.siteNames`
  (+ adapter, `MembershipRepository`), `AuditAction.LEAD_REVIEWED`. Test: `LeadReviewAndHistoryTest` (7 tests).
- Frontend: `AppShell.tsx` (+ test), `components/ui/Icon.tsx`, `app.css` (shell), `DashboardPage.tsx`, new
  `styles/dashboard.css`, `features/crm/reviews.ts`, `components/LeadReview.tsx`, `components/CustomerHistory.tsx`,
  `MyDayPage.tsx`, `CustomerPage.tsx`, `LeadPage.tsx` (history wording), `main.tsx`, regenerated `generated/openapi.ts`,
  `e2e/meeting-review.spec.ts`.
- Docs: DECISIONS (`ADR-116…119`), MANAGEMENT_DECISIONS (`MD-07`, `MD-15`), CLARIFICATION_REGISTER (`Q-079`),
  API_SPECIFICATION (`EP-LBC-021/022`, `EP-CUST-007`, count 211), ERD, SECURITY_DESIGN (`LEAD_REVIEWED`),
  UI_UX_SPECIFICATION, END_TO_END_FLOW 1.24, CHANGELOG, SESSION_JOURNAL, HANDOFF.

## Tested

- `./gradlew test integrationTest securityTest --rerun-tasks`: **110/110, 138/138, 70/70**, 0 failures, 0 skipped.
- Frontend: `tsc --noEmit` clean, `eslint src` clean, `vitest` **30/30**.
- **Browser, automated:** `e2e/meeting-review.spec.ts` as `e2e.sales` (Sales Manager): dashboard team view with axe
  clean; sidebar collapse and expand; a new enquiry shows "who took the enquiry … (Sales Manager) · at Rainham"; aged
  49 h it appears in My day's 48-hour review (axe clean); Reviewed removes it; the customer page shows Profile
  (Rainham) and Assignment history (axe clean). Passed. The first runs failed on dashboard contrast (fixed) and on a
  reused authenticator code and a URL parse in the test (test fixes).
- `node scripts/doc-lint.mjs`: all checks passed.
- Local DB migrated to **V22.24**; backend and frontend containers rebuilt.

## Incomplete

- Restyle of the board, activities timeline, inbox and reports after the screenshots (not started).
- Activities timeline as its own page and an inbox page: the brief's screens 2 and 3. Lead communication exists per
  lead; WhatsApp sending still has no provider (`OD-INT-7`), so any inbox must say messages are recorded, not sent.
- Dashboard figures for reservations, deposits, deal value and forecast: modules not built.

## Open / next step

- Continue with the board restyle (screenshot 1), then activities (2), inbox (3), reports (4).
- `Q-079` remainder: business hours? email as well as in-app?
- Test data: "ReviewNNNNNN" leads and customers from the browser runs, owned by `e2e.sales`.
- Not pushed: waits for the client's word.

## Status (§9.1)

48-hour review, assignment history, customer origin, sidebar and dashboard: **Demonstrated** (automated browser test,
local Docker stack). Not deployed.
