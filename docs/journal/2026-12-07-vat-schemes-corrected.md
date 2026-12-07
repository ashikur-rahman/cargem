# Session 2026-12-07 (third) — VAT schemes corrected against the client's worked examples

> **Goal:** align the VAT and profitability documentation with the client's confirmed examples.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. Three real defects found, not just a missing example

The brief presented this as adding two worked examples. Reading the authoritative document first found
**three calculation and naming defects that would have produced wrong money**:

### Defect 1 — margin-scheme "profit" was gross margin

The old formula read:

```
profit = sale_price_gross − landed_cost
```

`12,000 − 10,000 = 2,000`. That is the **gross margin**. The client's confirmed net profit is **£1,666.67**,
because the £333.33 VAT on the margin must be deducted.

**Every margin sale overstated profit by its VAT** — £333.33 on the example, and proportionally on all ~286,000
legacy vehicles. The live system already reports these as two separate figures (`Gross Profit £462.45`,
`Net Profit £385.38`), so the documentation disagreed with the software it describes.

### Defect 2 — standard-scheme `vat_payable` was output VAT

The old formula read:

```
vat_payable = sale_price_gross − sale_price_net
```

`14,000 − 11,666.67 = 2,333.33`. That is **output VAT**, not the HMRC liability. The liability is output VAT
less reclaimable input VAT: `2,333.33 − 2,000.00 = £333.33`. A field named `vat_payable` holding output VAT
would have been copied into a VAT return.

### Defect 3 — the glossary contradicted the model

`PRODUCT_REQUIREMENTS` defined **Margin** as *"Never VAT-adjusted in MVP"* — directly contradicting `VAT-8`.
Any implementer reading the glossary first would have built the wrong calculation.

## 2. What the corrected document now says

The VAT model is restated around **eight separate financial values**, so they cannot be conflated:
purchase price, input VAT, total purchase cost, selling price, selling price excluding VAT, output VAT,
**VAT payable to HMRC**, gross margin and net profit.

| Scheme | VAT payable | Net profit |
|---|---|---|
| Margin | `gross_margin ÷ 6` | `gross_margin − vat_payable` |
| Standard | `output_vat − input_vat` | `sale_price − total_purchase_cost − vat_payable` |

**`VAT-8…14` are new and each closes a specific failure:**

| Rule | Closes |
|---|---|
| `VAT-8` | Reporting gross margin as profit |
| `VAT-9` | Applying 20% to the full sale price on margin stock |
| `VAT-10` | Labelling output VAT as the HMRC liability |
| `VAT-11` | Assuming purchase VAT is always reclaimable |
| `VAT-12` | Merging VAT payable and profit into one column |
| `VAT-13` | Applying one formula to all stock |
| `VAT-14` | Restating a completed sale when the rate changes |

## 3. The reconciliation is the interesting part

Both examples produce **£333.33 VAT payable** and **£1,666.67 net profit**, on the same £2,000 trade margin.
That is not coincidence — it is what the two schemes are designed to do, and it gives a **third independent
check**: standard-scheme net profit also equals `sale_ex_vat − purchase_ex_vat` (£11,666.67 − £10,000).

So a test asserting one scheme proves nothing about the other. `TST-VAT-003` asserts the cross-check, and the
verify script asserts all three paths agree.

## 4. A test family that never existed

`VAT_AND_MARGIN_MODEL` claimed its figures were *"asserted by unit tests (`TST-VAT-*`)"* — **but no `TST-VAT-*`
test had ever been written.** The claim was false for five weeks.

`TST-VAT-001…009` now exist and are traced. `TST-VAT-004` is the one that matters most: it asserts that
applying 20% to the £12,000 sale price (giving £2,400) is **refused**, which is the error a well-meaning
implementer is most likely to make.

## 5. Verification

`scripts/verify-vat-examples.mjs` **parses the figures out of the document's own tables** and recomputes every
relationship, so it fails if the prose and the arithmetic ever diverge:

```
14 passed, 0 failed
```

Including `VAT payable = gross × 20/120` **and** `= gross ÷ 6` giving the identical £333.33, which is why both
expressions in the client's material are correct.

## 6. Files updated

- `docs/product/VAT_AND_MARGIN_MODEL.md` — rewritten: eight values, corrected formulas for both schemes, both
  worked examples, the reconciliation, `VAT-8…14`, two new open questions
- `docs/product/PRODUCT_REQUIREMENTS.md` — §7.2 profit chain and snapshots; glossary corrections
- `docs/architecture/ERD.md` — `sales` gains `vat_rate_snapshot`, `sale_price_net_snapshot`,
  `vat_payable_snapshot`, `gross_margin_snapshot`, `net_profit_snapshot`; `vat_scheme` no longer "metadata only"
- `docs/product/USER_STORIES.md` — `US-VAT-001…004` with acceptance criteria
- `docs/engineering/TESTING_STRATEGY.md` — `TST-VAT-001…009`
- `docs/TRACEABILITY_MATRIX.md` — 11 rows
- `scripts/verify-vat-examples.mjs` — **new**, and added to `AGENTS.md` §3
- `AGENTS.md` — sanctioned command added

## 7. Requiring accountant confirmation — new, not closed

| ID | Question |
|---|---|
| `OD-VAT-3` | Are additional costs (fees, transport, prep) net or gross, and is their VAT reclaimable? The buyer's-fee finding suggests not all are |
| `OD-VAT-4` | Does a part-exchange affect the margin calculation, and how? |

`OD-VAT-1` and `OD-VAT-2` remain open and unchanged. **No accounting blocker was closed**, as instructed.

**The examples are illustrations, not a complete policy.** They establish one vehicle bought and sold. They do
**not** establish how fees, part-exchange, finance commission or inter-company transfers affect the margin, and
the document now says so explicitly rather than letting an implementer generalise.

## 8. Not changed

No other module, requirement family, ADR or implementation. The margin *rate* formula (`BD-012`) is untouched
and still blocked — this work establishes **how VAT is computed from a given margin**, not how the dealer
margin itself is defined.
