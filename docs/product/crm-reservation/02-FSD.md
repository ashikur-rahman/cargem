# Document 2 — Functional Specification Document (FSD)

> **Companions:** [BRD](./01-BRD.md) · [TSD](./03-TSD.md) · [Database](./04-DATABASE-DESIGN.md) · [Workflows](./05-WORKFLOWS.md) · [UI](./06-UI-UX-SPEC.md)
> **Legend:** **EXISTING** · **EXISTING – ENHANCEMENT** · **NEW** · **DECISION**

Requirement IDs here are `FR-CRM-*` (already allocated) and `FR-RSV-*` (new, this package). They extend the
existing `FR-*` catalog in [PRODUCT_REQUIREMENTS](../PRODUCT_REQUIREMENTS.md) and do not replace it.

---

## Module A — Customer identity and CRM

**Status:** `customers` is **EXISTING** with `first_name`, `last_name`, `email`, `phone`, address fields,
`marketing_consent` and `id_verified_at`. Multiple contacts are **NEW**.

**Purpose.** Give every legal person one permanent, internal identity that survives a change of phone,
email or address.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-001 | Every customer has an internal `public_id` (`CUS-000124`) that is never derived from contact data and never reused. | **EXISTING** — `public_id` exists |
| FR-RSV-002 | A customer may hold **many** phone numbers and **many** email addresses, each with a type and an active flag. | **NEW** — `customer_contacts` |
| FR-RSV-003 | Each contact method records `is_primary`; exactly one primary per type. | **NEW** |
| FR-RSV-004 | A customer may have additional **contact persons** with a stated relationship (spouse, parent, colleague, other). | **NEW** — `customer_relations` |
| FR-RSV-005 | Related persons remain **separate customer records**, linked, never merged (`BRL-002`). | **NEW** |
| FR-RSV-006 | Contact preferences record the contact method the customer consents to. | **EXISTING – ENHANCEMENT** — `marketing_consent` is a boolean today |
| FR-RSV-007 | Superseded contact details are retained with a validity period, not deleted, where history matters. | **NEW** |
| FR-RSV-008 | Add Another (+) appends a further phone or email without leaving the screen or losing the form. | **NEW** |
| FR-RSV-009 | The profile shows leads, enquiries, vehicles of interest, reservations, deals, payments, refunds and communications. | **EXISTING – ENHANCEMENT** — leads and vehicles exist; reservations and payments do not |

**Entry points.** Customer list · Customer profile · Lead form · Booking form · Invoice · Vehicle profile.

**Preconditions.** For creation: a name and at least one contact method.

**Validation.**
- A contact value must parse as a phone or an email per its type.
- Duplicate `(customer_id, type, value)` is refused.
- Setting primary unsets the previous primary of the same type **in the same transaction**.
- Deleting the only contact method of a customer is refused.

**Error handling.** `409 CONTACT_EXISTS` names the existing customer; the form offers "open existing".

---

## Module B — Duplicate customer detection

**Status:** **NEW**. Matching today is manual.

**Purpose.** Prevent a second profile for a known person without blocking a genuine new enquiry.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-010 | On each change to a phone or email field, the system searches all active and historical contact values. | **NEW** |
| FR-RSV-011 | The search covers **all** contact values of **all** linked contacts, not only primaries (`BD-006`). | **NEW** |
| FR-RSV-012 | A match displays the existing profile, the **field that matched**, and that customer's recent leads and reservations. | **NEW** |
| FR-RSV-013 | The user may open the existing customer, attach the new lead to them, or create a new customer anyway. | **NEW** |
| FR-RSV-014 | A potential match requires explicit confirmation; the system **never** auto-merges (`BRL-004`). | **NEW** |
| FR-RSV-015 | A merge, where a manager decides on one, is a recorded operation that moves all references and keeps both original IDs resolvable. | **NEW** — `customer_merges` |

**Validation.** Matching is normalised: phones compared on digits only, emails case-insensitively,
postcode on the outward code. A name match alone is **never** sufficient.

**Performance.** `NFR-001` — the check must stay under 300 ms; delivered as a debounced indexed lookup on
normalised values, not a table scan.

**Judgement — `FR-RSV-013` must not be a hard block.** A genuine new enquiry from an existing customer
arrives regularly. Blocking creation pushes staff to invent a slightly different phone number, which
creates the duplicate the block was meant to prevent.

---

## Module C — Lead management

**Status:** **EXISTING** — `leads`, `lead_sources`, `lead_assignments`, `lead_messages` were specified on
2026-12-05 (`M-CRM`). Customer linkage is **NEW**.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-016 | Every lead references a `customer_id`; a lead without a customer is incomplete. | **EXISTING – ENHANCEMENT** — `customer_id` is nullable for unmatched leads |
| FR-RSV-017 | A customer may have many leads; a lead belongs to exactly one customer. | **EXISTING** |
| FR-RSV-018 | The same customer approaching three salespeople creates **three leads against one customer**, not three customers. | **NEW** — the explicit scenario |
| FR-RSV-019 | Duplicate-lead detection warns when the same customer has an open lead for the same vehicle within a configured window. | **NEW** |
| FR-RSV-020 | A warning distinguishes a **new lead**, a **repeat enquiry** and a **follow-up of an existing lead**. | **NEW** |
| FR-RSV-021 | Management reporting counts distinct customers for enquiry volume, and leads for workload. | **NEW** — `BRL-006` |
| FR-RSV-022 | Lead reassignment and source-weight routing are unchanged. | **EXISTING** — `M-CRM` `CRM-R-3…6` |

**Alternative workflow — repeat enquiry.** An existing customer enquires again; the system offers the last
lead for that vehicle and lets the rep either reopen it or create a second lead with a reason recorded.
Either choice is legitimate; the difference must be visible, because it changes the enquiry count.

---

## Module D — Inventory integration

**Status:** **EXISTING** — 16 vehicle statuses and the transition matrix are delivered
(`WORKFLOWS` §2, `TR-001…024`).

**Purpose.** Make inventory the single authority for vehicle availability.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-023 | Sales stock selection returns only `READY_FOR_SALE` and `PUBLISHED`. `New In` vehicles never appear. | **EXISTING** — `Available` classification already excludes them |
| FR-RSV-024 | A direct request for a non-sellable vehicle returns `409 VEHICLE_NOT_SELLABLE` naming its status. | **EXISTING** |
| FR-RSV-025 | Only a vehicle passing the readiness gate may enter `READY_FOR_SALE`. | **EXISTING** — `NEWIN-R-81` |
| FR-RSV-026 | The **advertising date** recorded by marketing publishes an already-ready vehicle to `PUBLISHED`. | **NEW** — `published_at` event |
| FR-RSV-027 | A vehicle must not reach `PUBLISHED` before readiness; the advertising date alone is insufficient. | **EXISTING** — the gate |

**Reconciling the two conditions.** The instruction states the advertising date moves the car from New In
to In Stock; `NEWIN-R-81` makes readiness the gate. They are not rivals if the two steps are ordered:

```
New In ──(readiness: MPI + HC + repairs + valet + price)──► READY_FOR_SALE ──(advertising date)──► PUBLISHED
```

`READY_FOR_SALE` already means "prepared and priced, not yet advertised". `PUBLISHED` means "advertised".
So the advertising date is the **publication** trigger, and readiness is the **eligibility** gate — both
statements hold.

**Where they genuinely collide.** If the business wants to advertise a car before preparation finishes
(the AutoTrader case), that is the **readiness override** already specified in `NEWIN-R-81a…81d`, which
requires an approver and a reason and marks the car in reports. It is **not** a second path to
`PUBLISHED` and must not become one. Recorded as `BD-007`.

---

## Module E — Retail price management

**Status:** `price_history` is **EXISTING**; actor attribution and the approval threshold are
**ENHANCEMENT**.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-028 | The base retail price is written only by a holder of `marketing.price.change`. | **EXISTING – ENHANCEMENT** — capability exists, enforcement must be tested negatively |
| FR-RSV-029 | A sales role attempting to change the base price is refused `403`, and the attempt is audited. | **NEW** |
| FR-RSV-030 | Every price change records previous value, new value, signed delta, actor and timestamp. | **EXISTING** — `CRM-R-38` |
| FR-RSV-031 | A deal or reservation reads the base price from the vehicle at creation time and stores it as a snapshot. | **EXISTING** — `vehicles.price` read; the deal snapshot is `FR-RSV-032` |
| FR-RSV-032 | The deal stores `base_price_snapshot` so a later marketing change does not silently alter an open quote. | **NEW** |
| FR-RSV-033 | The calculation separates base price, options, discount, subtotal, fees and total, each displayed. | **EXISTING – ENHANCEMENT** — the DB tab shape is specified in `M-CRM`; the line model is new |
| FR-RSV-034 | No endpoint accepts a caller-supplied base price; the server reads the vehicle. | **NEW** |

**Judgement — `FR-RSV-034` is the rule that actually enforces the requirement.** A capability check on
the price *field* is not enough if the deal endpoint accepts a `basePrice` in its payload: a salesperson
cannot edit the vehicle, but could still quote a different base. The base price must be **absent from the
request contract** and read server-side.

---

## Module F — Vehicle reservation management

**Status:** `vehicle_reservations` is **EXISTING** with `ACTIVE`/`CANCELLED`/`EXPIRED`/`COMPLETED`.
Multiple reservations are **NEW** and reverse a unique index (see `04` §3).

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-035 | Every reservation has an internal ID (`RSV-000312`) and records vehicle, reserving customer, lead, salesperson, date and status. | **EXISTING – ENHANCEMENT** — `public_id` and most fields exist; lead and salesperson are new |
| FR-RSV-036 | A reservation may be created from the customer, lead, vehicle or deal screen. | **NEW** — four entry points, one service |
| FR-RSV-037 | All four entry points call the same command with the same validation. | **NEW** |
| FR-RSV-038 | Creating a reservation locks the vehicle, verifies sellability, and assigns the **primary** slot if free. | **EXISTING – ENHANCEMENT** |
| FR-RSV-039 | If a primary reservation already exists, the new one may be created as **secondary** (`BD-001`). | **NEW** |
| FR-RSV-040 | A second reservation never overwrites or cancels the first. | **NEW** — and the current index makes this impossible today |
| FR-RSV-041 | A reservation takes a £99 deposit; a viewing takes none. | **EXISTING – ENHANCEMENT** — `BOOK-R-1` amended; the deposit is not yet a real payment |
| FR-RSV-042 | The reservation stores the deposit as a **payment transaction**, not a column. | **NEW** — see Module I |

**Preconditions.** Vehicle sellable · reservation or viewing kind selected · customer identified ·
expiry date ≥ today.

**Alternative workflows.**
- *Primary occupied:* offer secondary (`FR-RSV-039`) or refuse with `409` naming the holder.
- *Vehicle not sellable:* `409 VEHICLE_NOT_SELLABLE` with the current status.
- *Existing reservation by the same customer for the same vehicle:* refuse as a duplicate, offering the
  existing reservation.

---

## Module G — Multiple reservations against one vehicle

**Status:** **NEW**. This is the material schema change.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-043 | At most **one** reservation per vehicle may hold the `PRIMARY` slot at any instant. | **NEW** — replaces the one-active-row index |
| FR-RSV-044 | Any number of **secondary** reservations may exist against the same vehicle. | **NEW** |
| FR-RSV-045 | The vehicle profile lists all reservations: ID, customer, original reserver, date, deposit, payment status, reservation status, salesperson, related deal, refund status, history. | **NEW** |
| FR-RSV-046 | When one customer buys the vehicle, the system identifies every other reservation on it and classifies each as *link to deal*, *transfer*, *cancel* or *refund assess*. | **NEW** |
| FR-RSV-047 | Classification is proposed, never applied silently (`BRL-013`). | **NEW** |
| FR-RSV-048 | No other reservation is automatically refunded on sale. | **NEW** — `BD-004` decides eligibility |

**Judgement — keep one primary holder.** The instruction requires multiple reservations but the business
requirement behind the old unique index — *two customers must never be told they have the car* — does not
disappear. Keeping a single **primary** holder preserves that guarantee while allowing several customers
to hold a deposit. The alternative, letting all reservations be equal, would make it impossible to say who
has first claim when two arrive to collect the same car.

---

## Module H — Reservation made by another person

**Status:** **NEW**. The most delicate requirement in the package.

**Scenario.** The wife reserves and pays. The husband arrives and buys.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-049 | A reservation records `reserving_customer_id` (who booked) separately from `deposit_payer_id` (who paid). | **NEW** |
| FR-RSV-050 | The deal records `purchasing_customer_id` separately from both. | **NEW** |
| FR-RSV-051 | **Link** attaches the reservation to another customer's deal without changing any customer on the reservation. | **NEW** |
| FR-RSV-052 | **Transfer** moves the reservation's owning customer to another, with permission, reason and audit. | **NEW** |
| FR-RSV-053 | Linking preserves the original reserver and the original payer unchanged. | **NEW** |
| FR-RSV-054 | Transferring preserves the payment history; money is **not** moved (`BRL-011`). | **NEW** |
| FR-RSV-055 | The refund recipient defaults to the **payer**, not the purchaser (`BD-003`). | **NEW** |
| FR-RSV-056 | Both operations are permission-controlled and emit audit events naming actor and reason. | **NEW** |
| FR-RSV-057 | A reservation already linked to one deal cannot be linked to a second without unlinking first. | **NEW** |

**Judgement — link and transfer are genuinely different operations and must not be merged.** Linking says
"this deposit is applied to that deal, but the reservation still belongs to the wife". Transferring says
"the dealership has accepted that the reservation now belongs to the husband". Collapsing them would move
money and ownership together on a routine sales action, which is how a refund ends up paid to the wrong
person.

---

## Module I — Deposit and payment management

**Status:** `deposit_amount` and `deposit_reference` exist on the reservation but are **recorded, not
accounted**. A `sale_payments` ledger was explicitly deferred in the ERD. This module is therefore
**NEW** and is the largest single addition in the package.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-058 | Every money movement is a `payment_transactions` row with a unique reference. | **NEW** |
| FR-RSV-059 | A transaction records reservation, customer, amount, method, date, status, reference and payer. | **NEW** |
| FR-RSV-060 | Transactions are **append-only**; corrections are new rows, never edits (`BRL-017`). | **NEW** |
| FR-RSV-061 | A refund is a transaction of negative direction referencing the original transaction. | **NEW** |
| FR-RSV-062 | Partial refunds are supported; the sum of refunds may not exceed the deposit. | **NEW** |
| FR-RSV-063 | Refund eligibility is a recorded state on the deposit, not an inference at refund time. | **NEW** |
| FR-RSV-064 | The reservation's `deposit_amount` remains for display and is derived from transactions, not authoritative. | **EXISTING – ENHANCEMENT** |

**Constraint.** `SUM(refunds) ≤ SUM(deposits)` per reservation, enforced in the service and by a check on
read. A database-level guarantee is not achievable across rows without a trigger; the negative test is
therefore mandatory (`TC-041`).

---

## Module J — Refund management

**Status:** **NEW**.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-065 | On sale, the system lists every other active reservation on that vehicle with its deposit and an eligibility assessment. | **NEW** |
| FR-RSV-066 | A refund is created as a **task** requiring approval before submission (`BD-008`). | **NEW** |
| FR-RSV-067 | Submission carries an idempotency key so a retry cannot pay twice (`NFR-004`). | **NEW** |
| FR-RSV-068 | A refund is `SUBMITTED`, then `CONFIRMED` only on provider confirmation (`BRL-014`). | **NEW** |
| FR-RSV-069 | A failed refund stays visible in a reconciliation list with the provider's error. | **NEW** |
| FR-RSV-070 | Refund status and reservation status are updated together only after confirmation. | **NEW** |
| FR-RSV-071 | The provider reference is stored on the transaction. | **NEW** |
| FR-RSV-072 | No refund is created for a deposit already refunded or applied to the purchasing customer's deal. | **NEW** |

**Judgement — approval before submission, not after.** `BD-008` asks whether to auto-submit. The
recommendation is approval-first: a refund is money leaving the business, and an automatic path triggered
by a sale would pay out on the strength of a heuristic about eligibility. On a busy Saturday this could
release several deposits before anyone notices one was ineligible.

---

## Module K — Customer and vehicle history

**Status:** **EXISTING – ENHANCEMENT**. Both profiles exist; the payment and refund dimensions are new.

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-073 | The customer profile shows leads, enquiries, vehicles, reservations, linked reservations, deals, payments, refunds, communications and related contacts. | **EXISTING – ENHANCEMENT** |
| FR-RSV-074 | The vehicle profile shows inventory history, price history, marketing events, reservations with original reservers, linked purchasers, deposits, refunds, deals and sale history. | **EXISTING – ENHANCEMENT** |
| FR-RSV-075 | Both views are projections over the same tables; no history is copied into a second store (`BR-021`). | **NEW** |
| FR-RSV-076 | A customer who reserved but did not buy still appears on the vehicle's history, marked as the original reserver. | **NEW** |
| FR-RSV-077 | A vehicle sold to a linked purchaser shows both the reserver and the purchaser. | **NEW** |

---

## Module L — Permissions and audit

| ID | Requirement | Status |
|---|---|---|
| FR-RSV-078 | `marketing.price.change` governs the base price; `crm.lead.assign` governs distribution. | **EXISTING** |
| FR-RSV-079 | `reservation.transfer` governs ownership transfer and is not granted to representatives by default. | **NEW** |
| FR-RSV-080 | `reservation.link` governs linking to another customer's deal. | **NEW** |
| FR-RSV-081 | `finance.deposit.refund` governs refund approval; `finance.deposit.submit` governs submission. | **NEW** |
| FR-RSV-082 | `crm.customer.merge` governs merging two profiles. | **NEW** |
| FR-RSV-083 | Every sensitive action emits an audit event with actor, target, before/after and reason. | **EXISTING** — `ADR-040`, `SECURITY_DESIGN` §7.2 |
| FR-RSV-084 | A refunded or transferred deposit cannot have its payment row edited by anyone, including an administrator. | **NEW** |

**Role matrix (proposed).**

| Action | Salesperson | Sales Manager | Marketing | Buying | Finance | Admin |
|---|---|---|---|---|---|---|
| Create customer / lead | yes | yes | no | no | no | yes |
| Merge customers | no | no | no | no | no | yes |
| Change base price | no | no | **yes** | no | no | yes |
| Create reservation | yes | yes | no | no | no | yes |
| Link reservation to deal | yes | yes | no | no | no | yes |
| Transfer reservation | no | **yes** | no | no | no | yes |
| Approve refund | no | no | no | no | **yes** | yes |
| Submit refund | no | no | no | no | **yes** | yes |
| Edit payment row | no | no | no | no | no | **no** (append-only) |
