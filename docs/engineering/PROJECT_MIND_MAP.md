# Cargem Platform — Project Mind Map

> **Owner:** Technical Lead
> **Canonical artefacts:** whole-system map reflecting *actual implementation status*
> **Status:** Recovery artefact — reflects the repository as inspected on 2026-11-30
> **Last updated:** 2026-11-30
> **Related:** [PROJECT_RECOVERY_REPORT.md](./PROJECT_RECOVERY_REPORT.md) · [REMAINING_DEVELOPMENT_ROADMAP.md](./REMAINING_DEVELOPMENT_ROADMAP.md) · [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)

This map is drawn from the repository, not from the original plan. Where the two disagree, the
repository wins and the disagreement is recorded in [PROJECT_RECOVERY_REPORT.md](./PROJECT_RECOVERY_REPORT.md).

## 1. Status markers

| Marker | Meaning |
|---|---|
| `DONE` | Implemented and evidenced by code, tests or a successful run |
| `PARTIAL` | Some pieces exist; the feature is not usable end to end |
| `PENDING` | Planned, no implementation yet |
| `BLOCKED` | Cannot proceed without an owner decision |
| `FUTURE` | Explicitly post-MVP scope |

## 2. Mind map

```mermaid
mindmap
  root((Cargem Platform))
    Product
      Internal inventory for one UK forecourt
      Staff 5 to 30
      Stock 1000 to 10000
      GBP only single site
      Non goals CRM VAT AI WhatsApp
      DONE Requirements approved
      DONE 81 FR 60 US 196 AC
    Architecture
      DONE Modular monolith
      DONE Spring Modulith boundaries
      DONE ArchUnit rule enforced
      Modules
        DONE platform
        DONE identity
        DONE audit
        PENDING inventory
        PENDING procurement
        PENDING sales
        PENDING dashboard
        PENDING reporting
        PENDING notification
    Frontend
      DONE React 18 Vite TypeScript
      DONE Router and api-client
      DONE TanStack Query
      DONE Problem JSON parsing
      DONE Loading empty error 403 states
      DONE tsc build passes
      PARTIAL No unit tests
      DONE Playwright auth and admin specs
      PENDING Inventory screens
      PENDING Dashboard charts
      PENDING Reports screens
    Authentication
      DONE Session auth Spring Session JDBC
      DONE CSRF enabled
      DONE Argon2id hashing
      DONE Login logout me
      DONE Forgot reset change password
      DONE Invitation accept flow
      DONE Rate limiting
      DONE SecurityVersionFilter
      DONE Bootstrap admin
      PARTIAL SMTP console only
    Authorization
      DONE 31 permission catalog
      DONE 9 roles 135 grants
      DONE Endpoint PreAuthorize
      DONE Privilege escalation guards
      DONE Session revocation on change
      PENDING Field gating inventory view_cost
      PENDING Cost and margin redaction
    Dashboard
      DONE Empty shell route
      PENDING KPIs
      PENDING Charts
      PENDING Widgets
    Inventory
      PARTIAL Schema only V10 V12
      PENDING vehicles module
      PENDING CRUD endpoints
      PENDING Stock ID sequence
      PENDING Uniqueness rules
      PENDING Lookups and reference data
    Lifecycle
      PARTIAL Status column only
      PENDING Transition command
      PENDING Guards P1 to P8
      PENDING Status history
      PENDING Inspection
      PENDING Preparation
    Media
      PARTIAL Tables stored_files vehicle_files
      PENDING Upload pipeline with Tika
      PENDING Thumbnailing
      PENDING Gated download endpoint
    Search
      PENDING Trigram search
      PENDING Filters and sort
      PENDING Pagination
    Reporting
      PENDING Views v_star
      PENDING Eight reports
      PENDING CSV XLSX export
    Audit
      DONE audit_logs table
      DONE AuditPort and AuditService
      DONE Same transaction writes
      DONE Identity events emitted
      PENDING Audit query UI
      PENDING Redaction verification
    Notifications
      PENDING Module
      PENDING Notification centre
    Database
      DONE PostgreSQL 16 target
      DONE Flyway forward only
      DONE V1 to V9 identity and platform
      PARTIAL V10 V12 inventory schema unapplied
      DONE 12 migrations apply cleanly
      PENDING Views and read models
      DONE Seed 31 perms 9 roles 26 makes
      PARTIAL No persistent dev database
    AI and future RAG
      FUTURE AI vehicle descriptions
      FUTURE RAG over documents
      FUTURE Document index and GDPR review
    Integrations
      FUTURE Auto Trader adapter
      FUTURE WhatsApp channel
      FUTURE Public inventory feed
      DONE Integration boundaries defined
    Infrastructure
      DONE Docker Compose definition
      DONE Caddyfile
      DONE Provider independent config
      PENDING CI workflows missing
      BLOCKED Hosting and domain OD-009
      DONE Local scratch PostgreSQL
    Testing
      DONE 26 security integration tests
      DONE 3 unit and arch tests
      PARTIAL Testcontainers DB only
      PENDING Lifecycle tests
      PENDING Concurrency tests
      PENDING NFR load tests
      PENDING Frontend unit tests
    Delivery
      PENDING MS-2 vehicle core
      BLOCKED MS-3 publication gates OD-004
      BLOCKED MS-4 VAT boundary OD-002
      BLOCKED MS-5 reservation terms OD-003
      PENDING MS-6 insight
      PENDING MS-7 hardening
      PENDING MS-8 release
    Risks
      PENDING RISK-001 document exposure
      PARTIAL RISK-002 cost leakage ungated
      PENDING RISK-003 double sale
      PENDING RISK-004 status drift
      DONE RISK-006 no MFA accepted
      DONE C drive almost full REC-CTX-01
      DONE Zero git commits REC-CTX-02
    Open decisions
      BLOCKED OD-002 VAT boundary
      BLOCKED OD-004 publication gates
      BLOCKED OD-005 discount approver
      BLOCKED OD-009 hosting SMTP
      PENDING OD-003 reservation terms
      PENDING OD-006 retention
      PENDING OD-012 customer data
```

## 3. Reading the map against the repository

Each branch maps to a real artefact. Use this table to jump from the map to the code.

| Branch | Primary evidence |
|---|---|
| Product | `docs/product/PRODUCT_REQUIREMENTS.md`, `docs/product/USER_STORIES.md`, `docs/TRACEABILITY_MATRIX.md` |
| Architecture | `docs/architecture/SYSTEM_ARCHITECTURE.md`, `backend/src/test/java/com/cargem/platform/arch/ModuleBoundaryTest.java` |
| Frontend | `frontend/src/app/App.tsx`, `frontend/src/lib/api-client.ts`, `frontend/e2e/` |
| Authentication | `backend/src/main/java/com/cargem/identity/internal/service/AuthenticationService.java`, `PasswordService.java` |
| Authorization | `backend/src/main/java/com/cargem/identity/api/Permissions.java`, `RoleAdminService.java`, `docs/architecture/SECURITY_DESIGN.md` |
| Dashboard | `frontend/src/routes/dashboard/DashboardPage.tsx` (empty shell) |
| Inventory | `backend/src/main/resources/db/migration/V10__inventory_core.sql`, `V12__inventory_reference_data.sql` |
| Lifecycle | `vehicles.status` column in `V10__inventory_core.sql`; no transition command yet |
| Media | `backend/src/main/resources/db/migration/V11__files.sql` |
| Audit | `backend/src/main/java/com/cargem/audit/`, `V6__audit.sql` |
| Database | `backend/src/main/resources/db/migration/` (V1–V12) |
| Infrastructure | `docker/compose.yml`, `docker/Caddyfile`; `.github/` absent |
| Testing | `backend/src/test/java/com/cargem/`, `backend/build/test-results/` |
| Risks | `docs/engineering/RISK_REGISTER.md` |
| Open decisions | `docs/engineering/DECISIONS.md` §5 |

## 4. What the map makes obvious

1. **The identity spine is solid; the business spine does not exist.** `platform`, `identity` and
   `audit` are real, tested code. `inventory`, `procurement`, `sales`, `dashboard` and `reporting`
   are empty of implementation.
2. **MS-2 is schema-only.** Three migrations describe the vehicle world, but no Java module, no
   endpoint and no screen consumes them. The migrations are untested by any automated suite and
   predate the last green build.
3. **Field gating — the product's sharpest privacy requirement — is not implemented**, because it
   belongs to the inventory features that do not exist yet.
4. **Two recovery-critical environment facts** (full C: drive, zero git commits) sit alongside the
   feature map because they threaten the work itself, not just the delivery.
