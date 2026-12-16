# Module: Admin Metrics and Business Dashboards

> **Owner:** Product & Engineering
> **Canonical artefacts:** the metric catalogue, definitions, the admin board, drill-through
> **Status:** Draft for client review — from the walkthrough on 2026-12-05
> **Related:** [M-METRICS](../crm-reservation/README.md) · [PRODUCT_REQUIREMENTS](../PRODUCT_REQUIREMENTS.md) §7.3 · [SYSTEM_ARCHITECTURE](../../architecture/SYSTEM_ARCHITECTURE.md) · [ADR-059](../engineering/DECISIONS.md)

---

## 1. What the client asked for

> *"As an admin I want to see all the metrics: how many washes have been done this month, how much cash they
> have, the Due-In list, the number of cars sold and values, and all other important metrics."*

Four named examples, and an instruction to cover the rest. This module defines the catalogue, the
definitions, and the rule that keeps every figure defensible.

| ID | Rule |
|---|---|
| MET-R-1 | Every metric has **one definition**, written here, and every screen uses it. Two screens must never show different numbers for the same word. |
| MET-R-2 | Every number is **drillable** to the rows behind it. A figure an admin cannot open is a figure they cannot act on. |
| MET-R-3 | Every metric states its **period** and its **as-at time**, and refreshes visibly. |
| MET-R-4 | Permission-gated metrics are **absent** from the response without the capability, not null. |
| MET-R-5 | Rendering is **not** the source of truth: the server computes, the client displays. No metric is calculated in the browser. |

`MET-R-1` and `MET-R-5` exist because the most common failure of a dashboard is two of them disagreeing. The
moment a manager finds a number they cannot reconcile, they stop trusting the whole board.

## 2. The admin board

A single screen, grouped, with a period selector (today, this week, this month, this quarter, custom).

### 2.1 Operations

| Metric | Definition | Source |
|---|---|---|
| **Washes completed** | Count of completed valeting tasks in the period, by site | `tasks` where kind = valeting, status completed |
| Washes outstanding | Open valeting tasks now | `tasks` |
| Cars in preparation | Vehicles in `New In` now, split by MPI done / not done | `vehicles`, `mpi` fields |
| MPI overdue | Vehicles past the 48-working-hour deadline | derived |
| Health checks pending | Vehicles with HC `Pending` | `vehicles.health_check_status` |
| Parts-blocked vehicles | Vehicles whose parts gate is closed with tasks outstanding | tasks + parts |
| Jobs at risk / overdue | Open jobs past their warning point or due time | `jobs` (`M-JOBS` `JOB-R-26/27`) |
| Moves completed | Jobs completed in the period, by trigger kind | `jobs` |

### 2.2 Stock and sales

| Metric | Definition | Source |
|---|---|---|
| Cars sold (units) | Count of sales not cancelled, by `sold_at` in the period | `sales` |
| Cars sold (value) | Sum of `sale_price_snapshot` for the same set | `sales` |
| Gross profit | Sum of the **VAT model's** gross figure, never `sale − cost` computed inline | `VAT_AND_MARGIN_MODEL` |
| Gross margin % | Gross profit ÷ sale value for the same set | derived |
| Average days to sell | Mean of `sold_at − on_site_date` | derived |
| Average days to site | Mean of `arrived_on_forecourt − purchase_date` | derived |
| Stock on hand | Vehicles in a sellable or held status now | `vehicles` |
| Stock value | Sum of landed cost for stock on hand | cost ledger |
| Ageing buckets | 0–30, 31–60, 61–90, 91–120, 120+ days since `on_site_date` | derived |
| Funded stock at 120 days | Vehicles approaching or past the funding deadline | `M-DUE_IN` §5.2 |

**Judgement — gross profit must come from the VAT model, not a subtraction.** Margin-scheme vehicles are
VAT-inclusive with tax accounted on the margin; a plain `sale − landed cost` overstates profit on almost
every car. This is the single most likely place for the board to be confidently wrong.

### 2.3 Money

| Metric | Definition | Source |
|---|---|---|
| **Cash position** | Sum of settled incoming minus settled outgoing payment transactions, plus a manual opening balance | `payment_transactions` |
| Deposits held | Sum of settled deposits not yet refunded or applied | `payment_transactions` + `refunds` |
| Refunds pending | Count and value in `ASSESSED`/`APPROVED` | `refunds` |
| Refunds failed | Count and value in `FAILED` — **always visible** | `refunds` |
| Funded settlements due | Sold funded cars awaiting funder payment, highest priority | `M-CRM` `CRM-R-44…46` |

**On "how much cash they have":** the platform records movements it knows about — deposits in, refunds out,
funder settlements. It does **not** hold the bank balance. `MET-R-6` requires the board to label this figure
exactly what it is: *"cash recorded in the system"*, with a manually entered opening balance, so nobody
mistakes it for a bank reconciliation. `OD-MET-1` asks whether a real balance should be maintained.

### 2.4 CRM and pipeline

| Metric | Definition |
|---|---|
| Leads received | By source, in the period |
| **Distinct customers enquiring** | Count of distinct customers — not leads (`BRL-006`) |
| Conversion by source | Sales ÷ leads, by source, using the weight bands |
| Viewings held | Appointments where the customer attended |
| Reservations opened / converted | By our reservation states |
| Lead response time | Median time from lead received to first outbound contact |
| **Sales performance** (2026-12-16) | Workload, stage counts, one salesperson's pipeline, slowest-moving leads, sold vs lost, monthly salesperson table: definitions in `ADR-108`, screen `/crm/reports` |

`BRL-006` reappears here: counting leads as enquiries inflates the number every time one customer talks to
three salespeople, which is exactly what the client wanted prevented.

### 2.5 Due-In and buying

| Metric | Definition |
|---|---|
| Due-In outstanding | Vehicles purchased but not yet promoted to stock |
| Due-In ageing | Days since purchase, bucketed |
| Purchase spend | Sum of purchase totals in the period |
| OCR acceptance rate | Accepted suggestions ÷ suggestions, the measure of the 20p lookup and OCR value |

## 3. Metric delivery rules

| ID | Rule |
|---|---|
| MET-R-6 | A figure the system cannot know is **labelled** as recorded-in-system, never presented as authoritative. |
| MET-R-7 | A metric with no data shows **0 or "no data"**, distinctly — never a blank that could mean zero. |
| MET-R-8 | Period comparisons show both periods and the delta, not just a percentage. |
| MET-R-9 | Any metric that is expensive to compute is **pre-aggregated on a schedule**, with its last-refresh time shown. |
| MET-R-10 | Dashboard queries are read-only and run through the reporting views (`AGENTS.md` §5.3). |

## 4. Performance

The board must load in about a second even with 286,000 legacy vehicles.

| ID | Rule |
|---|---|
| MET-R-11 | Live counts over large tables use covering indexes; nothing scans `vehicles` for a headline figure. |
| MET-R-12 | Historical aggregates are materialised nightly into a summary table and read from there. |
| MET-R-13 | Today's figures are computed live, because they are small and must be current. |
| MET-R-14 | A slow metric degrades **its own tile**, not the board — each tile loads independently. |

**Judgement — live today, materialised before today.** A manager checking the board at 09:00 needs today's
numbers to be real; nobody needs last quarter's recalculated on every page load. Splitting by age gives both
correctness and speed without a cache that can silently lie.

## 5. Drill-through

| ID | Rule |
|---|---|
| MET-R-15 | Every tile opens a list of the underlying rows, filtered by the same period and definition. |
| MET-R-16 | The list exports to CSV with the same filters and the same field gating. |
| MET-R-17 | The drill-through count always equals the tile figure; a mismatch is a defect, not a rounding note. |

## 6. Data

| Entity | Kind | Notes |
|---|---|---|
| `metric_definitions` | **NEW** | Code, label, definition text, formula reference, capability, aggregation |
| `metric_snapshots` | **NEW** | Period, metric code, value, computed at, tenant — the materialised history |
| `cash_opening_balance` | **NEW** | Manual opening balance per period, with actor and note |

No new transactional tables: every metric is a projection over existing data (`MET-R-10`).

## 7. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-MET-1 | Should the system maintain a real cash balance, or stay a movement record with a manual opening figure? | `MET-R-6` and whether bank reconciliation is in scope |
| OD-MET-2 | **Answered 2026-12-11:** a wash is the **procedure a car undergoes when it is bought or sold, or before handover** — done so the car looks good. It is a procedure, not a single valeting task. | The client's own example metric |
| OD-MET-3 | Which metrics may a non-admin manager see, and which are director-only? | Permission granularity |
| OD-MET-4 | Are targets set for any metric — washes per day, days-to-sale? | Whether the board shows attainment or only actuals |
| OD-MET-5 | Should the board be printable or emailed as a daily summary? | Delivery format |
