# Cargem Platform — Remaining Development Roadmap

> **Owner:** Technical Lead
> **Canonical artefacts:** per-milestone recovered scope, remaining work, exit criteria, next milestone
> **Status:** Recovery artefact — 2026-11-30
> **Related:** [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md) (definitions) · [PROJECT_RECOVERY_REPORT.md](./PROJECT_RECOVERY_REPORT.md) · [RECOVERY_CHECKLIST.md](./RECOVERY_CHECKLIST.md) · [RECOVERY_DECISIONS.md](./RECOVERY_DECISIONS.md)

This document **does not redefine** milestones. `MS-0`…`MS-8` keep the scope in
[IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md). Here we recover, for each milestone,
what is actually done, what remains, and what gates it — reconstructed from the repository.

## 0. Where development stopped

| Fact | Evidence |
|---|---|
| MS-0 delivered | Compose/Caddy/skeleton present; bootstrap admin logs success |
| MS-1 delivered | 26 security + unit/arch tests green; TypeScript compiles; bundle built |
| MS-2 **in progress, schema only** | `V10`–`V12` written 21:57, **after** the 21:38 green build; no `com.cargem.inventory` Java; no inventory routes |
| Session died | C: filled (0.85 GB free); no further commits or builds |

**The next unfinished milestone is MS-2 — Vehicle core, media and search.**

## 1. Milestone status table

| MS | Name | Status | Evidence | Ready to resume? |
|---|---|---|---|---|
| MS-0 | Foundation & walking skeleton | **COMPLETE** | `backend/`, `docker/`, `scripts/`, `frontend/dist` | — |
| MS-1 | Identity, auth, RBAC, user admin | **COMPLETE** | 26 security tests + unit/arch green; admin UI present | — |
| MS-2 | Vehicle core, media, search | **IN PROGRESS (schema only)** | `V10`–`V12` apply cleanly; no Java/endpoints/UI | **Yes — after §2 preconditions** |
| MS-3 | Lifecycle, inspection, prep | NOT STARTED | no transition command, no history table | **BLOCKED** — OD-004 |
| MS-4 | Procurement, suppliers, costs, pricing | NOT STARTED | no module | **BLOCKED** — OD-002, OD-005 |
| MS-5 | Customers, reservations, sales, delivery | NOT STARTED | no module | **BLOCKED** — OD-003, OD-012 |
| MS-6 | Dashboard & reports | NOT STARTED | empty dashboard shell | Depends on MS-5 |
| MS-7 | Audit UI, settings, notifications, hardening | PARTIAL | audit writer done; settings read endpoint only | Depends on MS-6 |
| MS-8 | UAT & release | NOT STARTED | — | Depends on MS-7, OD-009 |

## 2. Preconditions before resuming MS-2

These come from the recovery, not the original plan. They protect the existing work.

| # | Precondition | Why | Reference |
|---|---|---|---|
| P1 | Free disk space on C: | The previous session died from a full disk | RD-002 |
| P2 | Create the baseline Git commit | Zero commits exist; the tree is the only copy | RD-003 |
| P3 | Stand up a persistent dev database (Compose/5433-class port) | No DB holds V10–V12 | RD-004 |
| P4 | Re-confirm **OD-007 single-site** | Its due date ("Before MS-2") has arrived | RECOVERY_DECISIONS §2.1 |
| P5 | Rebuild so V10–V12 compile, and re-run the 35-test baseline | Migrations have never been built | RECOVERY_CHECKLIST §3 |

## 3. MS-2 — recovered scope and remaining work

### 3.1 Original scope (unchanged, from IMPLEMENTATION_ROADMAP §4)

FRs: **FR-VEH-001…005 · FR-MEDIA-001…006 · FR-SRCH-001…004, 006**
Exit: create/edit/detail/delete-draft; 30-image and 100-document limits; download denied without
permission and 404 on the direct path; filters/sort/pagination meet NFR-001.
Demo: intake a vehicle with photos and a V5C, find it by partial VRM, open it, edit mileage.
Tests: **TST-VEH-001…005 · TST-SRCH-001…007 · TST-FILE-001…011 · NFR-001**.

### 3.2 Implemented

| Item | Status | Evidence |
|---|---|---|
| Inventory schema (vehicles, makes/models, locations, numbering sequence) | DONE | `V10__inventory_core.sql` applies cleanly |
| Files schema (`stored_files`, `vehicle_files`) | DONE | `V11__files.sql` applies cleanly |
| Reference data (26 makes, 80 models) | DONE | `V12` idempotent inserts verified |
| Stock-ID sequence table | DONE (table) | `numbering_sequences` |

### 3.3 Remaining

| Area | Remaining work | FR |
|---|---|---|
| Module skeleton | `com.cargem.inventory.{api,internal.{domain,service,repo,web}}`, `@NamedInterface`, ArchUnit wire-up | — |
| Entities & repos | JPA entities aligned to V10/V11; repositories with `Optional` returns | — |
| Vehicle CRUD | Create/edit/detail/delete-draft; DTOs; validation; `@PreAuthorize` per endpoint | FR-VEH-001,003,004,005 |
| Stock ID & uniqueness | `CGM-<year>-<sequence>` under concurrency; duplicate VIN/VRM → specific 409 | FR-VEH-002 |
| Media pipeline | Upload (magic bytes, 20 MB, EXIF re-encode, thumbnails), reorder/primary, soft-delete, gated `GET /files/{publicId}` with download headers, audited | FR-MEDIA-001…006 |
| Search | Trigram keyword, multi-filters, whitelisted sort + tiebreaker, pagination (25/100), archived filter | FR-SRCH-001…004,006 |
| Frontend | List + filter bar, intake wizard, detail shell (Overview/Documents/Images/History), uploader/gallery, edit form, all four states | ROUTE-* |
| Tests | TST-VEH-*, TST-SRCH-*, TST-FILE-*, NFR-001 load | — |
| Docs | ERD/API/UI/traceability updates; OpenAPI + TS client (`frontend/src/generated` does not exist yet) | — |

### 3.4 Exit criteria (from the roadmap, restated)

- Every in-scope `Must` FR traced to a passing test.
- Every new endpoint in the permission matrix with an unauthorised test (the matrix harness exists).
- Audit events emitted for vehicle create/update/delete, document upload/download/delete and verified.
- OpenAPI regenerated; TypeScript client generated and committed.
- UI states: loading, empty, error, 403 (+ inventory-specific states).
- Staging demo of the demo script; no S1/S2 defects.
- Milestone report authored in `docs/engineering/MILESTONE_REPORTS/MS-2.md`.

## 4. MS-3 — Lifecycle, inspection, preparation

| Item | State | Gate |
|---|---|---|
| Original scope | FR-LIFE-001,002,003,008,010,011; TST-LIFE-001…015 | — |
| Implemented | `vehicles.status`/`resume_status`/`previous_status` columns only | — |
| Remaining | Transition command, `TR-` matrix in code, guards (publication P1–P8, inspection, prep), `vehicle_status_history`, inspection templates/records (JSONB), prep tasks + idempotent cost posting, archive/unarchive, expiry job stub, transition UI + history timeline + checklist panel | MS-2 |
| Blocking decisions | **OD-004** publication gate values (interim seeded, `pending_approval`) | Owner |
| Exit | 100% of `TR-` rows tested legal + forbidden; guards list every unmet requirement; inspection snapshot immutable; prep cost posted once |

## 5. MS-4 — Procurement, suppliers, costs, pricing

| Item | State | Gate |
|---|---|---|
| Original scope | FR-PROC-001…007, FR-VEH-006, FR-LIFE-009 | — |
| Implemented | `supplier_id` FK and price columns on `vehicles` only | — |
| Remaining | Suppliers, purchase header/lines with approval, `vehicle_costs` ledger (`UNIQUE(source_type,source_id)`), derived landed cost, pricing + approval, `FieldAccessPolicy` cost gating | MS-2, MS-3 |
| Blocking decisions | **OD-002** VAT boundary · **OD-005** discount approver | Owner |
| Exit | Duplicate-invoice protection; approved purchase unlocks TR-003; landed cost = ledger sum; below-minimum needs approval |

## 6. MS-5 — Customers, reservations, sales, delivery

| Item | State | Gate |
|---|---|---|
| Original scope | FR-SALE-001…005, FR-LIFE-004…007 | — |
| Implemented | Nothing | — |
| Remaining | Customers, reservations with expiry, sales with snapshot + approval, cancellation, delivery, lock ordering (vehicle→reservation→sale→costs), idempotency keys | MS-4 |
| Blocking decisions | **OD-003** reservation terms · **OD-012** customer data | Owner |
| Exit | Concurrent sale yields one 201 + one 409; cancelled sale resellable; snapshot frozen; expiry job restores status |

## 7. MS-6 — Dashboard & reports

| Item | State | Gate |
|---|---|---|
| Original scope | FR-DASH-001…005, FR-RPT-001…005 | — |
| Implemented | Empty dashboard route | — |
| Remaining | `v_*` read-only views, dashboard endpoints with field-gated cards, 8 reports, streaming CSV/XLSX with injection escaping, export limits + audit, caching | MS-5 |
| Exit | KPIs reconcile with reports; financial cards absent per permission; 10k-row export < 30 s; export audited |

## 8. MS-7 — Audit UI, settings, notifications, hardening

| Item | State | Gate |
|---|---|---|
| Original scope | FR-AUD-001…004, FR-SYS-001…003 | — |
| Implemented | Audit writer + `AuditAction` enum; `SettingsController` (pending-approval read) | — |
| Remaining | Audit query API + redaction + UI; full settings API/UI with masking; notification module + centre; rate-limit tuning; ZAP + axe; restore drill | MS-6 |
| Exit | Audit immutable and queryable; settings changes take effect; ZAP + axe clean; restore drill evidenced |

## 9. MS-8 — UAT & production release

| Item | State | Gate |
|---|---|---|
| Implemented | Nothing | — |
| Remaining | UAT scripts, defect triage, production provisioning (**OD-009**), domain/TLS, SMTP, backups, monitoring, runbook, go-live checklist | MS-7, OD-009 |
| Exit | `MVP_ACCEPTANCE_CHECKLIST.md` signed; no S1/S2 defects; deploy/backup/rollback drills done |

## 10. Dependency-ordered next steps

```mermaid
graph TD
    A[Recovery preconditions P1-P5] --> B[MS-2 Vehicle core]
    B --> C[MS-3 Lifecycle BLOCKED OD-004]
    B --> D[MS-4 Procurement BLOCKED OD-002 OD-005]
    C --> D
    D --> E[MS-5 Commercial BLOCKED OD-003 OD-012]
    E --> F[MS-6 Insight]
    C --> F
    F --> G[MS-7 Hardening]
    G --> H[MS-8 Release BLOCKED OD-009]
```

## 11. The single next milestone

**MS-2 — Vehicle core, media and search.**

Rationale:

1. It is the milestone in progress; the schema (V10–V12) is already committed to the design and just
   needs the code that consumes it.
2. Its dependency (MS-1) is complete and green.
3. Every later milestone references a vehicle, so nothing else can start first.
4. Only precondition P4 (re-confirm OD-007 single-site) needs a business word; the rest (P1–P3, P5)
   are recovery actions the owner can approve immediately.

Do **not** start MS-3, MS-4 or MS-5 before their blocking decisions are answered — they are recorded
in [RECOVERY_DECISIONS.md](./RECOVERY_DECISIONS.md) §2 and must not be silently defaulted.
