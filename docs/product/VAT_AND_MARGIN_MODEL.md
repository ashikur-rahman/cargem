# VAT and Margin Model — Margin vs Standard Stock

> **Owner:** Product & Finance
> **Canonical artefacts:** `VAT-*` rules, stock schemes, per-scheme profit formulas, worked examples
> **Status:** Model and arithmetic **confirmed by the client 2026-12-07**; invoice presentation pending
> accountant confirmation
> **Last updated:** 2026-12-07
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
| **Margin** | Dealer acquires the vehicle **without reclaimable VAT** (typically a private or non-VAT-registered seller). | VAT is accounted on the **selling margin**, not the full sale price. | Margin, less the VAT charged on that margin. |
| **Standard** | Dealer acquires the vehicle **with VAT** (typically trade or auction, VAT invoice issued). | VAT is charged on the full sale price; input VAT is reclaimable. | Net-of-VAT sale price minus net-of-VAT purchase cost. |

A third value, `EXEMPT`, exists for completeness (e.g. certain commercial vehicles) and follows the
standard net-of-VAT computation without a VAT line.

## 3. The eight financial values

Every vehicle's profitability is expressed as these **separate** values. They are never merged, and
`vat_payable` and `net_profit` are never interchangeable.

| Value | Margin scheme | Standard scheme |
|---|---|---|
| Purchase price | price paid, **no VAT** | price **excluding** VAT |
| Input VAT | **£0.00 — never reclaimable** | purchase price × rate |
| Total purchase cost | purchase price | purchase price + input VAT |
| Selling price | agreed price (VAT-inclusive) | agreed price **including** VAT |
| Selling price excluding VAT | *derived for reporting only* | selling price ÷ (1 + rate) |
| Output VAT | **not applicable** | selling price × rate ÷ (1 + rate) |
| **VAT payable to HMRC** | gross margin × 1/6 | output VAT − reclaimable input VAT |
| Gross margin | selling price − purchase price | as above, before VAT |
| **Net profit** | gross margin − VAT payable | selling price − total purchase − VAT payable |

## 4. Formulas (canonical, corrected 2026-12-07)

`rate` is the VAT rate as a percentage (default `20.00`), read from `system_settings`, never hard-coded.

### 4.1 Margin scheme

```
purchase_price        = amount paid            -- carries NO reclaimable VAT
input_vat             = 0.00
additional_costs      = Σ other cost-ledger rows
landed_cost           = purchase_price + additional_costs
sale_price            = agreed sale price      -- VAT-inclusive
gross_margin          = sale_price − landed_cost
vat_payable           = gross_margin / 6       -- one sixth of the margin
net_profit            = gross_margin − vat_payable
```

**`vat_payable = gross_margin / 6` is identical to `gross_margin × 20/120`,** because one sixth of a
gross figure equals 20% of the VAT-inclusive amount. Both expressions appear in the client's material and
they are the same number; the implementation uses one and tests assert the other agrees.

### 4.2 Standard scheme

```
purchase_price_ex_vat = amount paid / (1 + rate/100)   -- VAT-inclusive purchase
input_vat             = purchase_price_ex_vat × rate/100
                      -- equivalently purchase_total − purchase_price_ex_vat
total_purchase_cost   = purchase_price_ex_vat + input_vat
additional_costs      = Σ other cost-ledger rows (net)
landed_cost           = purchase_price_ex_vat + additional_costs
sale_price_inc_vat    = agreed sale price              -- VAT-inclusive
sale_price_ex_vat     = sale_price_inc_vat / (1 + rate/100)
output_vat            = sale_price_inc_vat × rate/(100+rate)
vat_payable           = output_vat − input_vat          -- the HMRC liability
net_profit            = sale_price_inc_vat − total_purchase_cost − vat_payable
```

**Cross-check that proves the formula:** `net_profit` is also
`sale_price_ex_vat − purchase_price_ex_vat − additional_costs`, i.e. trade profit before VAT. Both paths
give £1,666.67 in the worked example, and a test asserts they agree.

All money is `NUMERIC(12,2)` / `BigDecimal` scale 2, `HALF_UP`, serialised as a decimal string. No
floating point, ever. **Rounding:** each value is computed then rounded to 2dp independently; VAT payable
is **not** derived by subtracting two already-rounded figures where that would introduce a penny error.

## 5. Worked examples — client-confirmed 2026-12-07

### 5.1 Margin VAT Scheme

| Description | Amount |
|---|---:|
| Vehicle purchase price | £10,000.00 |
| Input VAT on purchase | £0.00 |
| Selling price | £12,000.00 |
| Gross margin | £2,000.00 |
| VAT payable (one-sixth of margin) | **£333.33** |
| **Net profit after VAT** | **£1,666.67** |

```
Gross margin = 12,000.00 − 10,000.00 = 2,000.00
VAT payable  = 2,000.00 ÷ 6          = 333.33
Net profit   = 2,000.00 − 333.33     = 1,666.67
```

### 5.2 Standard VAT Scheme

| Description | Amount |
|---|---:|
| Purchase price excluding VAT | £10,000.00 |
| Input VAT | £2,000.00 |
| Total purchase cost | £12,000.00 |
| Selling price including VAT | £14,000.00 |
| Selling price excluding VAT | £11,666.67 |
| Output VAT | £2,333.33 |
| Input VAT reclaimable | £2,000.00 |
| **VAT payable to HMRC** | **£333.33** |
| **Net profit after VAT** | **£1,666.67** |

```
Selling price ex VAT = 14,000.00 ÷ 1.20        = 11,666.67
Output VAT           = 14,000.00 × 20/120       = 2,333.33
VAT payable          = 2,333.33 − 2,000.00      =   333.33
Net profit           = 14,000.00 − 12,000.00 − 333.33 = 1,666.67
```

### 5.3 The two schemes reconcile, and that is the point

Both examples produce **£333.33 VAT payable** and **£1,666.67 net profit** on the same underlying trade
profit of £2,000. That is not a coincidence: it is what the schemes are for. A dealer buying without
reclaimable VAT and selling VAT-inclusive pays the same tax on the same economic margin as a dealer buying
with VAT and selling VAT-inclusive, when the numbers are constructed this way.

**It follows that a test asserting one scheme and not the other proves nothing.** `TST-VAT-001` and
`TST-VAT-002` therefore assert **both**, and `TST-VAT-003` asserts the cross-check
(`sale_ex_vat − purchase_ex_vat = net_profit`).

## 6. Rules

| ID | Rule |
|---|---|
| VAT-1 | A vehicle's scheme is `MARGIN`, `STANDARD` or `EXEMPT`, stored on the vehicle and on its purchase line; the purchase line is authoritative. |
| VAT-2 | Scheme is set at acquisition and may change only by an audited, permissioned action before a sale exists. |
| VAT-3 | The rate is a configurable setting with `pending_approval` until finance signs it off; no VAT rate literal appears in code. |
| VAT-4 | **Invoice presentation on margin sales is an open decision (`OD-VAT-1`).** The *profit and liability* figures do not change between presentation modes; only the VAT line shown on the customer document does. |
| VAT-5 | Every sale freezes `landed_cost_snapshot`, `sale_price_snapshot`, `vat_payable_snapshot`, `net_profit_snapshot` and the `vat_rate_snapshot` at creation; later cost or rate changes never alter a completed sale. |
| VAT-6 | Dashboard, reports and exports read the same computed views; no screen recalculates VAT itself. |
| VAT-7 | A scheme-aware profit is permission-gated: the VAT breakdown and profit are hidden without the relevant capability. |
| **VAT-8** | **`gross_margin`, `vat_payable` and `net_profit` are three distinct stored values. Profit is never reported as gross margin.** The margin scheme's VAT is **not** deducted from the reported gross margin — it is deducted to produce net profit. |
| **VAT-9** | **Margin-scheme VAT is one sixth of the qualifying margin, never of the selling price.** Applying the rate to the full sale price on margin stock is a defect, not a configuration. |
| **VAT-10** | Under the standard scheme, **`vat_payable` is output VAT less reclaimable input VAT**. The output VAT figure on its own is **not** the HMRC liability and must not be labelled as such. |
| **VAT-11** | **Purchase VAT is not universally reclaimable.** Under the margin scheme input VAT is zero by definition; fee VAT may be non-reclaimable (`§7`); and a scheme's reclaimability is a property of the scheme, never a default. |
| **VAT-12** | Every vehicle shows **VAT payable to HMRC separately from profit** on the vehicle detail and in every profitability report; they are separate columns, never combined and never interchanged. |
| **VAT-13** | The formula applied is selected by the **vehicle's own scheme**, never one formula for all stock. |
| **VAT-14** | A historical transaction keeps the **rate and the scheme** it was computed with; a later settings change never restates a completed sale. |

## 7. Observed legacy arithmetic (Admin tab, 2026-12-02)

The live system's Admin tab shows, for one BMW bought from Motorway:

| Field | Value |
|---|---|
| Price Std | £14,000.00 |
| Buyers Fee | £728.79 (VAT £145.76) |
| Net Purchase | £14,000.00 |
| Total VAT | £145.76 |
| Grand Total | £14,874.55 |
| Sold Price | £15,337.00 |
| **Gross Profit** | **£462.45** |
| **Net Profit** | **£385.38** |
| **VAT Due Std** | **£77.08** |

**Derived relationship:** `462.45 − 77.08 = 385.37`, and `77.08 ≈ 462.45 × 0.20 / 1.20`.

**This confirms `VAT-8` against real data.** The live system already reports gross profit and net profit as
separate values on a margin sale, and the difference is the VAT on the margin. That is exactly the
structure the client's worked example describes.

**Second finding:** the **buyer's fee carries VAT that is not reclaimed** — £728.79 fee with £145.76 VAT
becomes part of `Grand Total £14,874.55` while `Net Purchase` stays £14,000. So "purchase cost" for profit
purposes must distinguish the *vehicle* price from *fees*, and a fee's VAT treatment decides whether it is
recoverable. This is a **third** VAT dimension alongside the two schemes (`VAT-11`).

**Third finding:** stock funding cost (Lombard, £507.90 over 119 days) and preparation parts
(£35.17 net) both sit inside the deal's cost stack. They are ledger rows, not vehicle fields.

## 8. Effect on the data model

- `vehicles.stock_scheme` and `vehicle_purchase_lines.vat_scheme` (both constrained to the three values).
- `sales` snapshots: `vat_rate_snapshot`, `landed_cost_snapshot`, `sale_price_snapshot`,
  **`vat_payable_snapshot`**, **`net_profit_snapshot`**, `sale_price_net_snapshot`.
- A computed view `v_vehicle_margin` applies §4 so every consumer agrees, and exposes
  `gross_margin`, `vat_payable` and `net_profit` as **separate columns** (`VAT-12`).
- The existing `vat_flag` column is superseded in naming by `stock_scheme`; the migration renames
  forward-only (no in-place edit of an applied migration).

## 9. Open decisions

| ID | Decision | Owner | Interim position | Blocks |
|---|---|---|---|---|
| OD-VAT-1 | Margin-scheme invoice presentation (VAT on top vs accounted on margin) | Finance / accountant | Both modes available; default = accounted on margin, flagged `pending_approval` | Deal milestone (MS-R3) |
| OD-VAT-2 | Confirm rate and reclaim treatment per scheme | Finance | 20.00%, flagged `pending_approval` | MS-R2 |
| **OD-VAT-3** | **Are the additional costs (fees, transport, prep) net or gross for the scheme in question**, and is their VAT reclaimable? | Accountant | Treated as net of reclaimable VAT; the buyer's-fee finding in §7 suggests not all are | Profit accuracy |
| **OD-VAT-4** | Does a **part-exchange** taken in affect the margin calculation, and how? | Accountant | Out of scope of the worked examples | Deal milestone |

> **Do not** promote an interim value to a permanent rule without finance sign-off: provisional business
> values live in configurable settings and are flagged as awaiting the decision they depend on.

> **The two worked examples are client-confirmed illustrations, not a complete accounting policy.** They
> establish the arithmetic for a single vehicle bought and sold; they do not establish how additional costs,
> part-exchange, finance commission or inter-company transfers affect the margin. Those are `OD-VAT-3` and
> `OD-VAT-4`, and must not be generalised from the examples.
