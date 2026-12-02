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

## 9. Open items to confirm with the client

| ID | Question |
|---|---|
| UNCONF-1 | Exact base-table name for table 129 (stored as an encoded value in the binary) |
| UNCONF-2 | The per-set privilege definitions behind the 28 named privilege sets |
| UNCONF-3 | Which integrations are currently active and billable |
| UNCONF-4 | Whether the MySQL instance was ever used for application data |
| UNCONF-5 | Retention expectations for the historical change log |

These are tracked as open decisions in [DECISIONS.md](../engineering/DECISIONS.md) §5 and must not be
resolved by assumption.
