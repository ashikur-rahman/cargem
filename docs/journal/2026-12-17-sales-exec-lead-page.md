# 2026-12-17 — Sales executives: Mark lost on the lead page, fill in missing customer details

**Owner:** thread "Let sales executives mark lost and edit customer details" (split from the CRM fixes thread).
**Client request (09:18):** as a Sales Executive, Mark lost is missing on the lead page, and customer details the
enquiry did not give cannot be filled in. **09:31:** keep Mark lost on each board card (`ADR-112`).

## Inspected (§1a)

- `LeadPage.tsx` showed the Actions card only with `crm.assign_lead`; `LeadActions.tsx` already gates Move stage and
  Mark lost on `crm.move_lead`, which Sales Executive holds (`V14`). Classification: **partially implemented** — the
  command and the control existed, the page hid them.
- Customer editing (`EP-CUST-003…005`, `ADR-104`) was `customers.edit_details` only. Sales Executive holds
  `customers.manage` (create). The Conor lead in the client's screenshot has **no customer** (no phone or email,
  `MD-14`), so there was nothing to edit at all. Classification: **absent** for this role.
- The CRM fixes thread had started this work uncommitted: `EP-LBC-020` (`Lead.attachCustomer`,
  `CustomerProfileService.addToLead`, `LeadService.leadWithoutCustomer/linkCustomer`, `POST /leads/{id}/customer`,
  `LeadCustomerTest`) and a `V22_22` migration granting `customers.edit_details` to Sales Executive. Handed over here.

## Decisions

- `ADR-115`. The request was read as **blanks only**: a Sales Executive fills in what is empty and cannot change or
  clear a recorded detail, keeping `ADR-104`'s correction rule. No grant change: `customers.manage` is accepted on
  `EP-CUST-003/004` and the service refuses a change to a non-blank field without `customers.edit_details`. The drafted
  `V22_22` full-edit grant is therefore not adopted and is to be removed before commit.

## Files changed

- Backend: `CustomerProfileService` (fill-only rule, `addToLead`), `CustomerController` (authorities),
  `LeadService`, `Lead`, `CrmController` (`EP-LBC-020`, from the handover), tests `CustomerEditTest`
  (`salesExecutiveFillsBlanksOnly`), `LeadCustomerTest`.
- Frontend: `LeadPage.tsx` (Actions for `crm.move_lead`; Add missing details; Add customer details),
  `EditCustomerDialog.tsx` (`fillOnly`), new `AddLeadCustomerDialog.tsx`, `CustomerPage.tsx`, `CustomerContacts.tsx`
  (add vs remove), `api.ts` (`addLeadCustomer`), `app.css` (locked field style).
- Docs: DECISIONS (`ADR-115`), API_SPECIFICATION (`EP-LBC-020`, `EP-CUST-003/004`, count 208), SECURITY_DESIGN
  (`customers.manage` description), UI_UX_SPECIFICATION, END_TO_END_FLOW 1.23, CHANGELOG, SESSION_JOURNAL, HANDOFF.

## Tested

- `./gradlew test` 110/110, `integrationTest` 131/131 (incl. `CustomerEditTest.salesExecutiveFillsBlanksOnly`,
  `LeadCustomerTest`), `securityTest` 70/70 (incl. `PermissionMatrixTest`, `customers.edit_details` still four
  holders). `LeadCustomerTest` re-run after the last change: passed.
- Frontend: `tsc --noEmit`, `vitest` 27/27, `eslint src` clean (the other thread's scratch `e2e/.shot20.mjs` is not
  part of this change and has two lint errors).
- **Browser, automated:** `e2e/sales-exec.spec.ts` as the local-only Sales Executive `e2e.exec`
  (`node e2e/support/seed-e2e-exec.mjs`): Actions card with Mark lost and no Assign; Add customer details on a
  name-only lead; Add missing details with first name and mobile locked; Mark lost from the lead page; axe clean on
  both dialogs. Passed 3 times; one run failed straight after a backend restart and was not reproduced.
- `node scripts/doc-lint.mjs` — all checks passed.

## Corrections during the session

- `V22_22` (full-edit grant, never applied) deleted with the client's permission at the prompt.
- `customer_match` is capture-time and not updatable (LEAD-R-30), so `EP-LBC-020` leaves it as recorded and the lead
  page shows "Added after the enquiry arrived" when a NONE/AMBIGUOUS lead has a customer.
- A stray `npx pnpm` run replaced `node_modules` (Playwright 1.66 without browsers); restored with `npm ci` from
  `package-lock.json`; the generated `pnpm-lock.yaml` removed.
- Committed with this change at the other thread's request: its postcode field fix (`PostcodeLookup.tsx`, the
  postcode part of `EditCustomerDialog.tsx`, the end of `crm.css`), checked by that thread in the browser.

## Open / next step

- Test data in the local DB: several "ConorNNNNNN Example" leads (marked lost) and their customers from the browser
  runs, owned by `e2e.exec`.
- The client may prefer full editing for sales executives; that would be a grant (`ADR-104` amendment) if asked.
- Not pushed: waits for the client's word.

## Status (§9.1)

**Demonstrated** (automated browser test, local Docker stack); backend and frontend suites **Tested**. Not deployed.
