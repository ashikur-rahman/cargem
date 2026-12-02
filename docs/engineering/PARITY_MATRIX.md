# Parity Matrix — Legacy Capability to New Requirement

> **Owner:** Product & Engineering
> **Canonical artefacts:** `PAR-*` rows, parity status, milestone mapping
> **Status:** Baseline established 2026-12-02; each row is green only when its test passes
> **Last updated:** 2026-12-02
> **Related:** [LEGACY_SYSTEM_ANALYSIS.md](../legacy/LEGACY_SYSTEM_ANALYSIS.md) · [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)

---

## 1. Rule

A legacy capability is **not** considered replaced until its `PAR-` row is green, meaning the new
requirement exists, the test passes, and the capability is demonstrable in the browser. This matrix is
the definition of "no functionality left undone". Every row names the legacy source, the new
requirement family, the milestone and the current status.

Status values: `NEW` (not started), `IN PROGRESS`, `GREEN`, `DEFERRED`.

## 2. Stock, pricing and vehicle records

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-001 | Vehicle identity (VRM, VIN, engine, make/model, colour) | table 129 | FR-VEH-001 | MS-R2 | NEW |
| PAR-002 | Purchase totals, auction fee, VAT | 129, purchase invoice 133 | FR-PROC-001…006, VAT-1…7 | MS-R2 | NEW |
| PAR-003 | Advertised/retail price and 20-step price-change log | 129 | FR-VEH-006, change_log | MS-R2 | NEW |
| PAR-004 | Days in stock, turnaround, monthly cars sold | 129 | FR-DASH-001, §7.3 | MS-R2 | NEW |
| PAR-005 | Margin vs Standard scheme and per-scheme profit | 129, calculations | VAT-1…7 | MS-R2 | NEW |
| PAR-006 | MOT history (10 tests, advisories, mileage, keepers) | 129 | FR-VEH-004, FR-WORK-* | MS-R2 | NEW |
| PAR-007 | MPI inspection checklist (tyres, lights, fluids) | 129, checklists | FR-LIFE-010 | MS-R2 | NEW |
| PAR-008 | UKVD enriched vehicle data | feed | FR-INT-* | MS-R6 | NEW |

## 3. Deal, customer and finance

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-020 | Customer identity and address | 129 fields | FR-SALE-001 | MS-R3 | NEW |
| PAR-021 | Part-exchange record and less-PX | 149 | FR-SALE-002 | MS-R3 | NEW |
| PAR-022 | Finance company and application | 143 | FR-FIN-* | MS-R3 | NEW |
| PAR-023 | Commission per deal | 129, 143 | FR-FIN-* | MS-R3 | NEW |
| PAR-024 | Warranty upsell, GardX and add-ons | 129 | FR-FIN-* | MS-R3 | NEW |
| PAR-025 | Reservations and deposits | 129 status | FR-LIFE-004/005 | MS-R3 | NEW |
| PAR-026 | Sale, SOR contract, courtesy car contract | 129, 135, 136 | FR-SALE-003…005 | MS-R3 | NEW |
| PAR-027 | Declarations (deposit, SOR, courtesy, appraisal, invoice) with CRA 2015 wording | 129 | FR-SALE-* | MS-R3 | NEW |
| PAR-028 | Refund vehicle | refund table | FR-SALE-* | MS-R3 | NEW |

## 4. CRM and lead generation

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-040 | Customer interactions and notes | 179, 180 | FR-CRM-* | MS-R4 | NEW |
| PAR-041 | Tasks and appointments | 153, 142 | FR-CRM-* | MS-R4 | NEW |
| PAR-042 | Leads and lead sources ("Leads MTD") | scripts | FR-LEAD-* | MS-R4 | NEW |
| PAR-043 | AI-assisted lead qualification (suggest-only) | new | FR-AI-* | MS-R4 | NEW |

## 5. Workshop, logistics and documents

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-060 | Repair work and job cards | 187 | FR-WORK-* | MS-R5 | NEW |
| PAR-061 | Internal/external service invoices and products | 176, 134, 177, 173 | FR-WORK-* | MS-R5 | NEW |
| PAR-062 | Parts and expenses | 145, 182, 132 | FR-WORK-* | MS-R5 | NEW |
| PAR-063 | Due-in and transport records | 175, 162 | FR-WORK-* | MS-R5 | NEW |
| PAR-064 | Key-tag generation | 189 | FR-WORK-* | MS-R5 | NEW |
| PAR-065 | Document storage and retrieval | embedded images | FR-MEDIA-*, FR-AI-* | MS-R5 | NEW |
| PAR-066 | AI document search with citations | new | FR-AI-* | MS-R5 | NEW |

## 6. Integrations and administration

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-080 | Live advert data and listing publication | 168 | FR-INT-* | MS-R6 | NEW |
| PAR-081 | VRM lookup | 158 | FR-INT-* | MS-R6 | NEW |
| PAR-082 | Auction/sourcing feeds (Motorway, BCA, OpenLane, Autofinder, ALD) | integrations | FR-INT-* | MS-R6 | NEW |
| PAR-083 | SMS notifications | 171 | FR-SYS-002 | MS-R6 | NEW |
| PAR-084 | Income/expense cash and accounts | 137-140, 181 | FR-FIN-* | MS-R6 | NEW |
| PAR-085 | Cashflow and monthly overhead | 141, 185 | FR-FIN-* | MS-R6 | NEW |
| PAR-086 | Company details and global settings | 150, 169 | FR-SYS-001 | MS-R1 | NEW |

## 7. HR and people

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-100 | Personnel records | 166 | FR-HR-001 | MS-R7 | NEW |
| PAR-101 | Rota and roster calendar | 152, 183 | FR-HR-002 | MS-R7 | NEW |
| PAR-102 | Holidays | personnel/roster | FR-HR-003 | MS-R7 | NEW |
| PAR-103 | Absence management | personnel/roster | FR-HR-004 | MS-R7 | NEW |
| PAR-104 | Payroll | 184 | FR-PAY-* | Post-cutover | DEFERRED |

## 8. Access, change history and platform

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-120 | Login and per-user change logging | 186, logs | FR-AUTH-*, FR-RBAC-* | Delivered (MS-1) | GREEN |
| PAR-121 | FileMaker privilege sets (28 named sets) | privilege dialog | FR-RBAC-*, ADR-042 | MS-R1 | NEW |
| PAR-122 | Menu/interface control per role | privilege sets | FR-ADMIN-*, ADR-043 | MS-R1 | NEW |
| PAR-123 | Fast change logs (who changed what) | logs | FR-AUD-*, ADR-040 | MS-R1 | NEW |
| PAR-124 | Remote performance | client report | NFR-001…003 | Continuous | NEW |

## 9. Coverage

| Status | Count |
|---|---|
| GREEN | 1 |
| NEW | 41 |
| DEFERRED | 1 |
| **Total** | **43** |

Deferred rows are recorded, not dropped: `PAR-104` (payroll) returns when payroll is scheduled. Any
new legacy capability discovered from client material is **added** to this matrix with the next `PAR-`
number, never reusing an existing one.
