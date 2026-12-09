# Session 2026-12-08 — Design references installed, and a three-way conflict recorded

> **Goal:** adopt the supplied `DESIGN.md` and `SKILL.md` as mandatory UI/UX references.
> **Status:** adopted as references. **No implementation changed** — a decision is needed first.
> **Client said:** *"adopt this now"* · *"I am answering the rest of the questions next"*

## 1. What was installed

| File | Location | Validated |
|---|---|---|
| `DESIGN.md` | `docs/architecture/DESIGN_REFERENCE.md` | Marked as the mandatory client style guide |
| `SKILL.md` | `.commandcode/skills/crm-dashboard/SKILL.md` | Frontmatter valid; `name` matches directory; description present |

Two supporting documents were written:

- `docs/architecture/DESIGN_CONFLICTS.md` — the reconciliation, the options, the recommendation
- `docs/architecture/UI_UX_COMPLIANCE_CHECKLIST.md` — 51 rules mapped to 14 Phase 1 screens

`.github/` now exists with `feature_request.md`, `bug_report.md` and `pull_request_template.md`, which the
governance section required and the repository did not have.

## 2. The conflict, stated plainly

There are now **three** design sources and they disagree on the two most visible things.

| Aspect | Approved & implemented | `DESIGN.md` | `SKILL.md` |
|---|---|---|---|
| Accent | `#14413B` **deep racing green** | `#3DBFAA` **teal** | lime `#E4F58A`, four palettes |
| Body font | **Inter** | Inter or similar | **Schibsted Grotesk** — *"avoid Inter"* |
| Card radius | 14px | 10–12px | 18px |
| Sidebar | 248px | ~190px | ~228px |
| Animated counters | **forbidden** | not mentioned | **required** |
| Confetti | **forbidden** | not mentioned | **required** |

### 2.1 Two are direct contradictions, not preferences

**Typography.** The skill says in terms: *"Avoid the overused AI defaults (Inter…)"*. `tokens.css` line 37 is
`--font-sans: "Inter"`. Both cannot stand.

**Motion.** `UI_UX_SPECIFICATION` §1 reads: *"What to avoid explicitly: … animated KPI counters, confetti"*. The
skill **requires** both. One approved document forbids what another mandates.

## 3. What I deliberately did not do

**I did not change `tokens.css`.** Three reasons, and the third is the client's own instruction:

1. It would **reverse an approved decision** silently, restyling all four implemented screens — sign-in,
   dashboard, users, roles.
2. The two new sources **disagree with each other** on radius, sidebar and canvas tint, so "adopt this now"
   has no single meaning.
3. The brief: *"If design instructions conflict with existing approved client requirements, document the
   conflict rather than silently choosing one."*

## 4. What I recommend

**Adopt the skill's *system*, and decide the *hue* separately.**

- **Structure, spacing, radius scale, motion recipes, dark mode, four palettes** — adopt from the skill. It is
  materially better specified than the current document, and the tokens are property-based so they cost nothing.
- **Accent and typeface** — one decision, yours. The green was **my** choice; the teal and the typefaces came
  from the client twice now.
- **Confetti and count-ups** — permit but **default off**, behind a motion preference. Delightful in a demo,
  irritating at 200 rows a day; the skill already ships a reduced-motion path.
- **Two dialects, named explicitly** — core screens (auth, admin, vehicle record, settings) keep the calm dense
  style; the CRM pipeline boards use the card/drag pastel treatment. Both from one token file, so the pipeline
  dialect *adds* stage and health tokens rather than replacing the palette.

## 5. The screen reality check

The compliance matrix is worth reading for one number: **12 of 14 Phase 1 screens do not exist yet.**

| Exists | Does not exist |
|---|---|
| Sign-in, dashboard, users, roles | 2FA verify/enrol, connector dashboard, connector config, lead inbox, lead detail, lead board, deal board, vehicle list, vehicle detail, global settings |

That makes the token decision **cheap to make now and expensive to make later** — there is almost no screen to
restyle today, and there will be fourteen next month.

## 6. Files added

- `docs/architecture/DESIGN_REFERENCE.md` — the client's guide, marked mandatory
- `docs/architecture/DESIGN_CONFLICTS.md` — the three-way reconciliation and the decision required
- `docs/architecture/UI_UX_COMPLIANCE_CHECKLIST.md` — 51 rules, 14 screens, blocked items marked
- `.commandcode/skills/crm-dashboard/SKILL.md` — the build playbook
- `.github/ISSUE_TEMPLATE/feature_request.md`, `bug_report.md`, `pull_request_template.md`

## 7. Files amended

- `AGENTS.md` — new **§8c Design sources**, so a future session cannot miss the conflict: read both documents
  before designing anything, and never pick a side silently
- `docs/README.md` — the three design documents indexed

## 8. Verified

`doc-lint` passes: 414 FRs, 219 stories, 644 acceptance criteria, 309 tests.
Skill frontmatter validated. `.github` templates confirmed on disk.

**No application code, token file, migration or schema was changed.**

## 9. The one question that unblocks UI work

> **Which accent does Cargem's product carry — the implemented deep racing green, or the supplied teal?**

| Option | Consequence |
|---|---|
| A. Keep green, keep Inter | Nothing changes; skill structure adopted, palette not |
| **B. Teal + Schibsted Grotesk / Funnel Display** *(recommended)* | Matches both supplied references; all four implemented screens restyled |
| C. Teal accent, keep Inter | Cheap, but matches neither document |
| D. Two named dialects | Core screens green, CRM boards pipeline palette |

Nothing else in the design work is blocked by this — the token structure, component specs, motion recipes,
accessibility rules and icon vocabulary can all be laid down against either answer.
