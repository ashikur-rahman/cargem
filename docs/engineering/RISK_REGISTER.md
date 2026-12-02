# Cargem Inventory — Risk Register

> **Owner:** Technical Lead
> **Canonical artefacts:** `RISK-*`, `ASM-*` assumption log, dependency log
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [DECISIONS.md](./DECISIONS.md) · [SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md) · [TESTING_STRATEGY.md](./TESTING_STRATEGY.md) · [MVP_ACCEPTANCE_CHECKLIST.md](./MVP_ACCEPTANCE_CHECKLIST.md)

---

## 1. Scoring

Likelihood and impact are scored 1–5. Score = likelihood × impact.

| Score | Band | Response |
|---|---|---|
| 15–25 | Critical | Must have a documented mitigation and a named owner before the dependent milestone; release-blocking if unmitigated |
| 8–14 | High | Mitigation planned and scheduled within the milestone |
| 4–7 | Medium | Mitigation or explicit acceptance |
| 1–3 | Low | Monitor |

Review cadence: at the start of each milestone, and after any S1 incident.

## 2. Risk summary

| Risk | Title | L | I | Score | Band | Owner | Milestone |
|---|---|---|---|---|---|---|---|
| RISK-001 | Vehicle documents exposed through static hosting | 3 | 5 | 15 | Critical | Backend lead | MS-2 |
| RISK-002 | Cost or margin leaked to unauthorised roles | 3 | 4 | 12 | High | Backend lead | MS-4 |
| RISK-003 | Double sale or conflicting reservation | 2 | 5 | 10 | High | Backend lead | MS-5 |
| RISK-004 | Stored status drifts from reservation/sale records | 3 | 4 | 12 | High | Backend lead | MS-3 |
| RISK-005 | Landed cost double-posted or diverges from margin report | 3 | 4 | 12 | High | Backend lead | MS-4 |
| RISK-006 | No MFA on an app holding margin and customer data | 3 | 4 | 12 | High | Security | MS-1 |
| RISK-007 | Single VPS failure or data loss | 2 | 5 | 10 | High | DevOps | MS-0 |
| RISK-008 | Migration or audit-record tampering | 1 | 5 | 5 | Medium | Backend lead | MS-7 |
| RISK-009 | Scope creep into CRM/AI/WhatsApp/finance | 4 | 3 | 12 | High | Product | Continuous |
| RISK-010 | Implementation drifts from planning documentation | 3 | 3 | 9 | High | Technical lead | Continuous |
| RISK-011 | Report or dashboard performance degrades | 2 | 3 | 6 | Medium | Backend lead | MS-6 |
| RISK-012 | UK GDPR non-compliance for customer and document PII | 2 | 5 | 10 | High | Director / DPO | MS-5 |
| RISK-013 | File volume and database backup diverge | 3 | 4 | 12 | High | DevOps | MS-7 |
| RISK-014 | Dependency vulnerability in the supply chain | 3 | 4 | 12 | High | DevOps | Continuous |
| RISK-015 | Small team bus factor / key-person dependency | 3 | 3 | 9 | High | Director | Continuous |
| RISK-016 | Staff adoption failure — system bypassed by spreadsheets | 3 | 4 | 12 | High | Product | MS-8 |
| RISK-017 | Poor data quality at intake undermines reporting | 3 | 3 | 9 | High | Inventory Manager | MS-2 |
| RISK-018 | Email deliverability failure blocks password resets | 2 | 3 | 6 | Medium | DevOps | MS-1 |
| RISK-019 | Session/authorization bypass through a configuration error | 2 | 5 | 10 | High | Backend lead | MS-1 |
| RISK-020 | Export of large datasets exhausts memory or connections | 2 | 3 | 6 | Medium | Backend lead | MS-6 |

## 3. Risk detail

### RISK-001 — Vehicle documents exposed through static hosting

**L3 × I5 = 15, Critical.** The most serious exposure in the system: V5C scans, purchase invoices and customer identity documents are personal and financial data. A storage directory inside the web root, a guessable filename, or a reverse-proxy rule that serves `/uploads` turns the file store into a public bucket.

**Mitigation.** Storage volume mounted outside the Caddy document root; the only read path is `GET /api/v1/files/{publicId}` with a permission and visibility check (SECURITY_DESIGN §6.3); random 128-bit keys with no extensions; magic-byte validation on upload; `Content-Disposition: attachment` and `nosniff`; an automated test asserts a direct request for a storage key returns 404; a deployment smoke test repeats it against staging and production.

**Contingency.** If an exposure is detected: rotate storage keys is not possible retrospectively, so revoke access, take the volume offline, audit `DOCUMENT_DOWNLOADED`, notify per the breach runbook, and re-key outstanding links.

**Trigger for review.** Any change to the Caddyfile, the compose volume mounts, or the file endpoint.

### RISK-002 — Cost or margin leaked to unauthorised roles

**L3 × I4 = 12, High.** The brief explicitly requires that financial information is hidden. A DTO that serialises an entity, a forgotten export column, or a dashboard card built from the same query as an authorised one will leak.

**Mitigation.** One `FieldAccessPolicy` used by both JSON assemblers and export column selectors; gated keys omitted rather than nulled; contract tests asserting key absence per role (TST-RBAC-002/003, TST-RPT-003); dashboard cards driven by server-provided keys (the client renders what it receives, never computes a metric); E2E test inspecting network payloads as a Sales Executive (TST-E2E-005).

**Contingency.** If a leak is found: disable the offending endpoint via a feature flag if available, patch, audit who accessed the data, and notify per policy.

### RISK-003 — Double sale or conflicting reservation

**L2 × I5 = 10, High.** Financial and reputational: selling one car twice destroys trust in the system immediately.

**Mitigation.** Single-command transactions (`POST /sales` writes sale + status + history); `SELECT … FOR UPDATE` on the vehicle; partial unique indexes `ux_sales_live_vehicle` and `ux_reservation_active_vehicle`; integrity violations mapped to 409; concurrency tests with a start barrier and a real PostgreSQL (TST-SALE-002, TST-LIFE-010); documented lock ordering.

**Contingency.** If a duplicate is ever found: cancel the later sale, restore the vehicle, audit-review both sale rows, notify the customer-affected team.

### RISK-004 — Stored status drifts from reservation/sale records

**L3 × I4 = 12, High.** Storing `RESERVED`, `SOLD` and `DELIVERED` on the vehicle while the truth lives in child rows creates two writers for one fact.

**Mitigation.** Status writes only via commands (ADR-009, ADR-024); DB checks tying `archived_at`, `previous_status`, `resume_status`, `sold_at`, `delivered_at` to the status; `resume_status` on reservations; idempotent expiry job; an invariant test suite; a nightly consistency query that reports mismatches (vehicle `RESERVED` with no active reservation, `SOLD` with no live sale, and the converse) as an operational alert.

**Contingency.** A repair script, executed only under an incident with audit logging, corrects the vehicle from its child rows.

### RISK-005 — Landed cost double-posted or diverges from margin report

**L3 × I4 = 12, High.** A vehicle's margin is the business's core number. Double-posting a preparation cost, or a report computing cost differently from the detail page, silently misleads pricing decisions.

**Mitigation.** `UNIQUE (source_type, source_id)` on `vehicle_costs`; purchase price projected from the purchase line rather than stored twice; landed cost defined once in PRD §7.2 and computed through `v_vehicle_costs`; sale snapshots frozen at creation; reconciliation test asserting detail = valuation report = margin report (TST-PROC-004, TST-DASH-005).

**Contingency.** Recompute from the ledger; snapshots on completed sales are not rewritten (they represent what was believed at the time), and a correction is a new audited cost row.

### RISK-006 — No MFA on an app holding margin and customer data

**L3 × I4 = 12, High.** A single phished staff password exposes stock costs, margins and customer documents.

**Mitigation.** Accepted risk AR-01 with compensating controls: Argon2id, 12-character minimum, blocklist, lockout, per-IP throttling, short idle session, one concurrent admin session, VPN or IP allow-list for production admin and cost-bearing views, complete audit of logins and downloads. MFA is the first post-MVP item (OD-001).

**Contingency.** Force a global session purge and password reset; review `AUTH_LOGIN_FAILED` and `DOCUMENT_DOWNLOADED` for the affected account.

### RISK-007 — Single VPS failure or data loss

**L2 × I5 = 10, High.** One host has no redundancy; a disk failure or a bad deploy could take the system down or destroy data.

**Mitigation.** Nightly encrypted `pg_dump` plus `restic` snapshot of the uploads volume to off-box storage, from the same run; 7/4/6 retention; weekly automated restore check; quarterly restore drill into staging; healthchecks and restart policy; rollback to the previous image in under 10 minutes. RPO 24 h, RTO 4 h (OD-008).

**Contingency.** Rebuild the host from a documented runbook, restore the latest backup, accept up to 24 hours of lost transactions.

### RISK-008 — Migration or audit-record tampering

**L1 × I5 = 5, Medium.** Audit integrity is undermined if the application's own database role can edit history, or if a migration is edited after being applied.

**Mitigation.** `UPDATE`/`DELETE` revoked on `audit_logs` and `vehicle_status_history`, plus a raising trigger; Flyway checksums and `validateOnMigrate`; review rule that applied migrations are never edited; pipeline check for modified migration files.

**Contingency.** Compare against backups; a tampered audit table is an incident requiring the DPO notification decision.

### RISK-009 — Scope creep into CRM, AI, WhatsApp, finance

**L4 × I3 = 12, High.** The brief names many future modules; each is tempting to start early and would delay the inventory MVP.

**Mitigation.** Explicit non-goals in PRD §3; integration boundaries documented without implementation (SYSTEM_ARCHITECTURE §14); a post-MVP backlog that captures requests; an ADR required for any new dependency or module; sprint review checks scope against the MVP list.

**Contingency.** Any accepted change triggers a scope re-baseline of the roadmap rather than an informal addition.

### RISK-010 — Implementation drifts from planning documentation

**L3 × I3 = 9, High.** With AI agents and multiple contributors, undocumented variation is the default.

**Mitigation.** `AGENTS.md` as a first-class deliverable with an exact command list, module rules and a "do not" list; the canonical-source table so a change starts in the right document; `scripts/doc-lint.mjs` in CI verifying ID resolution, permissions, routes, statuses and traceability; PR template requiring FR/US/AC references.

**Contingency.** Doc-lint failures block merge; a monthly architecture review reconciles any drift that lint cannot detect.

### RISK-011 — Report or dashboard performance degrades

**L2 × I3 = 6, Medium.** At 10k vehicles the queries are fast, but a missing index or an unbounded export can change that.

**Mitigation.** Covering indexes per ERD §11; projection queries; 60 s KPI cache; streamed exports with a row cap and concurrency limit; statement timeouts; NFR-001…005 load tests in staging.

**Contingency.** Add a covering index or a cached aggregate; materialised views remain the documented fallback (ADR-011).

### RISK-012 — UK GDPR non-compliance for customer and document PII

**L2 × I5 = 10, High.** Customer addresses, licence numbers and identity documents are personal data; storing them without lawful basis, retention or erasure capability is a regulatory exposure.

**Mitigation.** Data inventory and retention table (SECURITY_DESIGN §11); minimisation (only what a sale needs); permission-gated access; audit of downloads; documented DSAR and erasure procedure; no third-party analytics; ADR-017 and OD-012 to confirm whether customer data may be held at all.

**Contingency.** Data-subject request handling via administrator export/anonymisation; ICO notification assessment within 72 hours of a suspected breach.

### RISK-013 — File volume and database backup diverge

**L3 × I4 = 12, High.** Backing up the database nightly but the files on a different schedule produces a restore where document rows point to missing blobs, or blobs exist with no metadata.

**Mitigation.** One backup run captures `pg_dump` and the uploads volume together; restore drill restores both and asserts that a sample of `stored_files` resolves to an existing blob; the nightly reconciler reports orphan rows and orphan blobs.

**Contingency.** Restore both from the same snapshot; reconcile orphans with a scripted report.

### RISK-014 — Dependency vulnerability in the supply chain

**L3 × I4 = 12, High.** Spring, React and image-processing libraries are common targets.

**Mitigation.** Dependabot/OWASP Dependency-Check and Trivy in CI with a high/critical gate; digest-pinned base images; SBOM per release; minimal dependency policy (a new dependency needs an ADR); no runtime package managers in the image.

**Contingency.** Patch and redeploy; use the rollback path if a patch introduces instability.

### RISK-015 — Small team bus factor / key-person dependency

**L3 × I3 = 9, High.** One developer leaving with undocumented knowledge stalls the project.

**Mitigation.** `AGENTS.md` and the docs set are the handover artefact; decisions recorded as ADRs; no undocumented manual operational steps; `docker compose up` provides a complete local environment; runbooks in CICD_STRATEGY.

**Contingency.** Contract review and a documented onboarding exercise: a second developer completes MS-0 from the docs alone.

### RISK-016 — Staff adoption failure

**L3 × I4 = 12, High.** If intake is slower than the spreadsheet, staff will keep a parallel list and the system's value collapses.

**Mitigation.** Intake designed as a four-step wizard with pre-flight duplicate checks; dashboards answer the questions the director currently asks by hand; UAT with real staff in MS-8; a UAT-1 target of five vehicles entered without developer assistance; training notes.

**Contingency.** Post-launch hypercare, targeted UX fixes, and a decision on whether to import historical stock to avoid a two-system period.

### RISK-017 — Poor data quality at intake

**L3 × I3 = 9, High.** Missing mileage, wrong VRM or absent MOT expiry makes reports and publication guards unreliable.

**Mitigation.** Required-field validation at the API; duplicate VRM/VIN prevention; publication guards forcing completeness before advertising; "requires attention" widget naming the specific missing field; condition fields captured at intake.

**Contingency.** A data-quality report and a correction workflow in the vehicle detail page.

### RISK-018 — Email deliverability failure blocks password resets

**L2 × I3 = 6, Medium.** If SMTP fails or mail lands in spam, users cannot reset passwords.

**Mitigation.** Configurable SMTP with a verified sending domain (SPF/DKIM/DMARC); a test email on deploy; administrator-triggered reset as a fallback; reset tokens remain valid for 60 minutes.

**Contingency.** Admin can re-invite or issue a reset; a documented break-glass procedure in the runbook.

### RISK-019 — Session or authorization bypass through configuration error

**L2 × I5 = 10, High.** A permissive `permitAll`, a disabled CSRF setting, or a missing annotation silently removes a control.

**Mitigation.** ArchUnit rule requiring an authorization annotation on every mutating endpoint; a default-deny security configuration (`anyRequest().authenticated()`) with explicit public exceptions; CSRF enabled with no exclusions; a test asserting every endpoint in the OpenAPI document has either a permission or an explicit public classification.

**Contingency.** Immediate rollback; audit review for unauthorised access during the window.

### RISK-020 — Export exhausts memory or connections

**L2 × I3 = 6, Medium.** A naive `findAll()` export would load 10k rows with costs and documents into heap, or hold a connection for minutes.

**Mitigation.** `StreamingResponseBody` with `JdbcTemplate`, `fetchSize=500`, a bounded export pool, a row cap, 2 concurrent exports and a 120 s statement timeout; NFR-004 test with 10k rows and a heap assertion.

**Contingency.** Kill the export, add an index or narrow the default period.

## 4. Assumption log

Product assumptions are owned by [PRODUCT_REQUIREMENTS §10](../product/PRODUCT_REQUIREMENTS.md#10-assumptions) as `ASM-001` … `ASM-010`; they are not duplicated here. When an assumption is falsified, add the corresponding risk above rather than editing the assumption row.

## 5. Dependency log

| Dependency | Provided by | Needed for | Risk if late |
|---|---|---|---|
| GitHub repository and Actions | Cargem | CI/CD | Blocks MS-0 |
| VPS with Docker and SSH access | Cargem/hosting | Deployment | Blocks staging |
| Domain name and DNS | Cargem | TLS and email links | Blocks staging/prod |
| SMTP provider with sending domain | Cargem | Reset/invite | Blocks MS-1 exit |
| Off-box backup destination | Cargem | DR | Blocks MS-7 exit |
| Accountant input on VAT boundary | Finance | OD-002 | Blocks MS-4 pricing sign-off |
| Legal/DPO input on retention | Director | OD-006 | Blocks release sign-off |
| Staff availability for UAT | Cargem | MS-8 | Blocks release |

## 6. Review history

| Date | Change |
|---|---|
| 2026-11-30 | Register established from the architecture, security and data-model reviews; 20 risks scored; controls linked to tests |
