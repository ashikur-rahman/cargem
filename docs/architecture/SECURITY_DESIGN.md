# Cargem Inventory — Security Design

> **Owner:** Security Engineering
> **Canonical artefacts:** permission catalog (31 codes), role→permission matrix, field-gating rules, retention table, audit event catalogue
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [SYSTEM_ARCHITECTURE.md](./SYSTEM_ARCHITECTURE.md) · [API_SPECIFICATION.md](./API_SPECIFICATION.md) · [WORKFLOWS.md](../product/WORKFLOWS.md) · [RISK_REGISTER.md](../engineering/RISK_REGISTER.md)

---

## 1. Security objectives

| # | Objective | Consequence of failure |
|---|---|---|
| SO-1 | Only authenticated, active staff reach application data | Stock and customer data exposed publicly |
| SO-2 | Each user acts only within their granted capabilities | Fraudulent sales, price manipulation, stock tampering |
| SO-3 | Purchase cost, landed cost and margin are visible only to authorised roles | Margin leakage to competitors or unauthorised staff |
| SO-4 | Vehicle documents (V5C, invoices, IDs) are accessible only through authorised, audited requests | Identity theft, fraud, UK GDPR breach |
| SO-5 | Every sensitive action is attributable and tamper-evident | Inability to investigate fraud or satisfy an audit |
| SO-6 | Credentials and secrets are never stored or logged insecurely | Account takeover |
| SO-7 | Personal data is minimised, retained no longer than necessary, and erasable | UK GDPR non-compliance |

## 2. Threat model (STRIDE)

Scope: internet-facing SPA + API on a single VPS, authenticated staff users, three trust boundaries — browser ↔ Caddy, Caddy ↔ Spring, Spring ↔ PostgreSQL/file volume.

| ID | STRIDE | Threat | Control | Residual |
|---|---|---|---|---|
| T-01 | Spoofing | Credential stuffing against staff accounts | Argon2id, 12-char minimum, blocklist, per-IP + per-account throttling, lockout, uniform errors, session rotation, **TOTP second factor** | Medium — **MFA now in scope (ADR-075)** |
| T-02 | Spoofing | Session hijack via XSS or cookie theft | `HttpOnly` + `Secure` + `SameSite=Lax`, strict CSP, no tokens in `localStorage`, 30 min idle timeout | Low |
| T-03 | Spoofing | Forged reset/invite links | 256-bit random tokens, stored as SHA-256 hash, single use, 60 min / 7 day TTL, invalidate prior tokens, `no-store`/`no-referrer` | Low |
| T-04 | Tampering | Client calls an endpoint it should not | Server-side `@PreAuthorize` on every method; ArchUnit fails build on an unannotated mutating route; parameterised permission-matrix tests | Low |
| T-05 | Tampering | Privilege escalation via role grants | Subset rule, self-change prohibition, `SYSTEM_ADMIN` immutability, last-admin protection, audit | Low |
| T-06 | Tampering | Status manipulation outside the lifecycle | Command-only transitions, DB `CHECK` on `archived_at`/status, history append-only, no generic status PATCH | Low |
| T-07 | Tampering | Double sale or conflicting reservation | `FOR UPDATE` locking + partial unique indexes + single-command transactions | Low |
| T-08 | Tampering | Audit log alteration | Separate DB role without `UPDATE`/`DELETE`, revoke + trigger, append-only writer | Low |
| T-09 | Repudiation | "I didn't change the price" | Audit with actor snapshot, old/new values, request id, IP | Low |
| T-10 | Information disclosure | Cost/margin present in JSON or exports for unauthorised roles | Single `FieldAccessPolicy` for JSON and export columns; contract tests assert key **absence** | Low |
| T-11 | Information disclosure | Documents reachable by direct URL or static hosting | Storage volume outside web root, Spring-only streaming, random keys, permission + visibility check, audit | Low |
| T-12 | Information disclosure | SQL injection through search/filter/sort | JPA criteria + bound parameters; sort field whitelist; no string-concatenated SQL except fixed views | Low |
| T-13 | Information disclosure | CSV formula injection into Excel | Prefix `= + - @ \t \r` with `'`; never emit formulas in XLSX | Low |
| T-14 | Denial of service | Expensive exports or broad searches | Page size cap, export row cap, 2 concurrent exports, rate limits, statement timeouts | Medium |
| T-15 | Elevation of privilege | Disabled user with a live session continues to act | `security_version` filter (30 s cache) + session deletion on status/role/password change | Low |
| T-16 | Elevation of privilege | Mass assignment of fields not in the form (e.g. `purchasePrice`, `status`) | Explicit request DTOs per command; no entity binding; Jackson `FAIL_ON_UNKNOWN_PROPERTIES` | Low |
| T-17 | Elevation of privilege | IDOR on vehicle/customer/document ids | Sequential ids are never trusted alone: every read/write verifies permission; ids are opaque UUIDs in URLs where practical | Low |
| T-18 | Spoofing | `X-Forwarded-For` poisoning to evade IP throttling or fake audit IPs | `server.forward-headers-strategy=framework`; Caddy overwrites forwarded headers and discards client-supplied values, `Forwarded` included. Behind the Cloudflare tunnel the address is `CF-Connecting-IP`, believed only over Docker's own network (`ADR-164`) | Low |

## 3. Authentication

### 3.1 Mechanism

Server-side sessions, not JWT. Rationale in ADR-002: an internal staff tool benefits from instant revocation, no token in browser storage, and a single session record per login. JWT would require a revocation list to match this behaviour.

| Concern | Decision |
|---|---|
| Session store | Spring Session JDBC (`spring_session`, `spring_session_attributes`), DDL owned by Flyway |
| Cookie | `__Host-cargem-session`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, no `Domain` |
| Idle timeout | 30 minutes |
| Absolute timeout | 8 hours (`maxInactiveInterval` plus a session attribute holding creation time) |
| Rotation | New session id on authentication and on privilege change (fixation protection) |
| Concurrent sessions | 3 per user; 1 for `SYSTEM_ADMIN` |
| Invalidation | Delete by principal name on logout, password change/reset, role change, status change, account disable |
| Authority freshness | `security_version` on `users`; a filter compares the session's copy with a 30 s cached DB value and rejects stale sessions with `401 SESSION_REVOKED` |
| Sign-in identity | **Company username**, mandatory and unique. Email is optional contact data (ADR-073) |
| Second factor | **TOTP** (RFC 6238), 6 digits, 30-second period, one step of drift, replay-protected (ADR-075) |
| Restricted sessions | A session established with a temporary password, or before enrolment, may reach only the endpoints that clear the restriction (`RestrictionPolicy`) |

### 3.2 Login flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as Caddy
    participant A as Auth API
    participant D as PostgreSQL
    B->>C: POST /api/v1/auth/login {identifier, password, totpCode?}
    C->>A: forward (X-Forwarded-* set by Caddy)
    A->>A: rate-limit check (wrong sign-ins only: IP 30/min, identifier 10/5min)
    alt rate limited
        A-->>B: 429 RATE_LIMITED
    end
    A->>D: select user by username, then email
    A->>A: Argon2id verify (constant time, dummy hash when user missing)
    alt enrolled and code supplied
        A->>A: TOTP match, ±1 step; reject a step already used
    end
    A->>A: LoginPolicy decides (pure, unit-tested)
    alt invalid, wrong password, wrong/missing/replayed code, expired temporary password, non-ACTIVE, or no admitting membership
        A->>D: increment failed_attempts; lock at 5 for 15 min
        A->>D: audit AUTH_LOGIN_FAILED / LOGIN_LOCKED with the specific reason
        A-->>B: 401 INVALID_CREDENTIALS (uniform)
    end
    A->>D: reset failed_attempts, set last_login_at, record accepted TOTP step
    A->>A: new session id, authorities loaded from DB, restriction marker if any
    A->>D: audit AUTH_LOGIN_SUCCEEDED
    A-->>B: 200 user summary + restriction + Set-Cookie session + readable XSRF-TOKEN cookie
```

Uniform failure behaviour is mandatory: identical status, body, headers and comparable timing whether the
account exists, is disabled, the password is wrong, or the second factor is missing or wrong. A dummy Argon2id
verification runs when the user is not found.

**Why there is no "TOTP required" response.** A distinct code after a correct password tells an attacker that
the password is right. `LoginPolicy` therefore refuses a missing code with the same `INVALID_CREDENTIALS` as a
wrong one, and the real reason exists only in the audit trail. The cost is that a legitimate user with a
mistyped password and a valid code cannot tell which failed; the lockout counter covers both.

**Dealership membership (`V22`, `ADR-096`).** A user is admitted only through an `ACTIVE` membership of an active
dealership. Without one, a correct password and code are still refused with `INVALID_CREDENTIALS`; the audit reason
is `NO_ACTIVE_MEMBERSHIP`. The membership is judged after the password, so it cannot be probed without it. The
session check re-reads the membership: suspending it ends live sessions at the next request.

**Refusals are kept (`D-015`, fixed 2026-12-14).** A refused sign-in commits its failure count, attempt row and audit
row before answering `INVALID_CREDENTIALS` (`noRollbackFor`), so the lockout engages and every refusal is audited.

### 3.3 Password policy

| Rule | Value |
|---|---|
| Minimum length | 12 characters, maximum 128 |
| Composition | No forced character classes; blocklist of common/pwned-style passwords and the user's username and email local part |
| Reuse | Cannot match the previous 3 hashes (`password_history`) |
| Hashing | Argon2id, m=19456 KiB, t=2, p=1; re-hash on login when parameters change |
| Reset token | 32 bytes random, SHA-256 stored, single use, 60 min TTL |
| Invite token | Same generation, 7 day TTL |
| Temporary credential | URL-safe base64 of 18 random bytes; **single use**, **24 h TTL by default** (`TEMP_PASSWORD_HOURS`), **forces a change at the next sign-in**, cleared on use |
| Transport | HTTPS only (HSTS with 1-year max-age) |

### 3.4 Account lifecycle

```
INVITED --accept invitation--> ACTIVE
ACTIVE --suspend/disable--> SUSPENDED | DISABLED
SUSPENDED --reactivate--> ACTIVE
DISABLED --reactivate--> ACTIVE        (administrator only, audited)
```

`DISABLED` is used for leavers and is accompanied by anonymisation (optional, §12). All transitions delete sessions.

### 3.5 Second factor (TOTP)

All staff authenticate with **username + password + TOTP** (`ADR-075`, superseding `ADR-027`).

| Concern | Decision |
|---|---|
| Algorithm | RFC 6238 over RFC 4226 HMAC-SHA1, 6 digits, 30-second period. Implemented in ~60 lines with no new dependency; verified against the RFC 4226 published vectors |
| Drift | One step either side of now |
| Replay | The accepted step is stored in `users.totp_last_step`; a code at or below it is refused even inside its own window |
| Secret | 20 random bytes, Base32. Stored in `users.totp_secret`; **never returned after confirmation, never audited, never logged** |
| Enrolment | `POST /auth/totp/enrol` returns the secret and `otpauth://` URI **once**; `POST /auth/totp/confirm` proves possession. Confirmation bumps `security_version`, so every session — including the current one — must sign in again |
| Re-enrolment | Refused with `409 TOTP_ALREADY_ENROLLED` while a factor is confirmed. Only an administrator reset may replace it |
| Waiver | `users.totp_required` may be set false by an administrator for a break-glass account; the change is audited as `TOTP_REQUIREMENT_CHANGED` |

> **Known limitation, recorded rather than hidden.** The TOTP secret is stored as Base32 in the database, not
> encrypted at rest. Database and backup access therefore yields the second factor. Encrypting it with an
> application key is required before production and is tracked as `RISK-TOTP-1`; it was not done here because
> key management is a deployment decision (`OD-009`), not a code decision.

### 3.6 Restricted sessions

A session is real but confined when the user has not finished setting up their account. The restriction is a
marker authority on the principal, and a filter refuses any request outside the allow-list with
`403 RESTRICTED_SESSION`. Enforcement in a filter means a **new endpoint is denied by default**.

| Restriction | Issued when | May reach |
|---|---|---|
| `cargem:restricted:password` | A temporary credential authenticated | `POST /auth/change-password`, `/auth/totp/{enrol,confirm}`, `/auth/logout`, `/auth/me`, `/auth/csrf` |
| `cargem:restricted:totp` | Password valid, no confirmed factor, factor required | `/auth/totp/{enrol,confirm}`, `/auth/logout`, `/auth/me`, `/auth/csrf` |

`LoginPolicy` decides which restriction applies, and `RestrictionPolicy` is the allow-list. Both are pure and
unit-tested: a wrong allow-list is either a lockout or a bypass, and both are silent.

### 3.7 Administrator-assisted recovery

Because an email address is never required (`ADR-073`), every recovery path has an administrator-assisted form.
The full workflows, with actors and audit events, are in [ACCOUNT_RECOVERY](../product/ACCOUNT_RECOVERY.md).

| Situation | Mechanism | Endpoint | Permission |
|---|---|---|---|
| First access, or a forgotten password, with no email | Temporary credential, handed over out of band | `POST /auth/users/{id}/temporary-password` | `users.manage` |
| Lost or replaced authenticator device | Second factor reset; user re-enrols at next sign-in | `POST /auth/users/{id}/totp-reset` | `users.manage` |
| Account locked through failed attempts | Issuing a temporary credential clears the lock | as above | `users.manage` |

**The temporary credential is returned exactly once**, in the issuing response. There is no endpoint that
returns it again, it is never emailed, never written to the audit trail, and never logged. The audit event
records who issued it, to whom, why, and when it expires — not the value.

## 4. Authorization

### 4.1 Model

**RBAC with per-endpoint permission checks and per-field gating.** **Tenant row-level scoping is mandatory** (ADR-045): every business table carries `tenant_id` and PostgreSQL RLS enforces isolation, because a cross-tenant leak would be fatal. *Within* a tenant, staff see all non-archived vehicles subject to site membership and field gating; confidentiality of *commercial* data is still achieved by field gating rather than row filtering (ADR-010 superseded, ADR-048).

```
users ──< user_roles >── roles ──< role_permissions >── permissions
```

- **Roles are held per dealership** (`V22`): `user_roles` is keyed `(user_id, dealership_id, role_id)` and every row
  must match a membership. A user's effective permissions are the **union** of the roles they hold in their own
  dealership, and only while that membership is `ACTIVE` and the dealership active. Role **definitions** stay
  global (`TQ-2`); an administrator's user and recovery actions reach only their own dealership's members
  (`ADR-096`).
- A user's effective permissions are the **union** of their roles' permissions.
- Permissions are immutable codes defined in code and seeded by Flyway. There is no runtime permission CRUD.
- Roles are seeded and may be edited (except `SYSTEM_ADMIN`); new roles can be created by `SYSTEM_ADMIN` without code changes.
- A user must always hold at least one role.

### 4.2 Permission catalog (canonical, 55 codes)

| # | Code | Module | Grants |
|---|---|---|---|
| 1 | `inventory.view` | inventory | Read vehicles, files metadata, history |
| 2 | `inventory.create` | inventory | Create vehicles and submit for approval |
| 3 | `inventory.update` | inventory | Edit identification, condition, inventory fields |
| 4 | `inventory.approve` | inventory | Approve overrides: below-minimum pricing, sale discounts |
| 5 | `inventory.publish` | inventory | Publish and unpublish |
| 6 | `inventory.archive` | inventory | Archive and unarchive |
| 7 | `inventory.view_cost` | inventory | See purchase price, additional costs, landed cost |
| 8 | `inventory.view_profit` | inventory | See expected margin, realised margin, discount shortfall |
| 9 | `inventory.update_pricing` | inventory | Change selling price, minimum price, target margin |
| 10 | `inventory.manage_documents` | inventory | Upload, reorder, delete, download restricted documents |
| 11 | `inventory.manage_inspection` | inventory | Record inspections and inspection-driven transitions |
| 12 | `inventory.manage_preparation` | inventory | Manage preparation tasks |
| 13 | `inventory.reserve` | inventory | Reserve and release vehicles |
| 14 | `inventory.sell` | inventory | Record sales, delivery and cancellation |
| 15 | `purchases.view` | procurement | Read purchases and costs |
| 16 | `purchases.manage` | procurement | Create purchases, lines and additional costs |
| 17 | `purchases.approve` | procurement | Approve purchases and purchase transitions |
| 18 | `suppliers.view` | procurement | Read suppliers |
| 19 | `suppliers.manage` | procurement | Create and edit suppliers |
| 20 | `customers.view` | sales | Read customer records |
| 21 | `customers.manage` | sales | Create customer records; fill in a customer's **blank** details, add an extra phone or email, and give a lead with no phone or email its customer (`ADR-115`). Changing a recorded detail is `customers.edit_details` |
| 22 | `reports.view` | reporting | Run reports |
| 23 | `reports.export` | reporting | Export CSV/XLSX |
| 24 | `users.view` | identity | List and read users |
| 25 | `users.manage` | identity | Create, edit, status, invite, reset, assign roles |
| 26 | `roles.view` | identity | Read roles and the permission catalog |
| 27 | `roles.manage` | identity | Assign roles to users within the dealership. Since 2026-12-15 (`MD-12`) editing, creating or deleting a role definition is **not** part of it: edit and delete need the platform permission `platform.roles.manage`, and create is refused |
| 28 | `audit.view` | audit | Read audit events and download restricted documents for investigation |
| 29 | `dashboard.view` | dashboard | Access the dashboard |
| 30 | `settings.view` | platform | Read settings |
| 31 | `settings.manage` | platform | Change settings |
| 32 | `documents.read_templates` | documents | Read document templates and their versions |
| 33 | `documents.manage_templates` | documents | Create, edit and version document templates |
| 34 | `documents.generate` | documents | Generate a document for a transaction |
| 35 | `documents.acknowledge` | documents | Record that a customer signed or acknowledged a document, with evidence |
| 36 | `crm.move_lead` | crm | Move a lead between pipeline stages |
| 37 | `sales.move_deal` | sales | Move a deal between sales stages |
| 38 | `crm.manage_activity` | crm | Create and complete CRM activities |
| 39 | `sales.reorder_queue` | sales | Change reservation queue order (manager) |
| 40 | `crm.configure` | crm | Add, rename, reorder and deactivate CRM stages, fields, lost reasons, activity types and labels; reopen a lead won or lost by mistake (`ADR-142`); correct a deposit typed in by hand (`ADR-146`) and take one off a lead (`ADR-162`) |
| 41 | `integrations.manage` | integrations | Configure connectors, credentials, mappings and read integration logs |
| 42 | `integrations.view` | integrations | Read connector status and integration logs |
| 43 | `crm.view_lead` | crm | Read leads within the actor's authorised scope |
| 44 | `crm.assign_lead` | crm | Assign and reassign leads, including bulk assignment |
| 45 | `customers.edit_details` | sales | Fill in or correct an existing customer's name, address, email and phones, and add or remove extra phones and emails (added 2026-12-16, `ADR-104`; creating a customer stays `customers.manage`) |
| 46 | `documents.view_customer_files` | documents | List and open documents uploaded by customers (driving licence, proof of address); every view is audited. A Sales Executive only for customers on leads they can see (added 2026-12-17, `ADR-124`) |
| 47 | `documents.verify` | documents | Accept or reject an uploaded customer document, or change its type (added 2026-12-17, `ADR-124`) |
| 48 | `chat.use` | chat | Open Chat, message colleagues privately, take part in groups one belongs to, leave a group (added 2026-12-18, `ADR-125`) |
| 49 | `chat.create_group` | chat | Create a chat group; together with being that group's manager, change its name, description, members and managers (added 2026-12-18, `ADR-125`) |
| 50 | `chat.monitor` | chat | Read every conversation of the dealership read-only in the monitoring panel; every access is audited (added 2026-12-18, `ADR-125`, `ADR-127`) |
| 51 | `customers.directory` | sales | Open the Customers list: every customer of the dealership with contact details, registrations, lead sources and lead counts, filtered by source (added 2026-12-18, `ADR-128`) |
| 52 | `diary.use` | crm | Open the shared diary of every booking (meetings, test drives, handovers, calls, tasks), book for a colleague on any customer, and mark a customer arrived (added 2026-12-21, `ADR-137`) |
| 53 | `diary.arrival_alerts` | crm | Be told when any customer with a booking arrives, not only one's own customers (added 2026-12-21, `ADR-138`) |
| 54 | `diary.book_for_others` | crm | Book a Schedule appointment for another member of staff: the booking form's **With** choice. Without it a booking is with the person who makes it (added 2026-12-24, `ADR-140`) |
| 55 | `whatsapp.use` | crm | Read and answer customers' WhatsApp chats on the leads one may open (with `crm.view_lead`); with `crm.assign_lead`, also WhatsApp Intake (make a lead, junk, block, delete; `ADR-170`) and moving a chat (added 2026-12-31, `ADR-161`) |

**Added 2026-12-06** (`ADR-065`/`066`/`064`): documents, pipeline, activities and queue reordering. The
catalogue grows by explicit decision, and `ADR-042` still governs how these are **granted** — the catalog is
metadata, the grants are data.

**Deliberately absent:** `inventory.delete` (archive is the only removal path), `permissions.manage` (catalog is code-managed), `inventory.export` (one export path via `reports.export`). The planning blueprint's provisional count of 37 is superseded by ADR-014 after consolidation; 31 was authoritative from ADR-014 to 2026-12-06, **39 was recorded then, and 44 is authoritative now** — seeded in full before the features that consume them (decision 2026-12-08, migration `V14`).

### 4.3 Role→permission grants (canonical)

Each role lists its **complete** permission set. A code not listed is not granted. `scripts/doc-lint.mjs` extracts these lists and asserts that every code exists in the catalog, that no code appears twice, and that the stated count matches the list length.

| Role | Count | Granted permission codes |
|---|---|---|
| `SYSTEM_ADMIN` | 55 | `inventory.view`, `inventory.create`, `inventory.update`, `inventory.approve`, `inventory.publish`, `inventory.archive`, `inventory.view_cost`, `inventory.view_profit`, `inventory.update_pricing`, `inventory.manage_documents`, `inventory.manage_inspection`, `inventory.manage_preparation`, `inventory.reserve`, `inventory.sell`, `purchases.view`, `purchases.manage`, `purchases.approve`, `suppliers.view`, `suppliers.manage`, `customers.view`, `customers.manage`, `reports.view`, `reports.export`, `users.view`, `users.manage`, `roles.view`, `roles.manage`, `audit.view`, `dashboard.view`, `settings.view`, `settings.manage`, `documents.read_templates`, `documents.manage_templates`, `documents.generate`, `documents.acknowledge`, `crm.move_lead`, `sales.move_deal`, `crm.manage_activity`, `sales.reorder_queue`, `crm.configure`, `integrations.manage`, `integrations.view`, `crm.view_lead`, `crm.assign_lead`, `customers.edit_details`, `documents.view_customer_files`, `documents.verify`, `chat.use`, `chat.create_group`, `chat.monitor`, `customers.directory`, `diary.use`, `diary.arrival_alerts`, `diary.book_for_others`, `whatsapp.use` |
| `DIRECTOR` | 30 | `inventory.view`, `inventory.create`, `inventory.update`, `inventory.approve`, `inventory.publish`, `inventory.archive`, `inventory.view_cost`, `inventory.view_profit`, `inventory.update_pricing`, `inventory.manage_documents`, `inventory.manage_inspection`, `inventory.manage_preparation`, `inventory.reserve`, `inventory.sell`, `purchases.view`, `purchases.manage`, `purchases.approve`, `suppliers.view`, `suppliers.manage`, `customers.view`, `customers.manage`, `reports.view`, `reports.export`, `users.view`, `users.manage`, `roles.view`, `audit.view`, `dashboard.view`, `settings.view`, `chat.use` |
| `INVENTORY_MANAGER` | 27 | `inventory.view`, `inventory.create`, `inventory.update`, `inventory.approve`, `inventory.publish`, `inventory.archive`, `inventory.view_cost`, `inventory.view_profit`, `inventory.update_pricing`, `inventory.manage_documents`, `inventory.manage_inspection`, `inventory.manage_preparation`, `inventory.reserve`, `inventory.sell`, `purchases.view`, `purchases.manage`, `purchases.approve`, `suppliers.view`, `suppliers.manage`, `customers.view`, `reports.view`, `reports.export`, `users.view`, `audit.view`, `dashboard.view`, `settings.view`, `chat.use` |
| `STOCK_CONTROLLER` | 15 | `inventory.view`, `inventory.create`, `inventory.update`, `inventory.publish`, `inventory.view_cost`, `inventory.manage_documents`, `inventory.manage_inspection`, `inventory.manage_preparation`, `purchases.view`, `purchases.manage`, `suppliers.view`, `suppliers.manage`, `reports.view`, `dashboard.view`, `chat.use` |
| `SALES_MANAGER` | 33 | `inventory.view`, `inventory.update`, `inventory.approve`, `inventory.publish`, `inventory.view_cost`, `inventory.view_profit`, `inventory.manage_documents`, `inventory.reserve`, `inventory.sell`, `customers.view`, `customers.manage`, `reports.view`, `reports.export`, `dashboard.view`, `documents.generate`, `documents.read_templates`, `documents.acknowledge`, `sales.move_deal`, `crm.move_lead`, `crm.manage_activity`, `sales.reorder_queue`, `crm.configure`, `crm.view_lead`, `crm.assign_lead`, `customers.edit_details`, `documents.view_customer_files`, `documents.verify`, `chat.use`, `chat.create_group`, `customers.directory`, `diary.use`, `diary.book_for_others`, `whatsapp.use` |
| `SALES_EXECUTIVE` | 14 | `inventory.view`, `inventory.reserve`, `inventory.sell`, `customers.view`, `customers.manage`, `dashboard.view`, `documents.generate`, `documents.read_templates`, `crm.move_lead`, `crm.manage_activity`, `crm.view_lead`, `documents.view_customer_files`, `chat.use`, `whatsapp.use` |
| `FINANCE_OFFICER` | 16 | `inventory.view`, `inventory.view_cost`, `inventory.view_profit`, `purchases.view`, `purchases.approve`, `customers.view`, `reports.view`, `reports.export`, `audit.view`, `dashboard.view`, `documents.generate`, `documents.read_templates`, `documents.acknowledge`, `documents.view_customer_files`, `documents.verify`, `chat.use` |
| `HR_MANAGER` | 4 | `dashboard.view`, `users.view`, `settings.view`, `chat.use` |
| `EMPLOYEE` | 3 | `dashboard.view`, `inventory.view`, `chat.use` |
| `SALES_CONTROLLER` | 19 | `crm.view_lead`, `crm.move_lead`, `crm.assign_lead`, `crm.manage_activity`, `customers.view`, `customers.manage`, `reports.view`, `reports.export`, `users.view`, `dashboard.view`, `customers.edit_details`, `documents.view_customer_files`, `documents.verify`, `chat.use`, `chat.create_group`, `diary.use`, `diary.arrival_alerts`, `diary.book_for_others`, `whatsapp.use` |
| `RECEPTIONIST` | 7 | `customers.view`, `customers.manage`, `dashboard.view`, `customers.edit_details`, `chat.use`, `diary.use`, `diary.book_for_others` |
| `LOGISTICS` | 4 | `dashboard.view`, `inventory.view`, `chat.use`, `diary.use` |
| `WORKSHOP` | 4 | `dashboard.view`, `inventory.view`, `chat.use`, `diary.use` |

Verify the sums against the catalog: `SYSTEM_ADMIN` holds all 55 (`whatsapp.use` added 2026-12-31 to System Admin, Sales Manager, Sales Controller and Sales Executive, `ADR-161`; `diary.book_for_others` added 2026-12-24 to System Admin, Sales Manager, Sales Controller and Receptionist, `ADR-140`; `diary.arrival_alerts` added 2026-12-21 to System Admin and Sales Controller, and the `LOGISTICS` and `WORKSHOP` roles with four codes each, `ADR-138`; `diary.use` added 2026-12-21 to System Admin, Sales Manager, Sales Controller and Receptionist, `ADR-137`; `customers.directory` added 2026-12-18 to System Admin and Sales Manager, `ADR-128`; `chat.use` added 2026-12-18 to every role, `chat.create_group` to System Admin, Sales Manager and Sales Controller, `chat.monitor` to System Admin only, `ADR-125`; `documents.view_customer_files` and `documents.verify` added 2026-12-17 to System Admin, Sales Manager, Sales Controller and Finance Officer, and the first of them to Sales Executive, `ADR-124`; `customers.edit_details` added 2026-12-16 to System Admin, Sales Manager, Sales Controller and Receptionist, `ADR-104`); `DIRECTOR` is all 31 pre-2026-12-06 codes except `roles.manage` and `settings.manage`, so 29 — it deliberately does not take the CRM, documents or integration codes.

Deliberate asymmetries, each one a security decision:

- `STOCK_CONTROLLER` has `inventory.view_cost` but **not** `inventory.view_profit` and not `inventory.update_pricing`. They acquire and prepare stock without seeing or setting retail margin.
- `SALES_EXECUTIVE` has neither `inventory.view_cost` nor `inventory.view_profit`, so they cannot see cost, landed cost, minimum price or margin. The sale endpoint enforces the minimum server-side, and a below-minimum sale requires an approver.
- `INVENTORY_MANAGER` holds `inventory.sell` and `inventory.reserve` as a small-team backup. Having the capability does not make it their routine duty: the RACI in [WORKFLOWS §12](../product/WORKFLOWS.md) assigns selling to Sales Executive and Sales Manager.
- `SALES_MANAGER` has `inventory.approve` (discounts) and `inventory.publish` but **not** `inventory.archive`, `inventory.create` or `inventory.update_pricing`. Pricing is an inventory responsibility (WORKFLOWS §12).
- `FINANCE_OFFICER` approves purchases and reads cost and profit, but cannot create or edit inventory and cannot sell.
- `HR_MANAGER` and `EMPLOYEE` are seeded for the future HR module and hold read-only access today. Their final grants are OD-010.

Any change to this table is a security change: it requires an ADR, a migration that updates `role_permissions`, and a corresponding update to the permission-matrix tests and the UI permission map.

### 4.4 Enforcement points

| Layer | Mechanism | Failure mode if bypassed |
|---|---|---|
| Route | `@PreAuthorize("hasAuthority('…')")` on every controller method | 403 via `AccessDeniedException` handler |
| Service | Command handlers assert preconditions and the actor's permission for state-dependent rules (e.g. approval required) | `DomainException` → 403/422 |
| Field | `FieldAccessPolicy` applied by DTO assemblers and report column selectors | Key omitted entirely |
| Navigation | `GET /me` permissions drive route guards and menu | Cosmetic only — server still enforces |
| Build | ArchUnit rule: every `@RestController` method with a mutating HTTP verb must carry an authorization annotation | CI fails |

**The frontend is never an authorization boundary.** A route guard that hides `/admin/users` protects usability, not data; every API call behind it is independently checked.

**Lead rows (as built).** Holding `crm.view_lead` without `crm.assign_lead` (a Sales Executive) reaches only the leads
assigned to the caller; any other lead answers `404`, never `403`. **One read crosses that line, by decision
(`ADR-135`, client 2026-12-21):** from a lead the caller may open, `EP-LBC-028` returns the same customer's earlier
enquiries (messages, status changes, sources, registrations, who had each), including a colleague's. It is reached only
through the caller's own lead, is read-only, and opens nothing else: the earlier lead itself still answers `404` to them.
**A second, smaller one (`ADR-136`, 2026-12-21):** when another open lead holds a reservation for a registration on the
caller's lead, the caller's lead says so: the registration, amount and date, and the name of the colleague who holds the
reserving lead. The reserving lead's customer is never included, and its id is given only to a caller who may open it.

### 4.5 Field gating rules (canonical)

| Field(s) | Required permission | Absent when missing |
|---|---|---|
| `purchasePrice`, `additionalCosts`, `landedCost`, `costs[]`, `minSellingPrice`, `discountShortfall`, `salePrice` on purchase views | `inventory.view_cost` | Key omitted from JSON, column omitted from CSV/XLSX, card omitted from dashboard |
| `expectedMargin`, `expectedMarginPct`, `actualMargin`, `potentialGrossMargin`, `realisedGrossProfit` | `inventory.view_profit` | Key omitted |
| `minSellingPrice` on sellable vehicle views | `inventory.view_cost` | Key omitted (an executive must not see the dealer's floor) |
| Customer contact details | `customers.view` | Key omitted |
| Restricted documents | `inventory.manage_documents` or `audit.view` | 403 on download |

Implementation rule: assemble DTOs from an explicit `VehicleView` projection whose fields are added conditionally. Never serialise an entity directly. Tests assert the key is **absent**, not `null`.

### 4.6 Privilege-escalation protections

1. **Subset rule** — an actor may assign only roles whose permission set is a subset of their own effective permissions, unless the actor holds `SYSTEM_ADMIN`.
2. **Self-change prohibition** — an actor cannot modify their own role assignments or status.
3. **Last-admin protection** — the last active `SYSTEM_ADMIN` cannot be demoted, suspended, disabled or deleted; the check uses `SELECT … FOR UPDATE` over active admins to prevent a race.
4. **System role immutability** — `SYSTEM_ADMIN` permission grants cannot be edited.
5. **Bootstrap** — if no active `SYSTEM_ADMIN` exists at startup, one is created from `BOOTSTRAP_ADMIN_EMAIL` and a generated password written once to the container log with a forced-change flag. The environment variables are documented in CICD_STRATEGY; no credentials are committed.
6. **Audit** — every grant/revoke/status change recorded with actor, target, added and removed codes.

## 5. CSRF, CORS and browser hardening

| Control | Setting |
|---|---|
| CSRF | Enabled for all state-changing methods; `CookieCsrfTokenRepository.withHttpOnlyFalse()`; eager token resolution via `CsrfTokenRequestAttributeHandler` with `setCsrfRequestAttributeName(null)` so the SPA receives the cookie on first load; SPA bootstrap `GET /api/v1/auth/csrf`; SPA echoes `X-XSRF-TOKEN` |
| CSRF exclusions | One since 2026-12-30 (`ADR-160`): `/api/v1/webhooks/whatsapp`, called by Meta. Its own chain: `GET` and `POST` only, stateless, no cookie, sessions ignored. `POST` needs `X-Hub-Signature-256`, the HMAC-SHA256 of the raw body with the app secret, compared in constant time before parsing; else `403` and nothing saved. `GET` needs the verify token. 3 MB at most. Login and logout are also CSRF-protected; the login page fetches the token first. Actuator endpoints are on a separate management port and not exposed publicly |
| CORS | **Not configured.** SPA and API are same-origin behind Caddy. Any CORS config would be a defect |
| CSP | `default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; font-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'` — `style-src 'unsafe-inline'` is required by Radix/Tailwind runtime style injection; it is the only relaxation and is documented |
| HSTS | `max-age=31536000; includeSubDomains` behind TLS |
| Other headers | `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`, `Permissions-Policy: camera=(), microphone=(), geolocation=()` |
| Caching | API responses `Cache-Control: no-store` by default; document downloads `private, no-store` |
| Cookies | `__Host-` prefix for session; CSRF cookie readable by JS by design |

## 6. File upload and download security

### 6.1 Storage

- Files live on a mounted volume (e.g. `/data/uploads`) **outside** the Caddy document root. Caddy is configured to serve only the built SPA assets; a request for any storage path returns 404 (verified by an automated test).
- Object keys are random 128-bit hex strings, sharded by the first two characters (`ab/abcdef…`), with no extension. Original filenames are retained as metadata only.
- Metadata in `stored_files`: `storage_key`, `original_filename`, `mime_declared`, `mime_detected`, `size_bytes`, `checksum_sha256`, `width`, `height`, `uploaded_by`, `created_at`, `deleted_at`.

### 6.2 Upload pipeline

```
request (multipart, ≤20 MB)
 → empty-file and size check
 → allow-list by declared MIME (images: jpeg/png/webp; documents: pdf/jpeg/png)
 → magic-byte detection (Apache Tika); mismatch with declared type is rejected
 → filename sanitisation (metadata only; never used for storage)
 → images: decode, auto-orient, strip EXIF/GPS, re-encode (JPEG q85 / WebP), generate 320 px thumbnail
 → SHA-256 checksum stored
 → write to random key on the volume
 → insert stored_files + link row in one transaction
 → audit MEDIA_UPLOADED / DOCUMENT_UPLOADED
```

Rejections: `400 UNSUPPORTED_FILE_TYPE`, `413 FILE_TOO_LARGE`, `422 IMAGE_LIMIT_EXCEEDED`. An upload that fails any step leaves no orphan row or file.

### 6.3 Download pipeline

```
GET /api/v1/files/{id}
 → authenticate
 → load stored_files + owning entity link
 → assert link not soft-deleted, vehicle not deleted
 → if visibility = RESTRICTED: require inventory.manage_documents or audit.view
 → else require inventory.view
 → stream from disk with:
     Content-Type: detected type
     Content-Disposition: attachment; filename="<sanitised original>"
     X-Content-Type-Options: nosniff
     Cache-Control: private, no-store
 → audit DOCUMENT_DOWNLOADED { fileId, vehicleId, actor, ip, requestId }
```

No signed URLs in MVP; a signed URL would bypass the audit point. If a future CDN is introduced, the audit event must be emitted at signing time and the URL must be short-lived.

### 6.4 WhatsApp: Meta's token and customers' files (2026-12-31, `ADR-161`)

- **Tokens.** The access token is a setting (`WHATSAPP_ACCESS_TOKEN`), goes only into the `Authorization` header of calls to Meta, and is
  never logged, stored, audited or shown. The log has message ids, counts and Meta's error codes, never a text or a phone number.
- **The app's secret** (`WHATSAPP_APP_SECRET`) also goes to Meta, in the same header, for one question: which messages Meta passes on to the app
  (`ADR-165`). Meta answers that only to the app itself.
- **Fetching a file.** Only from an `https` address of Meta (`fbsbx`, `facebook`, `fbcdn`, `whatsapp`), no redirects, 20 MB at most, so a
  forged address never gets the token. The content decides what a file is, not what Meta says: photos (checked, turned, stripped of
  EXIF and GPS), PDF, and sound and video from a fixed list. Anything else is not kept.
- **Opening a file** (`EP-WA-012`) needs `whatsapp.use` and `crm.view_lead`, on a lead the caller may open or in a chat in WhatsApp Intake, for
  those who decide there; otherwise `404`. Sent as an attachment with `nosniff` and `no-store`, and audited.
- **Erasing** (`EP-WA-018`, `ADR-170`): only a chat in Junk or Blocked whose number no customer has. The messages go from the chat, from the disk and from the
  saved calls of Meta in one step; the audit log keeps who did it, when and how many messages, never a text or number. Backups keep them until they are
  overwritten (30 days on the server).
- **The PIN** for connecting the number goes from the administrator's screen to Meta and is neither kept nor logged.
- **A test server** writes only to the phones in `WHATSAPP_ALLOWED_RECIPIENTS`.

## 7. Audit design

### 7.1 Schema

`audit_logs`: `id BIGSERIAL`, `occurred_at timestamptz`, `actor_user_id`, `actor_email_snapshot`, `actor_role_snapshot`, `action`, `entity_type`, `entity_id`, `vehicle_id` (nullable, for vehicle-centric queries), `changes jsonb` (redacted), `reason`, `ip_address`, `user_agent`, `request_id`, `outcome` (`SUCCESS|DENIED|FAILED`).

### 7.2 Event catalogue (canonical)

| Group | Actions |
|---|---|
| Auth | `AUTH_LOGIN_SUCCEEDED`, `AUTH_LOGIN_FAILED`, `LOGIN_LOCKED`, `AUTH_LOGOUT`, `PASSWORD_CHANGED`, `PASSWORD_RESET`, `TOKEN_ISSUED`, `TOKEN_CONSUMED`, `SESSION_REVOKED` |
| Recovery and second factor | `TOTP_ENROLLED`, `TOTP_RESET`, `TOTP_REQUIREMENT_CHANGED`, `TEMPORARY_PASSWORD_ISSUED` |
| Users & roles | `USER_CREATED`, `USER_UPDATED`, `USER_INVITED`, `USER_ACTIVATED`, `USER_SUSPENDED`, `USER_DISABLED`, `USER_REACTIVATED`, `ROLE_ASSIGNED`, `ROLE_REVOKED`, `ROLE_CREATED`, `ROLE_DELETED`, `ROLE_PERMISSIONS_CHANGED` |
| Vehicles | `VEHICLE_CREATED`, `VEHICLE_UPDATED`, `VEHICLE_DELETED`, `VEHICLE_SUBMITTED`, `VEHICLE_REJECTED`, `VEHICLE_PURCHASE_APPROVED`, `VEHICLE_ARCHIVED`, `VEHICLE_UNARCHIVED`, `VEHICLE_PUBLISHED`, `VEHICLE_UNPUBLISHED`, `VEHICLE_RESERVED`, `VEHICLE_DELIVERED` |
| Lifecycle | `STATUS_CHANGED` (from/to), `INSPECTION_STARTED`, `INSPECTION_RECORDED`, `INSPECTION_PASSED`, `PREPARATION_STARTED`, `PREPARATION_COMPLETED` |
| Commercial | `PRICE_CHANGED`, `PRICE_OVERRIDE_APPROVED`, `SALE_RECORDED`, `SALE_CANCELLED`, `RESERVATION_CREATED`, `RESERVATION_CANCELLED`, `RESERVATION_EXPIRED`, `DELIVERY_SCHEDULED` |
| Procurement | `SUPPLIER_CREATED`, `SUPPLIER_UPDATED`, `PURCHASE_CREATED`, `PURCHASE_LINE_ADDED`, `PURCHASE_APPROVED`, `COST_ADDED`, `COST_UPDATED` |
| Data | `DOCUMENT_UPLOADED`, `DOCUMENT_TEMPLATE_CREATED`, `DOCUMENT_TEMPLATE_CHANGED` (2026-12-17, `ADR-121`: code and version number, or which parts changed — never the wording), `DOCUMENT_ISSUED`, `DOCUMENT_SENT`, `DOCUMENT_VIEWED`, `DOCUMENT_ACKNOWLEDGED`, `DOCUMENT_SIGNED` (`ADR-123`), `DOCUMENT_CANCELLED`, `DOCUMENT_REQUESTED`, `DOCUMENT_REQUEST_CANCELLED`, `CUSTOMER_FILE_VIEWED`, `CUSTOMER_FILE_REVIEWED` (2026-12-17, `ADR-124`: types, channel, action and reason code — never the file, its name or the reviewer's note; `DOCUMENT_UPLOADED` from a customer link records the link, type, detected type and size), `TEMPLATE_MESSAGE_SENT`, `FINANCE_APPLICATION_CHANGED` (2026-12-17, `ADR-120`/`ADR-122`: reference, channel, link id and version — never the link token, the wording or contact details; a view or acknowledgement through a customer link has no actor and records the customer's IP), `DOCUMENT_DOWNLOADED`, `DOCUMENT_DELETED`, `MEDIA_UPLOADED`, `REPORT_EXPORTED`, `AUDIT_QUERIED` |
| Security | `ACCESS_DENIED` (an attempt that the rules for accounts refused: a role or permission beyond one's own, or the account of somebody with more powers; `outcome` `DENIED`, `ADR-169`), `RATE_LIMIT_TRIGGERED`, `SETTING_CHANGED` |
| CRM | `ACTIVITY_SCHEDULED`, `ACTIVITY_UPDATED`, `ACTIVITY_COMPLETED`, `ACTIVITY_CANCELLED` (a follow-up: type and ids only, its words as `{"changed": true}`; added 2026-12-16, `ADR-106`), `ACTIVITY_ARRIVAL_RECORDED` (reception marked the customer of a booking arrived: the booking type only; added 2026-12-21, `ADR-137`), `LEAD_CREATED`, `LEAD_MESSAGE_SENT` (channel and status only, never the text or address), `LEAD_BOARD_VISIBILITY_CHANGED` (added 2026-12-15; since `ADR-163` also when the customer got in touch and the lead came back by itself, with no actor), `LEAD_REGISTRATION_ADDED`, `LEAD_PRIMARY_CHANGED` (registration only since `ADR-135`; added 2026-12-21, `ADR-134`), `CUSTOMER_UPDATED` (details edited: the names of the changed fields only; or an extra phone or email added or removed: its kind only; added 2026-12-16, `ADR-104`), `LEAD_AUTO_ASSIGNED` (the dispatcher gave a lead to a salesperson: lead id, weight, to; no actor for a scheduled run, otherwise the person who started it; added 2026-12-16, `ADR-103`), `LEAD_REVIEWED` (a manager recorded the 48-hour review of a lead: lead id only, a note as `{"changed": true}`; added 2026-12-17, `ADR-118`); changing the assignment mode or limit is `SETTING_CHANGED`. A lead moved forward by a reservation email is `STATUS_CHANGED` with `{from, to, by: "reservation email"}`: no actor when the email came from the mailbox, otherwise the person who put it through (upload by hand, Try again, Add as lead) (`ADR-136`, 2026-12-21). A lead moved by a person is `STATUS_CHANGED` with `{from, to}` and what the stage asked for: the ways the customer was contacted, a note as `{"changed": true}`, the deposit's amount and how it was paid, or the booking's id and type (`ADR-145`, 2026-12-28). `LEAD_DEPOSIT_CORRECTED` (a deposit typed in by hand was corrected: the amount and the way of paying before and after, and that a reason was given, never its words; added 2026-12-28, `ADR-146`), `LEAD_DEPOSIT_REMOVED` (a deposit was taken off a lead: its amount and how it was paid, and that a reason was given, never its words; added 2026-12-31, `ADR-162`); `LEAD_TEMPERATURE_CHANGED` (hot, warm, cold or automatic, from and to, and whether a reason was given, never its words; 2026-12-29, `ADR-149`); `WHATSAPP_CHAT_MATCHED` (a chat was put on a customer, moved, or given a new lead: how, never who wrote what), `WHATSAPP_FILE_OPENED` (a customer's WhatsApp file was opened or played: the message id, once per person and hour; both 2026-12-31, `ADR-161`), `WHATSAPP_CHAT_REVIEWED` (a stranger's chat was put in junk, taken out, blocked or unblocked: which of them), `WHATSAPP_CHAT_DELETED` (such a chat was deleted for good: how many messages; both without name, number or text, 2026-12-31, `ADR-170`) |
| Sales teams and leave | `TEAM_CREATED`, `TEAM_CHANGED`, `TEAM_MEMBER_ADDED`, `TEAM_MEMBER_REMOVED`, `STAFF_LEAVE_ADDED`, `STAFF_LEAVE_CANCELLED` (ids and dates only; `ADR-110`, 2026-12-16) |
| Internal chat | `CHAT_GROUP_CREATED`, `CHAT_GROUP_CHANGED`, `CHAT_MEMBER_ADDED`, `CHAT_MEMBER_REMOVED`, `CHAT_MEMBER_LEFT`, `CHAT_MANAGER_ADDED` (group and user ids only); `CHAT_CONVERSATION_MONITORED` (a `chat.monitor` holder opened a conversation or read its messages: conversation id and type, never content), `CHAT_MESSAGES_SEARCHED` (a keyword search in monitoring: the search is recorded as `{"keyword": true}`, never the words) — 2026-12-18, `ADR-127`; `CHAT_ATTACHMENT_OPENED` (a participant opened a chat file: attachment and conversation ids, never the name or content) — `ADR-131` |
| Integration | `EMAIL_ITEM_DISMISSED` (a reviewer deleted an email from the review list; the item id only, `ADR-109`, 2026-12-16; when the system clears old ones, one event with their number, `ADR-150`); `GATEWAY_CONNECTOR_POLLED` (a lead API gateway provider was fetched from on request; the connector code and counts only, `ADR-132`, 2026-12-21); `WHATSAPP_NUMBER_CONNECTED` (an administrator connected Cargem's number at Meta; never the PIN, `ADR-161`, 2026-12-31); `EMAIL_MAILBOX_CHECKED` (a member pressed Check now; counts only, never a sender, subject or address; added 2026-12-15, `ADR-102`). Scheduled checks are not audited per run: they are recorded on the connector (`last_attempted_at`, `last_successful_at`, `last_error`) and logged as counts |
| Platform | `PLATFORM_PERMISSION_ASSIGNED` (no dealership, `TQ-10`; the first two by the one-time start-up bootstrap, `TQ-20`) |

### 7.3 Tamper evidence

- The application connects as `cargem_app`, which has `INSERT` and `SELECT` on `audit_logs` only.
- `REVOKE UPDATE, DELETE ON audit_logs FROM cargem_app` is applied in bootstrap SQL.
- A trigger raises an exception on `UPDATE`/`DELETE` for any role except the migration role, protecting against future grant mistakes.
- Audit writes occur in the same transaction as the business change for state-changing commands, so a rolled-back change leaves no audit record. **A refused attempt is the exception (`ADR-169`, 2026-12-31):** its row is saved by itself with `outcome` `DENIED` and stays, although the refusal undoes everything else. Reads (downloads, exports) are logged after completion with `outcome`.
- Monthly range partitioning and retention are designed in but **not enabled** in MVP (OD-006); the table is created partitioned-ready by keeping `occurred_at` in every index.

### 7.4 Redaction allow-list

`changes` stores before/after for an explicit allow-list of fields: prices, statuses, ids, role codes, quantities, dates. Anything else is recorded as `{"changed": true}`.

Never recorded: passwords, password hashes, **temporary passwords, TOTP secrets and authenticator codes**, tokens, session ids, file bytes, full `internal_notes`, customer address, customer email, customer phone, document contents. Email addresses of actors are recorded; customer PII is referenced by id only.

`TEMPORARY_PASSWORD_ISSUED` records the issuer, the recipient's username, the stated reason and the expiry — never the credential. `TOTP_ENROLLED` and `TOTP_RESET` record the username and the reason, never the secret.

## 8. Input handling and API safety

| Control | Implementation |
|---|---|
| SQL injection | JPA/`JdbcTemplate` with bound parameters only; dynamic sorting against a whitelist enum; no query string concatenation except static view names |
| Mass assignment | Explicit request records per command; unknown JSON properties rejected; never bind entities |
| XSS | React escapes by default; no `dangerouslySetInnerHTML`; user text rendered as text; strict CSP |
| Path traversal | Storage keys generated, never derived from input; download resolves by id only |
| SSRF | No user-supplied URL fetching in MVP |
| Deserialisation | Jackson with polymorphic typing disabled |
| Error leakage | Stack traces never returned; problem+json carries a code, a safe message and `requestId`; correlation with logs by id |
| Rate limits | §9 |
| Statement timeout | 10 s for API queries, 120 s for report queries; `idle_in_transaction_session_timeout` 30 s |
| OpenAPI exposure | `/v3/api-docs` and Swagger UI disabled in production |

## 9. Rate limiting and abuse controls

| Endpoint group | Limit | Key | Response |
|---|---|---|---|
| `POST /auth/login` | 30 wrong ones/min (`ADR-164`; the 20 an hour named here before was never built) | IP, as in T-18 | `429 RATE_LIMITED` + `Retry-After` |
| `POST /auth/login` | 10 wrong ones/5 min (`ADR-164`) | The name as typed, known or not | `429 RATE_LIMITED` + `Retry-After` |
| `POST /auth/login` | 5 failures / 15 min lockout | Account | `401` then `423 ACCOUNT_LOCKED` |
| `POST /auth/forgot-password` | 3/hour (`ADR-164`) | The name as typed, known or not | `202` (uniform), then `429` |
| `POST /auth/forgot-password` | 20/hour (`ADR-164`) | IP | `202` (uniform), then `429` |
| `POST /auth/reset-password` | 5 attempts/hour | Token hash | `400 INVALID_TOKEN` |
| `POST /vehicles` | 30/hour | User | `429` |
| `POST /vehicles/{id}/files` | 60/hour | User | `429` |
| `GET /reports/{key}/export` | 10/hour, 2 concurrent | User | `429 EXPORT_CONCURRENCY_LIMIT` |
| All authenticated | 600/min | User | `429` |

Implementation: Caffeine-backed counters in the single application instance, keyed by IP (from the trusted forwarded header) or user id. Limits are configuration values in `system_settings` where operationally useful.

## 10. Secrets, transport and data at rest

| Item | Handling |
|---|---|
| Application secrets (DB password, SMTP credentials, session signing key, bootstrap admin) | Environment variables from a `.env` file readable only by root/`docker` user and never committed; `.env.example` documents names only |
| Session signing | Spring Session uses the JDBC store; cookie integrity relies on an opaque random id. No secret in the cookie |
| TLS | Caddy obtains and renews certificates automatically; HTTP redirects to HTTPS; HSTS enabled |
| Database | Not exposed publicly; bound to the Docker network only; password authentication; `scram-sha-256` |
| Backups | `pg_dump` piped to `restic` with AES-256 encryption; repository password stored separately from the backup destination |
| Uploads | Encrypted at rest only if the VPS volume is encrypted; documented as an operational requirement |
| `system_settings.is_secret` | Write-only; returned masked (`••••••••`); encrypted with the application key if stored, but credentials should live in env |
| Logs | No PII beyond actor email; no request bodies on auth endpoints |

## 11. UK GDPR and data protection

Legal basis: legitimate interests (staff administration, vehicle trading records) and contract (customer sales). No special-category data is processed. No marketing processing in MVP.

### 11.1 Personal data inventory

| Data | Subject | Where | Classification | Retention |
|---|---|---|---|---|
| Name, email, phone, job title | Staff | `users`, `user_profiles` | Internal | Employment + 6 years |
| Login attempts, IP, user agent | Staff | `login_attempts`, `audit_logs` | Internal | 90 days (attempts), 6 years (audit of financial actions) |
| Session ids | Staff | `spring_session` | Sensitive | Session lifetime + 30 days |
| Name, address, postcode, email, phone, driving licence | Customers | `customers` | Confidential | 7 years after sale (finance/tax), else 2 years |
| V5C scans, invoices, ID documents | Customers | `stored_files` | Restricted | Life of vehicle + 1 year |
| Vehicle images (may include number plates) | Incidental | `stored_files` | Internal | Life of vehicle |
| **Vehicle status history** | Vehicle | `vehicle_status_history` | Internal | **4 years from the sale date** (`ADR-076`) |
| **Field-level change history** | Vehicle / customer | `change_log` | Internal | **4 years from the sale date** (`ADR-076`) |
| **Vehicle audit events** | Staff | `audit_logs` (vehicle and commercial actions) | Internal | **4 years from the sale date** (`ADR-076`) |
| Audit snapshots | Staff | `audit_logs` | Internal | 6 years |

**Vehicle-history retention (decided 2026-12-09, `ADR-076`).** A vehicle's status history, field change log
and associated audit events are kept for **four years from the sale date**. Archived vehicles remain
readable for that period; archiving does not start or stop the clock. Deletion is never automatic in MVP
(`ADR-028`) — the period is enforced by an audited manual process and recorded as `RETENTION_PURGE`.

**Precedence, stated explicitly because it is a genuine tension.** `audit_logs` is kept for 6 years in
general. Rows that reference a vehicle are candidates for the 4-year vehicle rule, which would delete them
two years *earlier* than the general audit period. **No purge may shorten an audit row below the general
6-year period until `Q-010` is answered**; the 4-year figure is a minimum for vehicle history, not a maximum
for audit. This is recorded rather than resolved because deleting audit evidence early is not a decision an
engineer may take.

**These periods are operational policy, not legal advice.** `OD-006` still requires the accountant and
director to confirm that four years meets the dealership's HMRC and Companies Act obligations; nothing here
is a substitute for that sign-off.

### 11.2 Data subject rights (MVP process)

| Right | Process |
|---|---|
| Access | Administrator runs the customer/audit lookup and exports the record; no self-service in MVP |
| Erasure | Staff leavers: set `DISABLED`, anonymise email to `deleted+{id}@invalid`, null name/phone/title; audit rows retain the id but not PII beyond the actor email (documented exception for financial audit integrity). Customers: pseudonymise name/contact on request after the retention period, keeping financial totals |
| Rectification | Administrator edits the record; audited |
| Portability | CSV export of the customer record |

### 11.3 Breach readiness

- Audit trail enables scoping of unauthorised access.
- `REQUEST_ID` allows correlating logs across app and reverse proxy.
- Documented runbook in CICD_STRATEGY: identify, contain (session purge, password reset, key rotation), assess (ICO 72-hour threshold), notify.

## 12. Security testing requirements

| Test | Type | Gate |
|---|---|---|
| Permission matrix: every endpoint × every role | Integration, parameterised | 100% of endpoints |
| Field gating: cost/profit keys absent for each insufficient role | API contract | Must |
| CSRF: state-changing request without token → 403 | API | Must |
| WhatsApp webhook: unsigned, forged or changed body → 403, nothing saved; no other path or verb opened; no secret, message or number in the log | API | Must |
| Session fixation and rotation | API | Must |
| Rate limits on login and forgot-password | Integration | Must |
| Disabled/role-changed user loses access within 30 s | Integration | Must |
| Document download without permission → 403; direct path → 404 | API + deployment smoke | Must |
| Upload of disguised executable → 400 | Integration | Must |
| SQL injection and XSS payload corpus on search/filters | Integration + ZAP | Must |
| CSV formula injection | Unit + integration | Must |
| Audit immutability (`UPDATE`/`DELETE` fail) | Migration test | Must |
| Dependency and image scans | CI | No critical/high unfixed |
| ZAP baseline against staging | CI/ops | No high findings |
| Restore-from-backup drill | Ops | Evidence in acceptance checklist |

Target baseline: OWASP ASVS Level 1 with selected Level 2 controls (authentication, access control, file handling, logging).

## 13. Accepted risks

| ID | Risk | Justification | Compensating control | Review |
|---|---|---|---|---|
| AR-01 | ~~No MFA~~ **CLOSED** | — | TOTP is now the normal second factor (ADR-075) | **Resolved 2026-12-08** |
| AR-08 | TOTP secret stored unencrypted at rest | Implemented without at-rest encryption because key management is a deployment decision (OD-009) | Database and backup access is restricted to the operations role; secret never logged or audited; encryption required before production (`RISK-TOTP-1`) | Before production |
| AR-02 | ~~No row-level data scoping~~ | **Withdrawn 2026-12-04** — multi-tenancy makes tenant isolation mandatory (ADR-045) | RLS + application guard + isolation test suite per endpoint | Closed |
| AR-07 | Platform support staff cannot read tenant data without a grant | Tenant-visible, time-boxed, audited support access (ADR-051) | Read-only default, 60-minute expiry, audit on grant and use | Revisit at MS-R8 |
| AR-03 | Single VPS is a single point of failure | MVP cost/ops constraint | Nightly encrypted backups off-box; RTO 4 h documented and drilled | Post-MVP HA option |
| AR-04 | Application DB role can read audit rows | Needed for the audit UI | `UPDATE`/`DELETE` revoked; trigger; separate writer role for migrations | Continuous |
| AR-05 | No automated retention deletion | Risk of deleting financial evidence prematurely | Retention policy documented; manual process; nothing purged automatically | OD-006 |
| AR-06 | File malware scanning absent | No antivirus service in MVP infrastructure | Magic-byte allow-list, no execution, download as attachment, size limit | Post-MVP |

## 14. Management role decisions (2026-12-11)

Source: [MANAGEMENT_DECISIONS](../engineering/MANAGEMENT_DECISIONS.md). These are **approved** role definitions;
the capability codes marked *proposed* are not seeded yet and are a security change.

**Seeded 2026-12-14 (`V19_1`, `ADR-093`)** with the existing codes only; the §4.3 rows are canonical. The two
*proposed* codes are still not in the catalogue.

### 14.1 Sales Controller (`SALES_CONTROLLER`)

Renamed 2026-12-15 from Controller (`CONTROLLER`) at the client's request (`ADR-101`, `V22_10`); the role, its id,
its ten grants and every user holding it are unchanged.

| Capability | Grant |
|---|---|
| `crm.view_lead`, `crm.move_lead`, `crm.assign_lead`, `crm.manage_activity` | Yes |
| `customers.view`, `customers.manage` | Yes — within the dealership, including customers outside their team |
| `reports.view`, `reports.export` | Yes — all teams in the dealership |
| `users.view` | Yes |
| `users.manage_salespeople` *(proposed)* | Yes — team membership and profile fields only |
| `dashboard.view` | Yes |
| `users.manage`, role/grant changes | **No** |
| Cash payment entry (`payment.cash`) | **No** |
| Cross-dealership access | **No** without an explicit grant |

Sales Controller and Sales Manager remain distinct roles; their grants are configured independently.

### 14.2 Receptionist (`RECEPTIONIST`)

| Capability | Grant |
|---|---|
| `customers.view`, `customers.manage` | Yes — create walk-in profiles, read contact history |
| `crm.book_appointment` *(proposed)* | Yes — schedule and reschedule viewings |
| `dashboard.view` | Yes |
| `crm.view_lead`, `crm.assign_lead`, `crm.move_lead` | **No** |
| Deals, invoices, payments, customer deletion | **No** |
| Cross-dealership access | **No** |

Every appointment change is attributed and audited. "Customer contact history" means contact details and event
dates, not message bodies, until a separate communication permission is approved.

### 14.2a Logistics (`LOGISTICS`) and Workshop (`WORKSHOP`)

Added 2026-12-21 at the user's request (`ADR-138`): the people who move, prepare and hand over cars share the diary.

| Capability | Grant |
|---|---|
| `diary.use` | Yes — the shared diary; book, be the person a booking is with, mark an arrival, be told when their customer arrives |
| `inventory.view` | Yes — read-only stock, no cost or margin |
| `dashboard.view`, `chat.use` | Yes |
| `customers.view`, `customers.manage`, `crm.*` | **No** — the diary shows who is coming; the profile and the lead stay closed |
| Costs, deals, invoices, payments | **No** |

The grants are a starting set; an administrator may change them (`ADR-042`).

### 14.3 Separation of concerns

Customer visibility (`customers.view`), customer editing (`customers.manage`), lead visibility
(`crm.view_lead` + ownership), reassignment (`crm.assign_lead`), conversation access (communication
permissions) and financial actions (`payment.*`, `invoice.*`) are **independent grants**. Sharing a customer
never implies sharing a lead, and no role is granted a capability by implication.

### 14.4 Cross-dealership access

Not a role. A system administrator may create a `dealership_access_grants` row for a named user and dealership
with a reason and an expiry. Issue, use and expiry are audited; RLS honours only an active grant. No role,
including `SYSTEM_ADMIN` in normal operation, reads all tenants by default.

### 14.5 Known catalogue gaps

`crm.customer.manage`, `crm.view_lead_all` and `invoice.create` are referenced by requirements but are absent
from the 44-code catalogue. The customer endpoint currently uses `customers.manage`/`customers.view`. Correct
the requirement and seed the code together; do not gate an endpoint on a code that does not exist.
