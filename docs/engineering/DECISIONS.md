# Cargem Inventory — Architecture and Product Decisions

> **Owner:** Technical Lead
> **Canonical artefacts:** `ADR-*` records, open decisions `OD-*`
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [SYSTEM_ARCHITECTURE.md](../architecture/SYSTEM_ARCHITECTURE.md) · [ERD.md](../architecture/ERD.md) · [SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md) · [RISK_REGISTER.md](./RISK_REGISTER.md)

---

## 1. How decisions are recorded

Each ADR states context, decision, alternatives considered, consequences and status. An ADR is immutable once accepted; a later decision supersedes it rather than editing it. Open decisions are tracked separately as `OD-*` and must be answered before the milestone that depends on them.

Statuses: `Accepted`, `Superseded by ADR-nnn`, `Deprecated`, `Proposed`.

## 2. ADR index

| ADR | Title | Status | Milestone affected |
|---|---|---|---|
| ADR-001 | Modular monolith over microservices | Accepted | MS-0 |
| ADR-002 | Server-side sessions over JWT | Accepted | MS-1 |
| ADR-003 | React SPA over server-rendered frontend | Accepted | MS-0 |
| ADR-004 | Spring Boot 3.5 / Java 21 / Gradle Kotlin DSL | Accepted | MS-0 |
| ADR-005 | PostgreSQL 16 with Flyway | Accepted | MS-0 |
| ADR-006 | Single VPS with Docker Compose and Caddy | Accepted | MS-0 |
| ADR-007 | Local volume file storage behind an interface | Accepted | MS-2 |
| ADR-008 | GBP-only, BigDecimal money, VAT as metadata | Accepted | MS-0 |
| ADR-009 | Stored lifecycle status on `vehicles` | Accepted | MS-3 |
| ADR-010 | No row-level data scoping in MVP; field gating instead | Accepted | MS-1 |
| ADR-011 | No materialised views; indexed queries plus 60 s cache | Accepted | MS-6 |
| ADR-012 | No message broker or durable outbox | Accepted | MS-0 |
| ADR-013 | Archive instead of delete for vehicles | Accepted | MS-2 |
| ADR-014 | Code-managed permission catalog (31 codes) | Accepted | MS-1 |
| ADR-015 | No saved filters in MVP | Accepted | — |
| ADR-016 | One `stored_files` table with typed link tables | Accepted | MS-2 |
| ADR-017 | `customers` as a first-class minimal entity | Accepted | MS-5 |
| ADR-018 | Purchase header + lines; landed cost derived and snapshotted | Accepted | MS-4 |
| ADR-019 | Read-only views as the dashboard/reporting boundary | Accepted | MS-6 |
| ADR-020 | UUID public identifiers, BIGINT internal keys | Accepted | MS-0 |
| ADR-021 | Caffeine in-process caching, no Redis | Accepted | MS-6 |
| ADR-022 | Testcontainers PostgreSQL instead of H2 | Accepted | MS-0 |
| ADR-023 | Single `vehicle_files` table for images and documents | Accepted | MS-2 |
| ADR-024 | Reservation/sale commands own their status transitions | Accepted | MS-5 |
| ADR-025 | Trunk-based development with protected `main` | Accepted | MS-0 |
| ADR-026 | Forward-only migrations with expand/migrate/contract | Accepted | MS-0 |
| ADR-027 | No MFA in MVP | Accepted (risk accepted) | MS-1 |
| ADR-028 | No automated retention purge in MVP | Accepted | MS-7 |

## 3. ADR details

### ADR-001 — Modular monolith over microservices

**Context.** Cargem needs an inventory system for 5–30 staff and 1–10k vehicles. The critical operation — recording a sale — must atomically write a sale row, change vehicle status, close a reservation, append history and audit.

**Decision.** One Spring Boot deployable, one PostgreSQL database, modules enforced by package boundaries and Spring Modulith/ArchUnit.

**Alternatives.** Microservices per domain (inventory, sales, procurement): rejected because the sale transaction would need a saga, the team is small, and there is no independent scaling pressure. A frontend/backend split into separate services: rejected as the SPA is static and already separable.

**Consequences.** Local ACID transactions; simple operations and debugging. Module discipline must be actively enforced, or the monolith degrades into a ball of mud — hence `verify()` and ArchUnit in CI. Future extraction of reporting or a public feed remains feasible.

### ADR-002 — Server-side sessions over JWT

**Context.** Internal staff application, same-origin SPA behind one reverse proxy, single application instance.

**Decision.** Spring Session JDBC, `__Host-` prefixed HttpOnly cookie, CSRF cookie+header, 30 min idle / 8 h absolute, delete-by-principal on privilege change.

**Alternatives.** JWT access + refresh: rejected because instant revocation requires a denylist (reintroducing server state), token storage in the browser is a bigger XSS prize, and there is no third-party API consumer. OAuth2/OIDC with an external IdP: rejected for MVP cost and no SSO requirement (revisit if Microsoft 365 SSO becomes desirable).

**Consequences.** Immediate revocation, small client attack surface, simple mental model. Horizontal scaling beyond one app instance needs a shared session store, which Spring Session JDBC already provides.

### ADR-003 — React SPA over server-rendered frontend

**Decision.** Vite + React 18 + TypeScript, static bundle served by Caddy.

**Alternatives.** Next.js SSR: rejected because there is no SEO or public surface, and SSR adds a Node runtime and a second render path for no benefit. Thymeleaf server-rendered pages: rejected for a materially worse interactive table/dashboard experience.

**Consequences.** Clear API boundary and independent frontend builds. Requires disciplined auth handling and a first-class loading/error UX.

### ADR-004 — Spring Boot 3.5 / Java 21 / Gradle Kotlin DSL

**Decision.** Spring Boot 3.5 on Java 21 LTS with Gradle Kotlin DSL and Spring Modulith.

**Alternatives.** Maven (acceptable, but Kotlin DSL gives type-checked multi-module config); Node/NestJS backend (would unify the language but lose Spring Security's mature, well-understood authorization and session tooling).

**Consequences.** Strong typing, virtual threads available, mature ecosystem. Java 21 is the LTS baseline for the project's life.

### ADR-005 — PostgreSQL 16 with Flyway

**Context.** Need `citext` for case-insensitive email, `pg_trgm` for VRM/VIN search, partial unique indexes for "one live sale", JSONB for audit diffs.

**Decision.** PostgreSQL 16, Flyway versioned migrations, no ORM schema generation.

**Alternatives.** MySQL/MariaDB: weaker partial-index and trigram support. Hibernate `ddl-auto=update`: rejected outright — migrations must be reviewable, ordered and auditable.

**Consequences.** Strong constraint support for correctness rules. Operational burden of running Postgres is small; it is standard on a VPS.

### ADR-006 — Single VPS with Docker Compose and Caddy

**Decision.** One Ubuntu VPS, Docker Compose (Caddy, backend, frontend, Postgres), Caddy for TLS and static hosting.

**Alternatives.** Managed PaaS (Railway/Render): less control over backups and migration ordering; AWS ECS/RDS: far more infrastructure than an MVP justifies; Kubernetes: rejected as over-engineering.

**Consequences.** Cheapest and simplest to operate; single point of failure accepted (AR-03, RISK-007) with backups and a 4-hour RTO. Scaling later means moving Postgres to a managed instance and the app to a second host — the architecture permits this without code change.

### ADR-007 — Local volume file storage behind an interface

**Decision.** `FileStorage` interface, `LocalVolumeFileStorage` in MVP, files outside the web root, served only by Spring with permission checks.

**Alternatives.** S3/R2 from day one: adds credentials, network dependency and signed-URL design before volume justifies it. Serving files directly from Caddy: rejected — it bypasses authorization and auditing entirely, which is the single most serious data-exposure risk in the system (RISK-001).

**Consequences.** Simple, auditable file access, no external dependency. A migration to object storage touches one implementation class plus a one-off copy job.

### ADR-008 — GBP-only, BigDecimal money, VAT as metadata

**Decision.** All money `NUMERIC(12,2)` / `BigDecimal` scale 2 with HALF_UP, serialised as decimal strings. VAT recorded as `vat_flag`/`vat_scheme` only; no VAT calculations, no invoices.

**Alternatives.** Multi-currency: no requirement, and it would infect every price, report and comparison. Floating point: rejected, rounding errors in margin are unacceptable. Full UK margin-scheme VAT engine: legally sensitive, needs accountant sign-off, and belongs with the invoicing system (OD-002).

**Consequences.** Correct arithmetic and a clear boundary. If invoicing is ever brought in-house, VAT logic is added in one module with a dedicated ADR.

### ADR-009 — Stored lifecycle status on `vehicles`

**Context.** Commercial state (reserved, sold, delivered) could be derived from reservation/sale rows instead of stored.

**Decision.** Store all 16 statuses on `vehicles.status`, but permit writes only through transition and commercial commands, with DB checks tying `archived_at`, `previous_status`, `resume_status`, `sold_at` and `delivered_at` to the status.

**Alternatives.** Fully derived commercial state: rejected because inventory filtering, sorting and pagination by status are the most common queries, and a derived-status query would need joins plus a `CASE` on every list request. Storing duplicates without command-only writes: rejected — that is how drift happens.

**Consequences.** Fast indexed queries and a single readable field, at the cost of needing guard tests and a nightly consistency check (RISK-004). `resume_status` exists precisely so reservation release restores the correct sellable state.

### ADR-010 — No row-level data scoping in MVP; field gating instead

**Context.** The initial brief suggested a `data_scope` concept (ALL/SELLABLE/OWN).

**Decision.** All staff may read all non-archived vehicles. Confidentiality is enforced field-by-field (`view_cost`, `view_profit`, `minSellingPrice`, restricted documents, customers).

**Alternatives.** Role-level data scopes: rejected because a user with several roles creates an ambiguous union/intersection question, `OWN` had no owner column on purchases or sales, and a single-site dealership has no legitimate need to hide stock from staff. Implementing it would add complexity to every query for no business benefit.

**Consequences.** Simpler queries and clearer tests. If a multi-site or commission-based model arrives, scoping is a deliberate, separately tested feature (OD-007).

### ADR-011 — No materialised views; indexed queries plus 60 s cache

**Context.** Dashboard aggregates could be materialised.

**Decision.** Plain indexed queries against `v_*` views, with Caffeine caching for 60 s on KPI payloads.

**Alternatives.** Materialised views with `REFRESH CONCURRENTLY`: rejected for MVP because it adds staleness, a refresh scheduler, unique-index requirements and lock risk for a dataset where every aggregate runs in single-digit milliseconds at 10k rows.

**Consequences.** Real-time correct numbers; a cache lag of at most 60 s surfaced as `asOf`. Revisit if a query exceeds ~1 s in production.

### ADR-012 — No message broker or durable outbox

**Decision.** Synchronous domain commands; after-commit listeners for email, notifications and cache eviction. No RabbitMQ/Kafka, no transactional outbox table.

**Alternatives.** Outbox + worker: rejected because nothing consumes events in MVP; an unconsumed outbox is pure overhead and unbounded growth. Spring Modulith events are used in-process for structure, not persistence.

**Consequences.** One less moving part and fewer failure modes. When CRM/WhatsApp/Auto Trader integrations arrive, an outbox is introduced together with its first consumer, as a separate ADR.

### ADR-013 — Archive instead of delete for vehicles

**Decision.** No `inventory.delete` permission. Archive is the normal end state; hard delete exists only for DRAFT vehicles with no financial or document rows.

**Alternatives.** Soft-delete everywhere with a `deleted` filter: rejected because it makes every query carry lifecycle semantics and encourages data to disappear. Hard delete: rejected for financial and audit integrity.

**Consequences.** Historical reporting stays correct; stock histories remain auditable. Archived vehicles remain visible through an explicit filter and are excluded from operational lists.

### ADR-014 — Code-managed permission catalog (31 codes)

**Context.** The planning draft proposed 37 granular codes including `inventory.delete`, `inventory.export` and `permissions.manage`.

**Decision.** 31 codes, seeded by migration and reconciled at startup; the catalog is read-only via API; no runtime permission creation; `inventory.export` folded into `reports.export`; `inventory.delete` removed with archive instead; `permissions.manage` removed because runtime permission creation is an escalation vector.

**Alternatives.** Editable permissions: rejected for the escalation risk and the confusion of dangling codes. Fewer, coarser codes: rejected because cost visibility, pricing and approval genuinely separate roles.

**Consequences.** Stable contract between docs, seed data and tests. Adding a capability means a migration plus documentation, which is an acceptable, reviewable cost.

### ADR-015 — No saved filters in MVP

**Decision.** Filters live in the URL. No persistence of named filter sets.

**Alternatives.** A `saved_filters` table with CRUD: deferred — no proven demand, and URL state covers sharing.

**Consequences.** One less table, endpoint and test suite. Revisit after UAT feedback.

### ADR-016 — One `stored_files` table with typed link tables

**Context.** The draft had separate `vehicle_images` and `vehicle_documents` tables plus a `stored_files` table.

**Decision.** `stored_files` holds blob metadata once; `vehicle_files` and `purchase_files` link it with `kind`, `category`, `visibility`, ordering and primary flags.

**Alternatives.** Duplicated blob columns in each domain table: rejected — two upload pipelines, two validation paths, two audit implementations that inevitably diverge.

**Consequences.** One upload/download implementation. Image-specific attributes (`width`, `height`, `thumbnail_key`) live on `stored_files` and are null for PDFs.

### ADR-017 — `customers` as a first-class minimal entity

**Context.** The draft had reservations and sales without a buyer entity.

**Decision.** Minimal `customers` table (individual/trade, contact, address, optional licence, consent) owned by the `sales` module, with `customers.view/manage` permissions.

**Alternatives.** Free-text buyer name on the sale: rejected — you cannot reserve "for a customer" without a customer, cannot report repeat buyers, and cannot honour a data-subject request reliably.

**Consequences.** Personal data enters scope: classification, retention and access controls documented in SECURITY_DESIGN §11.

### ADR-018 — Purchase header + lines; landed cost derived and snapshotted

**Decision.** `vehicle_purchases` is a header; `vehicle_purchase_lines` link vehicles with amounts. All money flows through `vehicle_costs`, which is the single ledger. Landed cost is derived by query and snapshotted into a sale at creation.

**Alternatives.** A `purchase_price` column on `vehicles`: rejected as a second source of truth that drifts from the invoice. Prep cost posted manually: rejected — it double-posts and breaks margin.

**Consequences.** `UNIQUE (source_type, source_id)` guarantees idempotent cost posting. One-vs-many invoices are both representable. Landed cost is one join away and never stale.

### ADR-019 — Read-only views as the dashboard/reporting boundary

**Decision.** `dashboard` and `reporting` query named `v_*` views with read-only SQL instead of importing other modules' internals.

**Alternatives.** Duplicate the domain logic in the reporting module: rejected — two definitions of days-in-stock guarantee two different numbers. Cross-module imports: rejected by module verification and creates coupling.

**Consequences.** A deliberate, documented exception to strict module isolation, enforced by ArchUnit rules that forbid internal imports and writes. Views must be reviewed like schema changes.

### ADR-020 — UUID public identifiers, BIGINT internal keys

**Decision.** BIGINT identity primary keys; `public_id UUID` for API resources.

**Alternatives.** UUID primary keys: rejected for index size and random insert patterns. Sequential ids in URLs: rejected — they support enumeration and, combined with any missing check, IDOR.

**Consequences.** Compact indexes and non-enumerable URLs. Note that sequential ids remain for users, roles and notifications, where the permission check is the control, not the identifier.

### ADR-021 — Caffeine in-process caching, no Redis

**Decision.** Caffeine caches for dashboard, settings, permission catalog and security version.

**Alternatives.** Redis: rejected — one instance, small working set, and an extra service to operate and secure.

**Consequences.** Cache is lost on restart (harmless), and a future second instance needs a distributed cache for correctness of the security-version cache, though the DB remains authoritative.

### ADR-022 — Testcontainers PostgreSQL instead of H2

**Decision.** Integration tests run against PostgreSQL 16 via Testcontainers.

**Alternatives.** H2 in PostgreSQL mode: rejected — it cannot faithfully reproduce partial unique indexes, `citext`, `pg_trgm` or row-locking behaviour, which are exactly the mechanisms under test.

**Consequences.** Slower CI (~5 min for the container) and Docker required on the runner; correctness is worth it.

### ADR-023 — Single `vehicle_files` table for images and documents

**Decision.** One link table with `kind` discriminating `IMAGE` from `DOCUMENT`.

**Alternatives.** Two link tables: rejected for the same reason as ADR-016 — the >=3 images publication guard, visibility rules and audit would be implemented twice.

**Consequences.** Partial unique index for one primary image per vehicle; a discriminator check ties category to kind.

### ADR-024 — Reservation/sale commands own their status transitions

**Decision.** `POST /reservations` and `POST /sales` perform the status change; the generic transition endpoint refuses `RESERVED` and `SOLD` targets.

**Alternatives.** Client calls transition then creates the sale: rejected — a two-call flow permits a sold vehicle without a sale, or two sales for one vehicle. This was the single most important correction in the design review.

**Consequences.** Atomicity and the partial unique indexes combine to make double sale impossible. The transition matrix documents the commercial edges as "via sales command" (TR-014…TR-018, TR-021).

### ADR-025 — Trunk-based development with protected `main`

**Decision.** Short-lived branches, squash merge, one approval, required checks, no direct pushes.

**Alternatives.** GitFlow with long-lived `develop`/`release`: rejected for a small team deploying continuously; it adds merge overhead and delays feedback.

**Consequences.** Fast integration, small reviews. Requires feature flags for incomplete work rather than long branches (none needed in MVP beyond route gating).

### ADR-026 — Forward-only migrations with expand/migrate/contract

**Decision.** Flyway, never edit an applied migration, additive deploy-compatible migrations, destructive changes in a later release.

**Alternatives.** Auto-DDL: rejected. Down-migrations in production: rejected — down scripts are rarely correct and destroy data.

**Consequences.** Rollback is image-based. A bad migration is fixed forward; restoring from backup is an incident-level action.

### ADR-027 — No MFA in MVP

**Decision.** Username/password with strong policy, lockout, throttling, short sessions, single admin session, and IP/VPN restriction for admin and cost-bearing views in production. MFA deferred.

**Alternatives.** TOTP now: adds enrolment, recovery codes, reset procedure and support burden; not required for MVP acceptance. A mail OTP: weaker than TOTP and adds a dependency on email deliverability at login.

**Consequences.** Accepted risk AR-01/RISK-006 with compensating controls; reviewed post-MVP (OD-001). This is a conscious decision, not an oversight.

### ADR-028 — No automated retention purge in MVP

**Decision.** Retention periods are documented and enforced operationally (manual), with no scheduled deletion.

**Alternatives.** Automated purge jobs: rejected for MVP because deleting financial evidence is irreversible and the retention schedule needs accountant/legal sign-off (OD-006).

**Consequences.** Data grows; storage is cheap and volumes are small. Manual purges are logged in the runbook and audited.

## 4. Superseded planning assumptions

| Planning draft | Superseded by | Reason |
|---|---|---|
| 37 permissions | ADR-014, 31 codes | Removed delete/export/permissions.manage; consolidated |
| `data_scope` ALL/SELLABLE/OWN on roles | ADR-010 | Ambiguous for multi-role users; no requirement |
| `vehicles.purchase_price` column | ADR-018 | Duplicate source of truth |
| `sales(vehicle_id)` unique | ADR-024 / ERD §6.3 partial index | Blocked legitimate resale after cancellation |
| Separate `vehicle_images` + `vehicle_documents` | ADR-016, ADR-023 | Two implementations of the same rules |
| Materialised dashboard views | ADR-011 | Unnecessary complexity at this scale |
| Transactional outbox for future integrations | ADR-012 | No consumer exists |
| `inventory.delete` permission | ADR-013 | Audit and financial integrity |
| `permissions.manage` | ADR-014 | Privilege-escalation risk |
| No customer entity | ADR-017 | A sale needs a buyer |

## 5. Open decisions

These require business or owner approval. Each lists the default in force until decided.

| ID | Decision needed | Owner | Default if unresolved | Required by |
|---|---|---|---|---|
| OD-001 | Enable MFA (TOTP) after MVP? | Director / Admin | No MFA, compensating controls (AR-01) | Post-MVP |
| OD-002 | Confirm VAT invoices are issued by an external accounting system, and that stock is sold under the margin scheme | Finance / Director | VAT recorded as metadata only; no invoices generated | MS-4 |
| OD-003 | Reservation policy: default expiry, deposit requirements, cancellation and refund terms | Sales Manager | 7 days, deposit optional, terms configurable | MS-5 |
| OD-004 | Publication gate values: minimum images, required documents, approval requirements | Inventory Manager | 3 images, `V5C` + `HPI_CHECK`, gates configurable | MS-3 |
| OD-005 | Discount approval: who approves below-minimum sales and whether a margin threshold also triggers approval | Director | `SALES_MANAGER` holds `inventory.approve`; limits configurable | MS-4 |
| OD-006 | Retention schedule sign-off (audit 6 years, customers 7 years, files life of vehicle + 1 year) | Director / accountant | Documented but unenforced | Before release |
| OD-007 | Single-site only for MVP, or multi-site scoping required | Director | Single site | Before MS-2 |
| OD-008 | Backup RPO/RTO sign-off and off-box destination | Director / Admin | 24 h / 4 h, object storage | MS-7 |
| OD-009 | Hosting, domain and SMTP provider selection; credentials provisioned | Admin | Provider-independent configuration; env vars only | Before staging |
| OD-010 | Final permissions for `HR_MANAGER` and `EMPLOYEE` | Director | As seeded (read-only) | Post-MVP |
| OD-011 | Auto Trader integration timing and account credentials | Director | Not integrated | Post-MVP |
| OD-012 | Whether customer personal data may be stored at all in MVP, or only held in the finance system | Director / DPO | Store minimal customer records (ADR-017) | MS-5 |

Open decisions are reviewed at the start of every milestone. Any that blocks a milestone is escalated rather than silently defaulted.

### 5.1 Status of decisions reviewed at the MS-0/MS-1 boundary (2026-11-30)

The project owner reviewed the blockers and confirmed the following. **None of these is a final
business decision**; each remains open with an agreed interim position and an explicit constraint
that the corresponding behaviour must be configurable, not hard-coded.

| ID | Interim position agreed | Constraint recorded | Remains open because |
|---|---|---|---|
| OD-003 | 7-day default expiry; deposit optional; deposit amount recorded | Duration, deposit requirement, cancellation and refund terms must all be settings, not constants | Commercial terms are a Sales Manager decision |
| OD-004 | Publish requires price, minimum price, 3 images, `V5C` + `HPI_CHECK`, passing inspection | Gate values and any approval requirement must be settings; a vehicle cannot be published while a gate fails | Inventory Manager sets the real gate values |
| OD-005 | `SALES_MANAGER` holds `inventory.approve` and approves below-minimum sales | Approval must be role-based with configurable thresholds; every request, approval, rejection and change is audited | Director sets the hierarchy and limits |
| OD-009 | Infrastructure stays provider-independent; domain, SMTP, storage and other infrastructure arrive only as environment variables | No provider, domain or paid SMTP service is committed; no credentials are invented or committed | Final deployment plan needs approval |

**Consequences for the codebase, in force from MS-1 onward:**

1. No provisional business value may be written as a literal in application code. OD-003, OD-004 and OD-005 values live in `system_settings` and are read at runtime.
2. `system_settings` gains a `pending_approval` flag and an `approved_by`/`approved_at` pair so a value can be operational while still marked as awaiting business sign-off.
3. The values seeded for these three decisions are recorded with `pending_approval = true` and named in this table. Removing that flag is a governance action, not a code change.
4. Before MS-3, MS-4 and MS-5 begin, these three decisions will be presented again with their recorded defaults and recommended alternatives for explicit approval.
5. Changing an interim value is a `SETTING_CHANGED` audit event with the actor, old value and new value.
