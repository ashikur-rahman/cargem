# Module: New In (Vehicle Record, Arrival and Preparation)

> **Owner:** Product & Engineering
> **Canonical artefacts:** New In module specification, tab registry, `NEWIN-R-*` rules, `OD-NEWIN-*` questions
> **Status:** Draft for client review — walkthrough in progress (2026-12-03)
> **Related:** [M-DUE_IN](./M-DUE_IN.md) · [PRODUCT_REQUIREMENTS §6.15](../PRODUCT_REQUIREMENTS.md) · [WORKFLOWS](../WORKFLOWS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

> **Naming (client-confirmed 2026-12-03):** this module is **New In**, because the vehicle is **not
> prepared** for the forecourt or the customer. **Stock is a separate, later module** and will be
> specified on its own. Identifiers therefore use the `NEWIN-` family; the earlier `STK-` identifiers
> were renamed in one deliberate, documented exception to the "IDs are permanent" rule, because a
> `STK-` prefix would have collided with the future Stock module and silently meant two different
> things.

---

## 1. What New In is, and what it is not

**New In** is everything **after** Due-In and **before** a vehicle is ready for the forecourt. A car
arrives through the atomic *Add to Stock & Create Purchase Invoice* action.

> **Client's key warning, recorded verbatim:** *"Stock-In does not mean the vehicle is ready for sale."*

That drives the module. A vehicle can be New In while at an auction, in transit, mid-inspection or
awaiting parts. **`New In` means "we own it", not "we can sell it."**

## 2. Navigation: three views

| View | What it does |
|---|---|
| Brand grid | One tile per manufacturer (44 makes) |
| Brand stock list | Vehicles for that brand, **grouped by model family** (A1…A7, Q1, Q2, TT); rows show status tag, VRM, price, year, mileage, fuel, transmission, location, row/bay, key no. |
| Vehicle record | The tabbed detail view (§4) |

The brand grid is **navigation, not a data model** — a tile is a filter over the make/model reference
tables, never a hard-coded image set.

## 3. Stock-In, arrival and location

### 3.1 What Add to Stock does automatically

1. Creates the vehicle stock record.
2. Creates **one default task: Valeting**.
3. Sets initial status **`New In`** (not `In Stock`).

### 3.2 Three location stages

| Stage | Location | Meaning |
|---|---|---|
| Stock-In | BCA Bedford / Auction | Purchased, not delivered |
| In Transit | In Transit | Travelling to the dealership |
| Arrived | Beckton | Physically on site |

**`Auction In`** is the admin action for arrival. Atomically it must: record the **Arrived on Forecourt**
date, set location to **Beckton**, append history and audit.

### 3.3 Delivery-performance metric

| ID | Rule |
|---|---|
| NEWIN-R-1 | `days_purchase_to_arrival = arrived_on_forecourt − purchase_date`, whole days. |
| NEWIN-R-2 | Derived by query, never stored, so it cannot drift. |
| NEWIN-R-3 | Missing either date yields **null, not zero** — zero would corrupt the average. |
| NEWIN-R-4 | Reporting exposes average delivery time, days between purchase and arrival, and monthly/historical comparison. |
| NEWIN-R-5 | An arrival dated before purchase is refused at input. |

**Judgement:** this is one of the highest-value outputs in the system. Buying-team performance is judged
on it, so it needs a stated definition and a real report — not an ad-hoc figure.

## 4. The vehicle record and its tabs

A tabbed shell over one vehicle. **Tabs are configuration, not code** — the client stated they must be
assignable per role from the back end.

| # | Tab | Purpose | Status |
|---|---|---|---|
| 1 | **Info** | Vehicle details, documents, service history, spec summary, transport | Specified (§5) |
| 2 | **Invoice** | Sale invoice; modification log under an info icon | Specified (§6) |
| 3 | **DB** (Deal Builder) | Negotiation: add-ons, finance, monthly payments, printable | Specified (§7) |
| 4 | Veh Data | Full spec and MOT history (lookup, from Due-In) | Specified in M-DUE_IN §15 |
| 5 | Spec/MPI | Equipment, MPI status, retail rating, Autotrader quota | Partly specified |
| 6 | Leads | Per-vehicle enquiries | Shared with M-DUE_IN |
| 7 | Notes | Attributed notes | M-DUE_IN §16 |
| 8 | T/K Log | Transport and key logs | Inspection §9.7 |
| 9 | Docs Log | The purchase document pack for the vehicle | Specified (§8a) |
| 10 | Marketing | Price history, days metrics, vendor | Inspection §9.7 |
| 11 | Admin | Dealer/tax, profit, WIP, actions | Inspection §9.7 |

| ID | Rule |
|---|---|
| NEWIN-R-6 | Tab visibility is driven by the privilege model (ADR-042), never by the frontend alone. |
| NEWIN-R-7 | A hidden tab's API must also refuse — hiding is UX, not security. |
| NEWIN-R-8 | Tab set and order are configurable from the admin panel without a deploy. |

**Judgement:** eleven tabs is a lot to train and to keep coherent. I would keep the **names** staff know
and group them into four sections — identity / paperwork / money / selling — which halves the surface
without breaking muscle memory. Proposal only; see `OD-NEWIN-4`.

## 5. Info tab

| Card | Fields |
|---|---|
| Registration / compliance | V5C status ("P/To Tax Only"), Doc Ref, MOT expires/cert/by, VOSA verified, advisory |
| Mechanical | Transmission, engine, Euro status, tax band, tax 12m/6m, luxury tax 12m, ULEZ |
| Keeper / origin | Previous keepers, C/O acquired, C/O gender, location, no. of keys, service record |
| Service history | 12 rows: mileage, date, carried out by |
| Additional service items | Air filter, cambelt, brake fluid, front/rear pads, front/rear discs, spark/glow, trans oil, clutch, flywheel |
| Dimensions / body | Doors, body, fuel, transmission, alloys, insurance group |
| Transportation | Beckton, Prep, Thames, MOT, Auc-Beck, Assign Key Number, Location, Rainham, Recall, Stock Audit, Inbound, Driver |
| Tasks | Tasks, Go To Tasks, Doc Label, Service Record |

### 5.1 Registration on trade

**"Click if you registered vehicle on trade"**, with a **Live on Trade** Yes/No.

| ID | Rule |
|---|---|
| NEWIN-R-9 | Recording registration-on-trade stamps date and actor and is audited. |
| NEWIN-R-10 | `Live on Trade` is distinct from `PUBLISHED` — a car can be live on trade without consumer listing. |

### 5.2 Document storage (client-stated)

> *"Each vehicle should have a document attachment facility… prioritise service history documents…
> original paperwork is eventually handed to the customer."*

| ID | Rule |
|---|---|
| NEWIN-R-11 | Multiple documents per vehicle, multiple pages each, stored against the vehicle/stock id. |
| NEWIN-R-12 | Categories: V5/V5C, service history, service records, additional paperwork, photographs. |
| NEWIN-R-13 | Service history is a first-class category and sorts first. |
| NEWIN-R-14 | Viewable only by authorised users, through the audited file endpoint. |
| NEWIN-R-15 | Documents belong to the vehicle, not the sale, and survive sale and handover. |

## 6. Invoice tab

| Area | Content |
|---|---|
| Pricing / tax point | Invoice type, sale type, invoice no., sold date |
| Price | Price, discount, sub total, options total, total price |
| Deductions | Less PX, settlement, PX value, sub total, HP/PCP, balance |
| Payments | Cash, debit, credit, online, bank transfer, balance due |
| Customer | Name, address, contact, source, GDPR |
| Admin fee / add-ons | Admin fee, Williams/GardX options and amounts |
| Warranty | Warranty option and amount (e.g. 3yr RAC Platinum £999) |
| Finance | Agreement no., finance commission |
| Part-exchange | Full PX block |
| Invoice to company | Company and address when different |
| Print | Res/Depo, Handover, Checklist, Invoice, BACS, Appraisal, PDFs, ProForma, SMS |
| Status actions | Sold Invoice Checked, Sold, Add PX to Stock, PX Vehicle, Reset, PDI Bypass, Courtesy, Refund Request, Reset Invoice |

### 6.1 The modification log

> *"...I icon at bottom corner of this panel shows the modification log which only super admin or
> assigned person can see."*

The client treats this as a **staff-facing control**, not merely a technical audit.

| ID | Rule |
|---|---|
| NEWIN-R-16 | The Invoice tab exposes an in-place modification log with field, old value, new value, actor, timestamp. |
| NEWIN-R-17 | Gated by a dedicated capability (`invoice.view_modification_log`), not by generic admin. |
| NEWIN-R-18 | It reuses the same `change_log` as every other surface — one source of truth, no second audit. |

**The capture confirms the granularity** — e.g. `Vehicle Price £16,593 → £14,998, 03/11/2026 14:31:35,
By Ali H`; `Status New In → In Stock, By Jubz`; `Warranty Price £1,998 → £1,500 → £1,300 → £699`. That is
field-level old→new with per-change attribution, exactly `ADR-040`.

## 7. DB — the Deal Builder

> *"Its a play ground for the dealer and customer… shows various calculation to customer if he add
> add-ons or take finance, how much it cost him for payments. dealer can print and show it to customer."*

### 7.1 Structure

| Panel | Content |
|---|---|
| Cash price | Vehicle price, warranty selector, GardX selector, Williams option, **VAP total**, **Total Cash Price** |
| PX / deposit | Less PX, settlement, PX value, cash deposit, total deposit |
| Balance / finance | Amount to finance, APR %, **36/48/60-month payments** |
| Notes | Free text |
| Partners | Eight finance logos |
| Disclaimer | *"…for illustration purpose and may differ once acceptance received from the lender…"* |
| Actions | Print, **Reset Deal Builder** |

### 7.2 The printed quote

Branded page with RAC Approved Dealer mark, vehicle, VRM, price, cash breakdown, PX/deposit, finance
with APR and three terms, notes, disclaimer.

**What this actually is commercially:** a **quotable, printable, non-binding illustration** shown to a
customer during negotiation. That makes it P1 (customer-facing), non-contractual (disclaimer), and
**necessarily reproducible** — so it must be versioned, not a live recalculation that changes when the
price changes.

| ID | Rule |
|---|---|
| NEWIN-R-19 | A quote can be saved and re-printed; each save is a numbered version. |
| NEWIN-R-20 | The quote is not a sale and creates no obligation; the disclaimer is always present. |
| NEWIN-R-21 | Monthly payments come from one shared server-side finance calculation, not per-screen arithmetic. |
| NEWIN-R-22 | APR and terms are configurable settings, never literals. |
| NEWIN-R-23 | Add-ons come from a priced product catalogue, not free text. |
| NEWIN-R-24 | A saved quote records the prices used, so later price changes do not rewrite history. |

**Judgement — the most important thing in this module.** The monthly figure is the number a customer
acts on. It must be computed server-side from a defined formula and unit-tested against the printed
example (£15,697 at 11.90% → £515.62 / £407.59 / £343.38). If those three figures cannot be reproduced
exactly, the calculation is wrong and customers are being misquoted.

## 8. Preparation workflow

### 8.1 MPI

| Attribute | Value |
|---|---|
| Deadline | **48 working hours, weekends excluded** |
| Method | Visual inspection plus short test drive |
| Purpose | Find undeclared faults so claims can be raised with the auction house |
| Completion | **Technician tablet only** |
| Indicators | Green working / Amber attention / Red not working |
| Default | MPI Completed: No; status Pending |

### 8.2 Health Check

| Attribute | Value |
|---|---|
| Nature | Detailed mechanical check on a workshop ramp |
| Purpose | Finds what MPI missed — engine, leaks, mechanical |
| Completion | **Tablet only**, never from the admin screen |
| Default | Status Pending; Priority Pending |

### 8.3 Fields, not duplicate records

| Field | Default |
|---|---|
| MPI Completed | No |
| Health Check Status | Pending |
| Health Check Priority | Pending |
| Vehicle Location | Beckton |
| Vehicle Status | New In |

### 8.4 The 48-working-hour deadline

The most testable requirement here, and the easiest to get wrong.

| ID | Rule |
|---|---|
| NEWIN-R-25 | Deadline = 48 **working** hours from arrival, excluding Saturday and Sunday. |
| NEWIN-R-26 | Computed, never entered, and visible to the owning team. |
| NEWIN-R-27 | The clock starts at the **actual arrival timestamp**, not purchase date and not midnight. |
| NEWIN-R-28 | Past the deadline without completion, the vehicle is flagged overdue and appears in an MPI-overdue view. |
| NEWIN-R-29 | Exclusions beyond weekends are configurable (`OD-NEWIN-2`). |

Worked example for the test suite: arrive **Friday 12:00** → Friday 12:00–17:00 is 5 working hours, then
Mon–Thu. The exact expected deadline must be pinned in a unit test before build.

### 8.5 Completion cannot be bypassed

> *"Only authorised tablet workflows can mark MPI and Health Check as completed, ensuring mandatory
> checks cannot be bypassed."*

| ID | Rule |
|---|---|
| NEWIN-R-30 | MPI and HC completion accept writes only from the inspection workflow, carrying a technician identity. |
| NEWIN-R-31 | The admin screen can view but not set completion; a direct write is refused with a specific error. |
| NEWIN-R-32 | Completion records technician, timestamp and detail; it cannot be silently back-dated. |
| NEWIN-R-33 | Waiving an inspection is a distinct, permissioned, audited action — never a bypass. |

This is a genuine control and staff will test it in week one. Enforcement must be in the **API**, with a
denial test.

## 8a. Docs Log tab (client-confirmed 2026-12-03)

> *"Docs log tab will be included some docs or images that a vehicle have during the purchase of the
> vehicle like log and service docs etc."*

This is the **purchase document pack** — the paperwork that came with the car — not an audit trail of
document events and not the sale paperwork.

| ID | Rule |
|---|---|
| NEWIN-R-54 | Docs Log holds the documents and images that arrived with the vehicle at purchase: V5/V5C (log book), service records, MOT certificates, service history, purchase invoice and similar. |
| NEWIN-R-55 | Each document records category, source (`PURCHASE_PACK` vs upload), captured date, page count, and who attached it. |
| NEWIN-R-56 | The pack is distinct from the **sale** documents; sale paperwork belongs to the sale, not the vehicle. |
| NEWIN-R-57 | Documents are viewable in-app by authorised users through the audited file endpoint; downloads carry the standard headers and are audited. |
| NEWIN-R-58 | Service history and V5 sort first, because they are the two the customer asks about and the two that affect price. |
| NEWIN-R-59 | The original physical paperwork is handed to the customer on sale, so the digital pack is the retained record — it must survive the sale and must not be deleted with it. |

**Judgement — this is where the legacy system's weakest control lives.** The client has already noted
that *"original paperwork is eventually handed to the customer"*, which makes the digital copy the only
lasting evidence. In a dealership that is a **consumer-protection** matter: if a customer later claims
the car was sold with a stamped service book it does not have, the retained scan is the defence.

Two practical consequences for the design:

1. **Capture at arrival, not at sale.** The pack is photographed when the car lands, while it is still
   complete. Anything captured later is already incomplete.
2. **Immutability after handover.** Once the vehicle is delivered, the pack becomes read-only — a
   document cannot be quietly added or removed afterwards.

| ID | Rule |
|---|---|
| NEWIN-R-60 | The pack is locked read-only once the vehicle is delivered. |
| NEWIN-R-61 | A missing expected document (e.g. no V5C) is recorded as an explicit gap, not merely absent, so the omission is visible. |

## 8b. Fault report, sign-off and the parts-arrival gate (client-confirmed 2026-12-03)

This is the sequence the client described, and it is the most important control added to this module.

```
Health check completed
        ↓
Faults written into the car log
        ↓
Service Manager decides which tasks are required and which are optional
        ↓
Service Manager signs off the task list
        ↓
Workshop Manager orders the parts for those tasks
        ↓
Parts arrive at the workshop  ──►  Workshop LOGS the arrival
        ↓
Logistics can see "parts arrived" and may move the car to the workshop
        ↓
All tasks completed in one workshop visit
        ↓
MPI done + health check done + all tasks done  ──►  READY FOR STOCK
```

### 8b.1 Why the client wants it

> *"currently they do some work and some left and car need to take back again to the workshop"*

That is the problem being solved. Today a car goes to the workshop, some work is possible, the rest is
blocked on parts, and the car returns later — one wasted journey, one extra movement, and a car that sits
half-finished. The client wants a **gate**: the car does not travel to the workshop until the parts for its
agreed tasks have arrived.

**Judgement:** this is the single highest-value process change in the module. Each workshop round trip
costs a driver, a slot on the transporter, and days of stock ageing. If the gate holds, a prepared car
turns around in one visit instead of two or three. It is worth more than most of the UI detail combined.

### 8b.2 Faults are recorded in the car log — by the service man

> *"Notes will be written by service man who checked the car and found serious faults to be resolved, and
> Task will be created by the workshop manager who will decided what need to be done as tasks."*

Two different people, two different records. This resolves the duplication concern I raised:

| Record | Written by | Purpose | Nature |
|---|---|---|---|
| **Notes** | Service man (technician who inspected the car) | Describe the serious fault found | Observation, free text, attributed |
| **Tasks** | Workshop manager | Decide what work is to be done | Instruction, categorised, costed, assigned |

| ID | Rule |
|---|---|
| NEWIN-R-62 | The service man records fault **notes** against the vehicle: free text, attributed and timestamped, one note per finding. |
| NEWIN-R-63 | A fault note captures the description verbatim (e.g. *"REQUIRES NEW BOOT LATCH AS LATCH IS NOT LOCKING"*) and may carry images. |
| NEWIN-R-63a | **Notes and tasks are distinct records with different authors.** A note is a finding; a task is a decision to act. They are never the same record. |
| NEWIN-R-63b | A task may **reference** the note that prompted it, and the reference is optional — the workshop manager may create work with no preceding note. |
| NEWIN-R-64 | Notes are never edited away; a corrected finding is a new note that supersedes the previous one. |

**Judgement — my earlier caution is now resolved.** I had flagged that the captured example showed the
same fault typed twice (in notes and again as a task description) and treated it as duplication. The
client has clarified that this is **by design**: the service man observes, the workshop manager decides.
That is a separation of duties, not duplication — the person who finds a fault is not the person who
commits the company to paying for it.

What still needs to hold: the task should **reference** the note rather than restate it. Otherwise the two
records drift, and nobody can tell whether the workshop did what the inspection found.

### 8b.3 The service manager decides and signs off

| ID | Rule |
|---|---|
| NEWIN-R-65 | A service manager reviews the fault notes and marks each as **required** or **not required**, with a reason for the latter. |
| NEWIN-R-66 | The task list is **signed off** before parts are ordered; sign-off records actor and timestamp and is a distinct, auditable event. |
| NEWIN-R-66a | **Sign-off authority rests with either the Service Manager or the Workshop Manager**, subject to their assigned permissions. The individual who gives the final sign-off is recorded, so the audit trail names a person rather than a role. |
| NEWIN-R-67 | No parts may be ordered and no workshop movement may be authorised until the task list is signed off. |
| NEWIN-R-68 | Sign-off can be withdrawn before parts are ordered, with a reason; after ordering it requires an explicit cancellation path. |
| NEWIN-R-68a | A manager may sign off a car they inspected, but the record shows both the inspector and the signer so a self-approval is visible. |

**Why sign-off matters commercially:** it is the moment someone accepts responsibility for the scope of
work on that car. Without it, the workshop decides what to fix, the buyer's margin is unknown until the
invoice arrives, and nobody can be asked why a £400 job was done on a car that only needed valeting.

### 8b.4 The workshop manager orders parts

| ID | Rule |
|---|---|
| NEWIN-R-69 | The workshop manager orders parts against **signed-off tasks**, and each order line names the task it serves. |
| NEWIN-R-69a | **Confirmed 2026-12-05:** the parts purchase is **initiated by a manager or supervisor** — a named, permissioned act, not an incidental side effect of a technician starting work. |
| NEWIN-R-69b | The initiating manager or supervisor is recorded on the order with the timestamp; an order without an identified initiator is refused. |
| NEWIN-R-70 | A task may require zero parts (labour only) and must be distinguishable from a task still awaiting parts. |
| NEWIN-R-71 | Parts have their own states: `TO_ORDER`, `ORDERED`, `RECEIVED`, `RETURNED`, `CONSUMED`, `NOT_REQUIRED`, `CANCELLED`. |

### 8b.4a Cancelled tasks and parts costs (client-confirmed 2026-12-03)

> *"If a task is cancelled, the system must not automatically remove or write off any associated costs…
> maintain a clear distinction between ordered, received, returned and consumed parts so management can see
> the actual financial impact."*

| ID | Rule |
|---|---|
| NEWIN-R-71a | Parts cost is tracked against the **vehicle and the task** it was ordered for, not in a single anonymous pot. |
| NEWIN-R-71b | If parts can be returned, the **return and any supplier credit** are recorded against the same line; the credit reduces the cost, it does not delete the line. |
| NEWIN-R-71c | If parts are non-returnable, or a restocking charge applies, the **unrecovered cost stays against the vehicle** and is visible as a cost. |
| NEWIN-R-71d | **Cancelling a task never deletes, zeroes or writes off its costs.** The task is cancelled; the money already spent remains accounted. |
| NEWIN-R-71e | The four states `ORDERED`, `RECEIVED`, `RETURNED`, `CONSUMED` are reportable separately, so management can see committed, held, recovered and spent money at any moment. |
| NEWIN-R-71f | A cancelled task with unrecovered cost appears in a "wasted spend" report, because that is how a process problem becomes visible. |

**Judgement:** this is the difference between a costing system and a spreadsheet. If cancelling a task made
its parts cost vanish, every abandoned repair would look free, and the workshop could quietly burn money by
ordering optimistically. Keeping the cost and reporting it as unrecovered turns a hidden loss into a
measured one — and the supplier credit being recorded on the same line means the ledger tells the whole
story rather than showing a mystery reduction.

**Worked example for the test suite:**

| Step | Vehicle cost impact |
|---|---|
| Order pads £120 | committed £120, not yet spent |
| Receive pads | spent £120, held in stock against the task |
| Task cancelled, pads returned, supplier credits £120 | £0 net; line shows ordered, returned, credited |
| Task cancelled, pads non-returnable | **£120 unrecovered**, stays on the vehicle, appears in wasted spend |
| Task cancelled, 20% restocking fee | **£24 unrecovered**, £96 credited |

### 8b.5 The parts-arrival gate — the point of the whole feature

| ID | Rule |
|---|---|
| NEWIN-R-72 | The workshop **logs parts arrival** per task, with actor and timestamp. |
| NEWIN-R-73 | A task is **workshop-ready** only when every part it needs is received, or it needs no parts. |
| NEWIN-R-74 | A vehicle is **workshop-ready** only when all its signed-off tasks are workshop-ready. |
| NEWIN-R-75 | Logistics shows `parts arrived` on the vehicle row, and **may move the car to the workshop only when it is workshop-ready**. |
| NEWIN-R-76 | An attempted move before the gate passes is refused with a specific error naming the tasks still awaiting parts — not a generic "not allowed". |
| NEWIN-R-77 | A dispatcher may **override** the gate with a reason, recorded and audited, because parts occasionally arrive unrecorded or a car needs to move for space. The override is visible in reporting so it can be challenged. |

**Judgement on `NEWIN-R-77`:** a hard gate with no escape hatch gets bypassed by staff inventing workarounds
— "receiving" parts that are not there, just to move the car. An explicit, attributed override is safer
than a gate people lie to. It also gives you the number that matters: *how often is the gate overridden,
and why*.

### 8b.6 Completion and readiness for stock

| ID | Rule |
|---|---|
| NEWIN-R-78 | A task is completed in the workshop with actor, timestamp and, where relevant, images. |
| NEWIN-R-79 | A vehicle is **ready for stock** only when MPI is complete, the health check is complete, and every signed-off task is complete. |
| NEWIN-R-80 | Readiness is **derived from those facts**, never set by hand, so a car cannot be marked ready with an open task. |
| NEWIN-R-81 | Moving a vehicle into the official **In Stock / Available for Sale** status is **refused** unless readiness is true. This is a hard gate, not a warning. |
| NEWIN-R-81a | An **authorised override** exists for exceptional business circumstances — for example publishing a vehicle to AutoTrader before preparation is complete, because a wanted-model car needs to be visible to the market. |
| NEWIN-R-81b | The override requires an approving manager, a written reason, and a named business circumstance; it records actor, approver and timestamp. |
| NEWIN-R-81c | An overridden vehicle is **visibly marked** as "live before ready" in the worklist, the flow and reports — it must never look like a normally prepared car. |
| NEWIN-R-81d | Overrides are listed in reporting with who granted them and why, and an override without a stated reason is refused. |

That is the client's sentence made into a rule: *"in one go car will be ready for the stock module. As all
done MPI, health check and tasks are done."*

**Judgement on the override.** The client gave a concrete and legitimate case: *"if we need to make a
vehicle live on AutoTrader before all preparation work is completed"*. That is a real commercial need — a
scarce model should be marketable while it is being prepared. But an override that looks identical to
normal readiness destroys the meaning of the gate. So the rule is: **the pipeline can be bypassed, the
record cannot be disguised.** An overridden car is always identifiable, always attributed, and always
reported. If the override count climbs, the gate is wrong and should be fixed — not quietly ignored.

### 8b.7 Quick-create task buttons (from the capture)

The Tasks tab offers shortcut buttons: **Create New Task**, **Front Pads**, **Rear Pads**, **Front + Rear
Pads**, **Disc + Pads**, **Create Service A**, **Create Service B**.

| ID | Rule |
|---|---|
| NEWIN-R-82 | Quick-create buttons instantiate a pre-defined task template rather than free text, so job types stay reportable. |
| NEWIN-R-83 | A template carries its default category, description, and whether it typically needs parts. |

**Judgement:** these buttons are the workshop's real vocabulary — pad and disc jobs and service schedules.
Modelling them as templates means you can later answer "how many brake jobs did we do last quarter, and
what did they cost", which free-text tasks can never tell you.

## 8c. The two anchor dates (client-confirmed 2026-12-03)

> *"date of purchase the car from auction, and date of onsite… Date of purchase will be on due in and date
> of onsite will be the date when all the MPI and health check is done and all the repair works are done."*

Two dates bracket the whole intake process, and both are **derived from events**, never typed.

| Date | Set at | Definition |
|---|---|---|
| **Purchase date** | Due-In | The date the car was bought at auction or from the seller |
| **On-site date** | New In | The date the car is **fully prepared and on site for sale** — MPI complete, health check complete, and every signed-off task complete |

| ID | Rule |
|---|---|
| NEWIN-R-84 | `purchase_date` is captured at due-in and carried onto the vehicle unchanged. |
| NEWIN-R-85 | `on_site_date` is **set automatically** at the moment the vehicle becomes ready for stock (§8b.6) — the first time that condition is met, not the latest. |
| NEWIN-R-86 | `on_site_date` is never entered by hand and never overwritten by a later readiness recalculation. |
| NEWIN-R-87 | The interval `purchase_date → on_site_date` is a reportable metric: total days from buying a car to having it sale-ready. |
| NEWIN-R-88 | Both dates are immutable once set; a correction is an audited amendment with a reason, not an edit. |

**Judgement — and a caution worth flagging.** The client's definition of "on site" is *"prepared and ready
for sale"*, not *"physically arrived"*, even though the name suggests arrival. Both meanings are needed, so
they must be **two separate fields**:

| Field | Meaning | Example |
|---|---|---|
| `arrived_on_forecourt` | Physically landed at Beckton | Used for the MPI 48-hour clock and delivery performance |
| `on_site_date` | Fully prepared and sale-ready | Used for total cycle time |

Conflating them would break both metrics: the MPI deadline would start when the car is *finished*, and the
cycle-time report would be measuring transport rather than preparation. Raised as `OD-NEWIN-16` so the
naming can be confirmed with the client — the field is right, the label may confuse staff.

**Why these two dates matter more than most fields:** together they measure the thing the business
actually cares about — **how long cash is tied up in a car before it can be sold**. Purchase date starts
that clock; on-site date stops it. Every day between is capital that cannot be turned over.

## 9. Worklist — New In Cars
Columns: Days In Stock (computed), Status, VRM, Make, Model, Variant, Colour, Mileage, Price, ETA,
Location, Key No. Grouped by **location** (Beckton 20, Prep Centre 1, Rainham 2) with counts and a total.

Grouping by location is operationally right — staff walk a site, not a list. Location values must come
from the configured `stock_locations` table, or the grouping breaks the first time someone types a
trailing space.

## 10. Tablet inspection UI

The `MPI iPad` layout is touch-built: tabs **Vehicle, MOT, Spec, Interior, Exterior/Boot, Inspection,
Tyres, Service Record, Notes, Tasks**; large controls; and two big actions — **Test Drive Completed**
and **MPI Completed**.

### 10.1 The checklist taxonomy (confirmed from captures)

Every line item is a **three-state** control — **Ok (green) / Attention Required (amber) /
Not OK or NA (red)** — with an optional free-text note where a value is not boolean.

| Section | Items |
|---|---|
| **Interior** | Radio/USB/AUX, Nav/SD, Bluetooth, Electric Windows, Electric Mirrors, Electric Sunroof, Interior Lights, Electric Seats, Seat Belts, Seat Recline, Heated Seats, Smartphone (free text) |
| **Interior (continued)** | Air Con, Heater, Horn, Convertible Roof, Receipts/Invoices, Glove Box, Central Locking, Spare Key/Blade, Floor Mats, 12v Socket |
| **Exterior/Boot** | Head Light, Fog Light, Indicators, Tail Light, Brake Lights, Reverse Light, No. Plate Light, Parcel Shelf, Locking Nut |
| **Exterior/Boot (continued)** | Wiper Front, Wiper Rear, Windscreen, Parking Sensor, Number Plate, Fuel Cap/Flap |
| **Exterior actions** | **Alloys Refurb** Yes/No, **Bodywork** Yes/No (with an attachment/image icon each) |
| **Inspection** | Engine Oil, Coolant, Brake Fluid, Washer Fluid, PAS Fluid, Engine Bay, Start/Stop Sys, Diagnostic Scan, **Battery Life** (free text) |
| **Inspection (mechanical)** | Front Pads (mm value), Front Discs, Rear Pads (mm value), Rear Discs, Steering, Exhaust, Suspension, Pressure Test, Spare Tyre, Repair Kit, Toolkit, Test Drive |

**Field-type note that matters:** `Front Pads` and `Rear Pads` capture a **measurement in millimetres**,
not a three-state. `Spare Key/Blade`, `Smartphone`, `Battery Life` are **free text**. Everything else is
the three-state control. A naive model that makes every item a boolean or a colour will not fit.

| ID | Rule |
|---|---|
| NEWIN-R-34 | The tablet UI is a responsive layout of the same API, not a separate application state. |
| NEWIN-R-35 | Each inspection line item stores one of three states plus an optional note. |
| NEWIN-R-36 | A saved inspection is immutable; a re-inspection creates a new record, preserving the first. |
| NEWIN-R-37 | MPI captures an odometer reading distinct from stock mileage, because they legitimately differ (104,507 vs 104,430 in the capture). |
| NEWIN-R-40 | An inspection item declares its type: `TRISTATE`, `MEASUREMENT` (with unit), `BOOLEAN` or `FREE_TEXT`. |
| NEWIN-R-41 | `MEASUREMENT` items store a numeric value with a unit and an optional threshold that drives the indicator colour. |
| NEWIN-R-42 | The item set, its ordering and its type are configuration, editable without a deploy — inspection standards change. |

### 10.2 Tyre map

Tyres are captured as a **spatial map**, not a table: a car diagram with four corners, each having
**Outer / Centre / Inner** tread in millimetres, plus an **RFT** (run-flat) flag per corner.

| Corner | Outer | Centre | Inner |
|---|---|---|---|
| Rear left | 4.6 | 5.0 | 5.3 |
| Rear right | 5.7 | 5.1 | 5.2 |
| Front left | — | — | — |
| Front right | 6.7 | 7.3 | 6.5 |

Plus **Tyre Size Front** (`205/60R16`), **Tyre Size Rear**, **Spare Tyre** Yes/No, **Repair Kit**
Yes/No, **Tighten Wheel Bolts** Yes/No.

| ID | Rule |
|---|---|
| NEWIN-R-43 | Tread depth is captured per corner per third (outer/centre/inner) in millimetres to one decimal. |
| NEWIN-R-44 | Each corner carries an RFT (run-flat) flag independently — a car can have mixed fitment. |
| NEWIN-R-45 | Front and rear tyre size are recorded separately; they legitimately differ. |
| NEWIN-R-46 | The tyre map is the display of a normalised four-corner record, not a free-text field. |

**Judgement:** the spatial tyre map is genuinely good design — it mirrors how a technician walks the car
and it makes a missed corner visible. It should be reproduced, not flattened into a form. It is also the
**only** inspection section that produces a legal-grade measurement, so it must store numbers, not
colours.

### 10.3 Service history

Twelve rows of **Mileage / Date / Carried out by**, where "Carried out by" is typically
`Dealer`, `Independent` or `Cargem`. The capture shows a clean chronological progression from 10,054
miles (2011) to 104,507 (2023).

| ID | Rule |
|---|---|
| NEWIN-R-47 | Service history is an ordered list of records with mileage, date and provider type. |
| NEWIN-R-48 | Mileage must be non-decreasing down the list; an out-of-order entry is refused or flagged. |
| NEWIN-R-49 | Provider type is a controlled vocabulary, not free text. |

### 10.4 Tasks from the tablet

Two task surfaces exist:

| Surface | Content |
|---|---|
| **Other Tasks For This Vehicle** | Status, Category, Description — e.g. `Pending / Parts / seat belt`, `Pending / Repairs`, `Pending / Service`. With a **Create New Task** action. |
| **New task sheet** | Vehicle rail (VRM, make/model/variant, colour, VIN, stock no., created by, modified by), Description, four image slots, **New Task for this Vehicle**, **Add Image**, **Complete Task**. |

The **category vocabulary** is confirmed and is broader than a generic "task":

`Service`, `Repairs`, `Tyres`, `Parts`, `Battery`, `Bodywork`, `Upholstery`, `Alloys`, `Windscreen`,
`Dents Major`, `Polish`, `Wash`, `Valet`, `Warranty`, `Recall`, `Parcel Shelf`, `Floormats`,
`Owners Manual`, `Wipers`, `Air Con`, `Checklist Jobs`, `Other`, `Workshop`, `Valet Bay`, `Bodyshop`,
plus filters `All Pending` / `Completed`.

| ID | Rule |
|---|---|
| NEWIN-R-50 | Task categories are reference data with a `department` grouping (Workshop, Valet Bay, Bodyshop) so tasks route to the right team. |
| NEWIN-R-51 | A task can carry up to four images and a description. |
| NEWIN-R-52 | A task created from the tablet appears immediately on the admin vehicle screen, and vice versa — one task store, two surfaces. |
| NEWIN-R-53 | Completing a task records actor and timestamp and moves it out of the pending filter. |

### 10.5 Why this matters for the design

The inspection screens, the tyre map, the service history and the task list all show the same thing:
**this is a field tool used by technicians standing at a car.** The requirements it implies are
concrete:

1. **Big touch targets** and no precision clicking — already visible in the layout.
2. **Offline tolerance** — the tablet may lose signal in a workshop or at an auction site. Not yet
   specified, raised as `OD-NEWIN-11`.
3. **One API, two surfaces** — tablet and admin must never diverge.
4. **Measurements are data, colours are derived** — never store a colour where a number exists.

## 11. Status model — a conflict to resolve, not to guess

**Recorded 16-status enum** in [WORKFLOWS §2](../WORKFLOWS.md) starts at `DRAFT`/`AWAITING_PURCHASE_APPROVAL`
and reaches `RECEIVED`. **The live system** uses `New In`, `In Stock`, `Reserved`, `Prep Centre`,
`Cancelled`. They do not map cleanly:

| Legacy | Closest existing | Problem |
|---|---|---|
| `New In` | `RECEIVED` | `New In` explicitly means "not ready to sell"; `RECEIVED` implies intake complete |
| `In Stock` | `READY_FOR_SALE`? | Appears to mean "displayed", not "prepared" |
| `Reserved` | `RESERVED` | Matches |
| `Prep Centre` | *(none)* | Missing from the enum |
| `Cancelled` | *(none)* | Belongs to Due-In, not the vehicle lifecycle |

| ID | Rule |
|---|---|
| NEWIN-R-38 | Do not invent a mapping. The legacy statuses are operational truth and are recorded as `OD-NEWIN-1` pending explicit confirmation. |
| NEWIN-R-39 | Whichever model is chosen, status changes stay command-only (WORKFLOWS §1) and are audited. |

## 12. Permissions (draft)

Capabilities use the `newin` namespace; the future Stock module will use its own.

`newin.view` · `newin.edit` · `newin.arrival` · `newin.documents` · `newin.invoice` ·
`invoice.view_modification_log` · `newin.deal_builder` · `newin.deal_builder_print` ·
`newin.mpi.complete` (tablet) · `newin.hc.complete` (tablet) · `newin.inspection.waive` ·
`newin.tab.configure` · `newin.task.create` · `newin.task.complete`

## 13. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-NEWIN-1 | Confirm the real status list and order. Does `In Stock` mean available or prepared? | The lifecycle is the backbone; guessing corrupts every report |
| OD-NEWIN-2 | Beyond weekends, are bank holidays excluded from the 48 hours? | This is a claim deadline |
| OD-NEWIN-3 | Does "48 hours" mean 48 elapsed working hours (e.g. 6 × 8h days) or 48 clock hours counted only on working days? My reading of your example is the latter. | Changes the deadline by days |
| OD-NEWIN-4 | Keep all 11 tabs, or group them into identity / paperwork / money / selling / history? | Surface size and training |
| OD-NEWIN-5 | Should the deal-builder quote be versioned and re-printable, or always live? | Customer-facing accuracy |
| OD-NEWIN-6 | Who may see the Invoice modification log besides super admin? | You named "assigned person" |
| OD-NEWIN-7 | Is `Live on Trade` a consumer listing state or a trade-only flag? | Listing visibility rules |
| OD-NEWIN-8 | When `Reserved`, does the car leave the default stock list? The capture shows reserved cars still listed. | List defaults |
| OD-NEWIN-9 | Is the Valeting task assigned to a role or a person? | Task routing |
| OD-NEWIN-10 | Do MPI and HC run in parallel or strictly in sequence? Your flowchart shows MPI gating HC. | Workflow blocking |
| OD-NEWIN-11 | Must the tablet inspection work **offline** (workshop dead spots, auction sites) and sync later, or is connectivity assumed? | If offline, conflict handling and sync become a build item, not a detail |
| OD-NEWIN-12 | Are the amber/red thresholds for tyre tread and brake pads fixed, or set by the workshop? | They drive the indicator colour and repair decisions |
| OD-NEWIN-13 | Does an `Attention Required` item automatically create a task in the matching category? The captures show both, separately. | Whether inspection and task are one action or two |
| OD-NEWIN-14 | Are `Front Pads` / `Rear Pads` millimetre readings mandatory, or can a technician only mark the colour? | Falls back to a colour-only model if optional |
| OD-NEWIN-15 | **Answered 2026-12-03:** readiness is a **hard gate** on entering In Stock, with an authorised manager override for exceptional circumstances (e.g. publishing to AutoTrader early). The overridden vehicle is marked and reported. See `NEWIN-R-81…81d`. | Closed |
| OD-NEWIN-16 | The client calls the prepared-and-ready date "date of onsite", but a car is physically on site weeks earlier. Should the label be "date ready for stock"? | Field naming; the field is right either way |
| OD-NEWIN-17 | **Answered 2026-12-03:** both the Service Manager and the Workshop Manager may approve readiness, subject to permissions, and the individual is recorded. See `NEWIN-R-66a`. | Closed |
| OD-NEWIN-18 | **Answered 2026-12-03:** parts cost is tracked against vehicle and task; returns and supplier credits are recorded; non-returnable or restocking charges stay as unrecovered cost; cancelling a task never removes cost. See `NEWIN-R-71a…71f`. | Closed |
| OD-NEWIN-19 | Are the quick-create task templates (`Front Pads`, `Service A/B`, etc.) a fixed set, or editable reference data? | Whether workshops can add their own |
| OD-NEWIN-20 | Who may grant the readiness override — only the director, or any manager with the permission? | Permission scope for `NEWIN-R-81b` |
| OD-NEWIN-21 | Should an overridden vehicle be visible to customers (published) while preparation is incomplete, and does it need a disclaimer? | Customer-facing accuracy and legal risk |
