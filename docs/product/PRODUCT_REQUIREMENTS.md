# Cargem Inventory Management — Product Requirements

> **Owner:** Product
> **Canonical artefacts:** `FR-*`, `NFR-*`, glossary, business-rule formulas
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [USER_STORIES.md](./USER_STORIES.md) · [WORKFLOWS.md](./WORKFLOWS.md) · [../architecture/SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md) · [../TRACEABILITY_MATRIX.md](../TRACEABILITY_MATRIX.md)

---

## 1. Vision

Cargem buys, prepares and sells vehicles. Today that lifecycle lives in spreadsheets, WhatsApp threads and memory, which means stock is counted twice, costs are estimated after the sale, and nobody can say which cars have been sitting on the forecourt for 90 days without rebuilding a spreadsheet.

This product is the single operational record for Cargem's vehicle stock: every vehicle from the moment it is identified as a purchase opportunity until it is delivered and archived. It is an **internal staff application**, not a public marketplace. It exists so that a stock controller can register a purchase in two minutes, a sales executive can confirm in one screen whether a car is available, and the director can see capital tied up in stock and realised margin without asking anyone.

Success means staff stop maintaining inventory spreadsheets and start trusting the system as the source of truth.

## 2. Goals

| # | Goal | Measure |
|---|---|---|
| G1 | One authoritative vehicle record | 100% of stock recorded in the system; no parallel inventory spreadsheet after UAT |
| G2 | Controlled lifecycle | Zero vehicles in a status that the transition matrix forbids; every status change attributable to a user |
| G3 | Trustworthy economics | Landed cost and margin reproducible from the ledger; no cost entered twice |
| G4 | Fast daily work | Vehicle list responds within NFR-001; a stock controller can complete intake in under 3 minutes |
| G5 | Appropriate confidentiality | Cost, margin and documents invisible to roles without permission — proven by tests, not by UI hiding |
| G6 | Auditability | Every sensitive action attributable to actor, time and target |

## 3. Non-goals (MVP)

Explicitly **not** built in this MVP. These are recorded so that scope cannot drift and so that integration boundaries are deliberate.

| # | Not in MVP | Consequence |
|---|---|---|
| NG1 | ~~VAT **invoice generation**~~ **Superseded 2026-12-09 (`ADR-077`, `Q-003`)** | The platform **does** issue the customer invoice, gated on zero balance, completed physical checks and no pending tasks, and generates a gate-pass barcode on issue. *How* a margin-scheme invoice presents VAT remains with the accountant (`OD-VAT-1`), as does the tax point (`OD-PAY-1`) |
| NG2 | Public customer-facing portal or marketing website | Internal staff only |
| NG3 | Payroll calculations (PAYE/NI, pension, RTI, statutory pay) in this phase | Deferred to post-cutover (ADR-038); HR **records** ship, payroll does not |
| NG4 | Inter-entity accounting: transfers between legal entities, entity-level ledgers, consolidation eliminations | One entity today (ADR-049); the columns and reference data exist, the behaviour is post-cutover |
| NG5 | ~~MFA, SSO, social login~~ **MFA superseded 2026-12-09 (`ADR-075`)** | **TOTP is the normal second factor**; SSO and social login remain out of scope |
| NG6 | The mobile app itself | The API contract is prepared for it (ADR-041); nothing is built |
| NG7 | Any AI feature that auto-commits a business change | AI output is suggest-only (ADR-034) |
| NG8 | Bulk edit and CSV import (UI) | Post-MVP convenience, not parity |
| NG9 | Automated document retention purge | Retention policy documented, deletion is manual (OD-006) |
| NG10 | Real-time dashboards (websockets), push notifications | Dashboard refreshes on navigation and via cache TTL |

## 4. Personas

| Persona | Role(s) | Primary jobs | Sensitive access |
|---|---|---|---|
| Priya — System Administrator | `SYSTEM_ADMIN` | Keep the platform running, manage users and grants, investigate incidents | Everything, including audit and settings |
| David — Director / Owner | `DIRECTOR` | See capital tied up, margin, ageing stock; approve exceptions | Cost, profit, all reports, audit |
| Marcus — Inventory Manager | `INVENTORY_MANAGER` | Own stock accuracy, purchasing, preparation, publication | Cost, purchases, all inventory actions |
| Aisha — Stock Controller | `STOCK_CONTROLLER` | Intake, inspections, prep tasks, photos, documents, publishing | Cost **visible**, profit **hidden**, no sales |
| Sophie — Sales Manager | `SALES_MANAGER` | Availability, reservations, deal approval, discounts | Cost and profit visible, can approve discounts |
| Tom — Sales Executive | `SALES_EXECUTIVE` | Find available cars, reserve for a customer, record a sale | **No cost, no profit, no minimum price** |
| Rachel — Finance Officer | `FINANCE_OFFICER` | Purchase approvals, valuation reporting, export for the accountant | Cost and profit visible; no inventory editing |
| (reserved) HR Manager | `HR_MANAGER` | Future HR module | Minimal: dashboard, users list, settings view |
| (reserved) Employee | `EMPLOYEE` | Future general staff | Dashboard and inventory view only |

## 5. Scope summary

**In:** authentication, sessions, RBAC with granular permissions, user administration, dashboard KPIs/charts, vehicle inventory with media and documents, lifecycle state machine, inspections, preparation tasks, suppliers, purchase headers/lines, cost ledger with landed cost, pricing with discount approval, customers (minimal), reservations with expiry, sales with delivery and margin snapshot, eight reports with CSV/XLSX export, audit trail, system settings, in-app notifications.

**Out:** see §3.

## 6. Functional requirements

Priorities use MoSCoW. `MS-n` is the milestone that delivers the requirement (see [IMPLEMENTATION_ROADMAP.md](../engineering/IMPLEMENTATION_ROADMAP.md)). Permissions are defined in [SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md).

### 6.1 Authentication and account security (`FR-AUTH`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-AUTH-001 | A user authenticates with email and password and receives a server-side session. Invalid credentials return one generic error that does not reveal whether the email exists. | Must | Public | MS-1 |
| FR-AUTH-002 | A user can log out; the session is destroyed server-side and the cookie cleared. | Must | Authenticated | MS-1 |
| FR-AUTH-003 | Sessions expire after 30 minutes idle and 8 hours absolute; the session identifier is rotated on login and the cookie is `HttpOnly`, `Secure`, `SameSite=Lax`. | Must | Authenticated | MS-1 |
| FR-AUTH-004 | A user can request a password reset. The response is identical whether or not the email exists. A single-use link valid for 60 minutes is emailed. | Must | Public | MS-1 |
| FR-AUTH-005 | A user can set a new password using a valid reset token. The token is invalidated on use, all existing sessions are revoked, and the password enters history. | Must | Public | MS-1 |
| FR-AUTH-006 | An authenticated user can change their own password by supplying the current password; all other sessions are revoked. | Must | Authenticated | MS-1 |
| FR-AUTH-007 | An administrator can invite a user; the invitee sets a password through a single-use link and the account moves `INVITED → ACTIVE`. | Must | `users.manage` | MS-1 |
| FR-AUTH-008 | An administrator can suspend or disable an account; all sessions for that user are destroyed immediately and further authentication is rejected. | Must | `users.manage` | MS-1 |
| FR-AUTH-009 | Five consecutive failed logins lock the account for 15 minutes. Login is rate limited per IP and per email; lockout events are audited. | Must | Public | MS-1 |
| FR-AUTH-010 | Every state-changing request requires a valid CSRF token; the token is exposed to the SPA via a readable cookie and bootstrapped through `GET /api/v1/auth/csrf`. | Must | All | MS-1 |
| FR-AUTH-011 | Passwords must be at least 12 characters, pass a common-password blocklist, and must not match the previous three passwords. Passwords are hashed with Argon2id. | Must | All | MS-1 |
| FR-AUTH-012 | The sign-in identity is a company username; an email address is optional contact data. Normal authentication is username + password + TOTP. A TOTP code is 6 digits, 30-second period, accepted one step either side of now, and a step that has authenticated once cannot be reused. | Must | All | MS-R1 |
| FR-AUTH-013 | A user who has not enrolled a second factor receives a restricted session that can reach only the enrolment endpoints, logout, `me` and `csrf`; every other endpoint returns 403 `RESTRICTED_SESSION`. A temporary password produces an equivalent restriction that permits only a password change. | Must | All | MS-R1 |
| FR-AUTH-014 | An authorised administrator can issue a temporary credential for any user. It is returned exactly once, expires (default 24 h), is single-use, and forces a password change at the next sign-in. Every issuance is audited without the credential. This is the recovery path for a user with no email address. | Must | `users.manage` | MS-R1 |
| FR-AUTH-015 | An authorised administrator can reset a user's second factor. The secret, enrolment and last-used step are cleared, sessions are revoked, and the user must re-enrol at the next sign-in. Resetting an unenrolled user is idempotent and audited. | Must | `users.manage` | MS-R1 |

### 6.2 Users, roles and permissions (`FR-RBAC`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-RBAC-001 | An authorised user can list users with search, status filter, role filter and pagination, and see last login and account status. | Must | `users.view` | MS-1 |
| FR-RBAC-002 | An authorised user can create a user with username, first name, last name, optional email/phone/job title, and role assignments. The username is mandatory and unique; the email is optional contact data and is never required to create, sign in or recover an account. | Must | `users.manage` | MS-1 |
| FR-RBAC-003 | An authorised user can edit a user's profile details and email (email uniqueness enforced case-insensitively). | Must | `users.manage` | MS-1 |
| FR-RBAC-004 | An authorised user can activate, suspend or disable an account, with a mandatory reason for suspension/disable. | Must | `users.manage` | MS-1 |
| FR-RBAC-005 | An authorised user can assign and revoke roles. A user must hold at least one role while active. | Must | `users.manage` | MS-1 |
| FR-RBAC-006 | An authorised user can view roles and their granted permissions. | Must | `roles.view` | MS-1 |
| FR-RBAC-007 | An authorised user can edit the permission grants of a role. `SYSTEM_ADMIN` grants are immutable; grants are limited to permissions the actor holds. | Must | `roles.manage` | MS-1 |
| FR-RBAC-008 | The permission catalog is read-only through the API and cannot be created, renamed or deleted at runtime. | Must | `roles.view` | MS-1 |
| FR-RBAC-009 | `GET /api/v1/me` returns the authenticated user, roles, effective permission codes and profile summary; the SPA uses it for navigation and action visibility only. | Must | Authenticated | MS-1 |
| FR-RBAC-010 | Every endpoint enforces its required permission server-side; the frontend is never the authorization boundary. | Must | Engineering | MS-1 |
| FR-RBAC-011 | A user cannot grant a role whose grants exceed their own, cannot remove the last active `SYSTEM_ADMIN`, and cannot change their own roles. | Must | Engineering | MS-1 |
| FR-RBAC-012 | Navigation items, actions and fields are hidden when the user lacks the corresponding permission, and hidden elements never reach the client payload. | Must | Authenticated | MS-1 |

### 6.3 Dashboard (`FR-DASH`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-DASH-001 | The dashboard shows inventory KPI cards: total, available, reserved, sold (period), under preparation, awaiting inspection, newly added (30 days), ageing stock. | Must | `dashboard.view` | MS-6 |
| FR-DASH-002 | Financial KPI cards show total purchase value, landed capital, expected selling value, potential gross margin, realised sales value (period), average purchase price and average days in stock. Cost/profit cards are omitted entirely without `inventory.view_cost` / `inventory.view_profit`. | Must | `dashboard.view` | MS-6 |
| FR-DASH-003 | The dashboard shows four charts: inventory by status, acquisitions vs sales by month (12 months), inventory by make (top 8), and vehicle age distribution. | Must | `dashboard.view` | MS-6 |
| FR-DASH-004 | Operational widgets show recently added vehicles, vehicles requiring attention (ageing, failed inspection, missing publication data), upcoming preparation tasks and recent activity for the current user's permitted scope. | Must | `dashboard.view` | MS-6 |
| FR-DASH-005 | Every KPI is computed from the definitions in §7.4; no dashboard query returns a figure that contradicts the corresponding report. | Must | Engineering | MS-6 |

### 6.4 Vehicle inventory (`FR-VEH`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-VEH-001 | An authorised user can create a vehicle with identification fields (make, model, variant, year, registration, VIN, mileage, fuel, transmission, engine size, body, colour, doors, seats), stock location and supplier. | Must | `inventory.create` | MS-2 |
| FR-VEH-002 | The system generates a unique stock reference `CGM-<year>-<sequence>` and rejects duplicate VINs and duplicate registration numbers among non-deleted vehicles. | Must | Engineering | MS-2 |
| FR-VEH-003 | An authorised user can edit vehicle identification, condition and inventory fields; commercial fields have their own endpoint and permission. | Must | `inventory.update` | MS-2 |
| FR-VEH-004 | A vehicle detail page shows overview, pricing (gated), condition and inspection, preparation, documents, images and history. | Must | `inventory.view` | MS-2 |
| FR-VEH-005 | An authorised user can permanently delete a `DRAFT` vehicle only when it has no purchases, costs, reservations, sales or documents; the action is audited. | Should | `inventory.update` | MS-2 |
| FR-VEH-006 | An authorised user can set selling price, minimum selling price, target margin and VAT flag; a sale below the minimum requires `inventory.approve`. | Must | `inventory.update_pricing` | MS-4 |

### 6.5 Search and discovery (`FR-SRCH`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-SRCH-001 | Keyword search matches stock reference, registration (normalised, space-insensitive), VIN, make, model and variant using trigram matching. | Must | `inventory.view` | MS-2 |
| FR-SRCH-002 | Filters are available for status (multi), make, model, fuel, transmission, body type, stock location, assigned user, price range, mileage range and year range. | Must | `inventory.view` | MS-2 |
| FR-SRCH-003 | Results can be sorted by any whitelisted column with a deterministic tiebreaker. | Must | `inventory.view` | MS-2 |
| FR-SRCH-004 | Results are paginated server-side (25 default, 100 maximum) with total count and page count. | Must | `inventory.view` | MS-2 |
| FR-SRCH-005 | Users can save named filters. | Won't | — | Post-MVP |
| FR-SRCH-006 | Archived vehicles are excluded by default and retrievable through an explicit filter. | Must | `inventory.view` | MS-2 |

### 6.6 Media and documents (`FR-MEDIA`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-MEDIA-001 | An authorised user can upload up to 30 images per vehicle; the first image is primary by default; thumbnails are generated. | Must | `inventory.manage_documents` | MS-2 |
| FR-MEDIA-002 | An authorised user can upload documents with a category (V5C, purchase invoice, inspection report, service record, MOT, other) and a visibility of `INTERNAL` or `RESTRICTED`. | Must | `inventory.manage_documents` | MS-2 |
| FR-MEDIA-003 | Files are never served statically. Every download passes a permission and visibility check and is audited. | Must | `inventory.view` | MS-2 |
| FR-MEDIA-004 | An authorised user can reorder images and choose the primary image. | Must | `inventory.manage_documents` | MS-2 |
| FR-MEDIA-005 | An authorised user can soft-delete a file; the binary is retained until the reconciler purges it and the deletion is audited. | Must | `inventory.manage_documents` | MS-2 |
| FR-MEDIA-006 | Uploads are limited to 20 MB, validated by magic bytes against an allow-list, images are re-encoded to remove EXIF/GPS, and filenames are never used as storage paths. | Must | Engineering | MS-2 |

### 6.7 Lifecycle and stock operations (`FR-LIFE`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-LIFE-001 | Only transitions listed in the matrix in [WORKFLOWS.md](./WORKFLOWS.md) succeed; all others return `422 INVALID_TRANSITION`. | Must | Per transition | MS-3 |
| FR-LIFE-002 | Every status change is appended to vehicle history with from, to, actor, reason and timestamp; history is never updated or deleted. | Must | `inventory.view` | MS-3 |
| FR-LIFE-003 | Publication requires selling price > 0, a minimum selling price, at least the configured number of images (default 3), the configured required documents and a valid inspection. | Must | `inventory.publish` | MS-3 |
| FR-LIFE-004 | A reservation can be created only for a sellable vehicle, by a permitted user, naming a customer. **Multiple reservations may exist per vehicle as a dated queue; position 1 is unique and holds the vehicle** (`ADR-062`, confirmed 2026-12-09). | Must | `inventory.reserve` | MS-5 |
| FR-LIFE-005 | **The hold is two-stage** (`ADR-081`): a £99 reservation sets `RESERVED` for **two days**; a further **£401 with a signed order form** sets `DEPOSIT` (non-refundable) and holds for longer. Expiry restores the vehicle's prior sellable status. | Must | System | MS-5 |
| FR-LIFE-006 | A sale is created in one transaction that writes the sale, moves the vehicle to `SOLD` and appends history; no vehicle can have two live sales. | Must | `inventory.sell` | MS-5 |
| FR-LIFE-007 | Cancelling a sale records a reason, restores the vehicle to a sellable status and permits a subsequent sale. | Must | `inventory.sell` | MS-5 |
| FR-LIFE-008 | Archiving removes a vehicle from operational lists but keeps all records; archived vehicles can be unarchived, restoring the previous status. | Must | `inventory.archive` | MS-3 |
| FR-LIFE-009 | A sale price below the vehicle's minimum selling price requires an approver holding `inventory.approve` and records both the requested and approved values. | Must | `inventory.sell`, `inventory.approve` | MS-4 |
| FR-LIFE-010 | An authorised user records an inspection from a template; the checklist is snapshotted into the record so later template edits do not alter history; results are `PASSED`, `PASSED_WITH_ADVISORIES` or `FAILED`. | Must | `inventory.manage_inspection` | MS-3 |
| FR-LIFE-011 | Preparation tasks support title, notes, mandatory flag, due date and actual cost; completing a task posts its cost to the cost ledger exactly once. | Must | `inventory.manage_preparation` | MS-3 |

### 6.8 Procurement and costs (`FR-PROC`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-PROC-001 | An authorised user can create and edit suppliers with name, contact details, address, account reference and notes. | Must | `suppliers.manage` | MS-4 |
| FR-PROC-002 | An authorised user can record a purchase header (supplier, invoice number, invoice date, status) where the supplier invoice number is unique per supplier. | Must | `purchases.manage` | MS-4 |
| FR-PROC-003 | Purchase lines link vehicles to a purchase with an amount and VAT flag; a vehicle has at most one live purchase line. | Must | `purchases.manage` | MS-4 |
| FR-PROC-004 | A purchase can be submitted for approval and approved by a user with `purchases.approve`; the approver must not be the creator unless they are `SYSTEM_ADMIN`. | Must | `purchases.approve` | MS-4 |
| FR-PROC-005 | Additional costs are recorded against a vehicle with a category, amount, VAT flag, incurred date and optional note. | Must | `purchases.manage` | MS-4 |
| FR-PROC-006 | Landed cost is derived, never entered: the sum of all non-deleted cost rows for the vehicle, and is visible only with `inventory.view_cost`. | Must | `inventory.view_cost` | MS-4 |
| FR-PROC-007 | An authorised user can attach the supplier invoice document to a purchase. | Should | `purchases.manage` | MS-4 |

### 6.9 Customers, reservations and sales (`FR-SALE`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-SALE-001 | An authorised user can create and search customers (individual or trade) with contact details and address; customer records are personal data and are permission-gated. | Must | `customers.view` / `customers.manage` | MS-5 |
| FR-SALE-002 | An authorised user can reserve a vehicle for a customer, recording the reservation expiry and an optional deposit amount and reference. | Must | `inventory.reserve` | MS-5 |
| FR-SALE-003 | An authorised user can create a sale for a customer with sale price, payment status, sale type and salesperson; the system assigns a unique sale number and snapshots the price and landed cost. | Must | `inventory.sell` | MS-5 |
| FR-SALE-004 | An authorised user can record delivery with delivery date and mileage; the vehicle becomes `DELIVERED` and the cost snapshot is frozen. | Must | `inventory.sell` | MS-5 |
| FR-SALE-005 | An authorised user can cancel a sale with a mandatory reason; the vehicle returns to a sellable status and the cancellation is audited. | Must | `inventory.sell` | MS-5 |

### 6.10 Reports and export (`FR-RPT`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-RPT-001 | The report index lists only reports the user may run; each report declares its required permission. | Must | `reports.view` | MS-6 |
| FR-RPT-002 | Eight reports are available: current stock, stock valuation, vehicle status, ageing inventory, acquisition cost, preparation, sold vehicles, user activity. | Must | Per report | MS-6 |
| FR-RPT-003 | A report can be exported as CSV; cells beginning with `=`, `+`, `-`, `@`, tab or carriage return are prefixed to prevent formula injection. | Must | `reports.export` | MS-6 |
| FR-RPT-004 | A report can be exported as XLSX with a header row, column widths and no formulas. | Should | `reports.export` | MS-6 |
| FR-RPT-005 | Exports apply the same field gating as the UI, cap at 50,000 rows, are limited to two concurrent exports, and write a `REPORT_EXPORTED` audit event with row count and filter hash. | Must | `reports.export` | MS-6 |

### 6.11 Audit and activity (`FR-AUD`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-AUD-001 | The system records authentication events, user and role changes, vehicle creation/update/deletion, status changes, cost and price changes, document upload/download/deletion, approvals and exports. | Must | System | MS-1+ |
| FR-AUD-002 | An authorised user can query audit events by actor, action, entity type, entity id and date range, paginated and newest first. | Must | `audit.view` | MS-7 |
| FR-AUD-003 | Audit rows cannot be updated or deleted through the application or the application's database role. | Must | Engineering | MS-7 |
| FR-AUD-004 | Audit records never contain passwords, tokens, session identifiers or file contents; free-text fields are redacted per the allow-list in SECURITY_DESIGN. | Must | Engineering | MS-7 |

### 6.12 Settings and notifications (`FR-SYS`)

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-SYS-001 | System settings cover ageing threshold, minimum publication images, required publication documents, reservation expiry days, discount approval threshold and the VAT rate. Secret values are write-only and never returned. | Must | `settings.view` / `settings.manage` | MS-R1 |
| FR-SYS-002 | In-app notifications alert assigned users to preparation due dates, ageing thresholds, reservation expiry and approval requests; users can mark them read. | Should | Authenticated | MS-R6 |
| FR-SYS-003 | The OpenAPI document is generated and published in non-production environments, and the TypeScript client is generated from it in CI. | Should | Engineering | MS-R1 |

### 6.13 HR records (`FR-HR`)

This phase delivers HR **records** only. Payroll calculations are deferred (ADR-038, NG3). Every HR
entity carries field-level change history like every other module.

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-HR-001 | An authorised user can maintain employee records — a user, contract type, start and end date, department, job title, manager and continuous-service date — with at most one active employment per user. | Must | `hr.view` / `hr.manage_employees` | MS-R7 |
| FR-HR-002 | An authorised user can define shift patterns and build a rota per period, assigning employees to shifts without double-booking, and publish a draft rota. | Must | `hr.manage_rota` | MS-R7 |
| FR-HR-003 | An authorised user can set holiday entitlement per employee and year, receive and approve or reject holiday requests, and see remaining balance; balance cannot go negative without approval. | Must | `hr.manage_holidays` | MS-R7 |
| FR-HR-004 | An authorised user can record absences (sickness, unauthorised, other) with start/end and approval, reject overlapping absences, and flag sickness for return-to-work. | Must | `hr.manage_absence` | MS-R7 |

### 6.14 Due-In purchase intake (`FR-DUE`)

Due-In is the **entry point of the system**: every vehicle reaches stock through it. The full
specification, field priorities, business rules and open questions are owned by
[modules/M-DUE_IN.md](./modules/M-DUE_IN.md). Requirements here are the traceable summary.

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-DUE-001 | An authorised user can create a due-in by entering a VRM and, optionally, a VIN; a due-in requires at least one of them. | Must | `duein.create` | MS-R3 |
| FR-DUE-002 | Entering a known VRM populates vehicle data from the paid lookup provider, and the full provider payload is persisted so the same VRM is never paid for twice. | Must | `duein.create` | MS-R3 |
| FR-DUE-003 | A paid lookup refresh is an explicit, permissioned action that shows the cost before confirming, and month-to-date lookup spend is visible. | Must | `duein.lookup` | MS-R3 |
| FR-DUE-004 | An authorised user can record the purchase price, scheme (Margin or Standard), vendor, funder, payment method and the fee lines (Buyers, Transport, Assured), each with a VAT flag. | Must | `duein.edit` | MS-R3 |
| FR-DUE-005 | Total VAT and Grand Total are computed from the price and flagged fees and are never editable. | Must | Engineering | MS-R3 |
| FR-DUE-006 | An authorised user can record seller contact details, collection address (with an optional alternative address), on-site drop-off, collection date and window, the Invoice To block, and the seller's bank details. | Must | `duein.edit` | MS-R3 |
| FR-DUE-007 | An invoice image can be uploaded and OCR extracts the fee and VAT amounts and the addresses as suggestions, each with a confidence, requiring human confirmation before anything is stored. | Should | `duein.ocr_review` | MS-R3 |
| FR-DUE-008 | Pay marks a due-in `PAID`, recording actor and timestamp, and is refused unless the completeness guards pass, listing every unmet item. | Must | `duein.pay` | MS-R3 |
| FR-DUE-009 | Add to Stock and Create Purchase Invoice creates the vehicle, the purchase invoice, the fee cost rows and the link atomically; either all commit or none. | Must | `duein.promote` | MS-R3 |
| FR-DUE-010 | The due-in worklist groups purchases by collection date, shows days to collection and flags overdue, and shows balance due per row, per group and in total. | Must | `duein.view` | MS-R3 |
| FR-DUE-011 | HPI-checked and on-finance status are recorded and gate payment when unresolved. | Must | `duein.edit` | MS-R3 |
| FR-DUE-012 | A due-in can be cancelled with a reason, including after payment, with the cancellation audited and excluded from balances. | Must | `duein.cancel` | MS-R3 |
| FR-DUE-013 | Seller bank details are encrypted at rest and readable only with `duein.view_bank`. | Must | Engineering | MS-R3 |
| FR-DUE-014 | An SMS can be sent to the seller's mobile from the due-in using a named template. | Should | `duein.edit` | MS-R3 |
| FR-DUE-015 | A due-in has one of five statuses — `DUE_IN`, `BOOKED`, `DELAYED`, `COMPLETED`, `CANCELLED` — and payment is tracked separately as an orthogonal flag with actor and timestamp. | Must | `duein.edit` | MS-R3 |
| FR-DUE-016 | Setting `CANCELLED` requires a cancellation reason and refuses the change without one. | Must | `duein.cancel` | MS-R3 |
| FR-DUE-017 | Where the purchase is externally funded, a 120-day funding deadline is computed, surfaced with warnings as it approaches, and reporting flags overdue funding. | Must | `duein.view` | MS-R3 |
| FR-DUE-018 | A due-in can be tagged with one of nine configurable colour labels, shown and filterable in the worklist. | Should | `duein.edit` | MS-R3 |
| FR-DUE-019 | Add to Stock is disabled until paid, with the reason for the disabled state stated to the user. | Must | `duein.promote` | MS-R3 |
| FR-DUE-020 | Notes on a due-in are attributed, timestamped entries, soft-deletable and audited. | Should | `duein.edit` | MS-R3 |
| FR-DUE-021 | MOT history is populated from the lookup at due-in, retained independently of the lookup payload, and is the single source read by every downstream screen. | Must | `duein.create` | MS-R3 |
| FR-DUE-022 | A new MOT test can be appended with date, mileage, result, expiry and test station, recorded with an actor, without overwriting a lookup-sourced test. | Must | `newin.edit` | MS-R3 |
| FR-DUE-023 | The vehicle's MOT expiry is derived from the most recent test record and cannot be edited independently of it. | Must | Engineering | MS-R3 |
| FR-DUE-024 | A due-in records the purchase date, which may predate entry into the system, may not be in the future, and is carried unchanged onto the vehicle at promotion. | Must | `duein.edit` | MS-R3 |

### 6.15 New In vehicle record and preparation (`FR-NEWIN`)

New In is everything after Due-In and before the vehicle is forecourt-ready. A vehicle can be New In
while at auction, in transit, mid-inspection or awaiting parts; `New In` means "we own it", not "we can
sell it". **Stock is a separate, later module.** Full specification, tab registry, inspection taxonomy
and field detail are owned by [modules/M-NEW_IN.md](./modules/M-NEW_IN.md).

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-NEWIN-001 | Add to Stock creates the vehicle, sets status `New In`, and creates one default Valeting task, all atomically. | Must | `duein.promote` | MS-R3 |
| FR-NEWIN-002 | Arrival is recorded by an `Auction In` action that sets the Arrived on Forecourt date and the location in one transaction. | Must | `newin.arrival` | MS-R3 |
| FR-NEWIN-003 | Days from purchase to arrival is derived by query and reported as average delivery time with monthly comparison. | Must | `reports.view` | MS-R3 |
| FR-NEWIN-004 | Stock can be browsed by manufacturer tile, then listed by model family with status tag, price and location. | Must | `newin.view` | MS-R3 |
| FR-NEWIN-005 | The vehicle record is a tabbed shell whose tab set and order are configurable per privilege set without a deploy. | Must | `newin.tab.configure` | MS-R3 |
| FR-NEWIN-006 | A hidden tab is also refused by its API; hiding is UX, not security. | Must | Engineering | MS-R3 |
| FR-NEWIN-007 | Multiple documents and photographs per vehicle, multiple pages each, with service history as a first-class category. | Must | `newin.documents` | MS-R3 |
| FR-NEWIN-008 | A registration-on-trade action records date and actor and sets a Live on Trade flag distinct from publication. | Should | `newin.edit` | MS-R3 |
| FR-NEWIN-009 | The Invoice tab shows an in-place modification log with field, old value, new value, actor and timestamp. | Must | `invoice.view_modification_log` | MS-R3 |
| FR-NEWIN-010 | The Deal Builder produces a printable, non-binding quote with add-ons, deposit and finance payments, carrying a disclaimer. | Must | `newin.deal_builder` | MS-R3 |
| FR-NEWIN-011 | A saved quote is versioned and re-printable, and records the prices used at the time. | Must | `newin.deal_builder` | MS-R3 |
| FR-NEWIN-012 | Monthly payments are computed server-side by one shared finance calculation; APR and terms are settings. | Must | Engineering | MS-R3 |
| FR-NEWIN-013 | MPI has a deadline of 48 working hours from actual arrival, weekends excluded, computed and surfaced with an overdue view. | Must | `newin.mpi.complete` | MS-R3 |
| FR-NEWIN-014 | MPI and Health Check can be completed only through the technician tablet workflow; a direct write from the admin screen is refused. | Must | `newin.mpi.complete` / `newin.hc.complete` | MS-R3 |
| FR-NEWIN-015 | Each inspection line item stores Ok, Attention Required or Not OK, plus an optional note. | Must | `newin.mpi.complete` | MS-R3 |
| FR-NEWIN-016 | The new-in worklist groups by location with days in stock, status, ETA and key number, and locations come from configured reference data. | Must | `newin.view` | MS-R3 |
| FR-NEWIN-017 | An inspection item declares its type (three-state, measurement with unit, boolean or free text); measurement items store a number and derive their indicator from a threshold. | Must | Engineering | MS-R3 |
| FR-NEWIN-018 | Tyre tread is captured per corner per third in millimetres, with an independent run-flat flag per corner and separate front and rear sizes. | Must | `newin.mpi.complete` | MS-R3 |
| FR-NEWIN-019 | Service history is an ordered list of mileage, date and a controlled provider type, with mileage non-decreasing. | Should | `newin.edit` | MS-R3 |
| FR-NEWIN-020 | Tasks carry a category from department-grouped reference data, up to four images and a description, and appear identically on tablet and admin. | Must | `newin.task.create` | MS-R3 |
| FR-NEWIN-021 | Docs Log holds the purchase document pack that arrived with the vehicle — V5/V5C, service records, MOT certificates, purchase invoice — categorised, with service history and V5 sorted first. | Must | `newin.documents` | MS-R3 |
| FR-NEWIN-022 | The purchase document pack becomes read-only once the vehicle is delivered and survives the sale. | Must | `newin.documents` | MS-R3 |
| FR-NEWIN-023 | A missing expected purchase document is recorded as an explicit gap rather than simply absent. | Should | `newin.documents` | MS-R3 |
| FR-NEWIN-024 | The service man records fault notes against the vehicle, attributed and timestamped; the workshop manager creates tasks separately, and a task may reference the note that prompted it. Notes and tasks are never the same record. | Must | `newin.task.create` | MS-R3 |
| FR-NEWIN-025 | The task list is signed off by either a Service Manager or a Workshop Manager, subject to permissions, recording the individual who gave the final sign-off, before any part is ordered or movement authorised. | Must | `newin.task.signoff` | MS-R3 |
| FR-NEWIN-026 | Parts are ordered against signed-off tasks, and each part line carries its own state (to order, ordered, received, returned, consumed, not required, cancelled). | Must | `newin.parts.order` | MS-R3 |
| FR-NEWIN-026a | Parts cost is tracked against the vehicle and the task; returns and supplier credits are recorded on the same line; non-returnable or restocking charges remain as unrecovered cost against the vehicle. | Must | `newin.parts.order` | MS-R3 |
| FR-NEWIN-026b | Cancelling a task never deletes, zeroes or writes off its parts cost, and cancelled tasks with unrecovered cost appear in a wasted-spend report. | Must | Engineering | MS-R3 |
| FR-NEWIN-027 | The workshop logs parts arrival per task, and a task is workshop-ready only when every part it needs is received or it needs none. | Must | `newin.parts.receive` | MS-R3 |
| FR-NEWIN-028 | Logistics shows parts-arrived on the vehicle row and refuses a move to the workshop unless the vehicle is workshop-ready, naming the tasks still awaiting parts. | Must | `logistics.move` | MS-R3 |
| FR-NEWIN-029 | The gate may be overridden with a recorded reason, and overrides are visible in reporting. | Should | `newin.gate.override` | MS-R3 |
| FR-NEWIN-030 | A vehicle is ready for stock only when MPI, health check and every signed-off task are complete; readiness is derived, never set by hand. | Must | Engineering | MS-R3 |
| FR-NEWIN-030a | Moving a vehicle into In Stock / Available for Sale is refused unless readiness is true, except through an authorised override requiring an approving manager and a written reason. | Must | `newin.readiness.override` | MS-R3 |
| FR-NEWIN-030b | An overridden vehicle is visibly marked as live-before-ready in worklists and reports, and overrides are reported with who granted them and why. | Must | Engineering | MS-R3 |
| FR-NEWIN-031 | The on-site date is set automatically the first time the vehicle becomes ready for stock, is never hand-entered, and is immutable. | Must | Engineering | MS-R3 |
| FR-NEWIN-032 | Purchase date to on-site date is reported as total cycle time in days. | Must | `reports.view` | MS-R3 |
| FR-NEWIN-033 | Quick-create task templates instantiate pre-defined tasks, keeping job types reportable. | Should | `newin.task.create` | MS-R3 |

### 6.16 Logistics and vehicle movement (`FR-LOG`)

Logistics moves vehicles between the four sites (Beckton intake, Canning Town prep, Rainham sales,
Thames overflow storage) and records where every car is. **A working "Cargem Logistics" application
already exists** with live tracking, jobs, a driver app, a yard map and bodywork management — see
[legacy/EXISTING_LOGISTICS_APP.md](../legacy/EXISTING_LOGISTICS_APP.md). The new platform must reach
parity with it before extending it. Full specification is owned by
[modules/M-LOGISTICS.md](./modules/M-LOGISTICS.md).

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-LOG-001 | Sites are reference data with a purpose type (intake, workshop, sales, storage, MOT) and an optional geo boundary. | Must | `logistics.view` | MS-R6 |
| FR-LOG-002 | The worklist groups by current location and then by logistics status, with counts, and rows are actionable in place. | Must | `logistics.view` | MS-R6 |
| FR-LOG-003 | Logistics status (`Priority`, `Next`, `Handover`, `Delivery`, `Viewing`, `In Que`) is a separate field from vehicle lifecycle status and changing one never changes the other. | Must | `logistics.set_status` | MS-R6 |
| FR-LOG-004 | Current location is a fact set only by a recorded movement; Move To is an intention and never implies movement. | Must | `logistics.move` | MS-R6 |
| FR-LOG-005 | A manual location change records from, to, actor, timestamp and reason, appends history, and supports configured routes rather than hard-coded buttons. | Must | `logistics.move` | MS-R6 |
| FR-LOG-006 | MPI-done and health-check-done indicators are derived from the inspection records, not stored display flags. | Must | `logistics.view` | MS-R6 |
| FR-LOG-007 | A vehicle between sites is `IN_TRANSIT` with origin, intended destination, driver and departure time, and is visible in the worklist. | Must | `logistics.move` | MS-R6 |
| FR-LOG-008 | A vehicle in transit beyond a configured maximum is flagged as stalled and listed for a dispatcher. | Must | `logistics.view` | MS-R6 |
| FR-LOG-009 | A tracked movement is a job: one vehicle, one direction, an optional driver, a destination and any number of drop-offs. | Should | `logistics.job.create` | MS-R6 |
| FR-LOG-010 | Departure and arrival are recognised only after a configurable dwell period outside or inside a boundary, and only from fixes within a configured accuracy. | Should | `logistics.move` | MS-R6 |
| FR-LOG-011 | Automatic location changes record their source and evidence so a disputed update can be explained. | Must | Engineering | MS-R6 |
| FR-LOG-012 | Location is collected only while a job is active, from the driver's own start, leave and arrival events; no continuous position is retained beyond the active job. | Must | Engineering | MS-R6 |
| FR-LOG-012a | Each vehicle on a run resolves its location at the point it is unloaded, so a partly unloaded transporter leaves the remainder still aboard. | Must | `logistics.job.dispatch` | MS-R6 |
| FR-LOG-012b | A vehicle may be on at most one active job at a time, and a job may carry any number of drop-offs. | Must | `logistics.job.dispatch` | MS-R6 |
| FR-LOG-013 | MOT expiry renders with a configured warning threshold and distinguishes lapsed from soon-to-expire. | Should | `logistics.view` | MS-R6 |
| FR-LOG-014 | The logistics row shows the vehicle's open tasks so a car with known faults is not dispatched to sales unseen. | Should | `logistics.view` | MS-R6 |
| FR-LOG-015 | A vehicle can be moved for MOT and returned, recorded like any other movement, and a completed test can be appended from the flow. | Must | `logistics.move` | MS-R6 |
| FR-LOG-016 | A job moves one vehicle as a delivery or pickup, with an optional driver, a destination and any number of drop-offs. | Must | `logistics.job.create` | MS-R6 |
| FR-LOG-017 | A job's state is driven by explicit driver actions — start, leave yard, arrive — each timestamped, not by boundary geometry. | Must | `logistics.job.drive` | MS-R6 |
| FR-LOG-018 | A job compares actual driving time against an allowance derived from the map estimate plus configured percentage and fixed minutes; driver-logged stops are excluded and excess is recorded as overtime. | Must | Engineering | MS-R6 |
| FR-LOG-019 | Arriving vehicles enter a per-site appraisal queue with wait time, bay and driver; the outcome is accepted, with issues or rejected, with damages marked individually. | Must | `logistics.appraise` | MS-R6 |
| FR-LOG-020 | A yard plan records row and section per vehicle, searchable by registration, showing arrival photo and origin. | Should | `logistics.view` | MS-R6 |
| FR-LOG-021 | Bodywork jobs are held per external provider with price and status, require price approval before work starts, and keep a per-vehicle history. | Should | `logistics.bodywork` | MS-R6 |
| FR-LOG-022 | Driver shifts are planned weekly with hours totalled, copyable from the previous week and printable. | Should | `logistics.rota` | MS-R6 |
| FR-LOG-023 | App-access roles are assigned per user with a first-sign-in code, and an admin may preview the application as another role. | Should | `users.manage` | MS-R6 |
| FR-LOG-024 | Every location reading shows its age and, when stale, the likely cause; stale data never triggers an automatic change. | Must | Engineering | MS-R6 |
| FR-LOG-025 | A job records odometer and a damage check at start, and an arrival photo at completion. | Should | `logistics.job.drive` | MS-R6 |
| FR-LOG-026 | Media older than a configured age is deleted on a schedule; job, time and report data is never deleted by that job. | Should | `settings.manage` | MS-R6 |

### 6.17 Booking, Diary and Part Exchange (`FR-BOOK`)

Booking and Diary are **one feature, two views**: a booking is the record, the diary is a filtered list of
the same records. A booking takes a payment and holds the vehicle. Part exchange is a valuation attached to
a booking that may become stock. Full specification is owned by
[modules/M-BOOKING.md](./modules/M-BOOKING.md).

| ID | Requirement | Priority | Actors / permission | MS |
|---|---|---|---|---|
| FR-BOOK-001 | Creating a booking takes the configured payment and reserves the vehicle for the configured hold period in one transaction; if the payment fails, no reservation is created. | Must | `booking.take_payment` | MS-R3 |
| FR-BOOK-002 | The booking holds the vehicle through the existing reservation mechanism, reusing `RESERVED`, its expiry job and its release path. | Must | Engineering | MS-R3 |
| FR-BOOK-003 | A booking records category, date, time, advert source, status, creator and assignee. | Must | `booking.create` | MS-R3 |
| FR-BOOK-004 | Booking Confirmed and Customer On Site are separate attributed flags. | Must | `booking.confirm` | MS-R3 |
| FR-BOOK-005 | Each SMS template records whether and when it was sent for the booking. | Should | `booking.edit` | MS-R3 |
| FR-BOOK-006 | Sale Conversion is recorded on the booking, so the enquiry-to-sale funnel is measurable. | Should | `booking.edit` | MS-R3 |
| FR-BOOK-007 | Categories and advert sources are reference data, grouped and editable. | Must | `settings.manage` | MS-R3 |
| FR-BOOK-008 | The diary is one list filtered by configurable presets covering date range and category together, grouped by category with counts. | Must | `diary.view_all` | MS-R3 |
| FR-BOOK-009 | An off-site appointment location is rendered distinctly, and customer-on-site is shown prominently. | Should | `diary.view_all` | MS-R3 |
| FR-BOOK-010 | A user can filter the diary to their own appointments. | Should | `diary.view_own` | MS-R3 |
| FR-BOOK-011 | A part-exchange starts from a VRM lookup, reviews the fetched vehicle, and captures a condition form. | Must | `booking.px.create` | MS-R3 |
| FR-BOOK-012 | A PX holds a provisional value (STC) and a final value after physical inspection; both are kept and neither overwrites the other. | Must | `booking.px.value` | MS-R3 |
| FR-BOOK-013 | AutoTrader and WBAC figures are recorded as reference points and never used as the price paid. | Should | `booking.px.value` | MS-R3 |
| FR-BOOK-014 | The final PX value flows into the deal as a single deduction line, not free text. | Must | Engineering | MS-R3 |
| FR-BOOK-015 | An accepted PX becomes a vehicle record with a cost row at the agreed value, so its margin is measurable. | Must | `booking.px.approve` | MS-R3 |
| FR-BOOK-016 | A PX attached but not accepted creates no vehicle record and no cost. | Must | Engineering | MS-R3 |
| FR-BOOK-017 | Two simultaneous bookings for one vehicle yield one success and one conflict naming the existing booking. | Must | Engineering | MS-R3 |
| FR-BOOK-018 | MOT mileage-anomaly and odometer-change flags are surfaced prominently on a PX, and HPI and test-driven status are recorded before a final value is agreed. | Must | `booking.px.value` | MS-R3 |
| FR-BOOK-019 | A booking has one of two kinds: a **viewing** appointment that holds no vehicle, and a **reservation** booking that takes a deposit and holds the vehicle. Only the reservation kind is subject to one active hold per car. | Must | `booking.create` | MS-R3 |
| FR-BOOK-020 | Categories are grouped by the five business purposes — enquiry, appointment, recall, workshop, outcome — and the picker renders those group separators, with the order held as reference data. | Must | `settings.manage` | MS-R3 |
| FR-BOOK-021 | A diary entry is `Open` or `Closed`; a closed entry remains visible, greyed, and is never removed. | Must | `booking.edit` | MS-R3 |
| FR-BOOK-022 | The vehicle's stock status is shown as a pill on the diary row, so a representative sees `Sold`, `Reserved`, `Deposit` or `In Stock` without opening the record. | Should | `diary.view_all` | MS-R3 |
| FR-BOOK-023 | Customer arrival is expressed as the entry's **location** becoming the site, not as a separate on-site flag, so there is one representation of the fact. | Must | `booking.edit` | MS-R3 |
| FR-BOOK-024 | A diary entry may be **car-side**: a workshop, warranty, MOT or recall entry carries a vehicle and no customer, and is valid. | Must | `booking.create` | MS-R3 |
| FR-BOOK-025 | Appointment time is optional; a date-only entry is valid and sorts to the start of its day. | Must | Engineering | MS-R3 |
| FR-BOOK-026 | The diary can be filtered by a named user, independently of the category preset and date window; the filter defaults to the viewer's own diary where permitted. | Must | `diary.view_own` | MS-R3 |
| FR-BOOK-027 | A category preset narrows the set and the category grouping is still applied within it — a two-level grouping in one query. | Must | Engineering | MS-R3 |
| FR-BOOK-028 | Part-exchange queries are listed independently of the booking that created them, grouped by month with a count, newest first. | Must | `booking.px.create` | MS-R3 |
| FR-BOOK-029 | A PX query **survives its booking**: cancelling or completing the appointment never deletes the PX record. | Must | Engineering | MS-R3 |
| FR-BOOK-030 | The PX list shows the traded-in vehicle's outcome, derived from the vehicle record rather than stored a second time. | Must | Engineering | MS-R3 |
| FR-BOOK-031 | The PX Query List is filterable by month, outcome and VRM, and is paged. | Should | `booking.px.create` | MS-R3 |
| FR-BOOK-032 | A diary row that needs attention is signalled with an icon and text as well as colour, never by colour alone. | Must | Engineering | MS-R3 |
| FR-BOOK-033 | Pressing **+** after entering a PX VRM fetches the vehicle by API when unknown, and opens the evaluation page directly. | Must | `booking.px.create` | MS-R3 |
| FR-BOOK-034 | The evaluation page captures condition grade, warning lights, service history, logbook, spare key, finance status, mileage, STC, AutoTrader and WBAC values, notes, HPI and test-driven. | Must | `booking.px.value` | MS-R3 |
| FR-BOOK-035 | MOT history is fetched and listed with per-record mileage, dates, result, advisory and failure text, with record count and the anomaly flags at the top. | Must | `booking.px.value` | MS-R3 |
| FR-BOOK-036 | The full DVLA-style specification is shown on the evaluation page. | Should | `booking.px.value` | MS-R3 |
| FR-BOOK-037 | Every field change on a PX record is written to the field-level change log and displayed as a read-only Modification Log, newest first. | Must | Engineering | MS-R3 |
| FR-BOOK-038 | A booking may carry **several** PXs, listed on the booking; and a PX may exist with no booking at all. | Must | `booking.px.create` | MS-R3 |
| FR-BOOK-039 | Every booking note is attributed to its author with a timestamp and shown chronologically. | Must | `booking.edit` | MS-R3 |
| FR-BOOK-040 | Booking Confirmed and Customer On Site each record the flag, the actor and the timestamp. | Must | `booking.confirm` | MS-R3 |
| FR-CRM-025 | A vehicle carries an **ordered, dated queue** of reservations; position 1 holds the car and the rest wait without blocking. | Must | `booking.create` | MS-R3 |
| FR-CRM-026 | Releasing the holder advances the queue in one transaction: release, promote, recompact positions, set the vehicle holder, audit. | Must | Engineering | MS-R3 |
| FR-CRM-027 | A released reservation initiates a refund of its £99 through the payment provider (Stripe). | Must | `finance.deposit.refund` | MS-R3 |
| FR-CRM-028 | Every remaining customer in the queue is notified that a salesperson will contact them soon. | Must | Engineering | MS-R3 |
| FR-CRM-029 | The sales manager is shown the full queue for a released vehicle with contact details and order. | Must | `crm.view_lead_all` | MS-R3 |
| FR-CRM-030 | A salesperson may move an appointment **date** without changing queue position; **queue order is changed only by a manager** (`FR-CRM-047`), superseding an earlier rule that made order immutable. | Must | `booking.edit` | MS-R3 |
| FR-CRM-031 | A lead or booking carries a temperature of `COLD`, `WARM` or `HOT`, worked out from the lead's activity or set by a person, and never derived from the AI score (`MD-18`). | Must | `crm.lead.assign` | MS-R3 |
| FR-CRM-032 | Temperature is shown as text with colour, and a change from hot to cold requires a reason. | Must | `crm.lead.assign` | MS-R3 |
| FR-CRM-033 | Promotion to queue position 1 grants a **fresh 2-day decision window** counted from the offer notification; the original queue timestamp is preserved unchanged. | Must | Engineering | MS-R3 |
| FR-CRM-034 | An offer with no response by its deadline **expires** and the next eligible customer is promoted. | Must | Engineering | MS-R3 |
| FR-CRM-035 | A sales manager may **extend a decision deadline**, with a reason recorded. | Must | `sales.reorder_queue` | MS-R3 |
| FR-CRM-036 | A declined-after-viewing customer receives a **full £99 refund**, subject to the agreed booking terms, with no administrative deduction unless a separate policy permits it. | Must | `finance.deposit.refund` | MS-R3 |
| FR-CRM-037 | A refund is **idempotent**, and the payment is marked refunded only after the provider confirms. | Must | Engineering | MS-R3 |
| FR-CRM-038 | A declined customer may **rejoin only at the back**, with a new booking, a new £99 payment and a new timestamp; prior priority is never restored. | Must | `booking.create` | MS-R3 |
| FR-CRM-039 | A refunded booking **remains in history** and is never deleted. | Must | Engineering | MS-R3 |
| FR-CRM-040 | **Stripe is used for online £99 refunds only**; a non-Stripe payment is never refunded through Stripe and is refunded out-of-band with staff authorisation. | Must | `finance.deposit.refund` | MS-R3 |
| FR-CRM-041 | Notifications use **SMS for urgent updates and time-sensitive offers**, and **email for confirmations, payment and refund detail**. | Must | Engineering | MS-R3 |
| FR-CRM-042 | Notifications respect contact preference and communication permissions, and every attempt records delivery status and failure. | Must | Engineering | MS-R3 |
| FR-CRM-043 | The **responsible salesperson** is alerted internally in addition to any customer notification. | Must | Engineering | MS-R3 |
| FR-CRM-044 | FIFO ordering uses the **original successful booking timestamp**, never a later edit. | Must | Engineering | MS-R3 |
| FR-CRM-045 | If every eligible customer declines or their offers expire, the vehicle **returns to In Stock**. | Must | Engineering | MS-R3 |
| FR-CRM-046 | When a vehicle is sold, each outstanding booking and payment is **reviewed individually**; no automatic refund is issued without checking its terms and payment status. | Must | `finance.deposit.refund` | MS-R3 |
| FR-CRM-047 | A **sales manager may manually reorder the reservation queue**; the actor, previous order, new order, timestamp and reason are recorded, and the change is visible to affected customers. | Must | `sales.reorder_queue` | MS-R3 |
| FR-CRM-048 | Representatives may move appointment dates but may not reorder the queue. | Must | `booking.edit` | MS-R3 |
| FR-CRM-049 | A customer who proceeds is moved into the **sales negotiation and deal process**. | Must | Engineering | MS-R3 |
| FR-CRM-050 | Hot leads are **highlighted to sales managers** without altering queue priority. | Must | `crm.view_lead_all` | MS-R3 |
| FR-CRM-051 | Full booking, payment, refund, notification and status-change history is preserved for audit. | Must | Engineering | MS-R3 |
| FR-CRM-052 | Every provider field confirmed available is captured, **including the customer's message body** where the API supplies it. The body's availability state (`FULL`, `TRUNCATED`, `REFERENCE_ONLY`, `UNAVAILABLE`) is stored and shown, and a missing field is recorded as absent, never guessed. | Must | `integrations.manage` | MS-R6 |
| FR-CRM-053 | Provider buying signals and intent scores are stored **as provider data**, with retrieval time and the lead they belong to, and are labelled distinctly from CARGEM's own advisory score. They are never merged, averaged or used to set temperature. | Must | `crm.view_lead` | MS-R6 |
| FR-CRM-054 | An open lead with no recorded interaction for a **configured** interval raises a follow-up nudge to its owner; the interval is 48 clock hours (`ADR-150`) and is a setting, the nudge is satisfied only by a recorded interaction, and repeat/escalation behaviour is configured. | Must | `crm.manage_activity` | MS-R4 |
| FR-CRM-055 | A lost lead is **never deleted**, and retains the lost reason, date, vehicles enquired about and the customer's recorded vehicle preferences (make, model, body, fuel, transmission, year range, mileage range, budget, free text) for a **configurable matching window** seeded at 30 days. | Must | `crm.move_lead` | MS-R4 |
| FR-CRM-056 | When a vehicle becomes available for sale, retained lost-lead preferences are matched against it; a match notifies the **responsible salesperson** and **never contacts the customer**. Matching is idempotent per lead and vehicle, scored against configurable weights, and a suppressed match can only be overridden by an authorised, audited action. | Must | `crm.view_lead_all` | MS-R4 |
| FR-CRM-057 | A customer may hold **multiple phone numbers and email addresses**; matching uses normalised phone, email, external identifier then name and postcode, never name alone; an ambiguous match is routed to a controlled review queue and a merge is an audited human action that preserves both histories. | Must | `crm.customer.manage` | MS-R4 |
| FR-CRM-058 | Given a calling number, the system shows the matching customer, their existing owner and recent interactions, and offers search, create or attach. An **unknown number creates no customer automatically**, and a claimed call records who claimed it. | Must | `crm.view_lead` | MS-R4 |
| FR-CRM-059 | A call is logged with direction, time, duration, calling and receiving numbers and agent; where the telephony provider supplies a recording, the platform stores the **reference and metadata only**, access is capability-gated and **every open is audited**, and no recording content or URL appears in logs or notifications. | Must | `audit.view` | MS-R4 |
| FR-CRM-060 | Advert performance metrics supplied by a provider are stored **per vehicle and per period** with their retrieval timestamp; a metric that is unavailable is shown as unavailable, never as zero. Advert performance is a separate read from lead ingestion. | Should | `reports.view` | MS-R6 |
| FR-CRM-061 | A **Receptionist** may search customers, register a walk-in, view the viewing calendar and the assigned salesperson, and read the vehicle's status — without access to cost, margin, commission, invoice or unrestricted lead data. | Must | `crm.reception` (proposed) | MS-R4 |
| FR-CRM-062 | A walk-in customer is created with `source = WALK_IN`; an existing customer keeps their **original source** and receives a visit activity instead. | Must | `crm.reception` (proposed) | MS-R4 |
| FR-CRM-063 | When a customer's name cannot be split reliably, the **complete original name** is preserved in `full_name`; structured components are stored only when reliable, and the original is never discarded or corrupted. | Must | `crm.customer.manage` (gap) | MS-R4 |
| FR-CRM-064 | **Superseded by `MD-02`.** A Sales Controller sees performance, leads and customers across the whole dealership. | Must | `reporting.performance.view_all` (proposed) | MS-R4 |
| FR-CRM-065 | A vehicle may carry **any number of leads and viewings**. A second viewing must respect a **configurable minimum interval**, counted in hours and 48 by default (`MD-20`), with a **warning, not a refusal** (`ADR-150`), and the existing appointment is never silently moved. | Must | `crm.manage_activity` | MS-R3 |
| FR-CRM-066 | A lead converts to a deal at **exactly one approved commercial trigger**; conversion creates one deal, links it to the lead, and never deletes or replaces the lead or its history. | Must | `sales.move_deal` | MS-R3 |
| FR-CRM-067 | Vehicle-level reporting shows, per vehicle and period: leads, unique customers, sources, assigned salespeople, viewings, reservations, deposits, won and lost outcomes, and identifies vehicles generating more than one lead. | Must | `reports.view` | MS-R4 |
| FR-CRM-068 | The salesperson dashboard and the manager performance matrix use **one documented counting definition per metric**, labelled on screen; a stage count is never mixed between "currently in" and "ever reached". | Must | `reports.view` | MS-R4 |
| FR-CRM-069 | A vehicle with an active reservation or deposit shows a **status marker** on every lead and list row for that vehicle, distinguishing viewing from reserved, deposit and sold. | Must | `crm.view_lead` | MS-R4 |
| FR-CRM-070 | A lead shows a **concise interaction summary** — request, vehicle, communications, completed actions, outstanding actions and next action — while the full conversation history remains available and unmodified. | Should | `crm.view_lead` | MS-R4 |
| FR-CRM-071 | Customer profiles are **shared across the sites of one dealership** and **isolated across dealerships**: a customer created in one site is visible from another site of the same dealership, never from another dealership. | Must | `customers.view` | MS-R4 |
| FR-CRM-072 | **Lead ownership is independent of customer visibility.** A salesperson may read a colleague's customer but may not take, modify or reassign their lead; a Sales Manager or Controller may reassign, and every assignment records previous owner, new owner, actor, timestamp and reason. | Must | `crm.assign_lead` | MS-R4 |
| FR-CRM-073 | A **Receptionist** may schedule and reschedule a viewing appointment; every change is attributable and audited. The role has no lead creation, assignment, deal, invoice, payment or deletion capability. | Must | `crm.book_appointment` (proposed) | MS-R3 |
| FR-CRM-074 | An administrator controls **`lead_assignment_mode`** (`MANUAL` default, `AUTO`). Manual assignment is available in both modes; automatic routing runs only against an approved algorithm, never crosses a dealership, and never assigns to an inactive or ineligible user. | Must | `settings.manage` | MS-R4 |
| FR-CRM-075 | **Sales performance and analytics** (client, 2026-12-16): System Admin, Sales Manager and Sales Controller see, for the dealership, active leads per salesperson, leads by current stage, one salesperson's pipeline, the slowest-moving leads of the last 24 hours, sold versus lost in a period, and a monthly per-salesperson table (assigned, won, lost, work in progress) with team and salesperson filters, drill-down to the leads behind every number and printing per section. Counting definitions in `ADR-108`. | Must | `crm.assign_lead` + `reports.view` | M2 |
| FR-PAY-014 | The £99 and the additional £401 are **separate payment transactions**, each with its own method and provider reference; they are never merged. | Must | `payment.record` | MS-R3 |
| FR-PAY-015 | The combined £500 is **derived** for display from the transactions and never stored as a single amount. | Must | Engineering | MS-R3 |
| FR-PAY-016 | The £401 is **non-refundable** and the £99 follows its own terms; refundability is tracked per transaction. | Must | `finance.deposit.refund` | MS-R3 |
| FR-PAY-017 | Reaching the deposit stage generates and emails the **order form** and moves the vehicle to `DEPOSIT` per `BD-011`. | Must | `documents.generate` | MS-R3 |
| FR-PAY-018 | Full vehicle payment moves the vehicle to `SOLD` and links the sale to the reservation and deposit history. | Must | `inventory.sell` | MS-R3 |
| FR-PAY-019 | A second £401 on the same reservation is refused. | Must | Engineering | MS-R3 |
| FR-PAY-020 | Reservation and deposit history is retained through sale and through cancellation. | Must | Engineering | MS-R3 |
| FR-DOC-001 | Every issued document is produced from a template held in Document Settings, never from code or a hard-coded layout. | Must | `documents.manage_templates` | MS-R3 |
| FR-DOC-002 | A template declares category, trigger conditions, must-send, signature-required, return-required, informational/mandatory, and effective date. | Must | `documents.manage_templates` | MS-R3 |
| FR-DOC-003 | A generated document pins the template version; editing a template never alters an issued document. | Must | Engineering | MS-R3 |
| FR-DOC-004 | Generation, send, delivery, acknowledgement and return are each recorded with timestamps. | Must | Engineering | MS-R3 |
| FR-DOC-005 | A document is never marked signed without evidence — a stored return or a provider acknowledgement. | Must | `documents.acknowledge` | MS-R3 |
| FR-DOC-006 | Every distance sale automatically includes the configured cancellation document; an on-site sale does not unless another rule applies. | Must | Engineering | MS-R3 |
| FR-DOC-007 | There is one distance-sale document and **one invoice layout**; no separate layout exists per document combination. | Must | Engineering | MS-R3 |
| FR-DOC-008 | A mandatory document not yet generated blocks the transition that requires it; an optional one does not. | Must | Engineering | MS-R3 |
| FR-DOC-009 | A failed document send remains visible and retryable, never silently dropped. | Must | Engineering | MS-R3 |
| FR-DOC-010 | The Initial Document Disclosure (IDD) is a versioned template held on the CARGEM server and is delivered only as a customer link, never as an email attachment (M-CUSTOMER-DOCUMENTS `IDD-R-1..3`). | Must | `documents.generate` | MS-R3 |
| FR-DOC-011 | A customer link is unguessable (256-bit), stored only as a hash, expiring, revocable and scoped to one issued document or one upload request; it is delivered by email from the salesperson's address, or copied / opened in WhatsApp by the salesperson; the customer page needs no login and can be printed or saved as PDF (`ADR-120`). | Must | `documents.generate` | MS-R3 |
| FR-DOC-012 | IDD acknowledgement requires an explicit, unticked-by-default consent to a credit check and records the template version, document hash, consent wording, IP address, user agent and UTC timestamp in an append-only record with an audit event; the IDD is never presented as finance approval (`ADR-122`). | Must | Engineering | MS-R3 |
| FR-DOC-013 | A finance application cannot leave `NOT_STARTED` for a customer without a valid acknowledged IDD; the API refuses with `IDD_NOT_ACKNOWLEDGED` (`ADR-122`). | Must | `crm.move_lead` | MS-R3 |
| FR-DOC-014 | The salesperson sees the IDD status on the lead and the customer profile, the acknowledgement adds a lead timeline entry, and the record stays on the customer profile after the lead closes. | Must | `customers.view` | MS-R3 |
| FR-DOC-015 | Templates are of kind document or message, with a fixed body, typed system and staff fields, a logic-less renderer that escapes every value, validation on save and on send, and an issued-document status lifecycle (`PENDING`, `SENT`, `VIEWED`, `ACKNOWLEDGED`, `SIGNED`, `EXPIRED`, `CANCELLED`); every send stores its frozen text and hash (`ADR-121`). | Must | `documents.manage_templates` | MS-R3 |
| FR-DOC-016 | A signature-required document can be signed online by the customer with explicit consent, recording the signature evidence and storing the signed copy against the customer; the salesperson sees it as signed (`ADR-123`). | Must | Engineering | MS-R3 |
| FR-DOC-017 | Staff can request documents (driving licence, proof of address, other) from a customer; the customer uploads through a secure link, against a requested type, JPEG, PNG or PDF only, checked by magic bytes, at most 20 MB, with images re-encoded to strip metadata (`ADR-124`). | Must | `documents.generate` | MS-R3 |
| FR-DOC-018 | Staff review uploaded documents and accept or reject them with a reason; a rejection requests a replacement; every item tracks `REQUESTED`, `UPLOADED`, `UNDER_REVIEW`, `ACCEPTED`, `REJECTED`, `CANCELLED`; uploads, reviews, acceptances and rejections are audited. | Must | Engineering | MS-R3 |
| FR-DOC-019 | The customer profile lists every issued document, acknowledgement, signature, finance application, request and upload for that customer; uploaded identity documents are visible only to authorised staff and every view or download is audited. | Must | `customers.view` | MS-R3 |
| FR-SET-001 | There is one VAT rate and one dealer margin rate per tenant, not per site or legal entity. | Must | `settings.manage` | MS-R2 |
| FR-SET-002 | Both rates are read only through the central settings service; no module holds a copy and no literal appears in code. | Must | Engineering | MS-R2 |
| FR-SET-003 | A rate change applies to **future** calculations only; completed transactions keep the rate and result they were computed with. | Must | Engineering | MS-R2 |
| FR-SET-004 | Every rate change is audited with actor, old value, new value, timestamp and reason. | Must | `settings.manage` | MS-R2 |
| FR-SET-005 | A required setting that is unset fails loudly rather than defaulting silently. | Must | Engineering | MS-R2 |
| FR-SET-006 | The dealer margin rate is stored and displayed but consumes nothing until `BD-012` defines its base and formula. | Must | Engineering | MS-R2 |
| FR-ACT-001 | A CRM activity records type, subject, due date and time, responsible user and its lead or deal association. | Must | `crm.manage_activity` | MS-R3 |
| FR-ACT-002 | Each activity carries a reminder lead time, and the reminder fires **in-app** at the calculated moment. | Must | `crm.activity.reminder.configure` | MS-R3 |
| FR-ACT-003 | No external calendar account is required for reminders to work. | Must | Engineering | MS-R3 |
| FR-ACT-004 | An activity past its time without completion is shown as overdue. | Must | Engineering | MS-R3 |
| FR-ACT-005 | Completed and cancelled activities remain in history, attributed and timestamped. | Must | Engineering | MS-R3 |
| FR-PIPE-001 | Leads and deals each have configurable ordered pipeline stages and independent boards. | Must | `crm.move_lead`, `sales.move_deal` | MS-R3 |
| FR-PIPE-002 | A stage change is persisted through the API, written to the database and audited with actor and timestamp. | Must | Engineering | MS-R3 |
| FR-PIPE-003 | A destination stage is validated and capability-checked; an invalid or unauthorised move is refused. | Must | Engineering | MS-R3 |
| FR-PIPE-004 | A failed stage change restores the previous position and leaves no partial state or phantom audit entry. | Must | Engineering | MS-R3 |
| FR-PIPE-005 | Dragging a lead never creates a deal and never deletes the lead. | Must | Engineering | MS-R3 |
| FR-PIPE-006 | Full stage-change history is retained and viewable per item. | Must | Engineering | MS-R3 |
| FR-PIPE-007 | Temperature is separate from stage; moving a card never changes temperature. | Must | Engineering | MS-R3 |
| FR-PIPE-008 | Every transition has a keyboard-accessible control; dragging is never the only way to change a stage. | Must | Engineering | MS-R3 |
| FR-CFG-001 | CRM configuration is a sales-manager capability; pre-set items may be renamed, reordered and deactivated but **never deleted**. | Must | `crm.configure` | MS-R3 |
| FR-CFG-002 | Deactivating an item removes it from pickers while keeping it attached to existing records and visible in reports. | Must | Engineering | MS-R3 |
| FR-CFG-003 | A custom field records name, group, description, type, edit rights, places shown, required and important flags, and applies to leads, deals or both. | Must | `crm.configure` | MS-R3 |
| FR-CFG-004 | A custom field's **type cannot change** once data exists; a new field is created instead. | Must | Engineering | MS-R3 |
| FR-CFG-005 | `required` blocks the save; `important` highlights without blocking. | Must | Engineering | MS-R3 |
| FR-CFG-006 | A pipeline stage carries a **probability** and **rotting days**; weighted value is derived, never typed. | Must | `crm.configure` | MS-R3 |
| FR-CFG-007 | A stage with open deals **cannot be deactivated** until they are moved; the refusal names the records. | Must | Engineering | MS-R3 |
| FR-CFG-008 | Reordering stages **warns** that historical reporting may change, and the order in force at each change is preserved. | Must | Engineering | MS-R3 |
| FR-CFG-009 | Marking a deal lost **requires a reason** from the configured list; a free-text comment is optional and additional. | Must | `sales.move_deal` | MS-R3 |
| FR-CFG-010 | Free-form lost reasons may be allowed or disallowed by configuration. | Must | `crm.configure` | MS-R3 |
| FR-CFG-011 | Activity types, lost reasons, labels and stages are seeded pre-set, extendable and never deletable. | Must | `crm.configure` | MS-R3 |
| FR-CFG-012 | A label has a **palette-constrained** colour and is neither a stage nor a temperature. | Must | `crm.configure` | MS-R3 |
| FR-CFG-013 | A saved filter supports `ALL`/`ANY` groups, a name, private or shared visibility, and may save its columns. | Must | `crm.move_lead` | MS-R3 |
| FR-CFG-014 | Filters execute server-side over a field whitelist with bound parameters; never string-concatenated SQL. | Must | Engineering | MS-R3 |
| FR-CFG-015 | A record's history is **one timeline** filterable by type, built from `change_log` and activity records with no second store. | Must | Engineering | MS-R3 |
| FR-CFG-016 | A grouped change of several fields is shown as one expandable entry with a count. | Should | Engineering | MS-R3 |
| FR-CFG-017 | Email may be **composed and logged** in-app against a lead or deal, with templates; mailbox connection and telephony are out of scope. | Should | `crm.manage_activity` | MS-R3 |

## 6d. Integration, lead lifecycle and deal association (2026-12-07)

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-INT-001 | Every external lead source is an adapter behind one gateway; CRM imports no provider SDK and parses no provider payload. | Must | `integrations.manage` | MS-R6 |
| FR-INT-002 | Adapters may exchange JSON, XML, CSV or another agreed format; the format is the adapter's concern. | Must | Engineering | MS-R6 |
| FR-INT-003 | One adapter failing never blocks another; each has independent status, retry and disable. | Must | Engineering | MS-R6 |
| FR-INT-004 | Provider capability is established before its adapter is built; no provider is assumed to behave like another. | Must | `integrations.manage` | MS-R6 |
| FR-INT-005 | The connector dashboard shows type, status, active flag, last attempted and last successful sync, counters, awaiting-review count and last error. | Must | `integrations.manage` | MS-R6 |
| FR-INT-006 | Counters distinguish duplicates from failures, and `last_attempted_at` is separate from `last_successful_at`. | Must | Engineering | MS-R6 |
| FR-INT-007 | Connector credentials are referenced from a secret store, never returned in a response, and shown only as presence. | Must | `integrations.manage` | MS-R6 |
| FR-INT-008 | Only fields relevant to the selected provider are shown, and Test connection performs a real call reporting the real result. | Must | `integrations.manage` | MS-R6 |
| FR-INT-009 | Credential rotation and connector configuration changes are audited; no credential appears in any log or audit payload. | Must | Engineering | MS-R6 |
| FR-INT-010 | The central sales mailbox is ingested; the provider and authentication are established before the adapter is built. | Must | `integrations.manage` | MS-R6 |
| FR-INT-011 | An inbound email is never discarded for lacking information; incomplete emails enter a review queue and the original message is preserved. | Must | Engineering | MS-R6 |
| FR-INT-012 | A non-sales email is recognised and excluded from the lead flow without being deleted. | Must | Engineering | MS-R6 |
| FR-INT-013 | Email extraction is best-effort with confidence: found fields are populated and the rest flagged, never all-or-nothing. | Must | Engineering | MS-R6 |
| FR-INT-014 | Email processing is idempotent on the mailbox message identifier; a re-poll creates no second lead. | Must | Engineering | MS-R6 |
| FR-INT-015 | One ingestion service handles API, email and web form; no source has its own path into CRM. | Must | Engineering | MS-R6 |
| FR-INT-016 | Ingestion is idempotent on tenant, source and external reference; a duplicate import and a legitimate repeat enquiry are distinguished. | Must | Engineering | MS-R6 |
| FR-INT-017 | The raw payload is stored before parsing so a mapping fix can be replayed without re-asking the provider. | Must | Engineering | MS-R6 |
| FR-INT-018 | The original acquisition source survives every later contact and is never overwritten by a phone call or message. | Must | Engineering | MS-R6 |
| FR-INT-019 | A failed ingestion item is queued with its payload, retryable and visible; no enquiry is lost to a failure. | Must | Engineering | MS-R6 |
| FR-INT-020 | Every received item occupies one of RECEIVED, IMPORTED, DUPLICATE, NEEDS_REVIEW, FAILED or IGNORED; nothing is silently dropped. | Must | Engineering | MS-R6 |
| FR-LEAD-001 | A lead is associated with zero, one or many vehicles through a join, never a single column. | Must | `crm.move_lead` | MS-R3 |
| FR-LEAD-002 | A lead with no identifiable vehicle is retained and flagged, never discarded. | Must | Engineering | MS-R3 |
| FR-LEAD-003 | A vehicle is matched by stock ID, then registration, then make/model with further validation; an uncertain match is flagged, never guessed. | Must | Engineering | MS-R3 |
| FR-LEAD-004 | Several vehicles in one enquiry produce one lead with several associations, not several leads. | Must | Engineering | MS-R3 |
| FR-LEAD-005 | A vehicle may appear in many historical leads, and that history survives the vehicle being sold. | Must | Engineering | MS-R3 |
| FR-LEAD-006 | CRM never creates or edits a vehicle record; Inventory remains the sole authority. | Must | Engineering | MS-R3 |
| FR-LEAD-007 | Customer matching uses normalised email and phone, then customer ID; a match reuses the customer and creates a new lead. | Must | Engineering | MS-R3 |
| FR-LEAD-008 | An ambiguous customer match routes the lead to a review queue with a recorded decision; people are never auto-merged. | Must | `crm.customer.manage` | MS-R3 |
| FR-LEAD-009 | Missing customer fields are filled from a later lead only where empty, never overwriting a human-entered value. | Must | Engineering | MS-R3 |
| FR-ASGN-001 | A lead has an assigned manager, controller, team and salesperson, expressed through existing user, role and team structures rather than a hard-coded ladder. | Must | `crm.assign_lead` | MS-R3 |
| FR-ASGN-002 | Bulk assignment is one operation with per-item results naming exactly which leads succeeded and which failed. | Must | `crm.assign_lead` | MS-R3 |
| FR-ASGN-003 | Every assignment and reassignment appends history with previous owner, new owner, actor, timestamp, type and optional reason; earlier history is never deleted. | Must | Engineering | MS-R3 |
| FR-ASGN-004 | A salesperson sees only assigned leads; a Sales Manager and Sales Controller see the whole dealership's (`MD-02`). | Must | Engineering | MS-R3 |
| FR-ASGN-005 | Bulk assignment is recoverable: prior state is recorded so a mistaken bulk action can be reversed deliberately. | Must | Engineering | MS-R3 |
| FR-STAGE-001 | Deleting a stage requires its leads to be migrated to a destination, with a count, a confirmation and a recorded stage history. | Must | `crm.configure` | MS-R3 |
| FR-STAGE-002 | A failed migration retains the original stage and every lead on it; a stage deletion never cascade-deletes leads. | Must | Engineering | MS-R3 |
| FR-STAGE-003 | A deleted stage is retired rather than erased, so historical reporting still resolves it. | Must | Engineering | MS-R3 |
| FR-STAGE-004 | A salesperson may add a stage between existing ones and may not delete or globally modify a manager-controlled stage. | Must | `crm.move_lead` | MS-R3 |
| FR-CONV-001 | A lead converts to a deal preserving customer, vehicle, activity and communication history; the lead remains accessible afterwards. | Must | `sales.move_deal` | MS-R3 |
| FR-CONV-002 | The salesperson explicitly selects the vehicles for the deal; vehicles are never all transferred automatically. | Must | Engineering | MS-R3 |
| FR-CONV-003 | Vehicle selection draws from Inventory showing price, status and location, and offers only vehicles eligible for sale. | Must | Engineering | MS-R3 |
| FR-CONV-004 | A sold, reserved or unavailable vehicle cannot enter a deal without a recorded authorised exception. | Must | `sales.move_deal` | MS-R3 |
| FR-CONV-005 | Conversion validates relationships server-side; a crafted request cannot convert into an ineligible vehicle. | Must | Engineering | MS-R3 |
| FR-CONV-006 | A vehicle not selected for the deal remains in the lead's enquiry history and is not detached. | Must | Engineering | MS-R3 |
| FR-CONV-007 | Converting the same lead twice is refused or explicitly linked to the existing deal. | Must | Engineering | MS-R3 |
| FR-DEAL-001 | A deal's vehicles are join rows, each carrying its own price and landed-cost snapshot. | Must | Engineering | MS-R3 |
| FR-DEAL-002 | A vehicle may appear in at most one live deal; the unique guard moves to the vehicle join. | Must | Engineering | MS-R3 |
| FR-DEAL-003 | The deal header carries customer, totals and stage, and holds no vehicle_id. | Must | Engineering | MS-R3 |
| FR-DEAL-004 | Deal totals are derived from vehicle lines plus charges and deductions, never typed. | Must | Engineering | MS-R3 |
| FR-NAV-001 | CRM links into the existing customer and inventory pages and does not reimplement them. | Must | Engineering | MS-R3 |
| FR-NAV-002 | A vehicle shows the leads that enquired about it, so a car's enquiry history is readable from the car. | Must | `crm.view_lead` | MS-R3 |
| FR-NAV-003 | Every navigation target is permission-checked on arrival, not merely hidden when unauthorised. | Must | Engineering | MS-R3 |
| FR-INT-021 | A mock connector is a first-class connector type that exercises the full pipeline with test data and appears in the dashboard like a real one. | Must | `integrations.manage` | MS-R6 |
| FR-INT-022 | A live provider connector stays disabled until its readiness checklist is complete, and the UI states why rather than greying out silently. | Must | `integrations.manage` | MS-R6 |
| FR-INT-023 | Mock and live connectors share one ingestion path, so a pipeline proven with a mock is the pipeline that runs live. | Must | Engineering | MS-R6 |
| FR-INT-024 | The email connector is written against an abstraction, so the mailbox provider is an adapter and configuration choice rather than a CRM dependency. | Must | Engineering | MS-R6 |
| FR-INT-025 | Each provider has a readiness checklist covering documentation, authentication, data availability, licensing, sandbox, rate limits, mapping, adapter proof and go-live approval. | Must | `integrations.manage` | MS-R6 |
| FR-INT-026 | **Email is the primary lead-acquisition channel** for this phase: only Auto Trader exposes an API; CarGurus, AA Cars, Carwow, Cazoo, eBay Motors Group and ClickDealer deliver to the sales mailbox. Source and channel are recorded **separately**, because one mailbox carries several sources. | Must | `integrations.manage` | MS-R4 |
| FR-INT-027 | Email parsing is **per source** and proven against a stored real message. A message whose format is unrecognised becomes `NEEDS_REVIEW`; it is never dropped and never force-parsed into a lead. | Must | Engineering | MS-R4 |
| FR-INT-028 | Where one source delivers the same enquiry by **both API and email** (Auto Trader), ingestion yields **one lead** and records the second delivery as a duplicate of the first. | Must | Engineering | MS-R4 |
| FR-INT-029 | A third party may **push a lead** over `POST /api/v1/integration/leads`. The platform creates the customer only when no profile matches on a verified phone or email, records the initial message, and creates one lead. | Must | `integrations.manage` | MS-R4 |
| FR-INT-030 | A push is **idempotent**: `externalRef` is unique per client and an optional `Idempotency-Key` is bound to a body hash. A replay returns the original result; reuse with a different body is a `409`. | Must | Engineering | MS-R4 |
| FR-INT-031 | API clients authenticate with **hashed API keys** carrying scopes, rotation and revocation; every attempt is audited and no key, hash or prefix appears in a log or response. | Must | `integrations.manage` | MS-R4 |
| FR-INT-032 | A **sandbox** is selected by the `cgk_test_` key prefix: same contract and code, isolated data excluded from the board, reports, routing and outbound messages. | Must | Engineering | MS-R4 |
| FR-INT-033 | The API contract is **published and versioned** for partners, using the platform's naming and `application/problem+json` errors, and the API is **disabled by default** until a client is provisioned. | Must | `integrations.manage` | MS-R4 |
| FR-TEN-001 | Every business record belongs to **exactly one dealership**. No API, query, background job or integration may read or write across dealerships; PostgreSQL RLS enforces the boundary, and a query without a dealership context is **refused**, not defaulted to all tenants. | Must | Engineering | MS-R1 |
| FR-TEN-002 | Cross-dealership visibility is an **explicit, time-boxed grant** by a system administrator, with a recorded reason. The grant is audited on issue, use and expiry, and no role has standing cross-dealership access. | Must | `users.manage` | MS-R1 |
| FR-UAM-001 | A **SALES_CONTROLLER** role (Sales Controller; named `CONTROLLER` until `ADR-101`) exists, distinct from Sales Manager: view all teams, read customers outside their own team within the dealership, assign and reassign leads, manage team membership and profile fields, view cross-team performance. No user creation, role change or cash entry. | Must | `users.manage_salespeople` (proposed) | MS-R1 |
| FR-UAM-002 | A **RECEPTIONIST** role exists: create walk-in customer profiles, schedule and reschedule viewing appointments, view authorised contact history. No lead creation, assignment, deal, invoice, payment or deletion. | Must | `crm.book_appointment` (proposed) | MS-R1 |
| FR-STAGE-005 | A stage carries a scope: PERSONAL visible only to its author, TEAM visible to that board's audience, COMPANY under management control. | Must | `crm.configure` | MS-R3 |
| FR-STAGE-006 | A salesperson may add a stage within an authorised board and may not delete any stage or modify a board outside their scope. | Must | `crm.move_lead` | MS-R3 |
| FR-STAGE-007 | Personal stage creation requires no manager approval; tighter control on shared boards is a configurable permission, not a hard-coded approval step. | Must | Engineering | MS-R3 |
| FR-DEAL-005 | Each vehicle line can carry its own invoice reference, tax-point date and financial transaction, so one invoice per deal or one per vehicle is a projection choice, not a schema change. | Must | Engineering | MS-R3 |
| FR-DEAL-006 | The CRM deal shape — one customer, one deal reference, one or many vehicles with separate prices and a consolidated overview — is independent of the accounting treatment. | Must | Engineering | MS-R3 |

## 6a. CRM and lead management

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-CRM-001 | Leads arrive from every channel — marketplace APIs (AutoTrader, CarGuru and others), the website, email, WhatsApp and manual entry — and converge on one lead record naming the source. | Must | integration read, `crm.lead.create` | MS-R4 |
| FR-CRM-002 | Lead intake is idempotent: the same external enquiry received twice creates one lead, keyed by the provider reference. | Must | Engineering | MS-R4 |
| FR-CRM-003 | A lead received before its vehicle exists is held as unmatched and matched when the VRM or stock reference appears. | Must | Engineering | MS-R4 |
| FR-CRM-004 | The raw provider payload is stored so a mapping error can be corrected without re-querying the provider. | Must | `crm.view_lead` | MS-R4 |
| FR-CRM-005 | Each lead source carries an editable weight reflecting observed conversion; routing is round-robin **within a weight band**, not globally. | Must | `crm.lead.distribute` | MS-R4 |
| FR-CRM-006 | A Sales Manager or Sales Controller assigns and reassigns any lead of the dealership to a salesperson, by hand or automatically (`FR-CRM-074`), with a reason recorded (`MD-02`; corrected 2026-12-28). | Must | `crm.lead.distribute`, `crm.lead.assign` | MS-R4 |
| FR-CRM-007 | A Sales Manager and Sales Controller see every lead of the dealership; a salesperson sees only their own (`MD-02`; corrected 2026-12-28). | Must | `crm.view_lead_all` | MS-R4 |
| FR-CRM-008 | A customer profile is created or matched automatically from a lead, by phone and email, then name and postcode — never by name alone. | Must | `crm.customer.manage` | MS-R4 |
| FR-CRM-009 | An enquiry from an existing customer links to the existing profile and never creates a duplicate. It joins the customer's open lead, whatever the vehicle; a new lead opens only when every earlier one is won or lost (`ADR-135`). | Must | `crm.customer.manage` | MS-R4 |
| FR-CRM-010 | A customer may be interested in several vehicles, and a vehicle may be viewed by several customers; both are many-to-many and both are visible on the profile and the vehicle record. | Must | `crm.customer.view` | MS-R4 |
| FR-CRM-011 | Every inbound and outbound message on a lead is stored and shown in one timeline across channels. | Must | `crm.conversation.view` | MS-R4 |
| FR-CRM-012 | AI produces a conversation summary and a conversion likelihood as **advisory suggestions only**, with reasoning, and never changes status, routing or price. | Should | `crm.ai.insight.view` | MS-R4 |
| FR-CRM-013 | Raising an invoice selects or creates a customer profile without re-typing lead-captured details, and records the originating lead so the sale is attributable to a channel. | Must | `invoice.create` | MS-R3 |
| FR-CRM-014 | Part-exchange details already recorded on the booking or PX record are carried into the invoice automatically. | Must | `invoice.create` | MS-R3 |
| FR-CRM-015 | Every vehicle-record tab carries an attributed, timestamped notes section. | Must | `notes.write` | MS-R4 |
| FR-CRM-016 | The T/K Log shows vehicle movements and key in/out movements, each attributed. | Must | `logistics.view` | MS-R4 |
| FR-CRM-017 | The Docs Log preserves the documents captured while the vehicle was New In and is read-only after handover. | Must | `documents.view` | MS-R4 |
| FR-CRM-018 | The Marketing tab shows a price-change history with old value, new value, signed delta, actor and timestamp; the delta and running total are derived, never entered. | Must | `marketing.price.change` | MS-R4 |
| FR-CRM-019 | The marketing team may adjust price independently of other pricing fields; a reduction beyond a configured threshold requires approval through the existing discount path. | Must | `marketing.price.change` | MS-R4 |
| FR-CRM-020 | The Marketing tab records the purchase, on-site, images-taken and live-on-market dates as events, and derives the four intervals between them. | Should | `inventory.view` | MS-R4 |
| FR-CRM-021 | A **funded** vehicle that is sold appears in the Due-In worklist as a settlement action at the highest priority, because the funder must be paid. | Must | `finance.settle` | MS-R3 |
| FR-CRM-022 | A **funded** vehicle still unsold appears in the same worklist as a warning at a configured threshold before the 120-day deadline, and as overdue past it. | Must | `finance.settle` | MS-R3 |
| FR-CRM-023 | A settlement item is a task against the existing vehicle; it never creates a duplicate vehicle or purchase record. | Must | Engineering | MS-R3 |
| FR-CRM-024 | Each lead channel reports its last successful fetch and error count, so a silently failing integration is visible. | Must | `integration.admin` | MS-R4 |

## 6b. Automatic jobs, mobile apps and metrics

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-JOB-001 | A booking or reservation for a vehicle not at the sales site creates a move job, due the day before the appointment. | Must | system | MS-R5 |
| FR-JOB-002 | Opening the parts-arrival gate creates a move job to the workshop, only if the vehicle is not already there. | Must | system | MS-R5 |
| FR-JOB-003 | A booked MOT creates a move job to the MOT site, due before the appointment. | Must | system | MS-R5 |
| FR-JOB-004 | Every job carries a human-readable reason derived from its trigger, never typed. | Must | Engineering | MS-R5 |
| FR-JOB-005 | At most one open job exists per vehicle per destination per trigger kind, enforced by a partial unique index. | Must | Engineering | MS-R5 |
| FR-JOB-006 | A second trigger updates the existing open job; the earliest due date wins. | Must | Engineering | MS-R5 |
| FR-JOB-007 | A job cancelled by its trigger is cancelled with a reason, never deleted; a started job becomes abandoned and needs a controller decision. | Must | `logistics.job.cancel` | MS-R5 |
| FR-JOB-008 | A job not started before its warning point is marked at risk, and past its due time overdue; both are reported. | Must | `logistics.view` | MS-R5 |
| FR-JOB-009 | An overdue viewing job notifies the salesperson who owns the booking. | Must | system | MS-R5 |
| FR-MOB-001 | Two apps are built, driver and workshop, consuming the same public API with the same capabilities. | Must | Engineering | MS-R5 |
| FR-MOB-002 | The driver app caches today's jobs and queues events offline, replaying them idempotently on reconnect. | Must | Engineering | MS-R5 |
| FR-MOB-003 | The UI states whether an event is sent or queued; a queued event is never shown as sent. | Must | Engineering | MS-R5 |
| FR-MOB-004 | Location is captured only at job events while a job is active, and discarded after the job plus a configured window. | Must | Engineering | MS-R5 |
| FR-MOB-005 | A driver may correct a vehicle's location manually; the correction records driver, reason, and both locations. | Must | `logistics.location.correct` | MS-R5 |
| FR-MOB-006 | The workshop app shows live parts readiness per task and refuses to start a task blocked on parts. | Must | `workshop.task.execute` | MS-R5 |
| FR-MOB-007 | A technician records completion with time and notes, and a fault found creates a note for the service manager, never a task. | Must | `workshop.task.execute` | MS-R5 |
| FR-MOB-008 | MPI and health check are available on the tablet with the specified item kinds; manual completion from admin screens remains restricted. | Must | `newin.mpi.complete` | MS-R5 |
| FR-MOB-009 | Push notifications inform but never carry the only copy of information; failure never blocks a workflow. | Should | system | MS-R5 |
| FR-MET-001 | Every metric has one written definition, computed server-side, and every screen uses it. | Must | Engineering | MS-R5 |
| FR-MET-002 | Every metric is drillable to the rows behind it, and the drill-through count equals the tile figure. | Must | `dashboard.view` | MS-R5 |
| FR-MET-003 | A metric the user cannot see is absent from the response, not null. | Must | Engineering | MS-R5 |
| FR-MET-004 | Gross profit and margin come from the VAT model, never from a subtraction performed in a screen or report. | Must | Engineering | MS-R5 |
| FR-MET-005 | The cash figure is labelled as recorded in the system, with a manual opening balance. | Must | `finance.view` | MS-R5 |
| FR-MET-006 | Historical aggregates are materialised nightly; today's figures are computed live. | Must | Engineering | MS-R5 |
| FR-MET-007 | A slow metric degrades its own tile, not the board. | Should | Engineering | MS-R5 |
| FR-MET-008 | A metric with no data shows zero or "no data" distinctly, never a blank. | Must | Engineering | MS-R5 |

## 6c. Deal settlement and invoice issue

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-PAY-001 | A deal has a balance due, computed from a fixed stack: vehicle price, plus charges, less PX balance, less discount, less any reservation deposit, less payments received. | Must | `invoice.create` | MS-R3 |
| FR-PAY-002 | The invoice is refused while the balance due is greater than zero, with `422 BALANCE_OUTSTANDING` naming the amount. | Must | Engineering | MS-R3 |
| FR-PAY-003 | Cash and bank transfer are both accepted; a deal may carry several payments of different methods. | Must | `payment.record` | MS-R3 |
| FR-PAY-004 | The part-exchange balance is deducted at its agreed value, taken from the accepted PX record and never re-keyed. | Must | Engineering | MS-R3 |
| FR-PAY-005 | A discount is deducted as its own line; a discount below the minimum price requires approval before it applies. | Must | `sales.discount` | MS-R3 |
| FR-PAY-006 | The £99 reservation deposit is deducted once, and only when one was actually taken. | Must | Engineering | MS-R3 |
| FR-PAY-007 | Every deduction is a displayed line; a total is never silently net of an adjustment. | Must | Engineering | MS-R3 |
| FR-PAY-008 | Adding the same deduction twice is refused. | Must | Engineering | MS-R3 |
| FR-PAY-009 | Payments are append-only transactions; an overpayment is recorded and surfaced, not refused and not absorbed. | Must | Engineering | MS-R3 |
| FR-PAY-010 | A bank-transfer payment cannot be marked settled without a statement reference. | Must | `payment.record` | MS-R3 |
| FR-PAY-011 | The invoice records the transactions that settled it and carries an explicit tax point date. | Must | Engineering | MS-R3 |
| FR-PAY-012 | An issued invoice is immutable; corrections are a credit note or a new invoice. | Must | Engineering | MS-R3 |
| FR-PAY-013 | Vehicles sold with a balance outstanding appear on a worklist, so none is forgotten un-invoiced. | Must | `sales.view` | MS-R3 |
| FR-JOB-010 | Rainham is the only viewing location, held as configuration; a viewing recorded for a vehicle elsewhere creates a move job to it immediately. | Must | system | MS-R5 |
| FR-NEWIN-090 | The parts purchase is initiated by a manager or supervisor, recorded with the initiator and timestamp; an order without one is refused. | Must | `workshop.parts.order` | MS-R5 |

## 6e. Internal chat (2026-12-18)

Specified in [M-CHAT](./modules/M-CHAT.md) from the client brief of 2026-12-18 (`ADR-125…127`).

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-CHAT-001 | Every active member holding `chat.use` can open Chat, see the colleagues in their own dealership who can chat, and search them by name. | Must | `chat.use` | MS-R1 |
| FR-CHAT-002 | A private conversation joins exactly two people; a pair has one, and starting it again reopens it with its history. | Must | `chat.use` | MS-R1 |
| FR-CHAT-003 | Every message stores its sender, conversation, UTC timestamp and London calendar day; messages are ordered consistently and read in pages, never all at once. | Must | `chat.use` | MS-R1 |
| FR-CHAT-004 | The conversation list shows the name or initials, the latest message, its time and the unread count, sorted by latest activity, filterable to private, groups or unread. | Must | `chat.use` | MS-R1 |
| FR-CHAT-005 | Each participant has a read position; unread counts follow it; a private message shows Read once the other person has read it, and a group message shows how many have read it. | Must | `chat.use` | MS-R1 |
| FR-CHAT-006 | Only holders of `chat.create_group` create a group, with a name, an optional description and members chosen by search. | Must | `chat.create_group` | MS-R1 |
| FR-CHAT-007 | A group manager adds and removes members, renames the group, edits its description and may make another participant who holds `chat.create_group` a manager; every change is recorded and audited. | Must | `chat.create_group` | MS-R1 |
| FR-CHAT-008 | A removed or leaving member receives and sends nothing new and keeps what was sent while they were a member; their participation stays on record. | Must | `chat.use` | MS-R1 |
| FR-CHAT-009 | No message can be edited or deleted by anyone, through the API or directly in the database. | Must | Engineering | MS-R1 |
| FR-CHAT-010 | History is organised by calendar day: a conversation can be opened at any earlier day, and a nightly archive indexes each finished day without removing anything. | Must | `chat.use` | MS-R1 |
| FR-CHAT-011 | A System Admin holding `chat.monitor` has a separate, read-only monitoring panel to list and search all conversations by person, group, day and keyword, read them in order, and see participants and membership history and the daily archive; every access is audited. | Must | `chat.monitor` | MS-R1 |
| FR-CHAT-012 | The navigation shows the unread total and a notice appears for new messages; both update within seconds without a page reload. | Must | `chat.use` | MS-R1 |
| FR-CHAT-013 | Conversations, people and messages never cross dealerships. | Must | Engineering | MS-R1 |
| FR-CHAT-014 | A message carries up to five attachments (JPEG, PNG, PDF); photos are compressed before upload; only people who may read the message (and monitoring) can open them, and each opening is audited (`ADR-131`). | Must | Owner (2026-12-18 15:41) | MS-R1 |

## 6f. Customers list (2026-12-18)

Client request of 2026-12-18 09:40 (`ADR-128`): a Customers menu for System Admin and Sales Manager.

| ID | Requirement | Priority | Permissions | Milestone |
|---|---|---|---|---|
| FR-CDIR-001 | A Customers menu lists every customer of the dealership with name, address, phone numbers, email, registrations of interest (from the profile and every lead), every lead source that brought them in, and the number of leads (and how many are open), paged and sortable by latest enquiry, name or number of leads. | Must | `customers.directory` | MS-R1 |
| FR-CDIR-002 | The list filters by lead source from a drop-down and searches by name, email, phone, postcode or registration; the filters live in the URL. | Must | `customers.directory` | MS-R1 |
| FR-CDIR-003 | Choosing a customer opens the customer page: contact details, every lead with its stage, who it is assigned to and whether it was won or lost, and the documents issued to and signed or uploaded by the customer. | Must | `customers.view`, `crm.view_lead` | MS-R1 |
| FR-CDIR-004 | Only System Admin and Sales Manager hold the list by default; other roles see no menu and the API refuses them; no customer of another dealership appears. | Must | `customers.directory` | MS-R1 |

## 7. Business rules

Definitions here are normative. Reports, dashboard, API and UI must compute identically.

### 7.1 Money

- Currency is GBP only. All monetary columns are `NUMERIC(12,2)`, handled as `BigDecimal` scale 2 with `RoundingMode.HALF_UP`, never floating point.
- Values are serialised as decimal strings (`"12500.00"`), never JSON numbers, to avoid client rounding.
- VAT is **computed** by stock scheme, using the formulas owned by [VAT_AND_MARGIN_MODEL](./VAT_AND_MARGIN_MODEL.md). The rate is a configurable setting, never a literal. Screens and reports must never compute VAT themselves.
- A vehicle is *priced* when `selling_price > 0`; otherwise `pricing_status = UNPRICED`.

### 7.2 Cost and margin

The authoritative profit formulas are owned by [VAT_AND_MARGIN_MODEL](./VAT_AND_MARGIN_MODEL.md); they
differ by stock scheme. The ledger rules below apply to both schemes.

```
purchase_price      = amount of the vehicle's PURCHASE_LINE cost row (0.00 when none)
additional_costs    = Σ amount of non-deleted vehicle_costs rows where source_type <> PURCHASE_LINE
landed_cost         = scheme-adjusted purchase cost + additional_costs   -- see VAT model
gross_margin        = sale basis − landed_cost_snapshot                  -- BEFORE VAT, scheme-dependent
vat_payable         = scheme-dependent                                   -- see VAT model §4
net_profit          = gross_margin − vat_payable                         -- AFTER VAT
```

**These three are separate values and are never interchangeable** (`VAT-8`). A screen that reports
gross margin as "profit" overstates it by the VAT payable on every margin sale — £333.33 on the client's
own example.

- `landed_cost` is always derived by query; it is never stored on `vehicles`.
- `sales.vat_rate_snapshot`, `landed_cost_snapshot`, `sale_price_snapshot`, `vat_payable_snapshot` and `net_profit_snapshot` are written when the sale is created and frozen. Later cost rows **or VAT setting changes** never change a completed sale's figures (`VAT-5`, `VAT-14`).
- A cost row is posted by exactly one source: `source_type ∈ {PURCHASE_LINE, PREPARATION_TASK, MANUAL}`, with `UNIQUE (source_type, source_id)` where `source_id` is not null. Completing a preparation task upserts its row idempotently.

### 7.3 Stock and ageing

- `days_in_stock` = (`delivery_date` if delivered, else today) − `acquisition_date`, in whole days; when `acquisition_date` is null, `created_at::date` is used.
- A vehicle is **in stock** when `deleted_at IS NULL AND archived_at IS NULL AND status NOT IN ('SOLD','AWAITING_DELIVERY','DELIVERED')`.
- A vehicle is **available** when `status IN ('READY_FOR_SALE','PUBLISHED')`.
- A vehicle is **ageing** when in stock and `days_in_stock > ageing_threshold_days` (setting, default 60).
- Age buckets: `0-30`, `31-60`, `61-90`, `91-180`, `180+`.

### 7.4 KPI definitions

| KPI | Definition |
|---|---|
| Total vehicles | in stock count |
| Available | count where status in (`READY_FOR_SALE`, `PUBLISHED`) |
| Reserved | count where status = `RESERVED` |
| Sold (period) | count of sales with `cancelled_at IS NULL` and `sold_at` in the period |
| Under preparation | count where status in (`PREPARATION_REQUIRED`, `UNDER_PREPARATION`) |
| Awaiting inspection | count where status in (`AWAITING_INSPECTION`, `UNDER_INSPECTION`) |
| Newly added | count where `created_at >= today − 30 days` and not deleted |
| Ageing stock | in stock and ageing (§7.3) |
| Total purchase value | Σ `purchase_price` over in stock |
| Landed capital | Σ `landed_cost` over in stock |
| Expected selling value | Σ `selling_price` over in stock where `selling_price > 0` |
| Potential gross margin | Σ (`selling_price` − `landed_cost`) over in stock where `selling_price > 0` |
| Realised sales value (period) | Σ `sale_price_snapshot` for non-cancelled sales delivered in the period |
| Realised gross profit (period) | Σ (`sale_price_snapshot` − `landed_cost_snapshot`) for those sales |
| Average purchase price | AVG `purchase_price` over in stock |
| Average days in stock | AVG `days_in_stock` over in stock |

Period defaults to the current calendar month; the API accepts `from`/`to` dates.

## 8. Non-functional requirements

| ID | Requirement | Verification |
|---|---|---|
| NFR-001 | Vehicle list (`GET /vehicles`, 25 rows) p95 ≤ 500 ms at 10,000 vehicles / 100,000 history rows on the reference VPS. | k6 load test in staging; result recorded in acceptance evidence |
| NFR-002 | Vehicle detail p95 ≤ 300 ms. | k6 + APM-free timing from load test |
| NFR-003 | Dashboard summary p95 ≤ 800 ms cold, ≤ 100 ms cached. | k6; cache-hit assertion in integration test |
| NFR-004 | 10,000-row report export completes in ≤ 30 s and never buffers the full result in heap. | Integration test with generated dataset; heap assertion |
| NFR-005 | 50 concurrent authenticated users with no error rate above 0.1%. | k6 scenario in staging |
| NFR-006 | Availability 99.5% per calendar month during business hours. | Uptime check recorded weekly |
| NFR-007 | RPO 24 h, RTO 4 h. | Restore drill evidence in MVP acceptance checklist |
| NFR-008 | WCAG 2.2 AA for all authenticated pages. | axe-core zero critical/serious; manual keyboard pass |
| NFR-009 | Supports latest two versions of Chrome, Edge, Firefox and Safari; usable from 360 px width. | Playwright viewport matrix + manual browser check |
| NFR-010 | Uploads up to 20 MB per file; 30 images per vehicle; documents up to 100 per vehicle. | API validation tests |
| NFR-011 | Passwords hashed with Argon2id (m=19456 KiB, t=2, p=1) and re-hashed on login when parameters change. | Unit test asserts encoder parameters; login re-hash test |
| NFR-012 | Audit writing adds ≤ 50 ms p95 to a mutating request. | Integration timing test |
| NFR-013 | Data retention follows the table in SECURITY_DESIGN §11; nothing is purged automatically in MVP. | Documentation review + query audit |
| NFR-014 | Locale en-GB, currency GBP, timezone Europe/London for display; storage UTC. | Unit tests on formatters; screenshot checks |
| NFR-015 | Deployment completes in ≤ 10 minutes including migration; rollback to the previous image in ≤ 10 minutes. | CI timing + rollback drill |
| NFR-016 | Backups encrypted at rest (AES-256) and stored off the application server. | Backup inspection in restore drill |
| NFR-017 | Application logs contain no passwords, tokens, session ids, full customer contact details or document contents. | Log review test + lint rule |
| NFR-018 | OpenAPI 3.1 document generated and valid; TypeScript client generated without manual edits. | CI `springdoc` validation + generated-client build |
| NFR-019 | Migrations are forward-only, idempotent in ordering, and apply in ≤ 60 s on production-sized data. | Migration test on seeded dataset |
| NFR-020 | Initial authenticated route JavaScript ≤ 350 KB gzipped. | Vite build budget check in CI |

## 9. Glossary

| Term | Meaning |
|---|---|
| **VRM** | Vehicle Registration Mark — the UK number plate. Stored uppercase without spaces; displayed grouped (e.g. `AB12 CDE`). |
| **VIN** | Vehicle Identification Number, 17 characters. Globally unique per physical vehicle. |
| **V5C** | UK log book (vehicle registration certificate). Uploaded as a `RESTRICTED` document. |
| **HPI** | Vehicle history/check provider. MVP records `accident_history` and `service_history_available` only; no HPI API integration. |
| **PDI** | Pre-delivery inspection. Recorded as an inspection of type `PDI`. |
| **MOT** | UK roadworthiness test; `mot_expiry` stored on the vehicle. |
| **Landed cost** | Purchase price plus all additional costs recorded against the vehicle (§7.2). |
| **Gross margin** | Selling price minus landed cost, **before** VAT is accounted. Not the same as profit. |
| **VAT payable** | The HMRC liability: one sixth of the margin on margin stock; output VAT less reclaimable input VAT on standard stock. Shown separately from profit, never combined with it. |
| **Net profit** | Gross margin less VAT payable. The figure a manager means by "profit". Never equal to gross margin on a VAT-bearing sale. |
| **Ageing stock** | In-stock vehicle older than the ageing threshold (§7.3). |
| **Reservation** | A time-boxed hold on a vehicle for a named customer. At most one active reservation per vehicle. |
| **Live sale** | A sale row with `cancelled_at IS NULL`. At most one per vehicle. |
| **Snapshot** | A frozen copy of a value at a point in time (`sale_price_snapshot`, `landed_cost_snapshot`). |
| **Transition** | A permitted status change executed by a named command (§6.7, WORKFLOWS). |
| **Permission** | A `resource.action` code granting a capability (`inventory.publish`). |
| **Role** | A named bundle of permissions (`SALES_MANAGER`). |
| **Field gating** | Removing sensitive keys from a response entirely, rather than nulling them. |

## 10. Assumptions

| ID | Assumption | Impact if wrong |
|---|---|---|
| ASM-001 | Cargem trades in the UK, GBP only. It operates **four sites** (Rainham, Beckton, Canning Town, Thames) and may add more; sites are data, not code (ADR-046). | The platform is **multi-tenant** (ADR-045) and **multi-site**; a single-site assumption would be wrong |
| ASM-002 | 5–30 internal users, 1,000–10,000 vehicles over the system's life. | Larger scale needs indexing/partitioning work |
| ASM-003 | Vehicles are predominantly used stock sold under the VAT margin scheme; invoicing is external. | A full VAT engine would be required |
| ASM-004 | Staff have individual email addresses and a corporate SMTP provider is available. | Password reset/invite would need an alternative channel |
| ASM-005 | Desktops are the primary device; mobile is view-only in practice. | Mobile-first redesign needed |
| ASM-006 | Vehicle images are taken by staff on phones and uploaded via the browser. | A native capture app would be needed |
| ASM-007 | All users are trusted staff; the threat model excludes malicious insiders beyond audit deterrence. | Stronger separation-of-duties controls needed |
| ASM-008 | Archiving, not deletion, is the normal end state for vehicles. | Legal deletion workflow needed |
| ASM-009 | One vehicle has one live purchase line; a re-purchase follows a cancelled purchase | Multi-purchase handling and cost splitting needed |
| ASM-010 | A sale is recorded when the deal is agreed; delivery follows later | Different lifecycle ordering and snapshot timing |

## 11. Success criteria for MVP

1. All `Must` requirements implemented and traced to a passing test.
2. MVP acceptance checklist complete with evidence (see [MVP_ACCEPTANCE_CHECKLIST.md](../engineering/MVP_ACCEPTANCE_CHECKLIST.md)).
3. No unresolved high-severity security finding; no critical dependency vulnerability.
4. A stock controller can complete intake → inspection → publish without developer assistance.
5. A sales executive can reserve and sell a vehicle, and is unable to see cost, margin or minimum price anywhere in the UI or its network responses.
6. Director can produce the stock valuation and sold-vehicle reports and export them.
