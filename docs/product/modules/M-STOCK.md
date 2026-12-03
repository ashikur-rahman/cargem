# Module: Stock (Vehicle Record, Arrival and Preparation)

> **Owner:** Product & Engineering
> **Canonical artefacts:** Stock module specification, tab registry, `STK-R-*` rules, `OD-STK-*` questions
> **Status:** Draft for client review — second module walkthrough (2026-12-03)
> **Related:** [M-DUE_IN](./M-DUE_IN.md) · [PRODUCT_REQUIREMENTS §6.15](../PRODUCT_REQUIREMENTS.md) · [WORKFLOWS](../WORKFLOWS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

---

## 1. What Stock is, and what it is not

Stock is everything **after** Due-In. A car arrives through the atomic *Add to Stock & Create Purchase
Invoice* action, and from that moment Stock is its operational home.

> **Client's key warning, recorded verbatim:** *"Stock-In does not mean the vehicle is ready for sale."*

That drives the module. A vehicle can be in Stock while at an auction, in transit, or mid-inspection.
**`New In` means "we own it", not "we can sell it".**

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
| STK-R-1 | `days_purchase_to_arrival = arrived_on_forecourt − purchase_date`, whole days. |
| STK-R-2 | Derived by query, never stored, so it cannot drift. |
| STK-R-3 | Missing either date yields **null, not zero** — zero would corrupt the average. |
| STK-R-4 | Reporting exposes average delivery time, days between purchase and arrival, and monthly/historical comparison. |
| STK-R-5 | An arrival dated before purchase is refused at input. |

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
| 9 | Docs Log | Document events | To specify |
| 10 | Marketing | Price history, days metrics, vendor | Inspection §9.7 |
| 11 | Admin | Dealer/tax, profit, WIP, actions | Inspection §9.7 |

| ID | Rule |
|---|---|
| STK-R-6 | Tab visibility is driven by the privilege model (ADR-042), never by the frontend alone. |
| STK-R-7 | A hidden tab's API must also refuse — hiding is UX, not security. |
| STK-R-8 | Tab set and order are configurable from the admin panel without a deploy. |

**Judgement:** eleven tabs is a lot to train and to keep coherent. I would keep the **names** staff know
and group them into four sections — identity / paperwork / money / selling — which halves the surface
without breaking muscle memory. Proposal only; see `OD-STK-4`.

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
| STK-R-9 | Recording registration-on-trade stamps date and actor and is audited. |
| STK-R-10 | `Live on Trade` is distinct from `PUBLISHED` — a car can be live on trade without consumer listing. |

### 5.2 Document storage (client-stated)

> *"Each vehicle should have a document attachment facility… prioritise service history documents…
> original paperwork is eventually handed to the customer."*

| ID | Rule |
|---|---|
| STK-R-11 | Multiple documents per vehicle, multiple pages each, stored against the vehicle/stock id. |
| STK-R-12 | Categories: V5/V5C, service history, service records, additional paperwork, photographs. |
| STK-R-13 | Service history is a first-class category and sorts first. |
| STK-R-14 | Viewable only by authorised users, through the audited file endpoint. |
| STK-R-15 | Documents belong to the vehicle, not the sale, and survive sale and handover. |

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
| STK-R-16 | The Invoice tab exposes an in-place modification log with field, old value, new value, actor, timestamp. |
| STK-R-17 | Gated by a dedicated capability (`invoice.view_modification_log`), not by generic admin. |
| STK-R-18 | It reuses the same `change_log` as every other surface — one source of truth, no second audit. |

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
| STK-R-19 | A quote can be saved and re-printed; each save is a numbered version. |
| STK-R-20 | The quote is not a sale and creates no obligation; the disclaimer is always present. |
| STK-R-21 | Monthly payments come from one shared server-side finance calculation, not per-screen arithmetic. |
| STK-R-22 | APR and terms are configurable settings, never literals. |
| STK-R-23 | Add-ons come from a priced product catalogue, not free text. |
| STK-R-24 | A saved quote records the prices used, so later price changes do not rewrite history. |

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
| STK-R-25 | Deadline = 48 **working** hours from arrival, excluding Saturday and Sunday. |
| STK-R-26 | Computed, never entered, and visible to the owning team. |
| STK-R-27 | The clock starts at the **actual arrival timestamp**, not purchase date and not midnight. |
| STK-R-28 | Past the deadline without completion, the vehicle is flagged overdue and appears in an MPI-overdue view. |
| STK-R-29 | Exclusions beyond weekends are configurable (`OD-STK-2`). |

Worked example for the test suite: arrive **Friday 12:00** → Friday 12:00–17:00 is 5 working hours, then
Mon–Thu. The exact expected deadline must be pinned in a unit test before build.

### 8.5 Completion cannot be bypassed

> *"Only authorised tablet workflows can mark MPI and Health Check as completed, ensuring mandatory
> checks cannot be bypassed."*

| ID | Rule |
|---|---|
| STK-R-30 | MPI and HC completion accept writes only from the inspection workflow, carrying a technician identity. |
| STK-R-31 | The admin screen can view but not set completion; a direct write is refused with a specific error. |
| STK-R-32 | Completion records technician, timestamp and detail; it cannot be silently back-dated. |
| STK-R-33 | Waiving an inspection is a distinct, permissioned, audited action — never a bypass. |

This is a genuine control and staff will test it in week one. Enforcement must be in the **API**, with a
denial test.

## 9. Worklist — New In Cars

Columns: Days In Stock (computed), Status, VRM, Make, Model, Variant, Colour, Mileage, Price, ETA,
Location, Key No. Grouped by **location** (Beckton 20, Prep Centre 1, Rainham 2) with counts and a total.

Grouping by location is operationally right — staff walk a site, not a list. Location values must come
from the configured `stock_locations` table, or the grouping breaks the first time someone types a
trailing space.

## 10. Tablet inspection UI

The `MPI iPad` layout is touch-built: tabs Vehicle, MOT, Spec, Interior, Exterior/Boot, Inspection,
Tyres, Service Record, Notes, Tasks; large controls; red/amber/green per line item; two big actions —
**Test Drive Completed** and **MPI Completed**. Each item (Radio, Nav, Bluetooth, Electric Windows,
Air Con, Heater, Horn, Roof, Receipts, Glove Box, Central Locking, Seats, Seat Belts, Keyless, Floor Mats,
12v Socket…) stores **Ok / Attention Required / Not OK**.

| ID | Rule |
|---|---|
| STK-R-34 | The tablet UI is a responsive layout of the same API, not a separate application state. |
| STK-R-35 | Each line item stores one of three states plus an optional note. |
| STK-R-36 | A saved inspection is immutable; a re-inspection creates a new record, preserving the first. |
| STK-R-37 | MPI captures an odometer reading distinct from stock mileage, because they legitimately differ (104,507 vs 104,430 in the capture). |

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
| STK-R-38 | Do not invent a mapping. The legacy statuses are operational truth and are recorded as `OD-STK-1` pending explicit confirmation. |
| STK-R-39 | Whichever model is chosen, status changes stay command-only (WORKFLOWS §1) and are audited. |

## 12. Permissions (draft)

`stock.view` · `stock.edit` · `stock.arrival` · `stock.documents` · `stock.invoice` ·
`invoice.view_modification_log` · `stock.deal_builder` · `stock.deal_builder_print` ·
`stock.mpi.complete` (tablet) · `stock.hc.complete` (tablet) · `stock.inspection.waive` ·
`stock.tab.configure`

## 13. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-STK-1 | Confirm the real status list and order. Does `In Stock` mean available or prepared? | The lifecycle is the backbone; guessing corrupts every report |
| OD-STK-2 | Beyond weekends, are bank holidays excluded from the 48 hours? | This is a claim deadline |
| OD-STK-3 | Does "48 hours" mean 48 elapsed working hours (e.g. 6 × 8h days) or 48 clock hours counted only on working days? My reading of your example is the latter. | Changes the deadline by days |
| OD-STK-4 | Keep all 11 tabs, or group them into identity / paperwork / money / selling / history? | Surface size and training |
| OD-STK-5 | Should the deal-builder quote be versioned and re-printable, or always live? | Customer-facing accuracy |
| OD-STK-6 | Who may see the Invoice modification log besides super admin? | You named "assigned person" |
| OD-STK-7 | Is `Live on Trade` a consumer listing state or a trade-only flag? | Listing visibility rules |
| OD-STK-8 | When `Reserved`, does the car leave the default stock list? The capture shows reserved cars still listed. | List defaults |
| OD-STK-9 | Is the Valeting task assigned to a role or a person? | Task routing |
| OD-STK-10 | Do MPI and HC run in parallel or strictly in sequence? Your flowchart shows MPI gating HC. | Workflow blocking |
