# Cargem — End-to-End Operational Flow (living document)

> **Owner:** Technical Lead
> **Purpose:** the single picture of how a vehicle moves through the business and the system, for the
> client and the delivery team.
> **Status:** Living document — **update this at the end of every module walkthrough**
> **Version:** 1.42 · **Last updated:** 2026-12-31
> **Related:** [M-DUE_IN](modules/M-DUE_IN.md) · [M-NEW_IN](modules/M-NEW_IN.md) · [M-LOGISTICS](modules/M-LOGISTICS.md) · [M-JOBS](modules/M-JOBS.md) · [M-MOBILE](modules/M-MOBILE.md) · [M-METRICS](modules/M-METRICS.md) · [M-BOOKING](modules/M-BOOKING.md) · [M-CRM](modules/M-CRM.md) · [M-PAYMENT](modules/M-PAYMENT.md) · [PRODUCT_REQUIREMENTS](PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX](../engineering/PARITY_MATRIX.md)

---

## 0. Tenancy and site context

Every stage below happens **inside one dealership (tenant)** and **at one site**. Both are context, not
stages — they do not appear as boxes, because no vehicle ever waits for either.

| Context | Meaning | Reference |
|---|---|---|
| **Tenant** | The dealership. Its data is invisible to every other dealership. | [MULTI_TENANCY](../architecture/MULTI_TENANCY.md), ADR-045 |
| **Site** | Where the car physically is: Rainham, Beckton, Canning Town, Thames. Sites are data and can be added. | [SITES_AND_OPERATIONS](../architecture/SITES_AND_OPERATIONS.md), ADR-046 |

**One addition to the diagram:** a **transfer** between sites, from [SITES_AND_OPERATIONS](../architecture/SITES_AND_OPERATIONS.md) §4 and marked *TR* on the
arrow between stages 17 and 18. Everything else in the flow is unchanged.

## 1. The whole flow on one page

```mermaid
flowchart TD
    START["Auction or private purchase"] --> DUEIN

    subgraph SDUE["DUE-IN — purchase intake (entry point)"]
        DUEIN["Identify vehicle<br/>VRM lookup 20p, payload reused"]
        DEAL["Capture the deal<br/>price, fees, VAT flags per fee"]
        SELLER["Seller, collection and bank details"]
        HPI{"HPI clear and<br/>finance settled?"}
        PAY["Pay seller<br/>paid flag set"]
        DUEIN --> DEAL --> SELLER --> HPI
        HPI -- "no" --> DUEIN
        HPI -- "yes" --> PAY
    end

    PAY --> PROMOTE

    subgraph SPROMOTE["PROMOTION — one atomic action"]
        PROMOTE["Add to Stock and<br/>Create Purchase Invoice"]
        VEH["Vehicle record<br/>status New In"]
        INV["Purchase invoice<br/>fees become cost rows"]
        VAL["Default Valeting task"]
        PROMOTE --> VEH
        PROMOTE --> INV
        PROMOTE --> VAL
    end

    VEH --> TRANSIT

    subgraph SNEWIN["NEW IN — not yet ready for sale"]
        TRANSIT["In transit<br/>purchased, not delivered"]
        ARRIVE["Arrives Beckton<br/>Auction In records date and location"]
        ADMIN["Admin paperwork<br/>Vehicle Data Entry Completed"]
        DOCS["Docs Log<br/>purchase document pack"]
        MPI["MPI<br/>48 working hours, tablet only"]
        HC["Health check<br/>ramp, tablet only"]
        FAULT["Service man writes fault notes<br/>in the vehicle log"]
        SIGN["Workshop manager creates tasks<br/>Service or Workshop Manager signs off"]
        PARTS["Workshop manager orders parts"]
        ARRIVED{"All parts<br/>arrived?"}
        WORK["Workshop completes every task<br/>in one visit"]
        VALET["Valeting and<br/>final preparation"]
        PRICE["Pricing and approval"]
        READY{"Ready?<br/>MPI + HC + all tasks"}
        ONSITE["Ready for stock<br/>on-site date set"]
        OVERRIDE["Override by authorised manager<br/>reason recorded, vehicle marked"]
        TRANSIT --> ARRIVE --> ADMIN --> DOCS --> MPI --> HC --> FAULT --> SIGN --> PARTS --> ARRIVED
        ARRIVED -- "no, awaiting parts" --> PARTS
        ARRIVED -- "yes" --> WORK
        WORK --> VALET --> PRICE --> READY
        READY -- "yes" --> ONSITE
        READY -- "no, exceptional" --> OVERRIDE
        OVERRIDE --> ONSITE
    end

    ONSITE --> INSTOCK

    subgraph SCRM["CRM — leads and customers"]
        LSRC["Lead arrives<br/>Email to sales@cargem.co.uk (6 sources)<br/>AutoTrader deals via the lead API gateway + email, phone, walk-in"]
        LMATCH["Matched to vehicle and customer<br/>routed by source weight"]
        LMSG["Conversation stored<br/>AI summary and likelihood, advisory"]
        LBOARD["Lead board<br/>each stage asks for its details:<br/>contact, deposit, viewing, handover"]
        VIEWING["Viewing booking<br/>no hold, several per car, in the diary"]
        LSRC --> LMATCH --> LMSG --> LBOARD
        LBOARD --> BOOK
        LBOARD --> VIEWING
    end

    subgraph SSALES["STOCK — saleable"]
        INSTOCK["In Stock at Rainham<br/>available for sale"]
        BOOK["Reservation booking<br/>deposit taken, held 2 days"]
        VIEW["Viewing and test drive<br/>Deal Builder quote"]
        PX["Part exchange<br/>provisional STC value"]
        RESERVE["Reserved<br/>held 2 days"]
        SOLD["Sold"]
        DELIVER["Delivery and handover"]
        INSTOCK --> BOOK --> RESERVE
        VIEWING --> VIEW
        BOOK --> VIEW
        VIEW --> PX
        PX --> SOLD
        VIEW --> SOLD
        RESERVE --> SOLD --> DELIVER
        SOLD -.-> SETTLE
    end

    subgraph SPX["PART EXCHANGE — may become stock"]
        PXVAL["VRM lookup, condition form<br/>STC provisional"]
        PXFINAL["Physical inspection<br/>final value"]
        PXVAL --> PXFINAL
        PXFINAL --> PXDEST["Into stock, against the deal,<br/>purchase, or SOR"]
    end

    subgraph SFUND["FUNDED STOCK — the 120-day clock"]
        FUND["Vehicle funded by a third party<br/>deadline = start + 120 days"]
        SETTLE["Settlement queue<br/>highest priority in Due-In"]
        WARN["Unsold, approaching the deadline<br/>warning in the same list"]
        FUND --> SETTLE
        FUND --> WARN
        WARN -. "sold in time<br/>then settle" .-> SETTLE
    end

    FUND -.-> PROMOTE

    subgraph SDOC["CUSTOMER DOCUMENTS — stage 27, alongside the sale"]
        IDD["IDD sent by secure link<br/>customer acknowledges: credit-check consent"]
        FINAPP["Finance application<br/>blocked until IDD acknowledged"]
        DOCS["Receipts and confirmations<br/>signed online, filed on the profile"]
        UPL["Licence and proof of address<br/>uploaded, reviewed, verified"]
        IDD --> FINAPP
    end

    VIEW -.-> IDD
    RESERVE -.-> DOCS
    BOOK -.-> UPL

    PX -.-> PXVAL
    PXDEST -.-> INSTOCK

    subgraph SLOG["LOGISTICS — jobs and moves between sites"]
        SITES["Beckton intake<br/>Canning Town / Prep Centre workshop<br/>Rainham sales<br/>Thames overflow storage"]
        JOB["Job: one car, delivery or pickup<br/>driver assigned or later"]
        DRIVE["Driver runs the job<br/>start, leave yard, arrive"]
        APPRAISE["Arrival appraisal<br/>accepted, issues, or rejected"]
        YARD["Yard position<br/>row and section, with history"]
        SITES --- JOB
        JOB --> DRIVE --> APPRAISE --> YARD
    end

    subgraph SAUTO["AUTOMATIC JOBS — a deadline creates a move"]
        TRIG1["Viewing or reservation booked<br/>car must be at Rainham by the day before"]
        TRIG2["All parts arrived<br/>car may now go to the workshop"]
        TRIG3["MOT or photography booked"]
        AUTOJOB["Job created with a reason<br/>and a derived due time"]
        RISK["At risk, then overdue<br/>escalates to the controller"]
        TRIG1 --> AUTOJOB
        TRIG2 --> AUTOJOB
        TRIG3 --> AUTOJOB
        AUTOJOB --> RISK
    end

    AUTOJOB -.-> JOB
    VIEWING -.-> TRIG1
    RESERVE -.-> TRIG1

    TRANSIT -.-> JOB
    WORK -.-> JOB
    INSTOCK -.-> JOB
    LBOARD -. "handover day and time<br/>in the diary" .-> DELIVER
```

**Reading the diagram.** The vertical path is one vehicle's life. The dotted links to LOGISTICS mean the
same four sites are involved at several stages — not that logistics happens once, at the end.

## 2. Stage reference

| # | Stage | Module | Enters when | Leaves when | Key records | Status after |
|---|---|---|---|---|---|---|
| 1 | Identify vehicle | Due-In | A car is bought | VRM and lookup data captured | Vehicle lookup payload, MOT history, **purchase date** | `DUE_IN` |
| 2 | Capture the deal | Due-In | Vehicle identified | Price, fees and VAT flags complete | Fee lines with VAT flags, computed grand total | `DUE_IN` |
| 3 | Seller and collection | Due-In | Deal captured | Bank details and collection set | Seller contact, collection, bank details | `DUE_IN` or `BOOKED` |
| 4 | Pay seller | Due-In | HPI clear, finance settled, details complete | Payment recorded | Paid flag with actor and time | unchanged (`DUE_IN`/`BOOKED`) |
| 5 | Promote to stock | Due-In → New In | Vehicle is paid | Atomic transaction commits | Vehicle, purchase invoice, Valeting task | `New In` |
| 6 | In transit | New In / Logistics | Vehicle promoted | Vehicle physically arrives | Movement record, expected arrival | `New In` |
| 7 | Arrival at Beckton | New In | Vehicle lands | `Auction In` recorded | Arrived on Forecourt date, location | `New In` |
| 8 | Admin paperwork | New In | Vehicle on site | Vehicle Data Entry Completed | Paperwork fields, attributed stamp | `New In` |
| 9 | Docs Log | New In | Vehicle on site | Pack captured | Documents, service history, V5C, missing-document gaps | `New In` |
| 10 | MPI | New In | Vehicle at Beckton | Inspection completed on tablet | Inspection record, line items, tyre map | `New In` (MPI done) |
| 11 | Health check | New In | Vehicle at Prep Centre | Completed on tablet | Health check record and priority | `New In` (HC done) |
| 12 | Fault notes and task creation | New In | Health check complete | Tasks created and the list signed off | Service man's fault notes; workshop manager's tasks referencing them; sign-off by either manager | `New In` |
| 13 | Parts ordering | New In / Workshop | Task list signed off | Every part received or not needed | Part lines per task with states, parts-arrived log | `New In` |
| 14 | Workshop visit | New In / Workshop | Parts gate passed | All signed-off tasks complete | Task completions, labour and part costs | `New In` |
| 15 | Valeting | New In | Repairs finished | Valet complete | Valeting task completed | `New In` |
| 16 | Pricing and approval | New In | Car is clean | Price and minimum set | Selling price, minimum, price history | `New In` |
| 17 | Ready for stock | New In | MPI + HC + all tasks done | Readiness derived, or overridden by an authorised manager | **On-site date** set automatically; override reason and approver if used | Ready, or `Ready (overridden)` |
| 18 | Move to Rainham | Logistics | Priced and ready | Arrival recorded | Movement, location | `In Stock` |
| 18a | **Transfer between sites** *(TR)* | Logistics | A move between sites is needed — workshop, storage, or sales | Approved, collected and received | `vehicle_transfers` record plus the movement job; **never** a new vehicle or purchase | unchanged |
| 19 | Available for sale | Stock | At Rainham | Customer interest | Listing, leads | `In Stock` |
| 19a | **Lead intake** *(CRM)* | CRM | Vehicle is live, or an enquiry arrives — email to `sales@cargem.co.uk`, the Auto Trader API, phone or walk-in | Lead captured, matched to vehicle and customer, routed by source weight. **2026-12-21 (`ADR-135`):** a known customer with an open lead gets the enquiry on that lead (source, registration, message), never a second lead; after a win or a loss the next enquiry is a new lead on the same profile, showing the earlier ones. **2026-12-28 (`ADR-145`):** moving the lead into Commu. Started records how the customer was contacted, and into Reserved / Deposit what was paid and how; a Sales Manager corrects a mistyped deposit with a reason (`ADR-146`) or takes one off (`ADR-162`). **2026-12-31 (`ADR-163`):** a lead a manager hid is back on the board when its customer gets in touch. **2026-12-31 (`ADR-170`):** WhatsApp from a number no customer has becomes a lead only when a Sales Manager, Sales Controller or System Admin says so | `leads` record, intake record with **source and channel**, customer profile, conversation store, AI summary | unchanged |
| 19a-i | **Email intake** *(ACQ)* | CRM / Integration | A provider email lands in `sales@cargem.co.uk` | Source resolved, message archived, parser applied. **2026-12-21 (`ADR-136`):** a ClickDealer reservation email (the customer paid online) also records the reservation on its lead, which moves forward to Reserved / Deposit; the other open leads on that registration are told | Intake item, raw message and attachments, **source ≠ channel**, parser result; lead reservation (registration, amount, date) | unchanged |
| 19a-ii | **Auto Trader dual channel** *(ACQ)* | CRM / Integration | The same enquiry arrives by API **and** email | One lead exists; the second is recorded as a duplicate | Duplicate link on the intake item | unchanged |
| 19a-iii | **Third-party push** *(API)* | CRM / Integration | A partner posts to `/api/v1/integration/leads` | API key authenticated, idempotency checked, customer matched | Intake record, customer, lead, initial message; `cgk_test_` stays in sandbox | unchanged |
| 19a-iv | **Marketplace API pull** *(API)* | CRM / Integration | The lead API gateway fetches a provider's records (Autotrader deals, every 5 minutes or on Poll now; `ADR-132`) | Each version archived once; the first becomes a lead by the same capture rule, later versions are noted on that lead only | Ingestion record (channel API), customer, lead, Marketplace message; sandbox records make sandbox leads | unchanged |
| 19b | **Lost lead returns** *(CRM)* | CRM | A lost customer re-engages | A **new** lead is created against the same customer | New lead linked to the customer; the lost lead and its details remain in the timeline | unchanged |
| 20 | Booking | CRM / Booking | Enquiry becomes an appointment | Date, time and kind chosen. **2026-12-21 (`ADR-137`):** booked in the **Schedule** dialog (meeting, test drive, follow-up call, vehicle handover, task) from the lead or the customer; every booking shows in the shared **Diary**, where reception marks the customer arrived and the salesperson is alerted. **2026-12-28 (`ADR-145`):** moving a lead into Viewing asks for the day and time and books it there | **Viewing** (no hold) or **reservation** (deposit, 2-day hold) | `In Stock` or `Reserved` |
| 20a | **Multiple reservations** *(RSV)* | CRM / Sales | Another customer wants to hold the same car | A **dated queue** forms; position 1 holds the car, the rest wait | `vehicle_reservations` with `queue_position`; deposit per position | unchanged |
| 20a-i | **First declines, queue advances** *(RSV)* | CRM / Finance | The holder is not interested | Position 2 is promoted with a **fresh 2-day window**; the released £99 is refunded in full via Stripe; the rest are told a rep will call | queue recompacted, refund transaction, notifications | unchanged |
| 20a-ii | **Manager reorders the queue** *(RSV)* | CRM | A manager decides the order should change | Order changes with actor, previous order, reason and timestamp | queue history entry; affected customers informed | unchanged |
| 20b | **Reservation by another person** *(RSV)* | Sales | A deposit exists but a different person is buying | Linked to the deal, or ownership transferred with approval | `reservation_shifts`; payer unchanged | unchanged |
| 20c | **Deposit confirmed** *(PAY)* | Sales / Finance | The customer calls to proceed | A further **£401** paid, total £500; **order form generated and emailed**; vehicle → `DEPOSIT` (timing per `BD-011`) | second payment transaction; generated document; status change | `DEPOSIT` |
| 21 | Viewing and quotes | Stock / Sales | Customer attends | Deal agreed | Diary entry, Deal Builder quote, sale conversion | `In Stock` or `Reserved` |
| 22 | Part exchange | Booking / PX | Customer offers a trade-in | Final value agreed | PX record, STC and final values, condition form; **the PX query outlives the booking** | unchanged |
| 22a | **PX query list** *(PX)* | Sales | Always available | Month and outcome reviewed | Every PX ever taken, grouped by month, showing the traded-in car's outcome | unchanged |
| 23 | Reserved | Stock / Sales | Deposit or booking | Sale or release | Reservation, deposit, expiry | `Reserved` |
| 24 | Sold | Stock / Sales | Deal signed | Delivered | Sale, frozen cost and price snapshots; **funded car enters the Due-In settlement queue at top priority** | `Sold` |
| 24a | **Other reservations assessed** *(RSV)* | Sales / Finance | One customer bought the car | Every other reservation classified; eligible deposits become refund tasks | `refunds`; provider confirmation required | unchanged |
| 24b | **Settle the balance** *(PAY)* | Sales / Finance | Deal agreed | Balance due reaches zero | Cash and bank transfer payments; PX, discount and the £99 each deducted as lines | unchanged |
| 24c | **Invoice issued** *(PAY)* | Finance | **Balance is zero** | Invoice created, immutable | Invoice, tax point date, the transactions that settled it | unchanged |
| 25 | Delivered | Stock / Sales | Handover complete | — | Delivery record, document pack locked | `Delivered` |
| 26 | **Handover preparation** *(CRM, workshop)* — between 23 and 25 in time | CRM / Workshop | Deposit paid; the lead is in **Handover** (`ADR-112`). **2026-12-28 (`ADR-145`):** moving it there asks for the day and time and books the handover in the diary | Car washed and final inspection done; the customer collects | Lead in Handover; workshop wash and final-inspection tasks (**workshop not built**) | `Reserved` |
| 25a | **After-sales and re-engagement** *(CRM)* | CRM | Vehicle delivered | The customer re-enters at 19b, or the record closes | Follow-up nudges, lost-lead stock matching, full timeline | unchanged |
| 27 | **Credit-check consent (IDD) and customer documents** *(DOC)* — alongside 19a–24 in time | Sales | Customer wants finance, or a document is due (reservation, deposit, collection) | IDD acknowledged; documents signed; uploads verified | IDD issued from a template and acknowledged by link with IP and time (**not finance approval**); finance application tracker gated on it; documents signed online; licence and proof of address uploaded and verified; all on the customer profile ([M-CUSTOMER-DOCUMENTS](modules/M-CUSTOMER-DOCUMENTS.md), `ADR-120…124`) | unchanged |
| — | **Admin metrics board** *(MET)* | Dashboard | Always available | Period chosen | Washes, cash recorded, Due-In, cars sold and value, stock ageing, refunds failed — each drillable to its rows | unchanged |

**The board is not a stage.** It reads every stage rather than sitting between two of them, which is why it
carries no number. Its definitions live in [M-METRICS](modules/M-METRICS.md).

**The lead's Invoices tab is not stage 24c.** It is a **provisional payment summary** (`ADR-090`) — customer,
VRM, typed price, deposit and due, generated to PDF — and it never satisfies the zero-balance gate. Stage 24c
remains the only statutory invoice (`ADR-077`).

## 2a. Who sees what, on which device

| Role | Web | Driver app | Workshop app |
|---|---|---|---|
| Sales, manager, controller | Leads, reservations, deals | — | — |
| Driver | Nearest-equivalent job list | **Jobs, events, offline queue** | — |
| Technician | Full vehicle record | — | **Tasks, parts readiness, MPI, health check** |
| Marketing | Price, publication, metrics | — | — |
| Finance | Deposits, refunds, settlements | — | — |
| Admin | Everything permitted, plus the metrics board | — | — |

Both apps consume the same API and the same capabilities (`ADR-057`); there is no mobile-only permission.

## 3. The four sites and what happens at each

```mermaid
flowchart LR
    AUCTION["Auction /<br/>private purchase"] --> BECKTON
    BECKTON["BECKTON<br/>intake, admin, MPI"]
    THAMES["THAMES<br/>overflow storage only<br/>no work done"]
    PREP["CANNING TOWN<br/>Prep Centre<br/>workshop, health check"]
    RAINHAM["RAINHAM<br/>sales centre<br/>prepared and priced"]
    MOTSTOP["MOT station"]

    BECKTON -- "overflow when full" --> THAMES
    THAMES -- "space frees up" --> BECKTON
    BECKTON -- "workshop work" --> PREP
    THAMES -- "workshop work" --> PREP
    PREP -- "prepared" --> RAINHAM
    BECKTON -- "prepared, no workshop needed" --> RAINHAM
    RAINHAM -- "MOT due" --> MOTSTOP
    MOTSTOP -- "return" --> RAINHAM
```

| Site | Role | Every car? | What happens | Why it matters to the flow |
|---|---|---|---|---|
| **Beckton** | Intake | **Always** — every car lands here first | Admin paperwork, Docs Log, MPI | The clock starts here: MPI has 48 working hours from arrival |
| **Canning Town / Prep Centre** | Workshop | Only if work is needed | Health check, repairs, parts, bodywork | A car here is being worked on; time is productive |
| **Rainham** | Sales | Always, once prepared | Saleable stock, viewings, handover | A car here is available to sell |
| **Thames** | Overflow | Only when Beckton is full | Nothing — storage | A car here is ageing and costing money while producing nothing |

## 4. Status layers — five separate things that look like "status"

The system deliberately keeps these apart. Mixing them is the most common way a dealership system becomes
unreportable.

| Layer | Values | Applies to | Changed by |
|---|---|---|---|
| **Due-In status** | `DUE_IN`, `BOOKED`, `DELAYED`, `COMPLETED`, `CANCELLED` | the purchase record | Due-In actions |
| **Paid** | true / false — *not a status* | the purchase record | Pay action |
| **Logistics status** | `Priority`, `Next`, `Handover`, `Delivery`, `Viewing`, `In Que` | movement priority | driver or dispatcher |
| **Vehicle lifecycle status** | `New In`, `In Stock`, `Reserved`, `DEPOSIT`, `Sold`, `Delivered`, plus the balance of the recorded enum | the vehicle | lifecycle commands only |
| **Inspection** | MPI done / not; health check pending / done | the vehicle | tablet workflow only |

**Rule of thumb for readers of this document:** a car can be `In Stock` *and* `Priority`, or `Reserved`
*and* `Viewing`. Those are not contradictions; they are different questions.

The working names in this table are **labels**, not enum values. The authoritative mapping from the six
labels staff use (`New In`, `Due In`, `On Stock`, `Reserve`, `Sold`, `Archived`) to the enum is in
[WORKFLOWS §2.2](./WORKFLOWS.md). **`Report` is not a status** — it is a cross-module reporting capability
(`ADR-080`).

## 5. What is specified today, and what is not

| Area | Specification | State |
|---|---|---|
| Due-In (stages 1–5) | [M-DUE_IN](modules/M-DUE_IN.md) | Walkthrough complete |
| New In (stages 6–17) | [M-NEW_IN](modules/M-NEW_IN.md) | Walkthrough in progress |
| Logistics (site movement, jobs) | [M-LOGISTICS](modules/M-LOGISTICS.md) | Walkthrough in progress |
| **Booking, diary, part exchange** | [M-BOOKING](modules/M-BOOKING.md) | Walkthrough complete |
| **CRM, leads and routing** | [M-CRM](modules/M-CRM.md) | Walkthrough complete — booking amended to two kinds |
| **Assignment history, 48-hour review, customer origin** | [DECISIONS](../engineering/DECISIONS.md) `ADR-116…118`, [MANAGEMENT_DECISIONS](../engineering/MANAGEMENT_DECISIONS.md) `MD-07`, `MD-15` | **Built 2026-12-17**, tested (automated, incl. browser); invoicing by customer and vehicle-based routing recorded, not built |
| **Lead board: targets, order and what each stage asks for** | [M-LEAD-LIFECYCLE](modules/M-LEAD-LIFECYCLE.md) `LEAD-R-36…42`, [DECISIONS](../engineering/DECISIONS.md) `ADR-142…146` | **Implemented and tested 2026-12-28** (automated, incl. browser). A deposit is not required before Won (`MD-16`), and there is no viewing report (`MD-20`) |
| **Lead acquisition — email first** | [M-LEAD-ACQUISITION](modules/M-LEAD-ACQUISITION.md), [M-INTEGRATION](modules/M-INTEGRATION.md) §4 | Specified 2026-12-10 — only Auto Trader has an API; six sources email `sales@cargem.co.uk` (`ADR-091`). Parsers **blocked on one real message per source** (`Q-065`) |
| **Lead API gateway (marketplace APIs)** | [M-INTEGRATION](modules/M-INTEGRATION.md) §4b, `ADR-132` | **Implemented and tested (automated) 2026-12-21** for G1 (core) and G2 (Autotrader polling); demonstrated against a fake Autotrader and authenticated against the Autotrader sandbox, which had no deals yet. CarGurus push, webhooks and write-back not built |
| **Customer identity, timeline, follow-up, lost matching** | [M-CRM-ENGAGEMENT](modules/M-CRM-ENGAGEMENT.md) | Specified 2026-12-10 — not built |
| **Workflow review — OCR, transport, WIP, reporting, AI** | [WORKFLOW_REVIEW_2026-12-10](../engineering/WORKFLOW_REVIEW_2026-12-10.md) | **Proposal — not approved.** WIP basis open (`Q-045`); no stage changed by it |
| **Automatic jobs** | [M-JOBS](modules/M-JOBS.md) | Specified — triggers, de-duplication, escalation |
| **Mobile apps** | [M-MOBILE](modules/M-MOBILE.md) | Specified — driver and workshop apps |
| **Admin metrics** | [M-METRICS](modules/M-METRICS.md) | Specified — metric catalogue and board |
| **Deal settlement and invoice** | [M-PAYMENT](modules/M-PAYMENT.md) | Specified — deduction stack, zero-balance gate |
| **Existing logistics application** | [EXISTING_LOGISTICS_APP](../legacy/EXISTING_LOGISTICS_APP.md) | **Already working — a parity target, not a design** |
| Stock / sales (stages 18–25) | partly covered by Booking and CRM; deal/sale detail not yet walked through | **In progress** |
| Workshop detail (job cards, parts) | not yet walked through | **Not specified** |
| Finance, commissions, part-exchange | not yet walked through | **Not specified** |
| **Customer documents, IDD consent, templates, uploads** | [M-CUSTOMER-DOCUMENTS](modules/M-CUSTOMER-DOCUMENTS.md), [M-DOCUMENTS](modules/M-DOCUMENTS.md) | **Implemented and tested (automated) 2026-12-17**, Phases 1–4: templates, IDD acknowledge or sign, other documents issued and signed, daily expiry, the profile document centre, document requests, customer uploads and staff review (`ADR-123`, `ADR-124` decided). Not yet demonstrated to the client |
| AI document search | not yet walked through | **Not specified** |
| HR | not yet walked through | **Not specified** |
| Payroll | deferred | Out of this phase |

## 6. Where the flow is genuinely uncertain

These are recorded as open decisions, not glossed over, because each one could change the shape of the
diagram above.

| Ref | Uncertainty | Effect on this flow |
|---|---|---|
| `OD-NEWIN-1` | The real vehicle status list and order — does `In Stock` mean "available" or "prepared"? | Boxes 17–19 could collapse or gain a step |
| `OD-NEWIN-10` | Do MPI and health check run in sequence or in parallel? | Stage 10→11 could become two parallel branches |
| `OD-LOG-5` | Is Thames ever worked on? | If yes, Thames becomes a working site in §3, not storage |
| `OD-LOG-7` | Can a car with open repair tasks move to Rainham? | Decides whether stage 15 is a hard gate |
| `OD-LOG-1` | Is geo-fenced tracking in this phase? | Decides whether stages 6 and 18 update themselves |
| `OD-DUE-5` | May a purchase proceed with outstanding finance? | Decides whether stage 4 can be reached at all |
| `Q-045` | Is WIP valued at **committed** cost, **incurred** cost, or both? | Adds a read-only WIP report around stages 13–14. It must **not** add cost rows before they are incurred, or landed cost and every margin figure inflate |
| `OD-LOGAPP-3` | **Does the new platform replace the existing logistics application, integrate with it, or leave it alone?** | Changes the logistics scope by a large multiple |

## 6a. The two anchor dates

Two dates bracket the whole intake, and every day between them is cash tied up in a car that cannot be
sold. Both are **derived, never typed**.

```mermaid
flowchart LR
    BUY["Purchase date<br/>set at Due-In<br/>auction or seller"] --> GAP["days tied up<br/>the capital clock"]
    GAP --> ONSITE["On-site date<br/>set automatically when<br/>MPI + health check + all tasks done"]
```

| Date | Set at | Definition | Used for |
|---|---|---|---|
| **Purchase date** | Due-In (stage 1) | The day the car was bought — may predate entry into the system | Start of the capital clock |
| **On-site date** | New In (stage 17) | The first moment the car is fully prepared and sale-ready | End of the capital clock |

**Caution:** the name "on site" suggests physical arrival, but the client defines it as *prepared and ready
for sale*. Physical arrival is a separate field, `arrived_on_forecourt`, which drives the MPI 48-hour
clock. Keeping them apart is essential: conflating them would start the MPI deadline when the car is
finished. See `OD-NEWIN-16` on the label.

## 7. How this document is kept current

This document is part of the delivery process, not an afterthought.

1. **Every module walkthrough ends here.** After a module's specification is written, update:
   - §1 the diagram (add or refine boxes),
   - §2 the stage table (add rows, keep numbering),
   - §3 if a site or movement changed,
   - §5 the coverage table,
   - §8 the change log below.
2. **Stage numbers are stable.** Never renumber a stage; append the next number.
3. **Never delete a box to simplify the picture.** If a stage is removed, mark it superseded with the
   date, so the client can still see what was agreed and what changed.
4. **The diagram must agree with the module docs.** Where they disagree, the module doc wins and this
   document is corrected — it is a view, not a source of truth.
5. **Bump the version line** at the top on every update.

## 8. Change log of this document

| Version | Date | Change | Session |
|---|---|---|---|
| 1.42 | 2026-12-31 | **Lead intake, stage 19a: WhatsApp from an unknown number waits in WhatsApp Intake (`ADR-170`)**, where a person makes it a lead, blocks the sender or sends it to junk. No stage added, renumbered or removed | WhatsApp Intake |
| 1.41 | 2026-12-31 | **Lead intake, stage 19a, after a code review (`ADR-162`, `ADR-163`).** One payment counts once however often emails report it, and a Sales Manager takes a wrong deposit off with a reason; a hidden lead is back on the board when its customer gets in touch. No stage added, renumbered or removed | Review fixes |
| 1.40 | 2026-12-30 | **A further deposit is taken when the handover is booked, and the card shows the total paid (`ADR-159`).** No stage added, renumbered or removed | Handover deposit |
| 1.39 | 2026-12-29 | **A lead's history says who did each step (`ADR-151`)**, in which role and at which site. No stage added, renumbered or removed | Lead history |
| 1.38 | 2026-12-29 | **Lead rules over stages 19a to 26 (`ADR-148…150`).** Won needs £401 or more besides the £99 reservation, cash entered by a Sales Manager; leads show hot, warm or cold; a quiet lead nudges its salesperson, then the managers; two viewings of a car within 48 hours give a warning. No stage added, renumbered or removed | Lead rules |
| 1.37 | 2026-12-28 | **A mistyped deposit is corrected with a reason (`ADR-146`), stage 19a.** A Sales Manager or System Admin changes the amount or how it was paid; the first entry and every correction stay in the lead's History. No stage added, renumbered or removed | Correct deposit |
| 1.36 | 2026-12-28 | **The lead board over stages 19a, 20 and 26 (`ADR-142…145`).** Reserved / Deposit now comes before Viewing on the board. Moving a lead records how the customer was contacted, what deposit was paid and how, and when the viewing and the handover are; the last two are booked in the diary for reception. Lead board added to the diagram. No stage added, renumbered or removed | Board stages, stage pop-ups |
| 1.35 | 2026-12-21 | **Several reservations on one car (`ADR-136` amended, user 15:29).** Cards show "Reserved by" and the first four letters of each other reserving lead's salesperson; a reserved lead lists the other open leads on its car beside £99. No stage added, renumbered or removed | Board, lead page |
| 1.34 | 2026-12-21 | **The user's answers on Schedule (`ADR-138`).** Logistics and Workshop roles share the diary; the arrival alert also reaches the Sales Controller and System Admin, each acknowledging their own; a note from the Schedule dialog is a task in the diary; reception adds a walk-in customer while booking. Stage 20 is unchanged in shape. |
| 1.33 | 2026-12-21 | **Schedule and the shared diary over stage 20 (`ADR-137`).** One Schedule dialog books a meeting, test drive, follow-up call, vehicle handover or task on a lead or a customer, with the primary car filled in; the Diary shows every booking to reception and managers; reception marks the customer arrived and the person it is for is alerted. Bookings stay follow-ups (`crm_activities`). | Schedule |
| 1.32 | 2026-12-21 | **Reservation emails over stage 19a-i (`ADR-136`).** A ClickDealer "A customer made a reservation!" email is recorded on the lead it lands on, which moves forward to Reserved / Deposit (never backwards, never a closed lead) and shows a green "£99" beside IDD; every other open lead on that registration shows "Reserved elsewhere" and a notice. No stock vehicle is reserved. No stage added, renumbered or removed | Lead capture, board, lead page (branch `crm-lead-flow`) |
| 1.31 | 2026-12-21 | **The client's lead flow over stage 19a (`ADR-135`, supersedes `ADR-133`).** One open lead per customer on every channel: a known customer's enquiry joins their open lead with its source, registration and message, and the lead keeps its first source as primary (not chosen); after a win or a loss the next enquiry opens a new lead on the same profile, from which the salesperson reads the earlier enquiries. No stage added, renumbered or removed | Lead capture, lead page (branch `crm-lead-flow`) |
| 1.30 | 2026-12-21 | **Returning customers and several registrations (`ADR-133`, `ADR-134`).** A known customer's email about a new car or from a new source opens a new lead on the same profile; an open lead takes more registrations, and the primary registration and source are chosen; the lead is won with the primary registration and the sale credited to the primary source. No stage added, renumbered or removed | Lead capture, lead page |
| 1.29 | 2026-12-21 | **Stage 19a-iv added (`ADR-132`).** A lead API gateway pulls Autotrader deals into the same capture as every other channel: one lead per deal, later changes noted on it and never acted on, sandbox deals kept off the board. No stage renumbered or removed | Lead API gateway G1–G2 |
| 1.28 | 2026-12-18 | **Customers list over stage 19a (`ADR-128`).** System Admin and Sales Manager list every customer with contact details, registrations, lead sources and lead counts, filter by source, and open the customer page, whose leads now show who has them and their outcome. Read-only; no stage added, renumbered or removed | Customers list |
| 1.27 | 2026-12-17 | **Stage 27, Phases 3 and 4 built (`ADR-123`, `ADR-124`).** The salesperson issues a reservation confirmation, deposit receipt or collection confirmation from the lead and the customer signs it online; overdue links expire each night; the customer's profile gathers consent, documents, signed receipts, uploads and everything sent. The salesperson asks for a driving licence or proof of address, the customer uploads it from their phone, and a manager opens, accepts or rejects it, every view recorded. No stage renumbered | Customer documents, Phases 3 and 4 |
| 1.26 | 2026-12-17 | **Stage 27, Phase 2 built (`ADR-120`, `ADR-122`).** From the lead the salesperson emails the IDD link, copies it or opens it in WhatsApp; the customer acknowledges with an explicit tick and the evidence is kept; only then can the finance application start; finance messages are sent from templates. The IDD is acknowledged or signed online (typed name, drawn signature, consent), whichever its template says. Uploads (Phase 4) not yet built. No stage added, renumbered or removed | Customer documents Phase 2 |
| 1.25 | 2026-12-17 | **Stage 27 added (customer documents, `ADR-120…124`).** The IDD becomes a server-held template the customer acknowledges through a secure link (consent to a credit check, never finance approval), which gates a light finance-application tracker; documents and email wording come from admin-edited templates with fields the salesperson completes; customers sign online and upload licences and proof of address, reviewed by staff; everything is filed on the customer profile. Appended, nothing renumbered | Customer documents plan |
| 1.24 | 2026-12-17 | **Stage 19a, management meeting (`ADR-116…119`).** Every hand-off of a lead, including its first, is recorded with who acted, their role and the site, and shown on the customer; a lead held 48 hours without reaching Reserved / Deposit is listed for managers to review and is never reassigned automatically; a customer profile records its creation site and creator. Invoicing by customer and vehicle-based site routing are recorded (`MD-15`), not built. No stage added, renumbered or removed | Management meeting requirements and dashboard |
| 1.23 | 2026-12-17 | **Stage 19a (`ADR-115`).** A sales executive marks a lead lost from the lead page as well as the board, fills in customer details the enquiry did not give (not changing recorded ones) and gives a lead that came with no phone or email its customer. No stage added, renumbered or removed | Sales executive lead page |
| 1.22 | 2026-12-17 | **Stage 26 added (`ADR-112`):** the lead board's Handover stage, deposit paid and customer collecting; the workshop washes the car and does the final inspection. Appended, nothing renumbered | Handover stage |
| 1.21 | 2026-12-16 | **Reporting over stage 19a (`ADR-108`).** Managers see workload, stage counts, one salesperson's pipeline, the slowest-moving leads, sold versus lost and a monthly salesperson table, read-only over the same leads. No stage added, renumbered or removed | Sales performance |
| 1.20 | 2026-12-15 | **Stage 19a after the client's test (`ADR-099`).** A won lead stays visible on the board until a manager hides it; the salesperson works the lead through one Communication panel (comments, email from their own address, SMS/WhatsApp recorded until a provider exists). No stage added, renumbered or removed | Phase 5 corrections |
| 1.19 | 2026-12-15 | **Stage 19a screens (M1 phase 5).** Captured leads are worked on a board by stage, moved, assigned to a named salesperson and marked lost with a reason; the customer page shows every enquiry. Moving to Won still creates no deal (conversion not built). No stage added, renumbered or removed | M1 phase 5 |
| 1.18 | 2026-12-15 | **Stage 19a-i implemented in part (M1 phase 4).** Lead emails enter through a test mailbox (no Microsoft 365 connection yet), are recognised by sender, parsed per format, and go through the same capture as stage 19a with channel `EMAIL`; unrecognised, forwarded or unexpected messages stay in review and create no lead. No stage added, renumbered or removed | M1 phase 4 |
| 1.17 | 2026-12-15 | **Stage 19a implemented in part (M1 phase 3, `MD-14`).** Staff and partner-API capture share one path: a lead may have no customer (no phone or email), an uncertain match links no customer, a repeat enquiry is attached to the open lead, every arrival is a source touch, stock is linked only on an exact match. No stage added, renumbered or removed. Email capture (19a-i) follows in phase 4 | M1 phase 3 |
| 1.16 | 2026-12-10 | **Third-party lead intake API** added as stage **19a-iii** (`ADR-092`): a partner pushes to `/api/v1/integration/leads`, authenticated by API key, with idempotency, customer matching and a sandbox selected by key prefix. Mailbox confirmed as **Microsoft 365/Graph, fetch-only**. No existing stage changed or renumbered | Workflow review and lead intake API |
| 1.15 | 2026-12-10 | **Email is the primary lead channel** (`ADR-091`): only Auto Trader exposes an API; CarGurus, AA, Carwow, Cazoo, eBay Motors Group and ClickDealer email `sales@cargem.co.uk`. New stages **19a-i** (email intake — source ≠ channel), **19a-ii** (Auto Trader API + email, one lead), **19b** (a returning lost customer is a **new** lead) and **25a** (after-sales). The provisional invoice tab is recorded as **not** stage 24c; WIP added as an open decision (`Q-045`). No stage renumbered | Workflow review and email-first acquisition |
| 1.14 | 2026-12-07 | **Automated lead acquisition**: connectors for four marketplaces, the website and the sales mailbox, one ingestion service, multi-vehicle leads and multi-vehicle deals. Lead stage 19a now begins at ingestion rather than at manual capture | Lead acquisition |
| 1.13 | 2026-12-06 | **CRM configuration added** from reference screens: configurable stages with probability and rotting days, custom fields, lost reasons, activity types, labels, saved filters and a unified record history. Pre-set items are deactivated, never deleted (`ADR-068`) | CRM configuration |
| 1.12 | 2026-12-06 | **Deposit stage added** (20c): a further £401 to £500, order form generated, vehicle → `DEPOSIT`. Distance-sale cancellation document, central document settings, global VAT/margin settings, CRM reminders and the two pipeline boards specified | Client decisions integration |
| 1.11 | 2026-12-06 | **Reservations become a dated first-come-first-served queue** (20a) that advances when the holder declines (20a-i): position 2 promoted, £99 refunded via Stripe, remaining customers notified. PX evaluation, the Modification Log and lead temperature recorded | PX evaluation and the reservation queue |
| 1.10 | 2026-12-06 | **Booking and diary extended from the captures**: five category groups confirmed from the live picker, diary `Open`/`Closed` with closed entries retained, vehicle status pills on rows, arrival as a location value, car-side entries, the per-user filter, and a **PX Query List** as its own stage (22a) — a PX outlives its booking | Booking and diary extension |
| 1.9 | 2026-12-05 | **Balance and invoice gate**: stages 24b (settle the balance — PX, discount and the £99 all deducted as lines, cash and bank transfer) and 24c (invoice only at zero balance). Viewing site fixed to Rainham as configuration | Settlement and invoice answers |
| 1.8 | 2026-12-05 | **Automatic jobs**: a booking, a parts gate or an MOT creates a movement with a reason and a due time (§ automatic-jobs lane). **Admin metrics board** added as a non-stage stage, with the device/role matrix (§2a) for the two mobile apps | Mobile, automatic jobs and metrics |
| 1.7 | 2026-12-05 | **Reservations** expanded to three stages: multiple reservations against one car (20a), a reservation held by one person and bought by another (20b), and assessment of the other reservations when one buys (24a). Detail in [crm-reservation](./crm-reservation/README.md) | CRM/reservation package |
| 1.6 | 2026-12-05 | **CRM** added: lead intake from every channel (stage 19a), routing by source weight, conversation store and AI summary. Booking split into **viewing (no hold)** and **reservation (holds)** — several viewings per car. **Funded stock** gains its own lane: sold cars go to a highest-priority settlement queue in Due-In, unsold cars warn before 120 days | CRM and lead management |
| 1.5 | 2026-12-04 | Tenancy and site context added (§0); **transfer between sites** added as stage 18a. All 25 existing stages unchanged | Multi-tenant architecture alignment |
| 1.4 | 2026-12-04 | Sales stages expanded: **booking with £99 and a 2-day hold**, viewing and test drive, **part exchange with a provisional STC value**, then reserved, sold and delivered; a PX branch feeds stock | Booking, diary and PX module |
| 1.3 | 2026-12-03 | Logistics expanded to **jobs**: a job moves one car as delivery or pickup, driven by driver events, followed by arrival appraisal and a yard position; the existing logistics application added as a parity target | Existing logistics app discovered |
| 1.2 | 2026-12-03 | Readiness gate made a decision with an authorised override path; fault notes and tasks separated by author (service man observes, workshop manager decides); both managers may sign off | Answers to OD-NEWIN-15/17/18 |
| 1.1 | 2026-12-03 | Added the fault → sign-off → parts → workshop gate (stages 12–14), the ready-for-stock stage (17), the two anchor dates (§6a), and renumbered later stages | Fault report, sign-off and parts gate |
| 1.0 | 2026-12-03 | First version: Due-In, New In, Logistics, the four sites, five status layers, coverage | End-to-end flow created |

## 9. Notes on earlier draft flows

An earlier hand-drawn flow showed a single box reading **"STOCK – NEW IN"**. That has been split here,
because the client has confirmed they are two different things: **New In** means the company owns the car
but it is not ready for the forecourt or a customer; **Stock** comes later, once the car is prepared and
priced. Keeping them as one box hides the most important distinction in the whole process.

The earlier flow also showed no movement between sites. In reality a car can pass through Beckton, Thames,
Prep Centre and Rainham, and can go out for MOT — which is why §3 exists.
