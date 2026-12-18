# 2026-12-18 — Customers list for System Admin and Sales Manager

**Owner:** thread "Let sales executives mark lost and edit customer details" (client request 09:40, same thread).
**Request:** a Customers menu for System Admin and Sales Manager listing every customer with name, address, phone,
email, registrations of interest, lead sources and number of leads, with a source filter; opening a customer shows the
full overview, the leads with their position and assignee, and the documents sent to and signed by the customer.

## Inspected (§1a)

- `CustomerController`: create, read, edit, contacts, changes, assignments; **no list** endpoint. Classification of the
  list: **absent**.
- `/crm/customers/:publicId` (`CustomerPage.tsx`): contact, changes, enquiries (registration, source, stage, status),
  sources, assignment history, and `CustomerDocumentsSection` (Finance and consent, Issued documents, Signed receipts,
  Uploaded documents, Communication history, `ADR-124`). Classification of the overview: **already exists**, except
  who each lead is assigned to and its outcome.
- Grants: only `crm.configure` is held by exactly System Admin and Sales Manager, and it means configuration.

## Decisions

- `ADR-128`: new capability `customers.directory` (#51) for System Admin and Sales Manager (`V22_31`); `EP-CUST-008`
  list and `EP-CUST-009` sources; `ROUTE-33`; enquiries gain `assignedUserName` and `outcome`. No new module.

## Files changed

- Backend: `CustomerDirectoryService` (new), `CustomerController`, `CustomerDtos`, `CrmDtos.EnquiryItem`,
  `LeadService.enquiriesOf`, `Permissions`, `V22_31__customers_directory_permission.sql`; tests
  `CustomerDirectoryTest` (new), `PermissionMatrixTest.directoryHolders`, `PermissionsCatalogTest` (51).
- Frontend: `routes/crm/CustomersPage.tsx` (new), `App.tsx`, `AppShell.tsx` (menu), `CustomerPage.tsx` (Assigned to,
  outcome), `features/crm/api.ts`, `types.ts`, `lib/permissions.ts`, `styles/crm.css`, `generated/openapi.ts`;
  `e2e/customers.spec.ts` (new).
- Docs: PRODUCT_REQUIREMENTS §6f (`FR-CDIR-001…004`), USER_STORIES (`US-CDIR-001`), TESTING_STRATEGY (`TST-CDIR-001`),
  TRACEABILITY_MATRIX, DECISIONS (`ADR-128`), API_SPECIFICATION (`EP-CUST-008/009`, total 253), SECURITY_DESIGN (#51,
  §4.3 System Admin 51, Sales Manager 30), UI_UX_SPECIFICATION (`ROUTE-33`), END_TO_END_FLOW 1.28, CHANGELOG,
  SESSION_JOURNAL, HANDOFF.

## Tested

- `./gradlew test integrationTest securityTest --rerun-tasks`: 117/117, 157/157, 103/103. `spotlessCheck` clean.
- Frontend: `tsc --noEmit`, `vitest` 33/33, `eslint` on changed folders clean.
- **Browser, automated:** `e2e/customers.spec.ts` (local Docker stack, `V22_31` applied): Sales Manager opens Customers
  from the menu, filters by CARGURUS, searches, sees the registration and email in the row, opens the customer and sees
  Assigned to; axe clean on both pages. Sales Executive has no menu entry and the page does not open. 2/2 passed.
- `node scripts/doc-lint.mjs`: all checks passed.

## Open / next step

- Phone search matches the last digits of a stored number; numbers stored without the +44 form (older imports) are
  matched the same way, but formatting in the list shows them as stored.
- Test data in the local DB from the browser run: "Dana ListNNNNNN" customers and leads.

## Status (§9.1)

**Demonstrated** (automated browser test, local Docker stack); suites **Tested**. Not pushed.
