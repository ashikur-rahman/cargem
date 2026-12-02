# Documentation Changelog

Newest first. Every documentation change names the files it touched and the session that made it.
This is the quick "what changed since last time" view; the full narrative is in `docs/journal/`.

## 2026-12-02 — Programme re-baseline

**Why:** the planning set assumed no existing system; the client runs a FileMaker Pro 12 dealership
system. The programme was re-baselined from greenfield to replatform, the VAT model was fixed, and the
session/commit process was introduced.

**Added**
- `docs/legacy/LEGACY_SYSTEM_ANALYSIS.md`
- `docs/product/VAT_AND_MARGIN_MODEL.md`
- `docs/engineering/PARITY_MATRIX.md`
- `docs/engineering/SESSION_JOURNAL.md`
- `docs/journal/2026-12-02-rebaseline.md`
- `docs/CHANGELOG.md` (this file)

**Changed**
- `docs/PROJECT_PLAN.md` — replatform premise, delivery model, milestone summary.
- `docs/README.md` — document index, new ID families, status table.
- `AGENTS.md` — replatform premise, scope, module list, session-journal protocol.
- `docs/engineering/DECISIONS.md` — superseded ADR-007/008/012/014; added ADR-029…044; extended the
  open-decision table.
- `docs/engineering/IMPLEMENTATION_ROADMAP.md` — replaced MS-2…MS-8 with MS-R0…MS-R7 and the demo gate.
- `docs/product/PRODUCT_REQUIREMENTS.md` — non-goals updated; FR-HR-001…004 added; §7 money points at
  the VAT model.
- `docs/product/USER_STORIES.md` — EP-HR and US-HR-001…004 with acceptance criteria.
- `docs/TRACEABILITY_MATRIX.md` — HR coverage rows.
- `docs/engineering/TESTING_STRATEGY.md` — TST-HR-001…004.
- `docs/architecture/SYSTEM_ARCHITECTURE.md` — full module map (20 modules), and the base-architecture
  section: module kit, change history, mobile contract, performance budgets.
- `docs/architecture/ERD.md` — `change_log` table, privilege-model tables, corrected a cross-reference.
- `.gitignore` — Playwright artefacts, `.legacy-assets/`.

**Baseline** `f7d8a1c` on branch `docs/rebaseline`.
