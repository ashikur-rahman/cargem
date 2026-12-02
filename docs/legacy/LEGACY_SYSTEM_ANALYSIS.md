# Cargem / Hiltop Motors — Legacy System Analysis

> **Owner:** Technical Lead
> **Canonical artefacts:** legacy platform facts, capability inventory, known defects, integration inventory
> **Status:** Reconstructed from a binary inspection of `Training.fmp12`; to be verified against client-supplied material
> **Last verified:** 2026-12-02
> **Related:** [LEGACY_TO_NEW_MAPPING.md](./LEGACY_TO_NEW_MAPPING.md) · [MIGRATION_STRATEGY.md](./MIGRATION_STRATEGY.md) · [PARITY_MATRIX.md](../engineering/PARITY_MATRIX.md) · [VAT_AND_MARGIN_MODEL.md](../product/VAT_AND_MARGIN_MODEL.md)

---

## 1. Why this document exists

The planning set originally assumed Cargem had no inventory system. That assumption is false. Cargem
runs a live in-house system built on **FileMaker Pro 12**. This document is the canonical record of
what that system is and does, because every requirement, table, permission and milestone in the new
platform derives from it.

**Where the facts came from.** The legacy system has **no source code**: scripts, calculations,
layouts, relationships and privilege sets all live inside the binary `.fmp12` file. This analysis was
reconstructed by reading that binary. Where a fact could not be decoded, it is marked *unconfirmed*
rather than guessed. Client-supplied screenshots, guidance and exported code are indexed under
[`docs/legacy/reference/`](./reference/README.md) and supersede any reconstruction detail that
conflicts with them.

## 2. What the system is

A UK prestige car-dealership management system for **Hiltop Motors Ltd**, trading as **Cargem**. It
covers the full commercial life of a vehicle — acquisition, preparation, listing, deal, finance,
part-exchange, delivery — plus workshop, payroll, rota and cash administration.

| Attribute | Value |
|---|---|
| Platform | FileMaker Pro 12.0 (no source code; low-code binary solution) |
| Solution size | ~11.5 GB (bulk is embedded layout images and icons) |
| Sharing | FileMaker Network sharing on TCP **5003**, client peer-to-peer |
| Core data | One wide vehicle/deal table, **209 fields**, ~**286,000 rows** |
| Named tables | ~36 (internal IDs 23, 129, 132–189) |
| Local database | MySQL 8.4 present but holds **no application data** |
| Web bridge | PHP bridge table `fmphp` (table 23) |
| Change tracking | Every field change logged with user and timestamp |

## 3. Architectural shape — and why it matters

The system is a **star around one denormalised table**. Vehicles, customers, part-exchange, finance,
loans and courtesy cars are stored as fields on the vehicle record rather than as related entities.

**Consequence for the new platform.** Normalisation is the single largest data-design task. The new
model splits the 209-field record into: vehicle, deal, customer, part-exchange, finance application,
documents, MOT/history, inspection, and workshop records. The mapping is owned by
[LEGACY_TO_NEW_MAPPING.md](./LEGACY_TO_NEW_MAPPING.md).

## 4. Capability inventory (what must reach parity)

| Group | Capabilities present in the legacy system |
|---|---|
| Stock | VRM, VIN, engine number, make/model/colour; UKVD enriched specs; purchase totals; auction fee; VAT; advertised/retail price; 20-step price-change log; days in stock; turnaround; monthly cars sold |
| MOT & history | Up to 10 MOT tests (date, odometer, result), advisory and failure lists, mileage history, previous keepers, plate/V5C changes, service history, USL provenance |
| Inspection (MPI) | Tyre tread by wheel position (OSF/NSF/OSR/NSR, outer/centre/inner), lights, wipers, fluids, parking sensors, windscreen, locks; V5, road tax, insurance, PDI, warranty and AA checklists |
| Sale & finance | Retail price, finance amount and company, commission, part-exchange (less-PX), warranty upsell, GardX and add-ons |
| Customer & compliance | Customer identity and address, declarations (deposit, SOR, courtesy, appraisal, invoice) carrying Consumer Rights Act 2015 wording, loan/courtesy car, SMS collection and pickup |
| Lifecycle | New In → In Stock → Reserved/Deposit → Sold, plus Non Retail, Non Runner and Rejection |
| Workshop | Repair work, internal and external service invoices and products, vehicle and non-vehicle expenses, parts, due-in, transport records, internal and aftersales notes, key-tag generation |
| Administration | Income and expense cash/account, cashflow, payroll, roster and roster calendar, monthly overhead, personnel records, tasks, appointments, company details, global settings |
| Access | Login table, per-user change logging, FileMaker privilege sets |
| Integrations | Twilio SMS; UKVD (DVLA + SMMT); AutoTrader live adverts; Motorway, BCA, OpenLane, Autofinder, ALD; Evolution Funding, Motonovo, Carplus/F&I Online, Nextgear; GardX; RAC warranty |

Capabilities are traced to new requirements and milestones in
[PARITY_MATRIX.md](../engineering/PARITY_MATRIX.md). A capability is not "done" until its `PAR-` row
is green.

## 5. Known defects of the legacy system

These are the problems the replacement must not inherit. They are the justification for specific
architectural decisions, not merely observations.

| # | Defect | Evidence | New-platform response |
|---|---|---|---|
| D1 | Single denormalised table | 209 fields in one record | Normalised ERD; see [LEGACY_TO_NEW_MAPPING](./LEGACY_TO_NEW_MAPPING.md) |
| D2 | Many separate platforms stitched together | Multiple integrations plus a PHP bridge | One platform with explicit integration adapters |
| D3 | **Slow when used from another site** | Reported by the client; a VPS did not fix it | Web application with server-side queries and indexed access (§6) |
| D4 | Fat-client protocol | Whole solution shared over port 5003 | Thin client; only data crosses the wire |
| D5 | No source code | Binary-only `.fmp12` | Everything re-implemented and version-controlled |
| D6 | Change log without a query surface | Field log exists; no cross-record search | Indexed `change_log` with a Change Explorer |
| D7 | No schema documentation | Relationships inside the binary | This document set is the specification |
| D8 | VAT/profit rules implicit in calculations | Encoded in FileMaker formulas | Explicit, tested, configurable VAT model |

## 6. Why "slow from another site" happened — and the fix

The slowness is **protocol-bound, not hardware-bound**. FileMaker Network sharing sends the solution
and its layout/asset payload to each client over TCP 5003, so a remote client pulls far more than the
rows it needs. Moving a 11.5 GB file to a VPS changes the network path, not the amount of data that
must travel, which is why it did not help.

The replacement removes the cause:

1. Only data crosses the wire — an HTTP/JSON API, not a solution file.
2. Every list is **server-paginated**; no screen loads a whole table.
3. Indexed, projection-only queries in PostgreSQL.
4. Static assets are hashed, compressed and cached separately from data.
5. Latency is a **measured NFR** against a remote client, not an aspiration.

## 7. Integration inventory

| Integration | Purpose | Direction | New-platform treatment |
|---|---|---|---|
| Twilio | SMS notifications | outbound | `notification` channel |
| UKVD (DVLA + SMMT) | Vehicle identity and specification | inbound | identity-check adapter |
| AutoTrader | Live advertising | outbound/inbound | listing adapter |
| Motorway, BCA, OpenLane, Autofinder, ALD | Sourcing and auctions | both | auction adapters (priority per OD-INT-1) |
| Evolution Funding, Motonovo, Carplus/F&I Online, Nextgear | Finance and insurance | both | finance adapters |
| GardX, RAC | Add-on products and warranty | reference | catalogue, not live API |
| `fmphp` | PHP web bridge | internal | retired at decommission |

## 8. Data volumes and migration implications

~286,000 vehicle/deal records and an 11.5 GB file dominated by embedded images. Migration must
therefore: export structured rows, extract and re-encode images, reconcile counts, and run in
parallel with the legacy system before cutover. Owned by
[MIGRATION_STRATEGY.md](./MIGRATION_STRATEGY.md).

## 9. Direct inspection of the live system (2026-12-02)

The solution was opened and inspected in FileMaker Pro 26 as the `[Full Access]` account. The findings
below are **observed**, not inferred, and supersede any reconstruction detail that disagrees.
Screenshots are indexed under [`docs/legacy/reference/`](./reference/MANIFEST.md).

**Handling rule observed:** inspection was read-only. One dialog offered to save changes; those were
**discarded**, so nothing in the client's live file was altered.

### 9.1 Accounts and privilege sets (confirmed)

| Finding | Value |
|---|---|
| Accounts | **80** FileMaker-file accounts |
| Authentication | `FileMaker File` (external server not supported on this host) |
| Privilege sets in use | `[Full Access]`, `[Read-Only Access]`, `Administrator`, `Sales`, `Sales Manager`, `Sales Assistant Manager`, `Workshop`, `Workshop Manager`, `Valet`, `Valet Manager`, `Aftersales`, `Aftersales Manager`, `Purchase Manager`, `Purchase Administrator`, `Logistics Controller`, `Yard Marshall`, `Media & Marketing`, `Bodywork`, `Accounts`, `HR`, `Reception`, `Driver`, `KeyLog` |
| `[Guest]` | Present, disabled |

The client's list of 28 privilege sets is therefore an **under-count**: the live system has ~23
distinct sets and **80 named accounts**. This is recorded as **OD-PRIV-1** and must be confirmed before
MS-R1 seeds roles.

### 9.2 Privilege-set model (confirmed)

`[Full Access]` grants: Records `Create, edit, and delete in all tables`; Layouts `All modifiable`;
Value Lists `All modifiable`; Scripts `All modifiable`; and every "Other Privilege" (print, export,
manage extended privileges, manage accounts, manage database as developer, override data validation,
disconnect idle, Quick Access, modify own password). Extended privileges include `fmphp`, `fmxdbc`,
`fmapp`, `fmxml`, `fmwebdirect`, `fmurlscript`, `fmrest`, `fmodata`.

**Consequence:** the new model needs per-set **Records / Layouts / Scripts** granularity plus the
toggle set, not only module×action. `ADR-042` anticipates this; the ERD privilege tables gain
`can_manage_accounts`, `can_manage_database`, `can_disconnect_idle`, `can_quick_access`,
`can_modify_password`, and a layout/script visibility pair.

### 9.3 Schema and relationships (confirmed)

The Relationships graph holds **~100 table occurrences**. Confirmed groups:

| Group | Tables observed |
|---|---|
| Vehicle core | `Hitlop`, `Hitlop 2`–`Hitlop 5`, `Stockturn`, `WIP`, `WIP 2`, `WIP 3`, `Vehicle Location`, `Vehicle Repair Work 2`, `Vehicle Repair Work 3`, `Non Retail` |
| Sales/deal | `Purchase Invoice`, `Purchase Invoice 2`, `Purchase Invoice 3`, `Sales`, `Deposit`, `Sold`, `Reservation`, `SOR Contract`, `Refund Vehicle`, `Refund Deposit`, `VRM Part Exchange`, `Part Ex` |
| Finance | `Finance Companies`, `Income Account`, `Income Cash`, `Expense Account`, `Expense Cash`, `Expense Cash Other`, `Cashflow`, `Cash Receipts`, `Aftersales Payments`, `Monthly Overhead` |
| Customer/CRM | `Customer Source Gr…`, `Appointment`–`Appointment 5`, `Appointment Notes`, `Appointment Notes 2`, `Complaints Log`–`Complaints Log 5` |
| Tasks | `Task`, `Task 2`–`Task 6`, `Task List`, `Task List 2`, `Task Item`, `Task Item 2`, `Task Item 3`, `Task Details` |
| Notes | `Notes Internal`–`Notes Internal 3`, `Notes Aftersales`–`Notes Aftersales 3`, `Aftersales Diary`, `Aftersales Diary 2` |
| Archive | `Archive Sold Cars`, `Archive Complaints`, `Archive Appointment`, `Archive Task`–`Archive Task 3`, `Archive Notes Inter…`, `Archive Notes After…`, `Archived Purchase I…`, `Archive Due In` |
| Workshop | `Workshop Diary`, `Workshop Diary 2`, `Passout`, `Repair Parts`, `Parts`, `Parts RFQ 2`–`Parts RFQ 6`, `PartsRFQ_VRM_Gro…`, `Parts RFQ Supplier`, `Parts Transactions` |
| Logistics | `Due In`, `Due In Notes`, `Due In Notes 2`, `Transport Record`, `Inbound` |
| Documents | `Docs Log`, `Doc Pack Log`, `Docusion`, `Icon`, `Landing Layouts`, `Landing Layouts 2`–`4` |
| People | `Personnel`, `Roster`, `Roster Calendar`, `Payroll`, `Twilio` |
| System | `Login`, `GLOBALS`, `Dashboard`, `Live Advert Data`, `VRM Lookup`, `Key Tag Generator`, `Key Log Data`, `Table Lock` |
| Damage/appraisal | `Aptaisal`, `AptaisalDamage` (`AptaisalID`, `CreatedBy`, `DamageD` (sic), `DamageType`) |

The two damage/appraisal tables were absent from the original reconstruction and are added to the
parity matrix.

### 9.4 The `Login` table (confirmed field list)

`AccountName`, `Clock`, `CreatedBy`, `CreationTimestamp`, `ID`, `Image 1`, `ModificationTimestamp`,
`ModifiedBy`, `Password`, `Password_Mask`, `PrimaryKey`, `Username`.

**Consequence:** the legacy system keeps a second application-level credential in addition to the
FileMaker account — a **security defect (D9)** the new platform must not reproduce. Change attribution
uses `CreatedBy`/`ModifiedBy` plus row timestamps, confirming the field-level change-log requirement.

### 9.5 Interface structure (confirmed, from supplied screens)

| Pattern | Detail |
|---|---|
| Main Menu | 24 tiles: Stock, Deposit, Sold, Diary, Task, Site, Tickets, Due In, Sales, Personnel, Prev Month, Logistics, Service, New In, Part Ex, Purchase, Key Log, Tran Log, Non Retail, USL, Cashflow, Monthly, Admin |
| Vehicle record | Persistent identity rail (Key No, Stock No, VRM, Make/Model/Variant, VIN, Eng No/CC, Colour, Mileage, Reg, photo) plus tabs: **Info, Invoice, DB, Veh Data, Spec/MPI, Leads, Notes, T/K Log, Docs Log, Marketing, Admin** |
| Global chrome | Stock value, barcode scan, Scan Vehicle ID, Key No, Status, account menu, Enter a reg |
| Change stamps | Per-tab attributed lines, e.g. *"Vehicle Data Entry Completed By Ishika 15/10/2026"*, *"Doc Pack Received At Rainham By Courtney"*, *"Registered On Trade By Keerthana"* |
| Stock list | Photo, Make/Model/Variant, status pill, VRM, price, year, mileage, fuel, transmission, location, row/bay, key number |
| Make picker | 44 manufacturer logos as a selection grid, not a dropdown |

### 9.6 Fields not previously modelled

`Veh Data` confirms fields absent from the current ERD: VED band, Tax 12m/6m, **Luxury Tax**, **ULEZ
compliance**, CO₂, NOx, Euro status, driven axle, aspiration, 0–60, power (bhp/kW), torque
(Nm/lb-ft/rpm), max speed, cylinders, displacement, fuel delivery/system, urban/extra-urban/combined
MPG, fuel tank, kerb/gross weight, length/width/height, 12-row service history, and MOT history with
**mileage anomaly** and **odometer change** flags.

`Leads` confirms a full **deal builder**: cash price, add-on warranty products (e.g. 3-yr RAC Platinum
£2,000; Williams Racing Total Care £1,499), PX/deposit (less PX, settlement, PX value, cash deposit),
amount to finance, APR, and 36/48/60-month payment calculations, plus eight named finance partners
(MotoNovo, Close Brothers, Evolution Funding, Blue Motor Finance, Oodle, Tandem, Zopa, Mann Island).

These are recorded as gaps against the ERD and added to the parity matrix.

### 9.7 Tab-level detail (client-supplied screens, 2026-12-02)

Detailed captures of each vehicle tab confirm the following. These are observed values from the live
system, not proposals.

**Spec / MPI tab.** A full equipment matrix (~28 selects: alloys, sunroof, smartphone, camera,
headlights, sat-nav, HUD, parking sensors, sound system, upholstery, heated/electric seats, lane change,
Bluetooth, climate, mirrors, bootlid, steering column, keyless, cruise, ambient light, DAB, windows,
MFSW, auto headlights, rain sensors, CD player, fold rear seats, armrest). **Optional Extras carry a
"Price When New (inc VAT)"** per item (e.g. Metallic £560, BMW Live Cockpit Pro £550, sun protection
glass £300) totalling £1,410. Also **Retail Rating (39)**, **Initial Price Position (97.00%,
"Great Price")**, **Autotrader Quota (67)**, **MPI Status**, **MPI Mileage**, **ETA / Arrived on
Forecourt**, and **QR Code Printed**. Sub-tabs: `Spec`, `MPI`, `MPI Legacy`.

**Leads tab.** A lead list per vehicle (count shown, e.g. 48) with Category, Assigned To, Date, Time,
Customer Name, Mobile, Notes, Created By, Status. The follow-up screen expands a lead to Category,
Date/Time, **Advert Source** (e.g. Autotrader), Status, Created By, Assigned To, full customer contact
block, **Sale Conversion Yes/No**, and a **SMS template catalogue** of ten named messages (Viewing
Confirmation, Viewing Reminder, Handover Confirmation, Our Address, Vehicle Details, Vehicle Sold,
Bank Details, Interview Confirm, Aftersales Confirmation, Prep Centre Address).

**Diary.** Fifteen tabs: Today's Summary, Tomorrow's Summary, Leads, Follow Up, Viewing,
Delivery/Handover, Recalls, Williams/GardX, +14 Days, −14 Days, Workshop, Interviews, Wanted, All
Future, All Past. Rows carry vehicle, status pill, VRM, assigned user, time, date, customer contact,
location (e.g. Beckton, Wheel Repair) and key number. Filter by username.

**T/K Log.** Two attributed logs per vehicle: **Transport Log** (datetime, user, from → to route, e.g.
Beckton → Rainham, Prep → Beckton, MOT → Rainham) and **Key Log** (datetime, user, In/Out, including a
**"rob (Override)"** entry).

**Marketing.** The **price-change history**: an ordered list of price and date with a signed delta per
change (£147, £147, £211, £588, £270▲, £5, £5▲, £252, £130, £276), each stamped *"Last Modified By:
<user> <datetime>"*, with a **Total +/−** (£1,481). Plus Days @ USL, Days @ Current Price, Days Live,
Days in Stock, Turnaround, Retail Rating, Initial Price Position, Gross Profit, **Vendor** (e.g.
Motorway), PPC Yes/No, Labour Time, and a per-vehicle leads and tasks panel.

**Admin.** Dealer/tax panel and the profit block, plus a **WIP List** of preparation parts. Observed on
one vehicle:

| Field | Value |
|---|---|
| Status / Invoice / Vendor / Buyer / Payment | In Stock / Standard / Motorway / Sadaan / MPay |
| Price Std, Buyers Fee (inc VAT £145.76) | £14,000.00, £728.79 |
| Net Purchase, Total VAT, Grand Total | £14,000.00, £145.76, £14,874.55 |
| **USL** (Provider Lombard, Amount £11,857.50, On 21/07/2026, Off 17/11/2026, Duration 119 days, Cost £507.90) | stock funding |
| Sold Date / Sold Price | 01/12/2026 / £15,337.00 |
| **Gross Profit / Net Profit / VAT Due Std** | **£462.45 / £385.38 / £77.08** |
| WIP List | parts with £/unit, qty, sub-total, VAT, total; **Prep Cost Net £35.17** |

### 9.8 Capabilities the original planning set did not know about

| # | Capability | Evidence | Impact |
|---|---|---|---|
| N1 | **Stock funding / floorplan (USL)** with provider, advance amount, on/off dates, duration and funding cost | Admin tab, Lombard | New `stock_funding` entity + cost posting into the ledger; a real per-vehicle finance cost |
| N2 | **Preparation parts costing (WIP)** with per-line VAT and net prep cost | Admin tab | Extends the cost ledger beyond labour: parts, VAT, quantity |
| N3 | **Price-change history** with signed deltas and per-change attribution | Marketing tab | Confirms `change_log` parity; a dedicated price-history view |
| N4 | **Equipment/spec matrix and priced optional extras** | Spec tab | New `vehicle_equipment`, `vehicle_options` with "price when new" |
| N5 | **Retail rating, price position %, Autotrader quota** | Spec/Marketing | Pricing intelligence; compare-to-market |
| N6 | **SMS template catalogue** (10 named messages) | Follow-up | `notification` templates as data, not code |
| N7 | **Diary categories**: viewing, handover, recall, interview, wanted | Diary | Appointment taxonomy, not a single "appointment" |
| N8 | **Key log and transport log** with override | T/K Log | Two auditable sub-logs per vehicle |
| N9 | **Advert source and sale-conversion flag** on a lead | Follow-up | Lead attribution and funnel reporting |
| N10 | **QR/barcode printing** per vehicle | Spec tab | Key-tag/label printing parity |
| N11 | **Gross → net profit with VAT on the margin** | Admin tab | See [VAT model §5a](../product/VAT_AND_MARGIN_MODEL.md) |

### 9.9 Open items to confirm with the client

| ID | Question |
|---|---|
| UNCONF-1 | Exact base-table name for the 209-field vehicle table (stored as an encoded value in the binary) |
| UNCONF-2 | The per-set Records/Layouts/Scripts definitions behind the 23 observed privilege sets |
| UNCONF-3 | Which integrations are currently active and billable |
| UNCONF-4 | Whether the MySQL instance was ever used for application data |
| UNCONF-5 | Retention expectations for the historical change log |
| UNCONF-6 | Whether the 80 legacy accounts all need migrating, or only active staff |

These are tracked as open decisions in [DECISIONS.md](../engineering/DECISIONS.md) §5 and must not be
resolved by assumption.
