# Cargem Inventory Management — User Stories

> **Owner:** Product
> **Canonical artefacts:** `US-*` identifiers, `AC-*` acceptance criteria
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [PRODUCT_REQUIREMENTS.md](./PRODUCT_REQUIREMENTS.md) · [WORKFLOWS.md](./WORKFLOWS.md) · [../TRACEABILITY_MATRIX.md](../TRACEABILITY_MATRIX.md)

---

## 1. How to read this document

- Every story has an ID `US-<DOMAIN>-<nnn>` and acceptance criteria `AC-US-<DOMAIN>-<nnn>-<nn>`.
- Acceptance criteria are written as Gherkin. Each `AC-` ID is the unit referenced by the testing strategy and the traceability matrix.
- Story points use a modified Fibonacci scale and describe relative effort, not duration.
- Scope of every story is the FR list in the PRD; a story may not introduce behaviour absent from an FR.
- Denial scenarios are first-class: any story that exposes data or an action includes at least one unauthorised-path criterion.

**Definition of Ready:** FR referenced; AC written; permissions named; affected ERD tables and API endpoints known; UI states identified.

**Definition of Done:** code reviewed; unit + integration tests green; permission-matrix row added; audit event emitted; OpenAPI updated; UI states (loading, empty, error, 403) implemented; acceptance criteria demonstrated in staging.

## 2. Epic map

| Epic | Theme | Stories | Milestone |
|---|---|---|---|
| EP-AUTH | Authentication and account security | US-AUTH-001 … 014 | MS-1 |
| EP-RBAC | Roles, permissions, user administration | US-RBAC-001 … 007 | MS-1 |
| EP-DASH | Dashboard | US-DASH-001 … 004 | MS-6 |
| EP-VEH | Vehicle inventory | US-VEH-001 … 007 | MS-2 |
| EP-SRCH | Search and discovery | US-SRCH-001 … 003 | MS-2 |
| EP-MEDIA | Images and documents | US-MEDIA-001 … 004 | MS-2 |
| EP-LIFE | Lifecycle, inspection, preparation | US-LIFE-001 … 008 | MS-3 |
| EP-PROC | Suppliers, purchases, costs | US-PROC-001 … 006 | MS-4 |
| EP-SALE | Customers, reservations, sales | US-SALE-001 … 005 | MS-5 |
| EP-RPT | Reports and export | US-RPT-001 … 003 | MS-6 |
| EP-AUD | Audit trail | US-AUD-001 … 002 | MS-7 |
| EP-SYS | Settings and notifications | US-SYS-001 … 002 | MS-7 |
| EP-HR | HR records (employees, rota, holidays, absence) | US-HR-001 … 004 | MS-R7 |
| EP-DUE | Due-In purchase intake | US-DUE-001 … 006 | MS-R3 |
| EP-NEWIN | New In record, arrival and preparation | US-NEWIN-001 … 009 | MS-R3 |
| EP-LOG | Logistics and vehicle movement | US-LOG-001 … 014 | MS-R6 |
| EP-BOOK | Booking, diary and part exchange | US-BOOK-001 … 006 | MS-R3 |
| EP-CRM | CRM, lead intake and routing | US-CRM-001 … 036 | MS-R4 |
| EP-JOB | Automatic job creation | US-JOB-001 … 006 | MS-R5 |
| EP-MOB | Driver and workshop mobile apps | US-MOB-001 … 006 | MS-R5 |
| EP-MET | Admin metrics board | US-MET-001 … 004 | MS-R5 |
| EP-PAY | Deal settlement and invoice issue | US-PAY-001 … 005 | MS-R3 |

## 3. Story index

| ID | Story (abbreviated) | Persona | FR | Pts | Priority | MS |
|---|---|---|---|---|---|---|
| US-AUTH-001 | Log in with email and password | All staff | FR-AUTH-001 | 3 | Must | MS-1 |
| US-AUTH-002 | Log out | All staff | FR-AUTH-002 | 1 | Must | MS-1 |
| US-AUTH-003 | Session expiry and rotation | All staff | FR-AUTH-003 | 3 | Must | MS-1 |
| US-AUTH-004 | Request a password reset | All staff | FR-AUTH-004 | 3 | Must | MS-1 |
| US-AUTH-005 | Set a password from a reset link | All staff | FR-AUTH-005 | 3 | Must | MS-1 |
| US-AUTH-006 | Change my own password | All staff | FR-AUTH-006, FR-AUTH-011 | 2 | Must | MS-1 |
| US-AUTH-007 | Accept an invitation | Invited staff | FR-AUTH-007 | 3 | Must | MS-1 |
| US-AUTH-008 | Suspend or disable an account | Admin | FR-AUTH-008, FR-RBAC-011 | 2 | Must | MS-1 |
| US-AUTH-009 | Be protected from brute force | All staff | FR-AUTH-009, FR-AUTH-011 | 3 | Must | MS-1 |
| US-AUTH-010 | Enrol an authenticator | All staff | FR-AUTH-012 | 3 | Must | MS-R1 |
| US-AUTH-011 | Sign in with a second factor | All staff | FR-AUTH-012, FR-AUTH-013 | 3 | Must | MS-R1 |
| US-AUTH-012 | Recover access without an email address | Staff with no email, Admin | FR-AUTH-014 | 5 | Must | MS-R1 |
| US-AUTH-013 | Reset a lost authenticator | Admin | FR-AUTH-015 | 3 | Must | MS-R1 |
| US-AUTH-014 | Be denied recovery I am not entitled to | All staff | FR-AUTH-014, FR-AUTH-015 | 2 | Must | MS-R1 |
| US-RBAC-001 | Browse and search users | Admin, Director | FR-RBAC-001, FR-RBAC-009 | 3 | Must | MS-1 |
| US-RBAC-002 | Create a user and assign roles | Admin | FR-RBAC-002 | 5 | Must | MS-1 |
| US-RBAC-003 | Edit a user's details | Admin | FR-RBAC-003 | 2 | Must | MS-1 |
| US-RBAC-004 | Change account status | Admin | FR-RBAC-004 | 2 | Must | MS-1 |
| US-RBAC-005 | Assign and revoke roles | Admin | FR-RBAC-005, FR-RBAC-011 | 3 | Must | MS-1 |
| US-RBAC-006 | Review a role's permissions | Admin, Director | FR-RBAC-006, FR-RBAC-008 | 2 | Must | MS-1 |
| US-RBAC-007 | Edit a role's permissions | Admin | FR-RBAC-007 | 5 | Must | MS-1 |
| US-DASH-001 | See inventory KPIs | Manager+ | FR-DASH-001, FR-DASH-005 | 5 | Must | MS-6 |
| US-DASH-002 | See financial KPIs when permitted | Director, Manager | FR-DASH-002, FR-DASH-005 | 5 | Must | MS-6 |
| US-DASH-003 | See charts | Manager+ | FR-DASH-003 | 5 | Must | MS-6 |
| US-DASH-004 | See operational widgets | Manager+ | FR-DASH-004 | 3 | Must | MS-6 |
| US-VEH-001 | Create a vehicle | Stock Controller+ | FR-VEH-001, FR-VEH-002 | 8 | Must | MS-2 |
| US-VEH-002 | View a vehicle's details | All inventory roles | FR-VEH-004 | 5 | Must | MS-2 |
| US-VEH-003 | Edit a vehicle | Stock Controller+ | FR-VEH-003 | 5 | Must | MS-2 |
| US-VEH-004 | Delete a draft vehicle | Inventory Manager | FR-VEH-005 | 2 | Should | MS-2 |
| US-VEH-005 | Set prices and target margin | Manager, Finance | FR-VEH-006 | 5 | Must | MS-4 |
| US-VEH-006 | See cost fields only when permitted | Finance, Manager | FR-RBAC-012, FR-PROC-006 | 5 | Must | MS-4 |
| US-VEH-007 | See archived vehicles on demand | Manager+ | FR-SRCH-006 | 1 | Must | MS-2 |
| US-SRCH-001 | Search inventory by keyword | All inventory roles | FR-SRCH-001 | 5 | Must | MS-2 |
| US-SRCH-002 | Filter inventory | All inventory roles | FR-SRCH-002 | 5 | Must | MS-2 |
| US-SRCH-003 | Sort and page results | All inventory roles | FR-SRCH-003, FR-SRCH-004 | 3 | Must | MS-2 |
| US-MEDIA-001 | Upload and order vehicle images | Stock Controller+ | FR-MEDIA-001, FR-MEDIA-004 | 5 | Must | MS-2 |
| US-MEDIA-002 | Upload vehicle documents | Stock Controller+ | FR-MEDIA-002 | 5 | Must | MS-2 |
| US-MEDIA-003 | Download a document only with permission | All, gated | FR-MEDIA-003 | 5 | Must | MS-2 |
| US-MEDIA-004 | Delete a file | Stock Controller+ | FR-MEDIA-005 | 2 | Must | MS-2 |
| US-LIFE-001 | Move a vehicle through its lifecycle | Stock Controller+ | FR-LIFE-001, FR-LIFE-002 | 8 | Must | MS-3 |
| US-LIFE-002 | Record an inspection | Stock Controller | FR-LIFE-010 | 5 | Must | MS-3 |
| US-LIFE-003 | Manage preparation tasks | Stock Controller | FR-LIFE-011 | 5 | Must | MS-3 |
| US-LIFE-004 | Publish a vehicle | Stock Controller+ | FR-LIFE-003 | 5 | Must | MS-3 |
| US-LIFE-005 | Reserve a vehicle | Sales Executive+ | FR-LIFE-004 | 5 | Must | MS-5 |
| US-LIFE-006 | Let a reservation expire | System | FR-LIFE-005 | 3 | Must | MS-5 |
| US-LIFE-007 | Record a sale | Sales Executive+ | FR-LIFE-006 | 8 | Must | MS-5 |
| US-LIFE-008 | Cancel a sale and resell | Sales Manager+ | FR-LIFE-007, FR-LIFE-008 | 3 | Must | MS-5 |
| US-PROC-001 | Manage suppliers | Inventory Manager+ | FR-PROC-001 | 3 | Must | MS-4 |
| US-PROC-002 | Record a purchase with lines | Inventory Manager+ | FR-PROC-002, FR-PROC-003 | 8 | Must | MS-4 |
| US-PROC-003 | Approve a purchase | Finance, Manager | FR-PROC-004 | 3 | Must | MS-4 |
| US-PROC-004 | Record an additional cost | Accountant/Manager | FR-PROC-005 | 3 | Must | MS-4 |
| US-PROC-005 | See landed cost | Finance, Manager | FR-PROC-006 | 3 | Must | MS-4 |
| US-PROC-006 | Attach a purchase invoice | Inventory Manager | FR-PROC-007 | 2 | Should | MS-4 |
| US-SALE-001 | Manage customers | Sales Executive+ | FR-SALE-001 | 5 | Must | MS-5 |
| US-SALE-002 | Reserve for a customer | Sales Executive+ | FR-SALE-002 | 3 | Must | MS-5 |
| US-SALE-003 | Record a sale with approval gate | Sales Manager | FR-SALE-003, FR-LIFE-009 | 8 | Must | MS-5 |
| US-SALE-004 | Record delivery | Sales Executive+ | FR-SALE-004 | 3 | Must | MS-5 |
| US-SALE-005 | Cancel a sale | Sales Manager | FR-SALE-005, FR-LIFE-007 | 3 | Must | MS-5 |
| US-RPT-001 | Discover reports I can run | Manager+ | FR-RPT-001 | 2 | Must | MS-6 |
| US-RPT-002 | Run a report | Manager+ | FR-RPT-002 | 8 | Must | MS-6 |
| US-RPT-003 | Export a report safely | Finance, Manager | FR-RPT-003, FR-RPT-004, FR-RPT-005 | 5 | Must | MS-6 |
| US-AUD-001 | Investigate activity | Admin, Director | FR-AUD-001, FR-AUD-002 | 5 | Must | MS-7 |
| US-AUD-002 | Rely on the audit trail being tamper-evident | Director, Auditor | FR-AUD-003, FR-AUD-004 | 3 | Must | MS-7 |
| US-SYS-001 | Configure operational settings | Admin | FR-SYS-001 | 3 | Must | MS-7 |
| US-SYS-002 | Receive in-app notifications | All staff | FR-SYS-002 | 3 | Should | MS-7 |
| US-HR-001 | Maintain employee records | HR | FR-HR-001 | 5 | Must | MS-R7 |
| US-HR-002 | Build and publish a rota | HR, Manager | FR-HR-002 | 5 | Must | MS-R7 |
| US-HR-003 | Request and approve holidays | Staff, HR | FR-HR-003 | 5 | Must | MS-R7 |
| US-HR-004 | Record absences | HR, Manager | FR-HR-004 | 3 | Must | MS-R7 |
| US-DUE-001 | Add a purchased car to Due-In from its VRM | Buyer | FR-DUE-001, FR-DUE-002, FR-DUE-003 | 8 | Must | MS-R3 |
| US-DUE-002 | Record the purchase price, vendor, funder and fee lines | Buyer | FR-DUE-004, FR-DUE-005 | 8 | Must | MS-R3 |
| US-DUE-003 | Capture seller details, collection and bank details | Buyer | FR-DUE-006, FR-DUE-013, FR-DUE-020 | 5 | Must | MS-R3 |
| US-DUE-004 | Read the buying invoice into the fee fields | Buyer | FR-DUE-007 | 5 | Should | MS-R3 |
| US-DUE-005 | Pay the seller and add the car to stock | Buyer | FR-DUE-008, FR-DUE-009, FR-DUE-011, FR-DUE-019 | 8 | Must | MS-R3 |
| US-DUE-006 | Work the Due-In list and see what is outstanding and overdue | Buyer, Manager | FR-DUE-010, FR-DUE-012, FR-DUE-014, FR-DUE-015, FR-DUE-016, FR-DUE-017, FR-DUE-018, FR-DUE-021, FR-DUE-022, FR-DUE-023, FR-DUE-024 | 5 | Must | MS-R3 |
| US-NEWIN-001 | Find a car by brand and model family | All staff | FR-NEWIN-004, FR-NEWIN-005, FR-NEWIN-006 | 5 | Must | MS-R3 |
| US-NEWIN-002 | Record a car's arrival and see delivery performance | Admin | FR-NEWIN-001, FR-NEWIN-002, FR-NEWIN-003, FR-NEWIN-008, FR-NEWIN-009 | 5 | Must | MS-R3 |
| US-NEWIN-003 | Work the New In list by location | Stock, Admin | FR-NEWIN-016 | 5 | Must | MS-R3 |
| US-NEWIN-004 | Attach and find vehicle paperwork | Admin | FR-NEWIN-007, FR-NEWIN-021, FR-NEWIN-022, FR-NEWIN-023 | 5 | Must | MS-R3 |
| US-NEWIN-005 | Build and print a deal quote for a customer | Sales | FR-NEWIN-010, FR-NEWIN-011, FR-NEWIN-012 | 8 | Must | MS-R3 |
| US-NEWIN-006 | Complete MPI and Health Check from the tablet | Technician | FR-NEWIN-013, FR-NEWIN-014, FR-NEWIN-015, FR-NEWIN-017, FR-NEWIN-018 | 8 | Must | MS-R3 |
| US-NEWIN-007 | Keep service history and raise preparation tasks | Admin, Technician | FR-NEWIN-019, FR-NEWIN-020, FR-NEWIN-033 | 5 | Must | MS-R3 |
| US-NEWIN-008 | Record faults, sign off the work and gate the workshop visit on parts | Service Manager, Workshop Manager | FR-NEWIN-024, FR-NEWIN-025, FR-NEWIN-026, FR-NEWIN-027, FR-NEWIN-028, FR-NEWIN-029 | 13 | Must | MS-R3 |
| US-NEWIN-009 | Know when a car is ready for stock and how long it took | Director, Stock Manager | FR-NEWIN-030, FR-NEWIN-031, FR-NEWIN-032 | 5 | Must | MS-R3 |
| US-LOG-001 | See where every car is and what it is waiting for | Dispatcher, Admin | FR-LOG-001, FR-LOG-002, FR-LOG-006 | 8 | Must | MS-R6 |
| US-LOG-002 | Change a car's location manually | Driver, Dispatcher | FR-LOG-004, FR-LOG-005 | 5 | Must | MS-R6 |
| US-LOG-003 | Prioritise and sequence cars for movement | Dispatcher | FR-LOG-003, FR-LOG-013, FR-LOG-014 | 5 | Must | MS-R6 |
| US-LOG-004 | Know when a car is in transit and when it has stalled | Dispatcher | FR-LOG-007, FR-LOG-008, FR-LOG-015 | 5 | Must | MS-R6 |
| US-LOG-005 | Have location update automatically from the driver's device | Driver, Dispatcher | FR-LOG-009, FR-LOG-010, FR-LOG-011, FR-LOG-012, FR-LOG-012a, FR-LOG-012b | 13 | Should | MS-R6 |
| US-LOG-006 | Load several cars on one transporter and track the trip | Dispatcher, Driver | FR-LOG-009, FR-LOG-012a, FR-LOG-012b | 8 | Must | MS-R6 |
| US-LOG-007 | Create and dispatch a job for one car | Dispatcher | FR-LOG-009, FR-LOG-016, FR-LOG-025 | 8 | Must | MS-R6 |
| US-LOG-008 | Run a job as a driver and have it tracked | Driver | FR-LOG-017, FR-LOG-024 | 8 | Must | MS-R6 |
| US-LOG-009 | See whether a driver is on time against the map estimate | Dispatcher, Manager | FR-LOG-018 | 5 | Must | MS-R6 |
| US-LOG-010 | Appraise an arriving car and mark damage | Marshal, QC | FR-LOG-019 | 8 | Must | MS-R6 |
| US-LOG-011 | Find a car in the yard by its row and section | Yard, Stock | FR-LOG-020 | 5 | Should | MS-R6 |
| US-LOG-012 | Send a car to a bodywork provider and approve the price | Manager | FR-LOG-021 | 5 | Should | MS-R6 |
| US-LOG-013 | Plan driver shifts and see hours | Manager | FR-LOG-022 | 5 | Should | MS-R6 |
| US-LOG-014 | Give a driver app access and preview the app as them | Admin | FR-LOG-023, FR-LOG-026 | 5 | Should | MS-R6 |
| US-BOOK-001 | Take a £99 booking and hold the car for two days | Sales | FR-BOOK-001, FR-BOOK-002, FR-BOOK-017 | 8 | Must | MS-R3 |
| US-BOOK-002 | Record who is coming, when, and from which advert | Sales | FR-BOOK-003, FR-BOOK-007 | 5 | Must | MS-R3 |
| US-BOOK-003 | Confirm a booking and mark the customer arrived | Sales, Reception | FR-BOOK-004, FR-BOOK-005, FR-BOOK-006 | 5 | Must | MS-R3 |
| US-BOOK-004 | Work the diary as one filtered list | All sales staff | FR-BOOK-008, FR-BOOK-009, FR-BOOK-010 | 8 | Must | MS-R3 |
| US-BOOK-005 | Take a part exchange and offer a provisional value | Sales | FR-BOOK-011, FR-BOOK-012, FR-BOOK-013, FR-BOOK-018 | 13 | Must | MS-R3 |
| US-BOOK-006 | Accept a part exchange into stock or against a sale | Sales Manager | FR-BOOK-014, FR-BOOK-015, FR-BOOK-016 | 8 | Must | MS-R3 |
| US-BOOK-007 | Choose a viewing or a reservation booking | Sales | FR-BOOK-019 | 5 | Must | MS-R3 |
| US-BOOK-008 | Use the category picker in its business groups | Sales, Reception | FR-BOOK-020 | 3 | Must | MS-R3 |
| US-BOOK-009 | Work the diary with closed entries still visible | All sales staff | FR-BOOK-021, FR-BOOK-022 | 5 | Must | MS-R3 |
| US-BOOK-010 | Record a customer arriving, once | Reception, Sales | FR-BOOK-023 | 3 | Must | MS-R3 |
| US-BOOK-011 | Put a workshop entry in the diary without a customer | Workshop, Sales | FR-BOOK-024, FR-BOOK-025 | 5 | Must | MS-R3 |
| US-BOOK-012 | Filter the diary to one person | Manager, Sales | FR-BOOK-026, FR-BOOK-027 | 5 | Must | MS-R3 |
| US-BOOK-013 | See every part exchange ever taken | Sales Manager | FR-BOOK-028, FR-BOOK-029, FR-BOOK-030, FR-BOOK-031 | 8 | Must | MS-R3 |
| US-BOOK-014 | See that something needs attention without relying on colour | All sales staff | FR-BOOK-032 | 3 | Must | MS-R3 |
| US-BOOK-015 | Evaluate a part exchange from a VRM | Sales | FR-BOOK-033, FR-BOOK-034, FR-BOOK-035, FR-BOOK-036 | 13 | Must | MS-R3 |
| US-BOOK-016 | See who changed a PX and when | Sales Manager | FR-BOOK-037 | 3 | Must | MS-R3 |
| US-BOOK-017 | Attach several PXs to one booking, or none | Sales | FR-BOOK-038 | 5 | Must | MS-R3 |
| US-BOOK-018 | Read notes that say who wrote them | All sales staff | FR-BOOK-039, FR-BOOK-040 | 3 | Must | MS-R3 |
| US-CRM-001 | Receive a lead from a marketplace API | Sales Manager | FR-CRM-001, FR-CRM-002 | 8 | Must | MS-R4 |
| US-CRM-002 | Hold an unmatched lead until its vehicle exists | Sales Manager | FR-CRM-003, FR-CRM-004 | 3 | Must | MS-R4 |
| US-CRM-003 | Route a lead by source weight | Sales Manager | FR-CRM-005 | 8 | Must | MS-R4 |
| US-CRM-004 | Assign and reassign any lead of the dealership | Sales Manager, Controller | FR-CRM-006, FR-CRM-007 | 5 | Must | MS-R4 |
| US-CRM-005 | Create a customer profile automatically from a lead | Sales rep | FR-CRM-008, FR-CRM-009 | 8 | Must | MS-R4 |
| US-CRM-006 | See every car a customer is interested in | Sales rep | FR-CRM-010 | 5 | Must | MS-R4 |
| US-CRM-007 | Store and read the conversation across channels | Sales rep, Manager | FR-CRM-011 | 8 | Must | MS-R4 |
| US-CRM-008 | See an AI summary and conversion likelihood | Sales Manager | FR-CRM-012 | 5 | Should | MS-R4 |
| US-CRM-009 | Raise an invoice from a lead without re-typing | Sales rep | FR-CRM-013, FR-CRM-014 | 5 | Must | MS-R3 |
| US-CRM-010 | Use the vehicle-record tabs | All sales roles | FR-CRM-015, FR-CRM-016, FR-CRM-017 | 8 | Must | MS-R4 |
| US-CRM-011 | Adjust the price from Marketing | Marketing | FR-CRM-018, FR-CRM-019, FR-CRM-020 | 5 | Must | MS-R4 |
| US-CRM-012 | Action a funded-car settlement from Due-In | Finance, Purchase Manager | FR-CRM-021, FR-CRM-022, FR-CRM-023 | 5 | Must | MS-R3 |
| US-CRM-013 | See that a lead channel has stopped working | Admin, Sales Manager | FR-CRM-024 | 2 | Must | MS-R4 |
| US-CRM-014 | Work a first-come-first-served reservation queue | Sales, Manager | FR-CRM-025, FR-CRM-026, FR-CRM-029, FR-CRM-044 | 13 | Must | MS-R3 |
| US-CRM-015 | Have the next customer promoted and refunded automatically | Manager, Finance | FR-CRM-027, FR-CRM-028 | 8 | Must | MS-R3 |
| US-CRM-016 | Move an appointment without jumping the queue | Sales | FR-CRM-030 | 5 | Must | MS-R3 |
| US-CRM-017 | Mark a lead cold, warm or hot | Sales | FR-CRM-031, FR-CRM-032 | 3 | Must | MS-R3 |
| US-CRM-018 | Be offered a fresh window when promoted | Customer, Sales | FR-CRM-033, FR-CRM-034 | 5 | Must | MS-R3 |
| US-CRM-019 | Extend an offer deadline | Sales Manager | FR-CRM-035 | 3 | Must | MS-R3 |
| US-CRM-020 | Get my £99 back in full, once | Customer, Finance | FR-CRM-036, FR-CRM-037, FR-CRM-039 | 8 | Must | MS-R3 |
| US-CRM-021 | Rejoin the queue at the back | Customer, Sales | FR-CRM-038 | 3 | Must | MS-R3 |
| US-CRM-022 | Never have a bank payment refunded through Stripe | Finance | FR-CRM-040 | 5 | Must | MS-R3 |
| US-CRM-023 | Be told by SMS or email, as appropriate | Customer | FR-CRM-041, FR-CRM-042, FR-CRM-043 | 5 | Must | MS-R3 |
| US-CRM-024 | Have the car return to stock when everyone declines | Sales, Manager | FR-CRM-045, FR-CRM-049 | 5 | Must | MS-R3 |
| US-CRM-025 | Reorder the queue as a manager | Sales Manager | FR-CRM-047, FR-CRM-048 | 8 | Must | MS-R3 |
| US-CRM-026 | Review every outstanding booking before refunding on sale | Finance, Manager | FR-CRM-046, FR-CRM-051 | 5 | Must | MS-R3 |
| US-CRM-027 | See hot leads highlighted without affecting order | Sales Manager | FR-CRM-050 | 3 | Must | MS-R3 |
| US-CRM-028 | Capture the real enquiry, including the customer's words | Sales, Manager | FR-CRM-052 | 8 | Must | MS-R6 |
| US-CRM-029 | See provider buying signals without confusing them with ours | Sales | FR-CRM-053 | 5 | Must | MS-R6 |
| US-CRM-030 | Be nudged when a lead goes quiet | Sales | FR-CRM-054 | 5 | Must | MS-R4 |
| US-CRM-031 | Keep a lost customer's preferences for a future car | Sales, Manager | FR-CRM-055 | 8 | Must | MS-R4 |
| US-CRM-032 | Be told when new stock matches a retained lost lead | Sales, Manager | FR-CRM-056 | 8 | Must | MS-R4 |
| US-CRM-033 | Recognise the customer on a second channel | Sales | FR-CRM-057 | 8 | Must | MS-R4 |
| US-CRM-034 | Know who is calling before I answer | Sales | FR-CRM-058 | 5 | Must | MS-R4 |
| US-CRM-035 | Link the recording without duplicating it | Manager | FR-CRM-059 | 5 | Must | MS-R4 |
| US-CRM-036 | See how each advert is performing | Manager, Marketing | FR-CRM-060 | 5 | Should | MS-R6 |
| US-CRM-037 | Register a walk-in customer without duplicating | Receptionist, Sales | FR-CRM-061, FR-CRM-062 | 8 | Must | MS-R4 |
| US-CRM-038 | See every team's performance in the dealership | Controller | FR-CRM-064 | 5 | Must | MS-R4 |
| US-CRM-039 | Never miss that a vehicle is reserved | Sales, Manager | FR-CRM-069 | 5 | Must | MS-R4 |
| US-CRM-040 | Book a second viewing without a clash | Sales | FR-CRM-065 | 5 | Must | MS-R3 |
| US-CRM-041 | Understand a customer in one screen | Sales | FR-CRM-070 | 5 | Should | MS-R4 |
| US-CRM-042 | Convert a lead into a deal once | Sales, Manager | FR-CRM-066 | 8 | Must | MS-R3 |
| US-CRM-043 | Report leads and deals per vehicle | Manager, Admin | FR-CRM-067 | 8 | Must | MS-R4 |
| US-CRM-044 | See my day | Sales | FR-CRM-068 | 5 | Must | MS-R4 |
| US-CRM-045 | Assign by weighted round-robin | Manager | FR-CRM-005 | 8 | Must | MS-R4 |
| US-CRM-046 | Keep an unsplittable name intact | Sales, Admin | FR-CRM-063 | 3 | Must | MS-R4 |
| US-CRM-047 | See a customer from another site in my dealership, but not another dealership | Sales, Manager | FR-CRM-071 | 5 | Must | MS-R4 |
| US-CRM-048 | Read a colleague's customer without taking their lead | Sales, Manager | FR-CRM-072 | 5 | Must | MS-R4 |
| US-CRM-049 | Book and move a viewing as Reception | Receptionist | FR-CRM-073 | 5 | Must | MS-R3 |
| US-CRM-050 | Switch lead assignment between manual and automatic | Admin, Manager | FR-CRM-074 | 5 | Must | MS-R4 |
| US-CRM-051 | See sales performance and analytics | Admin, Manager, Controller | FR-CRM-075 | 13 | Must | M2 |
| US-TEN-001 | Trust that one dealership cannot see another's data | Admin, Director | FR-TEN-001 | 13 | Must | MS-R1 |
| US-TEN-002 | Grant a named person temporary access to another dealership | Admin | FR-TEN-002 | 8 | Must | MS-R1 |
| US-UAM-001 | Give a Controller the approved cross-team authority | Admin | FR-UAM-001 | 8 | Must | MS-R1 |
| US-UAM-002 | Give Reception only the walk-in and viewing authority | Admin | FR-UAM-002 | 5 | Must | MS-R1 |
| US-CHAT-001 | Message a colleague privately | All staff | FR-CHAT-001, FR-CHAT-002, FR-CHAT-013 | 5 | Must | MS-R1 |
| US-CHAT-002 | See what is new and read a conversation | All staff | FR-CHAT-003, FR-CHAT-004, FR-CHAT-005, FR-CHAT-012 | 8 | Must | MS-R1 |
| US-CHAT-003 | Create a group | Managers | FR-CHAT-006 | 3 | Must | MS-R1 |
| US-CHAT-004 | Manage a group's members | Managers | FR-CHAT-007, FR-CHAT-008 | 5 | Must | MS-R1 |
| US-CHAT-005 | Trust that nothing said is lost or altered | All staff | FR-CHAT-009, FR-CHAT-010 | 5 | Must | MS-R1 |
| US-CHAT-006 | Monitor conversations as System Admin | System Admin | FR-CHAT-011 | 8 | Must | MS-R1 |
| US-CHAT-007 | Send files in a conversation | Staff member | FR-CHAT-014 | 5 | Must | MS-R1 |
| US-CDIR-001 | Find a customer and see their whole relationship | System Admin, Sales Manager | FR-CDIR-001, FR-CDIR-002, FR-CDIR-003, FR-CDIR-004 | 5 | Must | MS-R1 |
| US-PAY-006 | Take a £99 reservation then a separate £401 | Sales, Finance | FR-PAY-014, FR-PAY-015, FR-PAY-019 | 8 | Must | MS-R3 |
| US-PAY-007 | Have the £401 stay non-refundable while the £99 keeps its terms | Finance, Manager | FR-PAY-016 | 5 | Must | MS-R3 |
| US-PAY-008 | Move to Deposit when the customer confirms | Sales | FR-PAY-017 | 8 | Must | MS-R3 |
| US-PAY-009 | Complete the sale from a deposit | Sales | FR-PAY-018, FR-PAY-020 | 5 | Must | MS-R3 |
| US-DOC-001 | Configure document templates and triggers | Admin | FR-DOC-001, FR-DOC-002 | 13 | Must | MS-R3 |
| US-DOC-002 | Trust that an issued document never changes | Admin, Finance | FR-DOC-003, FR-DOC-004 | 5 | Must | MS-R3 |
| US-DOC-003 | Only record a signature with evidence | Admin, Reception | FR-DOC-005 | 5 | Must | MS-R3 |
| US-DOC-004 | Have every distance sale carry the cancellation document | Sales, Admin | FR-DOC-006, FR-DOC-007 | 8 | Must | MS-R3 |
| US-DOC-005 | Not be blocked by an informational document | Sales | FR-DOC-008, FR-DOC-009 | 5 | Must | MS-R3 |
| US-DOC-006 | Send the IDD to a customer as a secure link | Sales | FR-DOC-010, FR-DOC-011 | 8 | Must | MS-R3 |
| US-DOC-007 | Acknowledge the IDD and authorise a credit check | Customer, Sales | FR-DOC-012, FR-DOC-014 | 8 | Must | MS-R3 |
| US-DOC-008 | Be stopped from starting finance before consent | Sales, Manager | FR-DOC-013 | 5 | Must | MS-R3 |
| US-DOC-009 | Configure a template with fields the salesperson completes | Admin, Sales | FR-DOC-015 | 13 | Must | MS-R3 |
| US-DOC-010 | Have a customer sign a document online | Customer, Sales | FR-DOC-016 | 8 | Must | MS-R3 |
| US-DOC-011 | Request, receive and verify a customer's documents | Sales, Manager | FR-DOC-017, FR-DOC-018 | 13 | Must | MS-R3 |
| US-DOC-012 | Find every document about a customer in one place | Sales, Manager, Finance | FR-DOC-019 | 5 | Must | MS-R3 |
| US-SET-001 | Have one VAT rate and one margin rate | Admin, Director | FR-SET-001, FR-SET-002 | 5 | Must | MS-R2 |
| US-SET-002 | Change a rate without rewriting history | Admin, Director | FR-SET-003, FR-SET-004 | 8 | Must | MS-R2 |
| US-SET-003 | See that an unset required setting fails loudly | Admin | FR-SET-005, FR-SET-006 | 3 | Must | MS-R2 |
| US-ACT-001 | Schedule an activity with a reminder | Sales | FR-ACT-001, FR-ACT-002, FR-ACT-003 | 8 | Must | MS-R3 |
| US-ACT-002 | See overdue activities and keep the history | Sales, Manager | FR-ACT-004, FR-ACT-005 | 5 | Must | MS-R3 |
| US-PIPE-001 | Move leads between stages on a board | Sales | FR-PIPE-001, FR-PIPE-002, FR-PIPE-003 | 13 | Must | MS-R3 |
| US-PIPE-002 | Move deals between stages on a board | Sales, Manager | FR-PIPE-001, FR-PIPE-003, FR-PIPE-006 | 13 | Must | MS-R3 |
| US-PIPE-003 | Never have a lead become a deal by dragging | Sales | FR-PIPE-005 | 5 | Must | MS-R3 |
| US-PIPE-004 | Recover cleanly when a move fails | All board users | FR-PIPE-004 | 5 | Must | MS-R3 |
| US-PIPE-005 | Change a stage with a keyboard | All board users | FR-PIPE-008 | 5 | Must | MS-R3 |
| US-PIPE-006 | Keep temperature separate from stage | Sales, Manager | FR-PIPE-007 | 3 | Must | MS-R3 |
| US-CFG-001 | Configure stages, fields, reasons, types and labels as a manager | Sales Manager | FR-CFG-001, FR-CFG-002, FR-CFG-011 | 13 | Must | MS-R3 |
| US-CFG-002 | Add a custom field to leads and deals | Sales Manager | FR-CFG-003, FR-CFG-004, FR-CFG-005 | 8 | Must | MS-R3 |
| US-CFG-003 | Set stage probability and rotting days | Sales Manager | FR-CFG-006, FR-CFG-008 | 5 | Must | MS-R3 |
| US-CFG-004 | Not lose deals when a stage is retired | Sales Manager | FR-CFG-007 | 5 | Must | MS-R3 |
| US-CFG-005 | Record why a deal was lost | Sales | FR-CFG-009, FR-CFG-010 | 5 | Must | MS-R3 |
| US-CFG-006 | Classify records with coloured labels | Sales | FR-CFG-012 | 3 | Must | MS-R3 |
| US-CFG-007 | Save and share a filtered view | Sales, Manager | FR-CFG-013, FR-CFG-014 | 8 | Must | MS-R3 |
| US-CFG-008 | See one history for a record | All sales staff | FR-CFG-015, FR-CFG-016 | 8 | Must | MS-R3 |
| US-CFG-009 | Log an email against a deal | Sales | FR-CFG-017 | 5 | Must | MS-R3 |
| US-INT-001 | Have every source converge on one ingestion service | Admin | FR-INT-001, FR-INT-002, FR-INT-015 | 13 | Must | MS-R6 |
| US-INT-002 | Not lose an enquiry when a provider fails | Admin, Sales | FR-INT-003, FR-INT-019, FR-INT-020 | 8 | Must | MS-R6 |
| US-INT-003 | Only build a connector once I know the provider's API | Admin | FR-INT-004 | 3 | Must | MS-R6 |
| US-INT-004 | See connector health on one dashboard | Admin | FR-INT-005, FR-INT-006, FR-INT-008 | 8 | Must | MS-R6 |
| US-INT-005 | Know the credentials are safe | Admin, Director | FR-INT-007, FR-INT-009 | 5 | Must | MS-R6 |
| US-INT-006 | Turn sales emails into leads without losing any | Sales | FR-INT-010, FR-INT-011, FR-INT-012, FR-INT-013, FR-INT-014 | 13 | Must | MS-R6 |
| US-INT-007 | Trust that the source survives later contact | Marketing, Manager | FR-INT-016, FR-INT-017, FR-INT-018 | 5 | Must | MS-R6 |
| US-LEAD-001 | Enquire about several cars in one go | Sales | FR-LEAD-001, FR-LEAD-002, FR-LEAD-004 | 8 | Must | MS-R3 |
| US-LEAD-002 | Associate vehicles without inventing them | Sales | FR-LEAD-003, FR-LEAD-005, FR-LEAD-006 | 8 | Must | MS-R3 |
| US-LEAD-003 | Recognise a returning customer | Sales | FR-LEAD-007, FR-LEAD-008, FR-LEAD-009 | 8 | Must | MS-R3 |
| US-ASGN-001 | See leads in the right hierarchy | Sales Manager | FR-ASGN-001 | 5 | Must | MS-R3 |
| US-ASGN-002 | Assign many leads and know exactly what happened | Sales Manager, Controller | FR-ASGN-002, FR-ASGN-003, FR-ASGN-005 | 8 | Must | MS-R3 |
| US-ASGN-003 | Only see my own leads | Salesperson | FR-ASGN-004 | 5 | Must | MS-R3 |
| US-STAGE-001 | Delete a stage safely | Sales Manager | FR-STAGE-001, FR-STAGE-002, FR-STAGE-003 | 8 | Must | MS-R3 |
| US-STAGE-002 | Add a stage without breaking the board | Salesperson | FR-STAGE-004 | 3 | Must | MS-R3 |
| US-CONV-001 | Convert a lead without losing anything | Sales | FR-CONV-001, FR-CONV-002, FR-CONV-006 | 8 | Must | MS-R3 |
| US-CONV-002 | Choose which car the customer is actually buying | Sales | FR-CONV-003, FR-CONV-004, FR-CONV-005 | 8 | Must | MS-R3 |
| US-CONV-003 | Not convert the same lead twice | Sales | FR-CONV-007 | 3 | Must | MS-R3 |
| US-CONV-004 | Sell two cars in one deal | Sales, Manager | FR-DEAL-001, FR-DEAL-002, FR-DEAL-003, FR-DEAL-004 | 13 | Must | MS-R3 |
| US-NAV-001 | Move between lead, customer and vehicle | All sales staff | FR-NAV-001, FR-NAV-002, FR-NAV-003 | 5 | Must | MS-R3 |
| US-INT-008 | Prove the pipeline with a mock connector before any provider access | Admin, Engineering | FR-INT-021, FR-INT-023 | 8 | Must | MS-R6 |
| US-INT-009 | See exactly why a live connector is still disabled | Admin | FR-INT-022, FR-INT-025 | 5 | Must | MS-R6 |
| US-INT-010 | Change mailbox provider without rebuilding lead ingestion | Admin, Engineering | FR-INT-024 | 5 | Must | MS-R6 |
| US-INT-011 | Capture every lead from the sales mailbox, whatever the source | Admin, Sales Manager | FR-INT-026 | 8 | Must | MS-R4 |
| US-INT-012 | See an unrecognised provider email instead of losing it | Sales, Admin | FR-INT-027 | 5 | Must | MS-R4 |
| US-INT-013 | Not get the same Auto Trader enquiry twice | Sales | FR-INT-028 | 5 | Must | MS-R4 |
| US-INT-014 | Push a lead into CARGEM from my marketplace | Partner, Admin | FR-INT-029, FR-INT-033 | 8 | Must | MS-R4 |
| US-INT-015 | Retry a push without creating a duplicate | Partner | FR-INT-030 | 5 | Must | MS-R4 |
| US-INT-016 | Test my integration without touching live data | Partner | FR-INT-031, FR-INT-032 | 8 | Must | MS-R4 |
| US-STAGE-003 | Control who sees a stage I create | Sales, Manager | FR-STAGE-005, FR-STAGE-006, FR-STAGE-007 | 5 | Must | MS-R3 |
| US-CONV-005 | Keep vehicle-level accounting open until the accountant decides | Finance | FR-DEAL-005, FR-DEAL-006 | 5 | Must | MS-R3 |
| US-VAT-001 | See a margin-scheme vehicle's true profit | Sales Manager, Finance | VAT-1, VAT-8, VAT-12 | 5 | Must | MS-R2 |
| US-VAT-002 | See a standard-scheme vehicle's true profit | Sales Manager, Finance | VAT-1, VAT-4, VAT-10 | 5 | Must | MS-R2 |
| US-VAT-003 | Trust that both schemes reconcile | Finance | VAT-8, VAT-13 | 3 | Must | MS-R2 |
| US-VAT-004 | Not have VAT calculated on the wrong base | Finance, Engineering | VAT-5, VAT-9, VAT-11, VAT-14 | 5 | Must | MS-R2 |
| US-JOB-001 | Have a job created when a viewing is booked | Driver, Controller | FR-JOB-001, FR-JOB-004 | 8 | Must | MS-R5 |
| US-JOB-002 | Have a job created when parts arrive | Technician, Controller | FR-JOB-002, FR-JOB-003 | 5 | Must | MS-R5 |
| US-JOB-003 | Not receive duplicate jobs for one car | Driver, Controller | FR-JOB-005, FR-JOB-006 | 5 | Must | MS-R5 |
| US-JOB-004 | See a job at risk or overdue | Controller, Manager | FR-JOB-008, FR-JOB-009 | 5 | Must | MS-R5 |
| US-JOB-005 | Cancel a job with a reason | Controller | FR-JOB-007 | 3 | Must | MS-R5 |
| US-JOB-006 | Trust that the reason on the job is the real reason | Driver | FR-JOB-004 | 2 | Must | MS-R5 |
| US-MOB-001 | Run my day's jobs in the driver app | Driver | FR-MOB-001, FR-MOB-002 | 13 | Must | MS-R5 |
| US-MOB-002 | Know whether my tap was sent or queued | Driver | FR-MOB-003 | 5 | Must | MS-R5 |
| US-MOB-003 | Correct a vehicle's location | Driver, Marshall | FR-MOB-004, FR-MOB-005 | 5 | Must | MS-R5 |
| US-MOB-004 | See my tasks and parts readiness | Technician | FR-MOB-006, FR-MOB-007 | 13 | Must | MS-R5 |
| US-MOB-005 | Complete MPI and health check on the tablet | Technician | FR-MOB-008 | 8 | Must | MS-R5 |
| US-MOB-006 | Be notified without relying on a notification | All app users | FR-MOB-009 | 3 | Should | MS-R5 |
| US-MET-001 | See the operations metrics | Admin, Manager | FR-MET-001, FR-MET-002 | 8 | Must | MS-R5 |
| US-MET-002 | See money and sales figures I trust | Admin, Director | FR-MET-003, FR-MET-004, FR-MET-005 | 8 | Must | MS-R5 |
| US-MET-003 | Open the rows behind a number | Admin, Manager | FR-MET-002 | 5 | Must | MS-R5 |
| US-MET-004 | See a figure that is current and honestly blank | Admin | FR-MET-006, FR-MET-007, FR-MET-008 | 5 | Must | MS-R5 |
| US-PAY-001 | See the balance built from every deduction | Sales, Finance | FR-PAY-001, FR-PAY-004, FR-PAY-005, FR-PAY-006 | 8 | Must | MS-R3 |
| US-PAY-002 | Take cash and bank transfer on one deal | Sales, Finance | FR-PAY-003, FR-PAY-009, FR-PAY-010 | 8 | Must | MS-R3 |
| US-PAY-003 | Be refused an invoice until the balance is zero | Sales, Finance | FR-PAY-002, FR-PAY-007 | 8 | Must | MS-R3 |
| US-PAY-004 | Trust that a deduction cannot be counted twice | Finance | FR-PAY-008, FR-PAY-011, FR-PAY-012 | 5 | Must | MS-R3 |
| US-PAY-005 | Find a sold car that was never invoiced | Manager, Finance | FR-PAY-013 | 3 | Must | MS-R3 |
| US-JOB-007 | Have the car brought to Rainham for every viewing | Sales, Controller | FR-JOB-010 | 5 | Must | MS-R5 |
| US-NEWIN-010 | Have parts ordered only by a manager or supervisor | Workshop Manager | FR-NEWIN-090 | 5 | Must | MS-R5 |

**Coverage note.** `FR-AUTH-010` (CSRF), `FR-RBAC-010` (server-side enforcement), `FR-MEDIA-006` (upload validation), `FR-DASH-005` (KPI definitions) and `FR-LIFE-002` (append-only history) are cross-cutting controls: they are exercised by every story in their area and are traced directly to tests rather than to a single story. They appear in [TRACEABILITY_MATRIX.md](../TRACEABILITY_MATRIX.md) against their test IDs.

Numbering rule: requirement IDs are assigned once and never reused. Where a drafting gap was closed by extending an existing requirement, the later number was left unused rather than backfilled. The story index above is the authoritative map from a requirement to the story that delivers it.

## 4. Acceptance criteria

### 4.1 EP-AUTH

**US-AUTH-001 — Log in with email and password** (3 pts)

```gherkin
AC-US-AUTH-001-01
Given an ACTIVE user with a valid password
When they POST /api/v1/auth/login with that email and password
Then they receive 200, a session cookie (HttpOnly, Secure, SameSite=Lax) and the user summary
And an audit event AUTH_LOGIN_SUCCEEDED is recorded with the request id and IP

AC-US-AUTH-001-02
Given any email
When a wrong password is supplied
Then the response is 401 with code INVALID_CREDENTIALS
And the body is identical whether or not the email exists
And AUTH_LOGIN_FAILED is audited with the attempted email hashed, never the password

AC-US-AUTH-001-03
Given a user whose status is DISABLED
When they supply correct credentials
Then the response is 401 INVALID_CREDENTIALS (no status disclosure) and no session is created
And no session row exists in spring_session for that principal
```

**US-AUTH-002 — Log out** (1 pt)

```gherkin
AC-US-AUTH-002-01
Given an authenticated session
When the user POSTs /api/v1/auth/logout
Then the server deletes the session row, clears the cookie, returns 204 and an audit event AUTH_LOGOUT is written

AC-US-AUTH-002-02
Given a session was destroyed by logout
When the old cookie value is replayed against GET /api/v1/me
Then the response is 401 UNAUTHENTICATED
```

**US-AUTH-003 — Session expiry and rotation** (3 pts)

```gherkin
AC-US-AUTH-003-01
Given an idle authenticated session older than 30 minutes
When any authenticated request is made
Then the response is 401 SESSION_EXPIRED and the client is redirected to /login with a return path

AC-US-AUTH-003-02
Given a session created more than 8 hours ago
When any authenticated request is made
Then the response is 401 SESSION_EXPIRED regardless of activity

AC-US-AUTH-003-03
Given a session established before login rotation
When login succeeds
Then the previous session id is invalidated and the new id is not derivable from it

AC-US-AUTH-003-04
Given the session cookie
Then it carries HttpOnly, Secure, SameSite=Lax and the configured name prefix, and no session identifier appears in any response body or log line
```

**US-AUTH-004 — Request a password reset** (3 pts)

```gherkin
AC-US-AUTH-004-01
Given an ACTIVE user's email
When POST /api/v1/auth/forgot-password is called
Then the response is 202 with an empty body and a reset email is sent within 60 seconds

AC-US-AUTH-004-02
Given an email that does not exist
When the same endpoint is called
Then the response is 202 with the same body and headers and no email is sent
And the response time is within 100 ms of the existing-user case (constant-time behaviour)

AC-US-AUTH-004-03
Given a reset token issued earlier
When a second reset is requested for the same user
Then the earlier token is invalidated and only the newest token resolves

AC-US-AUTH-004-04
Given more than 3 requests for one username or email, or more than 20 from one IP, within an hour (`ADR-164`)
When another reset is requested
Then the response is 429 RATE_LIMITED
```

**US-AUTH-005 — Set a password from a reset link** (3 pts)

```gherkin
AC-US-AUTH-005-01
Given a valid unused reset token within 60 minutes
When the user posts a compliant new password
Then the password changes, the token is marked used, all sessions for that user are deleted, and PASSWORD_RESET is audited

AC-US-AUTH-005-02
Given a token already used, expired or unknown
When it is submitted
Then the response is 400 INVALID_TOKEN and no password changes

AC-US-AUTH-005-03
Given a reset of the same password as one of the last three
Then the response is 422 PASSWORD_REUSED
```

**US-AUTH-006 — Change my own password** (2 pts)

```gherkin
AC-US-AUTH-006-01
Given an authenticated user
When they submit their current password and a compliant new one
Then the password changes, every session except the current one is revoked, and PASSWORD_CHANGED is audited

AC-US-AUTH-006-02
Given an incorrect current password
Then the response is 403 INVALID_CURRENT_PASSWORD and nothing changes
```

**US-AUTH-007 — Accept an invitation** (3 pts)

```gherkin
AC-US-AUTH-007-01
Given an INVITED user with a valid invite token
When they open /accept-invitation and set a password
Then the account becomes ACTIVE, the token is consumed, and USER_ACTIVATED is audited

AC-US-AUTH-007-02
Given an invite token older than 7 days
Then acceptance fails with 400 TOKEN_EXPIRED and the administrator can re-invite

AC-US-AUTH-007-03
Given an INVITED user who has not accepted
Then login fails with 401 and no session is created
```

**US-AUTH-008 — Suspend or disable an account** (2 pts)

```gherkin
AC-US-AUTH-008-01
Given an ACTIVE user with two live sessions
When an administrator sets their status to DISABLED with a reason
Then both session rows are deleted, the user receives 401 on the next request, and USER_DISABLED is audited

AC-US-AUTH-008-02
Given the last remaining active SYSTEM_ADMIN
When an administrator attempts to disable them
Then the response is 409 LAST_ADMIN_PROTECTED and nothing changes

AC-US-AUTH-008-03
Given a user disabled 5 seconds ago and a request already in flight with a valid cookie
Then an access-protected endpoint returns 401 within 30 seconds
```

**US-AUTH-009 — Be protected from brute force** (3 pts)

```gherkin
AC-US-AUTH-009-01
Given five consecutive failed logins for one account
Then the account locks for 15 minutes, LOGIN_LOCKED is audited, and the response remains 401 INVALID_CREDENTIALS

AC-US-AUTH-009-02
Given more than 30 wrong attempts per minute from one IP, or more than 10 in five minutes for one username or email (`ADR-164`)
Then the response is 429 RATE_LIMITED before the password is evaluated, and RATE_LIMIT_TRIGGERED is audited

AC-US-AUTH-009-03
Given a password shorter than 12 characters or on the blocklist
Then creation/reset returns 422 with fieldErrors for password
```

**US-AUTH-010 — Enrol an authenticator** (3 pts)

```gherkin
AC-US-AUTH-010-01
Given an ACTIVE user who has signed in and has no confirmed second factor
When they POST /api/v1/auth/totp/enrol
Then they receive a Base32 secret and an otpauth:// URI exactly once
And the secret is stored, but the account is not yet enrolled

AC-US-AUTH-010-02
Given an enrolment has been started
When the user POSTs a valid 6-digit code to /api/v1/auth/totp/confirm
Then the account becomes enrolled, TOTP_ENROLLED is audited, and the security version is bumped so every session — including the current one — must sign in again

AC-US-AUTH-010-03
Given an enrolment has been started
When the user supplies an invalid code
Then the response is 401 INVALID_TOTP, the account remains unenrolled, and nothing is audited as success

AC-US-AUTH-010-04
Given the user is already enrolled
When they call /api/v1/auth/totp/enrol
Then the response is 409 TOTP_ALREADY_ENROLLED: only an administrator reset can replace a confirmed factor
```

**US-AUTH-011 — Sign in with a second factor** (3 pts)

```gherkin
AC-US-AUTH-011-01
Given an enrolled ACTIVE user
When they POST username, password and a valid current TOTP code
Then they receive a full session, and the accepted time step is recorded so the same code cannot be used again

AC-US-AUTH-011-02
Given an enrolled user
When the code is missing, wrong, or a step already used
Then the response is 401 INVALID_CREDENTIALS — identical to a wrong password — and the audit reason is TOTP_MISSING, TOTP_INVALID or TOTP_REPLAY

AC-US-AUTH-011-03
Given a user with no confirmed factor and totp_required true
When they sign in with a correct password
Then they receive a restricted session that can reach only the enrolment endpoints, logout, me and csrf; every other endpoint returns 403 RESTRICTED_SESSION

AC-US-AUTH-011-04
Given a user with no confirmed factor and totp_required waived by an administrator
When they sign in with a correct password
Then they receive a full session, and the waiver is visible in the user detail as "not enrolled"
```

**US-AUTH-012 — Recover access without an email address** (5 pts)

```gherkin
AC-US-AUTH-012-01
Given an actor with users.manage and a user with no email address
When they POST /api/v1/auth/users/{id}/temporary-password
Then the response contains a temporary password exactly once, an expiry, and the audit event TEMPORARY_PASSWORD_ISSUED without the credential itself

AC-US-AUTH-012-02
Given a temporary password has been issued
When the user signs in with it
Then they receive only a restricted session that can change the password, and every other endpoint returns 403 until the password is changed

AC-US-AUTH-012-03
Given a temporary password has been issued
When the user changes their password
Then the temporary credential is spent — it can never be used again, its expiry is cleared, and all sessions are revoked

AC-US-AUTH-012-04
Given a temporary password has passed its expiry
When the user attempts to sign in with it
Then the response is 401 INVALID_CREDENTIALS with audit reason PASSWORD_EXPIRED, and a new credential must be issued

AC-US-AUTH-012-05
Given a temporary password has been issued for an account that was locked
Then the lockout is cleared, because the administrator has verified the person out of band
```

**US-AUTH-013 — Reset a lost authenticator** (3 pts)

```gherkin
AC-US-AUTH-013-01
Given an actor with users.manage and an enrolled user who has lost their device
When they POST /api/v1/auth/users/{id}/totp-reset
Then the secret, enrolment timestamp and last used step are cleared, sessions are revoked, and TOTP_RESET is audited

AC-US-AUTH-013-02
Given the reset has been performed
When the user next signs in
Then they receive a restricted session that can only enrol a new factor, and cannot reach any business endpoint

AC-US-AUTH-013-03
Given the user was not enrolled
When an administrator calls the reset endpoint
Then it succeeds idempotently and is audited with alreadyUnenrolled true, so acting on stale information is never an error
```

**US-AUTH-014 — Be denied recovery I am not entitled to** (2 pts)

```gherkin
AC-US-AUTH-014-01
Given an actor without users.manage
When they call either recovery endpoint
Then the response is 403 and ACCESS_DENIED is audited

AC-US-AUTH-014-02
Given a recipient tries to fetch the temporary password again
Then there is no endpoint that returns it: the value exists only in the issuing response
```

### 4.2 EP-RBAC

**US-RBAC-001 — Browse and search users** (3 pts)

```gherkin
AC-US-RBAC-001-01
Given an actor with users.view
When they GET /api/v1/users?q=priya&status=ACTIVE&page=0
Then they receive a paginated list with name, email, status, roles and lastLoginAt

AC-US-RBAC-001-02
Given an actor without users.view
Then the endpoint returns 403 FORBIDDEN and the audit event ACCESS_DENIED is written
```

**US-RBAC-002 — Create a user and assign roles** (5 pts)

```gherkin
AC-US-RBAC-002-01
Given an actor with users.manage and the STOCK_CONTROLLER role's grants
When they create a user with valid details and the STOCK_CONTROLLER role
Then the user is created INVITED, an invitation email is sent, USER_CREATED is audited, and the response is 201

AC-US-RBAC-002-02
Given the same actor
When they attempt to assign SYSTEM_ADMIN
Then the response is 403 PRIVILEGE_ESCALATION and nothing is created

AC-US-RBAC-002-03
Given an email already in use (differing only by case)
Then the response is 409 EMAIL_ALREADY_EXISTS
```

**US-RBAC-003 — Edit a user's details** (2 pts)

```gherkin
AC-US-RBAC-003-01
Given an existing user
When an authorised actor updates first name, last name, phone or job title
Then the response is 200 with the updated record and USER_UPDATED is audited with the changed field names only
```

**US-RBAC-004 — Change account status** (2 pts)

```gherkin
AC-US-RBAC-004-01
Given an ACTIVE user
When an authorised actor suspends them with a reason
Then the status becomes SUSPENDED, sessions are revoked, and USER_SUSPENDED is audited

AC-US-RBAC-004-02
Given a SUSPENDED user
When they are reactivated
Then they can authenticate again and USER_REACTIVATED is audited

AC-US-RBAC-004-03
Given a status change without a reason for suspension/disable
Then the response is 422 REASON_REQUIRED
```

**US-RBAC-005 — Assign and revoke roles** (3 pts)

```gherkin
AC-US-RBAC-005-01
Given a user with STOCK_CONTROLLER
When an authorised actor adds SALES_EXECUTIVE
Then both roles apply immediately, the user's security_version increments, their sessions are destroyed, and ROLE_ASSIGNED is audited

AC-US-RBAC-005-02
Given a user whose roles would become empty
When the last role is revoked
Then the response is 409 USER_REQUIRES_ROLE and nothing changes

AC-US-RBAC-005-03
Given an actor editing their own roles
Then the response is 403 SELF_ROLE_CHANGE_FORBIDDEN

AC-US-RBAC-005-04
Given a role whose permissions include codes the actor does not hold
Then the assignment is rejected with 403 PRIVILEGE_ESCALATION
```

**US-RBAC-006 — Review a role's permissions** (2 pts)

```gherkin
AC-US-RBAC-006-01
Given an actor with roles.view
When they GET /api/v1/roles and /api/v1/roles/{id}
Then they see each role, its system flag, user count and granted permission codes grouped by module

AC-US-RBAC-006-02
Given the permission catalog
When a client POSTs, PATCHes or DELETEs /api/v1/permissions
Then the response is 405 or 404 — the catalog is read-only
```

**US-RBAC-007 — Edit a role's permissions** (5 pts)

```gherkin
AC-US-RBAC-007-01
Given an actor with roles.manage
When they replace a role's permissions with a subset of their own
Then the change applies, every affected user's security_version increments, their sessions are destroyed, and ROLE_PERMISSIONS_CHANGED is audited with added/removed codes

AC-US-RBAC-007-02
Given the SYSTEM_ADMIN role
When any actor attempts to edit it
Then the response is 403 SYSTEM_ROLE_IMMUTABLE

AC-US-RBAC-007-03
Given a permission code that is not in the catalog
Then the response is 422 UNKNOWN_PERMISSION and no partial change is persisted

AC-US-RBAC-007-04
Given a user holding the role
Then within 30 seconds they are denied actions the role no longer grants, and GET /api/v1/me no longer lists the removed codes
```

### 4.3 EP-DASH

**US-DASH-001 — See inventory KPIs** (5 pts)

```gherkin
AC-US-DASH-001-01
Given vehicles across statuses
When an actor with dashboard.view loads /dashboard
Then eight inventory cards render with values matching the definitions in PRD §7.4 and a tooltip defining each metric

AC-US-DASH-001-02
Given the KPI endpoint is called twice within 60 seconds
Then the second response is served from cache and the payload includes asOf

AC-US-DASH-001-03
Given the user lacks dashboard.view
Then /dashboard redirects to /403 and the API returns 403
```

**US-DASH-002 — See financial KPIs when permitted** (5 pts)

```gherkin
AC-US-DASH-002-01
Given an actor with dashboard.view and inventory.view_cost and inventory.view_profit
Then financial cards render with GBP formatting to two decimals

AC-US-DASH-002-02
Given an actor with dashboard.view but without inventory.view_cost
Then the purchase value, landed capital and average purchase price cards are absent from the DOM
And GET /api/v1/dashboard/kpis contains no cost keys at all

AC-US-DASH-002-03
Given an actor without inventory.view_profit
Then expected margin and realised gross profit cards and keys are absent
```

**US-DASH-003 — See charts** (5 pts)

```gherkin
AC-US-DASH-003-01
Given at least one vehicle
Then four charts render: status distribution, 12-month acquisitions vs sales, top makes, age buckets

AC-US-DASH-003-02
Given a dataset with no sales history
Then the acquisitions/sales chart renders an empty-state message rather than axes with fabricated data

AC-US-DASH-003-03
Given the chart endpoint for an actor without cost permission
Then no chart series contains monetary cost values
```

**US-DASH-004 — See operational widgets** (3 pts)

```gherkin
AC-US-DASH-004-01
Given recent activity
Then widgets show the five most recent vehicles added, the five most recent updates, vehicles requiring attention, and preparation tasks due within 7 days

AC-US-DASH-004-02
Given a vehicle missing publication data
Then it appears in "requires attention" with the specific missing field listed

AC-US-DASH-004-03
Given a widget with no rows
Then an empty state explains what would appear here, with no error styling
```

### 4.4 EP-VEH

**US-VEH-001 — Create a vehicle** (8 pts)

```gherkin
AC-US-VEH-001-01
Given an actor with inventory.create
When they submit the intake form with required fields (make, model, year, registration or VIN, mileage, fuel, transmission, body, colour)
Then a vehicle is created in DRAFT, stock_id matches CGM-<year>-\d{6}, and VEHICLE_CREATED is audited

AC-US-VEH-001-02
Given an existing VIN
When another vehicle is created with it
Then the response is 409 DUPLICATE_VIN and the message names the conflicting stock_id

AC-US-VEH-001-03
Given an existing registration with different spacing or case
When another vehicle is created with it
Then the response is 409 DUPLICATE_REGISTRATION

AC-US-VEH-001-04
Given two concurrent creates
Then stock_ids are unique; no duplicate sequence value is issued

AC-US-VEH-001-05
Given a year outside 1900..next calendar year, or a negative mileage
Then the response is 422 with fieldErrors
```

**US-VEH-002 — View a vehicle's details** (5 pts)

```gherkin
AC-US-VEH-002-01
Given an actor with inventory.view
Then /inventory/:id shows Overview, Condition & Inspection, Preparation, Documents, Images and History tabs

AC-US-VEH-002-02
Given an actor without inventory.view_cost
Then the Pricing tab is absent and the JSON response contains no purchasePrice, landedCost or cost keys

AC-US-VEH-002-03
Given an unknown id
Then /inventory/:id renders a 404 page with a link back to inventory, and the API returns 404 NOT_FOUND
```

**US-VEH-003 — Edit a vehicle** (5 pts)

```gherkin
AC-US-VEH-003-01
Given an actor with inventory.update
When they change mileage and colour
Then the response is 200, updated_at changes, and VEHICLE_UPDATED is audited with only changed field names

AC-US-VEH-003-02
Given a stale version number
When the PATCH is submitted
Then the response is 412 VERSION_CONFLICT and the UI offers to reload the current values

AC-US-VEH-003-03
Given a DISABLED or archived vehicle
When an edit is attempted
Then the response is 409 VEHICLE_NOT_EDITABLE (archived) or 403 (disabled actor)
```

**US-VEH-004 — Delete a draft vehicle** (2 pts)

```gherkin
AC-US-VEH-004-01
Given a DRAFT vehicle with no purchases, costs, reservations, sales or documents
When an actor with inventory.update confirms deletion
Then the vehicle is soft-deleted, disappears from lists, and VEHICLE_DELETED is audited

AC-US-VEH-004-02
Given a vehicle past DRAFT or with financial records
Then the response is 409 DELETE_NOT_PERMITTED and nothing changes
```

**US-VEH-005 — Set prices and target margin** (5 pts)

```gherkin
AC-US-VEH-005-01
Given an actor with inventory.update_pricing
When they set sellingPrice 15995.00, minSellingPrice 15000.00 and targetMarginPct 12.00
Then the response is 200, pricing_status becomes PRICED, and PRICE_CHANGED is audited with old and new values

AC-US-VEH-005-02
Given a selling price below the minimum
Then the response is 422 SELLING_BELOW_MINIMUM unless inventory.approve is held, in which case it is accepted and audited as PRICE_OVERRIDE_APPROVED

AC-US-VEH-005-03
Given a negative price or more than two decimal places
Then the response is 422 with a fieldError
```

**US-VEH-006 — See cost fields only when permitted** (5 pts)

```gherkin
AC-US-VEH-006-01
Given a SALES_EXECUTIVE on GET /api/v1/vehicles and /api/v1/vehicles/{id}
Then the JSON contains no purchasePrice, landedCost, additionalCosts, minSellingPrice or margin keys — absent, not null

AC-US-VEH-006-02
Given the same actor
Then the UI shows no price/cost columns, and network responses captured in the E2E test contain no such keys

AC-US-VEH-006-03
Given a STOCK_CONTROLLER with inventory.view_cost but not inventory.view_profit
Then costs are present and margin/expected-profit keys are absent
```

**US-VEH-007 — See archived vehicles on demand** (1 pt)

```gherkin
AC-US-VEH-007-01
Given archived vehicles exist
When the list is requested without the archived filter
Then archived vehicles are excluded from results and from totals

AC-US-VEH-007-02
Given includeArchived=true
Then archived vehicles appear with an ARCHIVED badge and cannot be reserved or sold
```

### 4.5 EP-SRCH

**US-SRCH-001 — Search inventory by keyword** (5 pts)

```gherkin
AC-US-SRCH-001-01
Given a vehicle with registration AB12 CDE
When the user searches ab12cde
Then that vehicle is returned

AC-US-SRCH-001-02
Given a partial VIN, stock reference, make, model or variant
Then trigram matching returns relevant results ranked by similarity

AC-US-SRCH-001-03
Given a search term with SQL metacharacters
Then the response is 200 with no results or safe results, never a 500, and no injection occurs
```

**US-SRCH-002 — Filter inventory** (5 pts)

```gherkin
AC-US-SRCH-002-01
Given any combination of status, make, model, fuel, transmission, body, location, assigned user, price, mileage and year filters
Then results satisfy every applied filter simultaneously and totals reflect the filtered set

AC-US-SRCH-002-02
Given a price range where min > max
Then the response is 422 INVALID_RANGE with a fieldError

AC-US-SRCH-002-03
Given filters are applied
Then they are reflected in the URL query string and survive a page reload
```

**US-SRCH-003 — Sort and page results** (3 pts)

```gherkin
AC-US-SRCH-003-01
Given page=0 and size=25
Then exactly 25 rows (or fewer on the last page) are returned with total and totalPages

AC-US-SRCH-003-02
Given size=500
Then the response is 422 MAX_PAGE_SIZE_EXCEEDED (maximum 100)

AC-US-SRCH-003-03
Given sorting by a non-whitelisted field
Then the response is 422 INVALID_SORT_FIELD

AC-US-SRCH-003-04
Given two rows share the same sort value
Then ordering is deterministic because id is appended as a tiebreaker
```

### 4.6 EP-MEDIA

**US-MEDIA-001 — Upload and order vehicle images** (5 pts)

```gherkin
AC-US-MEDIA-001-01
Given an actor with inventory.manage_documents
When they upload a JPEG under 20 MB
Then the image is stored outside the web root, a thumbnail is generated, the first upload becomes primary, and MEDIA_UPLOADED is audited

AC-US-MEDIA-001-02
Given a file whose extension is .jpg but whose bytes are not an allowed image type
Then the response is 400 UNSUPPORTED_FILE_TYPE and nothing is stored

AC-US-MEDIA-001-03
Given an image containing GPS EXIF data
Then the stored and served image contains no EXIF metadata

AC-US-MEDIA-001-04
Given the 31st image for one vehicle
Then the response is 422 IMAGE_LIMIT_EXCEEDED
```

**US-MEDIA-002 — Upload vehicle documents** (5 pts)

```gherkin
AC-US-MEDIA-002-01
Given a PDF under 20 MB
When it is uploaded with category V5C and visibility RESTRICTED
Then the document is linked to the vehicle and DOCUMENT_UPLOADED is audited with category and visibility

AC-US-MEDIA-002-02
Given a file exceeding 20 MB
Then the response is 413 FILE_TOO_LARGE

AC-US-MEDIA-002-03
Given a filename containing path traversal or control characters
Then the stored object key is a random identifier and the original name is recorded only as metadata
```

**US-MEDIA-003 — Download a document only with permission** (5 pts)

```gherkin
AC-US-MEDIA-003-01
Given a stored document and an actor with inventory.view
When they GET /api/v1/files/{id}
Then the bytes stream with Content-Disposition: attachment, X-Content-Type-Options: nosniff, Cache-Control: private, no-store, and DOCUMENT_DOWNLOADED is audited

AC-US-MEDIA-003-02
Given an actor without any document permission
Then the response is 403 and the audit event ACCESS_DENIED is written with the file id

AC-US-MEDIA-003-03
Given the storage key of a file
When it is requested directly from the web server path
Then the response is 404 — the storage volume is not reachable over HTTP

AC-US-MEDIA-003-04
Given a RESTRICTED document
Then only actors with inventory.manage_documents or audit.view may download it; others receive 403
```

**US-MEDIA-004 — Delete a file** (2 pts)

```gherkin
AC-US-MEDIA-004-01
Given a stored file
When an authorised actor deletes it
Then the link is soft-deleted, the file disappears from the gallery, and DOCUMENT_DELETED is audited

AC-US-MEDIA-004-02
Given a vehicle already published
When its primary image is deleted leaving fewer than the minimum
Then the vehicle remains PUBLISHED but appears in "requires attention"
```

### 4.7 EP-LIFE

**US-LIFE-001 — Move a vehicle through its lifecycle** (8 pts)

```gherkin
AC-US-LIFE-001-01
Given a vehicle in DRAFT and an actor with inventory.create
When they POST /vehicles/{id}/transitions with target AWAITING_PURCHASE_APPROVAL
Then the status changes, a history row is appended, and STATUS_CHANGED is audited

AC-US-LIFE-001-02
Given a transition not in the matrix (e.g. RECEIVED → SOLD)
Then the response is 422 INVALID_TRANSITION with the current status and allowed targets

AC-US-LIFE-001-03
Given a transition whose guard fails (e.g. publish without images)
Then the response is 422 with code PUBLICATION_REQUIREMENTS_UNMET and the unmet items listed

AC-US-LIFE-001-04
Given the actor lacks the permission for that specific transition
Then the response is 403 TRANSITION_FORBIDDEN

AC-US-LIFE-001-05
Given GET /vehicles/{id}/history
Then rows are ordered oldest first and are immutable — no endpoint updates or deletes them

AC-US-LIFE-001-06
Given two concurrent identical transitions
Then exactly one succeeds and the other receives 409 or 412; history contains exactly one row
```

**US-LIFE-002 — Record an inspection** (5 pts)

```gherkin
AC-US-LIFE-002-01
Given an actor with inventory.manage_inspection and a template with 12 items
When they submit results for all items with an overall result
Then an inspection record is created with a snapshot of the template items

AC-US-LIFE-002-02
Given the template is edited afterwards
Then the historical inspection still shows the original items and results

AC-US-LIFE-002-03
Given an inspection with a FAILED item marked mandatory
Then the overall result cannot be PASSED (422 INSPECTION_RESULT_INCONSISTENT)

AC-US-LIFE-002-04
Given a vehicle with no inspection
When READY_FOR_SALE is requested from UNDER_INSPECTION
Then the transition is rejected by its guard
```

**US-LIFE-003 — Manage preparation tasks** (5 pts)

```gherkin
AC-US-LIFE-003-01
Given a vehicle in PREPARATION_REQUIRED
When a mandatory task with a due date and estimated cost is added
Then the task appears in the vehicle and in upcoming tasks

AC-US-LIFE-003-02
Given an actor completes the task with actualCost 250.00
Then exactly one vehicle_costs row exists with source_type PREPARATION_TASK and source_id = task id

AC-US-LIFE-003-03
Given the same task is completed twice (including concurrently)
Then still exactly one cost row exists and landed cost increases by 250.00 once

AC-US-LIFE-003-04
Given unfinished mandatory tasks
When READY_FOR_SALE is requested from UNDER_PREPARATION
Then the transition is rejected and the outstanding tasks are listed
```

**US-LIFE-004 — Publish a vehicle** (5 pts)

```gherkin
AC-US-LIFE-004-01
Given a READY_FOR_SALE vehicle with price, minimum price, 3 images, required documents and a passing inspection
When an actor with inventory.publish publishes it
Then status becomes PUBLISHED, published_at is set, and VEHICLE_PUBLISHED is audited

AC-US-LIFE-004-02
Given a vehicle missing any requirement
Then the response is 422 PUBLICATION_REQUIREMENTS_UNMET listing each missing item

AC-US-LIFE-004-03
Given a PUBLISHED vehicle
When it is unpublished
Then status returns to READY_FOR_SALE and published_at is cleared but retained in history
```

**US-LIFE-005 — Reserve a vehicle** (5 pts)

```gherkin
AC-US-LIFE-005-01
Given a PUBLISHED vehicle and an actor with inventory.reserve
When they reserve it for a customer until a date
Then status becomes RESERVED, resume_status stores PUBLISHED, and VEHICLE_RESERVED is audited

AC-US-LIFE-005-02
Given an existing ACTIVE reservation
When another reservation is attempted
Then the response is 409 VEHICLE_ALREADY_RESERVED

AC-US-LIFE-005-03
Given a vehicle that is not READY_FOR_SALE or PUBLISHED
Then the response is 422 VEHICLE_NOT_RESERVABLE

AC-US-LIFE-005-04
Given two concurrent reservations within 50 ms
Then exactly one succeeds and the other receives 409
```

**US-LIFE-006 — Let a reservation expire** (3 pts)

```gherkin
AC-US-LIFE-006-01
Given an ACTIVE reservation past its expiry date
When the expiry job runs
Then the reservation becomes EXPIRED, the vehicle returns to resume_status, and RESERVATION_EXPIRED is audited

AC-US-LIFE-006-02
Given a reservation was cancelled manually
Then the job does not touch it and the vehicle remains in its current status

AC-US-LIFE-006-03
Given the job runs twice concurrently
Then it is idempotent — no duplicate history rows and no status flip-flop
```

**US-LIFE-007 — Record a sale** (8 pts)

```gherkin
AC-US-LIFE-007-01
Given a PUBLISHED vehicle, a customer and an actor with inventory.sell
When they create a sale at or above the minimum price
Then a sale is created with a unique sale_number, sale_price_snapshot and landed_cost_snapshot, the vehicle becomes SOLD, and SALE_RECORDED is audited

AC-US-LIFE-007-02
Given a sale price below the minimum
Then the response is 422 APPROVAL_REQUIRED unless an approval reference from an actor with inventory.approve is supplied

AC-US-LIFE-007-03
Given two concurrent sale requests
Then exactly one returns 201 and one returns 409 VEHICLE_ALREADY_SOLD; exactly one live sale exists

AC-US-LIFE-007-04
Given a sale is completed
Then the final status transition and the sale row are committed atomically; no state exists where status is SOLD without a live sale

AC-US-LIFE-007-05
Given a post-sale cost is added
Then the existing sale's landed_cost_snapshot and margin do not change

AC-US-LIFE-007-06
Given an actor with inventory.sell but without inventory.view_cost
Then the sale response excludes any cost or margin field
```

**US-LIFE-008 — Cancel a sale and resell** (3 pts)

```gherkin
AC-US-LIFE-008-01
Given a live sale
When an authorised actor cancels it with a reason
Then cancelled_at is set, the vehicle returns to a sellable status, and SALE_CANCELLED is audited

AC-US-LIFE-008-02
Given the cancelled sale
When the vehicle is sold again
Then a second sale succeeds and both sales remain queryable with distinct sale numbers

AC-US-LIFE-008-03
Given a DELIVERED sale
When cancellation is attempted
Then the response is 409 CANCELLATION_NOT_PERMITTED and nothing changes
```

### 4.8 EP-PROC

**US-PROC-001 — Manage suppliers** (3 pts)

```gherkin
AC-US-PROC-001-01
Given an actor with suppliers.manage
When they create a supplier with a name and contact details
Then it is created and SUPPLIER_CREATED is audited

AC-US-PROC-001-02
Given an actor without suppliers.manage
Then create/update returns 403, and the supplier list without suppliers.view returns 403
```

**US-PROC-002 — Record a purchase with lines** (8 pts)

```gherkin
AC-US-PROC-002-01
Given a supplier
When a purchase header is created with invoice number INV-1001
Then the header is DRAFT and a second header for the same supplier and invoice number is rejected with 409 DUPLICATE_INVOICE

AC-US-PROC-002-02
Given a DRAFT purchase
When a line linking a vehicle with amount 10000.00 is added
Then a PURCHASE_LINE cost row is created, the vehicle's purchase_price reflects it, and PURCHASE_LINE_ADDED is audited

AC-US-PROC-002-03
Given one purchase covering three vehicles
Then three lines coexist and the vehicle-to-purchase relation is many-to-one

AC-US-PROC-002-04
Given a second live purchase line for the same vehicle
Then the response is 409 VEHICLE_ALREADY_PURCHASED
```

**US-PROC-003 — Approve a purchase** (3 pts)

```gherkin
AC-US-PROC-003-01
Given a purchase in PENDING_APPROVAL and an actor with purchases.approve who is not the creator
Then approval succeeds, the status becomes APPROVED, and PURCHASE_APPROVED is audited

AC-US-PROC-003-02
Given the creator attempting self-approval where they are not SYSTEM_ADMIN
Then the response is 403 SELF_APPROVAL_FORBIDDEN

AC-US-PROC-003-03
Given approval
Then vehicles on the purchase can transition AWAITING_PURCHASE_APPROVAL → PURCHASED
```

**US-PROC-004 — Record an additional cost** (3 pts)

```gherkin
AC-US-PROC-004-01
Given a vehicle and an actor with purchases.manage
When they add a MANUAL cost of 350.00 category PREPARATION
Then the row is created with source_type MANUAL and landed cost increases by 350.00

AC-US-PROC-004-02
Given a negative amount
Then the response is 422 with a fieldError

AC-US-PROC-004-03
Given a cost on an archived vehicle
Then the response is 409 VEHICLE_ARCHIVED
```

**US-PROC-005 — See landed cost** (3 pts)

```gherkin
AC-US-PROC-005-01
Given a vehicle with purchase 10000.00 and costs 250.00 and 100.00
Then GET /vehicles/{id} returns landedCost "10350.00" for an actor with inventory.view_cost

AC-US-PROC-005-02
Given an actor without inventory.view_cost
Then the key is absent and the cost tab is not rendered

AC-US-PROC-005-03
Given the same vehicle in the valuation report
Then the reported landed cost equals the detail value
```

**US-PROC-006 — Attach a purchase invoice** (2 pts)

```gherkin
AC-US-PROC-006-01
Given a purchase
When a PDF invoice is attached
Then it is linked to the purchase and downloadable only through the permission-checked file endpoint
```

### 4.9 EP-SALE

**US-SALE-001 — Manage customers** (5 pts)

```gherkin
AC-US-SALE-001-01
Given an actor with customers.manage
When they create an individual customer with name, address and at least one contact method
Then the customer exists and CUSTOMER_CREATED is audited without logging the contact details

AC-US-SALE-001-02
Given an actor with customers.view only
Then they can read and search customers but cannot create or edit (403)

AC-US-SALE-001-03
Given a search by surname or postcode
Then matching customers are returned, paginated
```

**US-SALE-002 — Reserve for a customer** (3 pts)

```gherkin
AC-US-SALE-002-01
Given a customer and a PUBLISHED vehicle
When a reservation is created with a deposit amount and expiry
Then the reservation is ACTIVE and linked to the customer, and RESERVATION_CREATED is audited

AC-US-SALE-002-02
Given no expiry supplied
Then the configured default (7 days) is applied
```

**US-SALE-003 — Record a sale with approval gate** (8 pts)

```gherkin
AC-US-SALE-003-01
Given a reservation for the same customer
When a sale is created
Then the reservation closes and the sale succeeds

AC-US-SALE-003-02
Given an active reservation for a different customer
Then the response is 409 VEHICLE_RESERVED_FOR_OTHER_CUSTOMER

AC-US-SALE-003-03
Given a sale below the minimum price and no approval
Then the response is 422 APPROVAL_REQUIRED with the shortfall amount

AC-US-SALE-003-04
Given approval by an actor with inventory.approve
Then both requested and approved values are stored and SALE_PRICE_OVERRIDE_APPROVED is audited
```

**US-SALE-004 — Record delivery** (3 pts)

```gherkin
AC-US-SALE-004-01
Given a SOLD vehicle
When delivery is recorded with date and mileage
Then status becomes DELIVERED, delivered_at and delivery_mileage are set, and VEHICLE_DELIVERED is audited

AC-US-SALE-004-02
Given a delivery date before the sale date
Then the response is 422 INVALID_DELIVERY_DATE
```

**US-SALE-005 — Cancel a sale** (3 pts)

```gherkin
AC-US-SALE-005-01
Given a SOLD but undelivered vehicle
When a sales manager cancels the sale with a reason
Then the vehicle returns to PUBLISHED, the sale keeps its record with cancelled_at, and SALE_CANCELLED is audited
```

### 4.10 EP-RPT

**US-RPT-001 — Discover reports I can run** (2 pts)

```gherkin
AC-US-RPT-001-01
Given an actor with reports.view
Then GET /api/v1/reports lists only reports whose required permission the actor holds, each with title, description and required permission

AC-US-RPT-001-02
Given an actor with reports.view but without inventory.view_cost
Then the acquisition-cost report and the valuation report's cost columns are omitted
```

**US-RPT-002 — Run a report** (8 pts)

```gherkin
AC-US-RPT-002-01
Given the current stock report
Then columns are stock id, VRM, make, model, variant, year, mileage, status, days in stock and location, plus selling price when permitted

AC-US-RPT-002-02
Given the ageing report
Then rows are grouped by bucket (0-30, 31-60, 61-90, 91-180, 180+) and reconcile to the dashboard ageing KPI

AC-US-RPT-002-03
Given the sold vehicle report
Then only non-cancelled sales in the period appear, with sale price and margin (margin only with inventory.view_profit)

AC-US-RPT-002-04
Given a report parameter with an invalid date range
Then the response is 422 INVALID_RANGE
```

**US-RPT-003 — Export a report safely** (5 pts)

```gherkin
AC-US-RPT-003-01
Given an actor with reports.export
When they export CSV
Then the file streams with a sanitised filename and correct content type

AC-US-RPT-003-02
Given a value beginning with =, +, -, @, tab or carriage return
Then the exported cell is prefixed with a single quote

AC-US-RPT-003-03
Given an actor without reports.export
Then the export endpoint returns 403 while the report itself remains viewable

AC-US-RPT-003-04
Given an export runs
Then a REPORT_EXPORTED audit event records report key, row count, filter hash and actor

AC-US-RPT-003-05
Given 10,000 rows
Then the export completes within 30 s and the application's heap does not hold the full result set

AC-US-RPT-003-06
Given two exports are running
When a third starts
Then it receives 429 EXPORT_CONCURRENCY_LIMIT
```

### 4.11 EP-AUD

**US-AUD-001 — Investigate activity** (5 pts)

```gherkin
AC-US-AUD-001-01
Given an actor with audit.view
When they filter by actor, action, entity type, entity id and date range
Then results are paginated newest first and each row shows actor, action, entity, timestamp and request id

AC-US-AUD-001-02
Given a status change event
Then the row includes from and to values

AC-US-AUD-001-03
Given a user without audit.view
Then the endpoint returns 403 and the UI route shows /403
```

**US-AUD-002 — Rely on the audit trail being tamper-evident** (3 pts)

```gherkin
AC-US-AUD-002-01
Given the application database role
When an UPDATE or DELETE on audit_logs is attempted
Then the statement fails with an insufficient-privilege or trigger error

AC-US-AUD-002-02
Given any audit row
Then it contains no password, token, session id or file content, and free-text fields are redacted per the allow-list

AC-US-AUD-002-03
Given a failed sensitive action
Then ACCESS_DENIED is written with actor, target and request id
```

### 4.12 EP-SYS

**US-SYS-001 — Configure operational settings** (3 pts)

```gherkin
AC-US-SYS-001-01
Given an actor with settings.manage
When they change ageing_threshold_days from 60 to 45
Then the dashboard ageing KPI and ageing report both use 45 without a restart

AC-US-SYS-001-02
Given a setting marked secret
Then GET /settings returns a masked placeholder and the value cannot be read back

AC-US-SYS-001-03
Given an actor with settings.view only
Then the settings page renders read-only and PATCH returns 403
```

**US-SYS-002 — Receive in-app notifications** (3 pts)

```gherkin
AC-US-SYS-002-01
Given a preparation task assigned to a user due within 3 days
Then that user receives a notification visible in the top bar with an unread count

AC-US-SYS-002-02
Given unread notifications
When the user marks all read
Then the count clears and the state persists on reload

AC-US-SYS-002-03
Given a user's notification
Then no other user can read or mark it
```

### 4.13 EP-HR

**US-HR-001 — Maintain employee records** (5 pts, MS-R7)

```gherkin
AC-US-HR-001-01
Given an actor with hr.manage_employees
When they create an employment for a user
Then the employment is listed and linked to exactly one active record per user

AC-US-HR-001-02
Given a user already has an active employment
When a second active employment is created
Then the response is 422 VALIDATION_FAILED and nothing is persisted

AC-US-HR-001-03
Given an employment edited by a manager
Then the change appears in the change log with actor, timestamp and before/after values
```

**US-HR-002 — Build and publish a rota** (5 pts, MS-R7)

```gherkin
AC-US-HR-002-01
Given shift patterns and a rota period
When an actor with hr.manage_rota assigns employees to shifts
Then the rota shows the assignments and remains in draft until published

AC-US-HR-002-02
Given an employee already assigned to a shift on a day
When they are assigned to a second overlapping shift that day
Then the response is 409 ROTA_CONFLICT

AC-US-HR-002-03
Given a published rota
Then affected employees can see it and it is permission-gated from those without hr.view
```

**US-HR-003 — Request and approve holidays** (5 pts, MS-R7)

```gherkin
AC-US-HR-003-01
Given an employee with entitlement in the current holiday year
When they submit a holiday request within their balance
Then the request is pending and reserves the days

AC-US-HR-003-02
Given a pending request within balance
When approved by an actor with hr.manage_holidays
Then the balance decreases and the change is logged

AC-US-HR-003-03
Given a request that would take the balance below zero without approval
Then it is refused with 422 HOLIDAY_BALANCE_EXCEEDED unless explicitly approved
```

**US-HR-004 — Record absences** (3 pts, MS-R7)

```gherkin
AC-US-HR-004-01
Given an employee
When an actor with hr.manage_absence records a sickness absence with start and end
Then the absence is listed and marked for return-to-work

AC-US-HR-004-02
Given an absence for an employee over a date range
When another absence overlapping that range is recorded
Then the response is 409 ABSENCE_OVERLAP

AC-US-HR-004-03
Given an absence with a restricted reason
Then the reason is gated from actors without the HR capability and absent from their payload
```

### 4.14 EP-DUE

**US-DUE-001 — Add a purchased car to Due-In from its VRM** (8 pts, MS-R3)

```gherkin
AC-US-DUE-001-01
Given a buyer entering a VRM never looked up before
When they confirm the lookup
Then the provider is called once and the full payload is stored against that VRM

AC-US-DUE-001-02
Given a VRM that already has a stored lookup
When the buyer enters it again
Then the stored payload is reused and the provider is not called again

AC-US-DUE-001-03
Given a stored lookup
When a buyer with duein.lookup requests a refresh
Then the cost is shown before confirmation and the spend total increases by that cost

AC-US-DUE-001-04
Given a due-in with neither a VRM nor a VIN
Then it is refused with 422 VALIDATION_FAILED
```

**US-DUE-002 — Record the purchase price, vendor, funder and fee lines** (8 pts, MS-R3)

```gherkin
AC-US-DUE-002-01
Given a price of 14050.00, buyer fee 492.00 (no VAT), transport 91.33 (VAT), assured 49.80 (no VAT)
Then total VAT is 18.27 and grand total is 14701.40

AC-US-DUE-002-02
Given a fee whose amount exceeds the grand total
Then the fee is refused with 422 VALIDATION_FAILED

AC-US-DUE-002-03
Given a computed total VAT or grand total
Then the field is read-only and a request to set it directly is refused

AC-US-DUE-002-04
Given the scheme is switched between Margin and Standard
Then the change is recorded in the change log with the previous value
```

**US-DUE-003 — Capture seller details, collection and bank details** (5 pts, MS-R3)

```gherkin
AC-US-DUE-003-01
Given seller bank details
Then they are stored encrypted and absent from the payload unless the actor holds duein.view_bank

AC-US-DUE-003-02
Given a collection address and a different alternative address
Then both are stored and the alternative is shown as the collection point

AC-US-DUE-003-03
Given on-site drop-off is selected
Then the collection route is marked and no transport is implied
```

**US-DUE-004 — Read the buying invoice into the fee fields** (5 pts, MS-R3)

```gherkin
AC-US-DUE-004-01
Given an invoice image
When OCR completes
Then fee and VAT values are returned as suggestions with a confidence, and nothing is persisted

AC-US-DUE-004-02
Given a low-confidence suggestion
When the buyer accepts it unchanged
Then the stored value records its source as OCR

AC-US-DUE-004-03
Given a corrected suggestion
Then the stored value records its source as manual and the original suggestion is retained
```

**US-DUE-005 — Pay the seller and add the car to stock** (8 pts, MS-R3)

```gherkin
AC-US-DUE-005-01
Given an incomplete seller payment detail or HPI not checked
When Pay is requested
Then it is refused with every unmet item listed

AC-US-DUE-005-02
Given a complete due-in
When Pay is confirmed
Then status is PAID with actor and timestamp

AC-US-DUE-005-03
Given a paid due-in
When Add to Stock and Create Purchase Invoice is invoked
Then the vehicle, purchase invoice, fee cost rows and link exist together

AC-US-DUE-005-04
Given a failure part-way through promotion
Then no vehicle, invoice or cost row is committed

AC-US-DUE-005-05
Given an unpaid due-in
Then promotion is refused with 409
```

**US-DUE-006 — Work the Due-In list** (5 pts, MS-R3)

```gherkin
AC-US-DUE-006-01
Given outstanding due-ins
Then the list groups by collection date and shows per-row, per-group and total balance due

AC-US-DUE-006-02
Given a collection date in the past
Then the row is flagged overdue and remains visible

AC-US-DUE-006-03
Given a cancelled due-in
Then it is excluded from balances and retained with its reason

AC-US-DUE-006-04
Given a seller with a mobile number
When an SMS is sent from a named template
Then the message is dispatched and audited

AC-US-DUE-006-05
Given a due-in whose purchase is externally funded
When 120 days pass from funding start
Then the record is flagged as funding-overdue and appears in the funding-ageing view

AC-US-DUE-006-06
Given a due-in the user wishes to cancel
When no cancellation reason is supplied
Then the status change is refused with 422 REASON_REQUIRED

AC-US-DUE-006-07
Given a due-in
Then its status is one of DUE_IN, BOOKED, DELAYED, COMPLETED or CANCELLED
And paid is a separate flag carrying actor and timestamp
And marking it paid does not change the status

AC-US-DUE-006-08
Given a lookup returning MOT history with a mileage anomaly flag
Then the test records and flags are stored against the vehicle and surfaced prominently

AC-US-DUE-006-09
Given a vehicle with lookup-sourced MOT tests
When a new test is appended with date, mileage, result and station
Then both the original and the appended test exist, distinguished by source

AC-US-DUE-006-10
Given MOT test records
Then the vehicle MOT expiry equals the expiry of the most recent test and cannot be set independently
```

### 4.15 EP-NEWIN

**US-NEWIN-001 — Find a car by brand and model family** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-001-01
Given stock exists across several makes
When the user opens the brand grid
Then one tile appears per make present in the reference data, not a hard-coded list

AC-US-NEWIN-001-02
Given a make is chosen
Then vehicles are grouped by model family and each row shows status tag, VRM, price and location

AC-US-NEWIN-001-03
Given a user without stock.view
Then the stock list and its API are both refused
```

**US-NEWIN-002 — Record a car's arrival and see delivery performance** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-002-01
Given a due-in is promoted
Then the vehicle exists with status New In and exactly one Valeting task

AC-US-NEWIN-002-02
Given a vehicle in transit
When Auction In is recorded
Then the Arrived on Forecourt date is set and the location becomes the arrival site in one transaction

AC-US-NEWIN-002-03
Given a purchase date and an arrival date
Then days purchase-to-arrival is derived and averages exclude vehicles missing either date

AC-US-NEWIN-002-04
Given an arrival date earlier than the purchase date
Then the action is refused
```

**US-NEWIN-003 — Work the New In list by location** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-003-01
Given vehicles at several locations
Then the list is grouped by location with a count per group and a total

AC-US-NEWIN-003-02
Given a location value not present in reference data
Then it cannot be entered, so grouping cannot fragment
```

**US-NEWIN-004 — Attach and find vehicle paperwork** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-004-01
Given a vehicle
When several multi-page documents are uploaded
Then each is stored against the vehicle and listed by category with service history first

AC-US-NEWIN-004-02
Given a restricted document
Then an unauthorised user is refused and the download is audited

AC-US-NEWIN-004-03
Given a vehicle is sold
Then its documents remain attached to the vehicle

AC-US-NEWIN-004-04
Given a vehicle arriving with a V5C, service records and MOT certificates
Then each is stored in the purchase document pack with service history and V5 sorted first

AC-US-NEWIN-004-05
Given a delivered vehicle
Then its document pack is read-only and no document can be added or removed

AC-US-NEWIN-004-06
Given a vehicle with no V5C in the pack
Then the missing document is recorded as an explicit gap
```

**US-NEWIN-005 — Build and print a deal quote for a customer** (8 pts, MS-R3)

```gherkin
AC-US-NEWIN-005-01
Given a vehicle price and a set of add-ons
Then the total cash price equals price plus selected add-ons

AC-US-NEWIN-005-02
Given amount to finance 15697.00, APR 11.90 and terms 36, 48 and 60 months
Then the monthly payments are 515.62, 407.59 and 343.38 respectively

AC-US-NEWIN-005-03
Given a saved quote
When the vehicle price later changes
Then re-printing the saved quote shows the original prices

AC-US-NEWIN-005-04
Given any printed quote
Then it carries the illustration disclaimer

AC-US-NEWIN-005-05
Given a quote is printed
Then no sale, reservation or financial obligation is created
```

**US-NEWIN-006 — Complete MPI and Health Check from the tablet** (8 pts, MS-R3)

```gherkin
AC-US-NEWIN-006-01
Given a vehicle arrived Friday at 12:00
Then its MPI deadline is 48 working hours later, excluding Saturday and Sunday

AC-US-NEWIN-006-02
Given the MPI deadline has passed and MPI is incomplete
Then the vehicle is flagged overdue and appears in the MPI overdue view

AC-US-NEWIN-006-03
Given a technician on the tablet
When each line item is marked Ok, Attention Required or Not OK
Then the states are stored with the inspection

AC-US-NEWIN-006-04
Given an administrative user on the vehicle screen
When they attempt to set MPI or Health Check completed directly
Then the API refuses the write

AC-US-NEWIN-006-05
Given a completed inspection
Then it is immutable and a re-inspection creates a new record preserving the first

AC-US-NEWIN-006-06
Given an MPI completion
Then the odometer reading recorded may differ from the stock mileage and both are kept
```

**US-NEWIN-007 — Keep service history and raise preparation tasks** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-007-01
Given service entries in chronological order
When an entry with a lower mileage than the previous one is added
Then it is refused or flagged, and the list stays ordered by mileage

AC-US-NEWIN-007-02
Given a task created on the tablet with a category, description and images
Then the same task appears on the admin vehicle screen with status Pending

AC-US-NEWIN-007-03
Given a completed task
Then it is excluded from the pending filter and records the actor and timestamp
```

**US-NEWIN-008 — Record faults, sign off the work and gate the workshop visit on parts** (13 pts, MS-R3)

```gherkin
AC-US-NEWIN-008-01
Given a health check finding
When the service man records it
Then a fault note is written to the vehicle log with actor and timestamp
And the workshop manager creates any task separately, optionally referencing that note
And a note and a task are never the same record

AC-US-NEWIN-008-02
Given recorded fault notes
When a Service Manager or Workshop Manager marks each required or not required and signs off
Then the sign-off records the individual and the timestamp
And parts may not be ordered before sign-off

AC-US-NEWIN-008-03
Given a signed-off task needing parts
When the workshop manager orders them
Then each part line is linked to its task and carries its own state

AC-US-NEWIN-008-04
Given a task whose parts have not all arrived
Then the vehicle is not workshop-ready and logistics refuses the move to the workshop
And the refusal names the tasks still awaiting parts

AC-US-NEWIN-008-05
Given every part for every signed-off task received
Then the vehicle is workshop-ready and logistics may move it

AC-US-NEWIN-008-06
Given a workshop-ready gate
When a dispatcher overrides it with a reason
Then the move is allowed, the override is recorded and audited, and it appears in reporting

AC-US-NEWIN-008-07
Given a task with parts ordered and received
When the task is cancelled and the parts returned with a supplier credit
Then the cost line shows ordered, returned and credited, and the net cost is zero

AC-US-NEWIN-008-08
Given a task with non-returnable parts
When the task is cancelled
Then the parts cost is not deleted or zeroed, remains against the vehicle as unrecovered, and appears in the wasted-spend report
```

**US-NEWIN-009 — Know when a car is ready for stock and how long it took** (5 pts, MS-R3)

```gherkin
AC-US-NEWIN-009-01
Given MPI complete, health check complete and every signed-off task complete
Then the vehicle is ready for stock

AC-US-NEWIN-009-02
Given an open signed-off task
Then the vehicle is not ready for stock and readiness cannot be set by hand

AC-US-NEWIN-009-03
Given a vehicle becoming ready for stock for the first time
Then the on-site date is set automatically and cannot be edited

AC-US-NEWIN-009-04
Given a purchase date and an on-site date
Then total cycle time in days is reported and excludes vehicles missing either date

AC-US-NEWIN-009-05
Given a car bought on Friday and keyed into the system on Monday
Then its purchase date is the Friday and its cycle time is not understated

AC-US-NEWIN-009-06
Given an unprepared vehicle
When a user attempts to move it into In Stock
Then the move is refused because readiness is false

AC-US-NEWIN-009-07
Given an unprepared vehicle and an authorised manager
When the manager overrides readiness with a written business reason
Then the vehicle may enter In Stock
And it is marked as live-before-ready in the worklist and in reports
And the override records actor, approver, reason and timestamp

AC-US-NEWIN-009-08
Given an override attempted without a stated reason
Then it is refused
```

### 4.16 EP-LOG

**US-LOG-001 — See where every car is and what it is waiting for** (8 pts, MS-R6)

```gherkin
AC-US-LOG-001-01
Given vehicles at several sites
Then the worklist groups by current location, then by logistics status, with a count per group

AC-US-LOG-001-02
Given a vehicle whose MPI and health check are both complete
Then both indicators are shown as derived from the inspection records

AC-US-LOG-001-03
Given a role without logistics.view
Then the worklist and its API are both refused
```

**US-LOG-002 — Change a car's location manually** (5 pts, MS-R6)

```gherkin
AC-US-LOG-002-01
Given a vehicle at Beckton
When a driver records a move to Prep Centre
Then the movement records from, to, actor and timestamp, and location history is appended

AC-US-LOG-002-02
Given a vehicle with an intended destination of Rainham
Then setting Move To does not change its current location

AC-US-LOG-002-03
Given a new site added to reference data
Then a route to it is available without a code change
```

**US-LOG-003 — Prioritise and sequence cars for movement** (5 pts, MS-R6)

```gherkin
AC-US-LOG-003-01
Given a vehicle with lifecycle status In Stock
When the dispatcher sets logistics status Priority
Then the lifecycle status remains In Stock

AC-US-LOG-003-02
Given a vehicle with an MOT expiry inside the warning threshold
Then it is shown in the warning state, distinct from a lapsed MOT

AC-US-LOG-003-03
Given a vehicle with an open Repairs task
Then the task is visible on the logistics row
```

**US-LOG-004 — Know when a car is in transit and when it has stalled** (5 pts, MS-R6)

```gherkin
AC-US-LOG-004-01
Given a vehicle that has departed a site
Then it is In Transit with origin, destination, driver and departure time

AC-US-LOG-004-02
Given a vehicle In Transit beyond the configured maximum
Then it is flagged stalled and listed for a dispatcher

AC-US-LOG-004-03
Given a vehicle moved for MOT
Then the movement is recorded and its return can be recorded the same way
```

**US-LOG-005 — Have location update automatically from the driver's device** (13 pts, MS-R6)

```gherkin
AC-US-LOG-005-01
Given no driver assignment for a vehicle
Then no automatic location change is accepted for it

AC-US-LOG-005-02
Given a device leaving a boundary and returning within the dwell period
Then no departure or arrival is recorded

AC-US-LOG-005-03
Given a device inside a target boundary for longer than the dwell period with sufficient accuracy
Then the vehicle's current location updates to that site

AC-US-LOG-005-04
Given a GPS fix below the configured accuracy
Then it is ignored for boundary decisions

AC-US-LOG-005-05
Given an automatic location change
Then its source and evidence are stored and no raw location trail is retained
```

**US-LOG-006 — Load several cars on one transporter and track the trip** (8 pts, MS-R6)

```gherkin
AC-US-LOG-006-01
Given a transporter with a capacity of five
When six vehicles are added to the manifest
Then the sixth is refused

AC-US-LOG-006-02
Given a vehicle already on an active trip
When it is added to another trip
Then the addition is refused with a conflict

AC-US-LOG-006-03
Given a trip with several stops
When the transporter unloads two cars at Prep and three at Rainham
Then each vehicle's location resolves to the site where it was unloaded

AC-US-LOG-006-04
Given a vehicle still aboard at the final stop
Then it is resolved to the final site and flagged as unexpected

AC-US-LOG-006-05
Given a vehicle loaded in error
When it is removed from the manifest before departure
Then the removal is accepted; after departure it requires a reason
```

**US-LOG-007 — Create and dispatch a job for one car** (8 pts, MS-R6)

```gherkin
AC-US-LOG-007-01
Given a dispatcher entering a run
When they add several jobs with the same driver, date and destination
Then those selections are retained between additions
And a job may be created with no driver yet and shown as No driver yet

AC-US-LOG-007-02
Given a job
Then it records one vehicle, one direction, a destination and any drop-offs
And the driver records the odometer and a damage check at start and a photo at arrival
```

**US-LOG-008 — Run a job as a driver and have it tracked** (8 pts, MS-R6)

```gherkin
AC-US-LOG-008-01
Given a driver starting a job
When they tap start, leave the yard and arrive
Then each action is timestamped and the job state follows those events
And the job is not moved by boundary geometry alone

AC-US-LOG-008-02
Given a driver's last reading is old
Then the screen shows the reading's age and the likely cause
And that stale reading is never used to change a vehicle's location
```

**US-LOG-009 — See whether a driver is on time against the map estimate** (5 pts, MS-R6)

```gherkin
AC-US-LOG-009-01
Given a job and a map estimate of 30 minutes with an allowance of +20% and +10 minutes
Then the allowance is 46 minutes
And driver-logged stops are excluded from driving time
And driving beyond the allowance is recorded as overtime, not failure
```

**US-LOG-010 — Appraise an arriving car and mark damage** (8 pts, MS-R6)

```gherkin
AC-US-LOG-010-01
Given a vehicle arriving at a site
Then it joins that site's appraisal queue with wait time, bay and driver
When the marshal appraises it
Then the outcome is accepted, with issues or rejected, and damages are marked individually
```

**US-LOG-011 — Find a car in the yard by its row and section** (5 pts, MS-R6)

```gherkin
AC-US-LOG-011-01
Given a vehicle in the yard
When searched by registration
Then its row, section, status, arrival photo and origin are shown
And the yard log shows how it got there, including the previous position
And a stock check records physical confirmation distinct from a movement
```

**US-LOG-012 — Send a car to a bodywork provider and approve the price** (5 pts, MS-R6)

```gherkin
AC-US-LOG-012-01
Given a car needing bodywork
When it is sent to a provider and priced
Then the price requires approval before work starts
And the per-vehicle history records sent, priced and approved with actors and times
```

**US-LOG-013 — Plan driver shifts and see hours** (5 pts, MS-R6)

```gherkin
AC-US-LOG-013-01
Given a week of shifts
Then hours are totalled per driver
And the previous week can be copied and the rota printed
```

**US-LOG-014 — Give a driver app access and preview the app as them** (5 pts, MS-R6)

```gherkin
AC-US-LOG-014-01
Given an admin creating a driver login
Then an app-access role is assigned and a first-sign-in code issued
And the admin may preview the app as that role without changing their own permissions

AC-US-LOG-014-02
Given media older than the configured age
Then that media is deleted on schedule while job, time and report data is retained
```

### 4.17 EP-BOOK

**US-BOOK-001 — Take a £99 booking and hold the car for two days** (8 pts, MS-R3)

```gherkin
AC-US-BOOK-001-01
Given an In Stock vehicle
When a sales rep creates a booking with the configured payment
Then the payment is recorded and the vehicle is reserved for the configured hold period in one transaction

AC-US-BOOK-001-02
Given a booking whose payment fails
Then no reservation exists and the vehicle remains In Stock

AC-US-BOOK-001-03
Given two reps booking the same vehicle simultaneously
Then exactly one succeeds and the other receives 409 naming the existing booking

AC-US-BOOK-001-04
Given a booking that expires without attendance
Then the reservation is released and the vehicle returns to its prior sellable status
```

**US-BOOK-002 — Record who is coming, when, and from which advert** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-002-01
Given a booking
Then category, date, time, advert source, status, creator and assignee are recorded

AC-US-BOOK-002-02
Given the category and advert-source pickers
Then both are grouped reference data that an administrator can edit without a release
```

**US-BOOK-003 — Confirm a booking and mark the customer arrived** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-003-01
Given a pending booking
When it is confirmed
Then Booking Confirmed is set with the confirming actor and timestamp
And Customer On Site remains false until the customer actually arrives

AC-US-BOOK-003-02
Given a booking
Then each SMS template records whether and when it was sent

AC-US-BOOK-003-03
Given a completed booking
Then Sale Conversion is recorded so the enquiry-to-sale funnel can be counted
```

**US-BOOK-004 — Work the diary as one filtered list** (8 pts, MS-R3)

```gherkin
AC-US-BOOK-004-01
Given bookings across several dates and categories
Then the diary shows one list grouped by category with a count per group

AC-US-BOOK-004-02
Given the fifteen headings
Then each applies a filter to the same list rather than loading a separate screen
And the heading set is configurable

AC-US-BOOK-004-03
Given an appointment whose location is off-site
Then that location is rendered distinctly from an on-site appointment

AC-US-BOOK-004-04
Given a user filtering to their own appointments
Then only bookings assigned to them are shown
```

**US-BOOK-005 — Take a part exchange and offer a provisional value** (13 pts, MS-R3)

```gherkin
AC-US-BOOK-005-01
Given a customer's PX registration
When the VRM lookup runs
Then the PX vehicle's make, model, VIN, engine, colour and MOT history populate for review

AC-US-BOOK-005-02
Given the PX condition form completed
Then a provisional STC value is recorded alongside the AutoTrader and WBAC reference figures

AC-US-BOOK-005-03
Given a PX with a mileage anomaly or odometer change flagged
Then that flag is surfaced prominently before a value is agreed
And HPI result and test-driven status are recorded

AC-US-BOOK-005-04
Given a PX already valued provisionally
When the physical inspection produces a final value
Then both values are retained and the difference is visible
```

**US-BOOK-006 — Accept a part exchange into stock or against a sale** (8 pts, MS-R3)

```gherkin
AC-US-BOOK-006-01
Given an accepted PX
Then it becomes a vehicle record with a cost row at the agreed value

AC-US-BOOK-006-02
Given an accepted PX against a live sale
Then the agreed value appears as a single deduction line on the deal

AC-US-BOOK-006-03
Given a PX attached to a booking but not yet accepted
Then no vehicle record and no cost row exist

AC-US-BOOK-006-04
Given an SOR part exchange
Then it is recorded with a contract and a payout obligation rather than as owned stock
```

## 5. Permission-denial stories (security regression suite)

These are deliberately written as stories so that they cannot be deprioritised as "non-functional". Each has its own acceptance criterion so the check is mechanical rather than a reference to another story's criterion.

**US-DENY-001 — No cost or margin exposure for a Sales Executive** (5 pts, MS-1)

```gherkin
AC-US-DENY-001-01
Given an actor holding only SALES_EXECUTIVE
When they call GET /vehicles, GET /vehicles/{id}, GET /dashboard/kpis, GET /reports/valuation and GET /sales/{id}
Then no response contains purchasePrice, additionalCosts, landedCost, minSellingPrice, expectedMargin, margin or marginPct
And each key is absent rather than null
And the CSV export of any report contains no cost or margin column
```

**US-DENY-002 — No self-elevation of privileges** (3 pts, MS-1)

```gherkin
AC-US-DENY-002-01
Given an authenticated actor
When they attempt to change their own roles, or grant a role whose permissions exceed their own
Then the response is 403 PRIVILEGE_ESCALATION or 403 SELF_ROLE_CHANGE_FORBIDDEN
And no change is persisted
And ACCESS_DENIED is audited
```

**US-DENY-003 — Separation of duties between stock and sales** (3 pts, MS-2)

```gherkin
AC-US-DENY-003-01
Given an actor holding only STOCK_CONTROLLER
When they call POST /sales, POST /reservations or PATCH /vehicles/{id}/pricing
Then each returns 403 FORBIDDEN
And the UI exposes no sell, reserve or price-edit affordance
```

**US-DENY-004 — A disabled account cannot act** (2 pts, MS-1)

```gherkin
AC-US-DENY-004-01
Given a session established before the account was disabled, suspended or given a different role
When any authenticated request is made with the old cookie
Then the response is 401 SESSION_REVOKED within 30 seconds
And the session row no longer exists
```

**US-DENY-005 — No unauthenticated data access** (2 pts, MS-1)

```gherkin
AC-US-DENY-005-01
Given no session cookie
When any endpoint other than the documented public set is called
Then the response is 401 UNAUTHENTICATED
And a deep link to any application route redirects to /login with a return path
```

**US-DENY-006 — No document access without permission or direct path** (5 pts, MS-2)

```gherkin
AC-US-DENY-006-01
Given a stored RESTRICTED document and an actor without inventory.manage_documents or audit.view
When they request GET /files/{publicId}
Then the response is 403 and ACCESS_DENIED is audited

AC-US-DENY-006-02
Given the storage key of any stored file
When it is requested directly from the reverse proxy path
Then the response is 404
```

**US-DENY-007 — No spreadsheet formula execution from an export** (2 pts, MS-6)

```gherkin
AC-US-DENY-007-01
Given any exported cell whose value begins with =, +, -, @, tab or carriage return
Then the exported value is prefixed with a single quote
And XLSX cells are written as text, never as formulas
```

**US-DENY-008 — The last administrator cannot be locked out** (2 pts, MS-1)

```gherkin
AC-US-DENY-008-01
Given exactly one active SYSTEM_ADMIN
When any actor attempts to remove that role, disable the account or delete it
Then the response is 409 LAST_ADMIN_PROTECTED
And the account remains able to authenticate
```

### 4.18 EP-CRM

**US-CRM-001 — Receive a lead from a marketplace API** (8 pts, MS-R4)

```gherkin
AC-US-CRM-001-01
Given a configured AutoTrader channel returning a new enquiry
When the poller runs
Then one lead is created with the source, external reference, vehicle and customer detail populated

AC-US-CRM-001-02
Given the same provider enquiry delivered twice
When both are processed
Then exactly one lead exists, keyed by the provider reference

AC-US-CRM-001-03
Given a provider enquiry whose vehicle is not in stock
Then the lead is stored as unmatched with the raw payload retained
```

**US-CRM-002 — Hold an unmatched lead until its vehicle exists** (3 pts, MS-R4)

```gherkin
AC-US-CRM-002-01
Given an unmatched lead carrying VRM DE71TYF
When a vehicle with that VRM enters stock
Then the lead is matched to it automatically and appears on the vehicle's Leads tab
```

**US-CRM-003 — Route a lead by source weight** (8 pts, MS-R4)

```gherkin
AC-US-CRM-003-01
Given AutoTrader weighted 5 and eBay weighted 1, each with a round-robin queue of three representatives
When one lead from each source arrives simultaneously
Then the AutoTrader lead is assigned from the weight-5 queue and the eBay lead from the weight-1 queue
And neither is queued behind the other source

AC-US-CRM-003-02
Given two representatives on the same queue
When two leads of that source arrive
Then each representative receives exactly one
```

**US-CRM-004 — Assign and reassign any lead of the dealership** (5 pts, MS-R4)

```gherkin
AC-US-CRM-004-01
Given a lead owned by salesperson A
When salesperson B requests it
Then it is refused as not found
And every Sales Manager and Sales Controller of the dealership can open and reassign it

AC-US-CRM-004-02
Given the sales manager reassigns a lead
Then the reassignment is recorded with the actor, the previous owner and a reason
```

**US-CRM-005 — Create a customer profile automatically from a lead** (8 pts, MS-R4)

```gherkin
AC-US-CRM-005-01
Given a lead with a phone and email matching an existing customer
Then the lead links to that profile and no duplicate customer is created

AC-US-CRM-005-02
Given a lead whose name matches an existing customer but whose phone and email differ
Then a new customer profile is created

AC-US-CRM-005-03
Given a lead with insufficient detail to match
Then a profile is created and marked unverified rather than left absent
```

**US-CRM-006 — See every car a customer is interested in** (5 pts, MS-R4)

```gherkin
AC-US-CRM-006-01
Given a customer with enquiries against three vehicles
Then all three appear on the profile and each vehicle's Leads tab shows that customer

AC-US-CRM-006-02
Given one vehicle with viewing bookings from two customers
Then both bookings are accepted and the vehicle remains available for sale
```

**US-CRM-007 — Store and read the conversation across channels** (8 pts, MS-R4)

```gherkin
AC-US-CRM-007-01
Given an inbound SMS and an outbound WhatsApp message on the same lead
Then both appear in one timeline in order, with channel, direction, actor and timestamp

AC-US-CRM-007-02
Given an actor without crm.conversation.view
Then messages are absent from the response, not null
```

**US-CRM-008 — See an AI summary and conversion likelihood** (5 pts, MS-R4)

```gherkin
AC-US-CRM-008-01
Given a lead with a stored conversation
When the AI insight is generated
Then a summary and a conversion likelihood are returned marked as advisory, with model and version

AC-US-CRM-008-02
Given an AI insight suggesting low conversion
Then the lead's status, owner and vehicle price are unchanged
```

**US-CRM-009 — Raise an invoice from a lead without re-typing** (5 pts, MS-R3)

```gherkin
AC-US-CRM-009-01
Given a lead whose customer profile is complete
When an invoice is raised from that lead
Then the customer details are pre-populated and the originating lead is recorded on the invoice

AC-US-CRM-009-02
Given a booking carrying a part exchange
When the invoice is raised
Then the PX figures are populated from the booking without re-entry
```

**US-CRM-010 — Use the vehicle-record tabs** (8 pts, MS-R4)

```gherkin
AC-US-CRM-010-01
Given a vehicle in stock
Then the Info, Invoice, DB, Veh Data, Spec/MPI, Leads, Notes, T/K Log, Docs Log, Marketing and Admin tabs are reachable according to the actor's capabilities

AC-US-CRM-010-02
Given the Docs Log for a vehicle past handover
Then documents are readable and cannot be altered or removed

AC-US-CRM-010-03
Given the T/K Log
Then each movement and each key in/out entry shows actor and timestamp
```

**US-CRM-011 — Adjust the price from Marketing** (5 pts, MS-R4)

```gherkin
AC-US-CRM-011-01
Given a vehicle at £10,590
When marketing sets £10,652
Then a history entry records the old value, the new value, +£62, the actor and the timestamp
And the running total is derived from the entries, not entered

AC-US-CRM-011-02
Given a reduction beyond the configured approval threshold
Then the change is held pending approval and the price is unchanged until approved
```

**US-CRM-012 — Action a funded-car settlement from Due-In** (5 pts, MS-R3)

```gherkin
AC-US-CRM-012-01
Given a funded vehicle sold on day 40 of 120
Then it appears in the Due-In worklist as a settlement action above every other row

AC-US-CRM-012-02
Given an unsold funded vehicle at the configured warning threshold
Then it appears in the same worklist as a warning, and as overdue once past 120 days

AC-US-CRM-012-03
Given a settlement item is actioned
Then the payment to the funder, the date and the actor are recorded, and no new vehicle or purchase is created
```

**US-CRM-013 — See that a lead channel has stopped working** (2 pts, MS-R4)

```gherkin
AC-US-CRM-013-01
Given a channel whose last successful fetch is older than the configured interval
Then it is flagged as stale with its error count, on the channel list
```

**US-BOOK-007 — Choose a viewing or a reservation booking** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-007-01
Given a sales rep creating a viewing appointment
Then no payment is taken and the vehicle is not reserved

AC-US-BOOK-007-02
Given a vehicle with two viewing appointments
When a third is created
Then it is accepted and the vehicle remains In Stock

AC-US-BOOK-007-03
Given a vehicle with an active PRIMARY reservation booking
When a reservation booking is attempted without acknowledging the existing hold
Then the response is 409 naming the existing booking
And when the same request is repeated with acknowledgement that this is a secondary hold
Then a SECONDARY reservation is created and the vehicle stays reserved for the primary holder
```

### 4.19 EP-JOB

**US-JOB-001 — Have a job created when a viewing is booked** (8 pts, MS-R5)

```gherkin
AC-US-JOB-001-01
Given a vehicle at Beckton and a viewing booked for 12 Dec 11:00 at Rainham
When the booking is created
Then a job is created from Beckton to Rainham due 11 Dec by the configured cutoff
And its reason reads "Viewing booked 12 Dec 11:00 — car must be at Rainham by 11 Dec"

AC-US-JOB-001-02
Given a vehicle already at Rainham
When a viewing is booked
Then no job is created

AC-US-JOB-001-03
Given a job created for a viewing
When the viewing is moved to 15 Dec
Then the job due date moves with it and no second job is created
```

**US-JOB-002 — Have a job created when parts arrive** (5 pts, MS-R5)

```gherkin
AC-US-JOB-002-01
Given a vehicle in preparation with tasks awaiting parts
When the workshop logs the final part as arrived
Then the parts gate opens and a move job to the workshop is created

AC-US-JOB-002-02
Given a vehicle already at the workshop site
When the parts gate opens
Then no job is created and the reason for no job is recorded

AC-US-JOB-002-03
Given a booked MOT appointment
Then a move job to the MOT site is created due before the slot
```

**US-JOB-003 — Not receive duplicate jobs for one car** (5 pts, MS-R5)

```gherkin
AC-US-JOB-003-01
Given an open job from Beckton to Rainham for DE71TYF
When a second trigger also requires that movement with a later due date
Then the existing job is updated and no second job exists

AC-US-JOB-003-02
Given a trigger whose due date is earlier than the existing job's
Then the existing job takes the earlier due date

AC-US-JOB-003-03
Given two triggers processed concurrently
Then exactly one open job exists per vehicle per destination per trigger kind
```

**US-JOB-004 — See a job at risk or overdue** (5 pts, MS-R5)

```gherkin
AC-US-JOB-004-01
Given a job not started before its warning point
Then it is marked at risk and appears in the controller's list

AC-US-JOB-004-02
Given an overdue viewing job
Then the salesperson who owns the booking is notified

AC-US-JOB-004-03
Given a completed job
Then it is neither at risk nor overdue
```

**US-JOB-005 — Cancel a job with a reason** (3 pts, MS-R5)

```gherkin
AC-US-JOB-005-01
Given an open job whose booking is cancelled
Then the job is cancelled with a reason and remains in history

AC-US-JOB-005-02
Given a job a driver has already started
When its booking is cancelled
Then the job becomes abandoned and requires a controller decision
```

**US-JOB-006 — Trust that the reason on the job is the real reason** (2 pts, MS-R5)

```gherkin
AC-US-JOB-006-01
Given any job
Then its reason is derived from the trigger and cannot be typed by an administrator
```

### 4.20 EP-MOB

**US-MOB-001 — Run my day's jobs in the driver app** (13 pts, MS-R5)

```gherkin
AC-US-MOB-001-01
Given a signed-in driver with four jobs today
Then the app lists them in time order with the next job first

AC-US-MOB-001-02
Given no network
Then the app opens the cached job list and shows it is offline

AC-US-MOB-001-03
Given a queued arrival event
When connectivity returns
Then the event is sent once, and a retry does not duplicate it
```

**US-MOB-002 — Know whether my tap was sent or queued** (5 pts, MS-R5)

```gherkin
AC-US-MOB-002-01
Given an event recorded with no signal
Then the UI shows it as queued, never as sent

AC-US-MOB-002-02
Given a queued event older than the configured age
Then it raises a conflict for a human instead of overwriting newer state
```

**US-MOB-003 — Correct a vehicle's location** (5 pts, MS-R5)

```gherkin
AC-US-MOB-003-01
Given a driver correcting a vehicle's location to Canning Town
Then the correction records driver, reason, previous and new location

AC-US-MOB-003-02
Given a manual correction
Then it is recorded as a manual correction, not as a boundary event

AC-US-MOB-003-03
Given location capture while no job is active
Then no location is captured
```

**US-MOB-004 — See my tasks and parts readiness** (13 pts, MS-R5)

```gherkin
AC-US-MOB-004-01
Given a task whose parts are all arrived
Then it shows READY TO START

AC-US-MOB-004-02
Given a task with two of three parts arrived
Then it shows WAITING FOR PARTS with the count, and cannot be started

AC-US-MOB-004-03
Given a technician recording a fault found
Then a note is created for the service manager and no task is created
```

**US-MOB-005 — Complete MPI and health check on the tablet** (8 pts, MS-R5)

```gherkin
AC-US-MOB-005-01
Given the MPI checklist on a tablet
Then tri-state, measurement, boolean and free-text items are all usable

AC-US-MOB-005-02
Given the tyre map
Then four corners with three measurements each are recorded and the colour is derived, not stored

AC-US-MOB-005-03
Given an actor without the MPI capability
Then completion is refused by the API as well as hidden in the app
```

**US-MOB-006 — Be notified without relying on a notification** (3 pts, MS-R5)

```gherkin
AC-US-MOB-006-01
Given a push notification that fails to deliver
Then the job or task still appears in the list and no workflow is blocked

AC-US-MOB-006-02
Given a notification type the user has muted
Then no push is sent for it and the list is unchanged
```

### 4.21 EP-MET

**US-MET-001 — See the operations metrics** (8 pts, MS-R5)

```gherkin
AC-US-MET-001-01
Given the admin board for this month
Then washes completed, cars in preparation, MPI overdue, parts-blocked and jobs at risk are shown with their period

AC-US-MET-001-02
Given the same period requested twice
Then the figures are identical, because the definition is server-side
```

**US-MET-002 — See money and sales figures I trust** (8 pts, MS-R5)

```gherkin
AC-US-MET-002-01
Given a margin-scheme vehicle sold
Then gross profit comes from the VAT model and differs from sale minus landed cost

AC-US-MET-002-02
Given the cash tile
Then it is labelled as cash recorded in the system with the opening balance shown

AC-US-MET-002-03
Given an actor without finance capability
Then money tiles are absent from the response, not null
```

**US-MET-003 — Open the rows behind a number** (5 pts, MS-R5)

```gherkin
AC-US-MET-003-01
Given a tile showing 37 washes
When drilled through
Then exactly 37 rows are listed under the same filters

AC-US-MET-003-02
Given a drilled-through list
Then exporting produces the same rows honouring field gating
```

**US-MET-004 — See a figure that is current and honestly blank** (5 pts, MS-R5)

```gherkin
AC-US-MET-004-01
Given today's figures
Then they are computed live, and historical figures are read from the nightly summary with its refresh time

AC-US-MET-004-02
Given a metric with no data in the period
Then it shows "no data" distinctly from zero

AC-US-MET-004-03
Given one slow metric
Then the rest of the board still loads
```

### 4.22 EP-PAY

**US-PAY-001 — See the balance built from every deduction** (8 pts, MS-R3)

```gherkin
AC-US-PAY-001-01
Given a vehicle priced at £10,652 with an accepted PX of £3,500, a £200 discount and a £99 reservation deposit
Then the balance shows each deduction as its own line and the resulting total

AC-US-PAY-001-02
Given an accepted PX record
Then the deduction uses its agreed value and cannot be typed over

AC-US-PAY-001-03
Given a discount below the minimum price
Then the balance shows the proposed figure and the invoice stays blocked until approval

AC-US-PAY-001-04
Given no reservation deposit was taken
Then no £99 line appears
```

**US-PAY-002 — Take cash and bank transfer on one deal** (8 pts, MS-R3)

```gherkin
AC-US-PAY-002-01
Given a deal with a balance of £4,000
When £1,000 cash and £3,000 bank transfer are recorded
Then both are separate transactions and the balance reaches zero

AC-US-PAY-002-02
Given a bank-transfer payment with no statement reference
Then it cannot be marked settled

AC-US-PAY-002-03
Given payments totalling more than the balance
Then the overpayment is recorded and surfaced, not refused
```

**US-PAY-003 — Be refused an invoice until the balance is zero** (8 pts, MS-R3)

```gherkin
AC-US-PAY-003-01
Given a balance of £3,400 outstanding
When the invoice is requested
Then the response is 422 BALANCE_OUTSTANDING naming £3,400 and no invoice is created

AC-US-PAY-003-02
Given a balance of exactly zero
Then the invoice is created and records the transactions that settled it

AC-US-PAY-003-03
Given an overpayment
Then the invoice is permitted and the excess is noted
```

**US-PAY-004 — Trust that a deduction cannot be counted twice** (5 pts, MS-R3)

```gherkin
AC-US-PAY-004-01
Given an accepted PX already deducted
When a second PX is added to the same deal
Then it is refused

AC-US-PAY-004-02
Given the same reservation deposit present on both the booking and the deal
Then it is deducted once

AC-US-PAY-004-03
Given an issued invoice
Then it cannot be edited; a correction is a credit note or a new invoice
```

**US-PAY-005 — Find a sold car that was never invoiced** (3 pts, MS-R3)

```gherkin
AC-US-PAY-005-01
Given a vehicle sold with a balance outstanding
Then it appears on the un-invoiced worklist with the amount outstanding
```

**US-JOB-007 — Have the car brought to Rainham for every viewing** (5 pts, MS-R5)

```gherkin
AC-US-JOB-007-01
Given a viewing recorded for a vehicle at Canning Town
Then a move job to Rainham is created immediately

AC-US-JOB-007-02
Given a vehicle already at Rainham
Then no job is created

AC-US-JOB-007-03
Given the viewing site is changed in configuration
Then the rule follows the configured site, not a hard-coded name
```

**US-NEWIN-010 — Have parts ordered only by a manager or supervisor** (5 pts, MS-R5)

```gherkin
AC-US-NEWIN-010-01
Given a technician without the parts-order capability
When parts are ordered
Then the request is refused

AC-US-NEWIN-010-02
Given a manager placing a parts order
Then the initiator and timestamp are recorded on the order

AC-US-NEWIN-010-03
Given an order with no identified initiator
Then it is refused
```

### 4.23 EP-BOOK (extension — diary and PX list, 2026-12-06)

**US-BOOK-008 — Use the category picker in its business groups** (3 pts, MS-R3)

```gherkin
AC-US-BOOK-008-01
Given the category picker
Then it shows five groups — enquiry, appointment, recall, workshop, outcome — with separators

AC-US-BOOK-008-02
Given the configured order
Then categories appear in business order, not alphabetically
```

**US-BOOK-009 — Work the diary with closed entries still visible** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-009-01
Given a diary entry whose work is done
When it is marked closed
Then it remains in the list, greyed, and is not removed

AC-US-BOOK-009-02
Given a diary row for a sold vehicle
Then the row shows a `Sold` pill without opening the record
```

**US-BOOK-010 — Record a customer arriving, once** (3 pts, MS-R3)

```gherkin
AC-US-BOOK-010-01
Given a confirmed booking
When the customer arrives
Then the entry's location becomes the site and the row shows it prominently

AC-US-BOOK-010-02
Given the arrival is recorded
Then there is no second, separate on-site flag to keep in step
```

**US-BOOK-011 — Put a workshop entry in the diary without a customer** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-011-01
Given a Warranty or MOT category
When the entry is saved without a customer name
Then it is accepted and appears in the diary

AC-US-BOOK-011-02
Given a date with no time
Then the entry is valid and sorts to the start of that day
```

**US-BOOK-012 — Filter the diary to one person** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-012-01
Given the diary filtered to Danaal
Then only Danaal's entries are listed, whatever the category preset

AC-US-BOOK-012-02
Given a preset such as +14 Days with several categories present
Then the list is narrowed by the preset AND still grouped by category inside it
```

**US-BOOK-013 — See every part exchange ever taken** (8 pts, MS-R3)

```gherkin
AC-US-BOOK-013-01
Given PX queries in two months
Then the list groups by month with a count, newest month first

AC-US-BOOK-013-02
Given a booking with a PX that is later cancelled
Then the PX query remains in the list

AC-US-BOOK-013-03
Given a PX vehicle that has since entered stock
Then the list shows `In Stock`, derived from the vehicle record rather than stored again
```

**US-BOOK-014 — See that something needs attention without relying on colour** (3 pts, MS-R3)

```gherkin
AC-US-BOOK-014-01
Given a diary row flagged as needing attention
Then it carries an icon and text as well as colour
```

### 4.24 EP-BOOK / EP-CRM (extension — PX evaluation and the reservation queue, 2026-12-06)

**US-BOOK-015 — Evaluate a part exchange from a VRM** (13 pts, MS-R3)

```gherkin
AC-US-BOOK-015-01
Given a VRM not already known, on the booking's PX box
When the rep presses +
Then the vehicle is fetched by API and the evaluation page opens

AC-US-BOOK-015-02
Given the evaluation page
Then it shows make, model, variant, VIN, engine number, colour, engine cc and date registered without a second lookup

AC-US-BOOK-015-03
Given the evaluation questions
Then condition grade, warning lights, service history, logbook, spare key, finance status, mileage, STC, AutoTrader, WBAC, notes, HPI and test-driven are all captured

AC-US-BOOK-015-04
Given MOT history exists
Then every record is listed newest first with mileage, dates, result and advisory text, and the record count and anomaly flags appear at the top

AC-US-BOOK-015-05
Given the vehicle's specification is available
Then Euro status, keepers, previous VRM, tax band, CO2, NOx, driven axle and the rest are shown
```

**US-BOOK-016 — See who changed a PX and when** (3 pts, MS-R3)

```gherkin
AC-US-BOOK-016-01
Given a change to a PX field
Then the log records the field, the old value, the new value, the actor and the timestamp

AC-US-BOOK-016-02
Given the Modification Log is open
Then entries are newest first and cannot be edited or deleted
```

**US-BOOK-017 — Attach several PXs to one booking, or none** (5 pts, MS-R3)

```gherkin
AC-US-BOOK-017-01
Given one booking
Then more than one PX can be attached and both are listed under "PX's related to this vehicle"

AC-US-BOOK-017-02
Given a PX taken with no booking
Then it is saved, appears in the PX Query List, and is not orphaned
```

**US-BOOK-018 — Read notes that say who wrote them** (3 pts, MS-R3)

```gherkin
AC-US-BOOK-018-01
Given a note added to a booking
Then it shows the author and the timestamp, in chronological order

AC-US-BOOK-018-02
Given Booking Confirmed is ticked
Then the flag, the actor and the timestamp are all stored
```

**US-CRM-014 — Work a first-come-first-served reservation queue** (13 pts, MS-R3)

```gherkin
AC-US-CRM-014-01
Given three customers reserve the same car in order
Then they hold queue positions 1, 2 and 3, and only position 1 holds the vehicle

AC-US-CRM-014-02
Given the position-1 customer declines
Then position 2 becomes position 1 and holds the vehicle, and position 3 becomes 2

AC-US-CRM-014-03
Given the queue after a release
Then positions are contiguous from 1 with no gaps

AC-US-CRM-014-04
Given the sales manager opens a released vehicle
Then the full queue is listed with order and contact details

AC-US-CRM-014-05
Given a booking whose details are later edited
Then its queue position is still determined by the original successful booking timestamp
```

**US-CRM-015 — Have the next customer promoted and refunded automatically** (8 pts, MS-R3)

```gherkin
AC-US-CRM-015-01
Given a released reservation that paid £99
Then a refund is initiated through Stripe and its state is tracked

AC-US-CRM-015-02
Given a released reservation
Then every remaining customer is notified that a salesperson will contact them soon

AC-US-CRM-015-03
Given the promotion and the refund
Then they are separate concerns: a failed refund does not undo the promotion, and the vehicle stays with the new holder
```

**US-CRM-016 — Move an appointment without jumping the queue** (5 pts, MS-R3)

```gherkin
AC-US-CRM-016-01
Given the third customer asks to view earlier
When the rep moves their appointment date forward
Then their queue position is unchanged

AC-US-CRM-016-02
Given a date change
Then actor, previous date, new date and reason are recorded
```

**US-CRM-017 — Mark a lead cold, warm or hot** (3 pts, MS-R3)

```gherkin
AC-US-CRM-017-01
Given a lead
When a rep sets the temperature
Then it is one of COLD, WARM or HOT and the actor and timestamp are recorded

AC-US-CRM-017-02
Given the AI conversion score
Then it does not set or change the temperature

AC-US-CRM-017-03
Given a change from HOT to COLD
Then a reason is required
```

### 4.25 EP-CRM (queue decisions confirmed by the business, 2026-12-06)

**US-CRM-018 — Be offered a fresh window when promoted** (5 pts, MS-R3)

```gherkin
AC-US-CRM-018-01
Given a customer promoted to position 1
Then a fresh 2-day decision window starts from the moment the offer notification is sent

AC-US-CRM-018-02
Given the promoted customer
Then their original queue timestamp is unchanged in the record

AC-US-CRM-018-03
Given an offer with no response by the deadline
Then it expires and the next eligible customer is promoted
```

**US-CRM-019 — Extend an offer deadline** (3 pts, MS-R3)

```gherkin
AC-US-CRM-019-01
Given a manager extending a deadline
Then the new deadline and the reason are recorded with actor and timestamp
```

**US-CRM-020 — Get my £99 back in full, once** (8 pts, MS-R3)

```gherkin
AC-US-CRM-020-01
Given a customer who declines after viewing and is eligible
Then the full £99 is refunded with no administrative deduction

AC-US-CRM-020-02
Given a refund submitted twice
Then only one provider transaction exists, because the request is idempotent

AC-US-CRM-020-03
Given a refund that has been submitted but not confirmed
Then the payment is not marked refunded

AC-US-CRM-020-04
Given a refunded booking
Then the booking remains in history and is not deleted
```

**US-CRM-021 — Rejoin the queue at the back** (3 pts, MS-R3)

```gherkin
AC-US-CRM-021-01
Given a customer who declined and was refunded
When they book again
Then a new booking and a new £99 payment are required and their position is at the back

AC-US-CRM-021-02
Given the rejoin
Then their previous priority is not restored
```

**US-CRM-022 — Never have a bank payment refunded through Stripe** (5 pts, MS-R3)

```gherkin
AC-US-CRM-022-01
Given a £99 paid by bank transfer
When a refund is attempted through Stripe
Then it is refused

AC-US-CRM-022-02
Given a non-Stripe refund
Then it is recorded with staff authorisation and the external method used
```

**US-CRM-023 — Be told by SMS or email, as appropriate** (5 pts, MS-R3)

```gherkin
AC-US-CRM-023-01
Given an urgent viewing change or time-sensitive offer
Then it is sent by SMS

AC-US-CRM-023-02
Given a booking confirmation, payment confirmation or refund confirmation
Then it is sent by email

AC-US-CRM-023-03
Given any notification
Then the customer's contact preference and permissions are respected, and the attempt records delivery status or failure

AC-US-CRM-023-04
Given a customer notification
Then the responsible salesperson is also alerted internally
```

**US-CRM-024 — Have the car return to stock when everyone declines** (5 pts, MS-R3)

```gherkin
AC-US-CRM-024-01
Given every eligible customer has declined or their offer expired
Then the vehicle returns to In Stock

AC-US-CRM-024-02
Given a customer who proceeds
Then they are moved into the sales negotiation and deal process
```

**US-CRM-025 — Reorder the queue as a manager** (8 pts, MS-R3)

```gherkin
AC-US-CRM-025-01
Given a sales manager with reservation.queue.reorder
When the queue is reordered
Then actor, previous order, new order, timestamp and reason are recorded

AC-US-CRM-025-02
Given a salesperson without that capability
Then reordering is refused

AC-US-CRM-025-03
Given a reorder
Then a queue history entry is visible and the displaced customer's new position is shown

AC-US-CRM-025-04
Given a salesperson moving an appointment date
Then queue positions are unchanged
```

**US-CRM-026 — Review every outstanding booking before refunding on sale** (5 pts, MS-R3)

```gherkin
AC-US-CRM-026-01
Given a vehicle sold with other bookings outstanding
Then each booking and payment is reviewed individually

AC-US-CRM-026-02
Given the review
Then no automatic refund is issued without checking that booking's terms and payment status

AC-US-CRM-026-03
Given any booking, payment, refund, notification or status change
Then the history is preserved for audit
```

**US-CRM-027 — See hot leads highlighted without affecting order** (3 pts, MS-R3)

```gherkin
AC-US-CRM-027-01
Given a hot lead
Then a sales manager sees it highlighted

AC-US-CRM-027-02
Given the highlight
Then no queue position changes as a result
```

### 4.26 EP-PAY / EP-DOC / EP-SET / EP-ACT / EP-PIPE (client decisions 2026-12-06)

**US-PAY-006 — Take a £99 reservation then a separate £401** (8 pts, MS-R3)

```gherkin
AC-US-PAY-006-01
Given a customer paying the £99 reservation
Then the vehicle becomes `RESERVED` and one transaction records £99

AC-US-PAY-006-02
Given the customer later confirms and pays £401
Then a second, separate transaction records £401 and the displayed total is £500

AC-US-PAY-006-03
Given the two payments
Then neither is merged, and each has its own method and provider reference

AC-US-PAY-006-04
Given a second £401 on the same reservation
Then it is refused
```

**US-PAY-007 — Have the £401 stay non-refundable while the £99 keeps its terms** (5 pts, MS-R3)

```gherkin
AC-US-PAY-007-01
Given a reservation at the deposit stage that is released
Then the £401 is not refunded

AC-US-PAY-007-02
Given the same release
Then the £99 is refunded only if its own booking terms allow it

AC-US-PAY-007-03
Given a refund of the £401 attempted without an authorised override
Then it is refused
```

**US-PAY-008 — Move to Deposit when the customer confirms** (8 pts, MS-R3)

```gherkin
AC-US-PAY-008-01
Given a settled £401 on a reserved vehicle
Then the order form is generated and emailed and the vehicle moves to `DEPOSIT` per BD-011

AC-US-PAY-008-02
Given the order form is outstanding
Then it appears on the staff worklist as an outstanding mandatory document
```

**US-PAY-009 — Complete the sale from a deposit** (5 pts, MS-R3)

```gherkin
AC-US-PAY-009-01
Given a vehicle at `DEPOSIT` and full payment received
Then the vehicle becomes `SOLD` and the sale links to the reservation and deposit history

AC-US-PAY-009-02
Given a `SOLD` vehicle
Then it is excluded from further reservation and normal sales selection

AC-US-PAY-009-03
Given a cancelled deal
Then the reservation and deposit history is still available
```

**US-DOC-001 — Configure document templates and triggers** (13 pts, MS-R3)

```gherkin
AC-US-DOC-001-01
Given an administrator editing a template
Then name, category, content, active flag, transaction types, conditions, trigger, must-send, signature, return, informational and mandatory can all be set

AC-US-DOC-001-02
Given a template change
Then a new version is created with actor and effective date
```

**US-DOC-002 — Trust that an issued document never changes** (5 pts, MS-R3)

```gherkin
AC-US-DOC-002-01
Given a document issued last month
When the template is edited today
Then the issued document still shows the version it used

AC-US-DOC-002-02
Given a generated document
Then generation, send, delivery, acknowledgement and return times are recorded
```

**US-DOC-003 — Only record a signature with evidence** (5 pts, MS-R3)

```gherkin
AC-US-DOC-003-01
Given a signature-required document with no upload or provider acknowledgement
Then it cannot be marked signed

AC-US-DOC-003-02
Given a salesperson without documents.acknowledge
Then they cannot clear a signature block
```

**US-DOC-004 — Have every distance sale carry the cancellation document** (8 pts, MS-R3)

```gherkin
AC-US-DOC-004-01
Given a sale recorded as distance
Then the configured distance-selling cancellation document is included automatically

AC-US-DOC-004-02
Given an on-site sale
Then it does not receive the distance document unless another rule applies

AC-US-DOC-004-03
Given any invoice
Then it uses the single common layout; no per-document layout exists
```

**US-DOC-005 — Not be blocked by an informational document** (5 pts, MS-R3)

```gherkin
AC-US-DOC-005-01
Given an informational document
Then it does not block the transaction

AC-US-DOC-005-02
Given a mandatory document not yet generated
Then the transition requiring it is refused

AC-US-DOC-005-03
Given a document whose send failed
Then it stays visible and retryable
```

**US-DOC-006 — Send the IDD to a customer as a secure link** (8 pts, MS-R3)

```gherkin
AC-US-DOC-006-01
Given a lead whose customer has an email address
When the salesperson sends the Initial Document Disclosure by email
Then an IDD is issued from the current template version with its text frozen and hashed
And the email from the salesperson's address contains a link and no attachment

AC-US-DOC-006-02
Given a salesperson who chooses Copy link or Open in WhatsApp
Then the link is shown to them once, the delivery is recorded with its channel, and nothing claims a WhatsApp message was delivered

AC-US-DOC-006-03
Given a link that is expired, revoked or unknown
When anyone opens it
Then the same "no longer valid" page is shown, revealing neither the customer nor the document

AC-US-DOC-006-04
Given an IDD that is re-sent while outstanding
Then the earlier link stops working and the same issued document is reached by the new link
```

**US-DOC-007 — Acknowledge the IDD and authorise a credit check** (8 pts, MS-R3)

```gherkin
AC-US-DOC-007-01
Given a customer on a valid IDD link
When they press I Acknowledge and Authorise without ticking the consent box
Then the acknowledgement is refused

AC-US-DOC-007-02
Given a customer who ticks the consent box and acknowledges
Then an append-only record holds the version, document hash, consent wording, IP address, user agent and UTC time, and an audit event is written in the same transaction

AC-US-DOC-007-03
Given an acknowledged IDD
Then the lead and the customer profile show IDD Acknowledged, the lead timeline has an entry, and no screen describes it as finance approval

AC-US-DOC-007-04
Given an acknowledged IDD
When the customer opens the link again
Then they see the document with its acknowledgement date and reference and can print or save it
```

**US-DOC-008 — Be stopped from starting finance before consent** (5 pts, MS-R3)

```gherkin
AC-US-DOC-008-01
Given a lead whose customer has no acknowledged IDD
When the salesperson moves the finance application out of Not started
Then the API refuses with IDD_NOT_ACKNOWLEDGED and nothing changes

AC-US-DOC-008-02
Given a lead whose customer acknowledged the IDD within its validity
When the salesperson moves the finance application to In progress
Then the change is recorded with actor, time and the acknowledgement it relied on

AC-US-DOC-008-03
Given a finance application moved to Approved or Declined
Then the matching message template is proposed for the salesperson to complete and send, and nothing is sent automatically
```

**US-DOC-009 — Configure a template with fields the salesperson completes** (13 pts, MS-R3)

```gherkin
AC-US-DOC-009-01
Given an administrator editing a template
When they save a body with a placeholder that matches no field
Then the save is refused naming the placeholder

AC-US-DOC-009-02
Given a saved template
Then a new immutable version exists and earlier versions are unchanged and readable

AC-US-DOC-009-03
Given a message template with required staff fields
When the salesperson previews or sends it with a field missing or of the wrong type
Then it is refused naming the field, and the preview shows Required fields completed only when every field is valid

AC-US-DOC-009-04
Given a field value containing markup
Then it is rendered as text in the page and the email, never as markup

AC-US-DOC-009-05
Given a message already sent
When the template is edited
Then the sent message keeps its frozen text, version and hash
```

**US-DOC-010 — Have a customer sign a document online** (8 pts, MS-R3)

```gherkin
AC-US-DOC-010-01
Given a signature-required document opened through a valid link
When the customer signs with the electronic-signature consent ticked
Then the signature evidence is recorded and the document moves to Signed

AC-US-DOC-010-02
Given a signed document
Then the signed copy is stored against the customer and the salesperson sees Signed with its time

AC-US-DOC-010-03
Given a document that does not require a signature
Then the sign endpoint refuses it
```

**US-DOC-011 — Request, receive and verify a customer's documents** (13 pts, MS-R3)

```gherkin
AC-US-DOC-011-01
Given a salesperson who requests a driving licence and proof of address
Then the customer receives a link to an upload page listing exactly those items

AC-US-DOC-011-02
Given a customer uploading a file whose bytes are not JPEG, PNG or PDF, or larger than 20 MB
Then the upload is refused whatever its name or declared type

AC-US-DOC-011-03
Given an uploaded photo
Then it is stored re-encoded without EXIF or GPS data

AC-US-DOC-011-04
Given an authorised reviewer
When they reject an upload with a reason
Then the item returns to Requested and the reason is recorded, and accepting marks it Accepted

AC-US-DOC-011-05
Given any upload, review, acceptance or rejection
Then an audit event records the actor, customer and file, without the file contents
```

**US-DOC-012 — Find every document about a customer in one place** (5 pts, MS-R3)

```gherkin
AC-US-DOC-012-01
Given a customer with documents across several leads
Then the profile lists every issued document, acknowledgement, signature, finance application, request and upload, newest first

AC-US-DOC-012-02
Given a user without the customer-file capability
Then the uploaded documents section shows a 403 state and the file endpoint refuses

AC-US-DOC-012-03
Given an authorised user who opens an uploaded document
Then the view is audited and the file is sent as an attachment with no-store and nosniff headers
```

**US-SET-001 — Have one VAT rate and one margin rate** (5 pts, MS-R2)

```gherkin
AC-US-SET-001-01
Given the settings screen
Then one VAT rate and one dealer margin rate exist for the tenant

AC-US-SET-001-02
Given any module needing a rate
Then it reads the central setting and holds no copy
```

**US-SET-002 — Change a rate without rewriting history** (8 pts, MS-R2)

```gherkin
AC-US-SET-002-01
Given an administrator changing the VAT rate
Then future calculations use the new rate

AC-US-SET-002-02
Given a completed transaction made under the old rate
Then its stored result and stored rate are unchanged

AC-US-SET-002-03
Given a rate change
Then actor, old value, new value, timestamp and reason are audited

AC-US-SET-002-04
Given a user without settings.manage
Then the rate cannot be changed
```

**US-SET-003 — See that an unset required setting fails loudly** (3 pts, MS-R2)

```gherkin
AC-US-SET-003-01
Given a calculation requiring a setting that is unset
Then it fails with a clear error rather than defaulting silently

AC-US-SET-003-02
Given the dealer margin rate with no defined formula
Then it is stored and displayed but used by no calculation
```

**US-ACT-001 — Schedule an activity with a reminder** (8 pts, MS-R3)

```gherkin
AC-US-ACT-001-01
Given a call scheduled for 10:00 with a 10-minute lead
Then an in-app reminder appears at 09:50

AC-US-ACT-001-02
Given no external calendar account
Then reminders still work

AC-US-ACT-001-03
Given an activity
Then it is associated with its lead, its deal, and its responsible user
```

**US-ACT-002 — See overdue activities and keep the history** (5 pts, MS-R3)

```gherkin
AC-US-ACT-002-01
Given an activity past its time and incomplete
Then it shows as overdue

AC-US-ACT-002-02
Given a completed or cancelled activity
Then it remains in history with actor and timestamp
```

**US-PIPE-001 — Move leads between stages on a board** (13 pts, MS-R3)

```gherkin
AC-US-PIPE-001-01
Given a permitted destination stage
When a lead is moved
Then the change is persisted, stage history is written and the move is audited

AC-US-PIPE-001-02
Given a stage the user may not move to
Then the API refuses and the board does not show the move
```

**US-PIPE-002 — Move deals between stages on a board** (13 pts, MS-R3)

```gherkin
AC-US-PIPE-002-01
Given a deal on the deal board
When moved to a permitted stage
Then its stage updates and full stage history is retained

AC-US-PIPE-002-02
Given a restricted deal stage such as Sold
Then only a holder of the selling capability may move it there
```

**US-PIPE-003 — Never have a lead become a deal by dragging** (5 pts, MS-R3)

```gherkin
AC-US-PIPE-003-01
Given a lead dragged on the lead board
Then no deal is created and the lead is not deleted

AC-US-PIPE-003-02
Given a lead moved to a later stage
Then its temperature is unchanged
```

**US-PIPE-004 — Recover cleanly when a move fails** (5 pts, MS-R3)

```gherkin
AC-US-PIPE-004-01
Given a stage change that the server refuses
Then the card returns to its previous stage and a message is shown

AC-US-PIPE-004-02
Given the refused change
Then no audit entry is written and no partial state remains
```

**US-PIPE-005 — Change a stage with a keyboard** (5 pts, MS-R3)

```gherkin
AC-US-PIPE-005-01
Given a user navigating by keyboard
Then every stage transition is reachable without dragging
```

**US-PIPE-006 — Keep temperature separate from stage** (3 pts, MS-R3)

```gherkin
AC-US-PIPE-006-01
Given a card moved between stages
Then its temperature is unchanged
```

### 4.27 EP-CFG (CRM configuration, 2026-12-06)

**US-CFG-001 — Configure stages, fields, reasons, types and labels as a manager**

```gherkin
AC-US-CFG-001-01
Given a pre-set stage
Then it can be renamed, reordered and deactivated but offers no delete
undefined

AC-US-CFG-001-02
Given a new stage is added
Then it appears alongside the pre-set ones without altering them
undefined

AC-US-CFG-001-03
Given a deactivated activity type
Then it disappears from the picker but remains on existing activities and in reports
undefined

AC-US-CFG-001-04
Given a representative without crm.configure
Then configuration changes are refused
undefined
```

**US-CFG-002 — Add a custom field to leads and deals**

```gherkin
AC-US-CFG-002-01
Given a custom field definition
Then name, group, description, type, edit rights, places shown, required and important are all captured
undefined

AC-US-CFG-002-02
Given a required custom field left empty
Then the record cannot be saved
undefined

AC-US-CFG-002-03
Given an important but not required field left empty
Then the record saves and the field is highlighted
undefined

AC-US-CFG-002-04
Given a field holding data
When its type is changed
Then the change is refused and a new field is suggested
```

**US-CFG-003 — Set stage probability and rotting days**

```gherkin
AC-US-CFG-003-01
Given a stage with probability 40
Then weighted pipeline value uses value x 0.40, derived not typed
undefined

AC-US-CFG-003-02
Given a deal past its rotting days in a stage
Then it is flagged stale with text and an icon, not colour alone
undefined

AC-US-CFG-003-03
Given a stage reorder
Then a warning is shown and the order in force at each historical change is preserved
undefined
```

**US-CFG-004 — Not lose deals when a stage is retired**

```gherkin
AC-US-CFG-004-01
Given a stage with open deals
When deactivation is attempted
Then it is refused and the deals are named

AC-US-CFG-004-02
Given a stage with no open deals
Then deactivation succeeds and history still reports it
undefined
```

**US-CFG-005 — Record why a deal was lost**

```gherkin
AC-US-CFG-005-01
Given a deal being marked lost
Then a reason from the configured list is required
undefined

AC-US-CFG-005-02
Given a lost reason and an optional comment
Then both are recorded with actor and timestamp and the reason is reportable
undefined

AC-US-CFG-005-03
Given free-form reasons are disallowed
Then the picker is the only route
undefined
```

**US-CFG-006 — Classify records with coloured labels**

```gherkin
AC-US-CFG-006-01
Given a new label
Then its colour is chosen from the design-system palette, not an arbitrary hex
undefined

AC-US-CFG-006-02
Given a labelled deal
Then the label affects neither stage nor temperature nor ordering
undefined
```

**US-CFG-007 — Save and share a filtered view**

```gherkin
AC-US-CFG-007-01
Given a filter with ALL and ANY groups
Then it returns the matching records and can be named and saved
undefined

AC-US-CFG-007-02
Given a filter saved as shared
Then other team members see it; a private one they do not
undefined

AC-US-CFG-007-03
Given any filter
Then filtering happens server-side with bound parameters over a whitelist
undefined
```

**US-CFG-008 — See one history for a record**

```gherkin
AC-US-CFG-008-01
Given a record
Then its history is one timeline filterable by type
undefined

AC-US-CFG-008-02
Given a change to several fields at once
Then it shows as one expandable entry with a count
undefined

AC-US-CFG-008-03
Given the history panel
Then its entries come from the existing change log and activities, not a second store
undefined
```

**US-CFG-009 — Log an email against a deal**

```gherkin
AC-US-CFG-009-01
Given an email composed in-app
Then it is stored against the lead or deal as a conversation entry
undefined

AC-US-CFG-009-02
Given a mailbox connection or telephony attempt
Then it is out of scope and not offered as a feature
undefined
```

### 4.28 EP-INT / EP-LEAD / EP-ASGN / EP-STAGE / EP-CONV / EP-NAV (2026-12-07)

**US-INT-001 — Have every source converge on one ingestion service**

```gherkin
AC-US-INT-001-01
Given API, email and web sources
Then all three submit to one ingestion service

AC-US-INT-001-02
Given a provider that sends XML or CSV
Then the adapter handles the format and the core never parses it

AC-US-INT-001-03
Given the CRM module
Then it imports no provider SDK
```

**US-INT-002 — Not lose an enquiry when a provider fails**

```gherkin
AC-US-INT-002-01
Given one adapter in error
Then the others continue to import

AC-US-INT-002-02
Given a failed ingestion
Then the payload is stored, the item is retryable and retry does not re-ask the provider

AC-US-INT-002-03
Given every received item
Then it occupies exactly one of RECEIVED, IMPORTED, DUPLICATE, NEEDS_REVIEW, FAILED or IGNORED
```

**US-INT-003 — Only build a connector once I know the provider's API**

```gherkin
AC-US-INT-003-01
Given a provider whose API and authentication are unconfirmed
Then its connector cannot be enabled
```

**US-INT-004 — See connector health on one dashboard**

```gherkin
AC-US-INT-004-01
Given a connector attempted but not successful
Then last attempted and last successful are shown separately

AC-US-INT-004-02
Given a connector's counters
Then duplicates and failures are counted separately

AC-US-INT-004-03
Given a connector type is selected
Then only that provider's fields are shown, and Test connection performs a real call
```

**US-INT-005 — Know the credentials are safe**

```gherkin
AC-US-INT-005-01
Given a stored credential
Then no response returns it and the UI shows only its presence

AC-US-INT-005-02
Given a credential rotation or configuration change
Then it is audited with no secret in the payload
```

**US-INT-006 — Turn sales emails into leads without losing any**

```gherkin
AC-US-INT-006-01
Given an inbound sales email
Then a lead is produced with the original message preserved

AC-US-INT-006-02
Given an email with insufficient detail
Then it enters the review queue rather than being discarded

AC-US-INT-006-03
Given a non-sales email
Then it is excluded from the lead flow and not deleted

AC-US-INT-006-04
Given partial extraction
Then found fields are populated and the remainder is flagged

AC-US-INT-006-05
Given the same mailbox message delivered twice
Then only one lead exists
```

**US-INT-007 — Trust that the source survives later contact**

```gherkin
AC-US-INT-007-01
Given a duplicate external reference
Then one lead exists

AC-US-INT-007-02
Given an existing customer's new enquiry with a new reference
Then a new lead is created

AC-US-INT-007-03
Given a salesperson later phones the customer
Then the acquisition source is unchanged
```

**US-LEAD-001 — Enquire about several cars in one go**

```gherkin
AC-US-LEAD-001-01
Given a lead for two vehicles
Then both associations are stored through a join

AC-US-LEAD-001-02
Given an enquiry with no identifiable vehicle
Then the lead is retained and flagged

AC-US-LEAD-001-03
Given one enquiry naming two cars
Then one lead is created with two associations, not two leads
```

**US-LEAD-002 — Associate vehicles without inventing them**

```gherkin
AC-US-LEAD-002-01
Given a stock ID and a VRM
Then stock ID is matched first, then registration

AC-US-LEAD-002-02
Given a vehicle that later sells
Then its historical lead associations remain

AC-US-LEAD-002-03
Given an unmatched vehicle
Then no inventory record is created
```

**US-LEAD-003 — Recognise a returning customer**

```gherkin
AC-US-LEAD-003-01
Given a known email or phone
Then the existing customer is reused and a new lead is created

AC-US-LEAD-003-02
Given two possible customer matches
Then the lead goes to review and no merge happens

AC-US-LEAD-003-03
Given an empty customer field and a human-set value
Then the empty one is filled and the set one is not overwritten
```

**US-ASGN-001 — See leads in the right hierarchy**

```gherkin
AC-US-ASGN-001-01
Given the sales hierarchy
Then manager, controller, team and salesperson are expressed through existing structures
```

**US-ASGN-002 — Assign many leads and know exactly what happened**

```gherkin
AC-US-ASGN-002-01
Given a bulk assignment where some fail
Then every lead is reported as succeeded or failed by name

AC-US-ASGN-002-02
Given a reassignment
Then history is appended and earlier history retained

AC-US-ASGN-002-03
Given a mistaken bulk assignment
Then the prior state is recoverable
```

**US-ASGN-003 — Only see my own leads**

```gherkin
AC-US-ASGN-003-01
Given a salesperson requesting another team's lead by identifier
Then it is refused
```

**US-STAGE-001 — Delete a stage safely**

```gherkin
AC-US-STAGE-001-01
Given a stage with leads
When deletion is attempted

AC-US-STAGE-001-02
Given a failed migration
Then the stage and all its leads remain

AC-US-STAGE-001-03
Given a retired stage
Then historical reporting still resolves it
```

**US-STAGE-002 — Add a stage without breaking the board**

```gherkin
AC-US-STAGE-002-01
Given a salesperson
Then they may add a stage between existing ones and may not delete one
```

**US-CONV-001 — Convert a lead without losing anything**

```gherkin
AC-US-CONV-001-01
Given a lead converted to a deal
Then customer, vehicle, activity and communication history are preserved

AC-US-CONV-001-02
Given conversion
Then the salesperson selects the vehicles explicitly

AC-US-CONV-001-03
Given a vehicle not selected
Then it stays on the lead's enquiry history
```

**US-CONV-002 — Choose which car the customer is actually buying**

```gherkin
AC-US-CONV-002-01
Given the vehicle picker
Then only vehicles eligible for sale are offered

AC-US-CONV-002-02
Given a sold or reserved vehicle
Then it is refused without a recorded authorised exception

AC-US-CONV-002-03
Given a crafted request with an ineligible vehicle
Then the server refuses it
```

**US-CONV-003 — Not convert the same lead twice**

```gherkin
AC-US-CONV-003-01
Given a lead already converted
Then a second conversion is refused or linked to the existing deal
```

**US-CONV-004 — Sell two cars in one deal**

```gherkin
AC-US-CONV-004-01
Given a deal with two vehicles
Then each vehicle line carries its own price and landed-cost snapshot

AC-US-CONV-004-02
Given a vehicle already in a live deal
Then it cannot enter a second live deal

AC-US-CONV-004-03
Given the deal header
Then it holds no vehicle_id

AC-US-CONV-004-04
Given the deal totals
Then they are derived from the vehicle lines plus charges and deductions
```

**US-NAV-001 — Move between lead, customer and vehicle**

```gherkin
AC-US-NAV-001-01
Given a lead
Then the customer and each vehicle link to the existing pages

AC-US-NAV-001-02
Given a vehicle
Then the leads that enquired about it are listed

AC-US-NAV-001-03
Given a navigation target the actor may not view
Then arrival is refused, not merely unlinked
```

### 4.29 EP-INT / EP-STAGE / EP-CONV (decisions 2026-12-07)

**US-INT-008 — Prove the pipeline with a mock connector before any provider access**

```gherkin
AC-US-INT-008-01
Given a mock connector with test data
Then a lead is created through the same ingestion path a live provider would use

AC-US-INT-008-02
Given a mock connector
Then it appears in the dashboard with the same statuses as a live one
```

**US-INT-009 — See exactly why a live connector is still disabled**

```gherkin
AC-US-INT-009-01
Given a provider whose readiness checklist is incomplete
Then its connector cannot be enabled and the outstanding items are shown

AC-US-INT-009-02
Given a disabled live connector
Then the reason is stated in words, not implied by a greyed control
```

**US-INT-010 — Change mailbox provider without rebuilding lead ingestion**

```gherkin
AC-US-INT-010-01
Given the email connector
Then switching provider is an adapter and configuration change with no CRM change
```

**US-INT-011 — Capture every lead from the sales mailbox, whatever the source**

```gherkin
AC-US-INT-011-01
Given a message from any of the seven named sources
Then the source is recorded separately from the email channel

AC-US-INT-011-02
Given two different sources delivering to the same mailbox
Then each lead carries its own source and neither is recorded as "email"
```

**US-INT-012 — See an unrecognised provider email instead of losing it**

```gherkin
AC-US-INT-012-01
Given a message whose format no parser recognises
Then the message is preserved and enters the review queue
And no lead is created from guessed data
```

**US-INT-013 — Not get the same Auto Trader enquiry twice**

```gherkin
AC-US-INT-013-01
Given the same Auto Trader enquiry delivered by the API and by email
Then one lead exists
And the second delivery is recorded as a duplicate of the first
```

**US-INT-014 — Push a lead into CARGEM from my marketplace**

```gherkin
AC-US-INT-014-01
Given a valid API key with leads:write
When I push an enquiry with a new customer and a vehicle
Then a customer and one lead exist
And the initial message is stored on the lead

AC-US-INT-014-02
Given a customer already known by phone or email
When I push an enquiry about a different vehicle
Then no second customer is created
And a new lead is created
```

**US-INT-015 — Retry a push without creating a duplicate**

```gherkin
AC-US-INT-015-01
Given a push that succeeded
When I retry it with the same externalRef and body
Then I receive the original result
And no second lead exists

AC-US-INT-015-02
Given a push that succeeded
When I reuse the externalRef with a different body
Then the request is refused with 409
```

**US-INT-016 — Test my integration without touching live data**

```gherkin
AC-US-INT-016-01
Given a cgk_test_ key
When I push a lead
Then the record is visible only in the sandbox
And it appears in no production board or report
And no message is sent

AC-US-INT-016-02
Given a revoked or out-of-scope key
When I call any endpoint
Then the request is refused and audited
```

**US-STAGE-003 — Control who sees a stage I create**

```gherkin
AC-US-STAGE-003-01
Given a personal stage
Then only its author sees it

AC-US-STAGE-003-02
Given a team stage
Then everyone with access to that board sees it

AC-US-STAGE-003-03
Given a salesperson
Then they may add a stage in an authorised board and cannot delete one

AC-US-STAGE-003-04
Given personal stage creation
Then no manager approval is required
```

**US-CONV-005 — Keep vehicle-level accounting open until the accountant decides**

```gherkin
AC-US-CONV-005-01
Given a deal with several vehicles
Then each line can carry its own invoice reference and tax point

AC-US-CONV-005-02
Given the CRM deal shape
Then it is unchanged by whichever accounting treatment is chosen
```

### 4.30 EP-VAT (VAT schemes and profitability, 2026-12-07)

**US-VAT-001 — See a margin-scheme vehicle's true profit** (5 pts, MS-R2)

```gherkin
AC-US-VAT-001-01
Given a margin-scheme vehicle bought for £10,000 with no reclaimable VAT and sold for £12,000
Then the gross margin is 2000.00

AC-US-VAT-001-02
Given that sale
Then the VAT payable is 333.33, being one sixth of the margin and never a percentage of the selling price

AC-US-VAT-001-03
Given that sale
Then the net profit is 1666.67, and it is reported separately from the gross margin
```

**US-VAT-002 — See a standard-scheme vehicle's true profit** (5 pts, MS-R2)

```gherkin
AC-US-VAT-002-01
Given a standard-scheme vehicle bought for £10,000 plus £2,000 VAT and sold for £14,000 including VAT
Then the selling price excluding VAT is 11666.67

AC-US-VAT-002-02
Given that sale
Then the output VAT is 2333.33

AC-US-VAT-002-03
Given that sale
Then the VAT payable to HMRC is 333.33, being output VAT less the reclaimable input VAT of 2000.00

AC-US-VAT-002-04
Given that sale
Then the net profit is 1666.67, and it is reported separately from the VAT payable
```

**US-VAT-003 — Trust that both schemes reconcile** (3 pts, MS-R2)

```gherkin
AC-US-VAT-003-01
Given the two worked examples
Then both produce VAT payable of 333.33 and net profit of 1666.67

AC-US-VAT-003-02
Given a standard-scheme sale
Then net profit also equals selling price excluding VAT minus purchase price excluding VAT
```

**US-VAT-004 — Not have VAT calculated on the wrong base** (5 pts, MS-R2)

```gherkin
AC-US-VAT-004-01
Given a margin-scheme sale of £12,000
Then VAT is computed on the margin of £2,000 and never as 20% of the £12,000 selling price

AC-US-VAT-004-02
Given any completed sale
Then gross margin, VAT payable and net profit are stored separately and no report substitutes one for another

AC-US-VAT-004-03
Given a margin-scheme purchase
Then the input VAT is zero and is not treated as reclaimable

AC-US-VAT-004-04
Given a sale completed under a 20% rate
When the global VAT rate is later changed
Then the completed sale keeps its original rate and figures

AC-US-VAT-004-05
Given any monetary value
Then it is scale 2 HALF_UP and rounding is applied per value

AC-US-VAT-004-06
Given the vehicle detail or a profitability report
Then VAT payable is shown in its own column, separate from profit
```

### 4.31 EP-CRM / EP-INT (client meeting 2026-12-10 — acquisition, engagement and lost leads)

**US-CRM-028 — Capture the real enquiry, including the customer's words** (8 pts, MS-R6)

```gherkin
AC-US-CRM-028-01
Given a provider enquiry with a confirmed message body
Then the body is stored with its channel, direction, external message id and creation time

AC-US-CRM-028-02
Given a provider that returns only a truncated preview, or only a message reference
Then the availability state is recorded as TRUNCATED or REFERENCE_ONLY and shown on the lead, so nobody believes a preview is the whole message

AC-US-CRM-028-03
Given a provider field that is not returned
Then it is absent on the lead and is never filled with a guess, a default or a value borrowed from another lead
```

**US-CRM-029 — See the provider's buying signals without confusing them with ours** (5 pts, MS-R6)

```gherkin
AC-US-CRM-029-01
Given a provider enquiry carrying an intent score and signals
Then the score and classification are stored as provider data with the retrieval timestamp and the lead they belong to

AC-US-CRM-029-02
Given a provider score and CARGEM's advisory AI score on the same lead
Then both are shown, labelled by origin, and neither overwrites, averages or derives the other

AC-US-CRM-029-03
Given provider signals
Then they never set the lead temperature, which follows the lead's own activity or a person's mark
```

**US-CRM-030 — Be nudged when a lead goes quiet** (5 pts, MS-R4)

```gherkin
AC-US-CRM-030-01
Given an open lead with no recorded interaction for longer than the configured interval
Then a nudge is raised to its assigned owner

AC-US-CRM-030-02
Given a nudge
Then recording a call, email, WhatsApp, note or activity satisfies it; dismissing it without an interaction does not

AC-US-CRM-030-03
Given a closed lead or a customer marked do-not-contact
Then no customer-facing follow-up is raised, and the internal nudge still applies so the owner decides
```

**US-CRM-031 — Keep a lost customer's preferences for a future car** (8 pts, MS-R4)

```gherkin
AC-US-CRM-031-01
Given a lead marked lost
Then it leaves the board, is never deleted, and retains the reason, date, vehicles enquired about and every preference that was actually expressed

AC-US-CRM-031-02
Given a preference the customer never expressed
Then it is absent rather than guessed or defaulted

AC-US-CRM-031-03
Given the matching window has closed
Then automatic matching stops while the customer and their history remain, and an explicit reactivation starts a new window
```

**US-CRM-032 — Be told when new stock matches a retained lost lead** (8 pts, MS-R4)

```gherkin
AC-US-CRM-032-01
Given a vehicle becomes available for sale
Then retained lost-lead preferences are matched, mandatory criteria are enforced and optional criteria score

AC-US-CRM-032-02
Given a match at or above the configured threshold and inside the window
Then the responsible salesperson is notified, and the customer is not contacted automatically

AC-US-CRM-032-03
Given the matcher runs again for the same lead and vehicle
Then no second notification is produced

AC-US-CRM-032-04
Given a suppressed match
Then only an authorised override, with a recorded reason, may notify
```

**US-CRM-033 — Recognise the customer on a second channel** (8 pts, MS-R4)

```gherkin
AC-US-CRM-033-01
Given a new enquiry whose phone or email matches an existing customer
Then the existing profile is reused, the previous enquiries and owner are shown, and no duplicate is created

AC-US-CRM-033-02
Given an ambiguous match
Then the enquiry enters a controlled review queue and nobody is auto-merged

AC-US-CRM-033-03
Given a merge
Then it is performed by a person, recorded with both ids, actor, timestamp and reason, and both histories survive
```

**US-CRM-034 — Know who is calling before I answer** (5 pts, MS-R4)

```gherkin
AC-US-CRM-034-01
Given a calling number that matches a customer
Then the profile, existing owner and recent interactions are shown, and the call can be routed to the owner

AC-US-CRM-034-02
Given an unknown number
Then no customer is created automatically; the salesperson chooses search, create or attach

AC-US-CRM-034-03
Given a claimed incoming call
Then the claim records who took it, and that claim is what establishes ownership
```

**US-CRM-035 — Link the recording without duplicating it** (5 pts, MS-R4)

```gherkin
AC-US-CRM-035-01
Given a telephony provider that supplies a recording
Then the platform stores the reference and call metadata only, never a copy of the audio

AC-US-CRM-035-02
Given a user opening a recording
Then access requires the capability, and the open is audited without recording the URL or content

AC-US-CRM-035-03
Given a recording that cannot lawfully be linked
Then the call is still logged and only the recording reference is omitted
```

**US-CRM-036 — See how each advert is performing** (5 pts, MS-R6)

```gherkin
AC-US-CRM-036-01
Given a provider that supplies advert metrics
Then views, search appearances and lead counts are stored per vehicle and per period with the retrieval timestamp

AC-US-CRM-036-02
Given a metric the provider does not supply
Then the screen says unavailable rather than showing zero
```

**US-CRM-037 — Register a walk-in customer without duplicating** (8 pts, MS-R4)

```gherkin
AC-US-CRM-037-01
Given a receptionist registers a new walk-in
Then the customer is created with source WALK_IN
And a visit activity is recorded and a salesperson can be assigned

AC-US-CRM-037-02
Given the customer already exists by phone or email
Then the existing profile is reused
And its original source is unchanged
And a visit activity is added
```

**US-CRM-038 — See every team's performance in the dealership** (5 pts, MS-R4)

```gherkin
AC-US-CRM-038-01
Given a Sales Controller holds the performance-report grant
Then every team's and salesperson's counts of the dealership are visible
And the leads behind a figure can be opened (MD-02, ADR-108)

AC-US-CRM-038-02
Given the grant is absent
Then the same report returns 403
```

**US-CRM-039 — Never miss that a vehicle is reserved** (5 pts, MS-R4)

```gherkin
AC-US-CRM-039-01
Given a vehicle has an active reservation or deposit
Then every lead for that vehicle shows a status marker

AC-US-CRM-039-02
Given a viewing is booked but no deposit is taken
Then the marker states Viewing, not Reserved
```

**US-CRM-040 — Book a second viewing without a clash** (5 pts, MS-R3)

```gherkin
AC-US-CRM-040-01
Given a vehicle has a viewing on date D
When another viewing is proposed earlier than the configured interval
Then it is refused with the conflicting date
And the existing appointment is unchanged
```

**US-CRM-041 — Understand a customer in one screen** (5 pts, MS-R4)

```gherkin
AC-US-CRM-041-01
Given a lead with history
Then a summary shows request, vehicle, interactions, outstanding actions and next action
And every underlying message remains available
```

**US-CRM-042 — Convert a lead into a deal once** (8 pts, MS-R3)

```gherkin
AC-US-CRM-042-01
Given a lead reaches the approved conversion trigger
Then exactly one deal is created and linked
And the lead remains readable with its full history

AC-US-CRM-042-02
Given the trigger is reached twice
Then no second deal is created
```

**US-CRM-043 — Report leads and deals per vehicle** (8 pts, MS-R4)

```gherkin
AC-US-CRM-043-01
Given a date range
Then each vehicle shows leads, unique customers, viewings, reservations, deposits, won and lost
And vehicles with more than one lead are identifiable
```

**US-CRM-044 — See my day** (5 pts, MS-R4)

```gherkin
AC-US-CRM-044-01
Given an assigned lead set
Then cards, today's tasks, upcoming appointments and the pipeline use the same counts as the manager report
```

**US-CRM-045 — Assign by weighted round-robin** (8 pts, MS-R4)

```gherkin
AC-US-CRM-045-01
Given eligible salespeople and a source weight
Then the next lead is assigned by the documented cursor rule
And an unavailable salesperson is skipped without losing their turn

AC-US-CRM-045-02
Given no eligible salesperson
Then the lead stays unassigned and the manager is notified
```

**US-CRM-046 — Keep an unsplittable name intact** (3 pts, MS-R4)

```gherkin
AC-US-CRM-046-01
Given an inbound name that cannot be split reliably
Then the complete original name is stored in full_name
And no component is guessed or discarded
```

**US-CRM-047 — See a customer from another site in my dealership, but not another dealership** (5 pts, MS-R4)

```gherkin
AC-US-CRM-047-01
Given a customer created at site 1 of dealership A
Then a user at site 2 of dealership A can read the profile
And a user of dealership B cannot

AC-US-CRM-047-02
Given a request without a dealership context
Then the data layer refuses it rather than returning all tenants
```

**US-CRM-048 — Read a colleague's customer without taking their lead** (5 pts, MS-R4)

```gherkin
AC-US-CRM-048-01
Given a lead owned by salesperson B
Then salesperson A can read the customer profile
And cannot take, modify or reassign B's lead

AC-US-CRM-048-02
Given a Sales Manager or Controller reassigns the lead
Then previous owner, new owner, actor, timestamp and reason are recorded
```

**US-CRM-049 — Book and move a viewing as Reception** (5 pts, MS-R3)

```gherkin
AC-US-CRM-049-01
Given a receptionist schedules or reschedules a viewing
Then the appointment is saved and the change is attributed and audited

AC-US-CRM-049-02
Given a receptionist tries to create or assign a lead
Then the request is refused with 403
```

**US-CRM-051 — See sales performance and analytics** (13 pts, M2, client 2026-12-16)

```gherkin
AC-US-CRM-051-01
Given leads, assignments, outcomes and salesperson actions in one dealership
Then workload, stage counts, one salesperson's pipeline, sold and lost, and the monthly table follow ADR-108
And every figure opens the list of the leads behind it, and the list's total equals the figure

AC-US-CRM-051-02
Given a lead reassigned from one salesperson to another
Then each is counted once for "assigned" in the month, the total row counts the lead once,
And a win or loss is credited only to whoever held the lead at that moment

AC-US-CRM-051-03
Given a Sales Executive, Receptionist or another dealership
Then every report endpoint is refused or shows nothing of this dealership
```

**US-CRM-050 — Switch lead assignment between manual and automatic** (5 pts, MS-R4)

```gherkin
AC-US-CRM-050-01
Given an administrator sets lead_assignment_mode
Then manual assignment remains available
And automatic routing refuses to run until an approved algorithm exists

AC-US-CRM-050-02
Given automatic routing
Then it never assigns across a dealership or to an inactive or ineligible user
```

**US-TEN-001 — Trust that one dealership cannot see another's data** (13 pts, MS-R1)

```gherkin
AC-US-TEN-001-01
Given dealership A is authenticated
Then every endpoint and query returns only A's records
And a query without a dealership context is refused

AC-US-TEN-001-02
Given a background job or integration runs
Then it executes inside a dealership context
```

**US-TEN-002 — Grant a named person temporary access to another dealership** (8 pts, MS-R1)

```gherkin
AC-US-TEN-002-01
Given a system administrator grants a named user access to another dealership
Then the grant records reason, grantor and expiry
And issue, use and expiry are audited

AC-US-TEN-002-02
Given no active grant
Then cross-dealership access is refused
```

**US-UAM-001 — Give a Controller the approved cross-team authority** (8 pts, MS-R1)

```gherkin
AC-US-UAM-001-01
Given the SALES_CONTROLLER role
Then it can view all teams, read customers outside its team, assign and reassign leads, and manage team membership and profile fields
And it cannot create users, change roles or enter cash
```

**US-UAM-002 — Give Reception only the walk-in and viewing authority** (5 pts, MS-R1)

```gherkin
AC-US-UAM-002-01
Given the RECEPTIONIST role
Then it can create a walk-in customer, book or move a viewing, and read authorised contact history
And it cannot create or assign leads, or touch deals, invoices or payments
```

**US-CHAT-001 — Message a colleague privately** (5 pts, MS-R1)

```gherkin
AC-US-CHAT-001-01
Given any active user holding chat.use, including a Sales Executive or a Controller
When they search a colleague by name and start a conversation
Then the conversation opens and their message is delivered to that colleague

AC-US-CHAT-001-02
Given a private conversation already exists between two people
When either starts one again
Then the same conversation opens with its history

AC-US-CHAT-001-03
Given a user of another dealership
Then they cannot find, open, message or read any conversation of this dealership
```

**US-CHAT-002 — See what is new and read a conversation** (8 pts, MS-R1)

```gherkin
AC-US-CHAT-002-01
Given new messages from others
Then the sidebar and the conversation list show unread counts and the list is ordered by latest activity

AC-US-CHAT-002-02
Given the conversation is opened
Then its unread count goes to zero and the sender sees Read on a private message

AC-US-CHAT-002-03
Given a long conversation
Then it loads in pages, newest first, with date separators, sender and time on every message

AC-US-CHAT-002-04
Given two people send at the same moment, or a send is retried
Then every message is stored once and both see the same order
```

**US-CHAT-003 — Create a group** (3 pts, MS-R1)

```gherkin
AC-US-CHAT-003-01
Given a System Admin, Sales Manager or Controller
When they create a group with a name, description and members
Then the group exists and every member can see it and post in it

AC-US-CHAT-003-02
Given a Sales Executive or any role without chat.create_group
When they try to create a group through the screen or the API
Then it is refused
```

**US-CHAT-004 — Manage a group's members** (5 pts, MS-R1)

```gherkin
AC-US-CHAT-004-01
Given a group manager
Then they can add and remove members, rename the group and edit its description, and each change is in the group history and the audit log

AC-US-CHAT-004-02
Given a participant who is not a manager, or a user who is not in the group
Then changing the group or its members is refused, and an uninvited user cannot read the group

AC-US-CHAT-004-03
Given a member is removed or leaves
Then they receive nothing new and cannot post, and their earlier messages and membership history remain
```

**US-CHAT-005 — Trust that nothing said is lost or altered** (5 pts, MS-R1)

```gherkin
AC-US-CHAT-005-01
Given any user, including the author, a manager, a controller or an administrator
When they try to delete or change a message
Then there is no way to do it and the message is unchanged

AC-US-CHAT-005-02
Given messages on earlier days
Then the user can pick a day and read that day's messages

AC-US-CHAT-005-03
Given the nightly archive has run
Then every message is still readable and each finished day is listed with its count
```

**US-CHAT-006 — Monitor conversations as System Admin** (8 pts, MS-R1)

```gherkin
AC-US-CHAT-006-01
Given a System Admin holding chat.monitor
Then the monitoring panel lists private and group conversations and finds them by person, group, day and keyword

AC-US-CHAT-006-02
Given the admin opens a private conversation or searches by keyword
Then the access is recorded in the audit log with ids only, and nothing in the panel changes a message

AC-US-CHAT-006-03
Given a Sales Manager or Controller
Then the monitoring panel and any private conversation they are not in are refused
```

**US-CHAT-007 — Send files in a conversation** (5 pts, MS-R1)

```gherkin
AC-US-CHAT-007-01
Given a participant attaches photos or PDFs to a message
Then photos are compressed before upload, the message and its files are stored together, and the others see thumbnails or file cards

AC-US-CHAT-007-02
Given a file that is not JPEG, PNG or PDF, more than five files, or a file over the size limit
Then the message is refused and nothing is stored

AC-US-CHAT-007-03
Given someone who is not in the conversation, or another dealership
Then opening the file is refused; a participant's or the monitor's opening is recorded in the audit log
```

## 6. Traceability rule

Every story above maps to ≥1 FR, and every FR appears in at least one story. The mapping is machine-checked in [TRACEABILITY_MATRIX.md](../TRACEABILITY_MATRIX.md) by `scripts/doc-lint.mjs`, which fails if an FR has no story, a story has no acceptance criterion, or an acceptance criterion has no test in [TESTING_STRATEGY.md](../engineering/TESTING_STRATEGY.md).

**US-CDIR-001 — Find a customer and see their whole relationship** (5 pts, MS-R1)

```gherkin
AC-US-CDIR-001-01
Given a System Admin or a Sales Manager
When they open Customers
Then every customer of the dealership is listed with name, address, phones, email, registrations, lead sources and lead counts

AC-US-CDIR-001-02
Given the Customers list
When they choose a lead source or search by name, email, phone, postcode or registration
Then only matching customers are shown, and the choice stays in the address

AC-US-CDIR-001-03
Given a customer in the list
When they open it
Then the customer page shows each lead with its stage, who has it and its outcome, and the customer's documents

AC-US-CDIR-001-04
Given a Sales Executive, Sales Controller or Receptionist, or a user of another dealership
Then there is no Customers menu, the list is refused, and no customer of this dealership is listed to the other dealership
```
