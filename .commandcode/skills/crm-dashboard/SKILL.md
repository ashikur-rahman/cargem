---
name: crm-dashboard
description: Design and build the front end of a CRM / sales pipeline dashboard in a soft pastel "Closely" style - drag-and-drop deal board, per-contact timelines, activity feed, forecast charts, inbox, reports and settings - with switchable color palettes, dark mode and crafted anime.js micro-animations, wired to the user's own data. Use this skill whenever someone asks for a CRM, sales dashboard, pipeline tracker, deal board, kanban for deals, sales forecast view, account or contact manager, revenue or quota dashboard, or "a HubSpot/Pipedrive-style UI", even if they only ask for one piece of it (just a deal board, just a forecast chart). UI only; no backend.
---

# CRM / Sales Pipeline Dashboard

Build a calm, fast CRM front end for SaaS founders and agency owners: white cards on a pale canvas, one bright highlight color for "things you can act on", soft pastel data colors, and motion that makes every number feel alive. The user brings the data; you build the UI around a clean data contract so their records plug straight in.

Research behind the feature set: reps hate CRMs that feel like data-entry for managers. What they want is a quick deal board, next steps that never fall through, deals at risk surfaced automatically, a forecast that shows Commit vs Best case, and AI that suggests (never acts) - so every page below exists to answer "what should I do next?".

---

## 0. The Cargem look (ADR-141, wins over the rest of this file)

The client approved this on 2026-12-24. For Cargem it replaces the typefaces, pastel colors, button shape and mobile
layout described below; everything it does not mention still applies. Values live in `frontend/src/styles/tokens.css`.

- **Type**: the system font on Apple devices, self-hosted Inter elsewhere. One family. Page title 28px/600, section heading
  17px/600, body 14px, smallest text 12px (count badges 11px). Tighter letter spacing as text grows. Never uppercase
  headings or labels. On a phone: title 32px/700, body 17px, fields at least 16px so iPhones do not zoom.
- **Color**: canvas `#f5f5f7`, white cards, ink `#1d1d1f`, secondary text `#66666b`. One accent, deep teal `#0b6472` with
  white text, only for what can be pressed or is chosen. Red means overdue, amber due soon.
- **Schemes (ADR-147)**: Teal is the default; Lime, Lilac and Peach are a person's own choice, from the swatches in the top
  bar. Each has one deep accent. The pastels of section 3 are for swatches, soft fills and charts, not for buttons. Status
  colors are shared and never change with the scheme.
- **Registration**: a white plate, blue band on the left, black bold letters (`.reg-plate`), the same in every theme.
- **Shape**: cards 18px corners with no border or shadow; only what floats has a shadow. Buttons are 36px pills. One
  primary button per area.
- **Lead cards on the board** are the exception: square corners.
- **Lead page (ADR-158)**: one white surface in the shell, a bar on top, the customer left, tabs right. The open tab is underlined
  in ink; a value that can be changed is a white pill with a chevron and a small panel; the customer's name in the bar is 17px on
  a desk. What Cargem cannot do is marked *off* or left out, never imitated.
- **Phone (below 768px)**: bottom tabs instead of the sidebar, large titles, touch targets of 44px, dialogs as sheets from
  the bottom, the page's main action in a bar at the foot, no dragging and no hover-only controls, no sideways scrolling
  of the page. Layout differences go in `phone.css`; `useNarrow` is only for controls that differ.
- **Dark mode**: every token has a dark value; check both themes in all four schemes. Paper is always light.

---

## 1. Ask before building

Ask these in one short message (offer the defaults so the user can just say "defaults"). Skip anything they already answered.

1. **Palette** - Lime Mint (default), Lilac Sky, Peach Sand or Ocean Teal? Or their brand colors (map them onto the token roles in section 3).
2. **Mode** - light by default, dark by default, or follow the OS? (The toggle and swatch switcher ship either way unless they say no.)
3. **Stack** - single self-contained HTML file (default), React + Vite, or Next.js App Router? Tailwind or plain CSS?
4. **Pages** - all nine (Dashboard, Pipeline, Contacts, Companies, Activities, Inbox, Forecast, Reports, Settings) or a subset?
5. **Data** - do they have real data (paste a sample, a JSON/CSV file, or an API shape)? If not, generate realistic mock data that matches section 4.
6. **Pipeline** - their stage names and win odds (default: Lead 10%, Qualified 25%, Proposal 50%, Negotiation 75%, Won), the stale threshold (default 14 days) and the quota period (default quarter).
7. **Brand** - product name, logo, the signed-in user's name and role, currency.

If the user says "just build it", use every default and say which defaults you picked in one line.

---

## 2. Visual direction

- **Mood**: friendly, organized, quietly premium. Never corporate-heavy, never neon.
- **Canvas**: pale tinted gray. **Cards**: surface color, 18px radius, nearly flat (hairline shadow), 20-24px padding.
- **Highlight (`--hl`)** marks only what is active or actionable: the active nav pill, the selected segment, filter pills, primary buttons, tooltips, the "On track" block. If everything is highlighted, nothing is.
- **Data colors (`--c1`-`--c4`, `--hl2`)** carry the charts. Pastels in light mode, stronger versions of the same hues in dark mode.
- **Only saturated accents**: the red notification dot and the up/down/warn chips.
- **Never** mark the active or selected item with a colored left border, bar or inset shadow. Use a tinted background, weight or color.
- **Never** zero-pad numbers under 10 (`7`, `2 / 57`, not `07`).
- **Icons**: Lucide line icons, 1.75 stroke, 18px (14px inside chips). Use meaningful icons instead of colored dots: stages (Lead `sprout`, Qualified `badge-check`, Proposal `file-text`, Negotiation `handshake`, Won `trophy`, Lost `circle-x`), contact status (Engaged `flame`, Active `activity`, Cooling `snowflake`, Customer `star`), stat cards (pipeline `layers`, weighted `scale`, win rate `trophy`, avg deal `receipt`, cycle `timer`, coverage `shield-check`).

### Layout, spacing and elevation
- **Overall feel**: airy. Content breathes; never crowd a card.
- **Shell**: fixed ~228px sidebar on the surface color; main area padded 22px top and 28px sides; top bar row ~42px tall with a 20px gap below.
- **Grid**: 12-column CSS grid with 20px gaps (14px on mobile). Typical spans: KPI strip as 6 equal cards (3 per row under 1240px, horizontal scroll on mobile); 5 + 3 + 4 or 4 + 4 + 4 rows; 8 + 4 for a main chart with a side card; 6 + 6 for paired cards; 12 for tables. Tall neighbors stretch cards to equal height, so give every card enough real content to fill it.
- **Card padding**: 20px 22px (16px on mobile); card header to content 16px; list rows ~10px vertical with hairline dividers.
- **Radius scale**: cards 18px, drawers 20px, inner panels and tiles 12-14px, pills and buttons 10px, chips 7px, bar tops 4-8px, avatars and switches fully round. Corners are rounded but never bubbly.
- **Elevation**: nearly flat. Cards use `--shadow` (hairline + 4% blur); only things that float (dragged card, drawer, popover, palette, toast) get `--shadow-lift`. Hover lifts a card 2-3px with `--shadow-lift`. No heavy borders anywhere.
- **Buttons**: primary is a `--hl` fill with `--ink` text, semibold, 10px radius; hover darkens to `--hl2`; press scales to .96. Filter and period pills ("6 mo ▾", "All stages ▾") are always the primary `--hl` style. Icon buttons are round, on the surface color, with a thin line icon.
- **Reference look**: a soft pastel admin dashboard (mint data, a lime highlight, white cards on a pale gray canvas). Lime Mint reproduces it exactly; the other palettes keep the same proportions with different hues.

### Typography
Load from Google Fonts. Avoid the overused AI defaults (Inter, DM Sans, Plus Jakarta, Figtree).
- **Funnel Display 500-600**: page title (28px), card titles (17px), every big number (26-30px), with `font-variant-numeric: tabular-nums` so count-ups don't jitter.
- **Schibsted Grotesk 400-600**: all UI text. Body 14px, labels and axes 12-13px muted, section labels 11.5px uppercase with 0.06em tracking.

---

## 3. Design tokens

Put tokens on `html[data-palette][data-theme]` so switching is a two-attribute change. Shared semantics first, then one block per palette x mode.

```css
:root { --font-ui:"Schibsted Grotesk",ui-sans-serif,system-ui,sans-serif; --font-display:"Funnel Display",ui-sans-serif,system-ui,sans-serif;
  --r-card:18px; --r-pill:10px; --r-chip:7px; --ease:cubic-bezier(.2,.8,.2,1); }
html[data-theme="light"] { --text:#1E2321; --muted:#8A928E; --surface:#FFFFFF; --border:#EEF1EF; --border-strong:#DDE3E0;
  --shadow:0 1px 2px rgb(16 24 20/4%),0 0 0 1px rgb(16 24 20/2%); --shadow-lift:0 14px 34px rgb(16 24 20/12%),0 2px 6px rgb(16 24 20/6%);
  --up-bg:#DDF6C8; --up-fg:#4D7A1F; --down-bg:#FCE1E1; --down-fg:#D64545; --warn-bg:#FFF0CC; --warn-fg:#A26A00;
  --dot:#F04438; --overlay:rgb(20 26 23/28%); --ok:color-mix(in srgb,var(--c2) 72%,var(--text)); color-scheme:light; }
html[data-theme="dark"] { --text:#E8ECEA; --muted:#8B9591; --shadow:0 0 0 1px rgb(255 255 255/4%);
  --shadow-lift:0 18px 40px rgb(0 0 0/50%),0 0 0 1px rgb(255 255 255/6%);
  --up-bg:#1F3317; --up-fg:#9BDB6A; --down-bg:#3A1D1D; --down-fg:#FF8A8A; --warn-bg:#3A2E12; --warn-fg:#F2C14E;
  --dot:#FF5A4F; --overlay:rgb(0 0 0/55%); --ok:var(--c1); color-scheme:dark; }
```

| Palette / mode | bg | surface-2 | hl | hl2 | ink (text on hl) | c1 | c2 | c3 | c4 | tint |
|---|---|---|---|---|---|---|---|---|---|---|
| Lime Mint light | #F3F5F4 | #F7F9F8 | #E4F58A | #C9E264 | #1E2321 | #CDEFE3 | #9CCFBF | #B7C99A | #EAF2EE | #D9F3EA |
| Lime Mint dark | #0F1211 | #1D2221 | #D4F25A | #A9C93E | #10130F | #5CC4A6 | #2F8F78 | #8FA86A | #26302D | #1C2E28 |
| Lilac Sky light | #F4F5F8 | #F8F8FC | #DCD6FF | #BDB2FF | #1F1B3A | #CFE6FF | #9DC4F0 | #C7BFEA | #EEF1FA | #E3EEFF |
| Lilac Sky dark | #0F1015 | #1D1F2A | #A99BFF | #7F6EF0 | #0F0C22 | #5C9DE8 | #3A6FB8 | #8F84D6 | #232838 | #1E2540 |
| Peach Sand light | #F7F5F2 | #FBF9F6 | #FFD9C2 | #FBB894 | #3A1F12 | #F4E9D0 | #E2CDA2 | #E9C2B0 | #F6F1E8 | #FBEEDC |
| Peach Sand dark | #13110F | #221E1A | #FFAF85 | #E98B5C | #2A1408 | #D9B97A | #A88A4E | #C98F78 | #2E2822 | #2D241C |
| Ocean Teal light | #F2F6F7 | #F7FAFB | #BDEBF0 | #8ED8E2 | #0E2A2E | #CFEDE7 | #8FD3C7 | #A9C8DA | #EAF4F5 | #DDF3F5 |
| Ocean Teal dark | #0D1314 | #1A2325 | #6FD3E0 | #3FB2C2 | #06191C | #4DBFAE | #2D8C80 | #6C98B3 | #1F2C2F | #172C30 |

Dark blocks also override `--surface` / `--border` / `--border-strong`: Lime `#171B1A/#232927/#2F3734`, Lilac `#171821/#262836/#323547`, Peach `#1C1916/#2D2823/#3A332C`, Ocean `#151C1E/#222D30/#2E3B3F`.

**Custom brand colors**: pick the brand's lightest friendly hue as `--hl` and a calmer complementary hue family for `c1`-`c3`. Check that `--ink` on `--hl` reaches 4.5:1. For dark mode, raise saturation and drop lightness about 20% so pastels don't glow.

**Series mapping** (keep consistent everywhere): Closed won = `--c2`, Commit = `--hl2`, Best case = `--c1`, Pipeline = `--c4` with a `--border-strong` outline, Weighted = a `--text` line, Quota = a dashed `--text` line at 50% opacity. Health: >=70 `--ok`, 45-69 `--hl2`, <45 `--down-fg`.

---

## 4. Data contract (the user's data plugs in here)

Keep **all** data in one object (`DATA`) or one typed module, and render everything from it. Never hard-code numbers into markup: every KPI, column total and chart must be derived, so moving a deal updates the whole app. Map the user's fields onto this shape with a small adapter function rather than renaming things through the UI code.

```ts
type StageId = string;                       // "lead" | "qualified" | "proposal" | "negotiation" | "won" (+ "lost")
interface Stage   { id: StageId; name: string; prob: number /*0-1*/; icon: string; color: string /*css var*/; limit?: number /*soft WIP limit*/ }
interface Owner   { id: string; name: string; role: string; initials: string; quota: number; closedWon: number; access: "Owner"|"Admin"|"Member" }
interface Contact { id: string; name: string; email: string; phone?: string; role: "Champion"|"Decision maker"|string;
                    status: "Engaged"|"Active"|"Cooling"|"Customer"; lastTouch: string; dealId: string }
interface Deal    { id: string; company: string; title: string; value: number; kind: "ARR"|"Retainer"|"Project"|string;
                    stage: StageId; ownerId: string; daysInStage: number; health: number /*0-100*/;
                    nextStep: { text: string; due: string /*"Today"|"Overdue"|date*/ }; closeDate: string; wonOn?: string;
                    contactIds: string[]; timeline?: TimelineItem[] }
interface Company { name: string; industry: string; description: string; size: string; location: string }
interface TimelineItem { type: "email"|"call"|"meeting"|"note"|"change"; who: string; at: string; title: string; body: string }
interface Activity { type: "change"|"email"|"call"|"meeting"|"attn"; icon: string; at: string; title: string; detail: string; needsAttention?: boolean }
interface Task    { group: "overdue"|"today"|"upcoming"; text: string; meta: string }
interface Thread  { dealId: string; contactId: string; subject: string; at: string; unread: boolean; messages: { fromMe: boolean; at: string; body: string }[] }
interface ForecastMonth { month: string; closed: number; commit: number; best: number; pipe: number; forecastAtStart: number; actual: number|null; weighted: number }
// Plus: lossReasons {reason, count}[], sources {name, value}[], stageDays {stage, avg, target}[],
// funnel {stage, count}[], waterfall {label, value, type:"total"|"pos"|"neg"}[], weekly touchpoints, goals, notifications.
```

### Derived metrics (compute, don't store)
- **Open pipeline** = sum of `value` for open deals (not won/lost) in the current view.
- **Weighted** = sum of `value x stage.prob`.
- **Coverage** = open pipeline / (quota - closed won). Show "Quota hit" when nothing is left.
- **Avg deal size** = open pipeline / open count.
- **Attainment** = closed won / quota. **Status**: "On track" if closed + commit >= 90% of quota, otherwise "At risk".
- **Commit** = Negotiation total. **Best case** = Proposal total. **Early pipeline** = Lead + Qualified.
- **Stale** = open and `daysInStage > staleThreshold`. **At risk** = health < 50 or stale.
- **My view vs Team view**: one global filter (`ownerId === me`) applied to every page; quota and attainment switch to the user's own.

---

## 5. App shell and navigation

- **Sidebar** (~228px, surface color): logo, nine nav links with icons, inbox unread badge (hidden at 0). The active pill is a single absolutely-positioned `--hl` indicator that springs to the active link (anime.js `spring({ bounce: .28 })` on `y` and `height`), not a background on each link.
- **Top bar**: page title + subtitle (dynamic per page, e.g. "Good afternoon, Maya" / date and days left in quarter), ⌘K search pill, My view / Team segmented control, theme group (four split-circle swatches + sun/moon switch), bell with red ping, avatar + name + role.
- **Routing**: hash routes (`#/pipeline`) so links, refresh and the back button work without a server. In Next.js use real routes and run the same page-enter animation in a client wrapper.
- **Page transition**: outgoing page fades to 0 and lifts 10px (170ms, `in(2)`). Then show the incoming page, scroll to top, fade it in, stagger its `.card`s from `y: 18` (55ms apart, `outExpo`), and run that page's enter hook (charts grow, rings fill, bars widen). Guard with a navigation token so rapid clicks don't interleave. Close any drawer, popover or palette on navigation.
- **Segmented controls**: one sliding thumb per control, animated with a spring. Pages hidden with `display:none` report 0 width, so re-measure every segmented control when its page becomes visible.
- **Mobile (<=768px)**: the sidebar becomes a floating bottom tab bar (Home, Pipeline, + (⌘K), Inbox, Forecast). The header wraps into two rows (title + icons, then view toggle + swatches). The stat strip and the deal board become horizontal scroll-snap rows with `scroll-padding-inline`. Drawers become bottom sheets. Set `overflow-x: clip` on main and use `minmax(0,1fr)` grid tracks so tables and boards never push the page sideways.

---

## 6. Pages

### Dashboard (only the essentials)
1. **KPI strip**: six stat cards (Open pipeline [tinted "feature" card], Weighted, Win rate, Avg deal size, Sales cycle, Coverage). Each has a label, an icon in a tinted square, a count-up number, a trend chip and a sparkline drawn in the bottom-right.
2. **Pipeline by stage** (5/12): total + weighted subtitle; one row per open stage (plain stage icon, name, count, bar, value) linking to the board; a **stage mix** stacked bar; three mini stats pinned to the bottom (Won this quarter, Stale deals, Avg age). Fill tall cards with real information like this, not empty space.
3. **Quarter forecast** (3/12): half-arc gauge (attainment %), status block in `--hl` ("On track · $96k to go · $93k in commit", warn colors when at risk), thin bars for Closed / Commit / Best case / Early pipeline.
4. **Next steps** (4/12): groups Overdue (`--down-bg` tint), Today (`--hl`), Upcoming (`--tint`). Each task is a tinted block with a checkbox. Checking it pops the box, draws a strike-through, then collapses the row. "+" adds a task.
5. **Deals at risk**, **Closing soon** (days-until chip, warn within 7 days) and **Recent activity** (last 5, "View all →").

### Pipeline
Board / Table segmented switch (cross-fade).
- **Board**: one column per stage. The header shows a stage icon tile, name, count chip and a rolling total. An amber "Over limit of 4 · focus here" chip appears past the soft limit.
- **Deal card**: company tile + name + title; value + kind; next step row (overdue in `--down-fg`); footer with days-in-stage or a pulsing amber "Stale · 19d" chip, health ring, owner avatar, ⋯ menu (Open deal / Mark as lost with reasons).
- **Drag (mouse/pen)**: clone a fixed-position ghost, leave a dashed placeholder, follow the pointer with `createAnimatable` (x/y ~90ms, rotate tilt from horizontal velocity clamped to ±8°, scale 1.04), FLIP siblings as the placeholder moves, highlight the target column, and spring the ghost into the slot on release. **Touch**: don't hijack scrolling; tap opens the deal and the drawer's stage stepper moves it. **Keyboard**: Space picks up, ←/→ change stage, ↑/↓ reorder, Space/Enter/Esc drops.
- **Dropping on Won**: confetti burst from the card, win rate +1, gauge, leaderboard and activity feed update, toast.
- **Table**: search, stage filter pill, sortable Value / Close date / Health headers. Rows FLIP to their new order.

### Contacts
Table with avatar + email, company tile, role chip (Champion uses `--hl`), deal value + stage pill (stage icon), status with status icon, last touch, owner. Filters: All / Champions / Decision makers / Cooling, plus search. A row opens the **contact drawer**: Email / Call / Schedule actions, touchpoint counts, linked deal card (opens the deal drawer), about block, and the timeline.

### Companies
Responsive card grid (`auto-fill, minmax(250px,1fr)`): tile, name, description · size, metrics panel (open deal or contract value, stage, health ring), industry or Customer chip, location, owner. Industry filter chips; a Value / Health sort that FLIPs cards into their new order.

### Activities
Day-grouped timeline (Today, Yesterday, dates) with filters All / Deal changes / Emails / Calls & meetings / Needs attention (warn-tinted icons). Side cards: "This week" stacked bars (emails, calls, meetings) with tooltip, and weekly goals progress bars. New live events slide in at the top of both this page and the dashboard feed, and the bell wiggles.

### Inbox
Two panes: a thread list (avatar, contact · company, time, subject, preview, unread dot; filters All / Unread / Open deals) and a reading pane (subject, contact, a deal chip that opens the deal, chat bubbles: theirs on `--surface-2`, yours on `--hl`). Reply box with **Draft with AI** (types the reply in) and Send (bubble springs in, thread updates, activity logged). Opening an unread thread decrements the sidebar badge. On mobile the list and pane swap with a back button.

### Forecast
Summary strip (Quota, Closed won, Commit, Gap to quota). **Forecast chart** (8/12): monthly stacked bars + weighted smooth line with dots + dashed quota line, lime tooltip with a dashed guide on hover (other bars dim), a Forecast / vs Actual toggle (grouped forecast-at-start vs actual bars + accuracy %), and a 6-month / quarter range pill. **Pipeline change** waterfall (Start → New → Expansion → Won → Lost → End; positive `--hl2`, negative a soft red, totals `--c2`, dashed connectors, value labels). **Forecast by rep** table (quota, closed, commit, best case, forecast, attainment bar) with a team total footer.

### Reports
Stage conversion funnel (bars + "% convert" between steps, the worst step flagged "biggest drop"), Why we lose donut (hover a slice or legend item to emphasize it and swap the center number), Won by source bars, Team quota leaderboard (Ahead / On pace / At risk chips, sort toggle that FLIPs rows; becomes "My quota" ring + goals in My view), Days in stage bars against a target tick.

### Settings
Profile form; Appearance (Light/Dark segmented + four palette cards, synced with the top-bar swatches); Pipeline stages (win-odds inputs that recalculate the weighted forecast live, soft-limit input); Notification switches (spring knob); Team table.

### Deal drawer (from any card, row, risk item or search result)
Right sheet (460px, 20px radius, inset 10px from the edges): company tile + name, value + stage pill + owner, a clickable **stage stepper** (moves the deal on the board too). **AI summary** card on `--tint` with a "Suggestion" chip, a suggested next step with **Accept** (adds a task), and **Draft follow-up** (types an email with a blinking caret). AI output is always a suggestion the user accepts; it never acts on its own. Then People (clicking one opens the contact drawer), and a Timeline with a quick-log input, type filter chips and items that expand in place (`grid-template-rows: 0fr → 1fr`).

### Command palette (⌘K or /)
Centered modal: fuzzy search across pages ("Go to …"), deals, contacts and actions (toggle dark mode, switch palette, add task, My/Team view). Arrow keys + Enter, Esc closes.

---

## 7. Components (quick specs)

- **Stat card**: 16px/18px padding; label 12.5px muted (nowrap); icon square 32px, 10px radius on `--surface-2`; value 27px display; chip; 64x24 sparkline path with `pathLength="100"`.
- **Chips**: 22px tall, 7px radius, 11.5px semibold. Variants `up`, `down`, `warn`, `soft` (`--surface-2` + hairline), `hl`.
- **Pills/buttons**: 32px tall, 10px radius, `--hl` with `--ink` text; hover `--hl2`; `:active` scale .96. Ghost = `--surface-2` + hairline.
- **Rings**: SVG circle with `pathLength="100"` and `stroke-dasharray: p 100`, rotated -90°. Track `--border-strong` (light) / `--c4` (dark).
- **Gauge**: arc path `M18 100 A82 82 0 0 1 182 100`, `pathLength="100"`, 18px round-cap stroke; track is `--c1` mixed 55% with surface.
- **Avatars**: initials on pastel fills; tiles for companies (30px, 9px radius, first letter in display font).
- **Tables**: header row on `--surface-2` with rounded ends, 12px muted headers with ⇅ icons, hairline row dividers, row hover `--surface-2`.
- **Toast**: bottom-center pill on `--text` with an `--hl` icon square; slides up with a back-ease and hides with `visibility` after the transition.
- **Switch**: 42x24 track, knob springs 18px (`cubic-bezier(.34,1.56,.64,1)`), checked track `--text`.
- **Popover**: 14px radius, `--shadow-lift`, scales in from .92 with `outBack`.

---

## 8. Motion (anime.js v4)

Load once: `import('https://cdn.jsdelivr.net/npm/animejs@4.5.0/+esm')` in a single HTML file (with a 3s timeout fallback so the UI still works without it), or `npm i animejs` with named imports. Use v4 syntax only (`animate`, `stagger`, `createTimeline`, `createAnimatable`, `spring`, `ease: 'outExpo'`), never v3 (`anime({targets})`, `easing:`). Plain CSS transitions are fine for hovers.

| Moment | Recipe |
|---|---|
| Page enter | page opacity 0→1 (220ms) + cards `opacity [0,1]`, `y [18,0]`, `stagger(55)`, `outExpo` |
| KPI count-up | tween a `{v}` object from the element's last value; `onUpdate` writes the formatted text |
| Sparklines / lines | `strokeDasharray:100`, animate `strokeDashoffset [100,0]` |
| Rings, gauge, donut | animate `strokeDasharray ['0 100', 'p 100']` (donut slices staggered 120ms) |
| Bars | `transform-box: fill-box; transform-origin: 50% 100%`, animate `scaleY [0,1]` with stagger (negative bars originate at the top) |
| Progress bars | `width ['0%', el => el.style.width]` |
| Reorders (sort, filter, drag siblings, view filter) | FLIP: record rects, mutate the DOM, animate `x/y` from the delta to 0, then clear `transform` |
| Drag | `createAnimatable(ghost, {x:90, y:90, rotate:220, scale:260})`; release with `spring({bounce:.35})` |
| Won | ~44 confetti bits in palette colors: radial burst, gravity fall, spin, fade |
| Theme switch | `document.startViewTransition`, then a `clipPath` circle expanding from the clicked swatch on `::view-transition-new(root)` (650ms); afterwards re-grow the bars on the visible page. Fall back to an instant swap |
| Drawer | `x ['110%','0%']` with `spring({bounce:.22})` (bottom sheet `y` on mobile); content staggers in |
| Live feed | new item: `height [0,h]`, `opacity [0,1]`, `x [-12,0]`; bell `rotate [0,-14,12,-8,5,0]` |
| Press feedback | `scale [.85,1]` with `outElastic(1,.5)` on accepted, sent or nudged buttons |
| Typing | AI drafts type 3 chars every 16ms with a blinking caret |

**Reduced motion**: when `prefers-reduced-motion: reduce`, skip anime entirely, render final states directly (rings at value, bars at full height), and collapse CSS transitions to ~0. Content must never depend on animation to become visible. Pause the live feed while the tab is hidden or a drawer is open.

---

## 9. Build order

1. Tokens + fonts + shell (sidebar, top bar, router, theme switcher with localStorage persistence and an inline pre-paint script that reads it to avoid a flash).
2. Data module + adapter + derived-metric helpers + a single `refresh()` that re-renders every view that depends on deal stages.
3. Dashboard, then Pipeline (board → drag → table), then the drawer + command palette, then the remaining pages in the user's priority order.
4. Motion pass (section 8), then the mobile pass, then the reduced-motion pass.
5. Verify (section 10).

For React/Next.js: one component per card, a context or store for `DATA` + `view` + `theme`, and animations inside `useEffect` with `createScope({ root })` reverted on cleanup. Render the final state on the server and animate only on the client.

---

## 10. Verify before calling it done

Open it in a real, visible browser (headless or hidden panes pause `requestAnimationFrame`, so animations look frozen) and check:
- No console errors on load or on any page.
- Every sidebar link routes with the transition; back/forward work; the active pill follows.
- Dragging a deal updates column totals, KPIs, the gauge, tables and the feed; dropping on Won fires confetti.
- All four palettes x light/dark look right, and the swatches, the Settings appearance card and localStorage stay in sync.
- My view / Team filters every page.
- At 390px wide `document.documentElement.scrollWidth` equals the viewport width on every page, and the drawer is a bottom sheet.
- With reduced motion emulated, everything shows its final state.
- No left-accent bars and no zero-padded numbers anywhere.

Finish by telling the user where to plug in their data (the `DATA` object or adapter) and which defaults you assumed.
