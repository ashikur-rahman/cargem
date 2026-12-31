# Cargem Inventory — UI/UX Specification

> **Owner:** Frontend Architecture & Design
> **Canonical artefacts:** route table (`ROUTE-*`), design tokens, component inventory, page specifications
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [API_SPECIFICATION.md](./API_SPECIFICATION.md) · [SECURITY_DESIGN.md](./SECURITY_DESIGN.md) · [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [WORKFLOWS.md](../product/WORKFLOWS.md)

---

## 1. Design direction

**Superseded 2026-12-08 by `ADR-072`.** The client decided that where the design sources conflict,
`.commandcode/skills/crm-dashboard/SKILL.md` is authoritative, and that **Ocean Teal is the primary palette**.
`frontend/src/styles/tokens.css` is now generated from that decision; the rules below describe the retained
intent, and §2's colour table is historical.

What survives from the original direction, and is unchanged by the decision:

- **Content-first.** The vehicle list and the vehicle detail page are the product. Navigation, chrome and secondary tools stay quiet.
- **Neutral surface, one accent.** Tinted canvas, white cards, a single accent for primary actions, semantic colour only for status.
- **Dense but calm.** Daily users scan 25 table rows at a time; row height 48 px, generous column padding, no zebra striping, hairline dividers.
- **Data honesty.** Numbers are monospaced-aligned, currency right-aligned with two decimals, and no metric is displayed that the server did not return.
- **No decoration that costs a click.** No carousel dashboards, no gradients, no hero images, no illustrations except empty states.

What changed: the accent is **Ocean Teal**, the typeface is **Schibsted Grotesk with Funnel Display**, cards are
**18px**, the sidebar is **228px**, and **animated counters and confetti are now permitted** — the skill requires
them, and `ADR-072` records the reversal explicitly rather than leaving two documents in disagreement.

**Amended 2026-12-24 by `ADR-141`** (client, 12:41): the typeface is the device's system font with self-hosted Inter
elsewhere, the accent is a deep teal, cards have no border or shadow, buttons are pills, and phones get their own
app-like layout (§8). `SKILL.md` §0 holds the rules.

What must still be avoided: gradient buttons, glassmorphism, drop shadows deeper than `--shadow-md`, more than
three accent colours, tables with vertical grid lines, coloured left-borders marking a selected row, and
zero-padded numbers under 10.

## 2. Design tokens

Defined once in `src/styles/tokens.css` and consumed by every stylesheet. No page may hardcode a hex value.

**The canonical palette is now Ocean Teal, selected by two attributes on `<html>`: `data-palette="ocean"` and
`data-theme="light|dark"`.** Since `ADR-147` a person can choose `lime`, `lilac` or `peach` instead. The table below records the *superseded* green palette for history; see
`tokens.css` for the live values and `ADR-072` for the decision.

### 2.1 Colour (superseded — retained for history)

| Token | Value | Use |
|---|---|---|
| `--color-canvas` | `#F7F7F5` | App background |
| `--color-surface` | `#FFFFFF` | Cards, tables, modals |
| `--color-surface-muted` | `#F1F1EE` | Table header, disabled fields |
| `--color-border` | `#E3E3DE` | Hairlines, input borders |
| `--color-border-strong` | `#C9C9C2` | Focus-adjacent, dividers in menus |
| `--color-text` | `#17191C` | Primary text |
| `--color-text-muted` | `#5F646B` | Secondary text, labels |
| `--color-text-subtle` | `#8A8F96` | Metadata, timestamps |
| `--color-accent` | `#14413B` | Primary actions, active nav (deep racing green) |
| `--color-accent-hover` | `#0E2F2A` | Hover |
| `--color-accent-soft` | `#E7EFEC` | Selected row, active nav background |
| `--color-danger` | `#B42318` | Destructive actions, errors |
| `--color-danger-soft` | `#FEF3F2` | Error background |
| `--color-warning` | `#B54708` | Warnings, ageing |
| `--color-warning-soft` | `#FFFAEB` | Warning background |
| `--color-success` | `#067647` | Success, passed inspection |
| `--color-success-soft` | `#ECFDF3` | Success background |
| `--color-info` | `#175CD3` | Informational, reservations |
| `--color-info-soft` | `#EFF8FF` | Info background |

Contrast: `--color-text` on `--color-surface` = 15.8:1; `--color-text-muted` on surface = 5.2:1; accent on white = 9.6:1. All pass WCAG AA.

Status badge colours (semantic, never the only signal — each badge has a text label and an icon):

| Status group | Statuses | Token |
|---|---|---|
| Pre-purchase | `DRAFT`, `AWAITING_PURCHASE_APPROVAL`, `PURCHASED`, `AWAITING_ARRIVAL` | `text-subtle` on `surface-muted` |
| Intake / inspection | `RECEIVED`, `AWAITING_INSPECTION`, `UNDER_INSPECTION` | `info` on `info-soft` |
| Preparation | `PREPARATION_REQUIRED`, `UNDER_PREPARATION` | `warning` on `warning-soft` |
| Sellable | `READY_FOR_SALE`, `PUBLISHED` | `success` on `success-soft` |
| Commercial | `RESERVED` | `info` on `info-soft` (with dot) |
| Commercial | `DEPOSIT` | `warning` on `warning-soft` (with dot) — a deposit car is committed but not sold, so it must read as distinct from `RESERVED` |
| Commercial | `SOLD`, `AWAITING_DELIVERY`, `DELIVERED` | `text-muted` on `surface-muted` |
| Terminal | `ARCHIVED` | `text-subtle` on transparent, dashed border |

### 2.2 Typography (superseded by `ADR-141` — see `tokens.css`)

| Token | Value | Use |
|---|---|---|
| `--font-sans` | `"Inter var", Inter, system-ui, sans-serif` | Everything |
| `--font-mono` | `"JetBrains Mono", ui-monospace, monospace` | VRM, VIN, stock id, numeric tables |
| `--text-xs` | 12px / 16px | Badge, metadata |
| `--text-sm` | 13px / 20px | Table cells, labels |
| `--text-base` | 14px / 22px | Body, form inputs |
| `--text-lg` | 16px / 24px | Card titles |
| `--text-xl` | 20px / 28px | Page section headings |
| `--text-2xl` | 24px / 32px | Page title |
| `--text-3xl` | 30px / 36px | KPI value |
| Weight | 400 body, 500 labels/emphasis, 600 headings and KPI | |

Numerals use `font-variant-numeric: tabular-nums` in tables and KPI cards.

### 2.3 Spacing, radius, elevation (superseded by `ADR-141` — see `tokens.css`)

| Token | Value |
|---|---|
| Spacing scale | 4, 8, 12, 16, 20, 24, 32, 40, 48 px (Tailwind default) |
| `--radius-sm` | 6px (inputs, buttons) |
| `--radius-md` | 10px (cards) |
| `--radius-lg` | 14px (dialogs, sheets) |
| `--shadow-sm` | `0 1px 2px rgb(16 24 40 / 0.06)` |
| `--shadow-md` | `0 4px 12px rgb(16 24 40 / 0.08)` — dialogs only |
| Content max width | 1440px with 32px gutters; forms max 720px |
| Table row height | 48px; group header 40px |

## 3. Application shell

```text
┌────────────────────────────────────────────────────────────────────────────┐
│  ☰ Cargem Inventory        [Global search  ⌘K]        🔔 2    Aisha K.  ▾   │  topbar 56px
├───────────────┬────────────────────────────────────────────────────────────┤
│ Dashboard     │  Inventory / CGM-2026-000123                               │  breadcrumbs
│ Inventory  84 │  ────────────────────────────────────────────────────────  │
│ Purchases     │  Volkswagen Golf 2.0 TDI Style        [PUBLISHED]          │
│ Suppliers     │  AB12 CDE · 41,250 mi · Diesel · Manual                    │
│ Reservations 3│                                                           │
│ Sales         │  ┌────────────┬──────────────┬───────────┐                 │
│ Reports       │  │ Selling    │ Days in stock│ Landed    │                 │
│ Audit         │  │ £15,995    │ 60           │ £13,470   │                 │
│               │  └────────────┴──────────────┴───────────┘                 │
│ ── Admin ──   │                                                           │
│ Users         │  [Overview] [Pricing*] [Condition] [Preparation] …         │
│ Roles         │                                                           │
│ Settings      │                                                           │
└───────────────┴────────────────────────────────────────────────────────────┘
```

| Region | Behaviour |
|---|---|
| Sidebar | 248 px expanded, 64 px collapsed (icon-only with tooltips); remembers state in `localStorage`; groups: Operations, Commercial, Insight, Admin. Items are permission-filtered and hidden entirely when the user lacks the route permission. |
| Topbar | Global search (`/` or `⌘K`), notification bell with unread count, user menu (Profile, Change password, Log out). No tenant switcher. |
| Breadcrumbs | Always present below the topbar on nested routes; last item is the current page; each ancestor links. |
| Page header | Title, optional status/badges, primary action on the right, secondary actions in an overflow menu. |
| Toasts | Bottom-right, 4 s auto-dismiss, `aria-live="polite"`, one at a time for the same action. |
| Skip link | "Skip to main content" is the first focusable element. |

## 4. Route table (canonical)

Every route is lazy-loaded. `Permission` is the server-enforced capability that also gates the route client-side. `States` lists the specific non-happy states the page must implement beyond the standard set (loading skeleton, empty, error, 403, 404).

| ROUTE | Path | Page | Permission | Layout | States |
|---|---|---|---|---|---|
| ROUTE-01 | `/login` | Login | public | auth | invalid credentials, wrong/missing authenticator code, expired temporary password, locked, rate-limited, session expired notice |
| ROUTE-01a | `/change-password` | Change temporary password | any authenticated session with `restriction = password` | auth | expired credential, weak password, reused password |
| ROUTE-01b | `/enrol-authenticator` | Enrol an authenticator | any authenticated session with `restriction = totp`, or from Profile | auth | invalid code, enrolment already confirmed, enrolment not started |
| ROUTE-02 | `/forgot-password` | Forgot password | public | auth | submitted (uniform), rate-limited |
| ROUTE-03 | `/reset-password?token=` | Reset password | public | auth | invalid/expired token, reused password, success |
| ROUTE-04 | `/accept-invitation?token=` | Accept invitation | public | auth | expired token, weak password |
| ROUTE-05 | `/dashboard` | Dashboard | `dashboard.view` | app | no data yet, partial permission (no financial cards), stale data (`asOf`) |
| ROUTE-06 | `/inventory` | Inventory list | `inventory.view` | app | empty stock, no results for filters, archived included |
| ROUTE-07 | `/inventory/new` | Vehicle intake wizard | `inventory.create` | app (narrow) | duplicate VRM/VIN, step validation failure, unsaved changes guard |
| ROUTE-08 | `/inventory/:vehicleId` | Vehicle detail | `inventory.view` | app | gated pricing tab absent, restricted documents hidden, sold/archived read-only |
| ROUTE-09 | `/inventory/:vehicleId/edit` | Edit vehicle | `inventory.update` | app (narrow) | version conflict, archived not editable |
| ROUTE-10 | `/purchases` | Purchase list | `purchases.view` | app | empty, filter no-results |
| ROUTE-11 | `/purchases/:purchaseId` | Purchase detail | `purchases.view` | app | pending approval banner, cancelled read-only |
| ROUTE-12 | `/suppliers` | Supplier list | `suppliers.view` | app | empty |
| ROUTE-13 | `/suppliers/:supplierId` | Supplier detail | `suppliers.view` | app | no purchases yet |
| ROUTE-14 | `/customers` | Customer list/search | `customers.view` | app | no results, PII notice |
| ROUTE-15 | `/customers/:customerId` | Customer detail | `customers.view` | app | no sales yet |
| ROUTE-16 | `/reservations` | Reservations | `inventory.reserve` | app | none active, expiring soon highlight |
| ROUTE-17 | `/sales` | Sales list | `inventory.sell` | app | empty, filter no-results |
| ROUTE-18 | `/sales/:saleId` | Sale detail | `inventory.sell` | app | cancelled banner, gated margin |
| ROUTE-19 | `/reports` | Report index | `reports.view` | app | no reports permitted |
| ROUTE-20 | `/reports/:reportKey` | Report runner | per report | app (wide) | too many rows, export disabled without permission, empty result |
| ROUTE-21 | `/audit` | Audit log | `audit.view` | app (wide) | empty range, redacted fields |
| ROUTE-22 | `/admin/users` | User list | `users.view` | app | empty, filter no-results |
| ROUTE-23 | `/admin/users/:userId` | User detail | `users.view` | app | self (role editing disabled), last admin protection |
| ROUTE-24 | `/admin/roles` | Role list | `roles.view` | app | system role flagged |
| ROUTE-25 | `/admin/roles/:roleId` | Role permissions | `roles.view` | app | read-only without `roles.manage`, system role immutable |
| ROUTE-26 | `/admin/settings` | Settings | `settings.view` | app | read-only without `settings.manage`, secret fields write-only |
| ROUTE-27 | `/profile` | My profile | authenticated | app | — |
| ROUTE-28 | `/403` | Forbidden | authenticated | app (centred) | — |
| ROUTE-29 | `*` (unmatched) | Not found | any | app (centred) | — |
| ROUTE-30 | `/error` | Server error fallback | any | centred | shows request id |
| ROUTE-31 | `/chat` | Chat: conversations, private messages, groups, unread (2026-12-18, `M-CHAT` §5) | `chat.use`; New group `chat.create_group` | app | polls, `ADR-126` |
| ROUTE-32 | `/admin/chat-monitor` | Chat monitoring, read-only (2026-12-18, `ADR-127`) | `chat.monitor` | app | every opening audited |
| ROUTE-33 | `/crm/customers` | Customers list: name, address, phones, email, registrations, lead sources, leads (open); filter by source, search, sort, paged; a row opens `/crm/customers/:publicId` (2026-12-18, `ADR-128`) | `customers.directory` | app | filters in the URL |
| ROUTE-34 | `/crm/diary` | Diary: every booking of the dealership (meetings, test drives, handovers, follow-up calls, tasks) by day or week, filtered by type, with Show cancelled; each entry shows the times, the customer (opens `/crm/customers/:publicId`), the car, who it is with and any arrival, and **Customer arrived** for an open on-premises booking; **New booking** opens the Schedule dialog with a customer search (2026-12-21, `ADR-137`) | `diary.use` | app | view, date and type in the URL |

Rules:
1. Every route in this table appears exactly once in the router; an unmatched path renders ROUTE-29.
2. Route guards evaluate against `GET /me` permissions. A guard rejection renders ROUTE-28 without a network call to the page API.
3. A 403 from any API call renders an inline `ErrorState` with a request id and a link to `/dashboard`; it never blanks the shell.
4. Deep links to protected routes while unauthenticated redirect to `/login?returnTo=<path>` and resume after login, validating `returnTo` is a same-origin relative path.
5. No modal-only pages: every entity has a URL.

## 5. Page specifications

### 5.1 ROUTE-01 Login

- Layout: centred card (400 px) on canvas; product name, one-line description; no marketing copy.
- Fields: **username or email**, password (with show/hide), **authenticator code (optional)**, "Forgot password?" link.
- The authenticator field is always visible, with the hint *"Leave blank if you have not set up an authenticator yet."* It cannot be shown conditionally: the server reports a missing or wrong code with the same uniform error as a wrong password, so the client is never told whether an account is enrolled.
- Actions: Sign in (primary, full width, loading state disables and shows a spinner).
- Errors: inline alert `Invalid username or password` for 401 — **one message for every refusal**, including a wrong or missing authenticator code and an expired temporary password; `Account locked. Try again in 15 minutes.` for 423; `Too many attempts. Please wait a few minutes.` for 429 (`ADR-164`; a countdown is not built).
- Security: CSRF token fetched before the first POST; the password field never autocompletes with `current-password` on the reset pages; **no autofocus** (it disorients screen-reader users — `jsx-a11y/no-autofocus`).
- Accessibility: labels above inputs, error announced via `role="alert"`, form submits on Enter, the code input has `inputMode="numeric"`, `autoComplete="one-time-code"` and a `field-hint` described by `aria-describedby`.
- **After success**: navigate to `returnTo` only when `restriction` is null. A non-null restriction routes to §5.1a or §5.1b instead — the user would receive 403 on every page otherwise.

### 5.1a ROUTE-01a Change temporary password

Shown when `restriction = cargem:restricted:password`. A short page, not a modal: the rest of the application is
refusing every request, so a dismissible dialog would leave the user on a broken screen.

- Copy: *"You signed in with a temporary password. Choose a new password to continue."* plus the expiry of the current one, if known.
- Fields: new password, confirm; the policy is stated inline (12+ characters, not a common password, not your username).
- The temporary credential is shown never; it is already spent by this screen.
- On success: all sessions are revoked, so the app signs out and returns to `/login` with *"Password changed. Sign in again."*

### 5.1b ROUTE-01b Enrol an authenticator

Shown when `restriction = cargem:restricted:totp`, and reachable from Profile at any time.

- Step 1: *"Set up your authenticator"* — the secret is displayed **once** as grouped Base32 and as an `otpauth://` URI; a copy button. No QR renderer is shipped in this milestone, so the URI is copyable text; a QR can be added without an API change.
- Step 2: a 6-digit code field confirms possession.
- Copy must be explicit that the secret is shown once and cannot be retrieved later: *"This is the only time this key is shown. If you lose it, an administrator must reset your authenticator."*
- On success: the session is invalidated; return to `/login` with *"Authenticator set up. Sign in with a code."*
- The secret is held in component state only — never in `localStorage`, never in a query cache that persists.

### 5.2 ROUTE-05 Dashboard

- Header: "Dashboard", period selector (This month / Last month / Last 90 days / Custom), refresh button showing `asOf`.
- KPI row 1 (inventory, 4 cards): In stock, Available, Reserved, Ageing. Each card: label, large value, delta vs previous period (only where meaningful and computed server-side), link to the filtered inventory list.
- KPI row 2 (operational, 4 cards): Under preparation, Awaiting inspection, Added (30 days), Sold (period).
- KPI row 3 (financial, 4 cards, **rendered only if the corresponding keys are present**): Landed capital, Expected selling value, Potential gross margin, Realised gross profit.
- Charts grid (2×2 on desktop, 1 column below 1280 px):
  1. Inventory by status — horizontal bar, ordered by the lifecycle sequence, legend with counts.
  2. Acquisitions vs sales — grouped bar by month, 12 months.
  3. Inventory by make — top 8 plus "Other".
  4. Age distribution — buckets 0–30, 31–60, 61–90, 91–180, 180+ with the threshold line annotated.
- Widgets: Recently added (5), Requires attention (5, each with the specific reason), Upcoming preparation (5, due date + assignee), My recent activity (5).
- Every card and chart has a title, a definition tooltip (`?` icon) quoting the PRD definition, and an empty state.
- If a financial card's key is absent, the card is not rendered and the grid reflows — never a placeholder reading "restricted".
- Skeletons: card-shaped for KPIs, rectangle for charts.

### 5.3 ROUTE-06 Inventory list

- Header: "Inventory", count badge, primary action "Add vehicle" (`inventory.create`), secondary "Export" (`reports.export`, links to the stock report export).
- Search bar: single input, placeholder "Search VRM, VIN, stock ID, make or model", 300 ms debounce, `⌘K` from anywhere focuses it.
- Filter bar (collapsible on mobile, chips on desktop): Status (multi), Make, Model (dependent on Make), Fuel, Transmission, Body, Location, Assigned user, Price range, Mileage range, Year range, Ageing only, Include archived. Active filters appear as removable chips with "Clear all".
- Table columns: checkbox (bulk not in MVP — omit), Image (40 px thumb), Stock ID (mono), VRM (mono), Vehicle (make model variant), Year, Mileage, Status (badge), Location, Days in stock (with warning dot when ageing), Selling price (right-aligned, only with `inventory.view_cost` or for sellers as retail price), Updated, row actions (`⋯`).
- Row actions: View, Edit, Publish/Unpublish, Reserve, Sell, Archive — each shown only with its permission and only when the transition is currently allowed (driven by the row's `allowedTransitions` where available, otherwise hidden and validated server-side).
- Sort: clickable headers for Stock ID, VRM, Vehicle, Year, Mileage, Status, Days in stock, Updated.
- Pagination: page size selector (25/50/100), page numbers with ellipsis, "Showing 1–25 of 84".
- URL: all filters, sort and page are query parameters; reload restores state; "share" copies the URL.
- Empty states: no vehicles at all → "No vehicles yet" + Add vehicle; filtered to nothing → "No vehicles match these filters" + Clear filters.
- Row click opens detail; checkbox selection is not implemented in MVP (no bulk actions).

### 5.4 ROUTE-07 Vehicle intake wizard

Four steps, one page, stepper at the top, save-as-draft allowed after step 1.

| Step | Fields | Validation |
|---|---|---|
| 1 Identification | VRM, VIN, Make, Model, Variant, Year, First registration, Mileage, Fuel, Transmission, Engine cc, Body, Colour, Doors, Seats | At least one of VRM/VIN; uniqueness pre-checked on blur via EP-VEH-006; year/mileage ranges |
| 2 Sourcing | Supplier, Stock location, Acquisition date, Expected arrival, Assigned user, Purchase invoice number + amount (optional; creates a DRAFT purchase) | Amount ≥ 0; invoice number unique per supplier |
| 3 Condition | Condition grade, MOT expiry, Service history available, Accident history, Preparation notes, initial inspection template choice | MOT expiry not in the past when grade is GOOD/EXCELLENT (warning, not blocking) |
| 4 Review | Read-only summary, duplicate warnings, "Create vehicle" | Server validation |

- Unsaved changes prompt if the user navigates away mid-wizard.
- Duplicate VRM/VIN shows an inline blocking error with a link to the existing vehicle (if visible).
- On success: navigate to ROUTE-08 with a success toast including the generated stock ID.

### 5.5 ROUTE-08 Vehicle detail

- Header: vehicle title (`Make Model Variant`), status badge, stock ID and VRM in mono, primary action derived from `allowedTransitions` (e.g. Publish, Reserve, Sell), overflow menu (Archive, Delete draft, Copy link).
- Summary strip: Selling price, Days in stock, Landed cost (gated), Assigned to.
- Tabs (URL-synced `?tab=`):
  1. **Overview** — identification table, sourcing, condition summary, current reservation or sale card, notes.
  2. **Pricing** — hidden entirely without `inventory.view_cost` and `inventory.view_profit`; selling price, minimum price, target margin, landed cost breakdown, expected margin; edit action requires `inventory.update_pricing`; below-minimum warning inline.
  3. **Condition & Inspection** — inspection history (newest first) with result badges, per-item results, advisories; "Record inspection" with `inventory.manage_inspection`; template selector.
  4. **Preparation** — task table (title, category, mandatory, assignee, due date, status, actual cost), "Add task", complete action posting cost with confirmation showing the amount that will be added to landed cost.
  5. **Documents** — document table (category, visibility badge, filename, size, uploaded by, date) with download; restricted rows visible only with `inventory.manage_documents`; upload dialog; category required.
  6. **Images** — grid with drag-to-reorder, primary radio, caption edit, delete with confirmation; upload dropzone with 30-image limit indicator.
  7. **History** — status timeline (from → to, actor, reason, timestamp), newest first; paginated.
- Read-only mode when the vehicle is `SOLD`, `AWAITING_DELIVERY`, `DELIVERED` or `ARCHIVED` (except documents/history).
- Gated data: `Pricing` tab absent, cost fields absent from the summary strip, restricted documents omitted from the Documents tab.

### 5.6 ROUTE-17 / 18 Sales list and detail

- List columns: Sale number, Vehicle (stock + VRM), Customer, Sale price, Sold date, Payment status, Salesperson, Margin (only with `inventory.view_profit`), Status (live/cancelled/delivered).
- Filters: date range, sale type, payment status, salesperson, cancelled toggle.
- Detail: summary card (price, payment, type, salesperson), vehicle card (link), customer card (link), financials card (gated), delivery panel, timeline, actions (Schedule delivery, Deliver, Cancel with reason dialog).
- Cancellation is destructive: red confirm dialog requiring a reason ≥ 10 characters and showing that the vehicle returns to sale.

### 5.7 ROUTE-20 Report runner

- Left panel: report list with the current selection; each shows its required permission when the user lacks it (and is disabled, not hidden, when they can see the index but not every report — actually hidden; the index lists permitted reports only).
- Toolbar: date range where applicable, report-specific filters, "Run", "Export CSV", "Export XLSX" (both disabled without `reports.export`, with a tooltip naming the permission).
- Table: server-paginated, collapsible columns menu (gated columns absent), right-aligned currency, sticky header, totals row when the API returns `totals`.
- Export: shows a spinner with "Preparing export…", then the browser downloads; concurrent-limit response shows a toast "Another export is running, try again shortly".
- Empty state includes the period used.

### 5.8 ROUTE-22–25 Admin pages

**Users list** — columns: Name, **Username**, Email, Roles (chips), Status (badge), Last login, Actions. Filters: search, status, role. Primary "Invite user". Username is the identity column; a missing address renders as *"No address"*, never as an empty cell or a dash.

**User detail** — profile form (username editable; changing it signs the user out everywhere), roles panel with immediate save, status panel with suspend/disable dialogs requiring a reason, **Second factor: Enrolled / Not enrolled**, and the recovery actions:

| Action | Visible when | Behaviour |
|---|---|---|
| Send password reset | always | Emails a link; requires an address, returns `EMAIL_REQUIRED` otherwise |
| **Issue temporary password** | always | Returns the credential **once** in a warning panel: *"It works once, must be changed at the next sign-in, and expires …"* plus a copy button. Never re-fetchable |
| **Reset authenticator** | only when enrolled | Confirmation dialog with a reason; after success the user must re-enrol |

The temporary password panel is the only place a credential is ever rendered, it is `role="status"`, it uses the
monospace `secret-once` style with `user-select: all`, and it disappears on navigation. It must never be placed in
a toast, which other browser tabs or screen recorders can capture after the page is left.

Self-editing shows role controls disabled with an explanatory note.

**Roles list** — role, description, user count, system badge, permission count.

**Role detail** — permission matrix grouped by module with checkbox rows, module select-all, unsaved-changes bar, `SYSTEM_ADMIN` shows read-only with an explanation, "dangerous" permissions carry a warning icon and require confirmation.

**Settings** — sections by category, typed inputs per `value_type`, secret fields show a masked placeholder and a "Replace value" affordance, save bar with optimistic concurrency and a reset action.

### 5.9 ROUTE-21 Audit log

- Filters: actor (searchable user), action (grouped select from the catalogue), entity type, entity id, vehicle (link), outcome, date range.
- Table: timestamp, actor, action, entity, reason, outcome badge, request id (mono, copyable).
- Row expands to show the redacted `changes` diff (field, from, to) with a note that sensitive values are redacted.
- No export in MVP (export of audit is itself audit-sensitive; deferred).

### 5.10 ROUTE-27 Profile

Name, email (read-only, admin-managed), job title, phone, last login, active sessions (device/time/ip) with "Sign out other sessions", change-password form, and a note on the password policy.

## 6. Component inventory

All live in `components/` and are used, not re-implemented, per page.

| Component | Notes |
|---|---|
| `AppShell` | Sidebar + topbar + breadcrumbs + content slot |
| `PageHeader` | Title, description, badges, actions slot, back link |
| `DataTable` | TanStack Table wrapper: sorting, column visibility, sticky header, row click, empty state, loading skeleton, `aria` grid semantics |
| `Pagination` | Page size, range label, numbered pages |
| `FilterBar` / `FilterChip` | Collapsible, chip removal, clear all, URL sync |
| `SearchInput` | Debounced, clear button, keyboard shortcut binding |
| `StatusBadge` | Token-driven colour per status group, text label always present |
| `KpiCard` | Label, value, unit, delta (optional), definition tooltip, link, loading skeleton |
| `ChartCard` | Title, subtitle, legend, empty state, accessible data table fallback |
| `MoneyText` | Right-aligned, tabular numerals, GBP, two decimals, `—` when absent |
| `DetailList` | Label/value pairs, responsive two-column |
| `Tabs` | URL-synced, keyboard arrow navigation, a count or an alert beside a name; a tab stays as it was left (`components/ui/Tabs.tsx`, 2026-12-29) |
| `PillMenu` | A pill that says a value and opens a small panel to change it; a sheet on a phone (2026-12-29, `ADR-158`) |
| `Timeline` | Status history with actor and timestamp |
| `FileUploader` | Dropzone, progress, per-file errors, count limit, accepted types |
| `ImageGallery` | Reorderable grid, primary selector, caption edit, lightbox |
| `DocumentList` | Category, visibility badge, size, download, delete |
| `ConfirmDialog` | Title, consequence text, confirm label matching the action, destructive variant requiring a reason |
| `Sheet` | Side drawer for quick view and filters on mobile |
| `FormField` | Label, description, required marker, inline error, `aria-describedby` wiring |
| `FormSection` | Grouped fields with heading and optional description |
| `EmptyState` | Icon, title, explanation, primary action |
| `ErrorState` | Message, request id, retry, link to dashboard |
| `Skeleton` | Text, card, table-row, chart variants |
| `Can` | Permission wrapper; renders `null` (never a placeholder) when the permission is absent |
| `RequirePermission` | Route guard; redirects to `/403` |
| `Toast` / `useToast` | Success, error, info; auto-dismiss with pause-on-hover |

Rules: no page styles a raw `<table>`, `<input>` or `<button>` directly; a missing component variant is added to the design system, not worked around locally.

## 7. Interaction patterns

| Pattern | Rule |
|---|---|
| Destructive action | Always a `ConfirmDialog` naming the object and the consequence; archive/delete/suspend/cancel-sale require a reason where the workflow says so |
| Save | Inline save bar for forms; button shows spinner and disables; success toast; field errors inline; server 412 shows a conflict banner with "Reload" |
| Optimistic update | Only for marking notifications read and toggling column visibility; never for money or status |
| Navigation guard | Unsaved form changes prompt; browser beforeunload used sparingly |
| Loading | Skeletons matching final layout; no full-page spinners after first load |
| Errors | Field errors inline; form-level errors in an alert at the top; page-level errors as `ErrorState` |
| Search | Debounced 300 ms; Enter submits immediately; clearing restores the unfiltered list |
| Tables | Row click opens detail; interactive controls inside rows stop propagation |
| Keyboard | `⌘K`/`/` search, `Esc` closes overlays, `Tab` order follows reading order, dialogs trap focus and restore on close |
| Toast | Never used for validation errors that belong inline |
| Print | Not optimised in MVP |

## 8. Responsive behaviour

| Breakpoint | Layout | Tables | Sidebar |
|---|---|---|---|
| ≥ 1280 px | Full shell, 4-column KPI grid, 2-column charts, detail two-column | Full columns | Expanded, collapsible |
| 1024–1279 px | 2-column KPI, 1-column charts | Hide secondary columns (colour, updated) | Collapsed by default |
| 768–1023 px | Single-column KPI, 1-column charts | Horizontal scroll with sticky first column | Drawer |
| < 768 px | Phone layout (`ADR-141`) | Leads, Customers, My day and the 48-hour review: stacked rows that open on tap. Administration tables scroll inside their card | Bottom tabs: My day, Leads, Diary, Messages, More |

Mobile is read-and-respond: staff can search, view a vehicle, upload a photo, reserve or mark an inspection. Complex forms (intake wizard) are usable but not optimised below 768 px.

### 8.1 Phone layout (`ADR-141`)

| Page | On a phone |
|---|---|
| Menu | Tabs at the foot, filtered by permission. **More** (`/more`) lists every other permitted page, My profile and Log out |
| Lead board | Stage pills with counts, one stage's cards at a time, closed until opened. **Move stage** opens a list of stages in place of dragging and the arrows, and asks the same question before a reserved lead goes back. Filters sit behind a **Filters** button |
| Lead page | Call, WhatsApp, Email and Schedule under the name (Call, WhatsApp and Email are absent for a do-not-contact customer); **Mark lost** and **Move stage** in a bar at the foot, in place of the tabs. Since 2026-12-29 (`ADR-158`, section 11.2) the page has its own tabs, with **Details** first; Assign and Hide from board are in the pills under the name, whose menus open as sheets |
| Inbox, Chat | **Customers**, **Intake** (`ADR-170`, for those who decide there) and **Team chat** under the Messages tab; the list or the conversation, with a way back |
| Diary | Opens on the day with the week as a strip; **Week** lists all seven days |
| Dialogs | Sheets from the bottom |
| Home screen | `manifest.webmanifest` and icons; opens full screen. No offline copy is kept |

## 9. Accessibility requirements

- Target WCAG 2.2 AA. Every interactive element reachable and operable by keyboard.
- Visible focus ring (`2px` accent, `2px` offset) on all focusable elements.
- Form inputs always have a programmatic label; errors linked with `aria-describedby` and announced with `role="alert"`.
- Status is never conveyed by colour alone: badge text plus icon; charts have a legend and an accessible table alternative.
- Dialogs use `role="dialog"`, `aria-modal`, labelled by their title, trap focus, close on Esc, restore focus.
- Tables use proper `thead`/`th scope`, and a caption where the title is not adjacent.
- Motion respects `prefers-reduced-motion`; no essential animation.
- Colour contrast verified in CI via axe; any violation fails the build for critical/serious rules.
- Live regions for toast and async count changes; skip link first in DOM.

## 10. Content and formatting rules

| Item | Rule |
|---|---|
| Currency | `£15,995.00` (en-GB), always two decimals in tables and forms; compact form (`£16.0k`) only in chart axes |
| Negative money | `−£250.00` with a true minus sign and danger colour only when it represents a loss |
| Missing value | `—` (em dash), never `null`, `N/A` or `0` |
| Registration | Display grouped (`AB12 CDE`) using stored normalised value; copy button copies the unspaced form |
| VIN | Mono, uppercase, copy button |
| Stock ID | Mono, e.g. `CGM-2026-000123`, copy button |
| Dates | `30 Nov 2026`; timestamps `30 Nov 2026, 10:15` in Europe/London; relative time (`2 days ago`) with an absolute tooltip for activity feeds |
| Numbers | Thousands separators; mileage `41,250 mi` |
| Percentages | One decimal place (`15.8%`); margin percentages labelled "margin" |
| Empty table cell | `—`, left-aligned consistently by column type |
| Actions | Verb-first labels: "Publish vehicle", "Record sale", not "Submit" |
| Errors | State what happened and what to do: "This registration is already used by CGM-2026-000098. Open that vehicle." |
| Confirmation | Describe the consequence, not the mechanics: "Archiving removes this vehicle from inventory and reports." |
| Permission denial | Explain the missing capability in human terms and who to ask, not the internal code |
| Language | en-GB spelling (colour, catalogue, organisation); no Americanisms |
| VAT | Never display a VAT calculation, VAT-inclusive/exclusive toggle, or tax line; the VAT flag appears only as a metadata label in pricing and sale forms |

## 11. UI-level permission matrix

| UI element | Shown when |
|---|---|
| Sidebar: Purchases | `purchases.view` |
| Sidebar: Suppliers | `suppliers.view` |
| Sidebar: Reservations | `inventory.reserve` |
| Sidebar: Sales | `inventory.sell` |
| Sidebar: Reports | `reports.view` |
| Sidebar: Audit | `audit.view` |
| Sidebar: Users | `users.view` |
| Sidebar: Roles | `roles.view` |
| Sidebar: Settings | `settings.view` |
| "Add vehicle" | `inventory.create` |
| Pricing tab and cost fields | `inventory.view_cost` (margin fields also `inventory.view_profit`) |
| Publish action | `inventory.publish` + guard passes |
| Reserve action | `inventory.reserve` + status sellable |
| Sell action | `inventory.sell` + status sellable/reserved |
| Approval buttons | `inventory.approve` / `purchases.approve` |
| Upload/delete documents | `inventory.manage_documents` |
| Restricted document rows | `inventory.manage_documents` or `audit.view` |
| Export buttons | `reports.export` |
| Role edit controls | `roles.manage` and not `SYSTEM_ADMIN` |
| Settings inputs | `settings.manage` |
| Archive / unarchive action (vehicle detail overflow menu) | `inventory.archive` |
| Add/edit/cancel preparation task, complete task | `inventory.manage_preparation` |
| Record inspection, inspection-driven transitions | `inventory.manage_inspection` |
| "Add purchase", "Add line", "Add cost", "Attach invoice" | `purchases.manage` |
| Supplier create/edit form | `suppliers.manage` |
| Customer create/edit form | `customers.manage` |
| Sidebar: Customers | `customers.view` |
| "Invite user", status and role controls, "Send password reset" | `users.manage` |
| Permission matrix checkboxes | `roles.manage` |
| Purchase approve/reject buttons | `purchases.approve` |
| "Mark read" / notification actions | authenticated (own notifications only) |
| "Change password" / "Sign out other sessions" | authenticated (own account only) |
| Document template list, versions, preview | `documents.read_templates` |
| Create/edit a document template, publishing a new version | `documents.manage_templates` |
| "Generate documents", "Send document" on a deal or reservation | `documents.generate` |
| "Mark signed / record acknowledgement", upload the return | `documents.acknowledge` |
| Lead board drag targets and the stage control on a lead | `crm.move_lead` |
| Deal board drag targets and the stage control on a deal | `sales.move_deal` |
| Activity create/edit/complete/cancel, reminder lead time | `crm.manage_activity` |
| "Reorder queue" on a vehicle's reservation list | `sales.reorder_queue` |
| CRM configuration: stages, fields, lost reasons, activity types, labels | `crm.configure` |
| Integrations dashboard, connector config, ingestion queue, logs | `integrations.manage` |
| Connector status and logs (read-only) | `integrations.view` |
| Lead list, lead detail, assignment controls | `crm.view_lead` |
| "Assign", "Assign selected", "Reassign" | `crm.assign_lead` |

A hidden element must never be the only protection: the corresponding API call is independently authorised.

### 11.1 Screens added 2026-12-06

> The lead page is described as it is now in section 11.2. Rows below that place something on one of its cards say what that
> function does; section 11.2 says where it is.

| Route | Screen | Primary capability |
|---|---|---|
| `/settings/documents` | Document template list and editor, with version history | `documents.manage_templates` |
| `/settings/documents/:id/versions` | Version history with effective dates | `documents.read_templates` |
| `/deals/:publicId/documents` | Document pack: what was generated, sent, signed | `documents.read_templates` |
| `/documents/outstanding` | Mandatory documents still unsent or unsigned | `documents.read_templates` |
| `/crm/activities` | Activity list, overdue first | `crm.manage_activity` |
| `/crm/leads/board` | Lead pipeline board | `crm.move_lead` |
| `/crm/reports` Sales performance (2026-12-16, `ADR-108`) | Shared filter bar (period, team, salesperson, source) shown in words; six sections: leads per salesperson (horizontal bars), leads by stage (donut with legend, count and %), one salesperson's pipeline (searchable picker, horizontal bars), slowest-moving leads (ranked table), sold vs lost (donut), monthly table (month, year, team, salesperson, search, sortable, total row, paged). Every figure opens the leads behind it; every section has **Print**, the page has **Print all** | `crm.assign_lead` + `reports.view` |
| Quiet lead sources (2026-12-16, `ADR-107`) | A warning at the top of `/crm/leads` and `/crm/my-day` naming each quiet source and how long since its last automatic lead; a **Lead sources** table on `/crm/assignment` with last automatic lead, leads in 7 days, status and, for `crm.configure`, the window | `crm.assign_lead` |
| Source weight (2026-12-16, client 10:52, `ADR-053`) | The **Lead sources** table also shows each source's **Weight** (1 lowest to 5 highest), editable with `crm.configure`, with a line explaining that automatic assignment takes heavier sources first and rotates each weight separately, so no one salesperson receives all the high-value leads | `crm.assign_lead` to see, `crm.configure` to change |
| Customer change history (2026-12-16, client 11:03) | A lead's **History** also lists changes to its customer's profile ("Customer details: changed first name, email, by Admin"), and the customer page has a **Changes** card with the same rows. Who, when and which fields; never the old or new values | `customers.view` |
| Email review (2026-12-16, client 14:36, ADR-109) | `/settings/integrations/email`, also in the menu as **Lead emails** for `crm.assign_lead` holders. 30 rows to a page with a pager; narrow rows (sender, subject cut to one line); **Details** opens the email inside its row (what was found, the text) with **Add as lead** (a dialog pre-filled from the reader, with a lead source) and **Delete** (confirmed). The State filter defaults to everything but deleted. The mailbox card shows only with `integrations.view` | `integrations.view` or `crm.assign_lead` |
| WhatsApp connection (2026-12-30, `ADR-160`) | `/settings/integrations/whatsapp`, menu **WhatsApp** under Administration. One card with a badge and a sentence: *Not connected* (names the missing settings), *Waiting for Meta*, *Receiving is off* or *Receiving*; the callback address with a copy button (only when the page is open over https), the phone number ID, when Meta last checked, last received, received in all, refused. A warning points at the setting behind a wrong secret or number. **Since 2026-12-31 (`ADR-161`):** the badge also says whether customers can be answered, and names what is missing for it. Notices say when only test phones may be written to, when customers' files are still to be fetched, when saved calls wait or were given up, and, in red, since when Meta refuses the access token. A second card, **The number at Meta** (once the access token is there), asks Meta: the number, the name customers see, connected or not, whether messages are passed on, the quality rating and Meta's own remarks; for `integrations.manage` a PIN field and **Connect to Cargem** while something is missing. **For a number that is on a phone too (`ADR-165`)** no PIN field: a note says that messages from the phone show in Cargem, or what to switch on at Meta when they do not, that the name and picture are changed on the phone, and that WhatsApp Business is to be opened there at least every 13 days. The first card reads again every 15 seconds | `integrations.view` |
| WhatsApp chats (2026-12-31, `ADR-161`) | **Lead page, WhatsApp tab:** the customer's messages on the left, ours on the right with the writer's name and *Sending*, *Sent*, *Delivered*, *Read*, *Not sent: reason* or *Not confirmed*. What staff wrote in WhatsApp Business has **From the phone** in place of a name (`ADR-165`). The box says how long free text is still allowed; after that only **Choose a template**, with a preview of what the customer will read. Photos open large, sound and video play in the chat, PDFs download. **Move chat** (`crm.assign_lead`), **New lead from this chat** on a won or lost lead. When nothing can be sent, one sentence says why in place of the box. **Inbox:** the chat in place of the lead's Communication panel, an unread count per row; search looks in every message. **Bell and menu:** unread chats, chats waiting in WhatsApp Intake (below), *WhatsApp not delivered*, *WhatsApp stopped* (Meta refuses the token, or has cut the number off). New messages show within 4 seconds in an open chat and 15 seconds elsewhere | `whatsapp.use` and `crm.view_lead` |
| WhatsApp Intake (2026-12-31, `ADR-170`) | `/crm/whatsapp-intake`, menu **WhatsApp Intake** below Inbox with the number that waits; on a phone **Intake** under the Messages tab. Tabs **New**, **Junk** and **Blocked** with their counts, a search, the list on the left and the chat on the right; tab, search and chat are in the URL. A row in New says how long it has waited, in the others who decided and when. **New:** **Lead**, **Block User** (asks first), **Send to Junk**. **Junk:** Lead, Block User, **Not junk**, **Delete**. **Blocked:** **Unblock**, Delete. **Choose customer** shows when Cargem cannot tell whose number it is, and alone when a customer has the number. **Lead** opens a form with the name, the number and the source; a registration or email found in the messages is a button beside its field; the salesperson is *By the usual rules* or chosen. When somebody has the number or email already, it names them and offers **Put it on their lead** or **It is someone else, create it**. **Delete** asks *Delete this chat for good?*. A line above the list says what WhatsApp did not do, such as *Blocked in Cargem only*. New chats show within 15 seconds | `whatsapp.use` and `crm.assign_lead` |
| Lead API gateway (2026-12-21, ADR-132) | `/settings/integrations/gateway`, menu **Lead API gateway** under Administration. One card per provider: Sandbox or Live, how often it fetches (or *Only on Poll now*), last fetched, next fetch, what the last fetch found, last success, records held, the last error and back-off; **Poll now** for `integrations.manage`. Below it, **Received**: 30 records to a page, newest first, with the provider's reference, a Sandbox badge, the state and a link to the lead. Lead conversations label provider messages **Marketplace** | `integrations.view` |
| Registrations without a space (2026-12-18, client 10:13) | Every registration shown as a plate (lead page, board cards, Customers list, customer page) is written in capitals with **no space**, e.g. `TY14MAZ`; search ignores spaces typed | any |
| New leads today by customer (2026-12-18, client 15:44) | The dashboard card **New leads today** counts **customers** whose enquiries arrived since midnight (London), once each, from `EP-LBC-001` `customerPublicId`; a lead with no profile counts on its own. It still opens the day's leads in the list. My day's "New today" is unchanged (leads given to you) | `crm.view_lead` |
| Registrations and sources (2026-12-21, client 11:16, `ADR-134`) | Lead page, Customer profile card: **Registrations and sources** (open lead, `crm.move_lead`) opens a dialog to add a registration ("Make it primary" ticked by default) and choose the primary registration and primary source with radio buttons. Under the name, the primary registration comes first with the strong plate, and the primary source is outlined. **Registration as received** shows the enquiry's registration even after another is made primary | `crm.move_lead` |
| Registrations, the client's lead flow (2026-12-21, client 12:07 and 12:19, `ADR-135`) | Lead page: the button and dialog are **Registrations**: add a registration and choose the primary one; **the source is not chosen** (the one the lead came in on is outlined as primary). When an enquiry joins the customer's open lead the page says so (*"This customer already has this open lead, so the enquiry was added to it …"*). **New enquiry** onto a colleague's open lead stays on the form and says whose lead it is. **Previous enquiries** replaces *Other enquiries*: each earlier enquiry of the customer, newest first, as a row (date, primary plate, source, Won / Lost: reason / Open: stage, who had it) that opens to its registrations, sources, status changes (a lost one ends with its stage *"to Lost: reason"*), who had it and its messages, with **Open this lead** only where the user may open it; a newer enquiry of the customer is listed above, linked when the user may open it. Email review: an email matching several customers shows *"Held: this phone or email belongs to more than one customer"* | `crm.view_lead`; `crm.move_lead` for Registrations |
| Reservation markers (2026-12-21, user 13:05, `ADR-136`) | When a reservation email lands on a lead: the board card shows **£99** (the amount only, a pound icon, green; user 14:02) beside the IDD and finance markers, and the lead page shows it under the customer's name and status line; its tooltip and accessible name give the registration and date ("Reserved: £99 on FX19CDR, 21 Dec 2026, 10:22"). Another open lead with that registration shows **Reserved elsewhere** (an outlined info chip, with a pound icon) on its card, and on its lead page a **Reserved on another lead** notice: "FX19CDR has a £99 reservation from 21 Dec 2026, 10:22, on a lead held by {colleague}" (or "not assigned yet"), and **Open that lead** only for someone who may open it; never the other customer's name. History shows the move with the note "Reservation email". A collapsed card (New Lead cards start collapsed) still shows the reservation markers, which warn about the car; its IDD and finance markers show when it is opened. Lost leads show neither. **Amended 2026-12-21 (user 15:29):** instead of **Reserved elsewhere**, a card shows **Reserved by Ashi** (the first four letters of the holder's name; "Reserved · unassigned" when nobody holds it), one marker per reserving lead, wrapping onto a new line; a reserved lead's page shows a small grey **Also open: Ashi · Jo (reserved)** chip beside its £99, each name a link for someone who may open that lead | `/crm/leads/board`, `/crm/leads/:publicId` (`crm.view_lead`) |
| Board restyle and layout (2026-12-17, client 15:54) | `/crm/leads/board`: search (name, phone, registration; since 2026-12-31 a phone however it is typed or kept, so `07700` finds `+447700`), Source, Assigned to and Sort (newest, longest in stage, next follow-up) above the columns, kept in the URL; they narrow the cards only, and a column count reads "n of m" while filtering. Each card shows the registration plate, the site, the next open follow-up ("Overdue:" in words when past) and the assignee initials. `/crm/leads/{id}`: Enquiry beside Customer documents and finance (one column below 1280px). `/settings/integrations/email`: the State filter beside the tabs | as each route |
| Activities, Inbox and report additions (2026-12-17, client 15:54) | `/crm/activities` (`crm.manage_activity`; **sidebar item hidden 2026-12-18, client: not needed** — the route remains): follow-ups on a timeline, one card per London day, newest day first; filters When, Status, Type and Person (Person for those who assign), in the URL; read-only, actions stay on My day and the lead. `/crm/inbox` (sidebar **Inbox**, `crm.view_lead`): conversations on the left (`EP-LBC-023`) with channel tabs and search, the chosen lead's Communication panel on the right; a notice says WhatsApp and SMS are not connected and are recorded, not delivered, and each such row says "Recorded, not sent". `/crm/reports`: **Why leads were lost** (donut of lost reasons) and **Sold and lost by source** (table with win rate and bars), both for the period and both printable | as each route |
| Board cards and assignment notice (2026-12-18, client 09:19) | Board card: plate, source and site on one row, smaller, the site shortened to its first three letters (full name in the tooltip and for screen readers). **Move to** list replaced by arrows at the bottom: ← back one stage, → on one stage (none back from the first stage; none on a won lead), with **Mark lost** between; each arrow names its target stage. A card lifts slightly on hover. **Flagged cards** (amber border, stronger on hover): for those who assign (`crm.assign_lead`), open unassigned leads; for a salesperson, their leads in the first stage. **Assignment notice** on every page, above the reminders: "A lead was assigned to you" with the lead, who assigned it and when (`EP-LBC-024`), checked every 15 seconds and on focus; the tab title shows the count; **Got it** or opening the lead clears it in this browser | every signed-in route |
| Leads by date and quick links (2026-12-21, client 10:16) | Under **Leads** on the list and the board: "N open" then links **N unassigned** (those who assign), **N won**, **N lost** (`EP-LBC-025`) and **N received today**, each opening the list with that filter (`assignee=none`, `status=won`, `status=lost`, `received=today`). The list's **Status** filter: open and won (default), open, won, lost. One **Received** filter on both views: any time, today, yesterday, last 7 days, this month (each with its count), **on a date** (one date) and **between dates** (from and to), in the URL as `received`, `from`, `to`. Board cards also have a small show or hide toggle; New Lead cards start collapsed (client 21 Dec, on trial) | `/crm/leads`, `/crm/leads/board` (`crm.view_lead`) |
| Reminders bell and Reserved elsewhere (2026-12-22, client 09:22) | **Bell** in the top bar beside the user's name (`crm.manage_activity`), replacing the reminder banners: badge with the unread count (99+), a panel listing due reminders newest first (overdue or reminder, type, subject, lead or customer link, due time), a dot to mark one read, **Mark all as read**, **Open My day**; Escape or a click outside closes it and focus returns to the bell. Read marks are kept in this browser. Lead page: **Reserved elsewhere** (count) in the overview bar beside History, shown on an open lead when another lead holds a reservation for its car (ADR-136); opens a dialog with each reservation (registration, amount, date, holder, Open that lead) | every signed-in route; `/crm/leads/:publicId` |
| My day alerts bell (2026-12-22, client 10:04; dashboard 10:09) | `/crm/my-day`, and `/dashboard` beside the greeting (`Dashboard alerts`): a bell beside the title (`crm.assign_lead`) holds the warnings that were boxes across the page: lead sources gone quiet (with **Lead sources**) and leads past 48 hours without a reservation or deposit (with **Review them**, to the 48-hour review card). Same behaviour as the reminders bell; a warning is unread again when it changes | `/crm/my-day` |
| Board and email changes (2026-12-17, client 09:12, ADR-112/113) | `/crm/leads/board`: a **Handover** column between Reserved / Deposit and Won; every open card has **Mark lost** (reason and optional note in a dialog) for `crm.move_lead`. `/settings/integrations/email`: **Lead emails** and **Finance emails** tabs (`?tab=finance`); senders with "finance" in their address appear only in the second | `crm.move_lead`; `integrations.view` or `crm.assign_lead` |
| Dates and today (2026-12-17, client 15:48) | `/crm/leads`: a **Received** filter for everyone (Any time, Today, Yesterday, Last 7 days, This month, Between dates with From and To), counted in "N shown". Dashboard: a **New leads today** card (London day; team or own leads by role) opening `/crm/leads?received=today`. Lead emails: **Received today** in the State list | `crm.view_lead`; `integrations.view` or `crm.assign_lead` |
| Postcode lookup (2026-12-17, client 09:12, ADR-114) | The customer edit dialog starts with **Find address by postcode**: a postcode, **Find address**, then a drop-down of the addresses there; choosing one fills address lines 1 and 2, town, county and postcode, saved with the form. Without the service it says so and the address is typed | `customers.edit_details` |
| Document templates (2026-12-17, ADR-121) | `/settings/documents` lists customer documents and emails/messages with when each is sent, its version and status; `/settings/documents/:templateId` edits one: title or subject, body (blank line = paragraph, `# ` heading, `- ` bullet, `**bold**`), *Insert a field* chips (system fields, and the staff fields), the fields the salesperson completes (key, label, type, required, options), what the customer does (reads, acknowledges, signs; consent sentence; link validity), a change note, and **Save as version N**. A live preview beside it shows the dynamic staff fields as typed inputs, the text as the customer receives it (drawn from blocks, never injected HTML), and *Required fields completed* only when a send would succeed. Version history below. Read-only without `documents.manage_templates`. In the menu under Administration for template managers and for managers who read templates | `documents.read_templates`; editing `documents.manage_templates` |
| Customer documents and finance on the lead (2026-12-17, ADR-120, ADR-122) | A card on `/crm/leads/:publicId` below the enquiry: **Initial Document Disclosure** with its status (*Not sent*, *Sent, not opened*, *Opened, not acknowledged*, *Acknowledged* with its valid-until date, *Expired*, *Cancelled*), reference, version, sent and opened times, and *Show the evidence* (time, IP, device, version, fingerprint, consent shown); buttons *Email the IDD* (from the salesperson's address), *Get a link to copy* (the link shown once, with its expiry) and *Open in WhatsApp* (click-to-chat on the salesperson's device — WhatsApp is not connected, which the card says), *Cancel the IDD* with a reason. **Finance application** with its status and the next moves as buttons (*Start application*, *Lender approved*, *Lender declined*, *Withdraw*), an optional note, and its history; until the IDD is acknowledged it says it is waiting. **Send a message from a template**: choose a message, complete its typed fields, *Required fields completed*, *Email it to the customer*; after *Lender approved* or *Lender declined* the matching message is chosen. **Sent to the customer** lists every delivery with its status; **Documents issued** lists the customer's documents | `crm.view_lead`; sending `documents.generate`; finance moves `crm.move_lead` |
| Customer document page (2026-12-17, ADR-120, ADR-123) | `/d/:token`, public, outside the signed-in layout: the dealership's name, the reference, the document drawn from blocks; for a document the customer **acknowledges**, the consent sentence with an unticked box and **I Acknowledge and Authorise** (enabled only when ticked); for one they **sign**, *Your full name*, a box to draw the signature in (*Clear the signature*), the consent box and *I agree to sign this document electronically*, then **Sign and Authorise** (enabled only when all are done), and the receipt shows the signature and name; then an *Acknowledged* block with date, reference, version and fingerprint that prints with the page; *Print or save as PDF*. Any failure shows only *This link is no longer valid — please contact the dealership*. No staff names, no menu, `noindex`, `no-referrer` | Public — the link is the credential |
| Documents and consent on the customer profile (2026-12-17, IDD-R-13) | A section on `/crm/customers/:publicId`: the IDD state and consent date, every document issued with status and dates, and finance applications, from any lead | `customers.view` |
| Issuing documents and uploads on the lead (2026-12-17, Phases 3 and 4, ADR-123, ADR-124) | On the lead's documents card: **Issue a document** — choose a document (unavailable ones listed with the reason, such as the final invoice), a line saying whether the customer signs or confirms it, its typed fields, *Required fields completed*, then *Email it*, *Get a link to copy* or *Open in WhatsApp*. **Documents issued** gains *Open* (the staff copy in a dialog: the text as the customer saw it, then *Signed by the customer* or *Acknowledged by the customer* with the evidence and the drawn signature) and, on an outstanding document, *Email it again* and *New link*. **Ask the customer for documents** — tick *Driving licence (front)*, *Driving licence (back)*, *Proof of address*, *Other document*, an optional note, then the same three ways to send; **Documents requested** shows each item's state and *Cancel the request*; **Uploaded by the customer** as on the profile | `crm.view_lead`; issuing and requests `documents.generate`; uploads as below |
| Document centre on the customer profile (2026-12-17, PROF-R-1..3) | The *Documents and consent* section becomes tabs: **Finance and consent** (IDD, consent date, finance applications; reservations and deposits *arrive with the reservation screens*), **Issued documents (n)** with *Type* and *Status* filters and *Open*, **Signed receipts** (signed and acknowledged only), **Uploaded documents** (requests and files: type, file name, size, received date, status *Waiting to be checked*, *Being checked*, *Accepted*, *Rejected* with the reason; *Open* downloads it and is recorded; with `documents.verify`, *Accept*, *Reject* with a reason the customer sees and a note they do not, and a type select to re-classify), **Communication history**. Without `documents.view_customer_files` the uploads tab says the user has no permission to see uploaded documents (403 state), never an empty list | `customers.view`; files `documents.view_customer_files` (a Sales Executive only for customers on their own leads); review `documents.verify` |
| Customer upload page (2026-12-17, ADR-124) | `/u/:token`, public, outside the signed-in layout, phone first: the dealership's name, *Send your documents*, a greeting with the customer's first name, the staff note, one row per requested item with *Take a photo or choose a file* (opens the camera or files; JPEG, PNG or PDF up to 20 MB) and its state (*Needed*, *Received, thank you*, *Accepted*, *Please send it again* with the reason); *We have everything we asked for* when complete. Any failure shows only *This link is no longer valid*. `noindex`, `no-referrer` | Public — the link is the credential |
| Teams and leave (2026-12-16, client 16:12, ADR-110) | `/crm/teams` (**Teams**): create, rename, switch off; a card per team with members and an Add select (a person already in a team shows "now in …"). `/crm/leave` (**Staff leave**): add leave for a sales executive, Single day or Date range, and the booked list with Cancel leave. **My profile** gains an **On leave** card for one's own leave. Sales performance's monthly section adds **Won leads by team**. Lead assignment shows "No, on leave today" | Teams and Staff leave: `crm.assign_lead`; own leave: signed in |
| `/crm/my-day` (2026-12-16, `ADR-106`) | **My day**: four numbers (open leads, new today, overdue, due today) with their definitions, open leads by stage, overdue and today's follow-ups with Done, and the next 7 days. A **Follow-ups** card on the lead page schedules, edits, completes and cancels. A reminder banner appears across the app when a follow-up's reminder time arrives | `crm.view_lead` (follow-ups: `crm.manage_activity`) |
| `/dashboard` (2026-12-17, `ADR-119`) | **Dashboard** replacing the placeholder: greeting and scope (Team view / Your leads), six key figures (open leads, unassigned, over time in stage, overdue follow-ups, due today, 48-hour review) each with its definition, pipeline by stage, open leads by salesperson (assigners) or newest leads, the 48-hour review (first five), the caller's follow-ups, a link to Sales performance. No figure from an unbuilt module | `crm.view_lead` (team figures: `crm.assign_lead`) |
| Schedule (2026-12-21, `ADR-137`) | A **Schedule** button in the lead page's **Customer profile** card (moved from the header 2026-12-22, client; the lead page's **Schedule** card, which replaces the inline follow-up form, shows only once something is or was booked) and on `/crm/customers/:publicId` opens one dialog with a tab per kind: Meeting (title, date, start, end, description, vehicle optional), Test drive (titled **Test Drive / Viewing** since 2026-12-28) and Vehicle handover (date, start, end, description, vehicle required), Follow-up call (what about, date, time), Task (title required, date, time, description), Note (amended 2026-12-21, `ADR-138`: saved as a task in the diary, the note as its description, date and time; on a lead or a customer). With no customer found, **New walk-in customer** adds one (first name, last name, mobile or email) and books on them. The lead or customer and the primary registration are filled in; **With** and **Remind** for every kind; a warning when the car is booked at the same time. A green **Customer arrived** banner on every page, naming who the booking is with, for the person the booking is with, the lead's salesperson and holders of `diary.arrival_alerts` (`ADR-138`), with **Seen**, which hides it for that person only. In the Diary the customer's name opens the profile only with `customers.view` | `crm.manage_activity` or `diary.use`; new walk-in `customers.manage`; the banner `crm.manage_activity`, `diary.use` or `diary.arrival_alerts` The booking form's **With** choice shows only with `diary.book_for_others` (reception and managers, 2026-12-24, `ADR-140`); **New walk-in customer** sits beside the Customer label. |
| Sidebar (2026-12-17, `ADR-119`) | Lucide line icons beside every item; a toggle collapses it to icons with tooltips, remembered in the browser; icons only below 768px. Items, order and permission conditions unchanged. Lead stages carry an icon on the board column headers and the dashboard (New Lead sprout, Qualified message, Booking / Viewing calendar, Reserved / Deposit pound badge, Handover key, Won trophy; client 11:42) | as each item |
| 48-hour review (2026-12-17, `ADR-118`) | A notice and a **48-hour review** table on `/crm/my-day` (and the dashboard): lead, site, salesperson, hours held, stage, **Reviewed**. Never shown to a salesperson | `crm.assign_lead` |
| Customer page additions (2026-12-17, `ADR-116/117`) | **Profile** card (created, created at site, created by, sites dealt with; "Not recorded" for older profiles) and **Assignment history** across all the customer's enquiries (who, role, site, reason). The lead page History names the actor, role and site of each hand-off | `customers.view` (history: also `crm.view_lead`) |
| `/crm/leads` default view (2026-12-16, `ADR-105`) | Leads opens as the person's chosen view; with no choice, the board for a salesperson and the list for everyone else. An **Opens as** choice sits beside the List/Board switch | `crm.view_lead` |
| Sales executive on the lead (2026-12-17, `ADR-115`) | `/crm/leads/:publicId`: the **Actions** card (Move stage, Mark lost) shows with `crm.move_lead`; Assign still needs `crm.assign_lead`. The Enquiry card offers **Add missing details** (recorded fields locked, dashed) with `customers.manage` alone, and **Add customer details** on an open lead with no customer. `/crm/customers/:publicId` offers the same **Add missing details** and adding (not removing) other phones and emails | `crm.move_lead`; `customers.manage` |
| `/crm/customers/:publicId` (2026-12-16, `ADR-104`) | **Edit details** (name, email, phones, address) and **Other phones and emails** (add with a label, remove) for `customers.edit_details`; read-only for everyone else. The lead page's Enquiry card shows the customer's address and an *Edit customer* link | `customers.view` |
| `/crm/assignment` | **Added 2026-12-16 (`ADR-103`).** Lead assignment: automatic on/off and the open-lead limit (`crm.configure`), leads waiting and why, *Assign now*, the salespeople who can receive leads with their open leads. Menu item *Lead assignment* | `crm.assign_lead` |
| Board card and Mark lost (2026-12-28, user 13:41 and 14:48) | `/crm/leads/board`: a card has one arrow, on to the next stage, at the right end of its stage and follow-up line; no back arrow and no **Mark lost**. The salesperson is between the registration and the source, also on a closed card, by the first four letters of the first name as in **Reserved by**, with the whole name on hover and for a screen reader; a lead with nobody says **Unassigned**. Going back is by drag and drop, or **Move stage** on the lead. `/crm/leads/:publicId`: **Mark lost** is a button under the names, opening the same reason and note dialog; the **Actions** card keeps Move stage and Assign. A phone keeps the whole name and **Move stage** at the foot of the card, and both buttons in the lead's foot bar. Replaces the card buttons of 2026-12-17 (`ADR-112`) and the Actions card's Mark lost (`ADR-115`) | `crm.move_lead` |
| Stage bars (2026-12-28, user 14:51) | `/crm/leads/board`: each stage's title, count, target and sort sit on a grey bar that points to the next stage; the first starts straight and the last ends straight. Only the background: the title still opens the list and the sort works as before. A phone keeps its stage pills | as the board |
| Stage pop-ups (2026-12-28, user 13:49, `ADR-145`) | Moving a lead opens the pop-up of the stage it lands in, from the arrow, a drag, the lead's **Move stage** or a phone's: **Commu. Started** has four tiles with an icon and a check box (Email, SMS, WhatsApp, Call) and an optional note; **Reserved / Deposit** the amount and four tiles (Card machine, Bank transfer, Stripe link, Cash); **Viewing** and **Handover** a month calendar (Monday first, arrow keys, today ringed) and a time every 15 minutes, with a line saying who, which car and that it goes in the diary. A payment or booking already there is shown with a tick box to add another. A past time and a car already booked then are warnings. What is missing is said in the pop-up after the first try. **Cancel** leaves the lead where it was; a dragged card is placed once the move is saved. On a phone the pop-up is a sheet | `crm.move_lead` |
| Deposit with a handover (2026-12-30, user 09:34, `ADR-159`) | In the **Handover** pop-up, under the note about the diary: **Deposit amount (optional)** and the list **Deposit received by**. When something was paid before, a line says how much and what this brings it to: "£99 received so far, £500 with this." The green deposit marker on the card and the lead shows the total; its tooltip: "Deposit: £500 in 2 payments, the latest £401 by card machine on …" | `/crm/leads/board`, `/crm/leads/:publicId` (`crm.move_lead`) |
| Correct deposit (2026-12-28, user 16:06, `ADR-146`) | `/crm/leads/:publicId`: a small **Correct deposit** button beside the deposit's amount, also on a won, lost or moved-back lead, when a deposit on it was typed by hand. The pop-up says what the deposit says now, who typed it and when, and has the amount, the four ways of paying and **Reason for the correction**; it asks which deposit when there are several. If a colleague corrected it first, it says so, shows the new figure and keeps what was typed. Each correction is a step in the lead's **History** (**Deposit corrected**: the old figure, the new one, the reason and who), and in **Previous enquiries** on the customer's next lead. On a phone the pop-up is a sheet | `crm.configure` |
| Remove deposit (2026-12-31, user 10:26, `ADR-162`) | `/crm/leads/:publicId`, **Quotes & deals**: **Remove deposit** beside **Correct deposit**, also for a payment that a reservation email reported. The pop-up names the deposit, says that the lead stays in its stage and that the history keeps it, asks which one when there are several, and has **Reason for removing it**. If a colleague changed it first, it says so and shows what it says now. A removed deposit leaves the table and every total; it is listed below the table with the corrections, in **History** (**Deposit removed**) and on the customer's next lead. A payment that an email reported once more says *Same payment in a reservation email* and when. On a phone the pop-up is a sheet | `crm.configure` |
| A lead that could not be read (2026-12-31, user 10:26, `ADR-162`) | The pop-ups of Reserved / Deposit, Viewing, Handover and Won say **Could not load this lead** with **Try again**; the button to move stays grey until what is paid and booked is known | `crm.move_lead` |
| A hidden lead comes back (2026-12-31, user 10:26, `ADR-163`) | When its customer gets in touch, the lead is on the board and the list again, and its salesperson has *Back on the board: the customer got in touch again* in the bell and on My day, due within the hour | `crm.view_lead` |
| The customer found from a number or email (2026-12-31, user 10:26, `ADR-142`) | New enquiry, a walk-in in the Schedule pop-up, Add customer details: as soon as the number or email changes, the customer found before is dropped, and the button says **Checking…** and waits until the new one has been looked up | as the form |
| Theme control (2026-12-28, user 16:05, `ADR-147`) | Top bar, left of the bell: four swatches (Lime, Lilac, Peach, Teal) and a light and dark switch; on a phone, a **Theme** row on More. It applies at once and is kept in the browser. | any |
| Registration plate (2026-12-28, user 16:10, `ADR-147`) | White with a blue band on the left and black bold letters, in every theme: lead page, board, Diary, Activities, Inbox, My day, reports, customer list and customer page. | any |
| Hot, warm, cold (2026-12-29, user 09:49, `ADR-149`) | Three light bars, red, yellow and blue, along the top of a board card and beside the name in the Leads list; the lead's own is longer and stronger (user 11:59). On the lead's page its word with a flame, sun or snowflake. The same colours in every theme. Hover, tap or Enter opens the state, why, **Hot / Warm / Cold** and, for a mark made by hand, **Back to automatic**. Hot to cold asks why. Scrolling the page closes the panel, scrolling a long reason in it does not (2026-12-31). | `crm.view_lead`; to change, `crm.move_lead` |
| History says who (2026-12-29, user 12:31, `ADR-151`) | Every step of a lead's History ends with "by name (role) · at site", or "by System" and what it came from. | `crm.view_lead` |
| Won pop-up (2026-12-29, user 09:49, `ADR-148`) | Says that the lead closes and who can reopen it; when the deposit is short, how much is missing and the deposit fields. **Cash** is offered only to a Sales Manager or System Admin; others read whom to ask. | `crm.move_lead` |
| Quiet leads (2026-12-29, user 09:49, `ADR-150`) | One line in the bell and a **Quiet leads** list on My day for the salesperson; **Missed nudges** on My day and in the lead alerts bell for those who assign leads. Neither shows when empty. | `crm.move_lead`; `crm.assign_lead` |
| Logo (2026-12-29, user 10:08) | The client's round badge in place of the teal square beside the name at the top of the side menu, also when the menu is collapsed. Its corners are transparent, for dark mode. | any |
| `/sales/pipeline` | Deal pipeline board | `sales.move_deal` |
| `/crm/config/stages` | Stage settings: name, probability, rotting days, order | `crm.configure` |
| `/crm/config/fields` | Custom field builder for leads and deals | `crm.configure` |
| `/crm/config/lost-reasons` | Lost reasons, with a free-form toggle | `crm.configure` |
| `/crm/config/activity-types` | Activity types with active toggles | `crm.configure` |
| `/crm/config/labels` | Label names and palette colours | `crm.configure` |
| `/settings/integrations` | Connector dashboard with status, counters and last error | `integrations.view` |
| `/settings/integrations/:id` | Provider-specific connector configuration and Test connection | `integrations.manage` |
| `/settings/integrations/ingestion` | Received items by state: review queue, failures, duplicates | `integrations.view` |
| `/crm/leads` | Lead inbox, filtered to the actor's authorised scope | `crm.view_lead` |
| `/crm/leads/:publicId` | Lead detail with customer, vehicles, source, enquiry, history | `crm.view_lead` |
| `/crm/leads/:publicId/convert` | Vehicle selection and conversion to a deal | `sales.move_deal` |
| `/settings/integrations/email` | **2026-12-15 (`ADR-102`):** a *Microsoft 365 mailbox* card at the top (mailbox, checked every, last and next check, what the last check found, last error, Check now for `integrations.manage`; or which settings are missing); the upload card is renamed *Upload emails by hand*. **Added 2026-12-15 (M1 phase 4).** Received lead emails with their state, sender format and result (no sender address, subject or body); where the deployment enables the test mailbox, an `integrations.manage` user can upload `.eml` files | `integrations.view` |
| `/crm/leads/new` | **Added 2026-12-15 (M1 phase 3).** Staff capture of an enquiry; shows whether it became a new lead or was attached to an open one | `crm.view_lead` |
| `/crm/customers/:publicId` | **Added 2026-12-15 (M1 phase 3).** Customer 360: contact, vehicles of interest, every enquiry, every source (enquiries and sources only with `crm.view_lead`) | `customers.view` |

**As built 2026-12-15 (M1 phase 3).** `/crm/leads` is a plain list of open leads (the board view is phase 5);
`/crm/leads/:publicId` shows the enquiry as received, the customer match, the stock link, the sources on the lead
and every enquiry of the same customer. These are working screens for testing the lead model, in the existing
styles; the Ocean Teal CRM screens replace them in phase 5.

**As built 2026-12-15 (M1 phase 5).** `/crm/leads/board` is built: one column per active lead stage with its
count and target days, cards showing name, source, time in stage (overdue and due-soon badges carry words, not
only colour) and the assignee's name. A card moves by its **Move to** list (keyboard route) or by dragging it to
another column (accelerator), both through `EP-LBC-004`. `/crm/leads` and the board share a List / Board switch;
the switch shows only with `crm.move_lead`. `/crm/leads/:publicId` adds an **Actions** card for an open lead
(move stage and mark lost with `crm.move_lead`; assign with `crm.assign_lead`, from `EP-LBC-007`'s assignee list)
and a **History** table of stage moves and assignments with names. `/crm/customers/:publicId` shows telephone and
address, stage names instead of codes, and an open-enquiry count. Each page has loading, empty, error, 403 and
404 states, and the CRM browser test in `frontend/e2e/` runs axe (WCAG 2 A/AA) on every one.

**After the client's phase 5 test (2026-12-15, `ADR-099`).** `/crm/leads`: newest first; Source, Stage and
Assigned to filters (with Unassigned) for `crm.assign_lead`, in the URL; Show hidden leads for `crm.configure`; Won
and Hidden badges; a Received column. `/crm/leads/board`: won leads stay in Won; the whole card opens the lead.
`/crm/leads/:publicId`: Actions only for `crm.assign_lead`; Enquiry; Sources on this lead | Other enquiries;
History (4/12) | Communication (8/12) with the conversation, a comment box and Send SMS / Send email / Send
WhatsApp, each in a dialog (From and To filled in; Subject and a large message box for email; a not-sent notice
for SMS and WhatsApp); Hide from board / Show on board for `crm.configure`. New route **`/account` My profile**
(every signed-in user; linked from the top bar): account details, own email, change password.

**15:20 follow-up (`ADR-100`).** The Send email box has a formatting editor (Bold, Italic, Underline, Bulleted and
Numbered list, Link, Clear formatting); sent emails show their formatting in Communication. Action buttons sit side
by side, sized to their labels, 12px apart. Every page's stacked rows are at least `--space-row` (5px) apart, set
once in `tokens.css` and applied by `app.css`; the Actions card's drop-downs keep their natural height.

**Configuration screens offer deactivate, never delete.** The control is labelled *Deactivate*, explains that
records keep the item, and refuses with a named list when records would be orphaned (`CFG-R-5`, `CFG-R-20`).

**Both boards are operable without a mouse.** Every stage transition has a keyboard-reachable control
(`FR-PIPE-008`); drag-and-drop is an accelerator, never the only route. Colour is never the sole carrier of a
stage or a temperature (`FR-PIPE-007`, `CRM-R-98`).

### 11.2 The lead page (2026-12-29, `ADR-158`)

`/crm/leads/:publicId` (`crm.view_lead`), after the user's picture of 29 December (14:54): a bar on top, the customer on the left,
tabs on the right, and the ways to write to the customer under them. It replaces the order and the cards that the rows and notes
above describe for this page: the **Customer profile**, **Actions**, **Communication** and **Schedule** cards, the overview bar and
the two columns of cards. What each function does, who may use it and what the server checks are as those rows say.

| Part | What is there | Shown with |
|---|---|---|
| Bar, left | Back to the list as it was filtered; the name; three pills. **Stage**: the stage, the days in it and *due soon* or *overdue*, or *Won*, or *Lost: reason*. Its menu moves the lead to another stage (with that stage's pop-up, `ADR-145`), **Mark lost**, **Hide from board** or **Show on board**, **Reopen lead**. **Temperature** (`ADR-149`) on an open lead. **Salesperson**: its menu assigns the lead | Menu: `crm.move_lead`; hide, show and assign `crm.assign_lead`; reopen `crm.configure`. With none of them a pill has no menu |
| Bar, right | Previous lead, **Next lead** *n of N*, **Schedule**, **Ask AI** (marked *off*; it explains that no assistant is connected). Calling is at the foot (user, 2026-12-30) | Schedule `crm.manage_activity` |
| Left, customer | The name, which opens the customer's own page, and a pencil: **Edit customer details** or **Add missing details** (**Add customer details** is a button in words); phone, email and address, each with a copy button; *Do not contact*; the sources, the primary one first, and the location, all as the same plain chip (user, 2026-12-30). **Lead details** opens to: created, name and registration as received, how the customer was matched, other phones and emails, the note of a lost lead, and the sources with channel and time | The address and other contacts `customers.view`; **Edit** `customers.edit_details`; what is missing `customers.manage` |
| Left, enquiries | **New enquiry**, with this customer's details filled in. The car is one tile: the primary registration, linked to stock or not, and a pencil for **Registrations**. Under them one fact to a line, in this order, each only when there is something to say: **Deposit** (everything paid on the lead, `ADR-159`, green; opens Quotes & deals, where every payment is), **Finance** (once there is an application; opens Documents), **Reserved elsewhere** (on how many leads; opens the notice), **Other leads on this car** (how many are open; they open in place, by salesperson). After the primary registration changed, a line that is about another car names that car; a deposit paid for several says *Deposit on 2 cars*. Below the tile **Other cars**, and **Other enquiries**, newest first; each opens in a dialog | Registrations `crm.move_lead`; finance as on Documents |
| Left, notes | The team's notes, newest first (they were *comments*), and a box to write one at the foot | Writing `crm.manage_activity` |
| **Timeline** | In one order: the enquiry and further enquiries, stage moves, assignments, changes to the customer, registrations added, deposits corrected or removed, finance steps with their note, documents shared by a link or cancelled, calls and bookings done, arrivals, the loss, and every message and note. **Everything** or **Messages**. An email shows the document or template it was sent from, why it was not sent if so, and its first lines with **View email** and **Reply**. **History** opens the day-by-day dialog (`ADR-143`, `ADR-151`), finance steps included | Messages as before; **Reply** `crm.manage_activity`, not on a do-not-contact lead |
| **WhatsApp** | The recorded messages as a chat, a line saying that WhatsApp is not connected, and a link that opens the chat in WhatsApp itself | Writing `crm.manage_activity` |
| **Documents** | The **Customer documents and finance** card, unchanged | As the card |
| **Appointments** | The **Schedule** card, unchanged; the tab counts what is booked and says *n overdue* | `crm.manage_activity` |
| **Quotes & deals** | The stage or how the lead ended, what is still needed before Won, the finance status; the deposits with **Correct deposit**, **Remove deposit** (`ADR-162`) and every correction and removal. Quotes: says that Cargem does not make them yet | **Correct deposit**, **Remove deposit** `crm.configure` |
| Foot | **Log a call**, whose pop-up also dials the number, **Send a WhatsApp message**, **Send an email**, **Send an SMS**. Closing one of these boxes clears what was typed in it (2026-12-31). On a do-not-contact lead the reason is there instead | `crm.manage_activity` |

1. **Address.** The open tab and the *Messages* filter are in the URL (`tab`, `show`); the next lead opens on the same tab.
2. **Order.** On a desk the timeline is oldest first and opens at the newest, like a chat (`CRM-R-105`). Where the page itself
   scrolls (a tablet, a phone) the newest comes first.
3. **Next lead.** The list or board column the lead was opened from, in the order it was shown. Opened from elsewhere: its
   salesperson's open leads in the same stage, longest in the stage first; a lead alone in its stage gets all their open leads.
4. **Sizes.** From 1100px wide and 600px high the page fills the window and its two sides scroll by themselves. Below that it is
   one column: the left side is a first tab, **Details**, and the foot's buttons stand above Timeline and WhatsApp. Below 768px
   section 8.1 applies.
5. **Honest controls.** Nothing looks as if it works when it does not: the assistant is marked *off*, WhatsApp and SMS are
   *recorded, not sent*, and there are no made-up quotes, tags or car details.
6. **States.** Loading, 403, 404 and error with **Try again** for the page; the messages, the documents, the bookings and the
   earlier enquiries each have their own, so one that fails leaves the rest usable. The timeline names the part it could not read:
   a gap would look as if nothing had happened.
7. **Up to date.** What is done on one tab shows on the others at once. What the customer does shows on coming back to the window and
   on opening a tab.
8. **Text on the left** (user, 2026-12-30). One text for every line: 13px regular (15px on a phone), grey for what the line is about,
   black or a status colour for what it says. Only the headings are larger and bold. The lines stand 24px apart, the least at which two
   copy buttons can be pressed one by one (WCAG 2.5.8); 32px on a touch screen, and 44px on a phone where a line can be pressed.

## 12. Page-to-endpoint map

| Page | Endpoints |
|---|---|
| Login | EP-AUTH-001, EP-AUTH-003 |
| Dashboard | EP-DASH-001…004 |
| Inventory list | EP-VEH-001, EP-VEH-011 |
| Intake wizard | EP-VEH-003, EP-VEH-006, EP-VEH-011, EP-PUR-003, EP-PUR-008, EP-SUP-001 |
| Vehicle detail | EP-VEH-002, EP-VEH-007, EP-VEH-008, EP-VEH-010, EP-VEH-009, EP-INSP-004, EP-PREP-001, EP-FILE-002, EP-FILE-005, EP-COST-001 *(gated)* |
| Purchase list/detail | EP-PUR-001, EP-PUR-002, EP-PUR-005…010 |
| Suppliers | EP-SUP-001…004 |
| Customers | EP-CUS-001…004 |
| Reservations | EP-RES-001…004 |
| Sales | EP-SAL-001…006, EP-CUS-001 |
| Reports | EP-RPT-001…003 |
| Audit | EP-AUD-001, EP-AUD-002 |
| Users | EP-USR-001…008, EP-AUTH-009, EP-AUTH-010 |
| Roles | EP-ROLE-001…005, EP-PERM-001 |
| Settings | EP-SET-001, EP-SET-002 |
| Profile | EP-AUTH-004, EP-AUTH-007 |

## 13. Design system governance

1. Tokens are the only source of colour, spacing, type and radius. A raw hex value in a feature folder is a review rejection.
2. New reusable components go to `components/` with a Storybook-free usage example in the PR description; page-local components stay in the feature folder.
3. Any visual pattern used twice becomes a component; any component used once is questioned.
4. Screens are reviewed against this document, not personal preference.
5. Accessibility is verified per page during development, not only at the end.
