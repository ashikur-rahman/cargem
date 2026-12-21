# 2026-12-21 — Returning customers: new lead on the same profile, several registrations per lead

**Owner:** thread "Let sales executives mark lost and edit customer details". **Request (client 11:16, answers 11:27):** a known
customer's email from another source or for another car should open a new lead on the same profile, not Duplicate; an open
lead should take another registration; Sales Executive, Sales Manager and System Admin choose the primary registration and
source; the lead completes with the primary registration; only the winning (primary) source is credited, all sources kept.

## Inspected (§1a)

- `ADR-111` / `EmailLeadCapture` / `LeadCaptureService.capture(…, holdKnownCustomer)`: every matched customer held, except
  a repeat of an open lead for the same registration (attached). Classification of the new rule: **absent**.
- Customer page: enquiries with stage, assignee and outcome already exist (`ADR-128`). **Already exists.**
- `leads.vehicle_vrm` (one registration), `customer_vehicle_interests`, `lead_source_touches` (every source kept),
  `SalesReportService` crediting `leads.source_id`. Several registrations and a primary source: **absent**.

## Decisions

- `ADR-133` (amends `ADR-111`): new registration or new source for a known customer → new lead on the same profile.
- `ADR-134`: `lead_registrations`; `vehicle_vrm` is the primary; `intake_vehicle_vrm` is as received; `primary_source_id`;
  `EP-LBC-026/027` with `crm.move_lead`; closed leads frozen; reports credit `COALESCE(primary_source_id, source_id)`.
- Client answers: a new source with no registration also opens a lead (yes); credit goes only to the winning source.

## Files changed

- Backend: `LeadCaptureService`, `LeadRepository` (47d75ec); `Lead`, `LeadService`, `CrmController`, `CrmDtos`,
  `SalesReportService`, `AuditAction`, `LeadRegistrationRepository` (new), `V22_36`; tests `EmailIngestionTest`,
  `LeadRegistrationTest` (new).
- Frontend: `LeadVehiclesDialog` (new), `LeadPage`, `LeadTags` (`SourceTag primary`), `api.ts`, `types.ts`, `app.css`,
  `generated/openapi.ts`; `e2e/lead-registrations.spec.ts` (new).
- Docs: DECISIONS, API_SPECIFICATION, ERD, SECURITY_DESIGN, M-INTEGRATION, M-LEAD-LIFECYCLE, UI_UX_SPECIFICATION,
  END_TO_END_FLOW 1.30, CHANGELOG, SESSION_JOURNAL, HANDOFF.

## Tested

`./gradlew test integrationTest securityTest --rerun-tasks`: 128/128, 171/171, 104/104; spotlessCheck clean. Frontend tsc, eslint, vitest 37/37. doc-lint passed. Browser, automated: `e2e/lead-registrations.spec.ts` 1/1 (Sales
Executive adds LY19GZN as primary, chooses AUTOTRADER; axe clean on the dialog).

## Open / next step

- The board's Source filter and card tag still show the source the lead came in on (not the primary).
- The held ClickDealer email for Tashiana Mitchell can be re-run with **Try again**.

## Status (§9.1)

**Demonstrated** (automated browser test, local Docker stack). Not pushed.
