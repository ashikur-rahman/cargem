# Module: Due-In (Purchase Intake)

> **Owner:** Product & Engineering
> **Canonical artefacts:** Due-In screen specification, field priorities, `DUE-R-*` business rules, `OD-DUE-*` questions
> **Status:** Draft for client review — first module walkthrough (2026-12-02)
> **Related:** [PRODUCT_REQUIREMENTS §6.14](../PRODUCT_REQUIREMENTS.md) · [LEGACY_SYSTEM_ANALYSIS §9](../../legacy/LEGACY_SYSTEM_ANALYSIS.md) · [LEGACY_TO_NEW_MAPPING](../../legacy/LEGACY_TO_NEW_MAPPING.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

---

## 1. Position in the business flow

Due-In is the **entry point of the entire system**. Nothing reaches stock without passing through it.

```
Auction / private purchase
        ↓
   DUE-IN  ← identify the car, capture the deal, pay the seller
        ↓
   Add to Stock & Create Purchase Invoice  (one atomic action)
        ↓
   STOCK ("New In") → preparation → pricing → sale
```

**Why it matters commercially.** Every downstream figure — landed cost, gross profit, VAT due, days in
stock, funder cost — is seeded here. A wrong buyer's fee or an unflagged VAT box propagates silently
into margin. The client already knows this: their stated reason for wanting OCR is *"inputting those
data manually in the system creates mistakes."* Due-In is therefore a **data-quality module**, not a
data-entry form.

## 2. What the client told us (recorded as stated)

1. Buying team purchases from **auctions or private sellers**.
2. A purchase may be **financed by a third-party funder**, not Cargem's own cash.
3. Buyer enters the **VRM**; **VRM Lookup** calls a paid API that populates vehicle data.
4. **Each lookup costs 20p**; populated data must be **reused**.
5. **OCR on the buying invoice photo** should populate Buyers Fee, VAT, Transport Fee, Assured Fee and
   Total, because manual entry causes errors.
6. **Seller details** include address and phone; address currently via API; a map icon shows
   **distance from Cargem** to the collection point.
7. With a phone number, **send SMS via Twilio**.
8. A **second address** and an **Invoice To** block exist for collection from a different address; the
   client wants these auto-populated from the invoice by OCR.
9. There is an **on-site drop-off** option.
10. **Seller bank details** are captured.
11. Once invoice and fees are complete, **Pay** marks it paid; then **Add to Stock & Create Purchase
    Invoice** sends it to stock and creates the invoice.

## 3. Screens observed

| # | Screen | Purpose |
|---|---|---|
| S1 | Due-In Vehicles worklist | Outstanding purchases grouped by collection date, with balances |
| S2 | Due-In detail — unpaid | Capture deal, seller, fees; Pay disabled until complete |
| S3 | Due-In detail — paid | Pay shown green, "Paid By <user> On <datetime>" |
| S4 | Vehicle record after promotion | Status `New In`, stock id and key number assigned |

## 4. Field inventory with business priority

Priority is a judgement about what a dealership cannot operate without — not about what is on screen.

**P1 critical** (wrong or missing → deal is financially/legally wrong) · **P2 important** (daily
operation and reporting) · **P3 cosmetic/deferrable**.

### 4.1 Vehicle identity

| Field | Pri | Note |
|---|---|---|
| VRM | P1 | Lookup key and the plate staff quote |
| VIN | P1 | Identifies the physical car; duplicate guard |
| Make / Model / Variant | P1 | Drives stock, pricing, listing |
| Colour, Engine cc, Engine no., Mileage, Reg date | P2 | From lookup; mileage matters for MOT/pricing |
| Stock/Key No, ID | P2 | Assigned at promotion, not here |
| Make picker (44 logos) | P3 | Replace with a searchable select; logo grid does not scale |

### 4.2 Deal and pricing

| Field | Pri | Note |
|---|---|---|
| Status | P1 | `DUE_IN`, `BOOKED`, `DELAYED`, `COMPLETED`, `CANCELLED` — see §5 |
| Invoice (Standard / Margin) | P1 | Decides the VAT scheme (§6) |
| Vendor | P1 | Motorway, BCA Blackbushe, ALD … |
| Payment (BACS, Infinit …) | P1 | How the seller is paid |
| Bid Win Date | P2 | Auction record |
| Bid Win Price | P1 | The purchase price; feeds landed cost |
| Reserve Price, Difference +/− | P3 | Auction analysis only |
| Purchase Date | P2 | Days-in-stock baseline |
| Price (Margin) | P1 | Carried into stock |
| **Buyers Fee + VAT flag** | **P1** | Money; flag changes the total |
| **Transport Fee + VAT flag** | **P1** | Money |
| **Assured Fee + VAT flag** | **P1** | Money |
| **Total VAT** | **P1** | Computed, never typed |
| **Grand Total** | **P1** | Computed; the amount owed |

### 4.3 People and responsibility

| Field | Pri | Note |
|---|---|---|
| Buyer | P1 | Who bought it |
| Buyers Team | P2 | Group |
| Negotiator | P2 | May differ from buyer |
| Driver, Transport Co. | P2 | Who moves the car |
| Funded By (funder) | P1 | Determines who is paid and the funding cost |

### 4.4 Seller, payment and collection

| Field | Pri | Note |
|---|---|---|
| Title, First, Last, Mobile, Email | P1 | Mobile triggers SMS |
| House no., Building, Address, Town, City, Postcode | P1 | Collection point; drives map distance |
| Collection address if different | P2 | Second address |
| **On Site Drop Off** | P2 | Changes logistics |
| Collection Date, Time From / To | P1 | Worklist groups on this |
| Account Name, Sort Code, Account Number | **P1** | Sensitive; encrypt at rest |
| Due to Seller | P1 | Computed |
| Invoice To (company, address) | P2 | When the invoice is not the seller's |

### 4.5 Pre-payment compliance

| Field | Pri | Note |
|---|---|---|
| **HPI Checked** | **P1** | Buying an HPI-flagged car is a legal and financial risk |
| **On Finance** | **P1** | Outstanding finance must be settled before purchase |
| All Docs Received | P2 | V5C, invoice, service book |
| Booking Confirmed | P2 | Collection arranged |

### 4.6 Worklist columns

| Column | Pri | Note |
|---|---|---|
| VRM, Make/Model, Location, Mobile | P1 | Identify and contact |
| **Balance Due** — per row, per group, grand total | **P1** | Cash committed: £362,731.80 in the sample |
| Collection Date / Time, days-to-collection | P1 | Grouping, urgency, overdue |
| Funder, Vendor | P1 | Who pays, who supplied |
| Docs tick | P2 | Documents outstanding |
| Map pin | P3 | Convenience |
| Traffic-light dot, colour key 1–9 | **P3 — drop** | Decorative; a real tag field is better |

## 5. Status model

Second capture (annotated) corrects the first pass. **Status and payment are separate facts.**

### 5.1 The status enum (confirmed from the status picker)

| Status | Meaning | Terminal |
|---|---|---|
| `DUE_IN` | Present in the system, not yet collected/booked | — |
| `BOOKED` | Collection arranged | — |
| `DELAYED` | Collection slipped or failed | — |
| `COMPLETED` | Collected and settled | ✓ |
| `CANCELLED` | Abandoned, with a mandatory reason | ✓ |

**Not a status:** `PAID` and "in stock" are not entries in the picker. `PAID` is the result of the Pay
action, and reaching stock is the result of promotion. The earlier `DUE_IN → PAID → IN_STOCK` model was
wrong and is superseded.

```mermaid
stateDiagram-v2
    [*] --> DUE_IN : create from VRM
    DUE_IN --> BOOKED : book collection
    BOOKED --> DELAYED : collection slips
    DELAYED --> BOOKED : rebook
    DUE_IN --> DELAYED : collection slips
    BOOKED --> COMPLETED : collected
    DUE_IN --> CANCELLED : cancel (reason required)
    BOOKED --> CANCELLED : cancel (reason required)
    DELAYED --> CANCELLED : cancel (reason required)
    COMPLETED --> [*]
    CANCELLED --> [*]
```

`paid` is an **orthogonal boolean** with actor and timestamp, not a status value.

### 5.2 The 120-day funding rule (client-stated)

> *"Funding authorities can keep the vehicle 120 days by funder after that need to pay them."*

This is a hard commercial constraint on funded stock, and it is **not** modelled in the first pass:

| ID | Rule |
|---|---|
| DUE-R-24 | Where `funded_by` is an external funder, the funding period is 120 days from the funding start date. |
| DUE-R-25 | The funding deadline is `funding_start_date + 120 days`, computed, never entered. |
| DUE-R-26 | Remaining days are surfaced in the worklist and on the vehicle, with escalating warnings before the deadline. |
| DUE-R-27 | Past the deadline, the vehicle is flagged as overdue to the funder and is included in a funding-ageing report. |
| DUE-R-28 | `Cargem` and `Wallet` are **own cash** and carry no funding deadline. |

This connects to `PAR-013` (stock funding) — the legacy system already shows `Days @ USL` and a funding
cost. The 120-day limit explains why those fields matter.

### 5.3 Funders (confirmed list)

`Awaiting`, `BCA PF`, `Infinit`, `LE Capital`, `Lombard`, `Motonovo`, `Nextgear`, `Cargem`, `Wallet`.

`Cargem` and `Wallet` are own-cash (`OD-DUE-4` largely answered: `Wallet` is Cargem's own money).
The rest are external funding authorities subject to §5.2.

### 5.4 Finance companies (confirmed list, from On Finance)

`Carfinance 247 Ltd`, `Close Brothers Motor Finance`, `Evolution Funding Limited`,
`Mann Island Finance Ltd`, `Motonovo Finance`, `Octane Ltd`, `Oodle Financial Services Ltd`,
`Tandem Motor Finance`, `Zopa Bank Limited`, `Admiral`, `Advance Car Specialist`, `Advance Finance Ltd`,
`ALD Automotive`.

When `On Finance` is **Yes**, the settlement amount and the finance company must be recorded, and the
company is selectable from this list (`OD-DUE-5` is answered as to form; who settles remains open).

## 6. Business rules

| ID | Rule |
|---|---|
| DUE-R-1 | A due-in needs a VRM **or** a VIN. |
| DUE-R-2 | A VRM may not exist in both Due-In and Stock at once; duplicates are refused with a specific conflict code. |
| DUE-R-3 | **Grand Total = Price + Σ(fees) + Σ(VAT on flagged fees).** `Total VAT` is computed, never entered. |
| DUE-R-4 | VAT applies to a fee only when its VAT flag is set. |
| DUE-R-5 | **Pay** is refused unless price > 0, every fee has an amount, seller payment details are complete, and HPI Checked is recorded. The refusal lists every unmet item. |
| DUE-R-6 | `PAID` records actor and timestamp and is immutable except via a permissioned reversal. |
| DUE-R-7 | **Add to Stock & Create Purchase Invoice** is one atomic operation: vehicle, purchase invoice, fee cost rows and the link commit together or not at all. |
| DUE-R-8 | A due-in cannot be promoted unless `PAID`. |
| DUE-R-9 | `Invoice` (Standard/Margin) selects the VAT scheme carried into stock; it may not silently default. |
| DUE-R-10 | A collection date may not be set in the past, but a past-dated due-in is shown as overdue, not deleted. |
| DUE-R-11 | A cancelled due-in records reason, actor, timestamp; excluded from balances, retained. |
| DUE-R-12 | Every fee, price, seller-bank and paid-status change is written to the change log with before/after values. |

## 7. VAT and money — the rule that must not be got wrong

Confirmed against a real paid record (BCA Blackbushe, Toyota Corolla):

| Component | Amount | VAT flag | VAT charged |
|---|---|---|---|
| Price | £14,050.00 | — | — |
| Buyers Fee | £492.00 | off | £0.00 |
| Transport Fee | £91.33 | **on** | £18.27 |
| Assured Fee | £49.80 | off | £0.00 |
| **Total VAT** | | | **£18.27** |
| **Grand Total** | | | **£14,701.40** |

Arithmetic check: `14050.00 + 492.00 + 91.33 + 49.80 + 18.27 = 14,701.40` — exact; and
`91.33 × 0.20 = 18.266 → 18.27` (half-up). Consistent with VAT model §5a: fee VAT is **not
reclaimed**, so it becomes part of the payable total and therefore of landed cost.

Open: whether 20% is fixed for all fees (`OD-DUE-2`).

## 8. The 20p VRM lookup — the biggest cost-control decision in the module

At 20p a call, a careless design spends real money on every screen open.

| ID | Requirement |
|---|---|
| DUE-R-13 | A lookup result is **persisted in full** against the normalised VRM with provider, timestamp, actor and cost incurred. |
| DUE-R-14 | Re-entering a previously looked-up VRM **reuses** the stored payload; no second provider call. |
| DUE-R-15 | A refresh is an explicit, permissioned action that shows the cost before confirming. |
| DUE-R-16 | The raw provider payload is retained so fields can be re-derived without paying again. |
| DUE-R-17 | Lookup spend is counted per month and surfaced, so the client sees what the integration costs. |
| DUE-R-18 | Where a VIN is known it is the durable key; a plate transfer must not trigger a paid re-lookup of the same car. |

## 9. OCR on the buying invoice

The client's stated purpose is **mistake prevention**, not convenience.

| ID | Requirement |
|---|---|
| DUE-R-19 | The invoice image is stored against the due-in and OCR extracts Buyers Fee, Transport Fee, Assured Fee and their VAT. |
| DUE-R-20 | Extraction returns a value **and a confidence**; low-confidence fields are highlighted for review. |
| DUE-R-21 | Extracted values are **suggestions**; nothing commits until the buyer confirms (ADR-034: AI never auto-commits). |
| DUE-R-22 | Each accepted or corrected value records its source (OCR vs manual), so systematic OCR error is detectable. |
| DUE-R-23 | The same pass attempts to extract the seller address and collection address, feeding those fields. |

## 10. State machine (superseded)

Superseded by §5.1. The authoritative model is status (`DUE_IN`/`BOOKED`/`DELAYED`/`COMPLETED`/
`CANCELLED`) with an orthogonal `paid` flag. See §5.1 for the diagram.

## 11. Mandatory fields to save (confirmed from the annotated capture)

The client marked specific fields as required before a record can be saved or progressed. These are the
**save gate**, and they are a narrower set than the P1 list — P1 includes figures that matter but may be
filled later.

| Field | Marked | Note |
|---|---|---|
| Status | ✓ | Always present |
| Invoice (scheme) | ✓ | Standard / Margin |
| Id / Stock No | ✓ | Lookup-returned identifier |
| Make, Model, Variant | ✓ | Lookup-returned |
| Colour, Mileage, Reg | ✓ | Lookup-returned |
| Bid Win Price | ✓ | The purchase price |
| Purchase Date | ✓ | |
| Price (Margin) | ✓ | |
| Buyers Fee, Transport Fee, Assured Fee | ✓ | Each with its VAT checkbox |
| Grand Total | ✓ | Computed |
| Buyer | ✓ | Assigned buyer |
| Negotiator | ✓ | |
| Driver | ✓ | |
| Seller Title/First/Last, Mobile, Email | ✓ | |
| Account Name, Sort Code, Account Number | ✓ | |
| Booking Confirmed, HPI Checked, On Finance | ✓ | Mandatory tri-state answers |

**Judgement:** the client marked *everything* in the yellow-highlighted panels. Not all of it should
really block a save — a private seller may have no email, and portal payments have no sort code. I would
gate **hard** on: scheme, price, the three fees, grand total, buyer, seller name and at least one
contact, and both tri-states. I would gate **softly** (warn, do not block) on: negotiator, driver,
engine/VIN detail, and bank account number where the funder pays the seller directly. This needs
confirmation — see `OD-DUE-11`.

## 12. Cancel requires a reason (confirmed)

> *"If status = cancelled then need to put the cancellation reason."*

Cancelling is refused without a reason. `Cancellation Reason` sits directly beneath `Funded By` and is
only meaningful when cancelled. This confirms the existing `DUE-R-11` and adds a hard guard:

| ID | Rule |
|---|---|
| DUE-R-29 | Setting status `CANCELLED` requires a cancellation reason of at least 10 characters; the save is refused otherwise. |
| DUE-R-30 | The reason is shown on the record and in the worklist, and is searchable in the change log. |

## 13. Pay unlocks promotion (confirmed)

> *"If click on Pay by adding all the values in the yellow marked fields then Add Stock is available to
> click and work."*

This confirms `DUE-R-5` and `DUE-R-8`, and adds the UI contract:

| ID | Rule |
|---|---|
| DUE-R-31 | `Add to Stock & Create Purchase Invoice` is disabled until `paid = true`. |
| DUE-R-32 | Pay is disabled until the hard gate in §11 passes, so the user can see which button is available rather than being told after the fact. |
| DUE-R-33 | Both buttons must state *why* they are disabled on hover, listing the unmet items — a disabled button with no explanation is a support cost. |

## 14. Worklist colour key (re-judged)

I previously recommended dropping the numeric colour key 1–9. The second capture shows it is a **9-colour
coded tagging system** staff use to mark cars. That is business signal, not decoration.

| ID | Rule |
|---|---|
| DUE-R-34 | A due-in carries one optional colour tag (1–9) with a configurable label each, shown in the worklist and filterable. |
| DUE-R-35 | The tag is renamed in the UI to its configured label, not a number. |

This reverses my earlier judgement; the logic still holds for the traffic-light dot, which remains
decorative.

## 15. Vehicle data captured at due-in (confirmed)

The `Veh Data` tab at due-in already holds the full specification: engine, Euro status, previous
keeper, previous VRM, V5 issued date, import flag, VED band, tax 12m/6m, fuel type, transmission, gears,
doors, body style, seats, model series, CO₂, NOx, driven axle, aspiration, and the performance and
dimensions block (0–60, power bhp/kW, torque Nm/lb-ft/rpm, max speed, cylinders, displacement, fuel
delivery/system, urban/extra-urban/combined MPG, fuel tank, kerb/gross weight, length/width/height), plus
**MOT history with record count, mileage anomaly and odometer change flags**.

| ID | Rule |
|---|---|
| DUE-R-36 | The lookup payload is mapped into these fields at creation and is never re-typed by hand. |
| DUE-R-37 | Mileage anomaly and odometer-change flags are surfaced prominently, not buried in a tab. |

**Judgement:** the performance and dimensions block is **P3 at due-in**. It is lookup data used later for
listing, not buying. It should be stored and displayed, never required, and never block a purchase.

### 15.1 MOT data ownership (client-confirmed 2026-12-03)

> *"MOT data is retrieved during the Due-In phase and if some new MOT is done can add them in the data."*

MOT history therefore **originates at Due-In from the paid lookup**, not at inspection:

| ID | Rule |
|---|---|
| DUE-R-40 | The MOT history — test records, mileage at test, result, expiry, advisory and failure notices, and the mileage-anomaly / odometer-change flags — is populated from the lookup payload at due-in. |
| DUE-R-41 | MOT history is **not** re-entered at New In or anywhere downstream; downstream screens read the same records. |
| DUE-R-42 | A **new MOT test can be appended** later, recording date, mileage, result, expiry, and the test station, with actor and timestamp. |
| DUE-R-43 | An appended test never overwrites a lookup-sourced test; both coexist, distinguished by source (`LOOKUP` vs `MANUAL`). |
| DUE-R-44 | The vehicle's `mot_expiry` is derived from the **most recent** test record, not typed separately, so it cannot disagree with the history. |
| DUE-R-45 | Mileage-anomaly and odometer-change flags are surfaced prominently rather than buried, because they affect both pricing and the customer declaration. |

**Judgement:** MOT is one of the few places where the lookup answer is a **legal record** rather than
marketing data. Two consequences follow: it must be retained even if the lookup payload is later
pruned, and an appended test needs an actor so "who said this car passed on this date" has an answer.

### 15.2 The purchase date, and why it is load-bearing (client-confirmed 2026-12-03)

> *"date of purchase the car from auction"*

`purchase_date` is captured here and is the **start of the capital clock**: the day the business began
holding cash in this car. It is not a bookkeeping nicety — the interval from purchase to sale-ready is the
headline efficiency number for the buying and preparation teams.

| ID | Rule |
|---|---|
| DUE-R-46 | A due-in records `purchase_date` — the date the car was bought, which may differ from the date it was entered into the system. |
| DUE-R-47 | `purchase_date` defaults to today but may be set earlier for a car entered late; it may never be in the future. |
| DUE-R-48 | It is carried onto the vehicle at promotion, unchanged, and is immutable thereafter except by audited amendment. |
| DUE-R-49 | The date entered matters more than the moment entered: a car bought on Friday and keyed on Monday still starts its clock on Friday. |

**Judgement:** systems routinely conflate *when the record was created* with *when the event happened*.
Here they differ by days — auction on Friday, paperwork on Monday — and using the record-creation timestamp
would quietly understate every delivery metric by a weekend.

## 16. Notes (confirmed)

The `Notes` tab is a chronological, attributed list: *"Created By Sadaan 24/11/2026 15:24:44 — driver
being racist, motorway has been made aware…"*, *"car will be rescheduled"*. Each note is timestamped
and deletable.

| ID | Rule |
|---|---|
| DUE-R-38 | Notes are append-only entries with author and timestamp; deletion is soft and audited. |
| DUE-R-39 | Notes are visible to anyone with `duein.view`; they may contain sensitive free text, so they are excluded from exports by default and redacted in audit. |

## 17. Data model (draft)

| Entity | Purpose |
|---|---|
| `purchase_due_ins` | One row per purchase: status, scheme, prices, funder, vendor, seller, promotion link |
| `due_in_fees` | Fee type, amount, VAT flag, computed VAT |
| `vehicle_lookups` | Provider payload, normalised VRM/VIN, fetched_at, cost — the 20p cache |
| `due_in_documents` | Invoice image, OCR result, confidence, accepted values |
| `due_in_collection` | Collection date, window, on-site drop-off, second address |
| `seller_bank_details` | Account name, sort code, account number — encrypted at rest |
| `funders`, `vendors` | Source and funding reference lists |

Contact shapes reuse `customers`/`suppliers` rather than adding a third contact table; confirmed at MS-R1.

## 18. Judgement: what matters, what does not

**Invest in:** fee/VAT arithmetic · the 20p lookup cache · OCR with review · the HPI/finance gate ·
seller bank details · collection scheduling · balance-due totals · atomic promotion to stock.

**Keep but simplify:** bid-win/reserve analysis (useful, secondary) · map distance (deprioritise) ·
44-logo make picker (replace with search).

**Drop:** the numeric colour key 1–9, the traffic-light dot, the "GB" plate badge — layout artefacts, not
business data.

**Move out:** the action row visible after promotion (Cash Income, Add PX, Passout Reset, MPI Reset, PDI
Reset, Assign Key No., Master Edit) belongs to stock, workshop and finance, not Due-In.

## 19. Permissions (draft)

| Capability | Grants |
|---|---|
| `duein.view` | Read due-in records and balances |
| `duein.create` | Create a due-in from VRM |
| `duein.edit` | Edit seller, fees and collection |
| `duein.lookup` | Trigger a **paid** VRM refresh |
| `duein.pay` | Mark a due-in paid |
| `duein.promote` | Add to stock and create the purchase invoice |
| `duein.cancel` | Cancel, including after payment |
| `duein.view_bank` | See seller sort code / account number |
| `duein.ocr_review` | Accept or correct OCR suggestions |

## 20. Open questions for the client

| ID | Question | Why it matters |
|---|---|---|
| OD-DUE-1 | Is the provider UKVD, and does one call return MOT and specs too? | Determines the cache and trustworthy fields |
| OD-DUE-2 | Is fee VAT always 20%, or per fee type? | The money rule |
| OD-DUE-3 | What exactly is the "Assured Fee"? | Naming and reporting |
| OD-DUE-4 | Does `Wallet` mean Cargem cash? What distinguishes LE Capital / Infinit? | Funder model, who is paid |
| OD-DUE-5 | When `On Finance` is Yes, may the purchase proceed and who settles it? | Legal gate |
| OD-DUE-6 | Is there an approval threshold on a payment amount? | Financial control |
| OD-DUE-7 | Are second address and Invoice To independent or always paired? | Data model |
| OD-DUE-8 | Who may cancel a paid due-in? | Permissions |
| OD-DUE-9 | Does promotion always create the purchase invoice, or can they differ? | Atomicity |
| OD-DUE-10 | Retention for the invoice image and OCR payload? | GDPR and storage |
| OD-DUE-11 | Confirmed on the annotated capture: every yellow field is marked mandatory. Which of these genuinely **blocks a save** versus merely warns? I propose hard-gating scheme, price, the three fees, grand total, buyer, seller name plus one contact, and the two tri-states; soft-gating negotiator, driver and bank details. | Save UX and the private-seller case |
| OD-DUE-12 | Is the 120-day funding period per funder or uniform? And does the 120 days start at funding drawdown or at collection? | The funding deadline and ageing report |
| OD-DUE-13 | Does `COMPLETED` mean collected, or collected and paid? | Status semantics and reporting |
| OD-DUE-14 | Can a `COMPLETED` due-in still be cancelled, or is promotion the only exit? | State model |

## 21. Edge cases

1. Bought, paid, then the seller withdraws — need cancel-after-paid with reversible money.
2. Same VRM entered twice by two buyers concurrently — block, do not merge.
3. OCR misreads £492 as £4,920 — the review step plus a fee-vs-total sanity check catches it; a fee that
   exceeds the grand total is refused.
4. Collection date passes with no collection — remains visible as overdue, alerts the buyer.
5. Funded purchase where the funder pays the seller directly — "Due to Seller" must still show the
   seller's entitlement while Cargem owes the funder.
6. Private seller with no email — SMS is the only channel; the flow must not require email.
7. HPI reveals outstanding finance — purchase must be blockable, with the reason recorded.
