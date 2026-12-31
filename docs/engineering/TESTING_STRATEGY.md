# Cargem Inventory — Testing Strategy

> **Owner:** QA Engineering
> **Canonical artefacts:** test levels, `TST-*` catalogue, quality gates, acceptance evidence
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [USER_STORIES.md](../product/USER_STORIES.md) · [WORKFLOWS.md](../product/WORKFLOWS.md) · [SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md) · [CICD_STRATEGY.md](./CICD_STRATEGY.md) · [MVP_ACCEPTANCE_CHECKLIST.md](./MVP_ACCEPTANCE_CHECKLIST.md)

---

## 1. Testing philosophy

1. **Test the rules, not the getters.** The highest-value tests target the lifecycle state machine, permission resolution, field gating, money arithmetic and concurrency. CRUD happy paths are covered once, not repeatedly.
2. **The database is part of the contract.** Unique partial indexes, check constraints and triggers are tested against a real PostgreSQL (Testcontainers), because they *are* the double-sale guard.
3. **Security is verified negatively.** Every protected capability has a test that proves an unauthorised actor is refused — at the API, not only in the UI.
4. **Deterministic by default.** Fixed clock, seeded reference data, no sleeps, no shared mutable fixtures.
5. **Every acceptance criterion is traceable.** `AC-*` from USER_STORIES maps to at least one `TST-*`; `scripts/doc-lint.mjs` fails the build if a criterion is untested.

## 2. Test levels and tooling

| Level | Scope | Tooling | Runs on | Target |
|---|---|---|---|---|
| Unit | Domain rules, state machine, guard predicates, money math, permission resolver, validators, formatters | JUnit 5, AssertJ, Mockito (sparingly) | Every push | ≥ 85% line coverage in `internal/domain` and `internal/service` |
| Repository / migration | Repositories, specifications, native queries, Flyway on a clean DB, constraints, partial uniques, triggers | Spring Boot Test, Testcontainers PostgreSQL 16 | Every push | 100% of migrations applied; every constraint exercised |
| API integration | Controllers, validation, problem+json shape, security filters, CSRF, pagination, headers | `@SpringBootTest` + `MockMvc`/`WebTestClient`, WireMock for SMTP | Every push | Every endpoint has at least one authorised and one unauthorised test |
| Security / permission matrix | Endpoint × role × expected outcome; field gating; session revocation; rate limits | Parameterised JUnit + Testcontainers | Every push | 100% of endpoint/permission pairs in the matrix |
| Lifecycle | Every legal transition, every illegal transition, guard failures, concurrency | Parameterised JUnit + `ExecutorService` bursts | Every push | 100% of `TR-` rows plus their neighbours |
| Frontend unit / component | Hooks, formatters, permission components, table behaviour, form validation | Vitest, React Testing Library, MSW | Every push | ≥ 70% on `src/lib` and `src/components` |
| End-to-end | Critical journeys in a real browser against a composed stack | Playwright (Chromium, Firefox, WebKit) | PR to `main` and nightly | 8 journeys green, zero retries needed |
| Accessibility | Automated rules per page | axe-core via Playwright, manual keyboard pass | PR to `main` | Zero critical/serious violations |
| Performance | Load and export throughput | k6 against staging | Pre-release and nightly | NFR-001…005 met |
| Security scan | DAST baseline | OWASP ZAP baseline | Staging deploy | No high findings |
| Restore drill | Backup integrity | Manual + scripted restore to staging | Quarterly and pre-release | RPO/RTO evidence recorded |

## 3. Test data and environments

| Concern | Approach |
|---|---|
| Unit tests | Plain objects; fixed clock `2026-11-30T10:00:00Z`; no Spring context |
| Integration tests | Testcontainers PostgreSQL with Flyway applied once per class; each test in a transaction rolled back, except concurrency tests which commit and clean up explicitly |
| Reference data | Seeded by migrations (roles, permissions, makes, templates, settings) — tests use those real rows, never hand-built duplicates |
| Fixtures | Builders (`aVehicle().published().withPrice("15995.00").build()`) with sensible defaults; explicit values only for what the test asserts |
| Users per role | One seed user per role created by a test fixture helper, with real password hashes (slow hash parameters overridden in test profile to keep the suite fast while keeping the encoder path) |
| Frontend | MSW handlers generated from the OpenAPI types; fixtures in `e2e/fixtures` |
| E2E | A dedicated seeded database reset per run; Playwright projects per browser; storage state reused per role |
| Time | `Clock` bean injected everywhere; jobs tested by invoking the job method, not by waiting for the scheduler |

No test depends on wall-clock time, external network access (except the SMTP stub), or execution order.

## 4. Test catalogue

`TST-` IDs are canonical. Each maps to the acceptance criteria and acceptance checklist.

### 4.1 Authentication and sessions

| TST | Scenario | AC |
|---|---|---|
| TST-AUTH-001 | Login succeeds with valid credentials; session cookie flags are correct | AC-US-AUTH-001-01, AC-US-AUTH-003-04 |
| TST-AUTH-002 | Login failure is uniform for unknown email, wrong password and disabled account | AC-US-AUTH-001-02, -03 |
| TST-AUTH-003 | Account locks after 5 failures and unlocks after the window | AC-US-AUTH-009-01 |
| TST-AUTH-004 | Per-IP rate limit returns 429 with `Retry-After` | AC-US-AUTH-009-02 |
| TST-AUTH-005 | Session rotates on login; old session id is invalid | AC-US-AUTH-003-03 |
| TST-AUTH-006 | Idle and absolute timeouts reject the session with `SESSION_EXPIRED` | AC-US-AUTH-003-01, -02 |
| TST-AUTH-007 | Logout destroys the row; replaying the cookie returns 401 | AC-US-AUTH-002-01, -02 |
| TST-AUTH-008 | Forgot-password is uniform in body, status and timing; token email contains a single-use link | AC-US-AUTH-004-01, -02 |
| TST-AUTH-009 | Reset consumes the token, revokes sessions and rejects password reuse | AC-US-AUTH-005-01, -02, -03 |
| TST-AUTH-010 | Invitation acceptance activates the account; an old token fails | AC-US-AUTH-007-01, -02, -03 |
| TST-AUTH-011 | Password change revokes other sessions and rejects a wrong current password | AC-US-AUTH-006-01, -02 |
| TST-AUTH-012 | Argon2id parameters are applied and re-hash occurs on parameter change | NFR-011 |
| TST-AUTH-013 | CSRF: state-changing request without a token returns 403; with a valid token succeeds | FR-AUTH-010 |
| TST-AUTH-014 | Login and logout require CSRF too (no exclusions) | SECURITY §5 |
| TST-AUTH-015 | Password policy: length, blocklist, email-local-part rejection, reuse of the last three | AC-US-AUTH-009-03, AC-US-AUTH-005-03 |
| TST-AUTH-016 | TOTP matches the RFC 4226 published vectors; generated secrets are 160-bit Base32 and round-trip; the step advances every 30 s | AC-US-AUTH-011-01 |
| TST-AUTH-017 | TOTP accepts one step of drift either side and rejects two; malformed codes are refused rather than guessed; a step that authenticated once is refused on replay | AC-US-AUTH-011-02 |
| TST-AUTH-018 | Enrolment is not trusted until a code confirms it; confirming bumps the security version; a confirmed factor cannot be re-enrolled without an administrator reset | AC-US-AUTH-010-02, -03, -04 |
| TST-AUTH-019 | A temporary credential is single-use, expires exactly at its deadline, forces a password change, clears a lockout on issue, and is replaced rather than duplicated on re-issue | AC-US-AUTH-012-02, -03, -04, -05 |
| TST-AUTH-020 | A restricted session reaches only its allow-list; an unknown restriction fails closed; logout, `me` and `csrf` are always reachable so a restriction cannot trap a session | AC-US-AUTH-011-03, AC-US-AUTH-012-02, AC-US-AUTH-013-02 |
| TST-AUTH-021 | Recovery endpoints require `users.manage`; the temporary password appears only in the issuing response and in no audit row | AC-US-AUTH-014-01, -02, AC-US-AUTH-012-01 |

**Implemented today** (`backend/src/test/java`): `TotpTest` (TST-AUTH-016, 017), `LoginPolicyTest` (the full
decision matrix behind TST-AUTH-011, 019), `RestrictionPolicyTest` (TST-AUTH-020), `UserAccountRecoveryTest`
(TST-AUTH-019, 018). The HTTP-level assertions in TST-AUTH-021 and the audit-row assertion in TST-AUTH-019 are
specified but not yet automated — they need the integration suite, which is tracked separately.

### 4.2 Authorization and RBAC

| TST | Scenario | AC |
|---|---|---|
| TST-RBAC-001 | Permission matrix: every endpoint × 9 roles × expected allow/deny | FR-RBAC-010 |
| TST-RBAC-002 | Field gating: cost keys absent for `SALES_EXECUTIVE`, `EMPLOYEE`, `HR_MANAGER` | AC-US-VEH-006-01, -02 |
| TST-RBAC-003 | Field gating: profit keys absent for `STOCK_CONTROLLER` and `SALES_EXECUTIVE` | AC-US-DASH-002-03 |
| TST-RBAC-004 | Grant exceeding actor's own permissions returns `PRIVILEGE_ESCALATION` | AC-US-RBAC-005-04, -002-02 |
| TST-RBAC-005 | Actor cannot change their own roles or status | AC-US-RBAC-005-03 |
| TST-RBAC-006 | Removing the last active admin is refused; the check is race-safe | AC-US-AUTH-008-02 |
| TST-RBAC-007 | `SYSTEM_ADMIN` grants are immutable and the role cannot be deleted | AC-US-RBAC-007-02 |
| TST-RBAC-008 | Role change bumps `security_version` and deletes sessions; the user is denied within 30 s | AC-US-RBAC-005-01, -007-04 |
| TST-RBAC-009 | Disabled user's live cookie is rejected within 30 s | AC-US-AUTH-008-03 |
| TST-RBAC-010 | `GET /me` returns the union of role permissions and nothing more | FR-RBAC-009 |
| TST-RBAC-011 | ArchUnit: every mutating controller method has an authorization annotation | FR-RBAC-010 |
| TST-RBAC-012 | Permission catalog endpoints reject create/update/delete | AC-US-RBAC-006-02 |
| TST-RBAC-013 | Separation of duties: a Stock Controller is refused sell, reserve and pricing endpoints | AC-US-DENY-003-01 |
| TST-RBAC-014 | Unauthenticated access is refused on every non-public endpoint; deep links redirect to login | AC-US-DENY-005-01 |

### 4.3 Vehicle lifecycle

| TST | Scenario | AC |
|---|---|---|
| TST-LIFE-001 | Every legal `TR-` row succeeds from its source status | FR-LIFE-001 |
| TST-LIFE-002 | Every forbidden pair returns `INVALID_TRANSITION` with allowed targets | AC-US-LIFE-001-02 |
| TST-LIFE-003 | Each transition is refused for an actor lacking its specific permission | AC-US-LIFE-001-04 |
| TST-LIFE-004 | Publication guards report **all** unmet requirements | AC-US-LIFE-004-02 |
| TST-LIFE-005 | History rows are append-only; no endpoint can modify them | AC-US-LIFE-001-05 |
| TST-LIFE-006 | Concurrent identical transitions: one wins, history has one row | AC-US-LIFE-001-06 |
| TST-LIFE-007 | Stale `version` returns 412 | AC-US-VEH-003-02 |
| TST-LIFE-008 | `resume_status` is set on reserve and cleared on release | WORKFLOWS §2.1 |
| TST-LIFE-009 | Archive sets `previous_status`; unarchive restores it and refuses commercial targets | AC-US-LIFE-008-01, WORKFLOWS §11 |
| TST-LIFE-010 | Two concurrent reservations: exactly one succeeds | AC-US-LIFE-005-04 |
| TST-LIFE-011 | Reservation expiry restores status, is idempotent and skips cancelled rows | AC-US-LIFE-006-01…03 |
| TST-LIFE-012 | Inspection snapshot survives later template edits | AC-US-LIFE-002-02 |
| TST-LIFE-013 | A mandatory FAIL item prevents a PASSED overall result | AC-US-LIFE-002-03 |
| TST-LIFE-014 | Preparation cost posts once, including on concurrent re-completion | AC-US-LIFE-003-02, -03 |
| TST-LIFE-015 | Mandatory incomplete tasks block `complete-preparation` | AC-US-LIFE-003-04 |

### 4.4 Sales and concurrency

| TST | Scenario | AC |
|---|---|---|
| TST-SALE-001 | Sale creation writes sale + status + history + reservation closure in one transaction | AC-US-LIFE-007-04 |
| TST-SALE-002 | Two concurrent sales: one 201, one 409, exactly one live sale row | AC-US-LIFE-007-03 |
| TST-SALE-003 | Cancelled sale permits a resale; both rows are retained | AC-US-LIFE-008-02 |
| TST-SALE-004 | Sale below minimum without approval returns `APPROVAL_REQUIRED` with a shortfall | AC-US-LIFE-007-02 |
| TST-SALE-005 | Approved below-minimum sale stores requested and approved values and audits the override | AC-US-SALE-003-04 |
| TST-SALE-006 | Reservation for another customer blocks the sale | AC-US-SALE-003-02 |
| TST-SALE-007 | Landed-cost snapshot is frozen; a later cost row does not change margin | AC-US-LIFE-007-05 |
| TST-SALE-008 | Delivery before the sale date is rejected | AC-US-SALE-004-02 |
| TST-SALE-009 | Cancelling a delivered sale is refused | AC-US-LIFE-008-03 |
| TST-SALE-010 | Sale response omits cost/margin fields for an actor without permission | AC-US-LIFE-007-06 |
| TST-SALE-011 | A session revoked mid-flight is rejected before any sale is committed | AC-US-DENY-004-01 |
| TST-SALE-012 | A Sales Executive's sale and report payloads contain no cost or margin keys | AC-US-DENY-001-01 |

### 4.5 Inventory, search and files

| TST | Scenario | AC |
|---|---|---|
| TST-VEH-001 | Create vehicle allocates a unique stock id under concurrency | AC-US-VEH-001-01, -04 |
| TST-VEH-002 | Duplicate VIN and normalised-duplicate VRM are rejected with the conflicting stock id | AC-US-VEH-001-02, -03 |
| TST-VEH-003 | Archived vehicle keeps VIN uniqueness; plate reuse after soft delete is allowed | ERD §4.4 |
| TST-VEH-004 | Validation ranges (year, mileage, engine, doors, seats, prices) | AC-US-VEH-001-05 |
| TST-VEH-005 | DRAFT delete refused when financial or document rows exist | AC-US-VEH-004-02 |
| TST-SRCH-001 | VRM search ignores spaces and case | AC-US-SRCH-001-01 |
| TST-SRCH-002 | Trigram search matches partial VIN, stock id, make, model, variant | AC-US-SRCH-001-02 |
| TST-SRCH-003 | Metacharacter input is safe and returns 200 | AC-US-SRCH-001-03 |
| TST-SRCH-004 | Combined filters are AND-ed; totals match the filtered set | AC-US-SRCH-002-01 |
| TST-SRCH-005 | Page size cap, invalid sort field, invalid range | AC-US-SRCH-003-02, AC-US-SRCH-003-03, AC-US-SRCH-002-02 |
| TST-SRCH-006 | Pagination is stable with duplicate sort values | AC-US-SRCH-003-04 |
| TST-SRCH-007 | Archived excluded by default and included on request | AC-US-VEH-007-01, -02 |
| TST-FILE-001 | Upload stores outside the web root; direct path returns 404 | AC-US-MEDIA-003-03, AC-US-DENY-006-02 |
| TST-FILE-002 | Magic-byte mismatch is rejected; a disguised executable fails | AC-US-MEDIA-001-02 |
| TST-FILE-003 | EXIF/GPS is stripped from images | AC-US-MEDIA-001-03 |
| TST-FILE-004 | Download headers are correct and the event is audited | AC-US-MEDIA-003-01, AC-US-DENY-006-01 |
| TST-FILE-005 | Restricted document denied without permission, allowed with it | AC-US-MEDIA-003-02, -04 |
| TST-FILE-006 | Image and document count limits | AC-US-MEDIA-001-04 |
| TST-FILE-007 | Traversal-laden filename is stored under a generated key | AC-US-MEDIA-002-03 |
| TST-FILE-008 | Oversized upload returns 413 | AC-US-MEDIA-002-02 |
| TST-FILE-009 | Image reorder, primary selection and the one-primary partial unique index | AC-US-MEDIA-001-01, AC-US-MEDIA-001-04 |
| TST-FILE-010 | Soft delete removes the file from the gallery and flags a published vehicle needing attention | AC-US-MEDIA-004-01, AC-US-MEDIA-004-02 |
| TST-FILE-011 | Image and document count limits per vehicle | AC-US-MEDIA-001-04 |

### 4.6 Procurement and costs

| TST | Scenario | AC |
|---|---|---|
| TST-PROC-001 | Duplicate supplier invoice number rejected per supplier | AC-US-PROC-002-01 |
| TST-PROC-002 | One purchase with three lines succeeds; a second live line per vehicle fails | AC-US-PROC-002-02, -03, -04 |
| TST-PROC-003 | Self-approval refused; approver succeeds and unlocks the vehicle transition | AC-US-PROC-003-01…03 |
| TST-PROC-004 | Landed cost equals purchase + additional, and matches the detail/report/valuation | AC-US-PROC-005-01, -03 |
| TST-PROC-005 | Negative cost rejected; cost on archived vehicle refused | AC-US-PROC-004-02, -03 |
| TST-PROC-006 | Cost ledger endpoint is 403 without `inventory.view_cost` | AC-US-PROC-005-02 |

### 4.7 Dashboard and reports

| TST | Scenario | AC |
|---|---|---|
| TST-DASH-001 | Every KPI equals the equivalent SQL definition at PRD §7.4 | AC-US-DASH-001-01 |
| TST-DASH-002 | Cache returns within 60 s and reports `asOf` | AC-US-DASH-001-02 |
| TST-DASH-003 | Financial cards/keys absent per permission | AC-US-DASH-002-02, AC-US-DASH-002-03, AC-US-DENY-001-01 |
| TST-DASH-004 | Charts render an empty state with no fabricated series | AC-US-DASH-003-02 |
| TST-DASH-005 | Ageing KPI equals the ageing report bucket totals | AC-US-RPT-002-02 |
| TST-RPT-001 | Report index filtered by permission | AC-US-RPT-001-01, -02 |
| TST-RPT-002 | Stock, ageing, sold report contents and reconciliation | AC-US-RPT-002-01, AC-US-RPT-002-02, AC-US-RPT-002-03 |
| TST-RPT-003 | Gated columns absent from `columns`, `data` and `totals` | AC-US-RPT-001-02 |
| TST-RPT-004 | CSV formula injection is neutralised for `= + - @ tab CR` | AC-US-RPT-003-02 |
| TST-RPT-005 | Export without `reports.export` is 403; report remains viewable | AC-US-RPT-003-03 |
| TST-RPT-006 | Export audit row with row count and filter hash | AC-US-RPT-003-04 |
| TST-RPT-007 | 10k-row export streams within 30 s without full buffering | AC-US-RPT-003-05, NFR-004 |
| TST-RPT-008 | Third concurrent export is limited | AC-US-RPT-003-06 |
| TST-RPT-009 | XLSX export writes the same columns as the JSON report, with no formulas | AC-US-RPT-003-01, FR-RPT-004, AC-US-DENY-007-01 |

### 4.8 Audit, settings and cross-cutting

| TST | Scenario | AC |
|---|---|---|
| TST-AUD-001 | Every sensitive action in the catalogue emits a row with actor, target and request id | FR-AUD-001 |
| TST-AUD-002 | `UPDATE`/`DELETE` on `audit_logs` fails for the application role | AC-US-AUD-002-01 |
| TST-AUD-003 | Redaction: notes, emails and tokens never appear in audit changes | AC-US-AUD-002-02 |
| TST-AUD-004 | Access denied is audited with `outcome = DENIED`. **Automated 2026-12-31 for refused changes to accounts and roles (`ADR-169`):** `EscalationTest`, `RoleDefinitionProtectionTest` | AC-US-AUD-002-03 |
| TST-AUD-005 | Audit query filters (actor, action, entity, vehicle, outcome, date range), ordering and pagination | AC-US-AUD-001-01, -02, -03 |
| TST-SYS-001 | Setting change takes effect without restart and is permission-gated | AC-US-SYS-001-01, -03 |
| TST-SYS-002 | Secret setting is never returned in clear | AC-US-SYS-001-02 |
| TST-SYS-003 | Notifications are per-user and persist read state | AC-US-SYS-002-01…03 |
| TST-X-001 | Logs contain no password, token, session id or customer contact | NFR-017 |
| TST-X-002 | Error responses never include stack traces or SQL | API §1.1 |
| TST-X-003 | Money is serialised as a two-decimal string everywhere | PRD §7.1 |
| TST-X-004 | OpenAPI is valid and the generated client is up to date | NFR-018, FR-SYS-003 |
| TST-X-005 | A stale session cannot commit a mutation; the request is refused before any write | AC-US-DENY-004-01 |
| TST-X-006 | The last active administrator cannot be demoted, disabled or deleted | AC-US-DENY-008-01 |
| TST-HR-001 | Employee records: one active employment per user; edit appears in change log | AC-US-HR-001-01…03 |
| TST-HR-002 | Rota: assignments persist, draft vs published, overlapping shift rejected | AC-US-HR-002-01…03 |
| TST-HR-003 | Holidays: request reserves days, approval decrements balance, negative balance refused | AC-US-HR-003-01…03 |
| TST-HR-004 | Absence: recorded, overlap rejected, restricted reason gated from payload | AC-US-HR-004-01…03 |
| TST-DUE-001 | VRM lookup is persisted once and reused; no second provider call for the same VRM | AC-US-DUE-001-01, -02 |
| TST-DUE-002 | Paid refresh requires permission, shows cost, and increments month-to-date spend | AC-US-DUE-001-03 |
| TST-DUE-003 | Due-in money: Total VAT and Grand Total computed from flagged fees; direct set refused | AC-US-DUE-002-01…03 |
| TST-DUE-004 | Seller bank details encrypted and gated; alternative collection address stored | AC-US-DUE-003-01…03 |
| TST-DUE-005 | OCR returns suggestions with confidence; nothing persisted until accepted | AC-US-DUE-004-01…03 |
| TST-DUE-006 | Pay guards list every unmet item; promotion is atomic and refuses an unpaid due-in | AC-US-DUE-005-01…05 |
| TST-DUE-007 | Worklist grouping, overdue flag, balances and cancellation exclusion | AC-US-DUE-006-01…03 |
| TST-DUE-008 | SMS dispatch from a named template is sent and audited | AC-US-DUE-006-04 |
| TST-DUE-009 | Status model: five statuses, paid as an orthogonal flag, cancel without reason refused | AC-US-DUE-006-06, FR-DUE-015, FR-DUE-016 |
| TST-DUE-010 | 120-day funding deadline computed for external funders, own cash excluded, overdue flagged | AC-US-DUE-006-05 |
| TST-DUE-011 | MOT history stored from lookup, retained independently, and an appended test coexists by source | AC-US-DUE-006-08, -09 |
| TST-DUE-012 | MOT expiry derives from the most recent test and cannot be set independently | AC-US-DUE-006-10 |
| TST-DUE-013 | Purchase date may predate entry, is refused in the future, and carries unchanged to the vehicle | AC-US-NEWIN-009-05, FR-DUE-024 |
| TST-NEWIN-001 | Promotion creates vehicle and Valeting task; Auction In sets arrival and location atomically | AC-US-NEWIN-002-01, -02, -04 |
| TST-NEWIN-002 | Purchase-to-arrival days derived; missing dates excluded from the average | AC-US-NEWIN-002-03 |
| TST-NEWIN-003 | Brand grid and model-family grouping come from reference data, not a hard-coded list | AC-US-NEWIN-001-01, -02 |
| TST-NEWIN-004 | Tab visibility is privilege-driven and a hidden tab's API is refused | AC-US-NEWIN-001-03 |
| TST-NEWIN-005 | Multi-page document upload, category ordering, gated download, survives sale | AC-US-NEWIN-004-01…03 |
| TST-NEWIN-006 | Modification log shows field, old, new, actor and timestamp | AC-US-NEWIN-002-01 |
| TST-NEWIN-007 | Deal quote arithmetic: 15697 @ 11.90% gives 515.62 / 407.59 / 343.38; versioned and disclaimer-bearing | AC-US-NEWIN-005-01…05 |
| TST-NEWIN-008 | MPI deadline is 48 working hours excluding weekends from actual arrival | AC-US-NEWIN-006-01, -02 |
| TST-NEWIN-009 | Inspection completion refused outside the tablet workflow; immutable; separate odometer | AC-US-NEWIN-006-03…06 |
| TST-NEWIN-010 | New In grouping by location with counts; free-text location rejected | AC-US-NEWIN-003-01, -02 |
| TST-NEWIN-011 | Tyre map: four corners x three thirds in mm, independent run-flat flags, separate front/rear sizes | AC-US-NEWIN-006-03, FR-NEWIN-018 |
| TST-NEWIN-012 | Service history ordered and a decreasing mileage entry refused | AC-US-NEWIN-007-01 |
| TST-NEWIN-013 | Task categories from department-grouped reference data; tablet and admin see the same tasks | AC-US-NEWIN-007-02, -03 |
| TST-NEWIN-014 | Purchase document pack: categories ordered, read-only after delivery, missing document recorded as a gap | AC-US-NEWIN-004-04…06 |
| TST-NEWIN-015 | Fault entries attributed; task derived from fault not duplicated; parts ordering refused before sign-off | AC-US-NEWIN-008-01, -02 |
| TST-NEWIN-016 | Part lines linked to tasks with own states; workshop-ready only when all parts received or none needed | AC-US-NEWIN-008-03, -04, -05 |
| TST-NEWIN-017 | Move to workshop refused before the parts gate, naming outstanding tasks; override recorded, audited and reportable | AC-US-NEWIN-008-04, -06 |
| TST-NEWIN-018 | Ready for stock derived from MPI + HC + all signed-off tasks; on-site date set once and immutable | AC-US-NEWIN-009-01, -02, -03 |
| TST-NEWIN-019 | Purchase-to-on-site cycle time reported in days, excluding vehicles missing either date | AC-US-NEWIN-009-04, -05 |
| TST-NEWIN-020 | Parts cost per vehicle and task; return with supplier credit nets to zero; non-returnable cost stays as unrecovered; cancelling never deletes cost | AC-US-NEWIN-008-07, -08 |
| TST-NEWIN-021 | Readiness is a hard gate on In Stock; override requires approving manager and written reason; overridden vehicle marked and reported | AC-US-NEWIN-009-06…08 |
| TST-LOG-001 | Worklist groups by location then status; indicators derived from inspection records; API refused without permission | AC-US-LOG-001-01…03 |
| TST-LOG-002 | Logistics status and vehicle lifecycle status are independent | AC-US-LOG-003-01 |
| TST-LOG-003 | Manual move records from/to/actor/time and appends history; Move To never moves the car; new routes need no code change | AC-US-LOG-002-01…03 |
| TST-LOG-004 | In Transit carries origin, destination, driver and departure; stalled beyond the configured maximum | AC-US-LOG-004-01, -02 |
| TST-LOG-005 | No driver assignment means no automatic location change is accepted | AC-US-LOG-005-01 |
| TST-LOG-006 | Dwell period suppresses brief excursions; accuracy floor rejects poor fixes; source and evidence stored | AC-US-LOG-005-02…05 |
| TST-LOG-007 | Only boundary events are retained; no raw location trail is persisted | AC-US-LOG-005-05 |
| TST-LOG-008 | MOT expiry threshold is configured and lapsed differs from soon-to-expire; open tasks visible on the row | AC-US-LOG-003-02, -03 |
| TST-LOG-009 | MOT movement records departure and return, and a completed test can be appended | AC-US-LOG-004-03 |
| TST-LOG-010 | Transporter manifest: capacity enforced, one active trip per vehicle, per-stop unloading resolves each car, removal after departure needs a reason | AC-US-LOG-006-01…05 |
| TST-LOG-011 | Job created with one vehicle, direction, destination and drop-offs; driver/date retained; no-driver jobs listed; odometer and damage at start, photo at arrival | AC-US-LOG-007-01, -02 |
| TST-LOG-012 | Job state follows driver events only; a stale reading shows its age and never moves a vehicle | AC-US-LOG-008-01, -02 |
| TST-LOG-013 | Driving-time allowance = estimate + % + fixed minutes; stops excluded; excess recorded as overtime | AC-US-LOG-009-01 |
| TST-LOG-014 | Arrival joins the site appraisal queue; outcome accepted/with issues/rejected with individual damages | AC-US-LOG-010-01 |
| TST-LOG-015 | Yard position is an append-only attributed log; previous position retained; stock check distinct from a move | AC-US-LOG-011-01 |
| TST-LOG-016 | Bodywork price requires approval before work; per-vehicle history records sent, priced, approved | AC-US-LOG-012-01 |
| TST-LOG-017 | Weekly shifts total hours per driver; copy-previous-week and print produce the same figures | AC-US-LOG-013-01 |
| TST-LOG-018 | App-access role and first-sign-in code issued; admin can preview as a role without changing own permissions; media retention deletes media only | AC-US-LOG-014-01, -02 |
| TST-BOOK-001 | Booking takes payment and reserves in one transaction; a failed payment creates no reservation; expiry releases to the prior status | AC-US-BOOK-001-01, -02, -04 |
| TST-BOOK-002 | Category and advert-source reference data are grouped and editable without a release | AC-US-BOOK-002-01, -02 |
| TST-BOOK-003 | Confirmation and attendance are independent attributed flags; SMS sends recorded; sale conversion counted | AC-US-BOOK-003-01…03 |
| TST-BOOK-004 | Diary is one list filtered by configurable presets; grouped with counts; off-site rendered distinctly; own-appointment filter | AC-US-BOOK-004-01…04 |
| TST-BOOK-005 | PX lookup, condition form, provisional STC retained beside final value, AutoTrader/WBAC as reference only, anomaly flags surfaced | AC-US-BOOK-005-01…04 |
| TST-BOOK-006 | Accepted PX becomes a vehicle with a cost row; value is one deduction line on the deal; unaccepted PX creates neither; SOR is not owned stock | AC-US-BOOK-006-01…04 |
| TST-BOOK-007 | Two simultaneous reservations yield one PRIMARY and one 409 naming the existing holder; the guard is now scoped to the primary slot (ADR-055) | AC-US-BOOK-001-03 |
| TST-BOOK-008 | Viewing booking takes no hold and does not block another viewing; a second reservation is refused without acknowledgement and created as SECONDARY with it | AC-US-BOOK-007-01, AC-US-BOOK-007-02, AC-US-BOOK-007-03 |
| TST-CRM-001 | Lead intake from a marketplace channel creates one lead; the same provider reference twice creates one lead | AC-US-CRM-001-01, AC-US-CRM-001-02, AC-US-CRM-001-03 |
| TST-CRM-002 | Unmatched lead matches automatically when the vehicle enters stock | AC-US-CRM-002-01 |
| TST-CRM-003 | Weighted routing: AutoTrader and eBay lead do not queue behind each other; round-robin within a band balances | AC-US-CRM-003-01, AC-US-CRM-003-02 |
| TST-CRM-004 | Controller team scoping refuses cross-team read; manager reassignment records actor, previous owner and reason | AC-US-CRM-004-01, AC-US-CRM-004-02 |
| TST-CRM-005 | Customer match by phone+email links, by name alone does not; unverified profile created when detail is insufficient | AC-US-CRM-005-01, AC-US-CRM-005-02, AC-US-CRM-005-03 |
| TST-CRM-006 | Customer sees all interested vehicles; two viewings on one vehicle both accepted and vehicle stays sellable | AC-US-CRM-006-01, AC-US-CRM-006-02 |
| TST-CRM-007 | Cross-channel conversation timeline ordered correctly; messages absent (not null) without permission | AC-US-CRM-007-01, AC-US-CRM-007-02 |
| TST-CRM-008 | AI summary and likelihood returned as advisory with model and version; status, owner and price unchanged | AC-US-CRM-008-01, AC-US-CRM-008-02 |
| TST-CRM-009 | Invoice from lead pre-populates customer and records originating lead; PX carried from booking | AC-US-CRM-009-01, AC-US-CRM-009-02 |
| TST-CRM-010 | Vehicle tabs gated by capability; Docs Log immutable after handover; T/K Log entries attributed | AC-US-CRM-010-01, AC-US-CRM-010-02, AC-US-CRM-010-03 |
| TST-CRM-011 | Price change records old, new, delta, actor and timestamp with derived total; over-threshold reduction held pending | AC-US-CRM-011-01, AC-US-CRM-011-02 |
| TST-CRM-012 | Sold funded car appears as a settlement above other rows; warning at threshold and overdue past 120 days; settlement creates no vehicle or purchase | AC-US-CRM-012-01, AC-US-CRM-012-02, AC-US-CRM-012-03 |
| TST-CRM-013 | Channel stale flag raised when last successful fetch exceeds the configured interval | AC-US-CRM-013-01 |
| TST-JOB-001 | Viewing creates a job due the day before with a derived reason; no job when already at the sales site; due date follows a moved appointment | AC-US-JOB-001-01, AC-US-JOB-001-02, AC-US-JOB-001-03 |
| TST-JOB-002 | Parts gate creates a workshop job; no job when already at the workshop; MOT creates a job before its slot | AC-US-JOB-002-01, AC-US-JOB-002-02, AC-US-JOB-002-03 |
| TST-JOB-003 | One open job per vehicle per destination; a second trigger updates rather than duplicates; concurrent triggers yield one | AC-US-JOB-003-01, AC-US-JOB-003-02, AC-US-JOB-003-03 |
| TST-JOB-004 | At risk before the warning point, overdue past due, salesperson notified for a viewing job | AC-US-JOB-004-01, AC-US-JOB-004-02, AC-US-JOB-004-03 |
| TST-JOB-005 | Cancellation keeps the job in history; a started job becomes abandoned requiring a decision | AC-US-JOB-005-01, AC-US-JOB-005-02 |
| TST-JOB-006 | Job reason is derived from the trigger and cannot be typed | AC-US-JOB-006-01 |
| TST-MOB-001 | Job list in time order; offline cached list; queued event sent once on reconnect | AC-US-MOB-001-01, AC-US-MOB-001-02, AC-US-MOB-001-03 |
| TST-MOB-002 | Queued never shown as sent; stale queued event raises a conflict instead of overwriting | AC-US-MOB-002-01, AC-US-MOB-002-02 |
| TST-MOB-003 | Manual location correction attributed with both locations; recorded as manual not boundary; no capture without an active job | AC-US-MOB-003-01, AC-US-MOB-003-02, AC-US-MOB-003-03 |
| TST-MOB-004 | Parts-ready task can start; partial parts blocks with count; fault creates a note not a task | AC-US-MOB-004-01, AC-US-MOB-004-02, AC-US-MOB-004-03 |
| TST-MOB-005 | All four MPI item kinds usable; tyre colours derived not stored; API refuses without the capability | AC-US-MOB-005-01, AC-US-MOB-005-02, AC-US-MOB-005-03 |
| TST-MOB-006 | Failed push does not block; muted type sends nothing | AC-US-MOB-006-01, AC-US-MOB-006-02 |
| TST-MET-001 | Operations tiles shown with period; identical figures on a repeat request | AC-US-MET-001-01, AC-US-MET-001-02 |
| TST-MET-002 | Gross profit from the VAT model differs from a subtraction; cash tile labelled; money tiles absent without capability | AC-US-MET-002-01, AC-US-MET-002-02, AC-US-MET-002-03 |
| TST-MET-003 | Drill-through count equals the tile; export honours field gating | AC-US-MET-003-01, AC-US-MET-003-02 |
| TST-MET-004 | Today live, history from the summary with a refresh time; no-data distinct from zero; one slow metric does not block the board | AC-US-MET-004-01, AC-US-MET-004-02, AC-US-MET-004-03 |
| TST-PAY-001 | Balance shows every deduction as a line; PX uses its agreed value; unapproved discount keeps the invoice blocked; no £99 line without a deposit | AC-US-PAY-001-01, AC-US-PAY-001-02, AC-US-PAY-001-03, AC-US-PAY-001-04 |
| TST-PAY-002 | Cash and transfer on one deal reach zero; transfer without a reference cannot settle; overpayment recorded not refused | AC-US-PAY-002-01, AC-US-PAY-002-02, AC-US-PAY-002-03 |
| TST-PAY-003 | Invoice refused with 422 naming the outstanding amount; issued at zero; permitted on overpayment with the excess noted | AC-US-PAY-003-01, AC-US-PAY-003-02, AC-US-PAY-003-03 |
| TST-PAY-004 | Second PX refused; deposit deducted once; issued invoice immutable | AC-US-PAY-004-01, AC-US-PAY-004-02, AC-US-PAY-004-03 |
| TST-PAY-005 | Sold car with an outstanding balance appears on the un-invoiced worklist | AC-US-PAY-005-01 |
| TST-JOB-007 | Viewing creates an immediate job to the configured viewing site; no job when already there; follows configuration not a name | AC-US-JOB-007-01, AC-US-JOB-007-02, AC-US-JOB-007-03 |
| TST-NEWIN-010 | Parts order refused without the capability; initiator recorded; order without an initiator refused | AC-US-NEWIN-010-01, AC-US-NEWIN-010-02, AC-US-NEWIN-010-03 |
| TST-BOOK-009 | Category picker renders five groups in configured order, never alphabetical | AC-US-BOOK-008-01, AC-US-BOOK-008-02 |
| TST-BOOK-010 | Closed diary entry stays visible and greyed; sold vehicle shows a status pill on the row | AC-US-BOOK-009-01, AC-US-BOOK-009-02 |
| TST-BOOK-011 | Arrival sets the location and there is no second on-site flag to diverge | AC-US-BOOK-010-01, AC-US-BOOK-010-02 |
| TST-BOOK-012 | Car-side entry saves with no customer; date-only entry sorts to the start of its day | AC-US-BOOK-011-01, AC-US-BOOK-011-02 |
| TST-BOOK-013 | User filter narrows independently of the preset; the preset narrows and the category grouping survives inside it | AC-US-BOOK-012-01, AC-US-BOOK-012-02 |
| TST-BOOK-014 | PX list groups by month with a count; a PX survives its booking being cancelled; outcome is derived from the vehicle | AC-US-BOOK-013-01, AC-US-BOOK-013-02, AC-US-BOOK-013-03 |
| TST-BOOK-015 | An attention flag carries icon and text, not colour alone | AC-US-BOOK-014-01 |
| TST-BOOK-016 | VRM plus `+` fetches an unknown vehicle and opens evaluation; all questions captured; MOT history ordered with flags; specification shown | AC-US-BOOK-015-01, AC-US-BOOK-015-02, AC-US-BOOK-015-03, AC-US-BOOK-015-04, AC-US-BOOK-015-05 |
| TST-BOOK-017 | PX field change logged with old, new, actor and timestamp; the log is read-only | AC-US-BOOK-016-01, AC-US-BOOK-016-02 |
| TST-BOOK-018 | Several PXs on one booking; a PX with no booking is saved and listed | AC-US-BOOK-017-01, AC-US-BOOK-017-02 |
| TST-BOOK-019 | Notes attributed and chronological; confirmation stores flag, actor and timestamp | AC-US-BOOK-018-01, AC-US-BOOK-018-02 |
| TST-CRM-014 | Three reservations hold positions 1–3; declining at 1 promotes 2; positions stay contiguous; manager sees the queue; an edited booking keeps its original timestamp ordering | AC-US-CRM-014-01, AC-US-CRM-014-02, AC-US-CRM-014-03, AC-US-CRM-014-04, AC-US-CRM-014-05 |
| TST-CRM-015 | Refund initiated through Stripe on release; remaining customers notified; a failed refund does not undo the promotion | AC-US-CRM-015-01, AC-US-CRM-015-02, AC-US-CRM-015-03 |
| TST-CRM-016 | Moving an appointment date leaves queue position unchanged; the change is attributed | AC-US-CRM-016-01, AC-US-CRM-016-02 |
| TST-CRM-017 | Temperature is one of three values with actor; AI score never sets it; HOT to COLD needs a reason | AC-US-CRM-017-01, AC-US-CRM-017-02, AC-US-CRM-017-03 |
| TST-CRM-018 | Promotion starts a fresh 2-day window from the offer; original timestamp preserved; no response expires and promotes the next | AC-US-CRM-018-01, AC-US-CRM-018-02, AC-US-CRM-018-03 |
| TST-CRM-019 | Manager deadline extension records the new deadline and reason | AC-US-CRM-019-01 |
| TST-CRM-020 | Full £99 refund with no deduction; double submission yields one transaction; unconfirmed is not refunded; refunded booking retained | AC-US-CRM-020-01, AC-US-CRM-020-02, AC-US-CRM-020-03, AC-US-CRM-020-04 |
| TST-CRM-021 | Rejoin requires a new booking and payment and lands at the back; prior priority not restored | AC-US-CRM-021-01, AC-US-CRM-021-02 |
| TST-CRM-022 | Bank-transfer £99 refused through Stripe; non-Stripe refund recorded with authorisation | AC-US-CRM-022-01, AC-US-CRM-022-02 |
| TST-CRM-023 | SMS for urgency, email for record; preferences honoured; delivery recorded; salesperson alerted | AC-US-CRM-023-01, AC-US-CRM-023-02, AC-US-CRM-023-03, AC-US-CRM-023-04 |
| TST-CRM-024 | All declined or expired returns the car to In Stock; a proceeding customer moves to the deal process | AC-US-CRM-024-01, AC-US-CRM-024-02 |
| TST-CRM-025 | Manager reorder audited with prior order and reason; salesperson refused; queue history visible; date moves leave positions unchanged | AC-US-CRM-025-01, AC-US-CRM-025-02, AC-US-CRM-025-03, AC-US-CRM-025-04 |
| TST-CRM-026 | Sale reviews each outstanding booking individually; no automatic refund without terms and payment check; full history preserved | AC-US-CRM-026-01, AC-US-CRM-026-02, AC-US-CRM-026-03 |
| TST-CRM-027 | Hot leads highlighted to managers; no queue position changes as a result | AC-US-CRM-027-01, AC-US-CRM-027-02 |
| TST-CRM-028 | Provider ingestion stores the confirmed message body with its channel and external id; a truncated or reference-only body is labelled; an absent field stays absent | AC-US-CRM-028-01, AC-US-CRM-028-02, AC-US-CRM-028-03 |
| TST-CRM-029 | Provider score and signals stored with retrieval time; provider and CARGEM scores never overwrite or average; temperature unchanged by either | AC-US-CRM-029-01, AC-US-CRM-029-02, AC-US-CRM-029-03 |
| TST-CRM-030 | Nudge raised after the configured silence; satisfied only by a recorded interaction; closed and do-not-contact leads behave as specified | AC-US-CRM-030-01, AC-US-CRM-030-02, AC-US-CRM-030-03 |
| TST-CRM-031 | Lost lead leaves the board but is retained with reason, date and expressed preferences only; an absent preference is not guessed; a closed window stops matching until reactivated | AC-US-CRM-031-01, AC-US-CRM-031-02, AC-US-CRM-031-03 |
| TST-CRM-032 | New stock matched to retained preferences with mandatory criteria enforced; owner notified, customer never contacted; re-run produces no duplicate; suppressed match needs an authorised override | AC-US-CRM-032-01, AC-US-CRM-032-02, AC-US-CRM-032-03, AC-US-CRM-032-04 |
| TST-CRM-033 | Phone or email match reuses the profile; ambiguous match enters review with no auto-merge; merge is audited and both histories survive | AC-US-CRM-033-01, AC-US-CRM-033-02, AC-US-CRM-033-03 |
| TST-CRM-034 | A known number shows customer, owner and history; an unknown number creates nothing; claiming a call records the claimant and establishes ownership | AC-US-CRM-034-01, AC-US-CRM-034-02, AC-US-CRM-034-03 |
| TST-CRM-035 | Recording reference stored without audio; opening requires the capability and is audited without the URL; an unlawful link omits the reference only | AC-US-CRM-035-01, AC-US-CRM-035-02, AC-US-CRM-035-03 |
| TST-CRM-036 | Advert metrics stored per vehicle and period with retrieval time; an unavailable metric renders as unavailable, not zero | AC-US-CRM-036-01, AC-US-CRM-036-02 |
| TST-CRM-037 | A walk-in creates a WALK_IN customer and a visit; a known customer is reused with its original source unchanged | AC-US-CRM-037-01, AC-US-CRM-037-02 |
| TST-CRM-038 | A Controller with the performance grant sees counts only; without it the report is refused and no customer data leaks | AC-US-CRM-038-01, AC-US-CRM-038-02 |
| TST-CRM-039 | A reserved vehicle carries a marker on every lead; a viewing without deposit is labelled Viewing | AC-US-CRM-039-01, AC-US-CRM-039-02 |
| TST-CRM-040 | A second viewing inside the configured interval is refused with the conflicting date; the first is unchanged | AC-US-CRM-040-01 |
| TST-CRM-041 | The summary shows request, vehicle, interactions and next action; the underlying messages remain readable | AC-US-CRM-041-01 |
| TST-CRM-042 | One conversion trigger creates one linked deal; a second trigger creates nothing and the lead history survives | AC-US-CRM-042-01, AC-US-CRM-042-02 |
| TST-CRM-043 | Vehicle report returns leads, unique customers, viewings, reservations, deposits and outcomes per vehicle, and flags multi-lead vehicles | AC-US-CRM-043-01 |
| TST-CRM-044 | Dashboard cards, tasks and pipeline totals equal the manager report for the same scope and period | AC-US-CRM-044-01 |
| TST-CRM-045 | Weighted cursor assigns per rule and skips unavailable staff without losing their turn; no eligible staff leaves the lead unassigned and alerts | AC-US-CRM-045-01, AC-US-CRM-045-02 |
| TST-CRM-046 | An unsplittable name is preserved verbatim in full_name with no guessed components | AC-US-CRM-046-01 |
| TST-CRM-047 | A customer is visible across sites of one dealership and refused from another; missing dealership context is refused | AC-US-CRM-047-01, AC-US-CRM-047-02 |
| TST-CRM-048 | A can read B's customer but cannot take or reassign B's lead; manager/controller reassign records previous/new owner, actor, reason | AC-US-CRM-048-01, AC-US-CRM-048-02 |
| TST-CRM-049 | Reception books and moves a viewing with an audit trail; lead create/assign is refused | AC-US-CRM-049-01, AC-US-CRM-049-02 |
| TST-CRM-050 | Assignment mode toggles; manual works; auto refuses without an algorithm; no cross-dealership or inactive assignment | AC-US-CRM-050-01, AC-US-CRM-050-02 |
| TST-CRM-051 | `SalesReportTest`: aggregates equal the underlying rows and the drill-down totals; reassignment and outcome attribution; 24-hour inactivity; London month boundaries; filters; pagination; invalid filters; permissions; dealership isolation. `crm.spec.ts`: charts, filters, drill-down, print | AC-US-CRM-051-01, AC-US-CRM-051-02, AC-US-CRM-051-03 |
| TST-TEN-001 | Every endpoint and background job is dealership-scoped; a context-free query is refused | AC-US-TEN-001-01, AC-US-TEN-001-02 |
| TST-TEN-002 | Cross-dealership grant records reason/grantor/expiry and is audited; no grant means refusal | AC-US-TEN-002-01, AC-US-TEN-002-02 |
| TST-UAM-001 | Controller grants match MD-02; cash, user creation and role changes are refused | AC-US-UAM-001-01 |
| TST-UAM-002 | Receptionist can create a customer and book a viewing; lead creation and assignment are refused | AC-US-UAM-002-01 |
| TST-CHAT-001 | `ChatTest`: private conversation found or created once per pair; people list and search; `ChatSecurityTest`: other dealership refused (404, empty lists) | AC-US-CHAT-001-01, AC-US-CHAT-001-02, AC-US-CHAT-001-03 |
| TST-CHAT-002 | `ChatTest`: unread counts, read position and Read status, ordering by activity, paging with before/after, idempotent client id, concurrent sends | AC-US-CHAT-002-01, AC-US-CHAT-002-02, AC-US-CHAT-002-03, AC-US-CHAT-002-04 |
| TST-CHAT-003 | `ChatSecurityTest`: the three roles create groups; Sales Executive and Receptionist refused | AC-US-CHAT-003-01, AC-US-CHAT-003-02 |
| TST-CHAT-004 | `ChatTest`: managers add, remove, rename; non-managers and outsiders refused; removed member sends and receives nothing new; history and audit rows | AC-US-CHAT-004-01, AC-US-CHAT-004-02, AC-US-CHAT-004-03 |
| TST-CHAT-005 | `ChatTest`: no delete or edit endpoint; database refuses UPDATE and DELETE; messages by day; nightly archive keeps every message | AC-US-CHAT-005-01, AC-US-CHAT-005-02, AC-US-CHAT-005-03 |
| TST-CHAT-007 | `ChatAttachmentTest`: send with files (images re-encoded, idempotent by `clientId`), wrong type, too many and too large refused with nothing stored; outsider and other dealership refused; openings audited; `chat.spec.ts` attaches a compressed photo | AC-US-CHAT-007-01, AC-US-CHAT-007-02, AC-US-CHAT-007-03 |
| TST-CHAT-006 | `ChatSecurityTest`: monitoring for `chat.monitor` only, audited, read-only; Sales Manager and Controller refused; `chat.spec.ts` browser journey | AC-US-CHAT-006-01, AC-US-CHAT-006-02, AC-US-CHAT-006-03 |
| TST-CDIR-001 | `CustomerDirectoryTest`: list contents, source filter, search, sort and page limits, 403 for other roles, other dealership empty; `PermissionMatrixTest.directoryHolders`; `e2e/customers.spec.ts`: Sales Manager filters and opens a customer (Assigned to shown), Sales Executive has no menu | AC-US-CDIR-001-01, AC-US-CDIR-001-02, AC-US-CDIR-001-03, AC-US-CDIR-001-04 |
| TST-PAY-006 | £99 then a separate £401; total displays £500; transactions distinct; a second £401 refused | AC-US-PAY-006-01, AC-US-PAY-006-02, AC-US-PAY-006-03, AC-US-PAY-006-04 |
| TST-PAY-007 | £401 not refunded on release; £99 per its own terms; £401 refund refused without override | AC-US-PAY-007-01, AC-US-PAY-007-02, AC-US-PAY-007-03 |
| TST-PAY-008 | Settled £401 generates and emails the order form and moves to DEPOSIT; outstanding form on the worklist | AC-US-PAY-008-01, AC-US-PAY-008-02 |
| TST-PAY-009 | Full payment from DEPOSIT goes SOLD and links history; SOLD excluded from selection; cancellation keeps history | AC-US-PAY-009-01, AC-US-PAY-009-02, AC-US-PAY-009-03 |
| TST-DOC-001 | All template attributes settable; edit creates a new version with actor and effective date | AC-US-DOC-001-01, AC-US-DOC-001-02 |
| TST-DOC-002 | Issued document keeps its version after a template edit; generation, send, delivery, acknowledgement, return recorded | AC-US-DOC-002-01, AC-US-DOC-002-02 |
| TST-DOC-003 | Signature refused without evidence; refused without documents.acknowledge | AC-US-DOC-003-01, AC-US-DOC-003-02 |
| TST-DOC-004 | Distance sale includes the cancellation document; on-site does not; one invoice layout only | AC-US-DOC-004-01, AC-US-DOC-004-02, AC-US-DOC-004-03 |
| TST-DOC-005 | Informational does not block; mandatory blocks its transition; failed send visible and retryable | AC-US-DOC-005-01, AC-US-DOC-005-02, AC-US-DOC-005-03 |
| TST-DOC-006 | IDD issued from the current version and frozen; email carries a link, no attachment; copy-link delivery recorded; expired, revoked and unknown tokens give one identical response; re-send revokes the old link | AC-US-DOC-006-01, AC-US-DOC-006-02, AC-US-DOC-006-03, AC-US-DOC-006-04 |
| TST-DOC-007 | Acknowledge refused without consent; evidence row has version, hash, consent text, IP, user agent, time; audit in the same transaction; no UPDATE/DELETE on acknowledgements; lead and profile show Acknowledged; printable after acknowledgement | AC-US-DOC-007-01, AC-US-DOC-007-02, AC-US-DOC-007-03, AC-US-DOC-007-04 |
| TST-DOC-008 | Finance status change refused with IDD_NOT_ACKNOWLEDGED without consent; allowed and linked to the acknowledgement with it; Approved and Declined propose a message and send nothing | AC-US-DOC-008-01, AC-US-DOC-008-02, AC-US-DOC-008-03 |
| TST-DOC-009 | Unknown placeholder refused on save; save creates an immutable version; missing or mistyped staff field refused on preview and send naming the field; markup in a value is escaped; sent message keeps frozen text after an edit | AC-US-DOC-009-01, AC-US-DOC-009-02, AC-US-DOC-009-03, AC-US-DOC-009-04, AC-US-DOC-009-05 |
| TST-DOC-010 | Sign with consent records evidence and moves to Signed; signed copy on the customer; sign refused for a non-signature document | AC-US-DOC-010-01, AC-US-DOC-010-02, AC-US-DOC-010-03 |
| TST-DOC-011 | Upload page lists requested items; non-JPEG/PNG/PDF bytes and over-size refused; photo re-encoded without EXIF; reject returns the item to Requested with a reason, accept marks Accepted; every step audited without contents | AC-US-DOC-011-01, AC-US-DOC-011-02, AC-US-DOC-011-03, AC-US-DOC-011-04, AC-US-DOC-011-05 |
| TST-DOC-012 | Profile repository lists everything across leads; uploads 403 without the capability; file view audited and sent as attachment with no-store and nosniff | AC-US-DOC-012-01, AC-US-DOC-012-02, AC-US-DOC-012-03 |
| TST-SET-001 | One rate each per tenant; every module reads the central setting | AC-US-SET-001-01, AC-US-SET-001-02 |
| TST-SET-002 | New rate applies forward; completed transaction unchanged; rate change audited; refused without capability | AC-US-SET-002-01, AC-US-SET-002-02, AC-US-SET-002-03, AC-US-SET-002-04 |
| TST-SET-003 | Unset required setting fails loudly; margin rate stored but unused | AC-US-SET-003-01, AC-US-SET-003-02 |
| TST-ACT-001 | Reminder fires 10 minutes before; works with no external account; activity linked to lead, deal and user | AC-US-ACT-001-01, AC-US-ACT-001-02, AC-US-ACT-001-03 |
| TST-ACT-002 | Overdue shown; completed and cancelled retained with actor and timestamp | AC-US-ACT-002-01, AC-US-ACT-002-02 |
| TST-PIPE-001 | Lead move persisted with history and audit; unauthorised destination refused | AC-US-PIPE-001-01, AC-US-PIPE-001-02 |
| TST-PIPE-002 | Deal move persists with full history; restricted stage needs the selling capability | AC-US-PIPE-002-01, AC-US-PIPE-002-02 |
| TST-PIPE-003 | Dragging a lead creates no deal and deletes nothing; temperature unchanged | AC-US-PIPE-003-01, AC-US-PIPE-003-02 |
| TST-PIPE-004 | Refused move reverts the card, shows a message, writes no audit | AC-US-PIPE-004-01, AC-US-PIPE-004-02 |
| TST-PIPE-005 | Every stage transition reachable by keyboard | AC-US-PIPE-005-01 |
| TST-PIPE-006 | Temperature unchanged by a stage move | AC-US-PIPE-006-01 |
| TST-CFG-001 | Pre-set items can be renamed, reordered and deactivated with no delete; new items add alongside; deactivated types keep their records; refused without crm.configure | AC-US-CFG-001-01, AC-US-CFG-001-02, AC-US-CFG-001-03, AC-US-CFG-001-04 |
| TST-CFG-002 | All field attributes captured; required blocks the save; important does not; a type change with data is refused | AC-US-CFG-002-01, AC-US-CFG-002-02, AC-US-CFG-002-03, AC-US-CFG-002-04 |
| TST-CFG-003 | Weighted value derived from stage probability; stale flag carries text and icon; reorder warns and preserves historical order | AC-US-CFG-003-01, AC-US-CFG-003-02, AC-US-CFG-003-03 |
| TST-CFG-004 | A stage with open deals cannot be deactivated and the deals are named; an empty stage deactivates and history still reports it | AC-US-CFG-004-01, AC-US-CFG-004-02 |
| TST-CFG-005 | A lost reason is required; reason and optional comment recorded and reportable; free-form disallowed confines to the picker | AC-US-CFG-005-01, AC-US-CFG-005-02, AC-US-CFG-005-03 |
| TST-CFG-006 | Label colours come from the palette; labels affect neither stage nor temperature nor ordering | AC-US-CFG-006-01, AC-US-CFG-006-02 |
| TST-CFG-007 | ALL and ANY filter groups work and can be saved; shared visibility differs from private; filtering is server-side with bound parameters | AC-US-CFG-007-01, AC-US-CFG-007-02, AC-US-CFG-007-03 |
| TST-CFG-008 | History is one filterable timeline; a grouped change expands with a count; it is a projection of change log and activities | AC-US-CFG-008-01, AC-US-CFG-008-02, AC-US-CFG-008-03 |
| TST-CFG-009 | An in-app email is stored against the deal as a conversation entry; mailbox and telephony are not offered | AC-US-CFG-009-01, AC-US-CFG-009-02 |
| TST-INT-001 | Every source converges on the ingestion service; the format is the adapter's concern; no provider SDK in CRM | AC-US-INT-001-01, AC-US-INT-001-02, AC-US-INT-001-03 |
| TST-INT-002 | One adapter failing leaves others working; a failure is queued with its payload and retryable; every item has a state. **For the mailbox (`INT-R-53`, 2026-12-31)** `MailboxReaderTest` and `GraphMailboxTest`: an email that the database or Microsoft refuses waits while the others go on, becomes a lead when the fault is over, and is put aside after three tries that count; a download that stops halfway ends | AC-US-INT-002-01, AC-US-INT-002-02, AC-US-INT-002-03 |
| TST-INT-003 | A connector cannot be enabled before its provider capability is recorded | AC-US-INT-003-01 |
| TST-INT-004 | Dashboard distinguishes attempted from successful, counters separate duplicates from failures, only relevant fields are shown | AC-US-INT-004-01, AC-US-INT-004-02, AC-US-INT-004-03 |
| TST-INT-005 | Credentials are never returned, shown only as presence; rotation and changes audited with no secret in the payload | AC-US-INT-005-01, AC-US-INT-005-02 |
| TST-INT-006 | Email ingested; incomplete retained for review; non-sales excluded not deleted; best-effort extraction; idempotent on message id. `EmailReadingTimeTest` (`INT-R-52`, 2026-12-31): no text, HTML or structure takes long to read, whichever sender it names | AC-US-INT-006-01, AC-US-INT-006-02, AC-US-INT-006-03, AC-US-INT-006-04, AC-US-INT-006-05 |
| TST-INT-007 | A duplicate delivery yields one lead; a repeat enquiry yields a new lead; source survives later contact | AC-US-INT-007-01, AC-US-INT-007-02, AC-US-INT-007-03 |
| TST-LEAD-001 | A lead holds several vehicles; a lead with no vehicle is retained; one enquiry with two cars is one lead | AC-US-LEAD-001-01, AC-US-LEAD-001-02, AC-US-LEAD-001-03 |
| TST-LEAD-002 | Vehicle matched by stock ID then VRM; history survives a sale; CRM creates no vehicle | AC-US-LEAD-002-01, AC-US-LEAD-002-02, AC-US-LEAD-002-03 |
| TST-LEAD-003 | Customer reused on email or phone; ambiguous match routed to review; empty fields filled but human values not overwritten | AC-US-LEAD-003-01, AC-US-LEAD-003-02, AC-US-LEAD-003-03 |
| TST-ASGN-001 | Hierarchy expressed through existing user, role and team structures | AC-US-ASGN-001-01 |
| TST-ASGN-002 | Bulk assign reports per item; history appended and never deleted; a mistaken bulk action is reversible | AC-US-ASGN-002-01, AC-US-ASGN-002-02, AC-US-ASGN-002-03 |
| TST-ASGN-003 | Salesperson sees only assigned leads; controller sees team scope; cross-scope identifiers are refused | AC-US-ASGN-003-01 |
| TST-STAGE-001 | Deletion requires migration with a count; a failed migration changes nothing; a retired stage still resolves in reports | AC-US-STAGE-001-01, AC-US-STAGE-001-02, AC-US-STAGE-001-03 |
| TST-STAGE-002 | Salesperson may add a stage between existing ones and cannot delete one | AC-US-STAGE-002-01 |
| TST-CONV-001 | Conversion preserves customer, vehicle, activity and communication history; vehicles explicitly selected; unselected vehicles remain on the lead | AC-US-CONV-001-01, AC-US-CONV-001-02, AC-US-CONV-001-03 |
| TST-CONV-002 | Selection offers only eligible vehicles; sold or reserved refused without a recorded exception; server-side validation blocks a crafted request | AC-US-CONV-002-01, AC-US-CONV-002-02, AC-US-CONV-002-03 |
| TST-CONV-003 | A second conversion is refused or linked to the existing deal | AC-US-CONV-003-01 |
| TST-CONV-004 | Deal vehicle rows carry their own snapshots; one live deal per vehicle; no vehicle_id on the header; totals derived | AC-US-CONV-004-01, AC-US-CONV-004-02, AC-US-CONV-004-03, AC-US-CONV-004-04 |
| TST-NAV-001 | CRM links into existing pages; a vehicle lists its leads; targets are permission-checked on arrival | AC-US-NAV-001-01, AC-US-NAV-001-02, AC-US-NAV-001-03 |
| TST-INT-008 | A mock connector creates a lead through the same path; it appears in the dashboard like a live connector | AC-US-INT-008-01, AC-US-INT-008-02 |
| TST-INT-009 | An incomplete readiness checklist blocks enabling and names the outstanding items | AC-US-INT-009-01, AC-US-INT-009-02 |
| TST-INT-010 | Switching mailbox provider changes the adapter only, with no CRM change | AC-US-INT-010-01 |
| TST-INT-011 | Seven sources in one mailbox are classified by source, and source is stored apart from channel | AC-US-INT-011-01, AC-US-INT-011-02 |
| TST-INT-012 | An unrecognised format is preserved, queued for review, and creates no lead | AC-US-INT-012-01 |
| TST-INT-013 | API and email copies of one Auto Trader enquiry yield one lead and one duplicate | AC-US-INT-013-01 |
| TST-INT-014 | A valid push creates one customer, lead and initial message; a known customer gains a new lead, not a second profile | AC-US-INT-014-01, AC-US-INT-014-02 |
| TST-INT-015 | Same `externalRef` and body replays the original result; a different body gives 409; no duplicate lead | AC-US-INT-015-01, AC-US-INT-015-02 |
| TST-INT-016 | Test keys are isolated from live data and send nothing; revoked or out-of-scope keys are refused and audited | AC-US-INT-016-01, AC-US-INT-016-02 |
| TST-STAGE-003 | Personal stage visible only to its author; team stage visible to the board; salesperson cannot delete; no approval required | AC-US-STAGE-003-01, AC-US-STAGE-003-02, AC-US-STAGE-003-03, AC-US-STAGE-003-04 |
| TST-CONV-005 | Each vehicle line carries its own invoice reference and tax point; the CRM shape is independent of accounting | AC-US-CONV-005-01, AC-US-CONV-005-02 |
| TST-VAT-001 | **Margin scheme, client example:** buy £10,000 no VAT, sell £12,000 → gross margin 2,000.00, VAT payable 333.33, net profit 1,666.67 | AC-US-VAT-001-01, AC-US-VAT-001-02, AC-US-VAT-001-03 |
| TST-VAT-002 | **Standard scheme, client example:** buy £10,000 + 2,000 VAT, sell £14,000 inc VAT → ex-VAT 11,666.67, output VAT 2,333.33, VAT payable 333.33, net profit 1,666.67 | AC-US-VAT-002-01, AC-US-VAT-002-02, AC-US-VAT-002-03, AC-US-VAT-002-04 |
| TST-VAT-003 | **Both schemes reconcile:** the same trade margin yields identical VAT payable and net profit; net profit also equals sale-ex-VAT minus purchase-ex-VAT | AC-US-VAT-003-01, AC-US-VAT-003-02 |
| TST-VAT-004 | Margin scheme VAT is **one sixth of the margin, never of the selling price**; applying 20% to the £12,000 sale price would give 2,400.00 and is refused | AC-US-VAT-004-01 |
| TST-VAT-005 | `gross_margin`, `vat_payable` and `net_profit` are three separate stored values and no report substitutes one for another | AC-US-VAT-004-02, AC-VAT-005-02 |
| TST-VAT-006 | Purchase VAT is not universally reclaimable: margin stock carries zero input VAT; a non-reclaimable fee's VAT stays in landed cost | AC-US-VAT-004-03, AC-VAT-006-02 |
| TST-VAT-007 | A completed sale keeps its rate and scheme after the global VAT setting changes; figures do not restate | AC-US-VAT-004-04 |
| TST-VAT-008 | Every value is scale 2 HALF_UP; rounding is applied per value, not by subtracting pre-rounded figures | AC-US-VAT-004-05 |
| TST-VAT-009 | Vehicle detail and profitability reports show VAT payable in its own column, separate from profit | AC-US-VAT-004-06 |

**Dealership isolation, as automated (`V22`, 2026-12-14).** `TST-TEN-001` is covered for every CRM, customer,
user-administration, recovery and partner-intake endpoint by `CrmDealershipIsolationTest` and
`IdentityDealershipIsolationTest` (tag `security`): a second dealership configured identically, the same role on
both sides, and every cross-dealership read or write answering `404` with nothing changed. `TenancyContractSchemaTest`
proves the database refuses cross-dealership rows, Hibernate scopes find-by-id and lazy loads, a missing scope finds
nothing, and every entity on a dealership table is scoped. `TenancyContractUpgradeTest` upgrades a populated `V21_1`
database. No background job exists yet; the first one must establish its dealership explicitly (`ADR-096`). The
same tests cover the cross-dealership half of `TST-CRM-047` and `TST-CRM-050`.

### 4.9 End-to-end journeys (Playwright)

| TST | Journey |
|---|---|
| TST-E2E-001 | Login → dashboard shows KPIs matching seeded data |
| TST-E2E-002 | Intake wizard → purchase line → submit → approve → arrival |
| TST-E2E-003 | Record inspection → preparation task with cost → complete → publish |
| TST-E2E-004 | Publish → reserve for customer → sell → deliver |
| TST-E2E-005 | Sales executive sees no cost, margin or minimum price anywhere (asserts network payloads) |
| TST-E2E-006 | Admin invites a user, assigns a role, revokes it and the user loses access |
| TST-E2E-007 | Document upload → restricted download denied for stock controller → allowed for manager |
| TST-E2E-008 | Report → export CSV → download succeeds; export button absent without permission |
| TST-E2E-009 | Edit conflict: a stale version shows the reload prompt and preserves the other user's change |

## 5. Concurrency test design

| Scenario | Technique | Assertion |
|---|---|---|
| Double sale | Two threads post a sale for the same vehicle using a `CountDownLatch` start barrier | Exactly one 201; one 409 `VEHICLE_ALREADY_SOLD`; `SELECT count(*) FROM sales WHERE cancelled_at IS NULL` = 1 |
| Double reservation | Two threads post reservations | One 201; one 409; one `ACTIVE` row |
| Concurrent transition | Two threads request `PUBLISHED` | One 200; one 409/412; one history row |
| Prep cost double post | Complete the same task twice concurrently | One cost row; landed cost increases once |
| Stock id allocation | 50 threads create vehicles | 50 distinct `stock_id` values, no gap-related failure |
| Role change during session use | Change roles then issue a request with the old session | 401 `SESSION_REVOKED` within the cache TTL |
| Reservation expiry job overlap | Invoke the job twice concurrently | Idempotent, no duplicate history |

Tests use a real PostgreSQL (not H2) because row locking and partial indexes are the mechanism under test.

## 6. Quality gates

| Gate | Threshold | Enforced |
|---|---|---|
| G1 Compilation and lint | Zero errors; warnings fail on `main` | CI |
| G2 Unit + integration tests | All pass; domain coverage ≥ 85%, frontend ≥ 70% | CI |
| G3 Permission matrix | 100% of endpoint/role pairs covered | CI (coverage assertion on the parameterised suite) |
| G4 Lifecycle coverage | 100% of `TR-` rows tested legal and forbidden | CI |
| G5 Field gating | Every gated key has a negative test per insufficient role | CI |
| G6 E2E | 8 journeys pass on Chromium; Firefox/WebKit nightly | CI |
| G7 Accessibility | Zero axe critical/serious on all routes | CI |
| G8 Security scan | No critical/high unfixed dependency or image vulnerability; ZAP no high | CI + staging |
| G9 Performance | NFR-001…005 met in staging | Pre-release |
| G10 Restore drill | Documented successful restore within RTO | Pre-release and quarterly |
| G11 Doc traceability | `doc-lint` passes: every FR has a story, story has AC, AC has a test | CI |
| G12 OpenAPI drift | Generated client matches committed client | CI |

The catalogue above contains 122 test identifiers: 15 auth, 14 RBAC, 15 lifecycle, 12 sales, 5 vehicle, 7 search, 11 file, 6 procurement, 5 dashboard, 9 report, 5 audit, 3 settings, 6 cross-cutting and 9 end-to-end.

A red gate blocks merge to `main`; a red G8–G10 blocks release.

## 7. Test environments

| Environment | Data | Purpose |
|---|---|---|
| CI ephemeral | Testcontainers + fixtures | Unit, integration, API, matrix, lifecycle |
| Local | Docker Compose + demo seed | Developer iteration, manual checks |
| Staging | Demo/anonymised seed, same schema as production | E2E, performance, ZAP, UAT |
| Production | Real | Smoke tests only: login, list, health, document denial |

Production smoke tests use a dedicated smoke user with minimal permissions and are run automatically after deploy; they never write business data.

## 8. Regression policy

1. Every fixed defect gets a test that fails without the fix and is linked in the PR.
2. The permission matrix and lifecycle suites are extended, never bypassed, when a role, endpoint, permission or transition is added.
3. Tests are not deleted to make a build pass. A flaky test is fixed, quarantined with a tracked issue, or removed only with a recorded reason.
4. Any change to `SECURITY_DESIGN`, `WORKFLOWS` or `API_SPECIFICATION` requires the corresponding suite update in the same pull request.

## 9. Flake management

- Zero tolerance for new flaky tests. CI records failures per test; a test failing twice in ten runs is quarantined and blocks the next release until fixed.
- No `Thread.sleep`. Use Awaitility with explicit conditions for async assertions.
- Time-dependent tests inject the fixed clock.
- E2E waits on user-visible state (locators), never on network idle alone.

## 10. UAT plan

| Session | Participants | Script | Evidence |
|---|---|---|---|
| UAT-1 Inventory intake | Stock Controller, Inventory Manager | Create 5 vehicles from a spreadsheet, attach documents, publish one | Completed checklist, signed script, defect log |
| UAT-2 Sales | Sales Executive, Sales Manager, Finance | Reserve, sell, deliver, cancel and resell; attempt a below-minimum sale | Signature on `MVP_ACCEPTANCE_CHECKLIST.md` |
| UAT-3 Administration | System Administrator, Director | Invite user, change roles, disable account, review audit | Signed evidence |
| UAT-4 Reporting | Director, Finance | Produce stock valuation and sold report, export, reconcile to a manual figure | Signed reconciliation sheet |
| UAT-5 Permission proof | Director, Sales Executive | Sales executive attempts to view cost via UI and DevTools; both fail | Screenshot + request log evidence |

Exit criteria: every `Must` checklist item ticked with evidence; no open severity-1 or severity-2 defect; all `Must` acceptance criteria demonstrated.

## 11. Defect severity

| Severity | Definition | Release impact |
|---|---|---|
| S1 | Data loss, security breach, double sale, privilege escalation | Blocks release, immediate fix |
| S2 | A `Must` feature broken, incorrect money/status, permission leak | Blocks release |
| S3 | `Should` feature broken, poor workaround | Fix before next release |
| S4 | Cosmetic, copy, minor UX | Backlog |
