# Session 2026-12-03 — Handoff, standing rules, and a count correction

> **Goal:** make the project resumable from a cold start, make the flow-document rule permanent, and fix
> a drifted metric.
> **Status:** complete. Small, deliberate, no module work.

## 1. The standing rule, moved out of chat

The client's instruction — *"always update this whenever I gave you new modules or features"* — was living
only in this conversation. It is now in **`AGENTS.md` §8.1**, which every session reads first:

- `docs/product/END_TO_END_FLOW.md` is a **living document and part of the definition of done**.
- Every module or feature walkthrough updates its §1 diagram, §2 stage table, §3 sites, §5 coverage and
  §8 change log, and bumps the version.
- It is committed **in the same session** as the module change, never later.
- Never delete a stage to simplify; mark it superseded with a date.

A rule that lives only in a chat does not survive a context loss. Now it does.

## 2. `docs/engineering/HANDOFF.md` — resume from cold

New file, written to be the first thing a fresh session reads. It contains:

| § | Content |
|---|---|
| 1 | Where the project actually stands — replatform, phase, branch, commits, what is built |
| 2 | What is specified and where, with the "next likely module" |
| 3 | The decisions that constrain new work, by ADR number |
| 4 | Conventions a new session must not break |
| 5 | **The repeatable module-walkthrough procedure**, proven on three modules |
| 6 | What is outstanding and blocking |
| 7 | **Known traps, learned painfully** |
| 8 | What to do if context is lost mid-walkthrough |

And **`AGENTS.md` §8.2** now tells any future session where to resume: HANDOFF → latest journal entries →
flow §5 → parity §0.

## 3. A metric that had drifted, corrected

`PARITY_MATRIX.md §9` still claimed **79** rows while the table actually held **88** — I had added nine
logistics rows across two sessions without updating the summary. Corrected to 86 NEW + 1 GREEN +
1 DEFERRED = 88.

This is the **second time** an estimated count has been wrong in that document. The lesson is recorded in
the handoff's trap table: measure counts with the provided script, never estimate them.

While writing the handoff I also asserted a decision count from memory (51) and had to correct it to the
measured **54 distinct across 58 rows**. Same failure mode, same fix — now the command is inline in the
document so the next session can re-measure rather than trust the prose.

## 4. Judgement

I did **not** re-read every document end to end. That would burn the context this session was meant to
preserve. Instead the handoff is built from what the repository already records — the module index, the
parity register, the decisions table, the journals — and each claim that could be measured was measured.

The one thing the handoff deliberately does **not** contain is a summary of the business rules themselves.
Duplicating them would create a second source of truth that goes stale; it points at the module docs
instead, which is the convention this project already uses everywhere else.

## 5. Files changed

Added:
- `docs/engineering/HANDOFF.md`

Modified:
- `AGENTS.md` — §8.1 flow-document rule, §8.2 resume procedure, flow document added to the ownership table
- `docs/engineering/PARITY_MATRIX.md` — coverage counts corrected 79 → 88
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 6. Next step

Continue module capture. **Stock / sales is the next module not yet walked through.** When it arrives:
follow HANDOFF §5, and finish by updating `END_TO_END_FLOW.md` — the rule now applies automatically.
