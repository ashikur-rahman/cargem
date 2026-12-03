# Legacy to New Mapping

> **Owner:** Database Architecture
> **Canonical artefacts:** legacy table/field disposition, normalisation decisions
> **Status:** First pass, from direct inspection of the live system (2026-12-02)
> **Last updated:** 2026-12-02
> **Related:** [LEGACY_SYSTEM_ANALYSIS.md](./LEGACY_SYSTEM_ANALYSIS.md) · [MIGRATION_STRATEGY.md](./MIGRATION_STRATEGY.md) · [ERD.md](../architecture/ERD.md) · [PARITY_MATRIX.md](../engineering/PARITY_MATRIX.md)

---

## 1. Purpose

The legacy system stores everything about a deal on one wide vehicle record. This document records,
group by group, **where each legacy field goes** in the new model, and why. Disposition values:

| Disposition | Meaning |
|---|---|
| `KEEP` | Field carried across as a column on the mapped entity |
| `SPLIT` | One legacy field becomes a column on a different, normalised entity |
| `DERIVE` | Not stored; computed from other data (a view) |
| `DROP` | Deliberately not carried across, with a reason |
| `NEW` | Required by the new platform; has no legacy source |

## 2. The vehicle record

The legacy vehicle record is a single wide entity with ~209 fields spread across tabs. Tabs observed:
**Info, Invoice, DB, Veh Data, Spec/MPI, Leads, Notes, T/K Log, Docs Log, Marketing, Admin.**

| Legacy group (tab) | New entity | Disposition notes |
|---|---|---|
| Identity rail — Key No, Stock No, VRM, VIN, Eng No, Eng CC, Make, Model, Variant, Colour, Mileage, Reg date | `vehicles` | `KEEP`, but `make`/`model` become FKs to `vehicle_makes`/`vehicle_models` (ADR-005). `Key No` becomes `stock_key_no` (numeric handle staff quote). |
| Info — V5C, Doc Ref, MOT expiry/cert, VOSA verified, advisory, transmission, engine, Tax Band, Tax 12m/6m, Lux Tax, ULEZ, previous keeper, acquisitions | `vehicles` + `vehicle_mot` | `KEEP` scalars on `vehicles`; **service/MOT rows** `SPLIT` to `vehicle_mot`, `vehicle_service_history` |
| Invoice — Invoice Type, Sale Type, Price, Discount, Sub Total, Options Total, Total Price | `sales` | `SPLIT` — the legacy vehicle record embeds sale terms; these belong to the sale, not the vehicle |
| Invoice — Deductions: Less PX, Settlement, PX Value, Sub Total, HP/PCP, Balance | `sales` + `part_exchanges` | `SPLIT`; PX figures go to a first-class `part_exchanges` entity |
| Invoice — Payments: Cash, Debit, Credit, Online, Bank Transfer, Balance Due | `sale_payments` (new) | `SPLIT`; needed for the payment ledger |
| Customer details — Title, First, Surname, House No, Building, Address, Town, City/County, Postcode, Mobile, email, Tel Other, Source, GDPR | `customers` | `SPLIT` — the single biggest normalisation win; one customer, many vehicles |
| Finance — Finance Comm, Agreement No, Admin Fee, Warranty, Williams/GardX | `finance_applications` + `deal_addons` | `SPLIT` |
| Part-exchange block — VRM, Make, Model, Variant, VIN, Eng No/CC, Colour, Mileage, Reg, Postcode | `part_exchanges` | `SPLIT`; the PX vehicle is its own record, not a field group |
| Veh Data — VED band, CO₂, NOx, Euro, axle, aspiration, 0–60, power, torque, speed, cylinders, displacement, MPG set, weights, dimensions | `vehicle_specifications` | `KEEP` but `SPLIT` into a dedicated spec entity; most are UKVD-sourced and re-fetched |
| Spec/MPI — tyre tread per wheel, lights, fluids, sensors, checklists | `vehicle_inspections` + `vehicle_inspection_items` | `KEEP` structurally; MPI becomes a snapshot record (FR-LIFE-010) |
| Leads — price, add-on options, PX/deposit, amount to finance, APR, monthly terms | `deal_quotes` (new) | `SPLIT`; a quote is a record, not fields on the vehicle |
| Notes — internal/aftersales notes | `notes` | `KEEP`; notes become rows with author and timestamp |
| T/K Log, Docs Log | `document_log`, `vehicle_documents` | `KEEP`; document events become an auditable log |
| Marketing | `listings` (new) | `NEW` shape; legacy `Live Advert Data` feeds it |
| Admin — admin fee, print options | `deal_addons`, `system_settings` | `SPLIT` |

## 3. New entities with no legacy equivalent

| Entity | Why it exists |
|---|---|
| `change_log` | Field-level change history with cross-record search (ADR-040). Legacy had row-level `ModifiedBy` only. |
| `privilege_sets`, `privilege_grants`, `menu_items` | Runtime-editable access control (ADR-042/043), modelled on what FileMaker does natively. |
| `part_exchanges` | Normalised out of the vehicle record. |
| `finance_applications`, `deal_addons` | Commissions and products as first-class revenue. |
| `deal_quotes` | The deal builder was embedded in the vehicle record. |
| `vehicle_specifications` | UKVD payload, re-fetchable rather than frozen. |
| `listings` | Publication state per channel (AutoTrader, CarGuru). |
| `hr_employees`, `hr_contracts`, `hr_shifts`, `hr_rota`, `hr_holidays`, `hr_absences` | Rota/holiday/absence parity, HR-only scope (ADR-038). |
| `stock_funding` | Floorplan/USL advance: provider, amount, on/off dates, duration, funding cost. Observed on the Admin tab (Lombard). |
| `prep_parts` / `wip_items` | Preparation parts with quantity, unit price, VAT rate and net. Observed as the "WIP List". |
| `vehicle_equipment` | The ~28-select equipment matrix (alloys, sat-nav, camera, seats, climate …). |
| `vehicle_options` | Priced optional extras with "price when new (inc VAT)". |
| `price_history` | Ordered price changes with signed deltas and per-change attribution. |
| `appointments` (categorised) | Diary entries typed as viewing, handover, recall, interview, wanted. |
| `key_log`, `transport_log` | Per-vehicle In/Out key movements and movement routes, both attributed. |
| `sms_templates` | The ten named SMS messages, held as data. |
| `lead_attribution` | Advert source and sale-conversion flag on a lead. |

## 3a. Due-In module disposition

The `Due In` table group maps to `purchase_due_ins` and its children. Full field priorities are owned
by [the Due-In module specification](../product/modules/M-DUE_IN.md).

| Legacy | New | Disposition |
|---|---|---|
| `Due In` (one row per purchase) | `purchase_due_ins` | `KEEP` — status, scheme, price, vendor, funder, seller reference |
| `Due In Notes`, `Due In Notes 2` | `notes` linked to the due-in | `SPLIT` |
| Buyer's fee / VAT, transport fee / VAT, assured fee / VAT, total VAT, grand total | `due_in_fees` + computed | `SPLIT`; totals become `DERIVE` |
| Seller name, address, phone, email | `customers` (seller role) | `SPLIT` — reuse the contact shape |
| Seller sort code / account number | `seller_bank_details` | `SPLIT`, encrypted at rest |
| Collection date, time from/to, on-site drop-off | `due_in_collection` | `KEEP` |
| Vendor, funder | `vendors`, `funders` | `SPLIT` to reference data |
| VRM lookup result (previously transient) | `vehicle_lookups` | `NEW` persistence — the 20p cache |
| Buying invoice image | `due_in_documents` | `NEW` — OCR input |
| Colour key 1–9, traffic-light dot | — | `DROP` (layout artefacts) |

## 3b. New In module disposition

Specification owned by [M-NEW_IN](../product/modules/M-NEW_IN.md). Covers the vehicle from arrival to
forecourt-readiness; **Stock is a separate, later module**.

| Legacy | New | Disposition |
|---|---|---|
| Stock brand grid and brand list | derived from `vehicle_makes` / `vehicle_models` | `DERIVE` — a filter, not a data set |
| `New In` status | legacy status name retained (mapping pending `OD-NEWIN-1`) | `KEEP` with caution |
| Vehicle Location, arrival date | `vehicles.stock_location_id`, `arrived_on_forecourt` | `KEEP` |
| 11 tabs on one record | `vehicle_tabs` config + section grouping | `DERIVE` layout from configuration |
| Modification log | `change_log` filtered by entity | `REUSE` — no new store |
| Deal Builder fields (add-ons, PX, finance, APR, terms) | `deal_quotes` + `quote_lines` | `SPLIT`, versioned |
| Printed quote | generated document from `deal_quotes` | `NEW` as a first-class artefact |
| MPI / HC fields on vehicle | `vehicle_inspections` with typed inspection kind | `SPLIT` to records, referenced by fields |
| MPI line-item RAG states | `inspection_items` (3-state + note) | `KEEP` structurally |
| Document pack | `vehicle_documents` with categories | `KEEP`, service history first |
| Transportation buttons | `transport_log` entries / actions | `SPLIT` |
| Live on Trade | `vehicles.live_on_trade` | `KEEP`, distinct from publication |

## 3c. Logistics module disposition

Specification owned by [M-LOGISTICS](../product/modules/M-LOGISTICS.md).

| Legacy | New | Disposition |
|---|---|---|
| Site list (Beckton, Canning Town/Prep, Rainham, Thames) | `sites` with a purpose type and geo boundary | `KEEP`, promoted to reference data |
| Logistics worklist grouping | derived from `current_location_id` + logistics status | `DERIVE` |
| Logistics status (Priority, Next, Handover, Delivery, Viewing, In Que) | `logistics_status` reference data, separate field | `KEEP` — explicitly not merged into vehicle status |
| Current Location | `vehicles.current_location_id` | `KEEP` |
| Move To | `move_to_site_id` (intention) | `KEEP`, distinct from current location |
| Location Change route buttons | configured routes + `vehicle_movements` | `SPLIT` to data |
| MPI / HC indicator squares | derived from inspection records | `DERIVE` — never a stored display flag |
| MOT expiry colour | configured threshold on `mot_expiry` | `KEEP` |
| Task indicator | derived from open tasks | `DERIVE` |
| Manual driver location change | `vehicle_location_history` + audit | `KEEP` |
| Geo-fenced automatic tracking | `location_events`, `driver_vehicle_assignments` | `NEW` — no legacy equivalent |

## 4. Fields deliberately not carried across

| Legacy field | Reason |
|---|---|
| `Login.Password`, `Login.Password_Mask` | A second application credential; a security defect. New platform uses one identity store with Argon2id (ADR-002). |
| `Login.Image 1` | Container field holding a per-account image; no business value. |
| Duplicated table occurrences (`Hitlop 2`–`5`, `Task 2`–`6`, `Notes Internal 2/3`, `WIP 2/3`) | FileMaker layout variants reading the same base table; collapse to one entity each. |
| `CreatedBy`/`ModifiedBy`/`CreationTimestamp`/`ModificationTimestamp` on every row | Replaced by the platform-wide audit + `change_log` (ADR-040). Data is migrated where it carries history. |
| `AptaisalDamage.DamageD` | Typo of `DamageData`; migrate the values, correct the name. |

## 5. Open mapping questions

| ID | Question | Blocks |
|---|---|---|
| MAP-1 | Do the 80 legacy accounts map to staff, contractors, or historical records? | MS-R1 |
| MAP-2 | Is `Key No` stable and unique across the 286k rows, or reused? | MS-R2 |
| MAP-3 | Which archive tables hold live-vs-historical data that must migrate? | MS-R0 |
| MAP-4 | Is `Sales` on the vehicle record the canonical sale, or is the `Sold` table? Both exist. | MS-R3 |
| MAP-5 | Should UKVD spec data be migrated or re-fetched from the provider on demand? | MS-R2 |

These are added to [DECISIONS.md §5](../engineering/DECISIONS.md) as open items and must not be
resolved by assumption.
