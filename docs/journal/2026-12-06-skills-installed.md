# Session 2026-12-06 — Skills installed, and the design standard set

> **Goal:** pull the repo, install the design skills, and have them ready for today's module work.
> **Status:** complete. Skills installed and validated; no product documentation changed yet.

## 1. What arrived from the remote

Three commits since the last session:

- `974883d`, `ac0d901` — `skills-lock.json` committed and 27 skills pinned from
  `addyosmani/agent-skills`, so skill pins travel with the repository.
- `11dc9a7` and `docs/journal/2026-12-05-sequencing-correction.md` — a correction session that fixed two
  live documentation defects and added `ADR-061`.

**That correction is worth reading.** The previous session (mine) had recorded the client's "start with
inventory and CRM" by **relabelling milestones** — `MS-R3` became CRM and `MS-R4` became the deal module, in
one table only. That broke `AGENTS.md` §10 ("do not renumber, reuse or recycle an ID") and left the roadmap
contradicting itself in two other sections, plus ~450 requirement references meaning the old thing.

The fix is the right one: **a milestone id names a scope and is permanent; a client priority change is a build
order, never a relabel.** The order now lives in one place (`IMPLEMENTATION_ROADMAP` §1a and §2) and reads
`MS-R2` inventory → `MS-R4` CRM → `MS-R3` deal, which matches real dependency.

I am recording this here because it was my error, and the lesson belongs in the journal rather than only in
the ADR.

## 2. The skills were pinned but not installed

`skills-lock.json` listed 27 skills; none existed on disk. There is no `cmd` CLI on this machine (the shell
resolves `cmd` to the Windows command processor, and the desktop app ships no CLI binary), so
`cmd skills add` was not available.

**Installed directly from the pinned commit instead.** All 27 are now in `.commandcode/skills/`, which is
project-level, so they load for anyone who clones the repo.

| Installed | 27 |
|---|---|
| Validated (name matches directory, description present) | 27 |
| Failed | 0 |

The design-relevant four, which is what today needs:

| Skill | Use |
|---|---|
| **frontend-ui-engineering** | Production UI quality, the anti-"AI aesthetic" rules, WCAG 2.1 AA |
| **accessibility-engineering** | Deeper accessibility checks |
| **api-and-interface-design** | Contract design before the screens that consume it |
| **browser-testing-with-devtools** | Verifying the UI actually works |

The other 23 cover code review, testing, security, observability, planning and documentation — useful as the
build starts, and now available without a network call.

## 3. The integrity limitation, stated plainly

Each skill was fetched from the **immutable 40-character commit SHA** in the lock. That is a strong pin: the
commit cannot change.

However, **I could not reproduce the lock's `computedHash`** from the repository contents. I tested the file
alone, the file with LF and CRLF normalisation, trimmed variants, path-plus-content concatenations, a
directory walk, and manifest-of-hashes schemes — none produced the recorded value for
`frontend-ui-engineering`. It most likely hashes a GitHub tarball, whose bytes include archive metadata.

Rather than assert a hash I cannot verify, or silently skip the check, the install script pins the **commit**
and the journal records the limitation. `scripts/install-skills.mjs` documents the same. If the hash scheme is
later identified, the check should be added — the lock already carries the expected value.

## 4. What today's standard is

`frontend-ui-engineering` sets the bar for any screen built in this project. The rules that matter immediately
for a dealership DMS with 286k vehicles:

- **No generic AI look** — no purple gradients, no uniform card grids, no oversized padding. Use the design
  system's spacing scale and semantic colour tokens.
- **Semantic colour only** — no raw hex in pages; `AGENTS.md` §7 already says this, and now there is a
  skill-level reason.
- **Density is a feature** — every screen must implement loading, empty, error **and 403** states, which is
  already a project rule; a stock-dashboard layout that ignores information priority is now explicitly wrong.
- **Keyboard and screen reader first** — the workshop tablet and the sales desk both matter here.
- **Tablet-first for workshop screens** — gloves, one hand, landscape.

## 5. Files added

- `.commandcode/skills/<27 skills>/SKILL.md` — the installed skills, plus the `references/` files each ships.
- `scripts/install-skills.mjs` — re-installs any skill missing from the lock, skipping the ones present.
- `docs/journal/2026-12-06-skills-installed.md` — this entry.

## 6. Next step

Skills are ready. Today's work is **more features in the modules**, and the recorded blockers are unchanged:

- **`BD-004`** — which cancellations make a deposit refundable. Highest value.
- `OD-PAY-1` (tax point — the accountant), `OD-PAY-3`, `OD-PAY-4`, `OD-MET-1`, `OD-MET-2`.

I will ask which module to extend before writing, rather than guessing — the client's pattern has been one
module at a time, and that has produced the best specifications.
