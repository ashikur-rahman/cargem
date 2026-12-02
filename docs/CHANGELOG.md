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
- `.gitignore` — Playwright artefacts, `.legacy-assets/`.

**Baseline** `f7d8a1c` on branch `docs/rebaseline`.
