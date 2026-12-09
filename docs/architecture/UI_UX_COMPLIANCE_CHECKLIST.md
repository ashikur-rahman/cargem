# UI/UX Compliance Checklist — Phase 1

> **Purpose:** map every design rule from the client's `DESIGN_REFERENCE.md` and the `crm-dashboard` skill to the
> screens that must obey it, and mark the points where the two sources disagree.
> **Status: RESOLVED 2026-12-08.** `ADR-072`: the skill is authoritative on conflict, **Ocean Teal** is primary.
> Every row marked **CONFLICT** below is now resolved in favour of the skill; the marks are retained to show
> what was decided and why. Implementation status is tracked in the screen matrix (§8).
> **How to use it:** a screen is not complete until every applicable row is ticked. It is a review instrument,
> not decoration.

---

## 1. Legend

| Mark | Meaning |
|---|---|
| **C** | From Cargem's `DESIGN_REFERENCE.md` (the client's style guide) |
| **S** | From the `crm-dashboard` skill |
| **B** | Agreed by both |
| **CONFLICT** | The two sources disagree — **do not implement until `DESIGN_CONFLICTS` §5 is answered** |

---

## 2. Token rules

| # | Rule | Source | Applies to | State |
|---|---|---|---|---|
| 1 | One token file defines every colour; **no raw hex outside it** | B | All | Agreed |
| 2 | Primary accent on CTAs, active nav, progress, badges, links | C | All | **CONFLICT** — green `#14413B` vs teal `#3DBFAA` |
| 3 | Secondary accent for lighter fills and hover | C | All | **CONFLICT** — same decision |
| 4 | Canvas: page background, surface: cards | B | All | Values differ (`#F7F7F5` vs `#F5F7F9`), same intent |
| 5 | Border `1px` on cards; low-contrast table dividers | B | All | Agreed |
| 6 | **No coloured left-border on active/selected items** — use tinted background, weight or colour | S | All | Agreed, and it contradicts nothing |
| 7 | Status colours are **soft pastel fills**, never saturated | B | Status chips, badges | Agreed — C says "soft", S says "soft pastel" |
| 8 | Error = soft pink `#FEE2E2`, never harsh red | C/S | Overdue, validation | Agreed |
| 9 | Warning = amber for stale/ageing | B | Ageing stock, stale deals | Agreed |
| 10 | Success = soft green for won/passed | B | Won deals, passed MPI | Agreed |
| 11 | Contrast ≥ 4.5:1 for body, 3:1 for large text | B | All | **Must be re-verified after the accent decision** |

## 3. Typography

| # | Rule | Source | Applies to | State |
|---|---|---|---|---|
| 12 | Primary font is Inter or a similar geometric sans | C | All | **CONFLICT** — S says *"avoid Inter"*, mandates Schibsted Grotesk |
| 13 | Display face for headings and big numbers | C/S | KPI values, page titles | **CONFLICT** — C uses Inter Semibold; S uses Funnel Display |
| 14 | Page titles 24–28px, semibold–bold, tight tracking | C | Every page | Agreed |
| 15 | Body ~14px, line height ~1.5 | B | All | Agreed |
| 16 | Section labels 11–12px, muted, uppercase with tracking | C/S | Card headers, table headers | Agreed |
| 17 | **Tabular numerals on figures that change** | S | KPI cards, count-ups | Agreed — avoids jitter |
| 18 | **Never zero-pad numbers under 10** — `7`, not `07` | S | Key No., counts, dates | Agreed |
| 19 | Currency right-aligned, two decimals, monospaced digits | C | Money anywhere | Agreed |

## 4. Layout and shape

| # | Rule | Source | Applies to | State |
|---|---|---|---|---|
| 20 | Fixed left sidebar with icon + label nav | B | Shell | **CONFLICT** — 248px implemented, 190px C, 228px S |
| 21 | Top bar ~56px with search, controls, avatar | B | Shell | Agreed |
| 22 | Card radius 10–12px | C | All cards | **CONFLICT** — 18px in S, 14px implemented |
| 23 | Buttons and inputs ~8px radius | C | Forms | Agreed |
| 24 | Badges/chips 6–7px radius; status pills ~20px | C/S | Badges | Agreed |
| 25 | Card padding 16–20px; gap between cards 12–16px | C | All | Agreed |
| 26 | Shadows **subtle** — `0 1px 4px rgba(0,0,0,.06)`; no heavy elevation | B | All | Agreed |
| 27 | Hover lifts a card 2–3px | S | Interactive cards | Agreed |

## 5. Components

| # | Rule | Source | Applies to | State |
|---|---|---|---|---|
| 28 | Primary button: accent fill, white text, ~8px radius, 32–36px tall | C | All CTAs | **CONFLICT** — accent pending |
| 29 | Ghost/secondary button: white, border, dark text | B | Toolbars, toggles | Agreed |
| 30 | Icon-only buttons round or rounded-square, light grey | B | Row actions | Agreed |
| 31 | Lucide-style line icons, ~16–18px, stroke ~1.5, monochrome | B | All | Agreed |
| 32 | **Icons carry meaning, not coloured dots** — stage and status have real icons | S | Pipeline, status | Agreed |
| 33 | KPI card: label, icon square, large value, trend chip, sparkline | C/S | Dashboards | **CONFLICT** — sparkline and count-up are S-only; count-up forbidden by the approved spec |
| 34 | Kanban column header: stage, count, total | B | Pipeline board | Agreed |
| 35 | Two-panel inbox: list left, thread right | C/S | Inbox | Agreed |
| 36 | Semi-circular attainment gauge | S | Forecast | S only; not in C — permitted, not required |
| 37 | Tables: header on muted surface, **no vertical grid lines**, hairline rows | C | All tables | Agreed |

## 6. Motion

| # | Rule | Source | Applies to | State |
|---|---|---|---|---|
| 38 | Animated KPI count-up | S | Dashboard | **CONFLICT** — `UI_UX_SPECIFICATION` §1 **forbids** animated counters |
| 39 | Confetti on Won | S | Pipeline drag | **CONFLICT** — `UI_UX_SPECIFICATION` §1 **forbids** confetti |
| 40 | Page enter: fade + stagger cards | S | All pages | Additive; permitted |
| 41 | Drag ghost follows pointer, siblings FLIP, spring on drop | S | Deal board | Permitted |
| 42 | **Reduced motion: skip all animation, render final state** | B (accessibility) | All | **Mandatory regardless of the conflict** |
| 43 | Content never depends on animation to appear | B | All | Mandatory |

**Rows 38 and 39 need an explicit decision, not a default.** They are the two places where one approved
document forbids what another requires. The recommendation in `DESIGN_CONFLICTS` §4.1 is **permit but default
off**, behind a motion preference — delighted in a demo, irritating at 200 rows a day.

## 7. Accessibility — non-negotiable, no conflict

| # | Rule | Applies to |
|---|---|---|
| 44 | Every interactive element keyboard reachable | All |
| 45 | Visible focus indicator on every focusable element | All |
| 46 | Never colour alone as the only carrier of meaning — pair with icon or text | Status, stage, temperature, alerts |
| 47 | Form fields labelled, errors associated and announced | All forms |
| 48 | Dialogs trap focus and restore it on close | Modals, drawers |
| 49 | Every page implements loading, empty, error and **403** states | All pages |
| 50 | `document.scrollWidth` equals viewport width at 390px | All pages |
| 51 | axe reports no serious or critical issues | All pages |

## 8. Screen coverage matrix

Which rules apply to which Phase 1 screen. **A blank is a gap to note, not a pass.**

| Screen | Tokens | Type | Layout | Components | Motion | A11y | State |
|---|---|---|---|---|---|---|---|
| Sign in | 1–11 | 12–19 | 20–21 | 28–31 | 40, 42 | 44–51 | Implemented; accent pending |
| 2FA verify / enrol | 1–11 | 12–19 | — | 28–31 | 40, 42 | 44–51 | Sign-in has the code field; **enrolment and restricted-session pages not built** |
| Dashboard | 1–11 | 12–19 | 20–27 | 33 | 38, 40, 42 | 44–51 | Implemented; 38 CONFLICT |
| Users list / detail | 1–11 | 12–19 | 20–27 | 31, 37 | 40, 42 | 44–51 | Implemented |
| Roles / permissions | 1–11 | 12–19 | 20–27 | 28–37 | 40, 42 | 44–51 | Implemented |
| Connector dashboard (new) | 1–11 | 12–19 | 20–27 | 28–37 | 40, 42 | 44–51 | **Not built** |
| Connector config (new) | 1–11 | 12–19 | 20–27 | 28–31 | 40, 42 | 44–51 | **Not built** |
| Lead inbox (new) | 1–11 | 12–19 | 20–27 | 33–37 | 38, 40, 42 | 44–51 | **Not built** |
| Lead detail (new) | 1–11 | 12–19 | 20–27 | 31, 37 | 40, 42 | 44–51 | **Not built** |
| Lead board (new) | 1–11 | 12–19 | 20–27 | 32, 34 | 39–42 | 44–51 | **Not built** |
| Deal board (new) | 1–11 | 12–19 | 20–27 | 32, 34 | 39–42 | 44–51 | **Not built** |
| Vehicle list (new) | 1–11 | 12–19 | 20–27 | 31, 37 | 40, 42 | 44–51 | **Not built** |
| Vehicle detail (new) | 1–11 | 12–19 | 20–27 | 28–37 | 40, 42 | 44–51 | **Not built** |
| Global settings (new) | 1–11 | 12–19 | 20–27 | 28–31 | 40, 42 | 44–51 | **Not built** |

**Twelve of fourteen Phase 1 screens do not exist yet.** That is worth stating plainly: the design work ahead is
almost entirely new screens, so the token decision matters before any of them is built rather than after.

## 9. What is ready to adopt now, without the colour decision

| Adoptable today | Why it is safe |
|---|---|
| Token **structure** — semantic roles rather than named colours | `--hl`/`--ink`/`--c1…c4` can hold either palette |
| Radius and shadow **scales** | Values differ but the scale shape does not |
| Spacing and grid rules | Agreed by both sources |
| Component specifications | Independent of hue |
| Motion recipes | Reusable whichever accent wins |
| Accessibility rules | Non-negotiable and conflict-free |
| Icon vocabulary | Lucide, agreed |

## 10. Blocked — do not implement

| Blocked | Waiting on |
|---|---|
| Any palette or typeface change to `tokens.css` | `DESIGN_CONFLICTS` §5 |
| Restyling the four implemented screens | Same |
| Count-up counters and confetti | Rows 38–39 decision |
| Any new Phase 1 screen's visual design | Same as above |
