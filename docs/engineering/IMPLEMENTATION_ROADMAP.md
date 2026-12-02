# Cargem Inventory — Implementation Roadmap

> **Owner:** Technical Lead
> **Canonical artefacts:** milestone definitions (`MS-*`), development sequence, post-MVP backlog
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [USER_STORIES.md](../product/USER_STORIES.md) · [MVP_ACCEPTANCE_CHECKLIST.md](./MVP_ACCEPTANCE_CHECKLIST.md) · [DECISIONS.md](./DECISIONS.md)

---

## 1. Sequencing principles

1. **Walking skeleton first.** MS-0 proves the whole stack end to end — browser, TLS, reverse proxy, API, session, database, migration, CI, deployment — before any business feature is built. A skeleton that works prevents discovering an integration problem at MS-6.
2. **Security before inventory.** Identity and RBAC must exist before the first vehicle endpoint, so no endpoint is ever written without a permission check and retrofitted later.
3. **Data before workflow.** The vehicle record and its media exist before the lifecycle, because transitions operate on real records and guards need real inspection/preparation rows.
4. **Money before commercial operations.** Costs and landed cost are correct before sales snapshot them. Selling before the ledger is trustworthy would bake wrong margins into the record.
5. **Read models last but against real data.** Dashboard and reports come after the entities they aggregate, and read the same views.
6. **Each milestone ends deployable.** Every milestone leaves `main` in a state that can be deployed to staging with a working UI for the features delivered.

## 2. Milestones

| MS | Name | Scope (FR) | Exit criteria | Demo |
|---|---|---|---|---|
| **MS-0** ✅ | Foundation and walking skeleton | — | Delivered: `docker compose up` serves the SPA; migrations apply; CI-shaped build green; sessions, CSRF and bootstrap admin verified | Log in and reach an empty dashboard |
| **MS-1** ✅ | Identity, authentication, authorization, user admin | FR-AUTH-001…011, FR-RBAC-001…012 | Delivered: 26 security integration tests and 12 browser tests green; sessions revoked on role/status/password change; provisional settings mechanism in place | Admin invites a user, assigns roles, cannot escalate themselves, disables an account mid-session |
| **MS-2** | Vehicle core, media, search | FR-VEH-001…005, FR-MEDIA-001…006, FR-SRCH-001…004, 006 | Create/edit/detail/delete-draft; 30-image and 100-document limits; download denied without permission and 404 on the direct path; filters/sort/pagination meet NFR-001 | Intake a vehicle with photos and a V5C, find it by partial VRM, open it, edit mileage |
| **MS-3** | Lifecycle, inspection, preparation | FR-LIFE-001, 002, 003, 008, 010, 011 | 100% of `TR-` rows tested legal and forbidden; publication guards report every unmet requirement; inspection snapshot immutable; prep cost posted once | Take a vehicle from DRAFT to PUBLISHED with a failed-then-passed inspection and two prep tasks |
| **MS-4** | Procurement, suppliers, costs, pricing | FR-PROC-001…007, FR-VEH-006, FR-LIFE-009 | Purchase header+lines with duplicate-invoice protection; approved purchase unlocks TR-003; landed cost = ledger sum and matches valuation; cost gating proven; below-minimum pricing needs approval | Record an auction invoice covering two cars, approve it, add a transport cost, see landed cost and set a retail price |
| **MS-5** | Customers, reservations, sales, delivery | FR-SALE-001…005, FR-LIFE-004…007 | Concurrent sale test returns exactly one 201 and one 409; cancelled sale is resellable; snapshot frozen; reservation expiry job restores status | Reserve a car for a customer, sell it below minimum with approval, deliver it, then cancel and resell another |
| **MS-6** | Dashboard and reports | FR-DASH-001…005, FR-RPT-001…005 | Every KPI matches PRD §7.4 and reconciles with its report; financial cards/keys absent per permission; CSV injection neutralised; 10k-row export within 30 s; export audited | Director opens the dashboard, runs the ageing report, exports CSV, reconciles numbers with the inventory list |
| **MS-7** | Audit UI, settings, notifications, hardening | FR-AUD-001…004, FR-SYS-001…003 | Audit query UI with redaction; audit rows immutable; settings changes take effect; rate limits and headers verified; ZAP and axe clean; restore drill evidenced | Admin investigates a price change in the audit log; changes the ageing threshold and sees the dashboard follow |
| **MS-8** | UAT and production release | — | `MVP_ACCEPTANCE_CHECKLIST.md` fully signed; no S1/S2 defects; production deploy, smoke, backup and rollback drills done | Full UAT script executed by staff, release signed off |

## 2a. MS-0 and MS-1 delivery record

| Item | Status | Evidence |
|---|---|---|
| Repository, Gradle wrapper, Docker Compose, Caddy | Delivered | `backend/`, `docker/`, `scripts/` |
| Migrations V1–V9 | Delivered | Applied cleanly against PostgreSQL 16 |
| 31 permissions, 9 roles, verified counts | Delivered | Seed guard in V5 raises if counts differ |
| Session auth, CSRF, Argon2id, login/logout/me | Delivered | `AuthenticationTest` (11 tests) |
| Password reset, invitation, change password | Delivered | Single-use tokens, session revocation on reset |
| User administration (list, create, update, status, roles) | Delivered | `UserAdminService`, `UsersPage`, `UserDetailPage` |
| Role and permission administration | Delivered | `RoleAdminService`, `RolesPage`, `RoleDetailPage` |
| Privilege-escalation guards | Delivered | `EscalationTest` (8 tests), each refusal has its own error code |
| Immediate revocation on role/status/password change | Delivered | Session rows deleted; stale-version filter keyed by identity |
| Provisional settings with `pending_approval` | Delivered | 7 values flagged OD-003/004/005, queryable at `/settings/pending-approval` |
| Architecture enforcement | Delivered | `ModuleBoundaryTest` (5 rules) |
| Documentation consistency | Delivered | `doc-lint` passes |

**Known gaps carried into MS-2:** user profile fields (job title, phone) are accepted by the API but not yet persisted to `user_profiles`; role deletion is not implemented (the UI does not offer it); notification and audit query UIs belong to MS-7.

## 3. Milestone dependencies

```mermaid
graph TD
    MS0[MS-0 Foundation] --> MS1[MS-1 Identity & RBAC]
    MS1 --> MS2[MS-2 Vehicle core, media, search]
    MS2 --> MS3[MS-3 Lifecycle, inspection, prep]
    MS2 --> MS4[MS-4 Procurement, costs, pricing]
    MS3 --> MS4
    MS4 --> MS5[MS-5 Customers, reservations, sales]
    MS5 --> MS6[MS-6 Dashboard & reports]
    MS3 --> MS6
    MS6 --> MS7[MS-7 Audit, settings, hardening]
    MS7 --> MS8[MS-8 UAT & release]
```

Critical path: MS-0 → MS-1 → MS-2 → MS-3 → MS-4 → MS-5 → MS-6 → MS-7 → MS-8. MS-4 can start once MS-2's vehicle schema is stable (the purchase line needs a vehicle), but its pricing guards depend on MS-3's transitions, hence the sequencing above.

## 4. Work breakdown per milestone

### MS-0 — Foundation

| Task | Notes |
|---|---|
| Repository scaffold | `backend/`, `frontend/`, `docker/`, `scripts/`, `.github/workflows/` |
| Backend skeleton | Spring Boot app, profiles, error model, `RequestIdFilter`, actuator, health endpoint |
| Frontend skeleton | Vite + React + TS + Tailwind + shadcn init, app shell, router, `api-client` with problem+json parsing |
| Docker Compose | Postgres 16, backend, Caddy, Mailpit; volumes; healthchecks |
| Flyway V1–V4 | Extensions, identity tables, tokens, session tables |
| CI pipeline | Lint, unit, build, image build; staging deploy job |
| `AGENTS.md` and doc-lint | Generated from the planning documents |
| Bootstrap admin | Startup creation from env if no active admin |

Definition of done: a developer clones the repo, runs `docker compose up`, logs in with the bootstrap account, sees an empty dashboard shell, and CI is green.

### MS-1 — Identity and access

Backend: `users`, `roles`, `permissions`, `user_roles`, `role_permissions`, `user_tokens`, `login_attempts`; login/logout/CSRF/forgot/reset/change/invite/accept; rate limiting; `SecurityVersionFilter`; permission catalog endpoint; role and user CRUD; privilege-escalation guards; audit writer and first events.

Frontend: login, forgot, reset, accept-invitation, profile, user list/detail, role list/detail, permission matrix UI, `Can`/`RequirePermission`, session-expiry handling, 403 page.

Tests: TST-AUTH-001…014, TST-RBAC-001…012, permission matrix harness (even with few endpoints), ArchUnit authorization rule.

### MS-2 — Vehicle core

Backend: makes/models/locations, `numbering_sequences`, vehicles CRUD, uniqueness, `stored_files`/`vehicle_files`, upload pipeline with Tika, thumbnailing, download endpoint, lookups, search with trigram, filters/sort/pagination, audit events.

Frontend: inventory list with filter bar, intake wizard, vehicle detail shell with tabs (Overview, Documents, Images, History), file uploader and gallery, edit form, empty/loading/error states.

Tests: TST-VEH-001…005, TST-SRCH-001…007, TST-FILE-001…008, NFR-001 load test.

### MS-3 — Lifecycle

Backend: status enum and transition command, matrix table in code, guards (publication P1–P8, inspection, preparation), `vehicle_status_history`, inspection templates/records with JSONB snapshot, prep tasks with idempotent cost posting, archive/unarchive, reservation-expiry job stub, system_settings for thresholds.

Frontend: transition action bar driven by `allowedTransitions`, history timeline, inspection form, preparation task table, publish checklist panel showing unmet requirements.

Tests: TST-LIFE-001…015, publication guard matrix, concurrency tests for transitions.

### MS-4 — Procurement and pricing

Backend: suppliers, purchase header/lines with approval workflow, `vehicle_costs` ledger with source idempotency, landed-cost view, pricing endpoint with approval, cost gating policy, purchase files.

Frontend: purchase list/detail with approval actions, supplier pages, cost panel on vehicle detail, pricing form with below-minimum warning and approval affordance.

Tests: TST-PROC-001…006, field-gating suite for cost, TST-SALE-005 preconditions.

### MS-5 — Commercial operations

Backend: customers, reservations with expiry, sales creation with snapshot and approval, cancellation, delivery, status coupling, lock ordering, idempotency keys for sale/reservation POSTs.

Frontend: customer search/create/detail, reservation list and create dialog, sales list/detail, sell dialog with approval flow, delivery dialog, cancellation dialog with reason, read-only states.

Tests: TST-SALE-001…010, double-sale and double-reservation concurrency, expiry job idempotency.

### MS-6 — Insight

Backend: `v_*` views, dashboard endpoints with field-gated cards, report registry and 8 reports, streaming CSV/XLSX with escaping, export limits and audit, Caffeine caching.

Frontend: dashboard with KPI rows, four charts and widgets; report index, runner and export UX; permission-gated columns.

Tests: TST-DASH-001…005, TST-RPT-001…008, NFR-004 export performance, reconciliation tests.

### MS-7 — Hardening

Backend: audit query API and redaction verification, settings API with secret masking, notification generation and API, rate-limit tuning, security headers review, retention documentation, log hygiene.

Frontend: audit log page with filters and detail, settings page, notification centre, accessibility pass across all routes.

Tests: TST-AUD-001…004, TST-SYS-001…003, TST-X-001…004, ZAP, axe, restore drill.

### MS-8 — Release

UAT scripts, defect triage, production environment provisioning (OD-009), domain/TLS, SMTP, backups, monitoring, runbook, training notes, go-live checklist, hypercare period.

## 5. Suggested sprint content

Indicative only; the team sizes sprints against actual velocity. Each sprint ends with a deployable increment on staging.

| Sprint | Content |
|---|---|
| S1 | MS-0 complete: skeleton, compose, Flyway V1–V4, CI, bootstrap admin |
| S2 | MS-1 backend: auth flows, sessions, security-version filter, catalog |
| S3 | MS-1 frontend and admin UI; permission matrix suite; MS-1 exit |
| S4 | MS-2 backend: vehicles, uniqueness, lookups, search |
| S5 | MS-2 media and frontend inventory (list, intake, detail, files) |
| S6 | MS-3 backend: transitions, guards, history, inspections |
| S7 | MS-3 preparation, publication checklist UI; MS-3 exit |
| S8 | MS-4 backend: suppliers, purchases, ledger, pricing |
| S9 | MS-4 frontend: purchases, suppliers, cost panel; MS-4 exit |
| S10 | MS-5 backend: customers, reservations, sales, delivery |
| S11 | MS-5 frontend: commercial screens, approval UX; MS-5 exit |
| S12 | MS-6 backend: views, dashboard, reports, export |
| S13 | MS-6 frontend: dashboard, reports; MS-6 exit |
| S14 | MS-7 hardening, audit UI, settings, accessibility |
| S15 | MS-8 UAT, fixes, release |

## 6. Definition of done per milestone

A milestone is complete only when all of the following hold:

1. All `Must` FRs in scope are implemented and traced to a passing test.
2. The permission matrix includes every new endpoint, with an unauthorised test.
3. Audit events for every new sensitive action are emitted and verified.
4. OpenAPI regenerated; TypeScript client regenerated and committed.
5. UI states implemented: loading, empty, error, 403, and the milestone-specific states from the UI spec.
6. Accessibility check passes for new routes.
7. Documentation updated in the same PR: ERD (if schema changed), API spec, workflows (if a transition was added), traceability matrix.
8. Deployed to staging and demonstrated against the demo script.
9. No S1/S2 defects open in the milestone's scope.

## 7. Post-MVP backlog

Ordered by likely business value. None is designed in detail; each requires an ADR before build.

| # | Item | Notes |
|---|---|---|
| 1 | MFA (TOTP) | OD-001; closes AR-01 |
| 2 | Auto Trader publication adapter | Uses the `inventory.api` publication projection |
| 3 | Saved filters and bulk actions | ADR-015 revisit |
| 4 | CSV import of stock | Needs dedupe and dry-run design |
| 5 | Sale payments ledger and invoice generation | ADR-008 boundary changes; finance sign-off |
| 6 | Part-exchange records | New entity, valuation fields |
| 7 | WhatsApp notifications | `notification` channel plus opt-in consent |
| 8 | CRM and leads | Separate module; `customers` becomes shared |
| 9 | AI vehicle descriptions and RAG over documents | Needs a document index; GDPR review |
| 10 | Public inventory website feed | Read-only projection and rate limiting |
| 11 | Multi-site stock scoping | ADR-010 revisit; query-level scoping |
| 12 | Workshop/job-card management | New module; affects preparation |
| 13 | Commission calculation | Payroll boundary; sensitive data |
| 14 | Automated retention purge | OD-006 sign-off required |
| 15 | MFA for admin plus IP allow-listing hardening | Security roadmap |

## 8. Immediate next steps

1. Walk this roadmap with the project owner and confirm the milestone order and the open decisions that block MS-4 and MS-5.
2. Provision the repository and CI (GitHub), the VPS, the domain and the SMTP provider (OD-009).
3. Create the walking skeleton (MS-0) exactly as specified; do not add business features until the login-to-database path works in staging.
4. Freeze `SECURITY_DESIGN` permission codes and `WORKFLOWS` statuses before MS-2 begins; changes after that ripple through tests and UI.
