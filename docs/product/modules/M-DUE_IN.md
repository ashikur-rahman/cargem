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
| Status | P1 | `DUE_IN` → `PAID` → promoted |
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

## 5. Business rules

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

## 6. VAT and money — the rule that must not be got wrong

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

## 7. The 20p VRM lookup — the biggest cost-control decision in the module

At 20p a call, a careless design spends real money on every screen open.

| ID | Requirement |
|---|---|
| DUE-R-13 | A lookup result is **persisted in full** against the normalised VRM with provider, timestamp, actor and cost incurred. |
| DUE-R-14 | Re-entering a previously looked-up VRM **reuses** the stored payload; no second provider call. |
| DUE-R-15 | A refresh is an explicit, permissioned action that shows the cost before confirming. |
| DUE-R-16 | The raw provider payload is retained so fields can be re-derived without paying again. |
| DUE-R-17 | Lookup spend is counted per month and surfaced, so the client sees what the integration costs. |
| DUE-R-18 | Where a VIN is known it is the durable key; a plate transfer must not trigger a paid re-lookup of the same car. |

## 8. OCR on the buying invoice

The client's stated purpose is **mistake prevention**, not convenience.

| ID | Requirement |
|---|---|
| DUE-R-19 | The invoice image is stored against the due-in and OCR extracts Buyers Fee, Transport Fee, Assured Fee and their VAT. |
| DUE-R-20 | Extraction returns a value **and a confidence**; low-confidence fields are highlighted for review. |
| DUE-R-21 | Extracted values are **suggestions**; nothing commits until the buyer confirms (ADR-034: AI never auto-commits). |
| DUE-R-22 | Each accepted or corrected value records its source (OCR vs manual), so systematic OCR error is detectable. |
| DUE-R-23 | The same pass attempts to extract the seller address and collection address, feeding those fields. |

## 9. State machine

```mermaid
stateDiagram-v2
    [*] --> DUE_IN : create from VRM
    DUE_IN --> PAID : Pay (guards pass)
    PAID --> DUE_IN : reverse payment (permissioned)
    PAID --> IN_STOCK : Add to Stock + Create Purchase Invoice (atomic)
    DUE_IN --> CANCELLED : cancel with reason
    PAID --> CANCELLED : cancel with reason
    IN_STOCK --> [*]
    CANCELLED --> [*]
```

## 10. Data model (draft)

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

## 11. Judgement: what matters, what does not

**Invest in:** fee/VAT arithmetic · the 20p lookup cache · OCR with review · the HPI/finance gate ·
seller bank details · collection scheduling · balance-due totals · atomic promotion to stock.

**Keep but simplify:** bid-win/reserve analysis (useful, secondary) · map distance (deprioritise) ·
44-logo make picker (replace with search).

**Drop:** the numeric colour key 1–9, the traffic-light dot, the "GB" plate badge — layout artefacts, not
business data.

**Move out:** the action row visible after promotion (Cash Income, Add PX, Passout Reset, MPI Reset, PDI
Reset, Assign Key No., Master Edit) belongs to stock, workshop and finance, not Due-In.

## 12. Permissions (draft)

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

## 13. Open questions for the client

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

## 14. Edge cases

1. Bought, paid, then the seller withdraws — need cancel-after-paid with reversible money.
2. Same VRM entered twice by two buyers concurrently — block, do not merge.
3. OCR misreads £492 as £4,920 — the review step plus a fee-vs-total sanity check catches it; a fee that
   exceeds the grand total is refused.
4. Collection date passes with no collection — remains visible as overdue, alerts the buyer.
5. Funded purchase where the funder pays the seller directly — "Due to Seller" must still show the
   seller's entitlement while Cargem owes the funder.
6. Private seller with no email — SMS is the only channel; the flow must not require email.
7. HPI reveals outstanding finance — purchase must be blockable, with the reason recorded.
