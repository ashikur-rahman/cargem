# Document 9 — Business Decisions Register

> Questions the instruction explicitly says must not be assumed. Each has options, a recommendation and an
> approval status. **Status values:** `OPEN` · `RECOMMENDED` · `APPROVED` · `CLOSED`.
> Nothing here is decided by the delivery team.

---

## BD-001 — Are multiple reservations per vehicle permitted in all cases?

**Business question.** Any number of customers may hold a deposit on one car. Should that be unconditional,
or restricted?

| Option | Consequence |
|---|---|
| A. Unconditional secondaries | Any rep can stack reservations; the primary holder still has first claim |
| B. Secondary requires a manager | Fewer accidental stacks; a step on a busy forecourt |
| C. Only with different salespeople | Reduces one rep stacking their own; arbitrary in practice |

**Recommended:** **B**, with `reservation.secondary.create` granted to managers and to reps only where the
business chooses. The vehicle is a single physical asset; allowing unlimited deposits without a second pair
of eyes invites a refund conversation the dealership did not plan for.

**Operational impact:** a rep must involve a manager to stack; the primary guarantee is unchanged.
**Approval:** **`APPROVED` 2026-12-06** — multiple reservations per vehicle are confirmed, with a **manager-controlled queue** (`CRM-R-80`, `FR-CRM-047`). Recorded in `ADR-064`.

---

## BD-002 — Does transferring a reservation require manager approval?

**Options.**

| Option | Consequence |
|---|---|
| A. Yes, always | Ownership changes are deliberate and evidenced |
| B. Only above a deposit value | Proportional but arbitrary |
| C. No | Fast, but a rep can move a deposit to another customer |

**Recommended:** **A**. A transfer changes who owns a deposit-bearing reservation. It is rare, and the
approver is the record the dealership will need if the original customer disputes it.

**Operational impact:** one approval step on a rare action.
**Approval:** `OPEN` — blocks `FR-RSV-052`.

---

## BD-003 — Who legally owns the deposit when another person buys the car?

**Options.**

| Option | Consequence |
|---|---|
| A. The **payer** owns it; refund goes to the payer | Matches the money that actually moved |
| B. The **reserving customer** owns it | Refund can go to someone who paid nothing |
| C. The **purchaser** owns it | Refund reduces the new owner's price, which may be what the family intended |

**Recommended:** **A**, with an explicit payer-change operation available (`BRL-010`, `FR-RSV-055`). The
system cannot adjudicate a family arrangement; it can record who paid and refund to them by default, and
make any variation an attributed decision.

**Operational impact:** refunds default to the payer; sales must state a reason to do otherwise.
**Approval:** `OPEN` — blocks `FR-RSV-055`, `TC-045`.

---

## BD-004 — Which cancellation conditions make a deposit refundable?

**Options.**

| Option | Consequence |
|---|---|
| A. Fully refundable until the reservation expires | Simplest, most generous |
| B. Refundable except when the customer withdraws after a stated period | Needs a period |
| C. Non-refundable once the vehicle is prepared for that customer | Needs a preparation marker |
| D. Case by case, manager decides | Honest, but the system must then record the decision, not infer it |

**Recommended:** **D**, recorded per refund as `ELIGIBLE` / `NOT_ELIGIBLE` with a reason, and a policy
default of **A** for the common case. Automated eligibility on a rule the business has not agreed is how a
dealer refunds money it meant to keep.

**Operational impact:** every refund has a recorded reason; reports can show the distribution.
**Approval:** **`APPROVED` 2026-12-06** — *"Full refund of £99 when the customer declines after viewing, subject to the agreed booking terms … No administrative deduction should be applied unless a separately agreed cancellation policy permits it."* Recorded as `CRM-R-64`/`FR-CRM-036`. The refund path is now defined — see [ADR-064](../../engineering/DECISIONS.md).

---

## BD-005 — Are contacts shared account contacts or separate customers?

**Options.**

| Option | Consequence |
|---|---|
| A. Separate customer records, linked | Each person has their own consent, history and refunds |
| B. One account with many contacts | Simple for a household; merges two legal persons |

**Recommended:** **A** (`BRL-002`). Option B is the data-protection error the instruction warns against, and
it makes a refund to the wrong person a default rather than an exception.

**Operational impact:** staff create two records and link them; the UI makes this one action.
**Approval:** `RECOMMENDED` — aligns with `FR-RSV-005`.

---

## BD-006 — Are additional phones and emails searchable across linked contacts?

**Options.**

| Option | Consequence |
|---|---|
| A. All values, all contacts, historical included | Best duplicate detection; slower, more matches to review |
| B. Primary values only | Faster; misses the shared landline |
| C. Current values only, not historical | Misses a returning customer using an old number |

**Recommended:** **A**, with historical matches labelled. The expensive duplicate is the one created with the
number the customer used two years ago.

**Operational impact:** more candidate matches; the modal distinguishes exact from possible.
**Approval:** `RECOMMENDED` — aligns with `FR-RSV-011`.

---

## BD-007 — Publication versus readiness

**Business question.** May marketing publish a vehicle that has not completed preparation?

| Option | Consequence |
|---|---|
| A. Never; advertise only a ready car | Safe; loses early exposure on a wanted model |
| B. Via the existing **readiness override**, attributed and reported | Early exposure with an accountable decision |

**Recommended:** **B**. The override already exists (`NEWIN-R-81a…81d`). Creating a second route to
`PUBLISHED` would undermine the gate; using the override keeps one route with one record.

**Operational impact:** a manager must approve and the car is marked live-before-ready in reports.
**Approval:** `RECOMMENDED` — no new mechanism required.

---

## BD-008 — Automatic refund submission or approval first?

**Options.**

| Option | Consequence |
|---|---|
| A. Approval always | Money leaves the business only on a human decision |
| B. Auto-submit if eligible | Fast; a wrong eligibility rule pays out unattended |
| C. Auto-submit below a threshold | Proportional; the threshold is arbitrary |

**Recommended:** **A**. The refund is triggered by a sale, on a busy forecourt, on the strength of an
eligibility rule the business has not yet agreed (`BD-004`). Approval-first is the only version that cannot
pay out unattended.

**Operational impact:** refunds become a queue with an owner and a target time.
**Approval:** **`APPROVED` 2026-12-06** — *"Stripe will be used for online £99 refunds … Never attempt to refund a non-Stripe payment through Stripe."* Recorded as `CRM-R-68`/`CRM-R-69`, `FR-CRM-040`.

---

## BD-009 — Should historical FileMaker deposits be backfilled?

**Options.**

| Option | Consequence |
|---|---|
| A. Do not backfill; flag legacy deposits as display-only | Ledger trustworthy from day one |
| B. Backfill from FileMaker records | Complete history; rows without provider references that can never be reconciled |

**Recommended:** **A**. A payment ledger with unverifiable rows is worse than one with a stated start date.
Existing `deposit_amount` values remain visible, marked as legacy.

**Operational impact:** reports before cutover come from FileMaker; after cutover, from the new ledger.
**Approval:** `RECOMMENDED`.

---

## BD-010 — Do secondary reservations carry their own deposit?

**Options.**

| Option | Consequence |
|---|---|
| A. Yes, each reservation has its own deposit | Several deposits on one car, each refundable |
| B. No, only the primary may take money | Fewer refunds; secondary customers hold a place without payment |

**Recommended:** **A**, because the instruction requires multiple deposits and the refund module exists
precisely for this case. B would make `BD-004` mostly moot and leave secondary reservations meaningless.

**Operational impact:** a sold car may generate several refunds at once.
**Approval:** **`APPROVED` 2026-12-06** — every customer in the queue pays their own £99, and each is refunded on decline (`CRM-R-64`, `FR-CRM-036`). A promoted customer receives a **fresh 2-day window** from the offer notification, with the original timestamp preserved (`CRM-R-60…63`, `FR-CRM-033…035`).

---

## BD-011 — Does the vehicle reach `DEPOSIT` on payment, or on the signed order form?

**Business question.** The client's sequence is: additional £401 paid → order form generated and emailed →
customer signs and returns → Deposit stage. The brief itself flags this: *"Confirm whether the status change
happens immediately after payment or only after the signed order form is received. Do not silently change the
sequence."*

| Option | Consequence |
|---|---|
| A. `DEPOSIT` immediately on the settled £401 | The car is committed from the money's point of view; an unsigned order form sits as an outstanding task |
| B. `DEPOSIT` only once the signed order form is returned | The car stays `RESERVED` until paperwork completes; longer exposure to another buyer |
| C. Two states — `DEPOSIT` and `DEPOSIT_CONFIRMED` | Most precise, one more status to explain and report |

**Recommended:** **A**, with the order form tracked as an **outstanding mandatory document** (`DOC-R-19`).
The money is the commitment; the paperwork is an obligation to chase. Option B would leave a paid-up customer's
car showing as merely reserved, which misleads everyone reading the yard.

**Operational impact:** the deposit worklist shows unsigned order forms; `TR-014a` fires on payment.
**Approval:** `OPEN` — blocks the exact transition order in `TR-014a`.

---

## BD-012 — What base and formula does the dealer margin use?

**Business question.** The client confirmed a **global 20% dealer margin** but not what the 20% applies to.

| Option | What it means |
|---|---|
| A. On purchase cost | £20 per £100 of cost |
| B. On retail price | £20 per £100 of price |
| C. On profit before VAT | 20% of pre-VAT profit |
| D. On profit after VAT | 20% of net profit |
| E. Another configured base | Unknown |

**Recommended:** **none — this must be answered by the client or accountant.** The bases differ by an order of
magnitude on the same car: 20% of a £12,000 cost is £2,400, while 20% of a £600 net profit is £120, and both
would display as "20% margin". Guessing produces confident, plausible, wrong money.

**Decision taken meanwhile:** the rate is **stored and displayed but consumed by nothing** (`SET-R-9`).
**Approval:** **`OPEN` — blocking for any margin calculation.**

---

## BD-013 — What exactly counts as a "distance sale"?

**Business question.** The client requires every distance sale to carry the cancellation document, but
"distance" is a legal term. Does a phone or online deal with forecourt collection count? Does a deal agreed
remotely but signed on site?

| Option | Consequence |
|---|---|
| A. Statutory definition — concluded at a distance | Legally defensible; may include some forecourt collections |
| B. Any sale not fully concluded on site | Broader; more documents, fewer omissions |
| C. Defined by the client's own list of channels | Simple, but needs maintaining |

**Recommended:** **A**, matching the statutory definition, with the document generated whenever the criterion is
met — because over-issuing a cancellation notice is harmless while under-issuing is a legal exposure.

**Operational impact:** every sale stores whether it was distance, so the rule is auditable.
**Approval:** `OPEN` — blocks `DOC-R-12`'s condition.

---

## BD-014 — What are the default signature requirements for existing documents?

**Business question.** The client wants signature policy configurable **per document**. The brief is explicit:
*"Do not assign a universal default of signed or unsigned without evidence."*

| Document | Signature known? |
|---|---|
| Distance-selling cancellation notice | **Unknown** — likely informational/acknowledgement |
| Deposit order form | **Yes** — signed and returned |
| Courtesy-car agreement | **Yes** — customer acknowledges the excess |
| Finance documents | **Unknown** — provider-driven |
| Trade/B2B terms | **Unknown** |
| Invoice | **Unknown** — usually informational |

**Recommended:** **extract from the current business process** (`OD-DOC-3`), one document at a time, and record
each. Do not set a blanket default.

**Approval:** `OPEN` — blocks `DOC-R-3` defaults for anything except the order form and courtesy-car agreement.

---

## BD-015 — Courtesy-car cards: what are they for?

**Business question.** The client could not explain the purpose of the designated courtesy-car cards.

**Decision taken:** **no card-management functionality is implemented.** The confirmed courtesy-car
functionality stands unchanged — configurable excess (£500 current example), central settings, agreement
generation, customer acknowledgement, historical preservation of the agreed excess.

**Approval:** `DEFERRED` — retained for future discussion, explicitly not authorised now.

---

## BD-016 — Provider API access (was `OD-INT-1`)

**Decision 2026-12-07.** The four marketplaces' API endpoints, authentication, lead data, licensing and
commercial access are **not yet confirmed**, and must not be assumed.

**What this permits:** the generic connector framework, provider-adapter architecture, connector settings,
credential storage, field mapping, normalised ingestion, import logging, retry and **mock/test connectors** —
all built now.

**What stays blocked:** every live provider connection, until its readiness checklist is complete. Each
provider has a nine-item checklist in `M-INTEGRATION` §8b.

**Approval:** `APPROVED` for the framework; **`BLOCKED`** for each live adapter.

---

## BD-017 — Central sales mailbox provider (was `OD-INT-2`)

**Decision 2026-12-07.** The mailbox provider for `sales@cargem.co.uk` **remains to be confirmed**. Do not
assume Microsoft 365.

**What this permits:** a configurable email connector behind an abstraction, supporting Microsoft 365, Google
Workspace or another provider without changing the core ingestion architecture — plus parsing, attachments,
lead creation and processing logs against **test data**.

**What stays blocked:** live mailbox access, until the hosting provider and permissions are confirmed.

**Approval:** `APPROVED` for the abstraction; **`BLOCKED`** for the live connection.

---

## BD-018 — Salesperson-created stage scope (was `OD-STAGE-1`)

**Decision 2026-12-07.** A salesperson may add a stage **within the scope of a board they are authorised to
access**.

| Rule | Behaviour |
|---|---|
| Personal stage | Visible only to its author |
| Team stage | Visible to everyone with access to that board |
| Company-wide stage | Under management control |
| Salesperson deleting a stage | **Not permitted** |
| Manager / administrator deleting a stage | Permitted; a populated stage requires lead migration first |
| Stage creation, edit, reorder, deletion | All audited |
| Board outside the actor's scope | **Not modifiable** |
| Manager approval for a personal stage | **Not required**; any restriction on shared boards is a configurable permission |

Recorded as `STAGE-R-1…9` and `FR-STAGE-005…007`. The data model gains a stage **scope** plus an owner or team
reference — one column explains all three visibility behaviours.

**Approval:** `APPROVED`.

---

## BD-019 — Deal and accounting structure (was `OD-CONV-1`)

**Decision 2026-12-07.** Support **one deal containing multiple vehicles**, while preserving separate
vehicle-level financial records **where required**.

**Confirmed for the CRM layer:**

- One customer, one deal reference.
- One or multiple associated inventory vehicles.
- Separate vehicle-level prices.
- Separate discounts and commercial calculations.
- Individual vehicle associations and status tracking.
- A consolidated deal overview.

**Explicitly NOT confirmed — one deal does not imply one accounting transaction or one invoice.** The client
requires accountant confirmation on four points before `ADR-071` may be finalised:

| # | Question |
|---|---|
| 1 | Does each vehicle require its **own sales invoice**? |
| 2 | Must **VAT and tax point** be recorded separately per vehicle? |
| 3 | Can several vehicles sit in **one accounting sale**? |
| 4 | Do **finance agreements** require separate transaction records? |

**Architecture constraint accepted:** the design must preserve the ability to create separate invoices,
financial transactions and tax-point records **per vehicle**. `FR-DEAL-005` requires each vehicle line to carry
its own invoice reference, tax-point date and transaction, so either answer is a projection choice rather than a
schema change.

**Approval:** **`PARTIALLY APPROVED`** — the CRM shape is approved; the accounting treatment is
**`BLOCKED` on the accountant**, and `ADR-071` remains **provisional**.

---

## Client answers 2026-12-11

| ID | Answer | Consequence |
|---|---|---|
| BD-001 | **Multiple deposits on one vehicle may occur**, and the deposit mode may differ between them. | The secondary-reservation path stays; nothing becomes manager-approved by default. |
| BD-003 | **One car sells to a single customer.** | The refund recipient is never ambiguous; a "different buyer" is a linked party, not a second owner. |
| BD-004 | **Only the £99 view/reservation fee is refundable.** The £401 is not. | Refund eligibility is now a rule, not an open question. |
| BD-008 | Refunds are **submitted automatically**; where several reservations exist, a manager or administrator triggers the refund with an explicit **Refund** button. | Auto-submit for the ordinary case; a recorded human action when multiple reservations compete. |

`BD-002`, `BD-005`, `BD-006`, `BD-007`, `BD-009` and `BD-010` are unchanged by these answers.

---

## Summary

| ID | Blocks | Status |
|---|---|---|
| BD-001 | Multiple secondaries | **ANSWERED 2026-12-11** — multiple deposits allowed; modes may differ |
| BD-002 | Transfer approval | OPEN |
| BD-003 | Refund recipient | **ANSWERED 2026-12-11** — one car sells to one customer |
| BD-004 | Refund eligibility | **ANSWERED 2026-12-11** — only the £99 fee is refundable |
| BD-005 | Identity model | RECOMMENDED |
| BD-006 | Duplicate search scope | RECOMMENDED |
| BD-007 | Publication | RECOMMENDED |
| BD-008 | Refund automation | **ANSWERED 2026-12-11** — automatic attempt; manager/admin button for multiple reservations |
| BD-009 | Legacy deposits | RECOMMENDED |
| BD-010 | Secondary deposits | OPEN |
