# Module: Deal Settlement and Invoice Issue

> **Owner:** Product & Engineering
> **Canonical artefacts:** the payment methods, the deduction stack, the zero-balance invoice gate
> **Status:** Draft for client review — answers given 2026-12-05
> **Related:** [M-BOOKING](./M-BOOKING.md) · [M-CRM](./M-CRM.md) · [VAT_AND_MARGIN_MODEL](../VAT_AND_MARGIN_MODEL.md) · [WORKFLOWS](../WORKFLOWS.md) · [ADR-060](../../engineering/DECISIONS.md)

---

## 1. The rule the client stated

> *"Both cash and bank transfer will be used, also PX balance will be deducted, any discount will be deducted,
> the £99 for reservation if have will also be deducted from the final price. And until the due become 0 the
> invoice will not be created."*

This is unusual and deliberate: **the invoice is issued after the balance is settled, not before.** Most
dealerships invoice first and collect later. Cargem invoices when the money is in.

| ID | Rule |
|---|---|
| PAY-R-1 | A deal has a **balance due**, computed as the final price less every deduction and payment applied to it. |
| PAY-R-2 | **No invoice is created while the balance due is greater than zero.** This is a hard gate, not a warning. |
| PAY-R-3 | Single-car sale invoice, one deal, one balance. |
| PAY-R-4 | A zero balance is the only condition under which the invoice command succeeds. |
| PAY-R-5 | The gate is enforced server-side; the UI may show the state but cannot bypass it. |

## 2. The deduction stack

Order matters for display and for the VAT model, so it is fixed rather than left to each screen.

```
   Vehicle price (base retail price, read from inventory — never typed)
 + Additional charges the business applies (admin fee, warranty, add-ons)
 − Part-exchange balance
 − Discount (including any approved below-minimum reduction)
 − Reservation deposit already taken (£99)
 ─────────────────────────────────────────────
 = Balance due
 − Payments received (cash, bank transfer, finance settlement)
 ─────────────────────────────────────────────
 = Outstanding
```

| ID | Rule |
|---|---|
| PAY-R-6 | The vehicle price is read from inventory and is **not** an input (`FR-RSV-034`). |
| PAY-R-7 | **PX balance** is deducted at its agreed final value, taken from the accepted PX record — never re-keyed. |
| PAY-R-8 | **Discount** is deducted, and any discount below the minimum price requires the existing approval before it may be applied. |
| PAY-R-9 | The **£99 reservation deposit** is deducted once, and only if one was actually taken. It is not deducted twice if the deal also carries a booking record. |
| PAY-R-10 | Every deduction is a **line**, not an adjustment to a total. The customer must be able to see what was taken off. |
| PAY-R-11 | Adding the same deduction twice is refused — one accepted PX, one discount, one reservation deposit per deal. |

**Judgement — `PAY-R-10` is a trust rule.** A total that silently arrives net of a part-exchange cannot be
explained at the desk, and once a customer doubts the arithmetic every later number is suspect. The stack is
displayed, line by line, even where the arithmetic is simple.

## 3. Payment methods

| ID | Rule |
|---|---|
| PAY-R-12 | Two settled methods at launch: **cash** and **bank transfer**. Card and finance exist in the wider model and are added by configuration, not by rebuilding the screen. |
| PAY-R-13 | A deal may take **several payments** of different methods; each is its own transaction with its own reference. |
| PAY-R-14 | The sum of payments may exceed the balance, because an overpayment happens; the excess is recorded, not silently absorbed and not refused. |
| PAY-R-15 | A payment is a `payment_transactions` row with direction `IN`, append-only (`04-DATABASE-DESIGN` §2.3). |
| PAY-R-16 | Cash payments record the receiving user and the amount tendered; a change figure is derived, never entered. |
| PAY-R-17 | A bank-transfer payment cannot be marked settled without a reference from the bank statement. |

`PAY-R-14` matters: refusing an overpayment would push a cashier into recording a wrong figure to close a
deal, and a wrong figure is worse than an honest excess that the accounts team refunds.

## 4. The invoice gate in practice

| State | Balance | Invoice button | What the screen says |
|---|---|---|---|
| Deposits and PX applied, money outstanding | > 0 | **Disabled** | "£3,400 outstanding. The invoice is issued when the balance is zero." |
| Exactly settled | 0 | **Enabled** | "Balance settled. The invoice can be issued." |
| Overpaid | < 0 | **Enabled**, with a note | "Overpaid by £150 — record the excess or refund it." |
| Not yet a deal | n/a | **Disabled** | "No deal exists on this vehicle yet." |

| ID | Rule |
|---|---|
| PAY-R-18 | The invoice endpoint refuses with `422 BALANCE_OUTSTANDING` naming the amount, and the refusal is not a 500 and not a silent no-op. |
| PAY-R-19 | An overpayment does not block the invoice; it is surfaced so it is resolved deliberately. |
| PAY-R-20 | Once issued, the invoice is **immutable**; a correction is a credit note or a new invoice, never an edit. |
| PAY-R-21 | The invoice records the payment transactions that settled it, so the money behind the document is traceable. |

## 5. The question this raises, which must be answered

Issuing an invoice only after payment changes **when the tax point occurs**. The live system has a
*Date/Tax Point* field on the Admin tab, so the concept already exists in the business — but the rule above
determines that the tax point is effectively the date of final payment, not the date of sale.

| ID | Issue |
|---|---|
| PAY-R-22 | The invoice carries a **tax point date**, recorded and visible, because it is now driven by settlement rather than by the sale. |
| PAY-R-23 | The platform does **not** decide the tax treatment; it records the date and the VAT model computes from it. `OD-PAY-1` asks the accountant to confirm. |

**`OD-PAY-1` is not a technicality.** If the sale is agreed in one VAT period and paid in the next, the tax
point moved. The system must record both dates so the accountant can reconcile — which is why `PAY-R-22`
stores the tax point explicitly rather than deriving it from either date.

## 6. Interaction with the rest of the flow

| Situation | Behaviour |
|---|---|
| PX not yet physically inspected | The PX value is provisional; the deal shows it as provisional and the balance is provisional (`M-BOOKING`) |
| Reservation deposit taken | Deducted automatically; if the reservation is later refunded, the deal no longer has it to deduct |
| Discount applied above the threshold | Held until approved; the balance shows the *proposed* figure and the invoice stays blocked until approval |
| Finance instead of cash | Out of scope of this module — a finance settlement arrives as a payment when the lender pays |

## 8. The three-stage reservation, deposit and sale lifecycle (2026-12-06)

> *"The client has confirmed three important commercial stages."*

This is a **commercial progression**, distinct from the payment mechanics in §1–§5. The vehicle status
changes as the customer commits more money.

| Stage | Customer pays | Cumulative | Vehicle status | Refundability |
|---|---|---|---|---|
| **1 — Reserved** | £99 | £99 | `RESERVED` | Per the agreed booking terms (`BD-004`) |
| **2 — Deposit** | a further **£401** | **£500** | `DEPOSIT` | **The £401 is non-refundable**; the £99 keeps its own terms |
| **3 — Sold** | the full vehicle price | — | `SOLD` | — |

| ID | Rule |
|---|---|
| PAY-R-24 | The £99 and the £401 are **separate payment transactions**, each with its own method and provider reference. They are never merged into one row. |
| PAY-R-25 | The customer-facing display may show the **combined £500**, derived from the transactions, never stored as a single amount. |
| PAY-R-26 | The **£401 is non-refundable**; the £99 follows the reservation's own refund terms. The two refundabilities are tracked **per transaction**, not per reservation. |
| PAY-R-27 | Reaching the deposit stage **generates and emails an order form** (`DOC-R-*`), and the vehicle moves to `DEPOSIT` per `BD-011`. |
| PAY-R-28 | Full vehicle payment moves the vehicle to `SOLD` and links the sale to the reservation and deposit history. |
| PAY-R-29 | A `SOLD` vehicle is excluded from further reservation and normal sales selection. |
| PAY-R-30 | Reservation and deposit history is retained through sale, and through cancellation. |
| PAY-R-31 | A second £401 on the same reservation is refused — duplicate payment protection (`PAY-R-13` and the idempotency key). |
| PAY-R-32 | A refund of the £401 is **refused** unless an authorised override with a recorded reason exists; the default is that it is not refundable. |

**Judgement — `PAY-R-26` is the rule that stops the money going wrong.** A single "deposit refundable?" flag
on the reservation would be wrong the moment the customer reaches stage 2, because the two payments have
different terms. Refundability belongs to the **transaction**, which is why the ledger is per-row rather than
a running balance.

**Why the status exists at all.** `RESERVED` means "held, customer thinking". `DEPOSIT` means "committed,
money down, order form signed". A sales manager scanning the yard needs to tell those apart, and so does the
availability calculation — a deposit car is far less likely to come back.

## 9. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-PAY-6 | Are the £99 and £401 amounts configuration, or literals? | They are stated as fixed today; a price change would otherwise need a release |
| OD-PAY-7 | Does the £500 deposit form part of the vehicle price at sale, or is it additional? | It changes the balance-due stack (`PAY-R-1`) |

| ID | Question | Why it matters |
|---|---|---|
| OD-PAY-1 | **Answered 2026-12-11:** the tax point is the **date of final payment**, confirmed by the client. The accountant's concurrence is still recorded as the dependency, but the business answer is no longer open. | VAT period attribution |
| OD-PAY-2 | What is the treatment of an overpayment — refund, credit against another vehicle, or hold? | `PAY-R-19` |
| OD-PAY-3 | May a deal be part-paid and the invoice withheld indefinitely, or does it expire? | How long a car sits in "sold, not invoiced" |
| OD-PAY-4 | Must cash payments above a threshold require a second signatory? | Cash handling control |
| OD-PAY-5 | Is the admin fee a `PAY-R-6` charge (added) or part of the vehicle price? | Where it appears in the stack |

**Note (2026-12-05).** `OD-PAY-*` belongs to this module. The payroll-compliance question that previously
held `OD-PAY-1` has moved to `OD-HR-1` (`DECISIONS.md` §5), because an id is never reused for a second
question. Nothing else about this family changed.
