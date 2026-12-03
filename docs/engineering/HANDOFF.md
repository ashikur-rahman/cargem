# HANDOFF — Resume Here

> **Purpose:** everything a fresh session needs to continue without re-reading the whole planning set.
> **Read this first, then the latest `docs/journal/` entry.**
> **Last updated:** 2026-12-03 · commit `85b4612` on branch `docs/rebaseline`

---

## 1. Where the project actually stands

The programme was **re-baselined from greenfield to replatform**. An earlier planning set assumed Cargem
had no system; in fact they run a live **FileMaker Pro 12** dealership system (~286,000 vehicle records,
~100 tables, 80 accounts), which this programme replaces feature-for-feature before extending it.

**Current phase: requirements capture, one module at a time.** No application code is being written. The
client sends screenshots and explanations of one module; we convert them into a specification, then wire
it into the requirement set and the end-to-end flow.

| Fact | Value |
|---|---|
| Branch | `docs/rebaseline` (pushed to `https://github.com/ashikur-rahman/cargem`) |
| Baseline commit | `f7d8a1c` (before any planning change) |
| Latest commit | `85b4612` |
| Delivered code | MS-0 walking skeleton, MS-1 identity/RBAC/audit/settings — **reused, never rebuilt** |
| Planning state | 3 modules specified of ~17; nothing built since MS-1 |

## 2. What is specified, and where

| Module | Specification | State |
|---|---|---|
| **Due-In** (purchase intake, entry point) | `docs/product/modules/M-DUE_IN.md` | Complete, two captures applied |
| **New In** (vehicle record, arrival, preparation) | `docs/product/modules/M-NEW_IN.md` | In progress — awaiting Marketing/Admin tabs |
| **Logistics** (movement between four sites) | `docs/product/modules/M-LOGISTICS.md` | In progress — awaiting confirmation of open items |
| Stock / sales | not started | **Next likely module** |
| Workshop detail, CRM/leads, finance, documents/AI, HR | not started | later |
| Payroll | deferred beyond this phase | — |

`docs/product/END_TO_END_FLOW.md` shows all of it as one picture and is **updated at the end of every
module walkthrough** (rule in `AGENTS.md` §8.1). Its §5 coverage table is the authoritative "specified vs
not" view.

## 3. The decisions that shape everything

Read `docs/engineering/DECISIONS.md` §2 for the index. These are the ones that constrain new work:

| Ref | Decision | Consequence |
|---|---|---|
| ADR-029 | Replatform, not greenfield | Parity matrix is the scoreboard |
| ADR-030 | VAT by stock scheme (Margin / Standard) | Never compute VAT inline; use the VAT model |
| ADR-039 | Metadata-driven module kit | A new module should cost configuration, not a new CRUD surface |
| ADR-040 | Field-level `change_log` | Every mutable entity gets change history — no exceptions |
| ADR-042 | Runtime-editable privilege sets | Capabilities in metadata, **grants in the database**, editable by an admin |
| ADR-043 | Server-driven menu | `/me` returns the matrix and menu tree |
| ADR-044 | Demo + written test guide per milestone | A milestone is not done until it is demonstrable in a browser |
| ADR-041 | Mobile is a known future consumer | Contract prepared now; token auth deferred |
| ADR-038 | Payroll deferred | HR records ship; payroll does not |

## 4. Conventions a new session must not break

1. **Never edit an applied migration.** Add a new one.
2. **IDs are permanent.** One recorded exception exists: `STK-` → `NEWIN-` when the client confirmed the
   module is New In and Stock is separate. Do not create another without recording why.
3. **The module doc is the source of truth**; the flow document is a view.
4. **Every walkthrough ends** with: module spec → `FR-` rows → `US-` + `AC-` → `TST-` → `PAR-` →
   `OD-` decisions → flow document → journal → commit → push.
5. **Run `node scripts/doc-lint.mjs`** before every commit. It enforces the whole chain.
6. **One module, one pass.** Do not speculatively write future modules.
7. **Never guess a business rule.** Ask, or record an `OD-` with a proposed default.

## 5. How a module walkthrough is processed

This is the repeatable procedure, proven on three modules:

1. **Read the client's message and screenshots** carefully; note what they emphasise, not just what is
   visible.
2. **Write the module spec** in `docs/product/modules/` with:
   - position in the business flow,
   - the client's words recorded verbatim where they set a rule,
   - field inventory graded **P1/P2/P3 by business consequence**,
   - `RULE-` ids for every business rule,
   - what to keep, simplify and **drop**, with reasons,
   - edge cases, permissions, open questions.
3. **Wire it in:** `FR-` rows in the PRD, `US-`/`AC-` in USER_STORIES, `TST-` in TESTING_STRATEGY,
   `PAR-` in PARITY_MATRIX, `OD-` in DECISIONS.
4. **Update `END_TO_END_FLOW.md`** (§1, §2, §3, §5, §8).
5. **Journal + CHANGELOG**, then commit and push to `docs/rebaseline`.

When the client supplies a **second capture** of the same module, re-read the spec and correct it
explicitly rather than silently rewriting — the corrections are the valuable part.

## 6. What is outstanding and blocking

| ID | Question | Blocks |
|---|---|---|
| `OD-NEWIN-1` | The real vehicle status list and order — does `In Stock` mean available or prepared? | The lifecycle, and every report |
| `OD-LOG-1` | Is geo-fenced tracking in this phase, or does it land with the mobile app? | Whether a mobile build enters scope |
| `OD-DUE-11` | Which mandatory Due-In fields truly block a save versus warn? | Due-In save UX |
| `OD-VAT-1` | Margin-scheme invoice presentation | Deal/invoice build |
| `OD-MIG-1` | FileMaker extraction method and cutover window | MS-R0 |

There are **54 open decisions** recorded across 58 table rows (four ids appear twice in different
sections). Most are answered by an interim default until the client contradicts it, so they do not block
work — but never silently change a default the client has already fixed. Full list: `DECISIONS.md` §5.

Measured, not estimated: `node -e "...matchAll(/^\\| (OD-[A-Z0-9-]+) \\|/gm)..."`.

## 7. Known traps — learned painfully

| Trap | Why it bites |
|---|---|
| Folding logistics status into the vehicle lifecycle enum | Adds six meaningless states; every report must filter them |
| Modelling one assignment per vehicle instead of a trip | A six-car transporter becomes six assignments and a fan-out on every event |
| Treating a colour as a stored value | Brake pads are millimetres; three inspection items are free text |
| Writing "VAT as metadata" | Two stock schemes need real arithmetic; fee VAT is not reclaimed |
| Trusting a naive geo-fence | A car driving past a site is "arrived", all day |
| Renaming ids casually | One exception is recorded; a second would be a defect |
| Estimating counts in a summary table | Measure them; estimates have been wrong twice |

## 8. If context is lost mid-walkthrough

1. `git log --oneline -10` — what was committed.
2. `docs/journal/` — newest first; each entry lists **files changed** and a **next step**.
3. `docs/product/END_TO_END_FLOW.md` §5 and `PARITY_MATRIX.md` §0 — coverage at a glance.
4. Re-read the module spec you were working on; it states its own open questions.

Do **not** re-walk a module already specified unless the client supplies new screens or corrections.
Ask the client where we stopped rather than reconstructing from assumptions.
