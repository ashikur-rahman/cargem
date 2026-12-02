# Session 2026-12-02 — Programme re-baseline

> **Goal:** replace the greenfield planning premise with the replatform reality, lock the VAT model,
> and establish the session/change record that lets work continue day to day.
> **Status:** complete; documentation only this session.

## 1. What we learned

- The client already runs a **FileMaker Pro 12** system (11.5 GB, ~286k vehicle/deal rows, 209 fields
  in one table, ~36 tables). The new build is a **replatform plus scope expansion**, not a greenfield
  product.
- "Slow from another site" is caused by FileMaker peer-to-peer sharing over TCP 5003, not by hosting;
  a VPS did not fix it and cannot.
- The client splits stock into **Margin** and **Standard** schemes with different VAT/profit maths.
- New scope includes CRM, lead generation, AI document search, integrations, and a reduced HR set
  (employees, rota, holidays, absence); payroll is deferred.
- Access control must be **runtime-editable** with ~28 named privilege sets, per-module actions, and
  menu control — superseding the fixed 31-code catalog.
- A mobile app is a known future consumer; the API contract must be mobile-ready now.

## 2. Decisions taken

| Decision | Record |
|---|---|
| Replatform parity first, then expand | PROJECT_PLAN §1 |
| Margin/Standard VAT model, formulas and worked examples | VAT_AND_MARGIN_MODEL |
| Programme re-baselined to a 16-week, core-slice delivery | IMPLEMENTATION_ROADMAP |
| Runtime-editable privilege model (planned, ADR-042) | plan file for next cycle |
| Session journal + commit-per-session | this entry |

## 3. Files changed this session

Created:

- `docs/legacy/LEGACY_SYSTEM_ANALYSIS.md`
- `docs/product/VAT_AND_MARGIN_MODEL.md`
- `docs/engineering/PARITY_MATRIX.md`
- `docs/engineering/SESSION_JOURNAL.md`
- `docs/journal/2026-12-02-rebaseline.md`
- `docs/CHANGELOG.md`

Modified:

- `.gitignore` (Playwright artefacts, `.legacy-assets/`)
- `docs/PROJECT_PLAN.md`, `docs/README.md` (replatform premise, new documents, new status)
- `AGENTS.md` (premise, scope, session protocol)
- `docs/engineering/DECISIONS.md` (superseded ADRs, new ADRs, open decisions)
- `docs/engineering/IMPLEMENTATION_ROADMAP.md` (MS-R0…MS-R7, demo gate)
- `docs/product/PRODUCT_REQUIREMENTS.md` (non-goals, FR-HR, §7 money)
- `docs/product/USER_STORIES.md` (EP-HR, US-HR, acceptance criteria)
- `docs/TRACEABILITY_MATRIX.md` (HR coverage)
- `docs/engineering/TESTING_STRATEGY.md` (TST-HR)
- `docs/architecture/SYSTEM_ARCHITECTURE.md` (20 modules, base-architecture section)
- `docs/architecture/ERD.md` (`change_log`, privilege tables)
- `scripts/doc-lint.mjs` (parameterised counts, new ID families)

Baseline commit: `f7d8a1c` (on branch `docs/rebaseline`), taken before any edit.

## 4. Open questions carried forward

- OD-PRIV-1: the real per-set grants behind the 28 privilege sets (client to supply).
- OD-VAT-1/2: invoice presentation and VAT rate sign-off.
- OD-MIG-1: FileMaker extraction method and cutover window.
- OD-AI-1, OD-INT-1, OD-PAY-1 as previously recorded.

## 5. Next step

Implement the planned admin RBAC core and demo loop (see the approved plan), starting with the
authorization model and the Module Kit, then the per-milestone browser demo and test guide.
