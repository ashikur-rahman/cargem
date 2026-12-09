# Design Reference — Conflict and Reconciliation

> **Purpose:** record the supplied design references, how they compare to what is already implemented,
> and the conflicts that require a decision. **Nothing has been changed in the implementation yet.**
> **Supplied:** `DESIGN.md` (design guidelines) and `SKILL.md` (CRM dashboard skill), 2026-12-08
> **Related:** [UI_UX_SPECIFICATION](./UI_UX_SPECIFICATION.md) · `frontend/src/styles/tokens.css`

---

## 1. What was supplied

| File | Installed at | Nature |
|---|---|---|
| `DESIGN.md` | `docs/architecture/DESIGN_REFERENCE.md` | A **visual style guide**: palette, typography, spacing, radius, component shapes |
| `SKILL.md` | `.commandcode/skills/crm-dashboard/SKILL.md` | A **build playbook** for a CRM pipeline dashboard: nine pages, tokens, motion, drag-and-drop, data contract |

The skill loads correctly — `name: crm-dashboard` matches its directory, description present.

## 2. The three-way conflict

There are now **three** design sources, and they disagree on the two most visible decisions: the accent colour
and the typeface.

| Aspect | `UI_UX_SPECIFICATION` (approved, implemented) | `DESIGN.md` (new) | `SKILL.md` (new) |
|---|---|---|---|
| **Accent** | `#14413B` deep racing green | `#3DBFAA` teal | `--hl` lime `#E4F58A`, four palettes |
| **Canvas** | `#F7F7F5` warm grey | `#F5F7F9` cool grey | `#F3F5F4` tinted grey |
| **Body font** | **Inter** | Inter or similar | **Schibsted Grotesk** — *"avoid the overused AI defaults (Inter, DM Sans, Plus Jakarta, Figtree)"* |
| **Display font** | — | Inter Semibold–Bold | **Funnel Display** |
| **Card radius** | 14px | 10–12px | **18px** |
| **Sidebar** | 248px | ~190px | ~228px |
| **Animated KPI counters** | **Explicitly forbidden** | Not mentioned | **Required** (count-up) |
| **Confetti** | **Explicitly forbidden** | Not mentioned | **Required on Won** |
| **Motion** | Not specified | Subtle shadows only | Full anime.js choreography |
| **Dark mode** | Not mentioned | Not mentioned | Required, four palettes |
| **Zero-padded numbers** | Not specified | Not specified | **Forbidden** |

### 2.1 The two direct contradictions

**Typography.** `SKILL.md` says in terms: *"Avoid the overused AI defaults (Inter…)"*. The implemented token
file is `--font-sans: "Inter"`. These cannot both stand.

**Motion.** `UI_UX_SPECIFICATION` §1 says *"What to avoid explicitly: … animated KPI counters, confetti"*. The
skill **requires** both — count-up numbers on every KPI card, and a confetti burst when a deal is dragged to
Won. This is not a difference of taste; it is one document forbidding what another mandates.

**A third, subtler one.** The existing spec is written for a **fleet-management** reference — *"The reference is
a premium fleet-management SaaS"* — while the new skill is a **CRM pipeline** reference. That is reasonable,
because the two are for different screens. But it means the product now has two visual dialects unless one is
declared authoritative for the shell and the other for the CRM board.

## 3. What I have not done, and why

**I have not changed `tokens.css`.** Three reasons:

1. **It would silently reverse an approved decision.** `UI_UX_SPECIFICATION` is approved and the palette is
   described as *"defined once so that a theme change is one edit"*. Changing the accent from deep green to
   teal, and Inter to Schibsted Grotesk, is a redesign of every implemented screen — sign-in, dashboard, users,
   roles.
2. **The two new documents disagree with each other anyway** on card radius (12 vs 18px), sidebar width
   (190 vs 228px) and canvas tint. Picking one at random would be an unrecorded decision.
3. **The brief itself says**: *"If design instructions conflict with existing approved client requirements,
   document the conflict rather than silently choosing one."* That is what this document does.

## 4. What I recommend

### 4.1 Adopt the *system*, keep the *hue*

| Decision | Recommendation | Why |
|---|---|---|
| **Structure, spacing, radius scale, motion, dark mode, four palettes** | **Adopt from `SKILL.md`** | Genuinely better specified than the current doc, and the tokens are property-based so they cost nothing to add |
| **Accent hue** | **Your call** — see §5 | Both are defensible; only you know which the client will recognise |
| **Typography** | **Adopt Funnel Display + Schibsted Grotesk** if the accent changes; otherwise keep Inter | Splitting them produces a hybrid nobody chose |
| **Confetti and count-ups** | **Permit but default off**, behind a motion preference | They are delightful in a demo and irritating at 200 rows a day; the skill already ships a reduced-motion path |

### 4.2 Two visual dialects, declared explicitly

The CRM pipeline board is a **different kind of screen** from the vehicle record — dense kanban and drag
interaction versus a form-heavy detail page. It is reasonable for them to differ, but the split must be **named**:

| Surface | Dialect |
|---|---|
| Shell, auth, admin, vehicle record, settings | **Cargem core** — the existing calm, dense, data-honest style |
| CRM boards, pipeline, forecast, inbox | **Pipeline style** — cards, drag, pastel stage colours |

Both draw from **one token file**; the pipeline dialect adds stage and health tokens rather than replacing the
core palette. That is the only way two styles stay coherent across six years.

## 5. What I need from you

**One question, and it is a question of identity rather than engineering:**

> **Which accent does Cargem's product carry — the deep racing green that is implemented today, or the teal
> from the new design?**

| Option | Consequence |
|---|---|
| **A. Deep green** (`#14413B`), keep Inter | Nothing changes; the new skill's *structure* is adopted but its palette is not. The existing screens stay as they are. |
| **B. Teal** (`#3DBFAA`) + Schibsted Grotesk / Funnel Display | Matches the new references exactly. **Every implemented screen is restyled** — sign-in, dashboard, users, roles — and `tokens.css` is rewritten. |
| **C. Teal accent, keep Inter** | Half-way: new colour, existing type. Cheap, but neither document's recommendation. |
| **D. Two dialects** (§4.2) — core screens keep green, CRM boards use the pipeline palette | Coherent if named; more tokens to maintain. |

**My recommendation is B**, because the client has now twice sent design references with a teal/mint family and
the green was my own choice rather than a client instruction. But it is a visible change to work you may already
have shown someone, so I will not make it silently.

## 6. Also required before UI work, and not yet supplied

| Item | Why it matters |
|---|---|
| **The `.github` templates** | Required by the governance section; not present in the repo |
| **Confirmation of the Phase 1 permission scope** (31 vs 44) | Asked last session; still open |
| **The authentication identity model** (username vs email) | Asked last session; still open — and the code is email-only while the brief requires usernames |

## 7. What I can do now, regardless of §5

- **Adopt the skill's token *structure*** — semantic roles (`--hl`, `--c1…c4`, `--ink`, `--up/--down/--warn`),
  radius scale, shadow scale — mapped onto the existing values, so switching the hue later is one line
- **Build the UI/UX compliance checklist**: every rule in both documents, mapped to the screens that must obey
  it, with conflicts marked
- **The screen inventory** for Phase 1
- **The `.github` templates**

None of those commits to a colour.
