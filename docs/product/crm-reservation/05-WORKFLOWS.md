# Document 5 — Workflow Documentation

> **Companions:** [FSD](./02-FSD.md) · [TSD](./03-TSD.md) · [Database](./04-DATABASE-DESIGN.md) · [END_TO_END_FLOW](../END_TO_END_FLOW.md)
> All diagrams are Mermaid and editable in place. The whole-vehicle journey lives in
> [END_TO_END_FLOW](../END_TO_END_FLOW.md); these are the detail views of the sales and money stages.

---

## 1. New customer creation

```mermaid
flowchart TD
    A["Staff opens New Customer"] --> B["Enters name and first contact method"]
    B --> C{"Contact value<br/>already known?"}
    C -- "yes" --> D["Duplicate warning<br/>shows existing profile"]
    D --> E{"Staff decides"}
    E -- "use existing" --> F["Attach the lead to<br/>the existing customer"]
    E -- "genuinely new" --> G["Create with a<br/>recorded reason"]
    C -- "no" --> H["Create customer<br/>internal ID issued"]
    G --> H
    H --> I["Add further phones,<br/>emails, related persons"]
    I --> J["Customer profile ready"]
    F --> J
```

## 2. Existing customer identification

```mermaid
flowchart TD
    A["Phone or email typed"] --> B["Normalise the value"]
    B --> C["Indexed lookup on all<br/>customer contacts, historical included"]
    C --> D{"Match?"}
    D -- "none" --> E["Continue quietly"]
    D -- "exact" --> F["Show profile, matched field,<br/>recent leads and reservations"]
    D -- "possible,<br/>different customer" --> G["Show candidates,<br/>require verification"]
    G --> H{"Verified same person?"}
    H -- "yes" --> F
    H -- "no" --> E
    F --> I["Open existing or<br/>create a lead against it"]
```

## 3. Multiple contact management

```mermaid
flowchart LR
    A["Customer profile"] --> B["Contacts panel"]
    B --> C["Primary phone"]
    B --> D["Additional phones<br/>Add Another +"]
    B --> E["Primary email"]
    B --> F["Additional emails<br/>Add Another +"]
    B --> G["Related persons<br/>spouse, family, colleague"]
    G --> H["Linked separate<br/>customer record"]
    C & D & E & F --> I["All values searchable<br/>for duplicate detection"]
```

**One primary per type is enforced in the same transaction as the Add**, so a customer can never end up
with two primary phones and an ambiguous contact preference.

## 4. Lead creation

```mermaid
flowchart TD
    A["Enquiry arrives<br/>API, website, email, WhatsApp, phone"] --> B["Resolve customer<br/>duplicate check first"]
    B --> C{"Customer known?"}
    C -- "no" --> D["Create customer, then lead"]
    C -- "yes" --> E["Create lead against<br/>the existing customer"]
    E --> F{"Open lead for<br/>same vehicle?"}
    F -- "yes" --> G["Warn: repeat enquiry<br/>or follow-up"]
    G --> H{"Staff choice"}
    H -- "reopen" --> I["Continue the existing lead"]
    H -- "second lead" --> J["New lead,<br/>reason recorded"]
    F -- "no" --> K["New lead"]
    D & I & J & K --> L["Route by source weight"]
```

## 5. Vehicle selection

```mermaid
flowchart TD
    A["Sales user opens vehicle picker"] --> B["Query returns only<br/>READY_FOR_SALE and PUBLISHED"]
    B --> C{"Vehicle is New In?"}
    C -- "yes" --> D["Absent from the list"]
    C -- "no" --> E["Selectable"]
    D --> F["Direct request returns<br/>409 VEHICLE_NOT_SELLABLE<br/>naming the status"]
    E --> G["Retail price read<br/>server-side as a snapshot"]
```

## 6. Inventory status transition

```mermaid
stateDiagram-v2
    [*] --> NewIn
    NewIn --> ReadyForSale : readiness gate<br/>MPI + HC + repairs + valet + price
    NewIn --> ReadyForSale : authorised override<br/>approver + reason, marked in reports
    ReadyForSale --> Published : marketing enters the advertising date
    Published --> Reserved : primary reservation
    ReadyForSale --> Reserved : primary reservation
    Reserved --> Published : release
    Reserved --> Sold : sale
    Published --> Sold : sale
    Reserved --> Published : primary expires or cancels
    Sold --> Delivered
```

**Publication requires readiness plus the advertising date.** The override is the only path by which an
unprepared car reaches the market, and it is attributed and reported (`BD-007`).

## 7. Reservation creation

```mermaid
sequenceDiagram
    participant S as Sales rep
    participant API as Reservation service
    participant DB as PostgreSQL
    participant P as Payment provider

    S->>API: POST /reservations (kind, customer, payer, expiry)
    API->>DB: SELECT vehicle FOR UPDATE
    DB-->>API: status READY_FOR_SALE or PUBLISHED
    API->>DB: count active PRIMARY reservations
    alt no primary
        API->>DB: insert reservation hold_rank=PRIMARY
        API->>DB: vehicle RESERVED, resume_status kept
    else primary exists
        API->>API: require allowSecondary
        API->>DB: insert reservation hold_rank=SECONDARY
        Note over API: vehicle status untouched
    end
    API->>DB: insert payment_transactions DEPOSIT PENDING
    API->>P: charge with idempotency key
    P-->>API: settled, provider reference
    API->>DB: deposit SETTLED
    API-->>S: 201 with reservation and deposit
```

## 8. Deposit collection

```mermaid
flowchart TD
    A["Reservation created"] --> B["Deposit row PENDING"]
    B --> C["Provider charge<br/>idempotency key"]
    C --> D{"Provider outcome"}
    D -- "settled" --> E["SETTLED, provider reference stored"]
    D -- "declined" --> F["FAILED, reason recorded"]
    D -- "timeout" --> G["Stays PENDING,<br/>reconcile later"]
    E --> H["Reservation shows Deposit Paid"]
    F --> I["Reservation stays Awaiting Deposit"]
    G --> J["Reconciliation worklist"]
```

## 9. Multiple reservations against one vehicle

```mermaid
flowchart TD
    A["Vehicle: one PRIMARY holder"] --> B["Customer B reserves"]
    B --> C["Created as SECONDARY<br/>own deposit, own reference"]
    C --> D["Customer C reserves"]
    D --> E["Also SECONDARY"]
    A --> F["Vehicle profile lists<br/>all reservations with rank"]
    E --> F
    F --> G["One primary guarantees<br/>first claim"]
```

## 10. Wife reserves, husband purchases

```mermaid
flowchart TD
    A["Wife reserves"] --> B["Reservation owner: wife"]
    B --> C["Deposit payer: wife"]
    C --> D["Vehicle held"]
    D --> E["Husband arrives and buys"]
    E --> F["Husband's own customer record located"]
    F --> G{"Dealership decision"}
    G -- "reservation still hers,<br/>deal is his" --> H["LINK to the sale"]
    G -- "ownership formally moves" --> I["TRANSFER with approval"]
    H --> J["Owner wife, payer wife,<br/>purchaser husband"]
    I --> K["Owner husband, payer wife<br/>history preserved"]
    J & K --> L["Deal completes"]
```

**Money does not move in either path.** The refund recipient stays the wife unless a separate, explicit
payer change is made.

## 11. Reservation transfer

```mermaid
sequenceDiagram
    participant M as Sales manager
    participant API as Reservation service
    participant DB as PostgreSQL
    M->>API: POST /reservations/{id}/transfer
    API->>API: permission reservation.transfer
    API->>DB: load reservation FOR UPDATE
    API->>DB: insert reservation_shifts OWNERSHIP_TRANSFERRED
    API->>DB: reserved_customer_id := new customer
    Note over API: deposit_payer_id unchanged
    API->>DB: audit RESERVATION_TRANSFERRED
    API-->>M: 200 with shift history
```

## 12. Vehicle sale

```mermaid
sequenceDiagram
    participant S as Sales rep
    participant API as Sale service
    participant DB as PostgreSQL
    S->>API: POST /sales
    API->>DB: lock vehicle, lock reservation
    API->>DB: verify reservation ownership or cancel in the same transaction
    API->>DB: base price read server-side, snapshot stored
    API->>DB: insert sale, landed cost snapshot
    API->>DB: vehicle SOLD
    API->>DB: reservation COMPLETED
    API->>DB: list other reservations on the vehicle
    API-->>S: sale plus reservations needing assessment
```

## 13. Automatic refund assessment

```mermaid
flowchart TD
    A["Sale committed"] --> B["Find other reservations<br/>on the same vehicle"]
    B --> C["For each, assess against policy"]
    C --> D{"Classification"}
    D -- "linked to this deal" --> E["Nothing owed, close cleanly"]
    D -- "cancellable, refundable" --> F["Refund task ELIGIBLE"]
    D -- "cancellable, not refundable" --> G["Cancel, no refund,<br/>reason recorded"]
    D -- "unclear" --> H["PENDING_ASSESSMENT<br/>for a human"]
    F --> I["Approval queue"]
    E & G & H --> J["Evidence recorded"]
```

**Assessment proposes; it never pays.** Nothing is refunded on the strength of a rule alone (`FR-RSV-047`).

## 14. Refund processing

```mermaid
stateDiagram-v2
    [*] --> Assessed
    Assessed --> Approved : finance approves
    Assessed --> NotEligible : policy excludes
    Approved --> Submitted : idempotent submission
    Submitted --> Confirmed : provider confirms
    Submitted --> Failed : provider rejects
    Submitted --> Submitted : timeout, reconcile
    Failed --> Submitted : retry, new attempt
    Confirmed --> [*]
    NotEligible --> [*]
```

**Never `Assessed → Confirmed`.** A refund marked successful without provider confirmation is the exact
failure `BRL-014` exists to prevent.

## 15. Customer and vehicle history

```mermaid
flowchart LR
    subgraph CUST["Customer profile"]
        A["Leads"]
        B["Vehicles of interest"]
        C["Reservations owned"]
        D["Reservations linked"]
        E["Payments and refunds"]
        F["Deals"]
        G["Communications"]
    end
    subgraph VEH["Vehicle profile"]
        H["Inventory and status history"]
        I["Price and marketing history"]
        J["Reservations with rank"]
        K["Original reservers"]
        L["Linked purchasers"]
        M["Deposits and refunds"]
        N["Deals and sale"]
    end
    C & D -.->|same rows| J & K
    E -.->|same rows| M
    F -.->|same rows| N
```

Both views are **projections over the same tables**. Nothing is copied, so the two histories cannot drift
apart (`FR-RSV-075`).
