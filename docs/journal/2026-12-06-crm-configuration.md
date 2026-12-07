# Session 2026-12-06 (sixth) — CRM configuration from the reference screens

> **Goal:** add the capabilities shown in the Pipedrive and monday.com screenshots to the CRM module.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. The rule the client gave, which governs the whole module

> *"This will be pre-set and any new thing they want to add can add, but **cannot delete pre-set**."*

That is the most important sentence in this batch, and it is a good rule. It became `ADR-068` and `CFG-R-2`:

**Configuration is additive. Pre-set items are renamed, reordered and deactivated — never deleted.**

Why it matters more than it looks: deleting the `Proposal Made` stage would silently rewrite last quarter's
conversion funnel, because the deals that passed through it lose their definition. Deactivation gives the same
day-to-day result — it disappears from the picker — while the history stays true. Same principle already applied
to documents and audit history: **retire, never erase.**

It also produced a rule the reference product does not state but clearly needs: **a stage cannot be deactivated
while deals sit in it** (`CFG-R-20`). Deals are moved first, and the refusal names them.

## 2. The warning in the reference that I turned into a rule

Pipedrive warns: *"Reordering stages might have unwanted effects — if you rely on statistics you might not see
entirely correct numbers looking back on your data."*

That warning is correct, and the fix is not to forbid reordering — managers legitimately need it. `CFG-R-18`
keeps the **order in force at the time of each change**, so a historical funnel is read against the
configuration that applied then. The warning stays in the UI; the data stops lying.

## 3. What was added

| Area | Rules | Notable decision |
|---|---|---|
| Custom fields | `CFG-R-7…14` | **A field's type cannot change once data exists** — silently reinterpreting `"approx 12k"` as a number is how data is lost |
| Pipeline stages | `CFG-R-15…22` | Probability is a **property of the stage**, with a justified per-deal override; letting every rep set their own optimism makes the forecast unreviewable |
| Lost reasons | `CFG-R-23…27` | Reason **required** from the list, comment **optional and additional** — twelve spellings of "went elsewhere" is not a trend |
| Activity types | `CFG-R-28…31` | Deactivated types vanish from the picker but **stay attached to records and appear in reports** |
| Labels | `CFG-R-32…35` | Palette-constrained colour, and **never a stage or temperature** — labels become a shadow pipeline if allowed to drive workflow |
| Saved filters | `CFG-R-36…40` | Server-side over a whitelist with bound parameters, never string-concatenated SQL |
| Record history | `CFG-R-41…45` | One filterable timeline, **built from `change_log` and activities — no second history store** |

## 4. Two things I deliberately did not copy

**The telephony and mailbox integration.** The reference offers "make calls from web app", "transfer to your
phone" and a Sales Inbox product. `CFG-R-49/50` draw the line: **logging and composing** an email inside Cargem is
useful with no external account; **connecting to a mailbox** needs OAuth and a provider the client has not
chosen. The client's earlier decision excluded calendar sync as a *prerequisite*, which is not the same as
excluding in-app email.

**The visual language.** The screenshots are evidence of **capability**, not a template. Dense multi-tier
navigation, three-pane layouts and the vendor's vocabulary belong to the vendor. `CFG-R-32` already forces
palette-constrained colours rather than arbitrary hex; `PIPE-R-11` requires every transition to be reachable by
keyboard, which a drag-only board is not. The capability list was worth taking; the appearance is Cargem's own.

## 5. A defect the linter caught in my own earlier work

Adding `crm.configure` surfaced that `crm.activity.reminder.configure` — a **three-segment** capability name I
wrote in the previous session — was invisible to the linter's `module.action` grammar. It was a phantom grant:
present in the prose, unseen by validation. Folded into `crm.configure` and gone.

That is the second time this convention slip has appeared. Worth noting plainly: the linter's grammar is the
convention, and a name it cannot parse is a name it cannot check.

## 6. Files created

- `docs/product/modules/M-CRM-CONFIG.md` — 53 rules across stages, fields, reasons, types, labels, filters and
  history, plus an explicit "what we should not copy" table

## 7. Files amended

- `docs/engineering/DECISIONS.md` — `ADR-068`
- `docs/architecture/SECURITY_DESIGN.md` — `crm.configure` (capability 40), granted to System Admin and Sales
  Manager; the phantom three-segment grant removed
- `docs/architecture/API_SPECIFICATION.md` — 11 configuration endpoints, **no DELETE on any of them**; total
  measured at 135
- `docs/architecture/UI_UX_SPECIFICATION.md` — 5 configuration routes and the deactivate-never-delete rule
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-CFG-001…017`
- `docs/product/USER_STORIES.md` — `US-CFG-001…009`, `AC-US-CFG-001…009`
- `docs/engineering/TESTING_STRATEGY.md` — `TST-CFG-001…009`
- `docs/TRACEABILITY_MATRIX.md` — 17 rows
- `docs/product/END_TO_END_FLOW.md` v1.13
- `docs/engineering/PARITY_MATRIX.md` — `PAR-261…269`; **188 rows, measured**
- `docs/README.md`, `docs/CHANGELOG.md`

## 8. Verified

`doc-lint` passes: **352 FRs, 190 stories, 566 acceptance criteria, 275 tests, 135 endpoints, 40 permissions.**

Parity re-counted by script: **188 unique rows** (186 NEW, 1 GREEN, 1 DEFERRED).

## 9. Open questions

The reference screens answer "what is possible", not "what Cargem does". Seven questions are recorded in
`M-CRM-CONFIG` §12; the three that matter most:

- **`OD-CFG-1`** — what is the **real pre-set stage list** for Cargem's sales process? `CFG-R-2` needs a starting
  set that is actually right, and the reference stages are a SaaS company's.
- **`OD-CFG-4`** — what are the pre-set **lost reasons** for a car dealership? "Trial expired" is not one.
- **`OD-CFG-2`** — should stages carry **probability** at all, or is Cargem's funnel purely categorical?

## 10. Next step

The second batch of screenshots has not arrived yet. When it does, the same method applies: read for
**capability**, not appearance, and check every claim against what already exists before adding a rule.
