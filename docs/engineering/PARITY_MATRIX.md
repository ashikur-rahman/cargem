# Parity Matrix — Legacy Capability to New Requirement

> **Owner:** Product & Engineering
> **Canonical artefacts:** `PAR-*` rows, parity status, milestone mapping
> **Status:** Baseline established 2026-12-02; each row is green only when its test passes
> **Last updated:** 2026-12-02
> **Related:** [LEGACY_SYSTEM_ANALYSIS.md](../legacy/LEGACY_SYSTEM_ANALYSIS.md) · [PRODUCT_REQUIREMENTS.md](../product/PRODUCT_REQUIREMENTS.md) · [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)

---

## 0. Module walkthroughs

Captured one module at a time with the client (2026-12-02 onward). Each module gets its own
specification under `docs/product/modules/` and its own `PAR-` block here.

| Module | Specification | Parity rows | State |
|---|---|---|---|
| Due-In (purchase intake) | [M-DUE_IN](../product/modules/M-DUE_IN.md) | PAR-130…137 | Walkthrough complete |
| New In (record, arrival, preparation) | [M-NEW_IN](../product/modules/M-NEW_IN.md) | PAR-140…151 | Walkthrough in progress |
| Logistics (movement between sites) | [M-LOGISTICS](../product/modules/M-LOGISTICS.md) | PAR-160…178 | Walkthrough in progress |
| **Existing logistics application** | [EXISTING_LOGISTICS_APP](../legacy/EXISTING_LOGISTICS_APP.md) | PAR-170…178 | **Parity target — already working** |
| Booking, diary and part exchange | [M-BOOKING](../product/modules/M-BOOKING.md) | PAR-180…190 | Walkthrough complete |
| **CRM, leads and routing** | [M-CRM](../product/modules/M-CRM.md) | PAR-191…206 | Walkthrough complete |
| **Automatic jobs** | [M-JOBS](../product/modules/M-JOBS.md) | PAR-212…215 | Specified |
| **Mobile apps** | [M-MOBILE](../product/modules/M-MOBILE.md) | PAR-207…211 | Specified |
| **Admin metrics** | [M-METRICS](../product/modules/M-METRICS.md) | PAR-216 | Specified |
| **Deal settlement and invoice** | [M-PAYMENT](../product/modules/M-PAYMENT.md) | PAR-217…219 | Specified |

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
| PAR-009 | VED band, tax 12m/6m, luxury tax, ULEZ compliance | Veh Data tab | FR-VEH-* | MS-R2 | NEW |
| PAR-010 | Performance and dimensions block (power, torque, MPG, weights, dimensions) | Veh Data tab | FR-VEH-* | MS-R2 | NEW |
| PAR-011 | Service history (12 rows) and MOT mileage-anomaly / odometer-change flags | Veh Data tab | FR-VEH-004, FR-WORK-* | MS-R2 | NEW |
| PAR-012 | Damage appraisal records (Aptaisal / AptaisalDamage) | appraisal tables | FR-WORK-* | MS-R5 | NEW |
| PAR-013 | **Stock funding / floorplan (USL)** — provider, advance, on/off dates, duration, cost | Admin tab | FR-PROC-*, FR-FIN-* | MS-R3 | NEW |
| PAR-014 | Preparation parts costing (WIP) with per-line VAT and net prep cost | Admin tab | FR-LIFE-011 | MS-R2 | NEW |
| PAR-015 | Price-change history with signed deltas and per-change attribution | Marketing tab | FR-VEH-006, ADR-040 | MS-R2 | NEW |
| PAR-016 | Equipment matrix and priced optional extras ("price when new inc VAT") | Spec tab | FR-VEH-001 | MS-R2 | NEW |
| PAR-017 | Retail rating, initial price position %, Autotrader quota | Spec/Marketing | FR-DASH-*, FR-INT-* | MS-R6 | NEW |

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
| PAR-029 | Deal builder: warranty/add-on products, PX/deposit, APR, 36/48/60-month terms | Leads tab | FR-FIN-* | MS-R3 | NEW |
| PAR-030 | Named finance partners (MotoNovo, Close Brothers, Evolution, Blue, Oodle, Tandem, Zopa, Mann Island) | Leads tab | FR-FIN-* | MS-R3 | NEW |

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

## 8. Due-In purchase intake

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-130 | Due-In worklist grouped by collection date with balances and days-to-collection | Due In | FR-DUE-010 | MS-R3 | NEW |
| PAR-131 | Create a purchase from a VRM with paid lookup and data reuse | Due In, VRM Lookup | FR-DUE-001, FR-DUE-002 | MS-R3 | NEW |
| PAR-132 | Purchase price, scheme, vendor, funder, method and fee lines with VAT flags | Due In | FR-DUE-004, FR-DUE-005 | MS-R3 | NEW |
| PAR-133 | Seller details, collection address, alternative address, Invoice To, bank details | Due In | FR-DUE-006, FR-DUE-013 | MS-R3 | NEW |
| PAR-134 | Pay gate and paid stamp; atomic Add to Stock and Create Purchase Invoice | Due In | FR-DUE-008, FR-DUE-009 | MS-R3 | NEW |
| PAR-135 | HPI-checked and on-finance compliance flags | Due In | FR-DUE-011 | MS-R3 | NEW |
| PAR-136 | SMS to the seller from a named template | Due In, Twilio | FR-DUE-014 | MS-R3 | NEW |
| PAR-137 | OCR of the buying invoice to populate fees and addresses (new capability) | new | FR-DUE-007 | MS-R3 | NEW |

## 8a. New In record and preparation

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-140 | Brand grid and model-family stock list | Stock | FR-NEWIN-004 | MS-R3 | NEW |
| PAR-141 | Stock-In creates vehicle + Valeting task at `New In` | New In | FR-NEWIN-001 | MS-R3 | NEW |
| PAR-142 | Arrival action, Auction In, Arrived on Forecourt date | New In | FR-NEWIN-002 | MS-R3 | NEW |
| PAR-143 | Purchase-to-arrival delivery metric | reporting need | FR-NEWIN-003 | MS-R3 | NEW |
| PAR-144 | Eleven-tab vehicle record with role-based tab visibility | vehicle record | FR-NEWIN-005, FR-NEWIN-006 | MS-R3 | NEW |
| PAR-145 | Document attachment with service history prioritised | document pack | FR-NEWIN-007 | MS-R3 | NEW |
| PAR-146 | Registration on trade / Live on Trade | Info tab | FR-NEWIN-008 | MS-R3 | NEW |
| PAR-147 | Invoice modification log (super admin / assigned person) | Invoice tab | FR-NEWIN-009 | MS-R3 | NEW |
| PAR-148 | Deal Builder with add-ons, deposit, finance and printable quote | DB tab | FR-NEWIN-010, FR-NEWIN-011, FR-NEWIN-012 | MS-R3 | NEW |
| PAR-149 | MPI 48-working-hour deadline and overdue view | MPI | FR-NEWIN-013 | MS-R3 | NEW |
| PAR-150 | Tablet-only MPI and Health Check completion | MPI iPad | FR-NEWIN-014, FR-NEWIN-015 | MS-R3 | NEW |
| PAR-151 | New In worklist grouped by location | New In Cars | FR-NEWIN-016 | MS-R3 | NEW |

## 8b. Logistics and vehicle movement

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-160 | Logistics worklist by location with priority groups and counts | Logistics | FR-LOG-001, FR-LOG-002 | MS-R6 | NEW |
| PAR-161 | Logistics status separate from vehicle status | Logistics | FR-LOG-003 | MS-R6 | NEW |
| PAR-162 | Current location vs Move To | Logistics | FR-LOG-004 | MS-R6 | NEW |
| PAR-163 | Manual location change by route button, colour-coded | Logistics | FR-LOG-005 | MS-R6 | NEW |
| PAR-164 | MPI and health-check indicators on the worklist | Logistics | FR-LOG-006 | MS-R6 | NEW |
| PAR-165 | MOT expiry colour warning and open-task indicator | Logistics | FR-LOG-013, FR-LOG-014 | MS-R6 | NEW |
| PAR-166 | Movement for MOT | Logistics | FR-LOG-015 | MS-R6 | NEW |
| PAR-167 | **Geo-fenced automatic departure and arrival** (no legacy equivalent) | new | FR-LOG-009, FR-LOG-010, FR-LOG-011, FR-LOG-012 | MS-R6 | NEW |
| PAR-168 | In-transit state and stalled-movement alert | new | FR-LOG-007, FR-LOG-008 | MS-R6 | NEW |
| PAR-169 | **Job-based dispatch** — delivery or pickup per vehicle, with drop-offs (replaces trip model) | existing logistics app | FR-LOG-009, FR-LOG-016, FR-LOG-012a, FR-LOG-012b | MS-R6 | NEW |
| PAR-170 | **Live driver tracking on a map** with per-driver status | existing logistics app | FR-LOG-017, FR-LOG-024 | MS-R6 | NEW |
| PAR-171 | **Driver app workflow** — start, leave yard, arrive, with odometer and damage check | existing logistics app | FR-LOG-017, FR-LOG-025 | MS-R6 | NEW |
| PAR-172 | **Driving-time allowance vs Google estimate**, stops excluded, excess as overtime | existing logistics app | FR-LOG-018 | MS-R6 | NEW |
| PAR-173 | **Route replay** of the actual path taken | existing logistics app | FR-LOG-017 | MS-R6 | NEW |
| PAR-174 | **Vehicle appraisal queue** — accepted / with issues / rejected, damages marked | existing logistics app | FR-LOG-019 | MS-R6 | NEW |
| PAR-175 | **Yard map** with rows, sections and reg search | existing logistics app | FR-LOG-020 | MS-R6 | NEW |
| PAR-176 | **Bodywork kanban** by provider with price approval and history | existing logistics app | FR-LOG-021 | MS-R6 | NEW |
| PAR-177 | **Driver shifts and rota** with hours, fuel cards, copy last week | existing logistics app | FR-LOG-022 | MS-R6 | NEW |
| PAR-178 | **App-access roles** with first-sign-in code and view-as preview | existing logistics app | FR-LOG-023 | MS-R6 | NEW |

## 8c. Booking, diary and part exchange

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-180 | Booking with a payment that also holds the vehicle | Diary / booking | FR-BOOK-001, FR-BOOK-002 | MS-R3 | NEW |
| PAR-181 | Booking record: category, date, time, advert source, status, assigned to | Booking form | FR-BOOK-003 | MS-R3 | NEW |
| PAR-182 | Booking confirmed vs customer on site | Booking form | FR-BOOK-004 | MS-R3 | NEW |
| PAR-183 | Ten SMS templates with per-message send state | Booking form | FR-BOOK-005 | MS-R3 | NEW |
| PAR-184 | Sale conversion recorded on the booking | Booking form | FR-BOOK-006 | MS-R3 | NEW |
| PAR-185 | Category and advert-source vocabularies | Pickers | FR-BOOK-007 | MS-R3 | NEW |
| PAR-186 | Diary as one list with fifteen filter headings | Diary | FR-BOOK-008, FR-BOOK-009, FR-BOOK-010 | MS-R3 | NEW |
| PAR-187 | Part-exchange query from a VRM lookup with a condition form | PX query | FR-BOOK-011, FR-BOOK-018 | MS-R3 | NEW |
| PAR-188 | Provisional STC value beside AutoTrader and WBAC references | PX query | FR-BOOK-012, FR-BOOK-013 | MS-R3 | NEW |
| PAR-189 | PX accepted into stock or as a deduction against the deal; SOR path | PX destinations | FR-BOOK-014, FR-BOOK-015, FR-BOOK-016 | MS-R3 | NEW |
| PAR-190 | Two simultaneous bookings resolved to one holder | concurrency need | FR-BOOK-017 | MS-R3 | NEW |

## 9. Access, change history and platform

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-120 | Login and per-user change logging | 186, logs | FR-AUTH-*, FR-RBAC-* | Delivered (MS-1) | GREEN |
| PAR-121 | FileMaker privilege sets (23 observed, 80 accounts) | privilege dialog | FR-RBAC-*, ADR-042 | MS-R1 | NEW |
| PAR-122 | Menu/interface control per role | privilege sets | FR-ADMIN-*, ADR-043 | MS-R1 | NEW |
| PAR-123 | Fast change logs (who changed what) | logs | FR-AUD-*, ADR-040 | MS-R1 | NEW |
| PAR-124 | Remote performance | client report | NFR-001…003 | Continuous | NEW |
| PAR-125 | Main Menu 24-tile navigation | Main Menu | ROUTE-* | MS-R2 | NEW |
| PAR-126 | Per-tab attributed change stamps ("by Ishika, 15/10/2026") | tab footers | ADR-040 | MS-R1 | NEW |
| PAR-127 | Manufacturer logo picker (44 makes) | make picker | FR-VEH-001 | MS-R2 | NEW |

## 8b. CRM and leads

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-191 | Leads tab per vehicle: category, date, time, name, assigned, status | Leads tab | FR-CRM-001, FR-CRM-010 | MS-R4 | NEW |
| PAR-192 | Lead source recorded and weighted per channel | Leads / API | FR-CRM-001, FR-CRM-005 | MS-R4 | NEW |
| PAR-193 | Lead routed manager → controller → representative | sales structure | FR-CRM-006, FR-CRM-007 | MS-R4 | NEW |
| PAR-194 | AutoTrader, CarGuru, eBay and website lead intake | integrations | FR-CRM-001, FR-CRM-002 | MS-R4 | NEW |
| PAR-195 | Customer profile created from a lead; multiple interested vehicles | Leads tab | FR-CRM-008, FR-CRM-010 | MS-R4 | NEW |
| PAR-196 | Conversation history retained with AI summary | Leads tab, SMS | FR-CRM-011, FR-CRM-012 | MS-R4 | NEW |
| PAR-197 | Notes section on every tab | tab footers | FR-CRM-015 | MS-R4 | NEW |
| PAR-198 | T/K Log: vehicle movement and key in/out | T/K Log tab | FR-CRM-016 | MS-R4 | NEW |
| PAR-199 | Docs Log preserved from New In | Docs Log tab | FR-CRM-017 | MS-R4 | NEW |
| PAR-200 | Marketing price ledger with signed deltas and modifier stamp | Marketing tab | FR-CRM-018 | MS-R4 | NEW |
| PAR-201 | Retail rating, price position, gross profit, days metrics | Marketing tab | FR-CRM-020 | MS-R4 | NEW |
| PAR-202 | Purchase/on-site/images/live dates with derived intervals | Stats panel | FR-CRM-020 | MS-R4 | NEW |
| PAR-203 | Deal Builder: cash, add-ons, PX, deposit, finance, monthly figures | DB tab | FR-BOOK-*, FR-CRM-009 | MS-R3 | NEW |
| PAR-204 | Funded stock settlement surfaced at highest priority | Due-In list | FR-CRM-021, FR-CRM-022 | MS-R3 | NEW |
| PAR-205 | Admin tab: tax point, sundries, USL funding, profit/loss, WIP list | Admin tab | FR-CRM-* | MS-R4 | NEW |
| PAR-206 | Multiple viewings per vehicle, one hold per reservation | booking | FR-BOOK-019 | MS-R3 | NEW |

## 8c. Automatic jobs, mobile apps and metrics

| PAR | Legacy capability | Source | New requirement | Milestone | Status |
|---|---|---|---|---|---|
| PAR-207 | Driver app with jobs and checkpoint taps | driver app | FR-MOB-001, FR-MOB-002 | MS-R5 | NEW |
| PAR-208 | Offline queueing with honest sent/queued state | driver app | FR-MOB-003 | MS-R5 | NEW |
| PAR-209 | Manual location correction by a driver | driver app | FR-MOB-005 | MS-R5 | NEW |
| PAR-210 | Workshop task list with parts readiness | workshop | FR-MOB-006 | MS-R5 | NEW |
| PAR-211 | MPI and health check on a tablet | tablet | FR-MOB-008 | MS-R5 | NEW |
| PAR-212 | Automatic job when a viewing deadline requires a move | new | FR-JOB-001 | MS-R5 | NEW |
| PAR-213 | Automatic job when parts arrive | new | FR-JOB-002 | MS-R5 | NEW |
| PAR-214 | One open job per vehicle per destination | new | FR-JOB-005, FR-JOB-006 | MS-R5 | NEW |
| PAR-215 | Job at-risk and overdue escalation | new | FR-JOB-008, FR-JOB-009 | MS-R5 | NEW |
| PAR-216 | Admin metrics: washes, cash, sales, stock ageing | Admin tab, marketing stats | FR-MET-001…008 | MS-R5 | NEW |
| PAR-217 | Deal deductions: PX balance, discount, reservation deposit | Invoice tab | FR-PAY-004…006 | MS-R3 | NEW |
| PAR-218 | Cash and bank transfer on one deal | Invoice tab payments | FR-PAY-003 | MS-R3 | NEW |
| PAR-219 | Invoice issued only at zero balance | new | FR-PAY-002 | MS-R3 | NEW |
| PAR-220 | Parts purchase initiated by a manager or supervisor | workshop | FR-NEWIN-090 | MS-R5 | NEW |
| PAR-221 | Viewing site fixed to Rainham, a job for every car not there | booking | FR-JOB-010 | MS-R5 | NEW |
| PAR-222 | Category picker in five business groups with separators | Booking Details | FR-BOOK-020 | MS-R3 | NEW |
| PAR-223 | Diary `Open`/`Closed` with closed rows retained and greyed | Diary | FR-BOOK-021 | MS-R3 | NEW |
| PAR-224 | Vehicle stock status pill on the diary row | Diary | FR-BOOK-022 | MS-R3 | NEW |
| PAR-225 | Arrival shown as location `Onsite` | Diary | FR-BOOK-023 | MS-R3 | NEW |
| PAR-226 | Car-side diary entries with no customer | Diary | FR-BOOK-024 | MS-R3 | NEW |
| PAR-227 | Filter By Username | Diary | FR-BOOK-026 | MS-R3 | NEW |
| PAR-228 | Preset narrows, category grouping survives inside it | Diary | FR-BOOK-027 | MS-R3 | NEW |
| PAR-229 | PX Query List grouped by month with an outcome column | Part Exchange Query List | FR-BOOK-028…031 | MS-R3 | NEW |
| PAR-230 | VRM plus `+` fetches by API and opens the evaluation page | Part Exchange Query | FR-BOOK-033 | MS-R3 | NEW |
| PAR-231 | Evaluation questions: condition grade, warning lights, service history, logbook, spare key, finance | Part Exchange Query | FR-BOOK-034 | MS-R3 | NEW |
| PAR-232 | MOT history with anomaly flags and per-record advisories | Part Exchange Query | FR-BOOK-035 | MS-R3 | NEW |
| PAR-233 | Full DVLA-style specification panel | Part Exchange Query | FR-BOOK-036 | MS-R3 | NEW |
| PAR-234 | Modification Log — who changed what, when | Part Exchange Query | FR-BOOK-037 | MS-R3 | NEW |
| PAR-235 | Several PXs per booking, and PX with no booking | Booking Details | FR-BOOK-038 | MS-R3 | NEW |
| PAR-236 | Attributed notes with author and timestamp | Booking Details | FR-BOOK-039, FR-BOOK-040 | MS-R3 | NEW |
| PAR-237 | Reservation queue, first come first served, advancing automatically | new | FR-CRM-025, FR-CRM-026 | MS-R3 | NEW |
| PAR-238 | £99 refund via Stripe on release, and remaining customers notified | new | FR-CRM-027, FR-CRM-028 | MS-R3 | NEW |
| PAR-239 | Lead temperature cold, warm, hot | Leads | FR-CRM-031, FR-CRM-032 | MS-R3 | NEW |
| PAR-240 | Fresh 2-day decision window on promotion | new | FR-CRM-033, FR-CRM-034 | MS-R3 | NEW |
| PAR-241 | Manager deadline extension with a reason | new | FR-CRM-035 | MS-R3 | NEW |
| PAR-242 | Full £99 refund, idempotent, confirmed by Stripe | new | FR-CRM-036, FR-CRM-037 | MS-R3 | NEW |
| PAR-243 | Rejoin only at the back after a refund | new | FR-CRM-038, FR-CRM-039 | MS-R3 | NEW |
| PAR-244 | Stripe for online refunds only; non-Stripe refunded out-of-band | new | FR-CRM-040 | MS-R3 | NEW |
| PAR-245 | SMS for urgency, email for record, with delivery tracking | SMS Options | FR-CRM-041…043 | MS-R3 | NEW |
| PAR-246 | Vehicle returns to In Stock when all decline | new | FR-CRM-045, FR-CRM-049 | MS-R3 | NEW |
| PAR-247 | Individual review of outstanding bookings before refunding on sale | new | FR-CRM-046, FR-CRM-051 | MS-R3 | NEW |
| PAR-248 | Manager can manually reorder the reservation queue | new | FR-CRM-047, FR-CRM-048 | MS-R3 | NEW |
| PAR-249 | Hot leads highlighted without affecting queue order | Leads | FR-CRM-050 | MS-R3 | NEW |
| PAR-250 | Reserved £99, then Deposit at £500, then Sold | new | FR-PAY-014…018 | MS-R3 | NEW |
| PAR-251 | Separate £99 and £401 transactions with a combined display | new | FR-PAY-014, FR-PAY-015 | MS-R3 | NEW |
| PAR-252 | £401 non-refundable, £99 on its own terms | new | FR-PAY-016 | MS-R3 | NEW |
| PAR-253 | Deposit order form generated and emailed | new | FR-PAY-017 | MS-R3 | NEW |
| PAR-254 | Centrally configured document templates with versions | new | FR-DOC-001…004 | MS-R3 | NEW |
| PAR-255 | Signature required per template, with evidence | new | FR-DOC-005 | MS-R3 | NEW |
| PAR-256 | Distance sale always carries the cancellation document | new | FR-DOC-006, FR-DOC-007 | MS-R3 | NEW |
| PAR-257 | Global VAT and dealer margin settings | settings | FR-SET-001…004 | MS-R2 | NEW |
| PAR-258 | Internal CRM reminders, no calendar dependency | new | FR-ACT-001…005 | MS-R3 | NEW |
| PAR-259 | Lead board drag-and-drop between stages | new | FR-PIPE-001…003 | MS-R3 | NEW |
| PAR-260 | Deal board drag-and-drop between stages | new | FR-PIPE-001, FR-PIPE-006 | MS-R3 | NEW |
| PAR-261 | Configurable pipeline stages with probability and rotting days | reference screens | FR-CFG-006, FR-CFG-008 | MS-R3 | NEW |
| PAR-262 | Pre-set configuration can be added to but never deleted | reference screens | FR-CFG-001, FR-CFG-002, FR-CFG-011 | MS-R3 | NEW |
| PAR-263 | Custom lead and deal fields with groups and required/important | reference screens | FR-CFG-003…005 | MS-R3 | NEW |
| PAR-264 | Lost reasons with an optional comment and free-form toggle | reference screens | FR-CFG-009, FR-CFG-010 | MS-R3 | NEW |
| PAR-265 | Configurable activity types with active toggles | reference screens | FR-CFG-011 | MS-R3 | NEW |
| PAR-266 | Coloured labels from a palette | reference screens | FR-CFG-012 | MS-R3 | NEW |
| PAR-267 | Saved filters with ALL/ANY groups and visibility | reference screens | FR-CFG-013, FR-CFG-014 | MS-R3 | NEW |
| PAR-268 | One filterable record history from the change log | reference screens | FR-CFG-015, FR-CFG-016 | MS-R3 | NEW |
| PAR-269 | In-app email logging against a deal | reference screens | FR-CFG-017 | MS-R3 | NEW |
| PAR-270 | Connector dashboard with per-provider status | new | FR-INT-005, FR-INT-006 | MS-R6 | NEW |
| PAR-271 | Provider-specific connector configuration and Test connection | new | FR-INT-007, FR-INT-008 | MS-R6 | NEW |
| PAR-272 | Credentials referenced from a secret store, never returned | new | FR-INT-007, FR-INT-009 | MS-R6 | NEW |
| PAR-273 | Sales mailbox ingested with a review queue | new | FR-INT-010…014 | MS-R6 | NEW |
| PAR-274 | One ingestion service for API, email and web | new | FR-INT-001, FR-INT-015 | MS-R6 | NEW |
| PAR-275 | Idempotent ingestion; source preserved through later contact | new | FR-INT-016, FR-INT-018 | MS-R6 | NEW |
| PAR-276 | A lead with several associated vehicles | new | FR-LEAD-001 | MS-R6 | NEW |
| PAR-277 | Ambiguous customer and vehicle matches routed to review | new | FR-LEAD-003, FR-LEAD-008 | MS-R6 | NEW |
| PAR-278 | Lead assignment hierarchy and bulk assignment | new | FR-ASGN-001, FR-ASGN-002 | MS-R6 | NEW |
| PAR-279 | Stage deletion with lead migration and retirement | new | FR-STAGE-001…003 | MS-R6 | NEW |
| PAR-280 | Explicit vehicle selection on lead-to-deal conversion | new | FR-CONV-002 | MS-R6 | NEW |
| PAR-281 | A deal containing one or many vehicles | new | FR-DEAL-001…004 | MS-R6 | NEW |
| PAR-282 | Navigation between lead, customer, vehicle and deal | new | FR-NAV-001…003 | MS-R6 | NEW |
| PAR-283 | Mock connector exercising the full pipeline | new | new | MS-R6 | NEW |
| PAR-284 | Readiness checklist gating each live provider | new | new | MS-R6 | NEW |
| PAR-285 | Configurable email connector behind an abstraction | new | new | MS-R6 | NEW |
| PAR-286 | Stage scope: personal, team, company | new | new | MS-R6 | NEW |
| PAR-287 | Per-vehicle invoice, tax point and transaction capability | new | new | MS-R6 | NEW |

## 9. Coverage

| Status | Count |
|---|---|
| GREEN | 1 |
| NEW | 204 |
| DEFERRED | 1 |
| **Total** | **206** |

> Counts are measured from this table, not estimated: re-count with the script in §10 before changing
> them. The earlier figures in this document were estimates and were wrong.

Deferred rows are recorded, not dropped: `PAR-104` (payroll) returns when payroll is scheduled. Any
new legacy capability discovered from client material is **added** to this matrix with the next `PAR-`
number, never reusing an existing one.

## 10. Additions from direct system inspection (2026-12-02)

The live system was inspected in FileMaker Pro 26. These rows were added as a result and are the
authoritative list of what the inspection changed:

- **PAR-009/010/011** — the `Veh Data` tab carries far more specification data than the ERD models.
- **PAR-013/014** — **stock funding (USL) and WIP parts costing** were entirely unknown to the planning
  set. Both add real cost to every deal and require new entities.
- **PAR-015/016/017** — price-change history, the equipment matrix and market-position metrics.
- **PAR-012** — two damage/appraisal tables (`Aptaisal`, `AptaisalDamage`) were not in the original
  reconstruction.
- **PAR-029/030** — the `Leads` tab is a full deal builder with finance partners, not a simple lead list.
- **PAR-121** — the live system has **23 privilege sets and 80 accounts**, not 28 sets as listed.
- **PAR-125/126/127** — the 24-tile main menu, per-tab attributed change stamps and the logo picker are
  interface patterns that must be reproduced.
- **PAR-191…206** — the CRM walkthrough (2026-12-05): per-vehicle leads and routing, source weighting,
  customer creation from leads, conversation store with AI summary, every-tab notes, T/K and Docs logs, the
  Marketing price ledger and stats, Deal Builder, funded-stock settlement priority, the Admin tab, and the
  viewing-versus-reservation split.

Also discovered and tracked in the mapping document: the ten-message **SMS template catalogue**, the
fifteen **diary categories**, and the per-vehicle **key log / transport log**.

Detail: [LEGACY_SYSTEM_ANALYSIS.md §9](../legacy/LEGACY_SYSTEM_ANALYSIS.md).

## 11. Re-counting

```bash
node -e "const fs=require('fs');const t=fs.readFileSync('docs/engineering/PARITY_MATRIX.md','utf8');\
const st={};for(const m of t.matchAll(/^\|\s*(PAR-\d{3})\s*\|.*\|\s*(NEW|GREEN|DEFERRED|IN PROGRESS)\s*\|$/gm))\
st[m[2]]=(st[m[2]]||0)+1;console.log(st);"
```
