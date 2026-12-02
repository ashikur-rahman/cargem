# VAT and Margin Model — Margin vs Standard Stock

> **Owner:** Product & Finance
> **Canonical artefacts:** `VAT-*` rules, stock schemes, per-scheme profit formulas, worked examples
> **Status:** Model agreed with the client; invoice presentation pending accountant confirmation
> **Last updated:** 2026-12-02
> **Related:** [PRODUCT_REQUIREMENTS.md](./PRODUCT_REQUIREMENTS.md) §7 · [LEGACY_SYSTEM_ANALYSIS.md](../legacy/LEGACY_SYSTEM_ANALYSIS.md) · [DECISIONS.md](../engineering/DECISIONS.md) ADR-030

---

## 1. Why this document is separate

Profit in this business depends on **how a vehicle was bought**, not only on the price it sold for.
Cargem divides stock into two schemes with different arithmetic. Every margin figure on a dashboard,
report, deal screen and export must be computed by the rule defined here and nowhere else. This
document is the single definition site; `PRODUCT_REQUIREMENTS §7` references it.

## 2. The two stock schemes

| Scheme | Bought | VAT position | Profit basis |
|---|---|---|---|
| **Margin** | Dealer acquires the vehicle **without reclaimable VAT** (typically a private or non-VAT-registered seller). | VAT is accounted on the **selling margin**, not the full sale price. | Sale price minus purchase cost, where purchase cost carries no VAT. |
| **Standard** | Dealer acquires the vehicle **with VAT** (typically trade or auction, VAT invoice issued). | VAT is charged on the full sale price. | Net-of-VAT sale price minus net-of-VAT purchase cost. |

A third value, `EXEMPT`, exists for completeness (e.g. certain commercial vehicles) and follows the
standard net-of-VAT computation without a VAT line.

## 3. Formulas (canonical)

`rate` is the VAT rate as a percentage (default `20.00`), read from `system_settings`, never hard-coded.

### 3.1 Margin scheme

```
purchase_cost_net  = purchase_price_entered          -- no reclaimable VAT
additional_costs   = Σ other cost-ledger rows (net)
landed_cost        = purchase_cost_net + additional_costs
sale_price_gross   = agreed sale price
profit             = sale_price_gross − landed_cost   -- margin is the profit
vat_on_sale        = presentational; see §4 and VAT-4
```

### 3.2 Standard scheme

```
purchase_cost_gross = purchase_price_entered          -- inclusive of VAT
purchase_cost_net   = purchase_cost_gross / (1 + rate/100)
additional_costs    = Σ other cost-ledger rows (net)
landed_cost         = purchase_cost_net + additional_costs
sale_price_gross    = agreed sale price               -- inclusive of VAT
sale_price_net      = sale_price_gross / (1 + rate/100)
vat_payable         = sale_price_gross − sale_price_net
profit              = sale_price_net − landed_cost
```

All money is `NUMERIC(12,2)` / `BigDecimal` scale 2, `HALF_UP`, serialised as a decimal string. No
floating point, ever.

## 4. Worked examples (from the client)

| Scheme | Bought | Sold | VAT | Profit |
|---|---|---|---|---|
| **Margin** | £10,000 (no VAT) | £12,000 | Treated per VAT-4 | **£2,000.00** |
| **Standard** | £10,000 + £2,000 VAT = £12,000 | £14,000 (inc. VAT) | £14,000 − £11,666.67 = **£2,333.33** | £11,666.67 − £10,000 = **£1,666.67** |

Standard arithmetic check: `14000 / 1.20 = 11666.666… → 11666.67`; `14000 − 11666.67 = 2333.33`;
`12000 / 1.20 = 10000.00`; profit `11666.67 − 10000.00 = 1666.67`. These figures are asserted by unit
tests (`TST-VAT-*`).

## 5. Rules

| ID | Rule |
|---|---|
| VAT-1 | A vehicle's scheme is `MARGIN`, `STANDARD` or `EXEMPT`, stored on the vehicle and on its purchase line; the purchase line is authoritative. |
| VAT-2 | Scheme is set at acquisition and may change only by an audited, permissioned action before a sale exists. |
| VAT-3 | The rate is a configurable setting with `pending_approval` until finance signs it off; no VAT rate literal appears in code. |
| VAT-4 | **Invoice presentation on margin sales is an open decision (`OD-VAT-1`).** Both presentational modes — VAT shown on top of the price, or accounted within the sale on the margin — are supported by configuration until the accountant confirms. The *profit* figures do not change between modes; only the VAT line and liability do. |
| VAT-5 | Every sale freezes `landed_cost_snapshot`, `sale_price_snapshot` and `vat_amount_snapshot` at creation; later cost changes never alter a completed sale. |
| VAT-6 | Dashboard, reports and exports read the same computed views; no screen recalculates VAT itself. |
| VAT-7 | A scheme-aware profit is permission-gated: the VAT breakdown and profit are hidden without the relevant capability. |

## 6. Effect on the data model

- `vehicles.stock_scheme` and `vehicle_purchase_lines.vat_scheme` (both constrained to the three values).
- `sales.vat_amount_snapshot`, `sales.sale_price_net_snapshot`, `sales.profit_snapshot`.
- A computed view `v_vehicle_margin` applies §3 so every consumer agrees.
- The existing `vat_flag` column is superseded in naming by `stock_scheme`; the migration renames
  forward-only (no in-place edit of an applied migration).

## 7. Open decisions

| ID | Decision | Owner | Interim position | Blocks |
|---|---|---|---|---|
| OD-VAT-1 | Margin-scheme invoice presentation (VAT on top vs accounted on margin) | Finance / accountant | Both modes available; default = VAT on top, flagged `pending_approval` | Deal milestone (MS-R3) |
| OD-VAT-2 | Confirm rate and reclaim treatment per scheme | Finance | 20.00%, flagged `pending_approval` | MS-R2 |

> **Do not** promote either interim value to a permanent rule without finance sign-off: provisional
> business values live in configurable settings and are flagged as awaiting the decision they depend on.
