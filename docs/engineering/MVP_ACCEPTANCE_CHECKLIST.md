# Cargem Inventory — MVP Acceptance Checklist

> **Owner:** Product & QA
> **Canonical artefacts:** go-live gate items, sign-off record, UAT scripts
> **Status:** Template — to be completed sign-off at MS-8
> **Last updated:** 2026-11-30
> **Related:** [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [TESTING_STRATEGY.md](./TESTING_STRATEGY.md) · [MVP_ACCEPTANCE_CHECKLIST.md](./MVP_ACCEPTANCE_CHECKLIST.md)

---

## 1. How to use this checklist

Every item requires **evidence**, not a tick of confidence. Evidence is a test identifier, a screenshot path, a signed UAT script, or a recorded command output. A release cannot proceed while any `Must` item is unchecked or any item lacks evidence.

Sign-off requires the Director (business acceptance), the Technical Lead (technical acceptance) and the System Administrator (operational readiness).

## 2. Functional acceptance

### 2.1 Authentication and account security

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-001 | A user can log in with email and password and receives a session cookie with `HttpOnly`, `Secure`, `SameSite=Lax` | TST-AUTH-001 | ☐ |
| AC-002 | Login failure is indistinguishable whether or not the email exists | TST-AUTH-002 | ☐ |
| AC-003 | Five failed attempts lock the account for 15 minutes and the event is audited | TST-AUTH-003 | ☐ |
| AC-004 | Per-IP login throttling returns 429 with `Retry-After` | TST-AUTH-004 | ☐ |
| AC-005 | Sessions expire after 30 min idle and 8 h absolute | TST-AUTH-006 | ☐ |
| AC-006 | The session id rotates on login and the old id is rejected | TST-AUTH-005 | ☐ |
| AC-007 | Logout destroys the server session and a replayed cookie returns 401 | TST-AUTH-007 | ☐ |
| AC-008 | Forgot-password returns 202 uniformly, sends one email, and invalidates earlier tokens | TST-AUTH-008 | ☐ |
| AC-009 | Reset tokens are single use, expire in 60 minutes, and reset revokes all sessions | TST-AUTH-009 | ☐ |
| AC-010 | Invitation acceptance activates the account; expired invites fail cleanly | TST-AUTH-010 | ☐ |
| AC-011 | Password policy enforces 12 characters, blocklist and no reuse of the last three | TST-AUTH-009, TST-AUTH-012 | ☐ |
| AC-012 | Passwords are hashed with Argon2id and re-hashed when parameters change | TST-AUTH-012 | ☐ |
| AC-013 | CSRF is enforced on all state-changing requests including login and logout | TST-AUTH-013, TST-AUTH-014 | ☐ |
| AC-014 | A disabled user's live session stops working within 30 seconds | TST-RBAC-009 | ☐ |

### 2.2 Authorization and role management

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-015 | Every endpoint enforces its permission server-side; a request without it returns 403 | TST-RBAC-001 | ☐ |
| AC-016 | Nine roles are seeded with the documented grants | TST-RBAC-001, seed inspection | ☐ |
| AC-017 | The permission catalog has exactly 31 codes and is read-only through the API | TST-RBAC-012 | ☐ |
| AC-018 | A user's effective permissions are the union of their roles | TST-RBAC-010 | ☐ |
| AC-019 | A user cannot grant a role exceeding their own permissions | TST-RBAC-004 | ☐ |
| AC-020 | A user cannot change their own roles or status | TST-RBAC-005 | ☐ |
| AC-021 | The last active `SYSTEM_ADMIN` cannot be demoted, suspended or disabled | TST-RBAC-006 | ☐ |
| AC-022 | `SYSTEM_ADMIN` grants are immutable | TST-RBAC-007 | ☐ |
| AC-023 | A role change revokes sessions and takes effect within 30 seconds | TST-RBAC-008 | ☐ |
| AC-024 | Navigation and actions are hidden without permission, and the API independently refuses | TST-RBAC-001, TST-E2E-005 | ☐ |
| AC-025 | Every mutating controller method carries an authorization annotation (build fails otherwise) | TST-RBAC-011 | ☐ |

### 2.3 Dashboard

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-026 | Eight inventory KPI cards render and match PRD §7.4 definitions | TST-DASH-001 | ☐ |
| AC-027 | Financial cards are omitted entirely without `inventory.view_cost` / `inventory.view_profit` | TST-DASH-003 | ☐ |
| AC-028 | Four charts render, with a real empty state and no fabricated series | TST-DASH-004 | ☐ |
| AC-029 | Operational widgets show recent additions, updates, attention items and upcoming preparation | TST-E2E-001 | ☐ |
| AC-030 | KPI responses are cached for 60 s and report `asOf` | TST-DASH-002 | ☐ |
| AC-031 | Dashboard figures reconcile with the corresponding reports | TST-DASH-005 | ☐ |

### 2.4 Vehicle inventory

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-032 | A vehicle can be created with all documented identity fields | TST-VEH-001 | ☐ |
| AC-033 | Stock references are generated as `CGM-YYYY-NNNNNN` and are unique under concurrency | TST-VEH-001 | ☐ |
| AC-034 | Duplicate VINs and duplicate registrations are rejected with the conflicting stock id | TST-VEH-002 | ☐ |
| AC-035 | Validation ranges for year, mileage, engine size, doors, seats and prices are enforced | TST-VEH-004 | ☐ |
| AC-036 | A vehicle detail page shows overview, pricing (gated), condition, preparation, documents, images and history | TST-E2E-002 | ☐ |
| AC-037 | Only DRAFT vehicles with no financial records can be deleted | TST-VEH-005 | ☐ |
| AC-038 | Selling price, minimum price and target margin can be set; below-minimum needs approval | TST-SALE-004 | ☐ |
| AC-039 | Cost fields are absent from JSON and CSV for unauthorised roles | TST-RBAC-002, TST-RPT-003 | ☐ |
| AC-040 | Archived vehicles are excluded by default and included on request, read-only | TST-SRCH-007 | ☐ |

### 2.5 Search and discovery

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-041 | VRM search ignores spacing and case | TST-SRCH-001 | ☐ |
| AC-042 | Partial VIN, stock id, make, model and variant searches return relevant results | TST-SRCH-002 | ☐ |
| AC-043 | All documented filters work and combine with AND semantics | TST-SRCH-004 | ☐ |
| AC-044 | Sorting is whitelisted, deterministic and stable across pages | TST-SRCH-005, TST-SRCH-006 | ☐ |
| AC-045 | Page size is capped at 100 and totals reflect the filtered set | TST-SRCH-005 | ☐ |
| AC-046 | Search input containing SQL metacharacters is handled safely | TST-SRCH-003 | ☐ |
| AC-047 | Vehicle list p95 ≤ 500 ms at 10k vehicles | NFR-001 k6 report | ☐ |

### 2.6 Media and documents

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-048 | Up to 30 images per vehicle can be uploaded, reordered and set primary | TST-E2E-007 | ☐ |
| AC-049 | Documents upload with category and visibility and are listed accordingly | TST-E2E-007 | ☐ |
| AC-050 | A download without permission returns 403 and is audited | TST-FILE-005 | ☐ |
| AC-051 | A direct request to the storage path returns 404 | TST-FILE-001, deployment smoke | ☐ |
| AC-052 | A disguised executable is rejected by magic-byte validation | TST-FILE-002 | ☐ |
| AC-053 | Images are re-encoded without EXIF/GPS | TST-FILE-003 | ☐ |
| AC-054 | Downloads send `attachment`, `nosniff` and `no-store` headers | TST-FILE-004 | ☐ |
| AC-055 | Uploads over 20 MB return 413 | TST-FILE-008 | ☐ |
| AC-056 | Filenames with traversal sequences cannot influence the stored path | TST-FILE-007 | ☐ |
| AC-057 | Restricted documents are visible only to document and audit permissions | TST-FILE-005 | ☐ |

### 2.7 Lifecycle

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-058 | All 16 statuses exist and are identical in the ERD, transitions, API and UI | `doc-lint` status check | ☐ |
| AC-059 | Every legal transition succeeds from its documented source status | TST-LIFE-001 | ☐ |
| AC-060 | Every unlisted transition returns `INVALID_TRANSITION` with allowed targets | TST-LIFE-002 | ☐ |
| AC-061 | Each transition requires its own permission | TST-LIFE-003 | ☐ |
| AC-062 | Publication lists every unmet requirement, not just the first | TST-LIFE-004 | ☐ |
| AC-063 | Status history is append-only and cannot be modified | TST-LIFE-005 | ☐ |
| AC-064 | Concurrent identical transitions result in exactly one status change | TST-LIFE-006 | ☐ |
| AC-065 | Inspections snapshot template items and are unaffected by later template edits | TST-LIFE-012 | ☐ |
| AC-066 | A mandatory failed item prevents a PASSED result | TST-LIFE-013 | ☐ |
| AC-067 | Preparation tasks block sale readiness until all mandatory tasks are complete | TST-LIFE-015 | ☐ |
| AC-068 | Completing a preparation task posts its cost exactly once | TST-LIFE-014 | ☐ |
| AC-069 | Archive and unarchive restore the correct previous status | TST-LIFE-009 | ☐ |

### 2.8 Procurement and costs

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-070 | Suppliers can be created, edited and searched | TST-PROC-001 | ☐ |
| AC-071 | Purchase headers reject a duplicate supplier invoice number | TST-PROC-001 | ☐ |
| AC-072 | One purchase can cover several vehicles via lines | TST-PROC-002 | ☐ |
| AC-073 | A vehicle cannot have a second live purchase line | TST-PROC-002 | ☐ |
| AC-074 | Purchase approval by a non-creator unlocks the vehicle's purchase transition | TST-PROC-003 | ☐ |
| AC-075 | Landed cost equals purchase plus all additional costs and matches every report | TST-PROC-004 | ☐ |
| AC-076 | Cost ledger access requires `inventory.view_cost` | TST-PROC-006 | ☐ |
| AC-077 | Negative costs and costs on archived vehicles are rejected | TST-PROC-005 | ☐ |

### 2.9 Customers, reservations and sales

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-078 | Customers can be created and searched by name, postcode and phone | TST-E2E-004 | ☐ |
| AC-079 | A reservation moves the vehicle to `RESERVED` and stores `resume_status` | TST-LIFE-008 | ☐ |
| AC-080 | Only one active reservation can exist per vehicle under concurrency | TST-LIFE-010 | ☐ |
| AC-081 | Expired reservations restore the prior status and are idempotent | TST-LIFE-011 | ☐ |
| AC-082 | A sale writes sale, status, history and reservation closure atomically | TST-SALE-001 | ☐ |
| AC-083 | Two concurrent sales yield one 201 and one 409, with exactly one live sale | TST-SALE-002 | ☐ |
| AC-084 | A sale below minimum requires approval and records both values | TST-SALE-004, TST-SALE-005 | ☐ |
| AC-085 | A reservation for another customer blocks the sale | TST-SALE-006 | ☐ |
| AC-086 | A cancelled sale permits a resale and both records remain | TST-SALE-003 | ☐ |
| AC-087 | Landed-cost and price snapshots are frozen and never recomputed | TST-SALE-007 | ☐ |
| AC-088 | Delivery cannot precede the sale date | TST-SALE-008 | ☐ |
| AC-089 | A delivered sale cannot be cancelled | TST-SALE-009 | ☐ |
| AC-090 | Sale responses omit cost and margin for unauthorised actors | TST-SALE-010 | ☐ |

### 2.10 Reports and export

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-091 | The report index lists only permitted reports | TST-RPT-001 | ☐ |
| AC-092 | Eight reports produce the documented columns and reconcile to the dashboard | TST-RPT-002, TST-DASH-005 | ☐ |
| AC-093 | Gated columns are absent from columns, rows and totals | TST-RPT-003 | ☐ |
| AC-094 | CSV cells beginning with `= + - @`, tab or CR are neutralised | TST-RPT-004 | ☐ |
| AC-095 | Export requires `reports.export`; the report remains viewable without it | TST-RPT-005 | ☐ |
| AC-096 | Every export writes a `REPORT_EXPORTED` audit event with row count | TST-RPT-006 | ☐ |
| AC-097 | A 10,000-row export completes within 30 s without full buffering | TST-RPT-007 | ☐ |
| AC-098 | A third concurrent export is refused | TST-RPT-008 | ☐ |

### 2.11 Audit, settings and notifications

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-099 | Every event in the audit catalogue is emitted by the corresponding action | TST-AUD-001 | ☐ |
| AC-100 | Audit rows cannot be updated or deleted by the application role | TST-AUD-002 | ☐ |
| AC-101 | Audit never contains passwords, tokens, session ids, notes or customer PII | TST-AUD-003 | ☐ |
| AC-102 | Denied access is recorded with `outcome = DENIED` | TST-AUD-004 | ☐ |
| AC-103 | Settings changes take effect without a restart | TST-SYS-001 | ☐ |
| AC-104 | Secret settings are never returned in clear | TST-SYS-002 | ☐ |
| AC-105 | Notifications are per-user and persist read state | TST-SYS-003 | ☐ |

## 3. Non-functional acceptance

| # | Item | Threshold | Evidence | Status |
|---|---|---|---|---|
| AC-106 | Vehicle list latency | p95 ≤ 500 ms | k6 report | ☐ |
| AC-107 | Vehicle detail latency | p95 ≤ 300 ms | k6 report | ☐ |
| AC-108 | Dashboard latency | p95 ≤ 800 ms cold / ≤ 100 ms cached | k6 report | ☐ |
| AC-109 | Report export throughput | 10k rows ≤ 30 s, streamed | TST-RPT-007 | ☐ |
| AC-110 | Concurrent users | 50 with ≤ 0.1% errors | k6 report | ☐ |
| AC-111 | Availability target | 99.5% business hours | Uptime log | ☐ |
| AC-112 | RPO / RTO | 24 h / 4 h | Restore drill record | ☐ |
| AC-113 | Accessibility | WCAG 2.2 AA, zero critical/serious axe issues | axe report | ☐ |
| AC-114 | Browser support | Latest two of Chrome, Edge, Firefox, Safari | Playwright matrix | ☐ |
| AC-115 | Upload limits | 20 MB per file; 30 images; 100 documents | API tests | ☐ |
| AC-116 | Locale and formatting | en-GB, GBP, Europe/London display, UTC storage | UI review + formatter tests | ☐ |
| AC-117 | Deployment time | ≤ 10 min including migration | CI timing | ☐ |
| AC-118 | Rollback time | ≤ 10 min | Rollback drill | ☐ |
| AC-119 | Backup encryption and off-box storage | AES-256, off-host | Backup inspection | ☐ |
| AC-120 | Log hygiene | No credentials, tokens or customer contact in logs | TST-X-001 | ☐ |
| AC-121 | OpenAPI contract | Valid 3.1 document; client regenerates identically | CI check | ☐ |
| AC-122 | Bundle budget | ≤ 350 KB gzipped initial route JS | CI budget check | ☐ |
| AC-123 | Migration duration | ≤ 60 s on production-sized data | Staging timing | ☐ |

## 4. Security acceptance

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-124 | No critical/high dependency or image vulnerability with a fix available | CI scan report | ☐ |
| AC-125 | ZAP baseline against staging shows no high findings | ZAP report | ☐ |
| AC-126 | Security headers verified on the production domain (HSTS, CSP, nosniff, DENY, referrer) | Header capture | ☐ |
| AC-127 | CSRF cannot be bypassed; no exclusions exist | TST-AUTH-013 | ☐ |
| AC-128 | SQL injection and XSS payload corpora are handled safely | ZAP + TST-SRCH-003 | ☐ |
| AC-129 | CSV formula injection is impossible | TST-RPT-004 | ☐ |
| AC-130 | Session revocation on role change, password reset and disable is proven | TST-RBAC-008, TST-AUTH-009, TST-RBAC-009 | ☐ |
| AC-131 | Privilege escalation attempts are refused and audited | TST-RBAC-004, TST-RBAC-005 | ☐ |
| AC-132 | Rate limits active on login, reset, upload and export | TST-AUTH-004, TST-RPT-008 | ☐ |
| AC-133 | No secrets in the repository or image; production secrets injected by environment | Repository and image scan | ☐ |
| AC-134 | Accepted risks AR-01…AR-06 reviewed and signed by the Director | Signed risk acceptance | ☐ |
| AC-135 | No MFA compensating controls in place: VPN/IP allow-list for admin and cost views | Firewall/access policy screenshot | ☐ |

## 5. Operational readiness

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-136 | Production environment provisioned with TLS, domain and SMTP | Deploy log | ☐ |
| AC-137 | Nightly backup scheduled and one run verified | Backup log | ☐ |
| AC-138 | Restore drill executed and documented | Drill record | ☐ |
| AC-139 | Rollback drill executed | Drill record | ☐ |
| AC-140 | Health endpoint and external uptime check configured | Monitoring screenshot | ☐ |
| AC-141 | Runbook covers backup failure, SMTP failure, locked-out admin, incident response | Runbook review | ☐ |
| AC-142 | Bootstrap admin procedure documented and tested | Runbook + test | ☐ |
| AC-143 | Session purge and forced password reset procedure documented | Runbook | ☐ |
| AC-144 | Staff training notes and a one-page quick reference delivered | Training artefact | ☐ |
| AC-145 | Data retention policy approved and documented | OD-006 sign-off | ☐ |
| AC-146 | GDPR process documented for access, erasure and rectification | SECURITY_DESIGN §11 | ☐ |
| AC-147 | Support and escalation contacts agreed | Support note | ☐ |

## 6. Documentation acceptance

| # | Item | Evidence | Status |
|---|---|---|---|
| AC-148 | All 18 planning documents exist and are consistent | `docs/README.md`, `doc-lint` | ☐ |
| AC-149 | Every FR traces to a story, every story to acceptance criteria, every criterion to a test | `doc-lint` report | ☐ |
| AC-150 | Every permission in the API and UI exists in the catalog, and vice versa | `doc-lint` report | ☐ |
| AC-151 | Every status in the ERD, API, filters and transition matrix is the same set | `doc-lint` report | ☐ |
| AC-152 | `AGENTS.md` alone is sufficient for a new contributor to build, test and follow conventions | Onboarding trial | ☐ |
| AC-153 | ADR index current; every open decision has an owner and a default | DECISIONS review | ☐ |

## 7. UAT scripts

| Script | Scenario | Participants | Result |
|---|---|---|---|
| UAT-1 | Enter five vehicles from a spreadsheet, attach V5C and images, publish one | Stock Controller, Inventory Manager | ☐ |
| UAT-2 | Reserve, sell below minimum with approval, deliver, cancel and resell | Sales Executive, Sales Manager, Finance | ☐ |
| UAT-3 | Invite a user, assign roles, disable the account, review the audit trail | Admin, Director | ☐ |
| UAT-4 | Produce the stock valuation and sold reports, export CSV, reconcile to a manual figure | Director, Finance | ☐ |
| UAT-5 | Attempt to view cost and margin as a Sales Executive via UI and browser devtools | Director, Sales Executive | ☐ |

## 8. Go / no-go criteria

**Go** only when all of the following are true:

1. Every `Must` item AC-001…AC-105 is checked with evidence.
2. Every non-functional threshold AC-106…AC-123 is evidenced.
3. No S1 or S2 defect is open; S3 defects have an agreed plan.
4. Security acceptance AC-124…AC-135 is complete, with accepted risks signed.
5. Operational readiness AC-136…AC-147 is complete, including a successful restore drill.
6. Documentation AC-148…AC-153 passes `doc-lint`.
7. Director and Technical Lead have signed this checklist.

**No-go** if any of: a security finding at high severity, an unmitigated double-sale or permission defect, a failed restore drill, an unsigned accepted risk, or a missing backup.

## 9. Rollback criteria after release

Trigger an immediate rollback if, within 24 hours of release:

- Any duplicate sale or reservation is reported.
- Any unauthorised access to cost data or documents is demonstrated.
- Error rate on core endpoints exceeds 1% for 15 minutes.
- Authentication failures affect more than 20% of login attempts.
- A data-integrity mismatch is detected between vehicle status and commercial records.

## 10. Sign-off

| Role | Name | Decision | Signature | Date |
|---|---|---|---|---|
| Director / Owner | | Go / No-go | | |
| Technical Lead | | Go / No-go | | |
| System Administrator | | Operational readiness | | |
| Inventory Manager (business user) | | UAT acceptance | | |

## 11. Post-release verification

| # | Check | Timing | Status |
|---|---|---|---|
| PR-01 | Production smoke: login, list, detail, download denial, health | Immediately | ☐ |
| PR-02 | First real vehicle entered by staff without assistance | Day 1 | ☐ |
| PR-03 | Nightly backup completes and is verified | Night 1 | ☐ |
| PR-04 | Audit trail shows real user activity | Day 2 | ☐ |
| PR-05 | Error rate and latency normal | Day 2 | ☐ |
| PR-06 | Feedback triage with staff | Week 1 | ☐ |
| PR-07 | Decision on historical stock import | Week 2 | ☐ |
