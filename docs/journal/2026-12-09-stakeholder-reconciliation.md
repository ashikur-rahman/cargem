# Session 2026-12-09 — stakeholder reconciliation, documentation alignment and readiness

> **Goal:** reconcile the 2026-12-09 stakeholder meeting notes against the specification and the actual
> codebase, produce one traceable source of truth, and assess production readiness.
> **Status:** complete. Discovery and documentation only; no feature code and no schema change.
> **Decisions:** four taken by the client during the session (roles, statuses, CRM stages, retention).

## 1. What the discovery established

The gap between what is written and what exists is the finding, so it is measured rather than described:

| Dimension | Documented | Built |
|---|---|---|
| Backend modules | 20 | **3** (`platform`, `identity`, `audit`) |
| Endpoints | 156 | **30** |
| ERD tables | ~66 | **20** |
| ERD read views | 7 | **0** |
| UI routes | 32 | **8** |
| `TST-` definitions | 316 | **21 automated** |
| CI workflows | described | **none** |
| OpenAPI + TS client | claimed | **absent** |

**Genuinely built and tested:** identity with TOTP and administrator-assisted recovery, the 44-capability
RBAC model with 9 roles, user/role administration, the audit write path, settings read, and the
login/admin UI. Everything else — inventory, CRM, deals, documents, reports, integrations, workshop, HR —
is specification, and for inventory partial schema.

**No handwritten notes image was in the repository.** The requirements were reconciled from the brief's
sections A–H and that is stated in the stakeholder document, so the gap is visible rather than assumed away.

## 2. The four decisions

| Question | Decision | Where recorded |
|---|---|---|
| Role count | **9 modelled now**, map the 23 legacy sets, stay runtime-editable; more roles arrive as screenshots | `SECURITY_DESIGN` unchanged; `Q-006` open for the list |
| Vehicle statuses | The **seven labels are a display layer over the 17-value lifecycle**; nothing removed | `WORKFLOWS` §2.2 |
| CRM stages | Provisional six: `NEW_LEAD`, `QUALIFIED`, `BOOKING_QUOTE`, `RESERVED_DEPOSIT`, `WON`, `LOST` | `M-CRM-CONFIG` §3.0 |
| Retention | **Four years from the sale date** | `ADR-076`, `SECURITY_DESIGN` §11.1 |

## 3. What was deliberately not done

- **No `FR-`, `US-`, `AC-` or `TST-` was created.** The stakeholder items carry `SR-` ids, intentionally
  outside the linted families, because an unreconciled sentence is not a requirement yet.
- **No business rule was changed.** Where two documents disagree, the disagreement is raised as a `Q-`
  question. `Q-003` (invoicing), `Q-011` (reservation multiplicity) and `Q-004` (`BD-004` status) are the
  three that matter most, and none was resolved by choosing a side.
- **No role, permission, status or milestone was added, renamed or renumbered.**

## 4. A tension found while writing the retention policy

`ADR-076` sets four years for vehicle history. The general audit period is six. A vehicle audit row would
therefore be deleted two years earlier than the general rule allows. Rather than blend the two silently, the
policy now says the four-year figure is a **minimum for vehicle history, not a maximum for audit**, and that
no purge may shorten an audit row below six years until the accountant confirms the interaction — `Q-010`.
Deleting audit evidence early is not an engineering decision.

## 5. New documents

| Document | Purpose |
|---|---|
| `product/STAKEHOLDER_REQUIREMENTS_2026-12-09.md` | The notes, transcribed, with what exists and what happens next |
| `engineering/REQUIREMENTS_RECONCILIATION_2026-12-09.md` | Traceability matrix, 13 columns, classification 1–7 |
| `engineering/CLARIFICATION_REGISTER.md` | `Q-001…Q-016` with interpretations, recommendations, impact, owner |
| `engineering/DOCUMENTATION_DEFECTS.md` | 27 defects; 3 corrected, 21 factual open, 3 business-rule conflicts |
| `engineering/PRODUCTION_READINESS_ASSESSMENT.md` | Verdict and blockers, measured |

## 6. Existing documents changed

- `WORKFLOWS` §2 — heading 16→17 (it always had 17 rows), wrong ERD cross-reference corrected, and a new
  **§2.2 label layer** mapping the seven operational labels to enum values with `Report` explicitly unmapped.
- `END_TO_END_FLOW` §4 — added the missing `DEPOSIT` and a pointer to the label mapping.
- `M-CRM-CONFIG` — provisional stage seed (§3.0) and `OD-CFG-1` marked partially answered.
- `SECURITY_DESIGN` §11.1 — three missing retention rows added, plus the precedence paragraph.
- `DECISIONS` — `ADR-076` accepted, with its alternatives and consequences.

## 7. Verification

```
node scripts/doc-lint.mjs     All checks passed
git diff --name-only          documentation only
```

## 8. What remains open, in priority order

1. **`Q-003`, `Q-011`, `Q-001`, `Q-002`** — these four gate the modules next in the queue.
2. **`Q-010`** — the accountant's confirmation of the retention interaction.
3. **CI** — `.github/workflows` is empty; nothing enforces the build, the tests or `doc-lint` on a PR.
4. **`DD-18`** — the PRD's "gross profit" formula is gross margin, which `VAT-8` forbids. Money-producing.
5. **`DD-13` and `DD-26`** — two documents claim capabilities that do not exist.
6. **Totp secret at rest** — `AR-08`/`RISK-TOTP-1`, required before production.

## 9. Next step

Answer the clarification register, correct the factual defects, and stand up CI before the next feature
milestone. Do not begin CRM or invoicing until `Q-002`, `Q-003` and `Q-007` are answered.

---

## 10. Clarification answers received (same session)

Six of the most blocking questions were answered and applied.

| Question | Answer | Recorded |
|---|---|---|
| `Q-001` `Report` | **A functionality, not a status** — cross-module reporting across CRM, inventory, users, logistics and workshop | `ADR-080` |
| `Q-002` team | **A role in the system** — no `teams` table; manager/controller assign members | `ADR-078` |
| `Q-003` invoice | **The platform issues it** — zero balance, no pending tasks, physical checks done; **gate-pass barcode** on issue | `ADR-077`; `NG1` superseded |
| `Q-007` quotation | **A Deal Builder document**, sent and printable — not a stage | `ADR-079`; stage renamed `BOOKING_VIEWING` |
| `Q-009` hold | **Two-stage:** £99 for two days; £401 + signed order form for `DEPOSIT` | `ADR-081` |
| `Q-011` queue | **Yes** — multiple reservations, position 1 holds | `FR-LIFE-004` corrected |

**What this changed in the documents**

- `WORKFLOWS` §2.2 — `Report` removed from the label layer; six labels, not seven.
- `END_TO_END_FLOW` §4 — same correction on the label note.
- `M-CRM-CONFIG` §3.0 — stage 3 renamed `BOOKING_VIEWING`; quotation is a document, not a stage.
- `PRODUCT_REQUIREMENTS` — `FR-LIFE-004` and `FR-LIFE-005` rewritten; `NG1` and `NG5` marked superseded.
- `DECISIONS` — `ADR-077` … `ADR-081` added.
- `CLARIFICATION_REGISTER` — six answered, `Q-017` (gate pass) and `Q-018` (report catalogue) added.
- `REQUIREMENTS_RECONCILIATION` — class 6 reduced to zero; new `SR-E-10` and `SR-G-11…15`.
- `PRODUCTION_READINESS_ASSESSMENT` — blocker list updated.
- `DOCUMENTATION_DEFECTS` — `DD-03` and `DD-15` closed.

**Two consequences the answers exposed, recorded rather than invented:**

1. **`invoice.create` does not exist** in the 44-code catalog, yet the client has now specified who may issue
   invoices. Adding a capability is a security change: catalog + migration + grants + matrix tests.
2. **There is no Sales Controller role** among the nine modelled roles. `Q-006` must add it, or the client's
   "sales controller" maps onto an existing role.
3. **The gate-pass barcode is a brand-new capability** with no model at all — `Q-017` asks the four questions
   needed to specify it (what it encodes, single-use, expiry, scanner, offline).

**What is left:** `Q-004`, `Q-005`, `Q-006` (role list), `Q-008`, `Q-010`, `Q-012`, `Q-013`, `Q-014`, `Q-015`,
`Q-016`, `Q-017`, `Q-018`. The accountant's batch remains `Q-010`, `Q-013`, `Q-014` plus `OD-VAT-1`,
`OD-PAY-1`, `BD-012`, `BD-019`.
