# Session 2026-12-07 (close) — Analysis complete; development starts next session

> **Goal:** record the day's work, verify everything is pushed, and set tomorrow's agenda.
> **Status:** complete. Documentation only. Working tree clean, all pushed.

## 1. What happened today — five sessions of work

| Commit | What |
|---|---|
| `93c318c` | Automated lead acquisition; multi-vehicle leads and deals (two real schema conflicts) |
| `0b09152` | Four decisions: provider access and accounting stay open; stage scope confirmed |
| `09d1075` | CRM configuration from reference screens — pre-set items deactivated, never deleted |
| `0b087d2` | Six client decisions; the missing `DEPOSIT` status |
| `7e81f90` | **VAT schemes corrected** — three defects found, both worked examples verified |
| plus earlier | Queue decisions, PX evaluation, booking/diary captures, skills installed |

**The VAT correction was the most consequential work of the day.** Three defects that would have produced
wrong money: margin-scheme "profit" was gross margin (overstated by £333.33 per sale), standard-scheme
`vat_payable` was output VAT rather than the HMRC liability, and the glossary contradicted both. A test family
that had been *claimed* to exist for five weeks did not.

## 2. Measured state at close

| | |
|---|---|
| Functional requirements | **414** |
| User stories | **219** |
| Acceptance criteria | **644** |
| Tests | **309** |
| Endpoints | **152** |
| Permissions | **44** |
| ADRs | **71** (1 provisional — `ADR-071`) |
| Module specifications | **14** |
| Parity rows | **206**, measured |

`doc-lint` passes. `verify-vat-examples.mjs` passes: 14 assertions, 0 failures.

## 3. The readiness assessment

`docs/engineering/DEVELOPMENT_READINESS.md` is new and answers the question asked at the end of the session:
**how confident are we to start admin/user access, CRM and inventory?**

| Area | Readiness | Can start? |
|---|---|---|
| Admin / user access (`MS-R1`) | **High** | **Yes — no further answers needed** |
| Inventory (`MS-R2`) | High, two gaps | Yes, except the profit column |
| CRM (`MS-R4`) | Medium-high | Yes, except live provider connections |

**Recommendation recorded: build `MS-R1` first.** Not for process reasons — inventory and CRM screens both
need `@PreAuthorize`, field gating and the menu, and retrofitting authorisation onto built screens is the most
expensive mistake available. It is also the highest-confidence area, so it carries the least rework risk.

## 4. The four questions, and what each costs if unanswered

| # | Question | Cost of not answering |
|---|---|---|
| **1** | The real vehicle status list and order | Every inventory report filters wrongly |
| **2** | The dealer margin formula — 20% of *what*? | The profit column cannot be built; guessing produces confident wrong money |
| **3** | Is a "sales team" a concept Cargem has today? | The manager → controller → team → salesperson distribution cannot be modelled |
| **4** | The real sales stages, in order | A board seeded from a SaaS company's stages is reorganised on day one |

Questions **2** belongs with the accountant, alongside `BD-019` (per-vehicle invoicing) and `OD-PAY-1` (tax
point) — they are one conversation.

## 5. Tomorrow's agenda

1. **Answer the four questions above**, or explicitly accept the interim assumptions recorded in
   `DEVELOPMENT_READINESS` §5.
2. **Resume with new features and planning to build**, as the client intends.
3. **Add skills and start the design work** — the 27 pinned skills are installed and travelling with the repo;
   `frontend-ui-engineering`, `accessibility-engineering`, `api-and-interface-design` and
   `browser-testing-with-devtools` are the four relevant to the design phase.
4. **Begin the system** — the recommendation is `MS-R1` authorisation core first.

## 6. What is deliberately not done

- **No code.** The client has asked for planning and documentation, then design, then build. That sequence is
  being respected.
- **No accounting blocker closed.** `ADR-071` remains provisional; `BD-012`, `OD-PAY-1`, `OD-VAT-1` and
  `OD-VAT-3/4` remain open because they need the accountant.
- **No provider assumed.** All four marketplace adapters and the mailbox remain behind readiness checklists.

## 7. Files added today (close)

- `docs/engineering/DEVELOPMENT_READINESS.md` — the gap analysis and confidence assessment
- `docs/journal/2026-12-07-session-close.md` — this entry

## 8. How to resume

```bash
git pull origin docs/rebaseline
node scripts/session-start.mjs
```

Then read, in this order:

1. `docs/engineering/DEVELOPMENT_READINESS.md` — what is ready and what is blocked
2. `docs/engineering/HANDOFF.md` — position and conventions
3. `docs/engineering/IMPLEMENTATION_ROADMAP.md` §1a — the build order rule

The chat does not travel between machines. Everything above is committed.
