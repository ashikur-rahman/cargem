# Session 2026-12-05 (fourth) — settlement, invoice gate, and four answers

> **Goal:** record five client answers, one of which changes the invoicing model.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. The answers

| Question | Answer | Recorded in |
|---|---|---|
| `OD-JOB-2` viewing trigger | Any viewing recorded for a car not at Rainham creates a job immediately; **Rainham is the only viewing location** | `M-JOBS` `JOB-R-5/5a`, `FR-JOB-010` |
| Parts gate ownership | A **manager or supervisor initiates** the parts purchase — a named, permissioned act | `M-NEW_IN` `NEWIN-R-69a/69b`, `FR-NEWIN-090` |
| `OD-MOB-1` devices | **Company phones on a business line** | `M-MOBILE` `MOB-R-4a/4b` |
| `OD-BOOK-1` the £99 | A **deductible deposit** — deducted from the final price | `M-BOOKING` `BOOK-R-5`, `OD-BOOK-1` closed |
| Payment and invoicing | Cash **and** bank transfer; PX, discount and the £99 all deducted; **no invoice until the balance is zero** | `M-PAYMENT`, `ADR-060` |

## 2. The rule that changes the model

> *"Until the due become 0 the invoice will not be created."*

This is the reverse of the usual order. Most dealerships invoice on agreement and collect afterwards; Cargem
collects first and invoices when settled. That is a deliberate business choice, and the documentation follows
it rather than arguing with it.

The deduction stack, fixed in `M-PAYMENT` §2:

```
   Vehicle price (read from inventory — never typed)
 + Additional charges
 − Part-exchange balance
 − Discount (below-minimum requires approval)
 − Reservation deposit (£99, only if taken)
 ───────────────────────────────────
 = Balance due
 − Payments (cash, bank transfer)
 ───────────────────────────────────
 = Outstanding → invoice permitted only at zero
```

**Why every deduction is a line, not a net total (`PAY-R-10`).** A total that silently arrives net of a
part-exchange cannot be explained at the desk. Once a customer doubts the arithmetic, every later number is
suspect.

## 3. The consequence that needs the accountant

Issuing only after payment moves the **tax point** to the date of final payment rather than the date of sale.
The live system already has a *Date/Tax Point* field, so the concept exists in the business — but if a sale is
agreed in one VAT period and paid in the next, the tax point moved.

So `PAY-R-22` stores the **tax point date explicitly** and `PAY-R-23` keeps the platform out of deciding the
treatment. `OD-PAY-1` asks the accountant to confirm. This is the one open question in this session that is
not a preference — it is a compliance question.

## 4. The operational consequence

A car can now sit **sold but not invoiced** while a balance is outstanding. `FR-PAY-013` therefore requires a
worklist, because otherwise cars accumulate in that state and nobody notices until month-end. `OD-PAY-3` asks
whether such a deal should expire.

## 5. Smaller judgements

- **Overpayment is recorded, not refused** (`PAY-R-14`). Refusing it would push a cashier to enter a wrong
  figure to close a deal; a wrong figure is worse than an honest excess the accounts team refunds.
- **A bank transfer needs a statement reference** before it can be marked settled (`PAY-R-17`). Otherwise
  "paid" means "someone said they paid".
- **The viewing site is configuration** (`JOB-R-5a`), not a hard-coded Rainham — the business rule names
  Rainham today, but `ADR-046` forbids hard-coding a site name.

## 6. Files created

- `docs/product/modules/M-PAYMENT.md` — 23 rules, the deduction stack, the zero-balance gate, the tax-point
  consequence, 5 open questions

## 7. Files amended

- `DECISIONS.md` — `ADR-060` (invoice only at zero balance)
- `M-BOOKING.md` — `BOOK-R-5` now says *deducted*; `OD-BOOK-1` closed
- `M-CRM.md` — `CRM-R-25` PX deducted; `CRM-R-26a/26b` discount and payment methods
- `M-NEW_IN.md` — `NEWIN-R-69a/69b` parts initiated by a manager or supervisor
- `M-JOBS.md` — `JOB-R-5`/`5a` simplified: viewing site is Rainham, as configuration
- `M-MOBILE.md` — `MOB-R-4a/4b` company phones; `OD-MOB-1` closed
- `PRODUCT_REQUIREMENTS.md` — `FR-PAY-001…013`, `FR-JOB-010`, `FR-NEWIN-090`
- `USER_STORIES.md` — `EP-PAY`, `US-PAY-001…005`, `US-JOB-007`, `US-NEWIN-010`, 18 acceptance criteria
- `TESTING_STRATEGY.md` — `TST-PAY-001…005`, `TST-JOB-007`, `TST-NEWIN-010`
- `TRACEABILITY_MATRIX.md` — 16 rows
- `END_TO_END_FLOW.md` v1.9 — stages 24b (settle) and 24c (invoice at zero)
- `PARITY_MATRIX.md` — `PAR-217…221`; **140 rows, measured**
- `docs/README.md`

## 8. Verified

`doc-lint` passes: 252 FRs, 136 stories, 428 acceptance criteria, 221 tests.
Parity re-counted by script: **140 unique rows** (138 NEW, 1 GREEN, 1 DEFERRED).

## 9. Next step

Three open decisions now shape the settlement module:

- `OD-PAY-1` — **is the tax point the date of final payment?** Needs the accountant, not the delivery team.
- `OD-PAY-3` — may a part-paid deal be withheld from invoicing indefinitely, or does it expire?
- `OD-PAY-4` — must a large cash payment require a second signatory?

And from the reservation package, `BD-004` (refund eligibility) remains the highest-value unanswered question.
