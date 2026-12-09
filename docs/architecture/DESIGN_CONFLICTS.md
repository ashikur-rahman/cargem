# Design Reference — Conflict and Reconciliation

> **Status: RESOLVED 2026-12-08.** The client decided: **where the design sources conflict, `SKILL.md` wins**,
> and **Ocean Teal is the primary palette**. Recorded as `ADR-072` and implemented in
> `frontend/src/styles/tokens.css`. This document is retained as the record of what conflicted and why, not as
> an open question.
>
> **Purpose:** record the supplied design references, how they compare to what is already implemented,
> and the conflicts that required a decision.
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

## 5. The decision — made 2026-12-08

> *"If there is anything conflicted take the final decision from Skill.md file."*
> *"…and I want `data-palette="ocean"` … this palette to implement primarily."*

**Option B was chosen: the skill is authoritative, Ocean Teal is primary.**

| Aspect | Resolved to |
|---|---|
| Design authority on conflict | **`SKILL.md`** |
| Accent | **Ocean Teal** — `#BDEBF0` light, `#6FD3E0` dark |
| Body / display type | **Schibsted Grotesk** / **Funnel Display** (Inter removed) |
| Card radius | **18px** |
| Sidebar | **228px** |
| Animated counters, confetti | **Permitted** — supersedes the earlier prohibition |
| Dark mode | **Wired**, with a pre-paint script and no flash |

**Documented deviation — accessibility.** Four of the skill's light-mode foregrounds measured below WCAG AA
and were darkened minimally, keeping the hue. `ADR-072` lists the before/after ratios;
`frontend/src/styles/tokens.test.ts` asserts them so they cannot regress.

**A new token role, `--color-on-accent`.** The implemented screens used white text on a dark accent; Ocean
Teal's highlight is a light pastel, so white would have measured about 1.3:1. Accent is now a **fill** with
`--ink` text, and accent-coloured *text* uses `--color-accent-text`.

## 5a. The superseded question, retained for the record

> **Which accent does Cargem's product carry — the deep racing green that is implemented today, or the teal
> from the new design?**

| Option | Outcome |
|---|---|
| A. Deep green (`#14413B`), keep Inter | Not taken |
| **B. Skill authoritative, Ocean Teal + Schibsted Grotesk / Funnel Display** | **CHOSEN 2026-12-08** |
| C. Teal accent, keep Inter | Not taken — would match neither document |
| D. Two named dialects (core green, CRM pipeline palette) | Not taken — one system is simpler to keep coherent |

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
