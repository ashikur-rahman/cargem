# Module: Company Settings — VAT and Dealer Margin

> **Owner:** Product & Engineering
> **Canonical artefacts:** the setting catalogue, change history, the margin formula decision
> **Status:** Draft for client review — decided 2026-12-06, with one blocking question
> **Related:** [VAT_AND_MARGIN_MODEL](../VAT_AND_MARGIN_MODEL.md) · [M-METRICS](./M-METRICS.md) · [ADR-067](../../engineering/DECISIONS.md)

---

## 1. What the client decided

> *"Use global company settings for VAT and dealer margin. Do not introduce separate settings for individual
> dealership sites or companies at this stage."*

**The VAT half is already built.** `VAT_AND_MARGIN_MODEL` §2.1 states the rate is read from `system_settings`
with a default of `20.00`, and `VAT-3` already forbids a rate literal in code. `ADR-030` established the
scheme model. So for VAT this decision **confirms what exists** and needs no new mechanism.

**The dealer-margin half is new as a *global* setting**, and its **formula is not specified**.

| ID | Rule |
|---|---|
| SET-R-1 | There is **one** VAT rate and **one** dealer margin rate per tenant. They are not configured per site and not per legal entity. |
| SET-R-2 | Both are read through the **central settings service**; no module holds its own copy and no rate literal appears in code. |
| SET-R-3 | Changing a rate takes effect for **future** calculations only. A completed transaction keeps the rate it was computed with. |
| SET-R-4 | Every rate change is audited with actor, old value, new value, timestamp and reason. |
| SET-R-5 | Only a holder of the settings capability may change a rate. |
| SET-R-6 | Both rates are stored as a percentage with two decimals, never a fraction, matching the existing VAT model. |

**`SET-R-3` is the rule that protects the accounts.** A VAT rate change is not a restatement of history. If
last month's sales recalculated at today's rate, every completed invoice and every gross-profit figure would
move — and the tax already accounted for would be wrong. The **snapshot on the transaction** is what
preserves this, and it already exists for sale prices (`sale_price_snapshot`) and must also hold for the rate.

## 2. Where the values are used

| Calculation | VAT rate | Margin rate | Snapshot required |
|---|---|---|---|
| Margin-scheme VAT on margin | Yes | — | Yes, on the sale |
| Standard-scheme VAT split | Yes | — | Yes, on the sale |
| Purchase cost net / gross conversion | Yes | — | Yes, on the cost line |
| Gross-profit metric | Yes | — | Via the VAT model (`MET-R-4`) |
| **Dealer margin figure** | — | **Formula unknown — see §3** | Yes, wherever computed |

| ID | Rule |
|---|---|
| SET-R-7 | Every calculation that consumes a global rate writes the **rate used** onto the record it produces, alongside the result. |
| SET-R-8 | No screen recomputes a completed transaction from current settings; it displays the stored result and the stored rate. |

## 3. The margin formula — deliberately not implemented

The client confirmed a **global rate of 20%** as an example, and explicitly did not confirm the **base**.

The instruction is unambiguous, and correct in substance:

> *"Do not assume whether the 20% is calculated on vehicle purchase cost, vehicle retail price, profit before
> VAT, profit after VAT, or another configured commercial base … create a business clarification request before
> changing financial calculations."*

| Candidate base | What 20% would mean | Consequence if wrong |
|---|---|---|
| Purchase cost | £20 on every £100 of cost | Overstates margin on cheap cars, understates on expensive ones |
| Retail price | £20 on every £100 of price | Ignores what the car cost entirely |
| Profit before VAT | 20% of the pre-VAT profit | A different number from 20% of the profit actually banked |
| Profit after VAT | 20% of net profit | The most defensible reading, but only a guess |
| Another fixed base | Unknown | — |

**`SET-R-9`: the dealer-margin setting is stored and displayed, but is not consumed by any calculation until
`BD-012` is answered.** A configured rate that silently drives the wrong formula is worse than no rate at all,
because it produces plausible numbers with the wrong base — exactly the failure that survives review.

**Why this is a real risk rather than caution for its own sake.** The four candidate bases differ by **order of
magnitude** on the same car: 20% of a £12,000 cost is £2,400, while 20% of a £600 net profit is £120. Both
would display as "20% margin". Whichever is chosen, the other will look like a bug to whoever expected it.

## 4. Relationship to the VAT model

| Existing | Status |
|---|---|
| VAT rate from `system_settings`, default 20.00 | **EXISTING** — this decision confirms it |
| `VAT-3`: no rate literal in code | **EXISTING** |
| `ADR-030`: VAT by stock scheme | **EXISTING**, unchanged |
| Margin scheme is VAT-inclusive, tax on the margin | **EXISTING**, unchanged |
| Buyer's-fee VAT not reclaimed | **EXISTING**, unchanged |

**This module adds one setting and one rule, not a new VAT model.** The VAT arithmetic in
`VAT_AND_MARGIN_MODEL` is approved and verified against a real record; nothing here reopens it.

## 5. Settings registry (proposed)

| Code | Label | Type | Default | Consumed by |
|---|---|---|---|---|
| `vat.rate` | VAT rate | percent(2) | `20.00` | VAT model, invoices, cost conversion |
| `dealer.margin.rate` | Dealer margin rate | percent(2) | `20.00` | **Nothing until `BD-012`** |
| `dealer.margin.base` | Dealer margin base | enum | *unset* | **Nothing until `BD-012`** |

| ID | Rule |
|---|---|
| SET-R-10 | A setting whose value is required by a calculation but is unset **fails loudly**, rather than defaulting silently. |
| SET-R-11 | Settings are seeded per tenant on provisioning, so a new dealership starts with explicit values rather than absent ones. |

## 6. Open questions

| ID | Question | Status |
|---|---|---|
| `BD-012` | **What base and formula does the dealer margin use?** | **Blocking** — the rate is stored but unused |
| `OD-SET-1` | Should changing the VAT rate require a second approval, given its tax implications? | Financial control |
| `OD-SET-2` | Does the margin rate differ by stock scheme — margin versus standard? | Whether one global rate is sufficient |
| `OD-SET-3` | Is the 20% margin rate the same figure the business calls "target margin" on a vehicle? | That is a per-vehicle setting, not a global one |
