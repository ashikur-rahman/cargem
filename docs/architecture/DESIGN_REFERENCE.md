# Design Guidelines

> **Status in this repository:** a **mandatory production reference** supplied by the client on 2026-12-08.
> **Read alongside** [DESIGN_CONFLICTS.md](./DESIGN_CONFLICTS.md), which records where this document, the
> `crm-dashboard` skill and the approved `UI_UX_SPECIFICATION` disagree, and which requires a decision before any
> restyling.
> **Consumed by:** `frontend/src/styles/tokens.css` · the `crm-dashboard` skill in
> `.commandcode/skills/crm-dashboard/`.



## Visual Style
- **Aesthetic**: Clean, minimal SaaS — light mode, card-heavy dashboard with generous whitespace
- **Mood**: Professional, calm, modern — data-rich without feeling cluttered
- **Inspiration**: Linear / Notion / Attio — polished B2B productivity tool

## Color Palette
- **Primary**: #3DBFAA (approx) — CTAs, active nav, progress bars, badges, links
- **Secondary**: #6ED4C8 (approx) — secondary charts, lighter fills, hover states
- **Background**: #F5F7F9 (approx) — main page background
- **Surface / Card**: #FFFFFF — all cards, panels, inbox thread area
- **Text Primary**: #1A1D23 (approx) — headings, deal names, main labels
- **Text Secondary**: #6B7280 (approx) — subtext, metadata, timestamps, stage labels
- **Border**: #E5E8EC (approx) — card borders, table rows, input outlines
- **Accent Teal (light)**: #D4F3EF (approx) — badge backgrounds, tag fills, pipeline bar fills
- **Accent Purple/Peach**: visible in theme switcher — not dominant in UI
- **Error / Overdue**: #FCA5A5 (approx) — overdue task cards (soft red background)
- **Warning / Stale**: #FCD34D (approx) — stale deal badges (amber)
- **Success / Won**: #BBF7D0 (approx) — won deal badges (soft green)

## Typography
- **Primary Font**: Inter or similar geometric sans-serif (clean, neutral, highly legible)
- **Headings**: Semibold–Bold (600–700), 24–28px for page titles, tight tracking
- **Subheadings / Metric values**: Bold (700), large numerals (28–36px) for KPI cards
- **Body**: Regular (400), ~14px, comfortable line height (~1.5)
- **Labels / Captions**: Medium (500), 11–12px, muted gray, some uppercase for section headers
- **Badges**: Medium (500), 11–12px, pill-shaped with colored backgrounds

## Spacing & Layout
- **Overall feel**: Airy but dense — sidebar + main content, well-padded cards with breathing room
- **Sidebar**: Fixed, ~190px wide, light background, icon + label nav items
- **Card padding**: ~16–20px internal padding
- **Gap between cards**: ~12–16px
- **Top bar**: ~56px height with search, view toggles, theme switcher, avatar
- **Grid**: Dashboard uses auto-fit multi-column; Pipeline uses horizontal kanban scroll

## Borders & Radius
- **Border radius**: ~10–12px on cards, ~8px on buttons and inputs, ~6px on badges/tags, ~20px pill on status chips
- **Borders**: 1px solid ~#E5E8EC on cards; subtle, low-contrast separation lines in tables

## Shadows & Elevation
- Very subtle — soft `box-shadow: 0 1px 4px rgba(0,0,0,0.06)` on cards
- No heavy elevation; design is nearly flat with border-defined cards
- Active/selected states use background color shift rather than shadow

## Buttons
- **Primary**: Teal (#3DBFAA) background, white text, ~8px radius, medium weight, 32–36px height
- **Secondary / Ghost**: White background, gray border, dark text — used for "My view / Team" toggles
- **Icon buttons**: Circle or rounded square, light gray background, used for `+`, `...` actions
- **Hover**: Slight background darken; toggle buttons fill with teal on active

## Icons
- Lucide-style or Heroicons — line icons, ~16–18px, stroke weight ~1.5
- Used consistently for nav items, stage indicators, deal type labels, and action buttons
- Monochrome — gray when inactive, teal or dark when active

## Components Spotted
- **Sidebar Nav**: Icon + label, active state = teal background pill highlight, badge count on Inbox
- **KPI Cards**: White card, label + trend arrow + sparkline + large metric value
- **Kanban Board**: Horizontal scroll columns, deal cards with company initial avatar, deal size, next task, assignee avatar, age
- **Pipeline Stage Bar**: Horizontal stacked bar with teal gradient fills and percentage labels
- **Contact Table**: Row-based, avatar + name + email, role badge, deal link, status chip with icon, last touch timestamp
- **Inbox**: Two-panel — conversation list left, thread right, "Draft with AI" + Send buttons in composer
- **Progress / Gauge**: Semi-circular attainment gauge in forecast panel
- **Task List (Next Steps)**: Grouped by Overdue / Today / Upcoming, color-coded card rows with checkbox
- **Status Chips**: Pill badges — Engaged (flame), Active (pulse), Cooling (snowflake), color-coded
- **Stale Badges**: Amber pill with clock icon — `Stale · 16d`

## Imagery & Illustration
- No photography or illustration — icon + text + data visualization only
- Company avatars: single capital letter on colored circle background (auto-generated)
- Sparkline mini-charts in KPI cards — thin teal stroke, no fill

## Overall Replication Notes
- Use a fixed left sidebar (~190px) with icon+label nav and a top bar with search + controls
- KPI summary row at top of dashboard: 6 metric cards in a horizontal scroll row
- Teal (`#3DBFAA`) is the single dominant brand color — apply to active states, CTAs, charts, progress
- Cards are white on a light gray page background — use `border: 1px solid #E5E8EC` + subtle shadow
- Status/health states always use soft pastel backgrounds (not saturated) with matching icons
- Kanban columns have a header with stage name, count badge, and dollar total — keep typography small and dense
- Badge system is critical — role badges, status chips, stale indicators all use pill shape with ~6px radius and pastel fills
- "Overdue" items use a soft pink (`#FEE2E2`) card background — never harsh red