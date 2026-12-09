# Production Readiness Assessment — 2026-12-09

> **Owner:** Technical Lead
> **Purpose:** state, honestly and with evidence, what is ready, what is not, and what must be decided before
> the platform can go live. Uses the `AGENTS.md` §9.1 vocabulary — the **lowest** status that is actually
> true, never the most optimistic.
> **Verdict: NOT PRODUCTION-READY.** See §2.
> **Related:** [REQUIREMENTS_RECONCILIATION](./REQUIREMENTS_RECONCILIATION_2026-12-09.md) ·
> [CLARIFICATION_REGISTER](./CLARIFICATION_REGISTER.md) · [DOCUMENTATION_DEFECTS](./DOCUMENTATION_DEFECTS.md)

---

## 1. How this was measured

Every figure below is counted from the repository, not estimated: file globs for sources and migrations,
grep for annotations and views, the test class inventory, and `node scripts/doc-lint.mjs`. The distinction
between "documented" and "implemented" is the whole point — the specification is extensive and, for most
modules, entirely unbuilt.

---

## 2. Verdict

**The platform is not production-ready and will not be for several milestones.**

What exists is a genuine MS-0/MS-1 foundation: identity with TOTP and administrator-assisted recovery,
RBAC with the 44-capability catalog, user and role administration, the audit **write** path, settings read,
and the login/admin UI. That foundation is tested (55 unit/arch tests, 26 security tests) and the migrations
have been verified against a real PostgreSQL 16.

**No business module is implemented.** Inventory has schema and no code. CRM, deals, documents, reports,
integrations, workshop, HR and dashboard have neither. There is no CI pipeline, no OpenAPI client, and four
clarification questions gate correctness of work that has not started.

---

## 3. Readiness by area

| Area | Status (§9.1) | Priority | Blocking issues |
|---|---|---|---|
| **Requirements completeness** | Specified | **Stakeholder decision** | `Q-004`, `Q-010`, `Q-017`, `Q-018` unresolved; four areas explicitly "not walked through". Six questions answered on 2026-12-09 |
| **Documentation completeness** | Specified | **High** | 24 open documentation defects, 3 of them business-rule conflicts; counts drift from artefacts |
| **Architecture consistency** | Specified | **Medium** | Module boundaries defined and tested; 17 of 20 modules have no package; entitlement tables absent |
| **User management and permissions** | **Tested** | — | Built and verified. `Q-006` still needed for the final role list |
| **Authentication and security controls** | **Tested** | **High** | Built. Residual: TOTP secret unencrypted at rest (`AR-08`); no CSP verification in CI |
| **Inventory** | **Designed** | **Production blocker** | Schema only; 17 statuses / 27 transitions unimplemented; `DEPOSIT` absent from the DB check |
| **CRM and pipeline** | **Specified** | **Production blocker** | No code, no tables, no endpoints; no message API; stage seed provisional |
| **Accounting and VAT** | **Specified** (arithmetic verified) | **Production blocker** | Invoicing is now **in scope** (`ADR-077`): no invoice table, no `invoice.create` capability, no gate-pass design. `OD-VAT-1` and `OD-PAY-1` still with the accountant |
| **API and integration** | **Specified** | **Production blocker** | 0 of 9 integration endpoints built; no external-auth scheme; no inbound webhook contract |
| **Reporting** | **Specified** | **Production blocker** | No dashboard, no reports, no read views; no per-employee, assignment or pipeline metrics |
| **Audit logging** | **Implemented** (write only) | **High** | Write path built; **no read API or UI**; `DENIED`/`FAILED` outcomes never written; six transition events missing from the enum |
| **Data retention** | **Specified** (`ADR-076`) | **Stakeholder decision** | Four years decided; interaction with the six-year audit period unresolved (`Q-010`); no purge tooling (by design) |
| **Testing** | **Implemented** (narrow) | **High** | 21 of 316 documented tests automated; `integrationTest` runs zero classes; no frontend component tests |
| **Deployment** | **Designed** | **Production blocker** | Docker Compose and Caddy specified; **no CI workflows exist**; no staging environment (`OD-009`) |
| **Backup and recovery** | **Designed** | **High** | Scripts and rotation documented; restore drill not evidenced in this repository |
| **Monitoring and operational support** | **Designed** | **High** | Health endpoint only; no metrics, alerting, log aggregation or runbook in code |

---

## 4. Production blockers (must be closed before go-live)

1. **Every business module is unbuilt.** Inventory, CRM, deals, documents, reports and integrations are
   specification only. This is the dominant blocker by a wide margin.
2. **`Q-017` — the gate-pass barcode is unspecified.** The invoice decision made it the mechanism that releases
   a car from the yard; nothing models the pass, the scanner or the offline case.
3. **The invoice capability does not exist.** `invoice.create` is cited by six requirements and absent from the
   44-code catalog; there is also no Sales Controller role to grant it to (`Q-006`).
4. **No CI pipeline.** `CICD_STRATEGY.md` describes one; `.github/workflows` is empty. Nothing enforces
   `doc-lint`, the build, the tests or the migration checks on a pull request.
5. **No audit read surface.** An audit trail that cannot be read is not an audit trail for compliance
   purposes. The write path exists; the query API and UI do not.
6. **TOTP secrets are stored unencrypted** (`AR-08`, `RISK-TOTP-1`). Acceptable in development, not in
   production with real staff accounts.

---

## 5. High priority

- `Q-002` (team) — blocks assignment, team filtering and per-team reporting.
- Documentation defects DD-01/02/10/11/13/18/26 — the money defect DD-18 and the four false status claims.
- Test coverage: 93% of the documented test catalogue has no automated test. The permission matrix covers
  administration endpoints only, because those are the only protected endpoints that exist.
- `integrationTest` runs zero classes; the 26 security tests exist and compile but have no retained run in
  this workspace.
- Audit `outcome` is hardcoded `SUCCESS`; `ACCESS_DENIED` is written as a success, which misrepresents the
  trail.
- No OpenAPI annotations and no generated client, despite the API document claiming both.

---

## 6. Medium priority

- Module entitlement tables absent (`MOD-R-*` specified, not built).
- Settings **write** deferred to MS-7; `setting_history` table absent.
- Six transition audit events missing from `AuditAction`.
- `lost_reasons`, `activity_types`, `custom_fields` tables absent despite five rule families requiring them.
- 5 of 8 reports have no defined columns or filters.
- No per-report period comparison; custom-range "previous period" undefined.
- Two different period selectors in the dashboard and metrics specs.

---

## 7. Low priority

- Copy drift: "31 codes" in a header, "16 values" (fixed), `<Can>` in `AGENTS.md` (corrected wording
  pending), four literal permission strings in `App.tsx`.
- Four duplicate rule ids in `M-BOOKING`; two open-question tables in `M-PAYMENT`.
- Parity matrix heading collisions and six missing §0 rows.
- Broken `M-METRICS` "Related" link.

---

## 8. Stakeholder decisions required

| Question | Why it blocks production |
|---|---|
| `Q-004` | Which `BD-004` refund status is current |
| `Q-005` | Exact retention scope beyond the three named tables |
| `Q-006` | The final role list, including the Sales Controller |
| `Q-008` | Which command sets `SOLD` |
| `Q-010` | Legal/accounting confirmation of four years vs six |
| `Q-012` | Which pipeline reporting is wanted |
| `Q-013` | Whether financial adjustments exist as a concept |
| `Q-014` | Which financial reports the platform must produce |
| `Q-015` | What assignment reporting means |
| `Q-016` | Whether targets and performance ranking are wanted |
| `Q-017` | Gate-pass mechanics — **new**, created by the invoice decision |
| `Q-018` | Report catalogue shape |

**Answered on 2026-12-09:** `Q-001` reporting is a capability (`ADR-080`), `Q-002` team is role-derived
(`ADR-078`), `Q-003` invoicing is platform-issued (`ADR-077`), `Q-007` quotation is a document (`ADR-079`),
`Q-009` two-stage hold (`ADR-081`), `Q-011` queue confirmed.

Plus the pre-existing blockers that remain open: `OD-004` (publication gates), `OD-005` (discount approver),
`OD-009` (hosting/domain/SMTP), `OD-PAY-1` (tax point), `OD-VAT-1` (margin-invoice presentation), `BD-012`
(dealer-margin base), `BD-017` (mailbox provider). `OD-002` is answered for invoice issuing by `ADR-077`; the
accounting treatment in `BD-019` is still with the accountant.

---

## 9. What is genuinely ready today

Stated plainly, because a readiness assessment that only lists gaps is as misleading as one that only lists
achievements.

| Capability | Evidence |
|---|---|
| Username + password + TOTP sign-in, including restricted sessions | `LoginPolicyTest`, `TotpTest`, `RestrictionPolicyTest`; RFC 4226 vectors |
| Administrator-assisted recovery, no email required | `UserAccountRecoveryTest`, `ADR-073`, `ADR-075` |
| RBAC: 44 capabilities, 9 roles, runtime-editable grants | `PermissionsCatalogTest`, `V5`/`V14` guards |
| Privilege-escalation protections | `EscalationTest` (8 cases) |
| Audit **write** path with redaction | `AuditService`, `V6` |
| Settings read with pending-approval concepts | `SettingsController`, `V8` |
| Database foundations verified on real PostgreSQL | All 15 migrations applied, constraints probed |
| Design system with contrast-tested tokens | `tokens.test.ts` (13 assertions) |

---

## 10. Recommended next steps

1. **Answer `Q-001…Q-016`**, starting with `Q-003`, `Q-011`, `Q-001` and `Q-002`. Send the accountant's five
   questions as one conversation.
2. **Correct the documentation defects** that are factual, especially DD-18 (the profit formula) and
   DD-13/DD-26 (false implementation claims).
3. **Build CI before building features.** A pipeline that runs `doc-lint`, the backend tests, the frontend
   build and the migration check is cheap and stops every later regressions from reaching `main`.
4. **Resume at MS-R0/MS-R1**, then MS-R2 inventory — the roadmap order already agreed.
5. **Do not start CRM or invoicing** until `Q-002`, `Q-003` and `Q-007` are answered.

---

## 11. Honest summary

The programme is in good shape as a **specification** and early shape as an **implementation**. The
foundation that exists is tested and real. The risk is not that the plan is wrong; it is that the plan is
large, mostly unbuilt, and four unanswered questions sit directly under the modules that are next in the
queue. Answering those is cheaper than discovering them during the build.

*Version 1.0 · 2026-12-09 · owner: Technical Lead*
