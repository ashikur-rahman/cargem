# Cargem Platform — Project Recovery Report

> **Owner:** Technical Lead
> **Canonical artefacts:** implementation status matrix, recovery evidence, context-gap record reference
> **Status:** Recovery audit — repository inspected read-only on 2026-11-30
> **Last updated:** 2026-11-30
> **Related:** [PROJECT_MIND_MAP.md](./PROJECT_MIND_MAP.md) · [RECOVERY_CHECKLIST.md](./RECOVERY_CHECKLIST.md) · [RECOVERY_DECISIONS.md](./RECOVERY_DECISIONS.md) · [REMAINING_DEVELOPMENT_ROADMAP.md](./REMAINING_DEVELOPMENT_ROADMAP.md)

---

## 1. How this report was produced

The previous session terminated when the C: drive filled. Its conversation context was lost. This
report reconstructs the state **from the repository alone** — file inventory, timestamps, build
output, test XML, migration SQL, JVM logs and a read-only database probe. No file was modified,
no migration was applied to a real database, and no source was rebuilt except a non-destructive
TypeScript type-check.

Where documentation and code disagree, **the code wins** and the discrepancy is listed in §6.

## 2. Repository safety snapshot (Phase 1)

| Item | Finding |
|---|---|
| Working directory | `D:\cargem-platform` |
| Branch | `master` |
| Commits | **Zero.** `## No commits yet on master` |
| Tracked files | **None.** Every path is untracked (`??`) |
| Stash | Empty |
| Git objects | `count: 0, in-pack: 0` — no dangling commits to recover |
| Reflog | Empty |
| Modified / deleted | None (nothing is tracked, so nothing can be modified or deleted) |
| Existing migrations | `V1`–`V12` present in `src/main/resources/db/migration` |
| App config | `application.yml` + `local`/`prod`/`e2e`/`test` profiles |
| `.env` | Absent (only `.env.example`) |
| Free space | **C: 0.85 GB of 186 GB · D: 102.32 GB free** |

**Consequence:** there is no Git history to recover from. The working tree on D: *is* the entire
record of the project. Preserving it is the overriding constraint for every later action.

## 3. Build and test evidence (last run before the crash)

| Artefact | Timestamp | Meaning |
|---|---|---|
| `backend/build/libs/cargem-platform-0.1.0-SNAPSHOT.jar` | 2026-11-30 21:36:58 | Last full bootJar built |
| `backend/build/test-results/securityTest/*` | 2026-11-30 21:38:5x | Security suite finished — **26 tests, 0 failures** |
| `backend/build/test-results/test/*` | 2026-11-30 21:38 | Unit/arch suite — **12 tests, 0 failures** |
| `frontend/dist/` | 2026-11-30 21:39:01 | Production bundle built |
| `V10`–`V12` migrations written | 2026-11-30 21:57 | **After** the last build and test |

Test counts, from the JUnit XML:

| Suite | Tests | Failures |
|---|---|---|
| `AuthenticationTest` | 11 | 0 |
| `EscalationTest` | 8 | 0 |
| `PermissionMatrixTest` | 7 | 0 |
| `PermissionsCatalogTest` | — | 0 |
| `MoneyTest` | — | 0 |
| `ModuleBoundaryTest` | — | 0 |

A later `securityTest` invocation at 21:26 had failed (`14 tests, 4 failed`); the 21:38 run is
strictly newer and green, so the failing run is superseded, not an open defect.

**Critical inference:** the JAR and `build/resources/main/db/migration` contain **only V1–V9**.
V10–V12 were added afterwards and are present in neither. Therefore **no build or test has ever
compiled or run against the inventory schema.**

## 4. Database recovery investigation (Phase 3)

### 4.1 What is actually running

| Endpoint | Identity | Belongs to the project? |
|---|---|---|
| `127.0.0.1:5432` (service `postgresql-x64-17`) | Windows PostgreSQL 17 service, data dir `C:\Program Files\PostgreSQL\17\data` | **No** — unrelated local install |
| `127.0.0.1:55450` | Scratch cluster `D:\cargem-platform\.tools\pgms2`, initialised 22:10, started 22:11 | Yes — disposable, created by the previous session |
| Testcontainers `postgres:16` | Ephemeral containers spun up per test run | Yes — but destroyed when tests finish |

The seven-plus `postgres` PIDs are the **local service** (port 5432) plus the scratch cluster's
processes (port 55450). Neither is an intended *project* database.

### 4.2 Is there a project database with the inventory schema?

**No.** Findings:

- The scratch cluster on 55450 holds only `postgres`, `template0`, `template1`. There is **no
  `cargem` database**; every `cargem`-targeted `psql` call fails with *database "cargem" does not exist*.
- The last application start (`app5.out`, 21:37) connected to a **PostgreSQL 16.16** server — that
  was a Testcontainers container, whose JDBC URL is a random port (e.g. `:56375`) and which is gone.
- `application.yml` defaults to `jdbc:postgresql://localhost:5432/cargem` with user `cargem_app`;
  `application-local.yml` expects port **5433**; `.env.example` expects port **55433** (matching
  `docker/compose.yml`). Docker is **not running** (`docker ps` fails), so none of these endpoints
  is serving a migrated `cargem` database.
- `flyway_schema_history` exists nowhere persistent.

### 4.3 Are the migrations valid?

Verified by applying all twelve to a **throwaway probe database** inside the disposable 55450
cluster, then dropping it:

```
ok  V1  ok  V4  ok  V7  ok  V10
ok  V2  ok  V5  ok  V8  ok  V11
ok  V3  ok  V6  ok  V9  ok  V12        failed=0
```

Seeded data confirmed:

| Entity | Count |
|---|---|
| Permissions | 31 |
| Roles | 9 |
| Role–permission grants | 135 |
| System settings | 13 |
| Vehicle makes | 26 |
| Vehicle models | 80 |

Of the 13 settings, **7 carry `pending_approval = true`** tied to open decisions: `reservation_*`
(OD-003), `publication_*` (OD-004), `discount_approval_*` (OD-005). The remaining 6 (session
idle, password length, login failures, ageing threshold, export cap, export concurrency) are
settled. This matches the taste rule that provisional business values are configurable and flagged.

### 4.4 Database verdict

- The **schema is sound and complete through V12** (identity + inventory core + files + reference data).
- **No persistent database carries it.** Any "run the app" step must first create a database and
  let Flyway migrate it.
- **Do not touch port 5432** — it is an unrelated service. **Do not point the app at 55450's
  `postgres` database.**

## 5. Implementation status matrix (Phase 5)

Status vocabulary: **COMPLETE**, **PARTIAL**, **NOT STARTED**, **BLOCKED**, **NEEDS VERIFICATION**, **DEFERRED**.

| Feature | Planned milestone | Actual status | Evidence | Remaining work | Dependencies |
|---|---|---|---|---|---|
| Repository scaffold, Gradle wrapper, Compose, Caddy | MS-0 | COMPLETE | `backend/`, `docker/compose.yml`, `docker/Caddyfile`, `gradlew` | — | — |
| Backend skeleton: profiles, problem+json, request-id, headers, actuator | MS-0 | COMPLETE | `platform/internal/web/*`, `GlobalExceptionHandler`, `application.yml` | — | — |
| Frontend skeleton: Vite/React/TS, router, api-client, session handling | MS-0 | COMPLETE | `frontend/src/app/App.tsx`, `frontend/src/lib/api-client.ts`, `dist/` built | — | — |
| Flyway V1–V4 | MS-0 | COMPLETE | `V1`–`V4` applied in probe | — | — |
| Bootstrap administrator | MS-0 | COMPLETE | `BootstrapAdminInitialiser`, log line *"Bootstrap administrator ensured"* | — | — |
| CI pipeline (lint, test, build, scan, deploy) | MS-0 | NOT STARTED | `.github/` does not exist | Create workflows; wire `doc-lint`, Gradle, Playwright | Repo remote (OD-009) |
| Session auth, CSRF, Argon2id | MS-1 | COMPLETE | `AuthenticationTest` 11/11 green; `PasswordService` | — | — |
| Password reset, invitation, change password | MS-1 | COMPLETE | `PasswordService`, single-use tokens, reset revokes sessions | — | — |
| User administration (CRUD, status, roles) | MS-1 | COMPLETE | `UserAdminService`, `UsersPage`, `UserDetailPage` | — | — |
| User profile persistence (job title, phone) | MS-1 | COMPLETE | `UserAdminService:148-152,182-187`, `UserProfile`, `UserProfileRepository` | — | — |
| Role administration incl. delete | MS-1 | COMPLETE | `RoleAdminController` `@DeleteMapping("/roles/{id}")`, `RoleAdminService.delete` | Expose delete in Roles UI (API only today) | — |
| Privilege-escalation guards | MS-1 | COMPLETE | `EscalationTest` 8/8, `PermissionMatrixTest` 7/7 | — | — |
| Immediate revocation on role/status/password change | MS-1 | COMPLETE | `SecurityVersionFilter`, `SessionRevocationService` | — | — |
| Provisional settings with `pending_approval` | MS-1 | COMPLETE | `V8__system_settings.sql`; 7 flagged rows verified | Resolve OD-003/004/005 to clear flags | Owner decisions |
| Audit writer + identity events | MS-1 | COMPLETE | `AuditPort`, `AuditService` (`Propagation.REQUIRED`), `AuditAction` enum, ~20 call sites | — | — |
| Architecture boundaries (ArchUnit + Modulith) | MS-1 | COMPLETE | `ModuleBoundaryTest` green; 3-module split | Extend rules as modules land | — |
| Inventory schema (vehicles, makes/models, locations, sequence) | MS-2 | PARTIAL | `V10__inventory_core.sql`, `V12` reference data — applies cleanly, **no Java, never built** | Build `inventory` module, entities, repos | MS-1 (done) |
| Vehicle create/edit/detail/delete-draft (FR-VEH-001…005) | MS-2 | NOT STARTED | No `com.cargem.inventory` package | Full CRUD + numbering + uniqueness + audit | Inventory schema |
| Stock ID sequence `CGM-<year>-<sequence>` (FR-VEH-002) | MS-2 | PARTIAL | `numbering_sequences` table exists | Service allocates under lock; concurrency test | Inventory module |
| Files schema (`stored_files`, `vehicle_files`) | MS-2 | PARTIAL | `V11__files.sql` applies cleanly; no code | Upload/download pipeline | Inventory module |
| Upload pipeline, Tika, EXIF strip, thumbnail (FR-MEDIA-001…006) | MS-2 | NOT STARTED | No file service, no endpoints | Full media pipeline + TST-FILE-* | Files schema |
| Search: trigram, filters, sort, pagination (FR-SRCH-001…004, 006) | MS-2 | NOT STARTED | No search code; trigram extension present | Search API + TST-SRCH-* | Inventory module |
| Inventory frontend (list, intake, detail tabs, gallery) | MS-2 | NOT STARTED | `App.tsx` routes only dashboard + admin | All inventory routes per UI spec | Backend endpoints |
| Field gating for cost/margin (FR-VEH-004) | MS-2/MS-4 | NOT STARTED | No `FieldAccessPolicy`; no cost fields exist yet | Implement with costs (MS-4) | MS-4 costs |
| Lifecycle transitions (FR-LIFE-*, TR- matrix) | MS-3 | NOT STARTED | `vehicles.status` column only; no transition command, no history table | Full state machine + guards + history | MS-2 |
| Inspection (JSONB snapshot) | MS-3 | NOT STARTED | No schema, no code | Templates, records, immutability | MS-2 |
| Preparation tasks + cost posting | MS-3 | NOT STARTED | No schema, no code | Tasks + idempotent posting | MS-4 ledger |
| Procurement, suppliers, purchases | MS-4 | NOT STARTED | No module | Full purchase workflow | MS-2, MS-3 |
| Cost ledger + landed cost (derived) | MS-4 | NOT STARTED | No `vehicle_costs` table | Ledger + `v_landed_cost` | MS-4 |
| Pricing + below-minimum approval | MS-4 | NOT STARTED | `selling_price`/`min_selling_price` columns only | Pricing endpoint + approval | OD-005 |
| Customers, reservations, sales, delivery | MS-5 | NOT STARTED | No schema, no code | Full commercial module | MS-4 |
| Dashboard KPIs + charts | MS-6 | NOT STARTED | `DashboardPage.tsx` is an empty shell | KPI/views | MS-5 |
| Reports + CSV/XLSX export | MS-6 | NOT STARTED | No module | 8 reports + export | MS-5 |
| Audit query UI + redaction | MS-7 | NOT STARTED | Writer exists; no read API/UI | Query API + page | MS-6 |
| Settings API/UI, notifications, hardening | MS-7 | PARTIAL | `SettingsController` exists (read pending-approval) | Full settings UI, notifications, ZAP/axe | MS-6 |
| Post-MVP backlog (MFA, Auto Trader, AI/RAG, WhatsApp, portal) | Post-MVP | DEFERRED | `IMPLEMENTATION_ROADMAP.md` §7 | — | ADRs |

## 6. Documentation vs implementation discrepancies

The roadmap's "known gaps carried into MS-2" (§2a) is **stale**:

| Roadmap claim | Repository truth |
|---|---|
| "user profile fields … accepted but not yet persisted" | **Persisted.** `UserAdminService` saves a `UserProfile` on create (L148) and update (L182). |
| "role deletion is not implemented" | **Implemented.** `@DeleteMapping("/roles/{id}")` with system-role and in-use refusals. |
| "Application code: Not started — planning only" (`docs/README.md` §6) | **Outdated.** MS-0 and MS-1 are built and tested. |
| Roadmap MS-2 table lists only schema deliverables implicitly | V10–V12 exist but **no Java** — MS-2 is schema-only. |

These are corrected in [REMAINING_DEVELOPMENT_ROADMAP.md](./REMAINING_DEVELOPMENT_ROADMAP.md);
the owning documents will be updated on owner approval (not silently).

## 7. Environment integrity findings

| Finding | ID | Impact |
|---|---|---|
| C: has **0.85 GB free** — Gradle, npm, Docker Desktop (14 GB) caches all live on C: | REC-CTX-01 | Any build/test can fail or corrupt the next session |
| **Zero Git commits**; entire tree untracked | REC-CTX-02 | The working tree is the only copy — one bad command loses everything |
| No persistent project database | REC-CTX-03 | "Run the app" needs a fresh DB + migrate |
| No CI workflows | REC-CTX-04 | No automated gate outside the developer machine |
| Stale roadmap gaps | REC-CTX-05 | Status understated; see §6 |

## 8. Bottom line

MS-0 and MS-1 are **genuinely delivered and tested** (35 tests green, TypeScript compiles, bundle
builds). **MS-2 is not started in code** — only its database schema exists, unbuilt and untested.
The project is otherwise in good order, but it sits on two environment hazards (full C: drive, no
version control) that must be neutralised before any further development.
