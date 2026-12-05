# Session 2026-12-05 (fifth) — sequencing correction and a reused-decision fix

> **Goal:** take the recorded next step, and leave the planning set consistent.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. What the recorded next step turned out to be

The handoff listed open `OD-PAY-*` and `BD-*` questions — all of which need the client or the accountant, so
none could be answered here. Rather than idle, I read the position properly and found two **documentation
defects** that were live and could mislead the build. Both are now fixed and recorded.

## 2. Defect one — the sequencing change was half-applied and broke a hard rule

The previous session recorded the client's "start with inventory and CRM" by **relabelling milestones**: it
changed `MS-R3` to mean CRM and `MS-R4` to mean the deal module, in `IMPLEMENTATION_ROADMAP.md` §2 only.

What that left behind:

- `IMPLEMENTATION_ROADMAP.md` §4 (dependency graph) and §5 (work breakdown) still said `MS-R3` = deal and
  `MS-R4` = CRM — so the roadmap contradicted itself in two places.
- ~450 references in `PRODUCT_REQUIREMENTS`, `USER_STORIES`, `PARITY_MATRIX`, `TRACEABILITY_MATRIX`,
  `DECISIONS` and `ARCHITECTURE_ALIGNMENT` all still meant `MS-R3` = deal, `MS-R4` = CRM.
- `AGENTS.md` §10 says plainly: *do not renumber, reuse or recycle an ID*. The relabel broke it, with no ADR.

**Decision (`ADR-061`).** A milestone id names a **scope** and is **permanent**. A client priority change is a
**build order** — a schedule saying which id is built when — and **never a relabel**. The build order lives in
one place: `IMPLEMENTATION_ROADMAP` §1a and §2.

The current schedule is `MS-R2` (inventory) → `MS-R4` (CRM) → `MS-R3` (deal). This is legal because it matches
real dependency: CRM needs sellable vehicles, and the deal module needs both — the dependency graph is
`MS-R2 → MS-R4 → MS-R3`, which I corrected in §4.

Critically, the **requirement chain needed no change**: it was never renumbered, and under stable ids its tags
are already correct. `FR-CRM-013/014/021/022/023` are tagged `MS-R3` because they are invoice and
funded-settlement capabilities that belong to the commercial milestone, not to CRM intake. I checked each one
before concluding this — an earlier heuristic of mine flagged them as mis-tagged, and it was wrong.

## 3. Defect two — an id reused for a second question

While verifying the `OD-PAY-*` family I found that `OD-PAY-1` was defined **twice, for different questions**:

- `DECISIONS.md` §5 and `PROJECT_PLAN.md`: *payroll compliance scope* (deferred).
- `M-PAYMENT.md` §7: *is the tax point the date of final payment* (settlement).

That is a reused id, which the same `AGENTS.md` §10 forbids. Payment owns the whole `OD-PAY-*` family now, so
**payroll moved to `OD-HR-1`**. No answer had been recorded against the old id, so nothing was lost. The
reattribution is in `DECISIONS.md` §4, with a dated note in `M-PAYMENT.md` §7.

## 4. Why `doc-lint` did not catch either

- It does not check milestone numbers at all, so a relabel is invisible to it.
- Its `OD` patterns only match the global `OD-nnn` form. Every module family (`OD-PAY-*`, `OD-NEWIN-*`,
  `OD-LOG-*` …) is entirely unvalidated.

I considered adding a duplicate-`OD` guard and rejected it: 43 ids legitimately appear in **both**
`DECISIONS.md` and their module doc (the register mirrors the module), so a naive duplicate check would fire
on all of them. The real defect was *semantic* — one id, two different questions — which a linter cannot
detect without comparing prose. Noted here rather than papered over with a brittle rule.

## 5. Files amended

- `docs/engineering/DECISIONS.md` — `ADR-061` (index and detail); payroll `OD-PAY-1` → `OD-HR-1`; superseded-
  assumptions row recording the reattribution.
- `docs/engineering/IMPLEMENTATION_ROADMAP.md` — §1a (new: rule + build-order table), §2 (true scopes, **Build**
  column, rows sorted by build order), §4 (dependency graph corrected), §5 and §8 aligned; version date bumped.
- `docs/engineering/HANDOFF.md` — build-order sentence corrected (`MS-R4` is CRM); `ADR-061` added to the
  constraining table.
- `docs/PROJECT_PLAN.md` — payroll decision id `OD-PAY-1` → `OD-HR-1`.
- `docs/product/modules/M-PAYMENT.md` — dated note stating `OD-PAY-*` belongs to this module.
- `docs/CHANGELOG.md` — new correction entry at the top; dated correction note added to the
  historical mobile-jobs-metrics entry (superseded, not silently rewritten).
- `docs/journal/2026-12-05-sequencing-correction.md` — this entry.

## 6. Verified

- `node scripts/doc-lint.mjs` — passes: 252 FRs, 136 stories, 428 acceptance criteria, 221 tests, 36 diagrams.
- `node scripts/session-start.mjs` — **61 ADRs**, 140 parity rows, 128 recorded decisions.
- Grepped for every remaining `MS-R3`/`MS-R4` scope claim; all live documents now agree. Historical journal and
  changelog statements are superseded in place with a date, per the correction convention.

## 7. Next step

Unchanged from the recorded position, and now unambiguous about which milestone is which:

- **`BD-004`** — which cancellations make a deposit refundable. Highest value; decides whether refunds
  auto-pay, never pay, or always ask.
- **`OD-PAY-1`** (tax point — accountant), **`OD-PAY-3`**, **`OD-PAY-4`**.
- **`OD-MET-1`**, **`OD-MET-2`**, and the remaining `BD-*`.

The build begins with **`MS-R2` inventory**, then **`MS-R4` CRM**, then **`MS-R3` deal** — identifiers fixed,
schedule explicit (`ADR-061`).
