# Cargem Inventory — System Architecture

> **Owner:** Technical Architecture
> **Canonical artefacts:** module map, dependency rules, deployment topology, cross-cutting conventions
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [ERD.md](./ERD.md) · [API_SPECIFICATION.md](./API_SPECIFICATION.md) · [SECURITY_DESIGN.md](./SECURITY_DESIGN.md) · [DECISIONS.md](../engineering/DECISIONS.md) · [CICD_STRATEGY.md](../engineering/CICD_STRATEGY.md)

---

## 1. Architecture summary

Cargem Inventory is a **modular monolith**: one Spring Boot deployable, one PostgreSQL database, one React SPA, deployed with Docker Compose behind Caddy on a single VPS.

```mermaid
C4Context
    title Cargem Inventory — system context
    Person(staff, "Cargem staff", "Admin, Director, Inventory, Sales, Finance")
    System(app, "Cargem Inventory", "Vehicle lifecycle and stock management")
    System_Ext(smtp, "SMTP provider", "Password reset and invitation emails")
    System_Ext(backup, "Off-box backup storage", "Encrypted pg_dump and file snapshots")
    Rel(staff, app, "Uses", "HTTPS, session cookie")
    Rel(app, smtp, "Sends transactional email", "SMTP/TLS")
    Rel(app, backup, "Writes nightly backups", "restic over SFTP/S3")
```

```mermaid
C4Container
    title Cargem Inventory — containers
    Person(staff, "Staff", "Browser")
    Container(caddy, "Caddy", "Reverse proxy, TLS", "Serves SPA assets, proxies /api")
    Container(web, "React SPA", "TypeScript, Vite", "Static bundle in Caddy")
    Container(api, "Spring Boot API", "Java 21", "REST /api/v1, sessions, RBAC, domain logic")
    ContainerDb(db, "PostgreSQL 16", "Database", "Business data, sessions, audit")
    ContainerDb(files, "Upload volume", "Filesystem", "Images and documents, outside web root")
    System_Ext(smtp, "SMTP provider", "Email")
    Rel(staff, caddy, "HTTPS")
    Rel(caddy, web, "Serves / and /assets")
    Rel(caddy, api, "Proxies /api/*")
    Rel(api, db, "JDBC, HikariCP")
    Rel(api, files, "Reads/writes via FileStorage")
    Rel(api, smtp, "SMTP")
```

## 2. Why a modular monolith (ADR-001)

| Criterion | Monolith | Microservices |
|---|---|---|
| Team size (1–3 developers) | Suits | Requires platform ownership per service |
| Load (5–30 users, 10k vehicles) | Trivial for one process | Overkill |
| Transactional integrity (sale + status + audit) | Local transaction | Sagas, outbox, compensation |
| Operational cost | One container, one DB | N services, service discovery, tracing |
| Deployment risk | Low | Higher |
| Future split | Module boundaries make extraction possible | — |

The sale transaction (sale row + status + reservation closure + history + audit) must be atomic. In a distributed design that requires a saga, and a failed saga could leave a vehicle sold without a sale record. That alone justifies a single database and a single process for MVP.

Module boundaries are enforced so that a future extraction (for example, reporting, or a public inventory feed) is a packaging exercise rather than a rewrite.

## 3. Backend module map

Package root: `com.cargem`. Each module is a Gradle subproject and a set of packages.

| Module | Responsibility | Public API package | Allowed dependencies |
|---|---|---|---|
| `platform` | Settings, file storage abstraction, error model, security plumbing, request context, numbering sequences, clock, caching | `platform.api` | — (may depend only on libraries) |
| `identity` | Users, profiles, sessions, authentication, user administration | `identity.api` | `platform.api` |
| `authz` | Capability catalog from module metadata, privilege-set resolution, menu tree, `AuthorizationEvaluator` | `authz.api` | `platform.api`, `identity.api` |
| `metadata` | Entity descriptors driving generated query/CRUD and schema-driven UI | `metadata.api` | `platform.api` |
| `inventory` | Vehicles, stock scheme, makes/models, locations, inspections, preparation, lifecycle state machine | `inventory.api` | `platform.api`, `metadata.api` |
| `procurement` | Suppliers, purchase headers/lines, cost ledger, landed cost | `procurement.api` | `platform.api`, `inventory.api` |
| `sales` | Customers, reservations, sales, delivery, part-exchange, declarations | `sales.api` | `platform.api`, `inventory.api` |
| `finance` | Finance applications, providers, commissions, warranty/add-ons, income/expense, cashflow, overhead | `finance.api` | `platform.api`, `sales.api` |
| `crm` | Contacts, companies, interactions, tasks, appointments, notes | `crm.api` | `platform.api`, `metadata.api` |
| `leads` | Lead capture, pipeline, sources, qualification | `leads.api` | `platform.api`, `crm.api`, `ai.api` |
| `workshop` | Job cards, service invoices/products, parts, expenses, due-in, transport, key-tag | `workshop.api` | `platform.api`, `inventory.api` |
| `documents` | Object storage, OCR ingest, indexing and retrieval | `documents.api` | `platform.api` |
| `integration` | Adapter gateway, outbox, webhooks, sync status, credential refs | `integration.api` | `platform.api` |
| `ai` | Retrieval and generation ports, prompt governance | `ai.api` | `platform.api`, `documents.api` |
| `hr` | Employees, contracts, rota, holidays, absence | `hr.api` | `platform.api`, `identity.api` |
| `payroll` | Reserved, empty in this phase (ADR-038) | `payroll.api` | `platform.api`, `hr.api` |
| `dashboard` | KPI and chart read models | `dashboard.api` | `platform.api` (read-only SQL against views) |
| `reporting` | Report registry, streaming exports | `reporting.api` | `platform.api` (read-only SQL against views) |
| `audit` | Audit writer, field-level change log, audit query | `audit.api` | `platform.api` |
| `notification` | In-app notifications, email and SMS dispatch | `notification.api` | `platform.api` |

```mermaid
graph LR
    identity --> platform
    inventory --> platform
    procurement --> inventory
    procurement --> platform
    sales --> inventory
    sales --> platform
    dashboard --> platform
    reporting --> platform
    audit --> platform
    notification --> platform
    dashboard -.->|read-only views| DB[(PostgreSQL)]
    reporting -.->|read-only views| DB
```

Rules (enforced by Spring Modulith `verify()` and ArchUnit in CI):

1. Cross-module calls use only types in the target module's `api` package, annotated `@NamedInterface`. `internal` packages are never imported.
2. `inventory`, `procurement` and `sales` communicate synchronously within one transaction where correctness requires it (for example the sale command reads the vehicle and writes status).
3. Side effects that are not transactional requirements (email, notification, dashboard cache eviction) run via Spring `@TransactionalEventListener(phase = AFTER_COMMIT)`.
4. `dashboard` and `reporting` may execute **read-only SQL against the named `v_*` views** but must not import other modules' internals and must not write. This documented exception exists because a reporting layer that re-implements domain logic inevitably diverges from it. ArchUnit enforces "no imports of `..internal..`" and "no `@Transactional` write in dashboard/reporting".
5. `audit` exposes a writer interface (`AuditPort`) and a query API. No module writes `audit_logs` directly.
6. Module cycles are forbidden; `verify()` fails the build if one appears.

### 3.1 Module internals (package layout)

```
com.cargem.<module>
├── api/            # public DTOs, ports, enums, events (NamedInterface)
├── internal/
│   ├── domain/     # entities, value objects, domain rules, state machine
│   ├── service/    # command/query handlers, transactional boundaries
│   ├── repo/       # Spring Data repositories, specifications, native queries
│   └── web/        # controllers, request/response DTOs, mappers
└── config/         # module wiring, scheduled jobs
```

The `domain` layer holds business rules and has no Spring annotations beyond `@Entity`/`@Value`. Services are the transaction boundary; controllers never call repositories directly.

## 4. The base architecture: module kit, change history, mobile contract

Most module screens are **generated from metadata**, so new features cost configuration rather than a
new CRUD surface (ADR-039). Three mechanisms make this the flexible base the programme depends on.

### 4.1 Module kit (metadata-driven)

```
EntityDefinition {
  key, table, module, sort, landingRoute,
  fields[ { name, type, required, enum?, gatedBy?, filterable, sortable, searchable, searchWeight } ],
  permissions { view, create, edit, delete, export, print, approve, assign },
  workflow?, changeHistory { enabled, redact[] }
}
```

- The `metadata` module holds descriptors; a generic query service serves **list, detail and
  create/edit** with the same keyset pagination, permission checks, field gating and audit path.
- Modules add **custom services only** for real business rules (deals, VAT, lifecycle, payroll, AI).
- Spring Modulith and ArchUnit still enforce that generated code stays inside its module package.
- Frontend `SchemaTable`, `SchemaForm`, `SchemaDetail` render from the same descriptor, so one screen
  is a route plus an entity key.

### 4.2 Change history (fast and queryable)

Two append-only stores, one writer:

| Store | Purpose | Query |
|---|---|---|
| `audit_logs` | Whole events, actor, outcome, request id | Investigation |
| `change_log` | One row **per field change**: entity, field, old, new, actor, time | Per-record history and cross-record field search |

`change_log` is indexed two ways: `(entity_type, entity_id, changed_at DESC)` for a record timeline and
`(entity_type, field_name, changed_at DESC)` for "who changed this field", with a BRIN index on time.
`ChangeRecorder` is the single writer, used by generated CRUD **and** custom services, with one
redaction allow-list. See [SECURITY_DESIGN §7](./SECURITY_DESIGN.md).

### 4.3 Mobile-ready contract (seam now, build later)

The web client uses cookie sessions; a future native client cannot. Without changing that decision,
the API is designed so a mobile app is a new client rather than a rewrite (ADR-041): resource-oriented
and versioned, **cursor-paginated**, **optimistic-concurrency** (`version`/ETag), **idempotency keys**
on create/command endpoints, **server-side field gating**, and a stable `problem+json` error contract.
A bearer-token auth path is reserved in the specification as an unimplemented placeholder (OD-MOB-1).

### 4.4 Performance budgets (remote-first)

Latency is an NFR measured from a **remote** client at large data volume (ADR-036): list p95 ≤ 400 ms,
detail ≤ 300 ms, change history ≤ 300 ms, search ≤ 500 ms. The levers are enforced by review and CI:
server-side paging everywhere, projection-only list queries, indexes per access pattern, blobs never in
list queries, and an `EXPLAIN` budget on the top queries.

## 5. Frontend architecture

```
apps/web/
├── src/
│   ├── app/                  # App shell, router, providers, error boundary
│   ├── routes/               # Route components (one folder per page)
│   ├── features/<domain>/    # Feature-local hooks, api, components, schemas
│   │   ├── api/              # TanStack Query hooks + generated client calls
│   │   ├── components/
│   │   └── schemas/          # Zod schemas
│   ├── components/
│   │   ├── ui/               # shadcn primitives (generated, owned)
│   │   ├── data-table/       # Table, toolbar, pagination, column visibility
│   │   ├── layout/           # Sidebar, topbar, breadcrumbs, page header
│   │   └── feedback/         # EmptyState, ErrorState, Skeletons, ConfirmDialog
│   ├── lib/
│   │   ├── api-client.ts     # fetch wrapper, CSRF header, problem+json parsing
│   │   ├── permissions.ts    # useCan(), <Can>, route guard
│   │   ├── format.ts         # GBP, dates, en-GB
│   │   └── query-keys.ts
│   ├── styles/tokens.css
│   └── main.tsx
└── e2e/                      # Playwright specs
```

| Concern | Choice | Rationale |
|---|---|---|
| Data fetching | TanStack Query | Server state, caching, invalidation, no global store needed |
| Local UI state | React state + URL search params | Filters live in the URL so pages are shareable and reload-safe |
| Forms | React Hook Form + Zod | Same schema shapes as the generated DTOs |
| Tables | TanStack Table | Sorting, column visibility, server-side pagination |
| Charts | Recharts | Adequate for KPI charts, accessible defaults |
| Auth state | `GET /me` via Query, kept in a React context | No token storage; session cookie is the only credential |
| Route protection | Route-level `<RequirePermission>` + API 403 handling | UI only; server is authoritative |
| Errors | `problem+json` parsed into a typed error; toast + inline field errors | Consistent handling |
| Accessibility | Radix primitives, focus management, labelled controls | WCAG 2.2 AA target |

Build: Vite, code splitting per route (`React.lazy`), budget check on the initial bundle (NFR-020). Assets served by Caddy with long cache headers and content hashing; `index.html` is `no-cache`.

## 6. Request lifecycle

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as Caddy
    participant F as Spring Filter Chain
    participant W as Controller
    participant S as Service (@Transactional)
    participant D as PostgreSQL
    B->>C: HTTPS request + session cookie + X-XSRF-TOKEN
    C->>C: TLS terminate, set X-Forwarded-*, strip client-supplied forwarded headers
    C->>F: proxy /api/*
    F->>F: RequestIdFilter (MDC), security headers
    F->>F: SessionAuthenticationFilter (JDBC session lookup)
    F->>F: SecurityVersionFilter (compare session version with cached DB value)
    F->>F: CsrfFilter (for state-changing methods)
    F->>F: AuthorizationFilter (@PreAuthorize on method)
    F->>W: dispatch
    W->>W: validate request DTO (Jakarta Validation)
    W->>S: command/query call
    S->>D: SELECT … FOR UPDATE where required
    S->>D: writes + audit + history in one transaction
    S-->>W: result DTO
    W-->>B: 200/201 JSON (or problem+json)
    Note over S: after commit: @TransactionalEventListener
    S->>S: notifications, email, cache eviction
```

Cross-cutting filters, in order:
1. `RequestIdFilter` — accepts or generates `X-Request-Id`, puts it in MDC and the response.
2. `ForwardedHeaderFilter` — trust only the proxy.
3. Security headers (CSP, HSTS, nosniff, frame options, referrer policy).
4. Spring Security chain — session, CSRF, authorization.
5. `SecurityVersionFilter` — revocation check.
6. `RateLimitFilter` — per-IP and per-user counters.
7. `ExceptionTranslationFilter` → `@RestControllerAdvice` for problem+json.

## 7. Error model

All non-2xx responses are `application/problem+json` (RFC 9457):

```json
{
  "type": "https://cargem.local/problems/vehicle-already-sold",
  "title": "Vehicle already sold",
  "status": 409,
  "code": "VEHICLE_ALREADY_SOLD",
  "detail": "Vehicle CGM-2026-000123 has a live sale.",
  "instance": "/api/v1/sales",
  "requestId": "8f1c…",
  "timestamp": "2026-11-30T10:15:30Z",
  "fieldErrors": []
}
```

| HTTP | When | Example codes |
|---|---|---|
| 400 | Malformed request, bad token | `INVALID_TOKEN`, `MALFORMED_REQUEST` |
| 401 | No or invalid session | `UNAUTHENTICATED`, `SESSION_EXPIRED`, `SESSION_REVOKED`, `INVALID_CREDENTIALS` |
| 403 | Authenticated but not permitted | `FORBIDDEN`, `PRIVILEGE_ESCALATION`, `SYSTEM_ROLE_IMMUTABLE`, `SELF_ROLE_CHANGE_FORBIDDEN` |
| 404 | Unknown resource | `NOT_FOUND`, `VEHICLE_NOT_FOUND` |
| 409 | State conflict / unique violation | `VEHICLE_ALREADY_SOLD`, `VEHICLE_ALREADY_RESERVED`, `DUPLICATE_VIN`, `DUPLICATE_REGISTRATION`, `EMAIL_ALREADY_EXISTS`, `LAST_ADMIN_PROTECTED` |
| 412 | Optimistic lock mismatch | `VERSION_CONFLICT` |
| 413 | Upload too large | `FILE_TOO_LARGE` |
| 422 | Business rule / validation | `VALIDATION_FAILED`, `INVALID_TRANSITION`, `PUBLICATION_REQUIREMENTS_UNMET`, `APPROVAL_REQUIRED`, `PASSWORD_REUSED` |
| 423 | Account locked | `ACCOUNT_LOCKED` |
| 429 | Rate limited | `RATE_LIMITED`, `EXPORT_CONCURRENCY_LIMIT` |
| 500 | Unexpected | `INTERNAL_ERROR` (no stack trace, `requestId` only) |

Rules: `code` is stable and machine-readable; `detail` is safe to show; validation errors always populate `fieldErrors[]` with `field` and `message`; a `DataIntegrityViolationException` on a known unique index maps to a specific 409, never a 500.

## 8. Persistence and transactions

| Concern | Decision |
|---|---|
| ORM | Spring Data JPA for domain writes; `JdbcClient`/`JdbcTemplate` for read models and reports |
| Transaction boundary | Service layer, one command = one transaction |
| Locking | Pessimistic (`SELECT … FOR UPDATE`) on vehicles for commercial commands; optimistic (`@Version`) on edits |
| Lock ordering | vehicle → reservation → sale → costs (documented to avoid deadlocks) |
| Isolation | `READ_COMMITTED` default; no `SERIALIZABLE` (unique partial indexes provide the guarantee) |
| Batching | `hibernate.jdbc.batch_size=50` for line inserts; no bulk updates in request paths |
| Fetching | Projection DTOs for lists; entities only in command handlers; no N+1 in list endpoints (asserted by query-count tests) |
| Timeouts | 10 s statement timeout for API queries, 120 s for reports |
| Connection pool | HikariCP, 10 connections in MVP (one VPS); report exports use a separate bounded pool or a streamed read with `fetchSize=500` |
| Views | `v_*` views are the only cross-module read surface for dashboard/reporting |

## 9. Caching

| Cache | Contents | TTL | Invalidation |
|---|---|---|---|
| `dashboardKpis` | KPI payload per permission-set signature | 60 s | TTL only |
| `dashboardCharts` | Chart series per signature and period | 60 s | TTL only |
| `permissionCatalog` | Permission codes | 10 min | Restart |
| `settingValues` | Non-secret settings | 60 s | On `SETTING_CHANGED` |
| `securityVersion` | user id → version | 30 s | On role/status/password change (explicit eviction) |
| HTTP | No application-level HTTP caching except content-hashed static assets | — | — |

Caffeine in-process; no Redis in MVP. Cache keys include the permission signature so a user never receives a payload built for another role.

## 10. Background processing

Single-instance scheduler (`@Scheduled`, `ShedLock` not required while single-instance, but jobs are written idempotently).

| Job | Schedule | Behaviour |
|---|---|---|
| Reservation expiry | every 5 min | `SKIP LOCKED`; restores status, marks `EXPIRED`, audits |
| Stale DRAFT notification | daily 07:00 | Notifies assignees of DRAFT/AWAITING_PURCHASE_APPROVAL older than 7 days |
| Ageing stock notification | weekly Mon 07:00 | Notifies Inventory Manager of ageing vehicles |
| Preparation due reminders | daily 07:30 | Notifies assignees of tasks due in 3 days |
| Session cleanup | hourly | Deletes expired `spring_session` rows (also handled by Spring Session cron) |
| Token cleanup | daily | Deletes expired `user_tokens` |
| File reconciler | daily 02:00 | Purges soft-deleted files after 30 days; reports orphan rows/blobs to logs and audit |
| Export temp cleanup | daily | Removes stale export artefacts (if any) |

No queue, broker or worker process in MVP (ADR-012). Job failures log with `requestId`-style correlation and emit a `JOB_FAILED` audit row; a failed job never partially mutates state because each vehicle is processed in its own transaction.

## 11. File storage abstraction

```java
public interface FileStorage {
    StoredObject store(InputStream content, long size, String detectedMime, String originalName);
    InputStream open(String storageKey);
    void delete(String storageKey);
    boolean exists(String storageKey);
}
```

Implementations: `LocalVolumeFileStorage` (MVP), `S3FileStorage` (post-MVP). Domain code depends only on the interface; `storage_key` is opaque. Local implementation resolves a key to `uploadsRoot/ab/abcdef…`, validating that the resolved path stays within the root (defence against traversal even though keys are generated).

## 12. Configuration and environments

| Environment | Purpose | Database | Email | Data |
|---|---|---|---|---|
| `local` | Development | Docker Postgres | Mailpit | Demo seed via `R__demo_data.sql` |
| `staging` | UAT and pre-release | Separate DB on the same VPS | SMTP sandbox or real with a test recipient allow-list | Anonymised/demo |
| `production` | Live | Dedicated DB | Real SMTP | Real |

Configuration precedence: environment variables > `application-<profile>.yml` > defaults. Every value that differs per environment is an env var documented in CICD_STRATEGY §6. Spring profiles: `local`, `staging`, `prod`. `prod` fails fast if a required secret is absent.

## 13. Observability

| Signal | Implementation |
|---|---|
| Logs | JSON to stdout, fields: timestamp, level, logger, message, requestId, userId, module; 14-day retention via Docker log rotation |
| Health | `/actuator/health` (liveness/readiness) used by Docker healthcheck and deploy gate; on a separate management port not exposed by Caddy |
| Metrics | `/actuator/metrics` + Micrometer (HTTP, JVM, Hikari, cache); scraped manually or by a future Prometheus |
| Audit | Business events in `audit_logs` (not logs) |
| Tracing | None in MVP; the `requestId` correlates Caddy access logs with application logs |
| Alerts | External uptime check on `/` + email on failure; backup job failure notifies the operator |

Never logged: request bodies on auth endpoints, passwords, tokens, session ids, customer contact details, file contents. A log-review test asserts the absence of known sensitive field names in captured output.

## 14. Deployment topology

```
VPS (Ubuntu LTS, 4 vCPU / 8 GB RAM recommended)
├── caddy (ports 80/443, automatic TLS)
├── app (Spring Boot, 2 GB heap cap, QR code internal port 8080)
├── postgres (16, private Docker network, volume)
├── mailpit (local only)
└── volumes: pgdata, uploads, caddy-data, backups-tmp
```

- All services on a private Docker network; only Caddy publishes ports.
- Postgres is never exposed to the host.
- The uploads volume is mounted only into the app container, read-write.
- Resource limits set on `app` (CPU/memory) so a runaway export cannot starve Postgres.
- Nightly backup job runs as a host cron (not an app container) so a broken app cannot stop backups.

Caddy configuration essentials:

```
cargem.example.com {
    encode zstd gzip
    handle /api/* {
        reverse_proxy app:8080 {
            header_up X-Forwarded-For {remote_host}
            header_up X-Forwarded-Proto {scheme}
            header_up -Forwarded
        }
    }
    handle {
        root * /srv/web
        try_files {path} /index.html
        file_server
    }
    header {
        Strict-Transport-Security "max-age=31536000; includeSubDomains"
        X-Content-Type-Options "nosniff"
        Referrer-Policy "no-referrer"
        X-Frame-Options "DENY"
        -Server
    }
}
```

Note: application-level CSP is applied by Spring on API responses; the HTML document CSP is set here for static assets. Both must permit only `'self'` plus the documented `style-src 'unsafe-inline'`.

## 15. Integration architecture for future modules

No integrations are implemented in MVP. The boundaries below are declared so that adding them later does not require redesign.

| Future module | Integration style | Data it needs | Boundary |
|---|---|---|---|
| CRM / leads | REST calls or shared customer ids | `customers`, vehicle availability | `sales.api` customer and availability queries; events |
| AI recommendations / RAG | Async consumer of a change feed | Vehicle descriptions, images, sold history | Read-only database replica or `vehicle.published`/`vehicle.sold` events |
| WhatsApp Business | Outbound events + inbound webhook | Customer phone, vehicle status | `notification` module gains a channel; `sales.api` for reservations |
| Auto Trader | Scheduled push/pull adapter | Published vehicle payload, stock number, images | `inventory.api` publication projection |
| Finance / invoicing | One-way export or API call | Sale, price, VAT flags, customer | `sales.api` sale projection |
| HR / payroll | Separate module in the same monolith initially | Users, roles | `identity.api` |
| E-signature | Document handoff | Sale documents | `platform` `FileStorage` + sale link |
| Analytics / BI | Read-only SQL on a replica | Everything | Existing `v_*` views are the contract |

When a real asynchronous requirement appears, introduce a transactional outbox table populated by `@TransactionalEventListener` and consumed by a worker. It is deliberately absent now (ADR-012) because nothing consumes it.

**Event names reserved for future use** (domain events already raised internally, with no external publisher): `vehicle.created`, `vehicle.published`, `vehicle.reserved`, `vehicle.sold`, `vehicle.delivered`, `sale.cancelled`, `purchase.approved`.

## 16. Non-functional mapping

| NFR | Architectural response |
|---|---|
| NFR-001/002/003 (latency) | Covering indexes, projection queries, 60 s KPI cache, no N+1 |
| NFR-004 (export throughput) | `StreamingResponseBody` + `JdbcTemplate`, 500-row fetch, 2 concurrent exports |
| NFR-005 (50 users) | Single app instance is ample; Hikari 10; stateless except session store |
| NFR-006 (availability) | Docker restart policy, healthchecks, single VPS accepted (AR-03) |
| NFR-007 (RPO/RTO) | Nightly `pg_dump` + `restic` file snapshot, documented restore |
| NFR-008 (accessibility) | Component-level a11y and axe checks in CI |
| NFR-009 (browsers) | Vite targets + Playwright matrix |
| NFR-010 (uploads) | Multipart limits enforced by Spring and validated again in the service |
| NFR-011 (hashing) | Argon2id parameters in configuration, asserted by test |
| NFR-012 (audit latency) | Single insert per event, no external sink |
| NFR-013/014 (retention/locale) | Policy doc + formatters with fixed `en-GB` and `Europe/London` |
| NFR-015 (deploy) | Image pull + Flyway + restart under 10 minutes |
| NFR-016 (backup encryption) | `restic` AES-256 |
| NFR-017 (log hygiene) | Structured logging with an allow-list of fields |
| NFR-018 (OpenAPI) | springdoc, generated client in CI |
| NFR-019 (migrations) | Small forward-only migrations, tested on seeded data |
| NFR-020 (bundle budget) | Route-level code splitting, CI budget check |

## 17. Architecture constraints for implementers

1. No entity is returned from a controller. Every endpoint has explicit request and response DTOs.
2. No cross-module repository access. Use `*.api` ports or a view.
3. No business rule in a controller or a React component. The state machine, guards and field gating live in the backend domain/service layer.
4. No direct `status` write. Status changes go through the transition command.
5. No money as `double`. `BigDecimal` scale 2 end to end, serialised as a string.
6. No new dependency without an ADR entry and a review for licensing and CVEs.
7. No `SELECT *` in new native queries; name columns so views stay stable.
8. No second source of truth for KPIs: dashboard and reports read the same `v_*` views.
