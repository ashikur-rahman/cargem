# Cargem Inventory — Architecture and Product Decisions

> **Owner:** Technical Lead
> **Canonical artefacts:** `ADR-*` records, open decisions `OD-*`
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [SYSTEM_ARCHITECTURE.md](../architecture/SYSTEM_ARCHITECTURE.md) · [ERD.md](../architecture/ERD.md) · [SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md) · [RISK_REGISTER.md](./RISK_REGISTER.md)

---

## 1. How decisions are recorded

Each ADR states context, decision, alternatives considered, consequences and status. An ADR is immutable once accepted; a later decision supersedes it rather than editing it. Open decisions are tracked separately as `OD-*` and must be answered before the milestone that depends on them.

Statuses: `Accepted`, `Superseded by ADR-nnn`, `Deprecated`, `Proposed`.

## 2. ADR index

| ADR | Title | Status | Milestone affected |
|---|---|---|---|
| ADR-001 | Modular monolith over microservices | Accepted | MS-0 |
| ADR-002 | Server-side sessions over JWT | Accepted | MS-1 |
| ADR-003 | React SPA over server-rendered frontend | Accepted | MS-0 |
| ADR-004 | Spring Boot 3.5 / Java 21 / Gradle Kotlin DSL | Accepted | MS-0 |
| ADR-005 | PostgreSQL 16 with Flyway | Accepted | MS-0 |
| ADR-006 | Single VPS with Docker Compose and Caddy | Accepted | MS-0 |
| ADR-007 | Local volume file storage behind an interface | Accepted | MS-2 |
| ADR-008 | GBP-only, BigDecimal money, VAT as metadata | Accepted | MS-0 |
| ADR-009 | Stored lifecycle status on `vehicles` | Accepted | MS-3 |
| ADR-010 | No row-level data scoping in MVP; field gating instead | Accepted | MS-1 |
| ADR-011 | No materialised views; indexed queries plus 60 s cache | Accepted | MS-6 |
| ADR-012 | No message broker or durable outbox | Accepted | MS-0 |
| ADR-013 | Archive instead of delete for vehicles | Accepted | MS-2 |
| ADR-014 | Code-managed permission catalog (31 codes) | Accepted | MS-1 |
| ADR-015 | No saved filters in MVP | Accepted | — |
| ADR-016 | One `stored_files` table with typed link tables | Accepted | MS-2 |
| ADR-017 | `customers` as a first-class minimal entity | Accepted | MS-5 |
| ADR-018 | Purchase header + lines; landed cost derived and snapshotted | Accepted | MS-4 |
| ADR-019 | Read-only views as the dashboard/reporting boundary | Accepted | MS-6 |
| ADR-020 | UUID public identifiers, BIGINT internal keys | Accepted | MS-0 |
| ADR-021 | Caffeine in-process caching, no Redis | Accepted | MS-6 |
| ADR-022 | Testcontainers PostgreSQL instead of H2 | Accepted | MS-0 |
| ADR-023 | Single `vehicle_files` table for images and documents | Accepted | MS-2 |
| ADR-024 | Reservation/sale commands own their status transitions | Accepted | MS-5 |
| ADR-025 | Trunk-based development with protected `main` | Accepted | MS-0 |
| ADR-026 | Forward-only migrations with expand/migrate/contract | Accepted | MS-0 |
| ADR-027 | No MFA in MVP | Accepted (risk accepted) | MS-1 |
| ADR-028 | No automated retention purge in MVP | Accepted | MS-7 |
| ADR-029 | Replatform of the legacy FileMaker system, not greenfield | Accepted | MS-R0 |
| ADR-030 | VAT-aware profit model by stock scheme | Accepted | MS-R2 |
| ADR-031 | Object storage behind a provider-independent interface | Accepted | MS-R2 |
| ADR-032 | Integration gateway with durable outbox | Accepted | MS-R6 |
| ADR-033 | pgvector with hybrid search; no separate vector database | Accepted | MS-R5 |
| ADR-034 | AI provider behind a port with PII governance | Accepted | MS-R4 |
| ADR-035 | Change-history parity: audit events plus field-level log | Superseded by ADR-040 | MS-R1 |
| ADR-036 | Remote-first performance budgets | Accepted | Continuous |
| ADR-037 | Legacy migration and parallel-run cutover strategy | Accepted | MS-R0 |
| ADR-038 | Payroll deferred; boundary reserved | Accepted | Post-cutover |
| ADR-039 | Metadata-driven module kit for generated CRUD | Accepted | MS-R1 |
| ADR-040 | Field-level indexed `change_log` for change history | Accepted | MS-R1 |
| ADR-041 | Mobile is a known future consumer; contract-first now | Accepted | MS-R1 |
| ADR-042 | Runtime-editable privilege sets (supersedes ADR-014) | Accepted | MS-R1 |
| ADR-043 | Server-driven menu and landing page | Accepted | MS-R1 |
| ADR-044 | Per-milestone browser demo and test guide as a delivery gate | Accepted | Continuous |
| ADR-045 | Multi-tenancy: shared schema, `tenant_id` + Row-Level Security | Accepted (proposed — awaiting approval) | MS-R1 |
| ADR-046 | Platform → Tenant → Site → Location area hierarchy | Accepted (proposed) | MS-R1 |
| ADR-047 | Module catalogue + tenant entitlement; **no per-site module config** | Accepted (proposed) | MS-R1 |
| ADR-048 | Tenant- and site-scoped authorisation | Accepted (proposed) | MS-R1 |
| ADR-049 | Legal entity and financial ownership separate from site | Accepted (proposed) | MS-R3 |
| ADR-050 | Vehicle transfer as a first-class movement, never a duplicate | Accepted (proposed) | MS-R1 |
| ADR-051 | Platform support access explicit, time-boxed, audited | Accepted (proposed) | MS-R8 |
| ADR-052 | Booking kinds: viewing (no hold) vs reservation (holds the car) | Accepted (proposed) | MS-R3 |
| ADR-053 | Lead routing weighted by source, round-robin within a weight band | Accepted (proposed) | MS-R4 |
| ADR-054 | AI conversation summary and conversion score are advisory only | Accepted (proposed) | MS-R4 |
| ADR-055 | Multiple reservations per vehicle: one PRIMARY holder, any number of SECONDARY | Accepted (proposed) | MS-R3 |
| ADR-056 | Customer identity is internal; contacts are identifiers, related people are linked not merged | Accepted (proposed) | MS-R3 |
| ADR-057 | Two native mobile apps (driver, workshop) consuming the same public API | Accepted (proposed) | MS-R5 |
| ADR-058 | Business deadlines create jobs automatically; one open job per vehicle per destination | Accepted (proposed) | MS-R5 |
| ADR-059 | Metrics are defined once server-side, drillable, and never computed in the browser | Accepted (proposed) | MS-R5 |
| ADR-060 | The invoice is issued only when the balance due is zero | Accepted (proposed) | MS-R3 |
| ADR-062 | Reservations form a dated first-come-first-served queue that advances automatically | Accepted (proposed) | MS-R3 |
| ADR-063 | Part exchange is both an associated and an independent record | Accepted (proposed) | MS-R3 |
| ADR-064 | Queue order is manager-controlled; promotion grants a fresh window; refunds are Stripe-only and idempotent | Accepted | MS-R3 |
| ADR-065 | Documents are configured templates, versioned, with evidence-backed signature tracking | Accepted | MS-R3 |
| ADR-066 | CRM reminders are internal-first; pipeline drag-and-drop is server-persisted and stage-validated | Accepted | MS-R3 |
| ADR-067 | VAT and dealer margin are global tenant settings; the margin formula is withheld until defined | Accepted | MS-R2 |
| ADR-068 | CRM configuration is additive: pre-set items are deactivated and reordered, never deleted | Accepted | MS-R3 |
| ADR-069 | Integrations are adapters behind one gateway; provider capabilities are never assumed | Accepted | MS-R6 |
| ADR-070 | Stage deletion is permitted after lead migration; the stage row is retired, not erased | Accepted | MS-R3 |
| ADR-071 | A deal holds one or many vehicles through a join, each with its own snapshots | **Provisional — blocked on accountant confirmation** | MS-R3 |
| ADR-072 | The `crm-dashboard` skill is authoritative for design conflicts; Ocean Teal is the primary palette | Accepted | Continuous |
| ADR-073 | The username is the sign-in identity; email is optional contact data | Accepted | 2026-12-08 |
| ADR-074 | All 44 permission codes are seeded before the features that consume them | Accepted | 2026-12-08 |
| ADR-075 | TOTP is the second factor for all staff; recovery is administrator-assisted | Accepted — supersedes ADR-027 | 2026-12-08 |
| ADR-076 | Vehicle history is retained for four years from the sale date | Accepted — legal sign-off open (OD-006) | 2026-12-09 |
| ADR-077 | The platform issues the customer invoice and a gate-pass barcode | Accepted — supersedes NG1; permission gap open | 2026-12-09 |
| ADR-078 | "Sales team" is derived from sales roles, not a separate entity | Accepted | 2026-12-09 |
| ADR-079 | A quotation is a Deal Builder document, not a pipeline stage | Accepted | 2026-12-09 |
| ADR-080 | Reporting is a cross-module capability, not a vehicle status | Accepted | 2026-12-09 |
| ADR-081 | The reservation hold is two-stage: £99 for two days, £401 for the deposit | Accepted | 2026-12-09 |
| ADR-082 | Lost is a terminal outcome, never a pipeline column | Accepted | 2026-12-10 |
| ADR-083 | Stage-entry automations use whitelisted templates and never block the stage move | Accepted | 2026-12-10 |
| ADR-084 | Every stage carries a maximum-days SLA with breach notification | Accepted | 2026-12-10 |
| ADR-085 | Email is sent from the salesperson's address; replies are logged manually | Accepted — inbound sync deferred | 2026-12-10 |
| ADR-086 | Teams are schema-only this phase; routing remains role-derived | Superseded by ADR-110 | 2026-12-10 |
| ADR-087 | Delivery scope is Admin + CRM; full inventory is deferred | Accepted — build order, not a relabel | 2026-12-10 |
| ADR-088 | Provider intelligence is stored as provider data and never merged with platform scoring | Accepted | 2026-12-10 |
| ADR-089 | Lost leads are retained and matched to new stock, but never contacted automatically | Accepted — matching weights open (Q-039) | 2026-12-10 |
| ADR-090 | The lead's Invoices tab is a provisional payment summary, not the statutory invoice | Accepted | 2026-12-10 |
| ADR-091 | Lead acquisition is email-first; only Auto Trader exposes an API | Accepted | 2026-12-10 |
| ADR-092 | Third parties may push leads over a documented REST API, with a sandbox | Accepted — auth model `Q-070`; CSRF departure for the API chain approved here | 2026-12-10 |
| ADR-093 | Controller and Receptionist are seeded with existing codes only; proposed codes wait | Accepted — implements `MD-02`/`MD-03` | 2026-12-14 |
| ADR-094 | Platform permissions use their own catalogue and per-person assignments, outside dealership roles | Accepted 2026-12-14 (final tenancy approval, 13:43) — implements `MD-08` | V20 |
| ADR-095 | User activity is a separate, partitioned, best-effort log, not `audit_logs` | Accepted — storage only (`MD-10`); capture awaits the user | V21_1 |
| ADR-096 | Dealership scoping in the application: Hibernate `@TenantId` for business entities, explicit scoping for identity and audit | Accepted — implements V22 (`MD-09`, approved 15:08) | V22 |
| ADR-115 | Sales executives: the lead page's Actions card (Move stage, Mark lost) for anyone with `crm.move_lead`; `customers.manage` may fill in blank customer details and give a lead with no phone or email its customer (`EP-LBC-020`), but only `customers.edit_details` changes or clears a recorded detail. No grant changes | Accepted 2026-12-17 (client, 09:18) | M2 |
| ADR-116 | Assignment history records the first assignment (`CREATED`), the actor's role codes and the lead's site on every hand-off (`V22_22`); the customer page lists every hand-off on all the customer's leads (`EP-CUST-007`). Existing rows keep NULL, not a guess | Accepted 2026-12-17 (management meeting §9.4) | M2 |
| ADR-117 | A customer profile records its creation site and creator (`V22_23`); the profile shows where it began and every site whose enquiries it has. One profile per dealership across its sites stands (`MD-01`, `MD-05`) | Accepted 2026-12-17 (management meeting §9.7) | M2 |
| ADR-118 | The 48-hour lead review (`MD-07` approved): a lead held 48 clock hours by its assignee without reaching Reserved / Deposit is listed for those with `crm.assign_lead` (`EP-LBC-021`), computed on read, never reassigned; a manager records a review (`EP-LBC-022`, `V22_24`, audited `LEAD_REVIEWED`) that lasts until the lead changes hands | Accepted 2026-12-17 (management meeting §9.3) | M2 |
| ADR-119 | Sidebar with Lucide icons as inline SVG (no new dependency), collapsible to icons with the state kept in the browser, and a dashboard built only from existing CRM endpoints; figures that need unbuilt modules are left out | Accepted 2026-12-17 (management meeting §3–§4) | M2 |
| ADR-120 | Customer-facing document and upload links are single-purpose tokenised pages (256-bit token, hash stored, expiring, revocable, one document or one request), not a customer portal: no account, no session, no navigation | Accepted 2026-12-17 (client brief IDD-02, CUS-DOC-02) — specified, not built | M-CUSTOMER-DOCUMENTS |
| ADR-121 | One template catalogue for documents and messages (email/WhatsApp text): fixed admin-edited body, typed system and staff fields, a logic-less in-house renderer that escapes every value, immutable versions, frozen snapshot and hash per send; no new dependency | Accepted 2026-12-17 (client brief: templates configurable from the back end) — extends `ADR-065` | M-CUSTOMER-DOCUMENTS |
| ADR-122 | The IDD is consent to a credit check, never finance approval; a light finance-application tracker on the lead may not leave Not started without a valid acknowledged IDD; the finance module adopts the rows later | Accepted 2026-12-17 (client brief IDD-11) — statuses and validity open (`OD-CDOC-1`, `OD-CDOC-3`) | M-CUSTOMER-DOCUMENTS |
| ADR-123 | Electronic signature: in-house simple electronic signature (typed name, drawn signature, consent, evidence) versus a third-party provider | Accepted 2026-12-17 13:20 (client): **in-house simple electronic signature** — typed name, drawn signature, consent tick, evidence; behind a provider interface | M-CUSTOMER-DOCUMENTS |
| ADR-124 | Customer uploads use the `ADR-031` file store (local volume now, S3-compatible by environment later), magic-byte checks for JPEG/PNG/PDF without a new library, images re-encoded, every view audited; two new capabilities for viewing and verifying customer files | Accepted 2026-12-17 13:20 (client: "Uploaded ID access yes") — storage follows `ADR-031`; `documents.view_customer_files` and `documents.verify` with the proposed grants | M-CUSTOMER-DOCUMENTS |
| ADR-125 | Internal chat is its own `chat` module with `chat.use` (every role), `chat.create_group` (System Admin, Sales Manager, Sales Controller) and `chat.monitor` (System Admin) | Accepted 2026-12-18 (client brief) |
| ADR-126 | Chat updates by polling (4 s open conversation, 15 s list and badge), no WebSocket or broker | Accepted 2026-12-18 |
| ADR-127 | Chat messages are immutable and kept; the nightly daily archive is an index; monitoring is read-only and audited in `audit_logs` | Accepted 2026-12-18 (client brief) |
| ADR-128 | A Customers list (`/crm/customers`, `EP-CUST-008/009`) behind a new capability `customers.directory`, granted to System Admin and Sales Manager; the customer page's enquiries show the assignee and outcome | Accepted 2026-12-18 (client, 09:40) |
| ADR-129 | Staff email is sent as the person's own Microsoft 365 mailbox through Graph; others as the shared mailbox | Accepted 2026-12-18 (client, 12:06/12:09) — implements `ADR-085` delivery | M2 |
| ADR-131 | Chat messages carry up to five attachments (JPEG, PNG, PDF) sent in the same request as the message; images are compressed in the browser and re-encoded on the server; files are opened through the chat module, member- or monitor-checked and audited | Accepted 2026-12-18 (client, 15:41) | M-CHAT |
| ADR-132 | Lead API gateway: one adapter per provider in `integration`, separate from the email intake but through CRM's one capture rule; Autotrader deals pulled first (sandbox), deal updates noted never acted on; CarGurus ADF push next; inbound provider security model approved | Accepted 2026-12-21 (owner 09:50, D1–D5) | M-LEAD-INTAKE-API, M-INTEGRATION |
| ADR-133 | Email intake: a known customer's enquiry about a new registration, or from a new source, opens a new lead on the same profile; amends `ADR-111` | Superseded by ADR-135 (2026-12-21, never released) |
| ADR-134 | A lead carries several registrations (`lead_registrations`) and a primary source; the primary registration is the one it is won with, and the sales reports credit the primary source | Accepted 2026-12-21 (client, 11:16 and 11:27); §2 (choosing the source) and §4 (credit) superseded by ADR-135 |
| ADR-135 | The client's lead flow: one open lead per customer on every channel; a known customer's enquiry goes onto it (source, registration, message); a new lead on the same profile only after a win or a loss, which shows the earlier enquiries; the source a lead came in on is its primary source | Accepted 2026-12-21 (client review, 12:07 and 12:19) |
| ADR-136 | A reservation email (ClickDealer "A customer made a reservation!") is recorded on the lead it lands on, which moves forward to Reserved / Deposit; the lead shows "£99 reserved" beside IDD, and every other open lead on that registration shows "Reserved elsewhere" and a notice; no stock reservation | Accepted 2026-12-21 (user, 13:05); the marker's look amended 14:02 (a green "£99", under the name on the lead page); earlier emails applied once, approved 14:07; several reservations on one car shown as "Reserved by" each holder, 15:29; amended 22 Dec 11:34 (user): "Also open" shows on every open lead, not only a reserved one; "Reserved elsewhere" stays a button beside History (11:42) | MS-2 |
| ADR-137 | Schedule: one booking dialog with a tab per kind (meeting, test drive, follow-up call, vehicle handover, task, note) on the lead and the customer; bookings stay in `crm_activities`; a shared Diary (`diary.use`) for reception and managers; reception marks a customer arrived and the salesperson is alerted | Accepted 2026-12-21 (user, 16:25) | MS-2 |
| ADR-138 | Logistics and Workshop roles with the diary; the arrival alert also reaches holders of `diary.arrival_alerts` (System Admin, Sales Controller), each dismissing their own; a Schedule note is a task in the diary; reception adds a walk-in customer while booking | Accepted 2026-12-21 (user, 16:55) | MS-2 |
| ADR-141 | The Cargem look: the device's system font with Inter elsewhere, one deep teal for actions, quiet grey canvas, borderless white cards, pill buttons; below 768 px the web app is laid out as an installable phone app with bottom tabs | Accepted 2026-12-24 (user, 12:41) | Continuous |
| ADR-142 | The board has no limit and leads leave it by hand, one or several at once; follow-ups go with a reassigned lead and close with a lost one; a lead won or lost by mistake is reopened; one customer per email and phone, and forms fill from the record | Accepted 2026-12-28 (user, 10:49) | Continuous |
| ADR-143 | Lead stage targets are clock hours a Sales Manager or System Admin sets; stage titles open the list; Qualified is "Commu. Started" | Accepted 2026-12-28 (user, 12:36) | Continuous |
| ADR-144 | On the lead board Reserved / Deposit comes before Booking / Viewing | Accepted 2026-12-28 (user, 13:04) | Continuous |
| ADR-145 | A stage asks for its details when a lead is moved into it, kept with the move: how the customer was contacted, the deposit and how it was paid, the viewing and the handover (both in the diary); a board card has one forward arrow and no Mark lost | Accepted 2026-12-28 (user, 13:41, 13:49 and 13:54) | Continuous |
| ADR-146 | A deposit typed in by hand is corrected by a Sales Manager or System Admin, with a reason; what was typed first and every correction stay in the lead's history | Accepted 2026-12-28 (user, 16:06) | Continuous |
| ADR-147 | Staff choose one of four colour schemes and light or dark in the top bar, kept in their browser; status colours never change; a registration is a white plate with a blue band | Accepted 2026-12-28 (user, 16:05 and 16:10) | Continuous |
| ADR-148 | Won needs a recorded deposit of £401 or more besides the £99 reservation; cash counts, and only a Sales Manager or System Admin enters it | Accepted 2026-12-29 (user, 09:49) | Continuous |
| ADR-149 | A lead is hot, warm or cold by what is recorded on it, shown as light red, yellow and blue bars on its card; a person's own mark, made from that card, wins for 7 days | Accepted 2026-12-29 (user, 09:49) | Continuous |
| ADR-150 | A quiet lead nudges its salesperson after 48 clock hours and the managers after two missed nudges; two viewings of a car within 48 hours give a warning; review emails older than 7 days are cleared by the system; the 48-hour review has a morning email, sent by the server | Accepted 2026-12-29 (user, 09:49) | Continuous |
| ADR-170 | A WhatsApp message from a number no customer has waits in **WhatsApp Intake**, where a Sales Manager, Sales Controller or System Admin makes it a lead, blocks the person, or sends it to junk; only a chat in Junk or Blocked can be deleted, by hand and for good | Accepted 2026-12-31 (user, 15:33 and 15:36) | Continuous |
| ADR-169 | A refused attempt to change an account, a role or its permissions stays in the audit log, marked `DENIED` | Accepted 2026-12-31 (user, 14:48) | Continuous |
| ADR-168 | An email from the mailbox that cannot be fetched or stored waits and is tried again at every check while the others go on; after three tries that count it is put aside for a person | Accepted 2026-12-31 (user, 14:48) | Continuous |
| ADR-167 | Every email is read in one pass and within limits, so that none holds up the others | Accepted 2026-12-31 (user, 14:48) | Continuous |
| ADR-166 | Spring Boot 3.5.16 and newer versions of the libraries under it; Spring Boot 4 is the next step | Accepted 2026-12-31 (user, 14:48) | Continuous |
| ADR-165 | What staff write in WhatsApp Business on the phone that shares Cargem's number stands in the chat as "From the phone" and opens no lead; Cargem watches that Meta has not cut the number off | Accepted 2026-12-31 (user, 09:15 and 13:43) | Continuous |
| ADR-164 | Sign-in limits count wrong attempts, by account and, higher, by the visitor's own address; behind the tunnel that address is the one Cloudflare gives; an update restarts the web server so that its settings are read | Accepted 2026-12-31 (user, 10:26) | Continuous |
| ADR-163 | An open lead that a manager hid is back on the board as soon as anything arrives from its customer, with a task in its salesperson's bell | Accepted 2026-12-31 (user, 10:26) | Continuous |
| ADR-162 | A payment counts once, however often emails report it; a Sales Manager or System Admin takes a deposit off a lead with a reason, and it stays in the history; nothing is recorded on a lead that could not be read | Accepted 2026-12-31 (user, 10:26) | Continuous |
| ADR-161 | WhatsApp chats on customers and leads: a message goes only to a customer Cargem is certain of, else it waits for a person; answers from the lead within Meta's 24-hour rule, else an approved template; customers' files kept; permission `whatsapp.use` | Accepted 2026-12-30 (user, 16:02) and 2026-12-31 (user, 09:15) | Continuous |
| ADR-160 | WhatsApp through Meta's Cloud API, directly: one shared number, one public webhook that Meta's signature protects instead of a session and CSRF, every call saved before it is answered | Accepted 2026-12-30 (user, 16:02) | Continuous |
| ADR-159 | Moving a lead to Handover can take a further deposit, with how it was received; the £99 marker shows the total paid on the lead | Accepted 2026-12-30 (user, 09:34) | Continuous |
| ADR-151 | Every step of a lead's history says who did it, in which role and at which site, or that the system did and from what | Accepted 2026-12-29 (user, 12:31) | Continuous |
| ADR-158 | The lead page is a workspace: a bar with stage, temperature, salesperson and next lead; the customer, cars and notes on the left; Timeline, WhatsApp, Documents, Appointments and Quotes & deals as tabs on the right; nothing it did before is gone | Accepted 2026-12-30 (user, 13:24), after trying it on the PC; asked for 2026-12-29 (user, 14:54) | Continuous |
| ADR-140 | Only reception and managers book a Schedule appointment for someone else: the booking form's **With** choice needs the new capability `diary.book_for_others` (Receptionist, Sales Manager, Sales Controller, System Admin); Logistics, Workshop and everyone else book as themselves | Accepted 2026-12-24 (user, 11:32 and 11:36) | MS-2 |
| ADR-139 | A vehicle handover in the Schedule is edited with a required reason; every edit is kept (who, when, why, the date, end, vehicle, title and notes before and after) and listed in the edit dialog; other bookings may give a reason and are then kept the same way | Accepted 2026-12-24 (user, 09:34) | MS-2 |
| ADR-130 | A signed or acknowledged customer document is kept as a PDF with the customer, made by our own small PDF writer (no library) when the customer completes it; staff download it (`EP-DOC-032`), audited | Accepted 2026-12-18 (client, 13:47) | M-CUSTOMER-DOCUMENTS |
| ADR-114 | Postcode address lookup through EasyPostcodes, called from the server only with the key from the environment; fills a customer's address lines, town and county | Accepted 2026-12-17 (client, 09:12) | M2 |
| ADR-113 | Lead emails: a Finance emails tab for senders whose address contains "finance"; the main list leaves them out | Accepted 2026-12-17 (client, 09:12) | M2 |
| ADR-112 | Lead board: a Handover stage between Reserved / Deposit and Won (deposit paid, customer collecting; the workshop washes and does the final inspection); Mark lost on each board card; a Duplicate lost reason | Accepted 2026-12-17 (client, 09:12); §2 superseded by ADR-145 (Mark lost is on the lead, not on the card) | M2 |
| ADR-111 | Automatic email intake: an enquiry whose phone or email is already on a customer makes no new lead; it waits for review (Duplicate), where it is added as a lead or deleted. Amends `LEAD-R-11`/`INT-R-28` for automatic email intake only | Accepted 2026-12-16 (client, 16:36); §1 superseded by ADR-135 (only an email matching several customers waits) | M2 |
| ADR-110 | Sales teams and staff leave: managers create teams of sales executives (one team each), a team bar chart in Sales performance, and leave (a day or a range) that stops automatic assignment; interim until HR | Accepted 2026-12-16 (client, 16:12) | M2 |
| ADR-109 | Email intake review: labelled-field reading for known lead senders, Cazoo and Carwow as sources, Delete (`IGNORED`) and Add as lead for System Admin, Sales Manager and Sales Controller, 30 per page | Accepted 2026-12-16 (client, 14:36) | M2 |
| ADR-108 | Sales performance and analytics: six read-only report sections with one counting definition each, outcomes credited to the owner at the time | Accepted 2026-12-16 (client brief, 10:19) | M2 |
| ADR-107 | A lead source that goes quiet is flagged from its last automatic lead, with a per-source window | Accepted 2026-12-16 (M2 phase 4, agreed 09:04) | M2 |
| ADR-106 | Follow-ups (CRM activities) on a lead with in-app reminders, and a "My day" page with one counting definition per number | Accepted 2026-12-16 (M2 phase 3, agreed 09:04) | M2 |
| ADR-105 | Each person chooses whether Leads opens as the list or the board; salespeople default to the board | Accepted 2026-12-16 (client, 09:25) | M2 |
| ADR-104 | Customer details editable by managers, controllers, reception and admin (`customers.edit_details`); several phones and emails per customer in `customer_contacts` | Accepted 2026-12-16 (client, 09:25) | M2 |
| ADR-103 | Automatic lead assignment: weighted round-robin every 10 minutes, per dealership, eligibility by capability | Accepted 2026-12-16 (rules `Q-077`, `Q-081`, `MD-06`) | M2 |
| ADR-102 | Read lead emails from the Microsoft 365 mailbox through Graph every 10 minutes, into the same ingestion path as manual uploads, which stay available | Accepted 2026-12-15 (client, 15:46) | M1 |
| ADR-101 | The Controller role is renamed Sales Controller, code `SALES_CONTROLLER`; grants and holders unchanged | Accepted 2026-12-15 (client, 15:34) | M1 |
| ADR-100 | Formatted lead email without a new dependency: a small markup stored as the body, a toolbar editor, server-built escaped HTML | Accepted 2026-12-15 (client, 15:20) | M1 |
| ADR-099 | Lead screen and conversation after the client's phase 5 test: layout, email from the salesperson, SMS/WhatsApp recorded until a provider, won leads stay on the board, own email self-service | Accepted 2026-12-15 (client, 14:43) | M1 |
| ADR-098 | Generated client types (`openapi-typescript`) and axe in Playwright (`@axe-core/playwright`) | Accepted 2026-12-15 (stack §2) | M1 |
| ADR-097 | QR code for authenticator set-up: `qrcode-generator` in the frontend | Accepted 2026-12-15 (user, 12:13) | M1 |
| ADR-061 | Milestone identifiers are permanent; priority is expressed as a build order | Accepted | Continuous |

### 2.1 Management decisions (2026-12-11)

The written management answers are recorded in [MANAGEMENT_DECISIONS](./MANAGEMENT_DECISIONS.md) as
`MD-01…MD-10` (`MD-08`–`MD-10` added 2026-12-14). They are business decisions, not ADRs: `ADR-045` remains the tenancy architecture, and `MD-01`
confirms its scope — a dealership is the tenant, its branches are sites, customers are shared across the sites of
one dealership and isolated across tenants. `MD-02…MD-07` cover the Controller and Receptionist roles, customer
visibility versus lead ownership, assignment modes, and the open 48-hour review. Do not read an `MD-` entry as an
`ADR`; they are indexed separately so neither ID family drifts.

## 3. ADR details

### ADR-001 — Modular monolith over microservices

**Context.** Cargem needs an inventory system for 5–30 staff and 1–10k vehicles. The critical operation — recording a sale — must atomically write a sale row, change vehicle status, close a reservation, append history and audit.

**Decision.** One Spring Boot deployable, one PostgreSQL database, modules enforced by package boundaries and Spring Modulith/ArchUnit.

**Alternatives.** Microservices per domain (inventory, sales, procurement): rejected because the sale transaction would need a saga, the team is small, and there is no independent scaling pressure. A frontend/backend split into separate services: rejected as the SPA is static and already separable.

**Consequences.** Local ACID transactions; simple operations and debugging. Module discipline must be actively enforced, or the monolith degrades into a ball of mud — hence `verify()` and ArchUnit in CI. Future extraction of reporting or a public feed remains feasible.

### ADR-002 — Server-side sessions over JWT

**Context.** Internal staff application, same-origin SPA behind one reverse proxy, single application instance.

**Decision.** Spring Session JDBC, `__Host-` prefixed HttpOnly cookie, CSRF cookie+header, 30 min idle / 8 h absolute, delete-by-principal on privilege change.

**Alternatives.** JWT access + refresh: rejected because instant revocation requires a denylist (reintroducing server state), token storage in the browser is a bigger XSS prize, and there is no third-party API consumer. OAuth2/OIDC with an external IdP: rejected for MVP cost and no SSO requirement (revisit if Microsoft 365 SSO becomes desirable).

**Consequences.** Immediate revocation, small client attack surface, simple mental model. Horizontal scaling beyond one app instance needs a shared session store, which Spring Session JDBC already provides.

### ADR-003 — React SPA over server-rendered frontend

**Decision.** Vite + React 18 + TypeScript, static bundle served by Caddy.

**Alternatives.** Next.js SSR: rejected because there is no SEO or public surface, and SSR adds a Node runtime and a second render path for no benefit. Thymeleaf server-rendered pages: rejected for a materially worse interactive table/dashboard experience.

**Consequences.** Clear API boundary and independent frontend builds. Requires disciplined auth handling and a first-class loading/error UX.

### ADR-004 — Spring Boot 3.5 / Java 21 / Gradle Kotlin DSL

**Decision.** Spring Boot 3.5 on Java 21 LTS with Gradle Kotlin DSL and Spring Modulith. (3.5.16 since 2026-12-31, `ADR-166`.)

**Alternatives.** Maven (acceptable, but Kotlin DSL gives type-checked multi-module config); Node/NestJS backend (would unify the language but lose Spring Security's mature, well-understood authorization and session tooling).

**Consequences.** Strong typing, virtual threads available, mature ecosystem. Java 21 is the LTS baseline for the project's life.

### ADR-005 — PostgreSQL 16 with Flyway

**Context.** Need `citext` for case-insensitive email, `pg_trgm` for VRM/VIN search, partial unique indexes for "one live sale", JSONB for audit diffs.

**Decision.** PostgreSQL 16, Flyway versioned migrations, no ORM schema generation.

**Alternatives.** MySQL/MariaDB: weaker partial-index and trigram support. Hibernate `ddl-auto=update`: rejected outright — migrations must be reviewable, ordered and auditable.

**Consequences.** Strong constraint support for correctness rules. Operational burden of running Postgres is small; it is standard on a VPS.

### ADR-006 — Single VPS with Docker Compose and Caddy

**Decision.** One Ubuntu VPS, Docker Compose (Caddy, backend, frontend, Postgres), Caddy for TLS and static hosting.

**Alternatives.** Managed PaaS (Railway/Render): less control over backups and migration ordering; AWS ECS/RDS: far more infrastructure than an MVP justifies; Kubernetes: rejected as over-engineering.

**Consequences.** Cheapest and simplest to operate; single point of failure accepted (AR-03, RISK-007) with backups and a 4-hour RTO. Scaling later means moving Postgres to a managed instance and the app to a second host — the architecture permits this without code change.

### ADR-007 — Local volume file storage behind an interface

**Status: Superseded by ADR-031.**

**Decision.** `FileStorage` interface, `LocalVolumeFileStorage` in MVP, files outside the web root, served only by Spring with permission checks.

**Alternatives.** S3/R2 from day one: adds credentials, network dependency and signed-URL design before volume justifies it. Serving files directly from Caddy: rejected — it bypasses authorization and auditing entirely, which is the single most serious data-exposure risk in the system (RISK-001).

**Consequences.** Simple, auditable file access, no external dependency. A migration to object storage touches one implementation class plus a one-off copy job.

### ADR-008 — GBP-only, BigDecimal money, VAT as metadata

**Status: Superseded by ADR-030.** The money representation (GBP, `NUMERIC(12,2)`, decimal strings)
still holds; the "VAT as metadata only" boundary does not.

**Decision.** All money `NUMERIC(12,2)` / `BigDecimal` scale 2 with HALF_UP, serialised as decimal strings. VAT recorded as `vat_flag`/`vat_scheme` only; no VAT calculations, no invoices.

**Alternatives.** Multi-currency: no requirement, and it would infect every price, report and comparison. Floating point: rejected, rounding errors in margin are unacceptable. Full UK margin-scheme VAT engine: legally sensitive, needs accountant sign-off, and belongs with the invoicing system (OD-002).

**Consequences.** Correct arithmetic and a clear boundary. If invoicing is ever brought in-house, VAT logic is added in one module with a dedicated ADR.

### ADR-009 — Stored lifecycle status on `vehicles`

**Context.** Commercial state (reserved, sold, delivered) could be derived from reservation/sale rows instead of stored.

**Decision.** Store all 16 statuses on `vehicles.status`, but permit writes only through transition and commercial commands, with DB checks tying `archived_at`, `previous_status`, `resume_status`, `sold_at` and `delivered_at` to the status.

**Alternatives.** Fully derived commercial state: rejected because inventory filtering, sorting and pagination by status are the most common queries, and a derived-status query would need joins plus a `CASE` on every list request. Storing duplicates without command-only writes: rejected — that is how drift happens.

**Consequences.** Fast indexed queries and a single readable field, at the cost of needing guard tests and a nightly consistency check (RISK-004). `resume_status` exists precisely so reservation release restores the correct sellable state.

### ADR-010 — No row-level data scoping in MVP; field gating instead

**Status: Superseded by ADR-045.** Multi-tenancy makes tenant-level row scoping mandatory. The reasoning
below was correct for a single-dealership product; the product is now multi-tenant.

**Context.** The initial brief suggested a `data_scope` concept (ALL/SELLABLE/OWN).

**Decision.** All staff may read all non-archived vehicles. Confidentiality is enforced field-by-field (`view_cost`, `view_profit`, `minSellingPrice`, restricted documents, customers).

**Alternatives.** Role-level data scopes: rejected because a user with several roles creates an ambiguous union/intersection question, `OWN` had no owner column on purchases or sales, and a single-site dealership has no legitimate need to hide stock from staff. Implementing it would add complexity to every query for no business benefit.

**Consequences.** Simpler queries and clearer tests. If a multi-site or commission-based model arrives, scoping is a deliberate, separately tested feature (OD-007).

### ADR-011 — No materialised views; indexed queries plus 60 s cache

**Context.** Dashboard aggregates could be materialised.

**Decision.** Plain indexed queries against `v_*` views, with Caffeine caching for 60 s on KPI payloads.

**Alternatives.** Materialised views with `REFRESH CONCURRENTLY`: rejected for MVP because it adds staleness, a refresh scheduler, unique-index requirements and lock risk for a dataset where every aggregate runs in single-digit milliseconds at 10k rows.

**Consequences.** Real-time correct numbers; a cache lag of at most 60 s surfaced as `asOf`. Revisit if a query exceeds ~1 s in production.

### ADR-012 — No message broker or durable outbox

**Status: Superseded by ADR-032.** Real external consumers now exist, so a durable outbox is justified.

**Decision.** Synchronous domain commands; after-commit listeners for email, notifications and cache eviction. No RabbitMQ/Kafka, no transactional outbox table.

**Alternatives.** Outbox + worker: rejected because nothing consumes events in MVP; an unconsumed outbox is pure overhead and unbounded growth. Spring Modulith events are used in-process for structure, not persistence.

**Consequences.** One less moving part and fewer failure modes. When CRM/WhatsApp/Auto Trader integrations arrive, an outbox is introduced together with its first consumer, as a separate ADR.

### ADR-013 — Archive instead of delete for vehicles

**Decision.** No `inventory.delete` permission. Archive is the normal end state; hard delete exists only for DRAFT vehicles with no financial or document rows.

**Alternatives.** Soft-delete everywhere with a `deleted` filter: rejected because it makes every query carry lifecycle semantics and encourages data to disappear. Hard delete: rejected for financial and audit integrity.

**Consequences.** Historical reporting stays correct; stock histories remain auditable. Archived vehicles remain visible through an explicit filter and are excluded from operational lists.

### ADR-014 — Code-managed permission catalog (31 codes)

**Status: Superseded by ADR-042.** The fixed 31-code, read-only catalog is replaced by a
metadata-defined capability set with runtime-editable grants.

**Context.** The planning draft proposed 37 granular codes including `inventory.delete`, `inventory.export` and `permissions.manage`.

**Decision.** 31 codes, seeded by migration and reconciled at startup; the catalog is read-only via API; no runtime permission creation; `inventory.export` folded into `reports.export`; `inventory.delete` removed with archive instead; `permissions.manage` removed because runtime permission creation is an escalation vector.

**Alternatives.** Editable permissions: rejected for the escalation risk and the confusion of dangling codes. Fewer, coarser codes: rejected because cost visibility, pricing and approval genuinely separate roles.

**Consequences.** Stable contract between docs, seed data and tests. Adding a capability means a migration plus documentation, which is an acceptable, reviewable cost.

### ADR-015 — No saved filters in MVP

**Decision.** Filters live in the URL. No persistence of named filter sets.

**Alternatives.** A `saved_filters` table with CRUD: deferred — no proven demand, and URL state covers sharing.

**Consequences.** One less table, endpoint and test suite. Revisit after UAT feedback.

### ADR-016 — One `stored_files` table with typed link tables

**Context.** The draft had separate `vehicle_images` and `vehicle_documents` tables plus a `stored_files` table.

**Decision.** `stored_files` holds blob metadata once; `vehicle_files` and `purchase_files` link it with `kind`, `category`, `visibility`, ordering and primary flags.

**Alternatives.** Duplicated blob columns in each domain table: rejected — two upload pipelines, two validation paths, two audit implementations that inevitably diverge.

**Consequences.** One upload/download implementation. Image-specific attributes (`width`, `height`, `thumbnail_key`) live on `stored_files` and are null for PDFs.

### ADR-017 — `customers` as a first-class minimal entity

**Context.** The draft had reservations and sales without a buyer entity.

**Decision.** Minimal `customers` table (individual/trade, contact, address, optional licence, consent) owned by the `sales` module, with `customers.view/manage` permissions.

**Alternatives.** Free-text buyer name on the sale: rejected — you cannot reserve "for a customer" without a customer, cannot report repeat buyers, and cannot honour a data-subject request reliably.

**Consequences.** Personal data enters scope: classification, retention and access controls documented in SECURITY_DESIGN §11.

### ADR-018 — Purchase header + lines; landed cost derived and snapshotted

**Decision.** `vehicle_purchases` is a header; `vehicle_purchase_lines` link vehicles with amounts. All money flows through `vehicle_costs`, which is the single ledger. Landed cost is derived by query and snapshotted into a sale at creation.

**Alternatives.** A `purchase_price` column on `vehicles`: rejected as a second source of truth that drifts from the invoice. Prep cost posted manually: rejected — it double-posts and breaks margin.

**Consequences.** `UNIQUE (source_type, source_id)` guarantees idempotent cost posting. One-vs-many invoices are both representable. Landed cost is one join away and never stale.

### ADR-019 — Read-only views as the dashboard/reporting boundary

**Decision.** `dashboard` and `reporting` query named `v_*` views with read-only SQL instead of importing other modules' internals.

**Alternatives.** Duplicate the domain logic in the reporting module: rejected — two definitions of days-in-stock guarantee two different numbers. Cross-module imports: rejected by module verification and creates coupling.

**Consequences.** A deliberate, documented exception to strict module isolation, enforced by ArchUnit rules that forbid internal imports and writes. Views must be reviewed like schema changes.

### ADR-020 — UUID public identifiers, BIGINT internal keys

**Decision.** BIGINT identity primary keys; `public_id UUID` for API resources.

**Alternatives.** UUID primary keys: rejected for index size and random insert patterns. Sequential ids in URLs: rejected — they support enumeration and, combined with any missing check, IDOR.

**Consequences.** Compact indexes and non-enumerable URLs. Note that sequential ids remain for users, roles and notifications, where the permission check is the control, not the identifier.

### ADR-021 — Caffeine in-process caching, no Redis

**Decision.** Caffeine caches for dashboard, settings, permission catalog and security version.

**Alternatives.** Redis: rejected — one instance, small working set, and an extra service to operate and secure.

**Consequences.** Cache is lost on restart (harmless), and a future second instance needs a distributed cache for correctness of the security-version cache, though the DB remains authoritative.

### ADR-022 — Testcontainers PostgreSQL instead of H2

**Decision.** Integration tests run against PostgreSQL 16 via Testcontainers.

**Alternatives.** H2 in PostgreSQL mode: rejected — it cannot faithfully reproduce partial unique indexes, `citext`, `pg_trgm` or row-locking behaviour, which are exactly the mechanisms under test.

**Consequences.** Slower CI (~5 min for the container) and Docker required on the runner; correctness is worth it.

### ADR-023 — Single `vehicle_files` table for images and documents

**Decision.** One link table with `kind` discriminating `IMAGE` from `DOCUMENT`.

**Alternatives.** Two link tables: rejected for the same reason as ADR-016 — the >=3 images publication guard, visibility rules and audit would be implemented twice.

**Consequences.** Partial unique index for one primary image per vehicle; a discriminator check ties category to kind.

### ADR-024 — Reservation/sale commands own their status transitions

**Decision.** `POST /reservations` and `POST /sales` perform the status change; the generic transition endpoint refuses `RESERVED` and `SOLD` targets.

**Alternatives.** Client calls transition then creates the sale: rejected — a two-call flow permits a sold vehicle without a sale, or two sales for one vehicle. This was the single most important correction in the design review.

**Consequences.** Atomicity and the partial unique indexes combine to make double sale impossible. The transition matrix documents the commercial edges as "via sales command" (TR-014…TR-018, TR-021).

### ADR-025 — Trunk-based development with protected `main`

**Decision.** Short-lived branches, squash merge, one approval, required checks, no direct pushes.

**Alternatives.** GitFlow with long-lived `develop`/`release`: rejected for a small team deploying continuously; it adds merge overhead and delays feedback.

**Consequences.** Fast integration, small reviews. Requires feature flags for incomplete work rather than long branches (none needed in MVP beyond route gating).

### ADR-026 — Forward-only migrations with expand/migrate/contract

**Decision.** Flyway, never edit an applied migration, additive deploy-compatible migrations, destructive changes in a later release.

**Alternatives.** Auto-DDL: rejected. Down-migrations in production: rejected — down scripts are rarely correct and destroy data.

**Consequences.** Rollback is image-based. A bad migration is fixed forward; restoring from backup is an incident-level action.

### ADR-027 — No MFA in MVP

**Decision.** Username/password with strong policy, lockout, throttling, short sessions, single admin session, and IP/VPN restriction for admin and cost-bearing views in production. MFA deferred.

**Alternatives.** TOTP now: adds enrolment, recovery codes, reset procedure and support burden; not required for MVP acceptance. A mail OTP: weaker than TOTP and adds a dependency on email deliverability at login.

**Consequences.** Accepted risk AR-01/RISK-006 with compensating controls; reviewed post-MVP (OD-001). This is a conscious decision, not an oversight.

### ADR-028 — No automated retention purge in MVP

**Decision.** Retention periods are documented and enforced operationally (manual), with no scheduled deletion.

**Alternatives.** Automated purge jobs: rejected for MVP because deleting financial evidence is irreversible and the retention schedule needs accountant/legal sign-off (OD-006).

**Consequences.** Data grows; storage is cheap and volumes are small. Manual purges are logged in the runbook and audited.

### ADR-029 — Replatform of the legacy FileMaker system

**Context.** The planning set assumed Cargem had no inventory system. It runs a live FileMaker Pro 12
dealership system with ~286,000 vehicle records, a 209-field core table and per-field change logging.

**Decision.** The programme is a **replatform plus scope expansion**: reproduce the legacy capability,
then extend it with CRM, leads, AI, integrations and a reduced HR set. The legacy system is the
functional baseline ([LEGACY_SYSTEM_ANALYSIS](../legacy/LEGACY_SYSTEM_ANALYSIS.md)) and runs in
parallel until parity is signed off.

**Alternatives.** Greenfield ignoring the legacy data: rejected, it would discard ~286,000 records and
the client's operating knowledge. Extending FileMaker: rejected, it is the cause of the denormalised
model, the remote slowness and the absence of source control.

**Consequences.** Migration and parity become first-class workstreams; every legacy capability gets a
`PAR-` row.

### ADR-030 — VAT-aware profit model by stock scheme

**Context.** Profit depends on how a vehicle was bought. Margin-scheme stock is bought without
reclaimable VAT; standard-rated stock is bought with VAT. The two have different arithmetic.

**Decision.** Every vehicle carries a `stock_scheme` (`MARGIN`, `STANDARD`, `EXEMPT`). Profit, VAT and
landed cost are computed per scheme by the formulas owned by
[VAT_AND_MARGIN_MODEL](../product/VAT_AND_MARGIN_MODEL.md); the rate is a configurable setting, never a
literal; sales freeze snapshots at creation. This **supersedes ADR-008**'s "VAT as metadata only".

**Alternatives.** Treating VAT as metadata: rejected, it cannot produce the two different profit
figures the client relies on. Hard-coding the rate: rejected, it changes by statute.

**Consequences.** One computed view governs every margin figure, so dashboard, deal and export agree.

### ADR-031 — Object storage behind a provider-independent interface

**Decision.** Replace local-volume-only storage with a `FileStorage` abstraction whose production
implementation is S3-compatible and configured entirely by environment variables; the local volume
remains the development implementation. Downloads stay proxied and audited. **Supersedes ADR-007.**

**Alternatives.** Keep local volume: rejected, it does not survive the 11.5 GB document volume or a
future second host. Commit to a specific vendor: rejected, the deployment plan is not approved.

### ADR-032 — Integration gateway with durable outbox

**Decision.** A durable outbox plus an adapter gateway, because real external consumers now exist
(listings, identity checks, SMS, auctions, finance). Each provider adapter has idempotency keys, retry
and rate limiting, and a visible sync status. **Supersedes ADR-012.**

**Alternatives.** Synchronous best-effort calls: rejected, a failed listing push silently loses a sale
opportunity.

### ADR-033 — pgvector with hybrid search, no separate vector database

**Decision.** Store embeddings in the existing PostgreSQL using `pgvector`, and combine vector
similarity with full-text search. No separate vector store.

**Alternatives.** A dedicated vector database: rejected as another service to run for a dataset that
already fits in PostgreSQL.

### ADR-034 — AI provider behind a port with PII governance

**Decision.** LLM and embedding calls go through an `AiPort` whose provider is selected by
environment configuration. No customer personal data is sent to a third party without a recorded
data-protection assessment. AI output is **suggest-only** and never auto-commits a business change.

### ADR-036 — Remote-first performance budgets

**Decision.** Latency budgets (list, detail, history, search) are NFRs measured from a **remote**
client at large-data volume, not from localhost. Every list query is paged and indexed, and its
execution plan is checked in CI.

**Consequences.** The legacy slowness cannot recur by construction.

### ADR-037 — Legacy migration and parallel-run cutover strategy

**Decision.** Extract, cleanse and reconcile legacy data behind a harness before building dependent
features; run the new and legacy systems in parallel; cut over only after a signed parity acceptance,
with a rehearsed rollback.

### ADR-038 — Payroll deferred; boundary reserved

**Decision.** This phase delivers employees, rota, holidays and absence only. Payroll (payslips,
PAYE/NI, pension, RTI) is deferred to post-cutover, with the `payroll` module boundary reserved and
empty. Statutory rates, when built, are configuration, not code.

### ADR-039 — Metadata-driven module kit

**Context.** One to two developers cannot hand-build ~17 modules in 16 weeks.

**Decision.** Define each entity once as metadata (fields, types, permissions, gates, workflow). A
generic controller and query service generate list, detail, create/edit, pagination and validation;
a generic UI renders tables, forms and history from the same descriptor. Custom services are written
only for genuine business rules (VAT, lifecycle, payroll, AI).

**Alternatives.** Conventional per-module CRUD: rejected as infeasible at this scale. A full
low-code platform: rejected as an unproven dependency for the core.

**Consequences.** New fields and modules cost configuration, not new CRUD surface — which is also why
the architecture stays flexible to the client's changing features.

### ADR-040 — Field-level indexed `change_log`

**Context.** The legacy system logged every field change; the client wants to see those changes fast.
Audit `changes` stored only as JSONB summarises an event but cannot answer "everyone who changed this
field" quickly.

**Decision.** Keep `audit_logs` append-only for events, and add a `change_log` table storing one row
per field change, indexed for both per-record and per-field queries. One shared recorder writes both,
with a single redaction allow-list. **Supersedes ADR-035.**

**Consequences.** Per-record history and cross-record search both stay fast at hundreds of thousands
of rows.

### ADR-041 — Mobile is a known future consumer; contract-first now

**Context.** The client will add mobile apps later. The web app uses cookie sessions, which a native
client cannot use.

**Decision.** Keep cookie sessions for the web now, but design the API contract for mobile today:
resource-oriented, versioned, cursor-paginated, idempotent, field-gated server-side and error-stable.
Reserve a bearer-token auth path in the specification as an unimplemented placeholder. This amends
ADR-002's premise (it assumed no third-party client) without changing its web decision.

**Consequences.** The future mobile app is a new client, not an auth or API rewrite. Token issuance,
refresh and device management are a later ADR.

### ADR-042 — Runtime-editable privilege sets

**Context.** The client requires an administrator to control every module, action, menu and field per
role, using FileMaker-style privilege sets (~28 named sets). ADR-014 made the catalog fixed and
read-only.

**Decision.** Capabilities (modules and their actions) are defined in metadata; **grants are stored in
the database and editable at runtime** from the admin panel, as a module × action matrix plus menu
visibility. All 28 named privilege sets are seeded as editable. **Supersedes ADR-014.** Protections
remain: the system set is immutable, an actor cannot grant beyond their own access, the last
administrator cannot be removed, and every grant change is audited.

**Alternatives.** Keep the fixed catalog: rejected, it cannot meet the requirement. Fully free-form
permissions: rejected, a typo would silently deny or silently permit.

**Consequences.** The admin panel is now a security surface and needs its own tests; the authorization
matrix suite is generated from the 28 sets.

### ADR-043 — Server-driven menu and landing page

**Decision.** `GET /me` returns the resolved privilege matrix and the visible menu tree, and the SPA
renders navigation from it. Each privilege set can set a landing route. Hiding a menu item is a
usability measure only; the API independently refuses.

### ADR-044 — Per-milestone browser demo and test guide as a delivery gate

**Decision.** A milestone is not complete until it runs from a clean checkout, seeds demo data, is
demonstrable in a browser, and ships a written test guide whose key outcomes are asserted by a verify
script. Large-data speed is demonstrated at the demo scale.

**Consequences.** Review is empirical, and regressions in speed or access control surface at the
milestone boundary rather than at release.

### ADR-045 — Multi-tenancy by shared schema with `tenant_id` and Row-Level Security

**Context.** The platform must serve multiple independent dealerships (tenants) with complete data
isolation, and the client has confirmed shared schema with RLS. `ADR-010` had explicitly decided *against*
row-level scoping on the grounds that a single-site dealership had no need to hide stock; multi-tenancy
makes scoping mandatory.

**Decision.** One database, one schema. Every business table carries `tenant_id NOT NULL`. PostgreSQL
Row-Level Security policies keyed to a per-request session variable, with `FORCE ROW LEVEL SECURITY` so the
application role cannot bypass them. The application layer refuses to build a query without a tenant
context. **Supersedes ADR-010.**

**Alternatives.** Schema per tenant: rejected for migration and reporting complexity at this team size.
Database per tenant: rejected as the highest operational cost for a single-VPS deployment. No isolation:
rejected outright — a cross-tenant leak would end the product.

**Consequences.** One migration path and straightforward consolidation within a tenant. RLS provides defence
in depth against an application bug. The isolation test suite becomes a release gate, and every new table
must be tenant-scoped by review rule.

### ADR-046 — Platform → Tenant → Site → Location area

**Context.** Cargem already has four physical sites, held today as `stock_locations` rows. The business
needs sites as managed entities — a manager, staff, reporting, a transfer endpoint — while the yard map
needs finer areas.

**Decision.** Four levels. A **site** is an organisational unit; a **location area** is a physical spot
within it. Sites are data, created and deactivated without code change. Cargem's Rainham, Beckton, Canning
Town and Thames are **seed records, never hard-coded values.**

**Alternatives.** Keep sites as `stock_locations`: rejected — a site needs staff, permissions and reporting
that a yard area does not. Hard-code the four: rejected explicitly in the brief.

**Consequences.** The existing seeded yard areas remain and become areas within a site; nothing is deleted.
A fifth site is a data entry, not a release.

### ADR-047 — Module catalogue with tenant entitlements; modules are not configured per site

**Context.** Dealerships subscribe to different modules. The brief's first draft suggested site-level module
enablement; the client then confirmed **modules are present at every site**, with restrictions applied by
role and permission.

**Decision.** Two levels of configuration: a platform-managed **module catalogue**, and a per-tenant
**entitlement**. There is **no site-level module table**. Reachability is `offered ∧ entitled ∧ permitted`,
and the third term is the existing privilege model (`ADR-042`, `ADR-048`). Site never gates a module.

**Alternatives.** Three levels including per-site enablement: **considered and withdrawn** — it adds a table
and a second place to misconfigure, and its outcome is achievable through permissions, which are already
mandatory on every endpoint. Hard-coded per-module availability: rejected by the brief.

**Consequences.** One fewer concept, fewer joins per capability check, and the restriction lands where it is
enforceable — on the actor. The trade-off, accepted: a manager could be granted workshop capabilities at a
sales-only site; that becomes a permission decision the dealership owns rather than a structural
impossibility.

### ADR-048 — Tenant- and site-scoped authorisation

**Context.** `ADR-042` made privilege sets runtime-editable but assumed one dealership. Grants must now be
scoped, and site membership must constrain which records a user acts on.

**Decision.** Grants carry `tenant_id`, and site scope is expressed through explicit `user_sites` membership
rather than a per-grant site column. A user may hold a **different privilege set per site**. Effective access
is the intersection of dealership grants and site membership. Extends `ADR-042`; does not replace it.

**Alternatives.** A `site_id` on every grant: rejected as combinatorial — a manager covering four sites would
need four grant rows per capability. Role-per-user only: rejected because a workshop manager should not carry
workshop permissions at a site with no workshop.

**Consequences.** Membership is the site control and permissions are the capability control; both are
explicit and auditable. A user with no site assignment needs an explicit reason in review.

### ADR-049 — Legal entity and financial ownership separate from operational site

**Context.** A vehicle can be owned by one entity, stored at one site, repaired at another and sold through a
third. Cargem has one entity and one VAT registration today; the brief warns against assuming that stays true.

**Decision.** `legal_entities` and `vat_registrations` exist per tenant. Purchases and sales record the
**owning entity**; sites record **operational location**. Moving a vehicle between sites never changes
ownership. Build the columns, the reference data and the reporting dimension now; do **not** build
inter-entity transfers, entity ledgers or consolidation eliminations.

**Alternatives.** Assume single entity: rejected — the brief forbids assuming it, and the retrofit cost is
asymmetric. Build full multi-entity accounting: rejected as speculative for a case that does not exist.

**Consequences.** Inter-site movement has no accounting consequence, which is what makes the physical
operation possible. Adding a second entity later is data plus reporting, not a schema change.

### ADR-050 — Vehicle transfer is a first-class movement, never a duplicate

**Context.** Vehicles move between sites constantly. The brief is explicit that a transfer must not create a
duplicate vehicle or purchase, and that identity and stock history must survive.

**Decision.** A `vehicle_transfers` record captures request, approval, collection and receipt. It changes
`current_site_id` and appends movement history. It **never** creates a vehicle, purchase or sale. Extends the
existing job-based logistics model: a transfer is the decision that produces one or more jobs.

**Alternatives.** Treat a transfer as a new stock record per site: rejected — it destroys history and
double-counts capital. Rely on movement records alone: rejected, because approval and receipt are distinct
business steps with different actors.

**Consequences.** One vehicle row, one purchase, many movements. Transfer states are auditable and reportable
by route, which exposes where cars queue.

### ADR-051 — Platform support access is explicit, time-boxed and audited

> **Under question 2026-12-28 (`MD-22`, `C-3`):** the user wants a System Admin to move between dealerships. This decision
> stands until that conflict is answered.

**Context.** The brief states the platform administrator must **not** automatically have unrestricted access
to dealership financial or operational data, and that any support access must be controlled and audited.

**Decision.** Platform administrators have **no standing access** to tenant business tables through the
product. Support access is a recorded grant: tenant, actor, reason, scope, expiry — default 60 minutes,
read-only by default, write requiring a second approval. Every grant and use emits an audit event, and the
tenant administrator can see active grants against their dealership.

**Alternatives.** Standing platform access with audit only: rejected — a vendor who can read margins, customer
lists and salaries without a trace will not be trusted by a dealer who thinks about it. No platform access at
all: rejected — support becomes impossible.

**Consequences.** One additional table and an authorisation path. The commercial benefit is that the support
feature is defensible rather than a backdoor.

### ADR-052 — Booking kinds: viewing does not hold the car, reservation does

**Context.** `M-BOOKING` initially modelled every booking as taking £99 and reserving the vehicle, reusing the
single-active-reservation guard. The client then confirmed that **a car may be booked for viewing by several
customers at once**, which contradicts a single hold per booking.

**Decision.** Two booking kinds. A **viewing appointment** takes no hold and never blocks another viewing. A
**reservation booking** (deposit taken) holds the vehicle and remains subject to one active reservation per
car. `BOOK-R-1/3` apply to the reservation kind only.

**Alternatives.** One hold for every booking: rejected — it would make a car unsellable while three customers
each hold a viewing slot. No hold ever: rejected — a deposit must protect the buyer who paid it.

**Consequences.** Many viewings per car, at most one active reservation. The existing partial unique index
keeps its guarantee. `M-BOOKING` is amended rather than left contradicting `M-CRM`.

### ADR-053 — Lead routing weighted by source

**Context.** The client observed that conversion differs sharply by channel — roughly 5 in 10 for AutoTrader
against 1 in 10 for eBay — and asked that round-robin operate per source rather than globally.

**Decision.** Each lead source carries an editable **weight**. Routing is round-robin **within a weight band**,
so high-value leads are not queued behind low-value ones. A manager may redistribute manually, with a reason
recorded.

**Alternatives.** One global round-robin: rejected — it treats a 50% lead the same as a 10% lead and wastes
the expensive channel. Weighting the individual lead by its remarks: rejected as unmeasurable, because a
remark is free text (`OD-CRM-2` covers the manual-lead case).

**Consequences.** Marketing spend becomes measurable per channel. The weights are configuration, so they can
be tuned as real conversion data arrives.

### ADR-054 — AI conversation insight is advisory only

**Context.** The client asked to store all conversations and use AI to judge whether a conversation can lead
to a confirmed sale, and to summarise it.

**Decision.** AI produces a **summary** and a **conversion likelihood** as suggestions with reasoning. It never
changes lead status, routing or price. The insight is permission-gated separately because conversations carry
personal data, and raw content is never used to train a model without a recorded decision.

**Alternatives.** Let the score drive assignment: rejected — an unaccountable heuristic would silently decide
who receives the best leads. No AI at all: rejected — summarisation genuinely saves a manager time.

**Consequences.** The signal is useful without becoming an invisible rule. This extends `ADR-034` (AI behind a
port, suggest-only) to the sales channel.

### ADR-055 — Multiple reservations per vehicle, one primary holder

**Context.** The delivered schema allowed exactly one active reservation per vehicle, enforced by
`ux_reservation_active_vehicle`. The client requires several customers to be able to hold a deposit on the
same car — a wife, a husband and a third party may each reserve it. At the same time the guarantee that
index protects — *two customers must never both be told they have the car* — is a real business need.

**Decision.** A reservation carries `hold_rank`: `PRIMARY` or `SECONDARY`. The unique index is narrowed to
`(vehicle_id) WHERE hold_rank = 'PRIMARY' AND status = 'ACTIVE'`. Any number of secondary reservations may
exist. Only the primary reservation drives the vehicle's `RESERVED` status and `resume_status`; a secondary
expiring never releases the car. This **supersedes the constraint** in ERD §6.2, not the reservation design.

**Alternatives.** Drop the unique index entirely: rejected — it removes the only database-level guarantee
against double-selling. Keep one reservation and allow "additional interested parties": rejected — each
customer pays a deposit, and a note is not a place to hold money.

**Consequences.** The double-selling guard survives at the database level. A sold vehicle may produce
several refunds at once, which is why the refund module is part of the same package. The migration is
forward-only and becomes one-way once a second reservation exists — see `04` §3.3.

### ADR-056 — Customer identity is internal; contacts are identifiers, related people are linked

**Context.** Customer records were keyed on `phone` and `email` columns. Two salespeople can therefore create
two profiles for one person, or one profile for a married couple. The client requires a permanent internal
ID, multiple phones and emails, and separate-but-related profiles.

**Decision.** `customers.public_id` is the identity and is never derived from contact data. Contact values
move to `customer_contacts`, each value unique per tenant across all customers, with a normalised column
indexed for keystroke duplicate detection. Related individuals are separate customer rows joined by
`customer_relations`, never merged. A merge exists as an explicit, audited operation.

**Alternatives.** Keep contacts as columns: rejected — duplicates cannot be detected reliably and merged
records lose history. One account with many contacts for a household: rejected — it merges two legal
persons, making consent and refunds ambiguous (`BD-005`).

**Consequences.** Duplicate detection becomes a fast indexed lookup rather than a search. Staff take one
extra action to link a spouse, which the UI makes a single step. The legacy one-phone/one-email records
import cleanly as primary contacts.

### ADR-057 — Two native mobile apps consuming the same public API

**Context.** The client wants Android and iOS apps for drivers (see jobs, run them) and for workshop staff
(tasks and parts readiness). `ADR-041` had already prepared a mobile contract but deferred the client itself.

**Decision.** **Two** native apps — *Cargem Driver* and *Cargem Workshop* — each consuming the **same public
API** as the web app. No mobile-only endpoint. No separate mobile permission: a capability is a capability.
The driver app works offline with queued, idempotent events; the workshop app requires connectivity.

**Alternatives.** One app with role-based hiding: rejected — a driver's app would carry location permissions
and code it does not need, and a shared workshop tablet would expose a driver's job list. A
React-Native-from-one-codebase build: not rejected, but recorded as an implementation choice, not an
architectural one — two app *identities* remain regardless of build tooling. A mobile web app only: rejected
because background location and reliable offline queueing are exactly what a browser is worst at.

**Consequences.** Two store listings, two release pipelines and two sets of credentials. In exchange the
workshop app never requests location, which is the only reason a shared tablet is acceptable, and the driver
app can be engineered for a phone in a pocket.

### ADR-058 — Business deadlines create jobs automatically

**Context.** The client described obligations that today live in memory: a viewing tomorrow means the car must
be at Rainham today; a parts gate opening means the car must reach the workshop. Both are movement
obligations that nobody records.

**Decision.** A business event that creates a movement obligation **creates a job**. The existing job model is
reused — one car, delivery or pickup, optional driver — with `trigger_kind`, a derived `due_at`, and a
human-readable reason. At most one **open** job exists per vehicle per destination per trigger kind, enforced
by a partial unique index. A second trigger updates the existing job rather than adding another.

**Alternatives.** Let a controller create jobs manually: rejected — it is the current failure, and the
obligation is already known to the system. Create a separate `movement_requests` table: rejected — the job
model already carries a vehicle, sites, driver and status; a second concept would diverge.

**Consequences.** Jobs appear that nobody asked for, which is the point — but it means de-duplication and
escalation are essential, not optional. A driver who receives three jobs for one car will stop trusting the
list. The unique index is the guarantee; the application logic is the convenience.

### ADR-059 — Metrics defined once, server-side, drillable

**Context.** The client asked for an admin board: washes this month, cash position, Due-In list, cars sold and
their value, "and all other important metrics".

**Decision.** Every metric has **one written definition** in `M-METRICS`, is computed **server-side**, is
**drillable** to the rows behind it, and states its period and as-at time. Missing permission means the
metric is **absent**, not null. Historical aggregates are materialised nightly; today's figures are live.

**Alternatives.** Compute in the browser from list endpoints: rejected — two screens would disagree the moment
one changes. Let each screen define its own figure: rejected — this is precisely how "cars sold" becomes three
different numbers. A single cached dashboard: rejected — a stale figure presented as current is worse than a
slow one.

**Consequences.** Gross profit must come from the VAT model rather than a subtraction, which is a real
constraint on implementers. The cash figure is labelled as *recorded in the system* until `OD-MET-1`
decides otherwise, because the platform does not hold the bank balance.

### ADR-060 — The invoice is issued only when the balance due is zero

**Context.** The client stated: *"both cash and bank transfer will be used, also PX balance will be deducted,
any discount will be deducted, the £99 for reservation if have will also be deducted from the final price.
And until the due become 0 the invoice will not be created."*

This reverses the usual order. Most dealerships invoice on agreement and collect afterwards; Cargem collects
first and invoices when settled.

**Decision.** A deal carries a **balance due** built from a fixed stack — vehicle price, plus charges, less
part-exchange balance, less discount, less any reservation deposit already taken — then less payments
received. The invoice command **refuses** while the balance is greater than zero, with
`422 BALANCE_OUTSTANDING` naming the amount. An overpayment does **not** block issue; it is surfaced for
resolution. The invoice records the payment transactions that settled it and carries an explicit **tax point
date**.

**Alternatives.** Invoice on agreement with a payment-due date: rejected — it is not what the business does,
and a system that fights the process gets worked around. Allow an invoice with a manager override: rejected
because it makes the gate advisory, and the client was explicit that it is not.

**Consequences.** The tax point moves to the date of final payment rather than the date of sale, which is why
the tax point is stored explicitly and `OD-PAY-1` requires the accountant's confirmation. A car can sit
`sold but not invoiced` while a balance is outstanding, so that state needs its own worklist or cars will
quietly accumulate in it.

### ADR-061 — Milestone identifiers are permanent; priority is expressed as a build order

**Context.** On 2026-12-05 the client asked that the programme start with inventory and then CRM. The change
was recorded by relabelling `MS-R3` as CRM and `MS-R4` as the deal module in one table of
[IMPLEMENTATION_ROADMAP](./IMPLEMENTATION_ROADMAP.md) §2. That single edit contradicted ~450 references that
still meant `MS-R3` = deal and `MS-R4` = CRM — the dependency graph, the work breakdown, `PRODUCT_REQUIREMENTS`,
`USER_STORIES`, `PARITY_MATRIX`, `TRACEABILITY_MATRIX`, `DECISIONS` and `ARCHITECTURE_ALIGNMENT` — and it broke
`AGENTS.md` §10: *do not renumber, reuse or recycle an ID*. The roadmap disagreed with itself between §2 and
§4/§5.

**Decision.** A milestone identifier names a **scope** and is **permanent**; it is never renumbered, reused or
recycled. A client priority change is recorded as a **build order** — a separate schedule saying which
identifier is built when — and never by relabelling an identifier. The build order lives in
`IMPLEMENTATION_ROADMAP` §1a and §2 and nowhere else. The current order is `MS-R2` (inventory) → `MS-R4`
(CRM) → `MS-R3` (deal).

**Alternatives.** Renumber the identifiers everywhere and supersede `AGENTS.md` §10: rejected — it would touch
~450 references for no information gain, and it destroys the guarantee that an id means one thing, which is
the reason §10 exists. Keep the relabel in §2 and silently let §4/§5 disagree: rejected — a self-contradictory
roadmap is worse than a wrong one, because it looks authoritative.

**Consequences.** Identifiers remain stable across every document, so a reference to `MS-R3` always means the
deal module. Scheduling is explicit and reviewable in one table. The dependency graph (§4) shows real
dependency, which is not the same as build order: `MS-R4` is built before `MS-R3` because the deal module
depends on CRM.

### ADR-062 — Reservations form a dated queue that advances automatically

**Context.** `ADR-055` allowed several reservations per vehicle by introducing a `PRIMARY` holder plus any
number of `SECONDARY` ones. That solved the double-selling problem but left a gap: it said the secondaries
were *waiting*, and never said what happened when the primary declined. The client has now described the
actual mechanism — a dated, ordered queue where the first customer holds the car, and on release the next is
promoted, the released customer's £99 is refunded through Stripe, and the rest are told a salesperson will
call.

**Decision.** A reservation carries a **queue position**, ordered by reservation date and time. Position 1
holds the vehicle; the rest wait without blocking. Releasing the holder — decline, cancel, expiry — advances
the queue **in one transaction**: release, promote, recompute positions, set the vehicle's holder, audit; then
the refund is initiated through the provider and the remaining customers are notified. Queue order is never
edited by hand. Appointment **dates** may be moved freely by a salesperson, because the business goal is to
sell the car — but moving a date does not move a queue position.

**Alternatives.** Keep `PRIMARY`/`SECONDARY` and leave promotion manual: rejected — the client's complaint is
precisely that staff must remember, and a wait-list nobody advances is a list of lost customers. Let staff
reorder the queue: rejected — a rep could move a preferred customer to the front, and the customer who waited
longest would lose their place without knowing.

**Consequences.** The refund and notification paths become part of the reservation release, not an
afterthought. `hold_rank` is replaced by `queue_position`, and `ADR-055`'s single-holder guarantee survives as
"position 1 is unique per vehicle".

### ADR-063 — Part exchange is both associated and independent

**Context.** The client stated it plainly: *"Part Exchange or PX is an associated as well as an independent
feature of CRM."* A PX can be taken against a specific car being bought, and it can also be a walk-in
valuation with no booking at all. The live system shows both: a booking carries "PX's related to this
vehicle", and a separate PX Query List holds every query taken, including ones that never became a booking.

**Decision.** A PX record stands on its own and **may** reference a booking and a related stock vehicle; it is
never a child of booking. Its outcome (`In Stock`, `Sold`, `Deposit`, `Reserved`) is derived from the
traded-in vehicle record, not stored twice. A PX **survives its booking** — cancelling the appointment never
deletes the query.

**Alternatives.** PX as a child of booking: rejected — it makes a walk-in valuation unrecordable, and the
client's own list contains queries with no booking. PX as pure deal fields: rejected — a traded-in car can
become stock and needs its own record and cost.

**Consequences.** One PX table with an optional booking reference, plus a standalone list. The same table
serves the booking screen and the PX Query List, so they can never disagree.

### ADR-064 — Queue order is manager-controlled; promotion grants a fresh window; refunds are Stripe-only

**Context.** The client supplied ten business decisions on the reservation queue. Three of them change rules
already recorded, and one **reverses a recommendation I made**: I had written that queue order is "never
editable by hand" (`CRM-R-35`), on the argument that a rep could move a preferred customer to the front. The
client has decided that a **sales manager must be able to change the queue**, marked *"Important."*

**Decision.**

1. **Queue order is manager-controlled.** `CRM-R-35` is **withdrawn**. A holder of
   `sales.reorder_queue` may reorder; the actor, previous order, new order, timestamp and reason are
   recorded, and a queue-history entry makes the change explainable to a displaced customer. Representatives
   still may not reorder — they move *appointment dates*, which never change position.
2. **Promotion grants a fresh 2-day window** from the moment the offer notification is sent. The original
   queue timestamp is preserved for history, so "how long did they wait" and "how long do they have" remain
   two separate facts.
3. **Refunds are full, idempotent and Stripe-only for online payments.** A non-Stripe payment is never
   refunded through Stripe; it is refunded out-of-band with staff authorisation. A payment is marked refunded
   only after the provider confirms.
4. **Declining customers rejoin only at the back**, with a new booking and a new £99 payment. Prior priority
   is never restored.
5. **Notifications use SMS for urgency and email for record**, respect contact preferences, and record
   delivery status; the responsible salesperson is alerted internally too.

**Alternatives.** Keep queue order immutable (my original recommendation): rejected by the business — the
person accountable for selling the car should be able to prioritise, and a rule the business did not want
would be worked around invisibly. Allow representatives to reorder: rejected — that is the abuse the original
rule guarded against, and the manager level keeps both flexibility and accountability. Present the new
deadline as the original expiry: rejected — it would misreport how long a customer actually waited.

**Consequences.** A displaced customer's position change must be visible, so `CRM-R-82` makes the reorder
explainable rather than silent. `sales.reorder_queue` is a sensitive capability and belongs in the
permission matrix. The refund path splits by payment method, which the refund service must check before
calling the provider.

### ADR-065 — Documents are configured templates with evidence-backed signatures

**Context.** The client requires every distance sale to carry the same cancellation document, and requires
document signature/return policy to be configurable per template. Today documents are produced ad hoc and
filed.

**Decision.** A `document_templates` catalogue with immutable `document_template_versions`. Each template
declares its category, trigger conditions, whether it must be sent, whether signature is required, whether a
return is required, and whether it is informational or mandatory. A generated document **pins the version**
it used and records generation, send, delivery, acknowledgement and return. A document is never marked signed
without evidence — an uploaded return or a provider acknowledgement. The distance-sale cancellation document
is **one** template applied conditionally; there is **one** invoice layout, never a separate layout per
document combination.

**Alternatives.** Hard-code the distance-sale PDF: rejected — the client asked for central configuration, and
a hard-coded document cannot be amended when the regulation changes. Separate invoice layouts per document
combination: explicitly rejected by the client, and it would drift invisibly. A single boolean "signed" on the
deal: rejected — it cannot say *which* document, *which* version, or *what evidence*.

**Consequences.** Template edits create versions rather than altering history. Signature requirements must be
established for each existing document from the current business process (`OD-DOC-3`), not assumed. The
acknowledgement capability is separate from the issue capability, so a salesperson cannot clear their own
signature block.

### ADR-066 — Internal-first reminders; server-persisted, stage-validated drag-and-drop

**Context.** The client wants CRM reminders but explicitly not as a prerequisite for Outlook or Gmail
integration, and wants drag-and-drop on both the lead board and the deal board.

**Decision.** Activities are first-class records with a due time, a responsible user and a per-activity
reminder lead time; reminders fire **in-app**. No external calendar account is required, and the model keeps
an optional external link for later. Drag-and-drop is a **transition command**: the client sends the intended
stage, the server validates the stage, the board and the capability, persists the change, writes stage history
and audit, and returns the new state. On failure the board reverts. The lead board and the deal board are
independent; dragging a lead never creates a deal. Every transition also has a keyboard-accessible control.

**Alternatives.** Require OAuth to a calendar provider first: rejected by the client, and it would make the
feature unusable for staff without a corporate account. Client-side stage persistence: rejected — a failed
request would leave the board lying about where a deal is. One combined board: rejected — the client wants
both, and drag between them is the exact accident `PIPE-R-1` forbids.

**Consequences.** Reminders are useful from day one with no integration project. The optional external link
keeps sync possible later without reworking the model. Keyboard access is a build requirement, not a
follow-up.

### ADR-067 — VAT and dealer margin are global settings; the margin formula is withheld

**Context.** The client decided VAT and dealer margin are **global company settings**, not per site or per
legal entity, quoting 20% for each. The VAT rate is already a `system_settings` value with no code literal
(`VAT-3`, `ADR-030`). The dealer-margin **base and formula are not defined**, and the client's instruction is
explicit that the base must not be assumed.

**Decision.** One VAT rate and one dealer margin rate per tenant, read only through the central settings
service, audited on change, and applied to **future** calculations only — a completed transaction keeps the
rate and result it was computed with. The dealer-margin rate and base are **stored and displayed but consume
nothing** until `BD-012` defines the formula.

**Alternatives.** Implement the margin on the most plausible base (profit after VAT) and correct it later:
rejected — the four candidate bases differ by an order of magnitude on the same car, so a wrong choice
produces confident, plausible, wrong money. Leave the setting out entirely: rejected — the client has decided
it exists, and the configuration is needed even while the formula is unsettled. Per-site rates: explicitly
excluded by the client.

**Consequences.** VAT behaves exactly as already specified, and this ADR confirms rather than changes it. The
margin rate is inert until answered, which is visible in the settings registry rather than hidden in a
formula nobody checked. `SET-R-10` makes an unset required value fail loudly instead of defaulting.

### ADR-068 — CRM configuration is additive; pre-set items are never deleted

**Context.** The client supplied reference screens of established CRM products showing configurable pipeline
stages, custom fields, lost reasons, activity types, labels and saved filters, and stated the governing rule:
*"This will be pre-set and any new thing they want to add can add, but **cannot delete pre-set**."*

**Decision.** Configuration is a **sales-manager** capability (`crm.configure`). Pre-set items — stages,
activity types, lost reasons, fields — may be **renamed, reordered and deactivated, never deleted**. New items
may be added freely. Deactivation removes an item from pickers but **keeps it attached to existing records and
visible in reports**. A stage cannot be deactivated while deals sit in it. Field types cannot be changed once
data exists. Every configuration change is audited and versioned.

**Alternatives.** Allow deletion: rejected on the client's instruction, and it is the wrong instinct — deleting
a stage rewrites last quarter's conversion funnel silently, because the deals that passed through it lose their
definition. Hard-block all configuration: rejected — the client explicitly wants managers to tailor the board.
Clone the reference product's navigation and layout: rejected; the screenshots are evidence of capability, and
the visual language stays Cargem's own (`UI_UX_SPECIFICATION`).

**Consequences.** The configuration UI needs a deactivation path rather than a delete button, and the wording
must say so (`CFG-R-5`). Reporting must keep deactivated items, which constrains every funnel query. Stage
reorder must warn and preserve the order in force at each change (`CFG-R-18`). This is the same "retire, never
erase" principle already applied to documents and audit history.


### ADR-069 — Integrations are adapters behind one gateway; provider capabilities are never assumed

**Context.** The client wants leads from AutoTrader, CarGurus, AA Cars, Cazoo, the Cargem website and the
`sales@cargem.co.uk` mailbox. The `integration` module boundary already exists in
`SYSTEM_ARCHITECTURE` §3, declared but with no adapter implemented.

**Decision.** One gateway, one adapter per provider, one **ingestion service** that every source converges on.
An adapter authenticates, fetches or receives, maps to the normalised lead, and submits — nothing else. The
core CRM never imports a provider SDK and never parses a provider payload. Provider capability is **established
before its adapter is built**; no assumption is made that the four marketplaces behave alike.

**Alternatives.** A bespoke integration per source wired into CRM: rejected — CRM would accumulate four
provider dialects and a fifth would be a CRM change. One generic connector assumed to fit all providers:
rejected — webhook, polling and manual-upload sources have genuinely different shapes, and the assumption
breaks at the second provider.

**Consequences.** A seventh provider is one adapter and some configuration. The ingestion service owns
idempotency, matching and failure handling once, so no adapter reimplements them. Each adapter carries
independent status, retry and disable, so one provider's outage is not another's.

### ADR-070 — Stage deletion is permitted after migration; the stage row is retired, not erased

**Context.** `ADR-068` recorded the client's rule that pre-set configuration is **deactivated, never deleted**.
The client has now specified a deletion workflow: a manager may delete a stage, but only after its leads are
migrated to a destination, and a failed migration must retain the stage and its leads.

**Decision.** Both hold, because they address different things. **Deletion is permitted only for a stage whose
leads have been migrated**, and the stage row is **retired rather than erased** — it leaves the board and the
pickers, and remains resolvable for historical reporting. A populated stage requires a destination, a count, a
confirmation and a successful migration before it is retired. A salesperson may add a stage between existing
ones but may not delete or globally modify one.

**Alternatives.** Keep `ADR-068` absolute and refuse deletion: rejected — the client has asked for the
workflow explicitly, and a manager who cannot tidy a board will work around it. Hard-delete the stage row:
rejected — every deal that passed through it would lose its definition and last quarter's funnel would change
silently, which is exactly what `ADR-068` exists to prevent.

**Consequences.** The stage model needs a retired state and history must resolve retired codes. Reporting reads
retired stages. The migration workflow needs its own transaction and a failure path that changes nothing.

### ADR-071 — A deal holds one or many vehicles through a join

**Status: PROVISIONAL — do not implement the accounting layer until `OD-CONV-1` is answered.**

> **Amended 2026-12-07.** The client has confirmed the **CRM** requirement — one deal, one customer, one or
> more vehicles, separate vehicle-level prices and a consolidated overview — but has explicitly **not**
> confirmed the accounting treatment. The client's instruction is that this ADR must not be finalised and no
> irreversible accounting assumption may be implemented until an accountant answers.


**Context.** `sales` carries a single `vehicle_id` with `ux_sales_live_vehicle` preventing a second live sale
per car. The client requires a deal to contain one or more vehicles — a customer may buy two cars at once.

**Decision.** A `sale_vehicles` join, one row per vehicle, each carrying its **own** price and landed-cost
snapshot. The single-live-sale guard moves to that join. The deal header keeps the customer, totals and stage
and **does not carry a `vehicle_id`**.

**Alternatives.** Keep one sale per vehicle and group them with a "deal" parent: rejected as a larger change —
it introduces a third level between customer and sale. Keep `vehicle_id` on the header for the first car and
add a list for extras: rejected outright — the header field is what every report joins on, so multi-vehicle
deals would silently report only their first car.

**Consequences.** Existing sales migrate to one join row each. The unique index move must happen in the same
migration as the data move, or a window exists in which a vehicle can be sold twice. Margin reporting sums per
line rather than per sale.

**What is safe to build now, and what is not.**

| Safe — the CRM shape the client confirmed | Blocked — depends on the accountant |
|---|---|
| One customer, one deal reference | Whether each vehicle needs **its own sales invoice** |
| One or many associated vehicles | Whether **VAT and tax point** are recorded per vehicle |
| Separate vehicle-level price and discount lines | Whether several vehicles can sit in **one accounting sale** |
| Consolidated deal overview | Whether a **finance agreement** needs its own transaction record |
| Per-line landed-cost and price snapshots | The final shape of the accounting transaction |

**Design constraint that keeps both doors open.** The deal↔vehicle structure stores each vehicle line with its
own price, discount and snapshots, and every line can carry its **own** invoice reference, tax-point date and
financial transaction. That means the platform can produce **one invoice per deal** or **one per vehicle**
without a schema change — the accounting layer is a projection over the lines, not a property of the header.

So the CRM layer is buildable now; only the invoicing and VAT projection waits.

### ADR-072 — The skill is authoritative for design conflicts; Ocean Teal is primary

**Context.** Three design sources existed and disagreed: the approved `UI_UX_SPECIFICATION` (deep racing
green, Inter), the client's `DESIGN_REFERENCE.md` (teal, Inter), and the `crm-dashboard` skill (four pastel
palettes, Funnel Display + Schibsted Grotesk, 18px cards, animated counters and confetti). `DESIGN_CONFLICTS.md`
recorded eleven points of difference without choosing.

**Decision (client, 2026-12-08).** *"If there is anything conflicted take the final decision from Skill.md
file"* — and **Ocean Teal is the primary palette**. So:

| Aspect | Decision |
|---|---|
| Design authority on conflict | **`SKILL.md`** |
| Palette | **Ocean Teal**, light default, dark supported |
| Body / display type | **Schibsted Grotesk** / **Funnel Display** — the skill explicitly forbids Inter |
| Radius | Cards 18px, pills/buttons 10px, chips 7px, drawers 20px |
| Sidebar | 228px |
| Animated counters, confetti | **Permitted** — the skill requires them, and that supersedes the earlier prohibition |

**Palette tokens** are applied through two attributes on `<html>`: `data-palette="ocean"` and
`data-theme="light|dark"`. The other three palettes from the skill slot into the same selectors without a
component change.

**Fonts are self-hosted**, not linked from Google. `vite.config.ts` sets `font-src 'self' data:`; a third-party
font host would be blocked by that policy, and widening the policy would send every visitor's IP to Google —
inappropriate for a system holding customer data. The files live in `frontend/public/fonts/` and are generated
by `frontend/scripts/fetch-fonts.mjs`.

**Three of the skill's own light-mode foregrounds fail WCAG AA** and were darkened minimally, keeping the hue:

| Pair | Skill value | Ratio | Adopted | Ratio |
|---|---|---|---|---|
| Danger text on its soft background | `#D64545` | 3.54:1 | `#B83B3B` | 4.56:1 |
| Warning text on its soft background | `#A26A00` | 4.04:1 | `#956200` | 4.62:1 |
| Success text on its soft background | `#4D7A1F` | 4.39:1 | `#4B761E` | 4.63:1 |
| Secondary text on white | `#8A928E` | 3.19:1 | `#6A706D` | 4.64:1 |

This is a **correction of the skill, not a rejection of it** — the skill itself says to check `--ink` on `--hl`
reaches 4.5:1, so it intends to be accessible; it simply had not measured its own status foregrounds.
`frontend/src/styles/tokens.test.ts` asserts every pair so the correction cannot regress.

**A separate token role was introduced: `--color-on-accent`.** The implemented screens used white text on a
dark accent; Ocean Teal's `--hl` is a light pastel, so white would have measured about 1.3:1. Accent is now a
**fill** with `--ink` text, and accent-coloured *text* uses `--color-accent-text`.

**Alternatives.** Keep the deep green because it is implemented: rejected by the client, and the green was the
delivery team's choice, not a client instruction. Adopt `DESIGN_REFERENCE.md` over the skill: rejected — the
client named the skill as the tie-breaker. Link Google Fonts and widen the CSP: rejected as a privacy and
security regression.

**Consequences.** Every implemented screen is restyled; the four that exist are sign-in, dashboard, users and
roles. Because 12 of 14 Phase 1 screens do not exist yet, the change is far cheaper now than after they are
built. Dark mode is wired with a pre-paint script reading `localStorage`, so there is no white flash. The other
three palettes remain available for a theme switcher.

### ADR-073 — The username is the sign-in identity; email is optional contact data

**Context.** `V2` made `users.email` `CITEXT NOT NULL UNIQUE` and the login form, principal name, session
revocation and audit actor were all keyed on it. The brief requires that an employee's **personal email address
is never mandatory for login or password recovery**. A dealership's workshop staff may not have, or may not wish
to give, a personal address.

**Decision (client, 2026-12-08).** Option B — add a `username` column, allow either identifier at sign-in, and
make email optional.

**What changed.** One additive migration, `V13`:

| Aspect | Before | After |
|---|---|---|
| Sign-in identity | `email` | `username` (mandatory, unique, lowercase, never contains `@`) |
| `email` | `NOT NULL UNIQUE` | `NULL` allowed; unique when present |
| Principal name | email | **username** |
| Session revocation key | email | **username** (never null) |
| Audit actor name | email | **username** |
| Login payload | `{email, password}` | `{identifier, password}` |
| Login attempts column | `email_attempted` | `identifier_attempted` |

**The namespace rule.** `ck_users_username_format` forbids `@` in a username, which makes the username and email
namespaces **disjoint**. Resolution is therefore username-first with no ambiguity to arbitrate and no precedence
rule to remember — a rare case where a constraint removes a whole class of bug rather than adding a guard.

**The backfill.** Existing accounts derive their username from the email local part: lowercase **first**, then
strip characters outside `[a-z0-9._-]`, then trim leading/trailing punctuation, then de-duplicate with a row
number. The order matters and was wrong on the first attempt — sanitising before lowercasing turned `J.Smith`
into `.mith`. Verified against seeded rows: `john.smith`, `john.smith2` (collision), `j.smith` (uppercase),
`user` (nothing usable), `user2`.

**Email-dependent flows now fail honestly.** An account with no address cannot receive an invitation or a reset
link, so those endpoints return `EMAIL_REQUIRED` (422) rather than silently mailing nowhere. `forgot-password`
accepts an identifier and returns 202 regardless, disclosing nothing. **This leaves a real gap**: a user with no
address has no self-service recovery until TOTP (Phase 1 §5) exists. Recorded, not hidden.

**Consequences.** `BOOTSTRAP_ADMIN_USERNAME` was added and defaults to deriving from the address, so existing
deployments bootstrap unchanged. Rights: the username is an identity, not a credential — it is admin-editable,
and changing it bumps `security_version` so every session is re-authenticated.

### ADR-074 — All 44 permission codes are seeded before the features that consume them

**Context.** `V5` seeded 31 capabilities, hard-asserting that count. `SECURITY_DESIGN §4.2` had since grown to
44 with documents, CRM pipeline, queue reordering and integration codes, and `§4.3` already listed the larger
per-role grants. The code, the seed and the document disagreed; `V5`'s comment claiming "doc-lint reconciles the
31 codes" was simply false.

**Decision (client, 2026-12-08).** Seed **all 44 now**. Permissions exist before the features that use them, so
an administrator can configure grants against the real catalog instead of waiting for a later migration, and
there is no second re-migration when the CRM arrives.

**What changed.** `V14` inserts the 13 missing codes and grants them exactly as `SECURITY_DESIGN §4.3` lists:

| Role | Before | After | Gained |
|---|---|---|---|
| `SYSTEM_ADMIN` | 31 | **44** | all 13 |
| `SALES_MANAGER` | 14 | **24** | documents ×3, pipeline ×5, `sales.move_deal`, `sales.reorder_queue` |
| `SALES_EXECUTIVE` | 6 | **11** | documents ×2, `crm.move_lead`, `crm.manage_activity`, `crm.view_lead` |
| `FINANCE_OFFICER` | 10 | **13** | documents ×3 |
| `DIRECTOR`, `INVENTORY_MANAGER`, `STOCK_CONTROLLER`, `HR_MANAGER`, `EMPLOYEE` | — | unchanged | none, by design |

**`V5` is not edited.** It is applied. Its comment and its guard are now historical; `V14` carries its own guard
asserting 44 and every role count, so a future divergence fails the migration rather than the review.

**The Java side.** `Permissions` gained the 13 constants and `PermissionsCatalogTest` now asserts **44**. That
test is what makes "every code has a constant, and every constant has a code" true — without it a permission
could exist in the database and be unreachable in code, denying everyone silently.

**Consequences.** `DIRECTOR` deliberately does **not** gain the CRM or documents codes. Whether the owner should
hold them is a business decision, not a technical one; it is recorded here so nobody "fixes" it by accident.

### ADR-075 — TOTP is the second factor for all staff; recovery is administrator-assisted

**Context.** `ADR-027` deferred MFA and accepted risk AR-01/RISK-006 with compensating controls, and `OD-001`
tracked the decision. The client has now approved a different position: normal authentication is **company
username + password + TOTP**, and an employee must never be required to have an email address.

Those two requirements interact. Every conventional recovery path — invitation, reset link, "forgot password" —
is email-based. Removing the email dependency while adding a second factor means every recovery path must have an
administrator-assisted form, or a user with no address is stranded the first time they forget a password or lose
a phone.

**Decision.**

1. **TOTP for all staff.** RFC 6238 over RFC 4226 HMAC-SHA1, 6 digits, 30-second period, one step of drift.
2. **Replay-protected.** The accepted step is stored; a code at or below it is refused even inside its own window.
3. **Enrolment is not trusted until confirmed.** The secret is written first, then a code proves possession.
4. **Re-enrolment requires an administrator reset**, so a stolen password cannot silently replace the factor.
5. **Every recovery path is administrator-assisted** and audited: temporary credential, second-factor reset.
6. **Temporary credentials expire (24 h default), are single-use, and force a change at the next sign-in.**
7. **A restricted session** confines a user who must change a password or enrol a factor, enforced by a filter.
8. **Uniform failure is preserved.** A missing or wrong code returns the same `INVALID_CREDENTIALS` as a wrong
   password; the specific reason exists only in the audit trail.

**Why the algorithm is implemented rather than imported.** RFC 6238 is about sixty lines with published test
vectors, and `AGENTS.md` §2 forbids a new dependency without a record. A library would add supply-chain surface
for an algorithm already exercised against the RFC's own vectors in `TotpTest`.

**Why there is no QR renderer yet.** A QR library is a dependency. The enrolment response carries the
`otpauth://` URI and the Base32 secret, both copyable, so the flow is complete and a QR can be added later
without an API change. Recorded as a deliberate limitation, not an oversight.

**Known limitation, recorded openly.** The TOTP secret is stored as Base32 in the database, not encrypted at
rest. Database or backup access therefore yields the second factor. Encrypting it with an application key is
required before production and is tracked as `RISK-TOTP-1`; it depends on key management, which is a deployment
decision (`OD-009`).

**Consequences.**

- `ADR-027` is superseded; `OD-001` is closed by this decision.
- A user with no email address is fully supported: create the account, issue a temporary credential, hand it
  over, and reset the factor when a device is lost.
- The restricted-session filter denies by default, so a new endpoint is protected without anyone remembering.
- Support load grows: every lost phone is an administrator action. That was the trade the client accepted.

### ADR-076 — Vehicle history is retained for four years from the sale date

**Context.** The system holds two append-only histories for a vehicle that no retention rule covered:
`vehicle_status_history` (every lifecycle transition) and `change_log` (every field edit). `ERD.md` says both
are never deleted, `AGENTS.md` §6.3 says they are append-only, and `SECURITY_DESIGN` §11.1 had no row for
either. In practice "never deleted" meant "kept indefinitely", which is a data-protection exposure rather than
a policy. The client asked, in the 2026-12-09 meeting notes, for vehicle audit logs and related data to be
retained for four years after the vehicle is sold.

**Decision.** Vehicle history is retained for **four years from the sale date**. The period covers
`vehicle_status_history`, `change_log` for the vehicle, and `audit_logs` rows that reference the vehicle.
Archiving does not start or stop the clock; an archived vehicle stays readable for the period. Deletion is
**not automated in MVP** — `ADR-028` stands — so the period is enforced by an audited manual process and
recorded as `RETENTION_PURGE`. The clock starts on `sold_at`; a vehicle that never sells is retained while it
is in stock and then governed by the archive rule.

**Alternatives.** Keep indefinitely: rejected — it is the position the documents accidentally held, and it
cannot answer a subject-access or erasure question. Six years for everything: rejected as the *vehicle*
period because the client asked for four; six years remains the period for audit rows generally, and the
difference is flagged rather than blended. Purge automatically on a schedule: rejected for MVP by `ADR-028`;
deleting financial evidence early is worse than keeping it too long, and the retention schedule still needs
accountant and legal sign-off.

**Consequences.**

- The period is a **minimum for vehicle history, not a maximum for audit**. No purge may shorten an audit row
  below the general six-year audit period until the accountant confirms the interaction — recorded as `Q-010`
  in the clarification register. This is deliberately not resolved here.
- `OD-006` — "documented but unenforced" — **stays open**. This ADR supplies the number it was missing; it
  does not supply the accountant's and director's sign-off, and it is not legal advice.
- A future purge job needs an index on `sold_at` and a documented, audited command. Neither exists today.

### ADR-077 — The platform issues the customer invoice and a gate-pass barcode

**Context.** The documents held two opposite positions. `PRODUCT_REQUIREMENTS` `NG1` said the customer invoice
stayed in Cargem's accounting system (`OD-002`); `ADR-060` and `M-PAYMENT` specified an internal invoice command
with a zero-balance gate. The stakeholder meeting resolved it.

**Decision (2026-12-09, `Q-003`).** The platform **issues the customer invoice**, under conditions:

- Issued by a **sales team member, sales manager, sales controller or administrator**.
- Only when **no pending tasks remain**, all **physical checks are complete**, and the **balance due is zero**.
  The balance may be settled by part exchange, deposit, reservation, cash or bank transfer.
- On issue the platform generates a **barcode** scanned at the gate to release the vehicle from the yard.

This supersedes `NG1`. `ADR-060` (invoice only at zero balance) survives and is now enforced by the platform
rather than described as an external rule. **`OD-VAT-1`** (how a margin invoice presents tax) and **`OD-PAY-1`**
(the tax point) stay with the accountant.

**Why the barcode matters.** The invoice is the last gate before a car physically leaves. A paper invoice can be
shown and reused; a scan tied to the invoice and vehicle is the only way the gate knows the car in front of it
is the car that was paid for.

**Consequences and open work.**

- `invoice.create` and `payment.record` are cited by six requirements but **are not in the 44-code catalog**.
  Adding them is a security change: catalog + migration + grants + permission-matrix tests, in one change.
- There is **no Sales Controller role** among the nine modelled roles. `Q-006` must add it or map it.
- The gate pass itself is unspecified — see `Q-017`. At minimum it needs to decide what the barcode encodes,
  whether it is single-use, how it expires, what scans it and what happens offline.

### ADR-078 — "Sales team" is derived from sales roles, not a separate entity

> **Superseded in part by `ADR-110` (2026-12-16)**, confirmed 2026-12-28: a `teams` table and team membership exist. What
> stands: who may see and assign leads comes from the role.

**Context.** Three requirement families assumed a team — lead assignment, controller visibility and stage scope
— but no `teams` table or `team_id` exists anywhere. `OD-ASSIGN-1` had been open since the CRM walkthrough.

**Decision (2026-12-09, `Q-002`).** A "sales team" and a "sales team member" are **roles in the system**, not an
organisation entity. Sales staff hold the sales role; users assigned by the **sales manager or sales controller**
also act as sales team members.

**Consequences.** No `teams` table, no `team_id`, no membership migration. `ASSIGN-R-2` is satisfied by existing
user/role structures, exactly as it required. Team scoping means "users holding a sales role" and must be
expressed as a query over grants, not a join. The role list still needs the **Sales Controller** that `Q-003`
names.

**Alternatives.** A `teams` table: rejected — it adds a second source of truth for something roles already
express, and a person can only hold one team, which the client did not ask for. Deriving team from "reports to a
manager": rejected as narrower than the client's answer, which is explicitly role-based.

### ADR-079 — A quotation is a Deal Builder document, not a pipeline stage

**Context.** The stakeholder notes listed "Quotation" among CRM stages. The repository had no quotation stage,
no `deal_quotes` table and no quotation document category; the only quotation artefact was the printable,
versioned Deal Builder quote.

**Decision (2026-12-09, `Q-007`).** A quotation is **a document produced by the Deal Builder**, sent to the
customer while a salesperson is in communication, and printable. It is **not** a board stage. The provisional
stage `BOOKING_QUOTE` becomes `BOOKING_VIEWING`.

**Consequences.** `NEWIN-R-20` still holds — a quotation is not a sale and creates no obligation. The stage
records that a viewing happened; the document records what was offered. Sending the document belongs to the
communication channel, which is why the message API gap matters more now.

### ADR-080 — Reporting is a cross-module capability, not a vehicle status

**Context.** The meeting notes listed "Report" among seven vehicle statuses. Nothing in the enum, the database
check, the legacy lifecycle or any module matched it.

**Decision (2026-12-09, `Q-001`).** `Report` is **not a status, label or transition**. Reporting is a
**capability present in every module**:

- **CRM** — sales-team performance, revenue earned, won and lost deals, and an accumulated sales graph for all
  members, visible to a sales manager and an administrator, with filters.
- **Inventory** — car status and financial gains.
- **Users** — user activity.
- **Logistics** — jobs.
- **Workshop** — parts inventory and work done.

**Consequences.** The status enum is unchanged at 17 values. The reporting requirements gain a named catalogue;
`Q-018` decides whether that is a generic report runner with configured reports (recommended) or a bespoke
screen each. `OD-MET-3` (manager vs director visibility) now applies to a larger set.

### ADR-081 — The reservation hold is two-stage

**Context.** `M-BOOKING` said a reservation holds the car for **two days**; `FR-LIFE-005` said reservations
expire after a **configured period, default seven days**. Both were normative.

**Decision (2026-12-09, `Q-009`).** The two figures describe different stages:

- **£99 reservation** → `RESERVED`, held for **two days**.
- **A further £401** (total £500) **and a signed order form** → `DEPOSIT`, held for **longer**, and the £401 is
  **non-refundable**.

**Consequences.** `FR-LIFE-005` must be rewritten to describe a two-stage hold rather than one configured
period. `BOOK-R-1` stays correct for the reservation stage. The `DEPOSIT` transition timing still depends on
`BD-011` (payment vs signed form) for the exact order of TR-014a — the client has now said the form is part of
it, which narrows `BD-011` to "which comes first".

### ADR-082 — Lost is a terminal outcome, never a pipeline column

**Context.** The 2026-12-09 stage seed included `LOST` as the sixth stage, and the reference screenshots show a
Lost column on the board. The client then said: *"Lost Stage will not be shown in the pipeline but the leads
which sales member could not grab a deal will marked as lost deals."*

**Decision.** `LOST` is **not a stage row and not a board column**. It is a terminal outcome recorded from the
lead, with a mandatory reason from the configured list (`CFG-R-24`). A lost lead leaves the board; it remains
queryable in reporting.

**Consequences.** The board renders five working stages — `NEW_LEAD`, `QUALIFIED`, `BOOKING_VIEWING`,
`RESERVED_DEPOSIT`, `WON` — where `WON` is also terminal but stays visible as the outcome column. Stage
history records `stage` and `outcome` separately: a lost lead has a last stage and a lost timestamp, so
"where did we lose them" is answerable. Reporting counts lost by the stage they were lost **from**.

### ADR-083 — Stage-entry automations use whitelisted templates and never block the stage move

**Context.** The client wants predefined activity per stage: *"send SMS to client, send a viewing invitation
through email"*, with wording the manager can edit and placeholders like `[customer_name]`.

**Decision.** An automation is configuration attached to a stage entry. It renders a template with a **closed
placeholder whitelist** and dispatches by SMS or email. **The stage change always commits first**; a send
failure is recorded, retried and visible, never blocking the salesperson.

**Alternatives.** Blocking the move until sent: rejected — a provider outage would stop the sales team working.
Free-text substitution: rejected — an unresolved placeholder reaching a customer is worse than a rejected save.
Sending on every edit: rejected — it spams.

**Consequences.** One automation per (lead, stage, template) so re-entry does not resend. A missing value is a
failure, not a partial message. The audit records channel and template, never the body. Sending needs a
capability decision (`Q-023`) and an SMS provider (`Q-019`).

### ADR-084 — Every stage carries a maximum-days SLA with breach notification

**Context.** The client described a countdown per stage and an alert naming the salesperson, the car and the
stage when a lead is close to overrunning.

**Decision.** `pipeline_stages` carries `max_days`, a warning threshold and a notification toggle. Entering a
stage records `entered_at`; days in stage is **derived**, never a mutable counter. At or below the threshold the
lead is *at risk*; past `max_days` it is *breached*. Both are shown on the board; **nothing is auto-moved**.

**Consequences.** The "stuck lead" report is a query over stage history. A terminal stage disables ageing.
The notification is a template with the same whitelist, so the manager can reword it. Channel defaults to
in-app (`Q-021` for a digest).

### ADR-085 — Email is sent from the salesperson's address; replies are logged manually

**Context.** The client requires that mail *"will go from that email address"* of the salesperson, and that
replies be visible. Inbound mailbox sync was blocked pending a provider (`BD-017`).

**Decision.** Each sales user has a **sender address** on their profile. The platform composes and sends
**outbound only**; a reply is recorded against the lead by the salesperson (paste-and-log), with channel,
direction, actor and timestamp. Inbound synchronisation is deferred.

**Consequences.** No IMAP, Graph or Gmail dependency in this phase — which removes the blocker that would
otherwise have stopped the CRM build. The conversation store already models direction and actor. When a mailbox
provider is confirmed, inbound sync becomes an adapter behind the same store; nothing in the schema changes.
`BD-017` stays open for the live mailbox, not for this phase's functionality.

### ADR-086 — Teams are schema-only this phase; routing remains role-derived

> **Superseded 2026-12-16 by `ADR-110`**, confirmed 2026-12-28: managers create teams in the application. Assignment and
> visibility are still decided by role, not team.

**Context.** `ADR-078` concluded a team is a role, not an entity. The next day the client described a sales
manager creating teams and assigning members — then chose **"teams later"** when asked which applied now.

**Decision.** Create `teams` and `team_members` **tables** so the shape exists, but **no team-management UI and
no team-based routing** in this phase. `ADR-078` stands: visibility and assignment derive from roles.

**Consequences.** Nothing is built that the UI cannot configure. When team management arrives, routing moves
from a role query to a membership query in one place. Creating the table now avoids a migration that adds a
foreign key to a table already holding live rows.

### ADR-087 — Delivery scope is Admin + CRM; full inventory is deferred

**Context.** The client: *"client do not want to implement the full inventory functionality, for now we will
focus on only Admin panel, from where we can control the user access, API connectors, and the fully functional
CRM module."*

**Decision.** The next delivery slice is **Admin (user access, roles, API connectors) + CRM**. Inventory is
limited to the reference data and vehicle fields a lead needs to display and link.

**Consequences.** This is a **build order**, not a relabel: `MS-R2` (inventory) and `MS-R4` (CRM) keep their
identifiers (`ADR-061`). CRM's dependency on inventory is reduced to a read: make, model and VRM. The
inventory-complete path is not abandoned, only sequenced after CRM.

### ADR-088 — Provider intelligence is provider data, never platform scoring

**Context.** The client demonstrated Auto Trader buying signals and an intent score (for example 85). CARGEM
also produces an advisory AI conversion score (`CRM-R-44`, `ADR-054`). Both describe "how likely is this
customer to buy", and the obvious shortcut is to blend them into one number.

**Decision.** Provider score, classification and signals are stored **as provider data**, with the retrieval
timestamp and the originating lead. They are displayed with their origin. CARGEM's own score is a separate
field with its own label. The two are never averaged, summed, used to overwrite one another, or used to set
lead temperature.

**Why.** They are not the same measurement. The provider sees search and view behaviour across its marketplace;
CARGEM sees this dealership's conversations. Blending them produces a number with no owner, no method and no
accountability — and when the provider changes its algorithm, every historical comparison silently shifts. Kept
apart, each remains explainable, and a disagreement between them is **information** rather than noise.

**Consequences.** Two scores may be shown side by side. No threshold is invented (`ACQ-R-13`). If the client
wants a combined view later, it is a decision with a defined formula, not a default.

### ADR-089 — Lost leads are retained and matched to new stock, but never contacted automatically

**Context.** The client's example: a customer wanted a car that had sold; the lead was marked lost; the
customer still wants something similar; when a similar car arrives, the salesperson should be told. A lost lead
is therefore an opportunity in hibernation, not a dead record.

**Decision.** A lost lead is **never deleted**. It retains the lost reason, date, vehicles enquired about and
the preferences the customer actually expressed. For a **configurable matching window** — seeded at 30 days — new
stock that becomes available for sale is matched against those preferences, and a match notifies the
**responsible salesperson**. The platform **never contacts the customer automatically**.

**Alternatives.** Delete or archive lost leads: rejected — it destroys the only record of what the customer
wanted, which is the asset. Notify the customer directly: rejected — an automated message about a car they did
not ask about is a marketing contact with its own consent basis; the salesperson decides. Match for ever:
rejected — it produces noise and ignores that people's circumstances change.

**Consequences.** A closed window stops automatic matching. When the customer re-engages, a **new lead** is
created against the same customer and the lost lead's details remain visible in the activity timeline
(`Q-040`, 2026-12-10) — the lost record is history, not a queue to be reopened. A do-not-contact customer still
generates an internal notification to the owner, because the owner may have a legitimate relationship reason to
call. Matching weights and the score threshold are configuration and must be approved (`Q-039`). Overrides are
restricted to a **manager or administrator** (`Q-041`). Mandatory criteria are enforced, optional criteria
score, so a broad preference still matches without offering an unrelated car (`ENG-R-36…37`).

### ADR-090 — The lead's Invoices tab is a provisional payment summary, not the statutory invoice

**Context.** The client asked that the lead's Invoices tab show the car's VRM and the customer details, with
input boxes for the price, the total deposit and the total due, and a way to generate a PDF from those fields.
`ADR-077` and `ADR-060` separately require that a **statutory** invoice is issued by the platform only when the
balance due is zero, which needs the payment module that does not exist yet.

**Decision.** The tab is a **provisional payment summary**: customer, VRM, price, total deposit, total due,
typed by the salesperson, stored against the lead, rendered to PDF from a template. It is **clearly labelled
provisional** and is never presented as a tax invoice. The statutory invoice remains the zero-balance,
platform-issued document specified by `ADR-077`; when the payment module exists, this tab **feeds** it rather
than competing with it.

**Why not simply wait.** The sales team needs a document to put in front of a customer now. Refusing until the
payment module lands would push them back to a spreadsheet and a hand-typed PDF — exactly the behaviour the
platform exists to replace.

**Why the typed amounts are acceptable here and nowhere else.** Nothing else in the product lets a price be
typed; prices come from inventory (`PAY-R-6`). This tab is an explicitly provisional exception, it is
attributed, and it is replaced by computed figures when the payment module arrives. The fields are editable only
until the mandatory set is complete — customer name, address, phone, vehicle price and due date — after which
the document is generated and the amounts become **read-only**; a later change is a new version (`Q-044`,
`CRM-R-121`). That rule exists so a customer holding a PDF cannot be shown a different number later.

**Consequences.** The tab carries a visible "provisional" marker. The PDF uses the document template engine, so
wording is configuration (`FR-DOC-001`). Nothing in the tab satisfies the zero-balance gate, and nothing about
it is reported as a sale.

### ADR-091 — Lead acquisition is email-first; only Auto Trader exposes an API

**Context.** On 2026-12-10 the client stated the channel position. Only **Auto Trader** provides an API.
**CarGurus, AA, Carwow, Cazoo, eBay Motors Group and ClickDealer** (the Cargem website provider) send leads by
email to `sales@cargem.co.uk`; Auto Trader also sends an email copy. The specification had assumed a per-provider
**API** capability sheet for every marketplace (`ACQ-R-1`, `FR-INT-004`) and treated the sales mailbox as one
connector among several (`INT-R-19…25`), not as the primary one.

**Decision.**

1. The sales mailbox is the **primary acquisition channel** for this phase. Email is not a fallback.
2. One ingestion service handles API, email and web form (`FR-INT-015`). **Source and channel are recorded
   separately**, because one mailbox carries several sources.
3. Parsing is **per source** and fixture-tested against a real message. A format the parser does not recognise
   becomes `NEEDS_REVIEW`; it never becomes a guessed lead.
4. The Auto Trader API is an **optimisation, not the entry requirement**. Where the same enquiry arrives by both
   API and email, ingestion yields **one lead**.
5. We parse **what the provider sends**. We do **not** scrape provider websites or portals.
6. The connector is written against a **mailbox abstraction**, so the provider (Microsoft 365/Graph, Google
   Workspace, IMAP) is configuration, not an architecture change (`FR-INT-024`).

**Why.** The alternative is to wait for six integrations that do not exist. Email is available now, covers every
source the client named, and the business value is response speed: a lead that sits in an unread inbox is lost
whether or not an API exists.

**Consequences.**

- The email **format is a contract with no version negotiation**. Parsers are a maintenance surface, and each
  source needs sample messages before its parser is built (`Q-065`).
- Every message is archived raw before parsing, so a mapping fix can be replayed (`INT-R-29`).
- Personal data: least-privilege mailbox access, a retention decision (`Q-067`), and a dedicated address instead
  of the live shared inbox where that is possible (`Q-064`).
- Auto Trader duplicates must be reconciled **across channels**, not only within one (`FR-INT-028`).
- The **email connector slice moves into the CRM delivery** (`MS-R4`); the remaining provider API adapters stay
  `MS-R6`. This is a build-order change, not a milestone renumber (`ADR-061`).

**Alternatives rejected.** Wait for all provider APIs — indefinite, and six do not exist. Read the live shared
sales inbox — drags staff correspondence and unnecessary personal data into scope. Scrape provider portals —
fragile, and likely outside their terms.

### ADR-092 — Third parties may push leads over a documented REST API, with a sandbox

**Context.** Partners (marketplaces and website providers) asked whether they can push leads into CARGEM
instead of emailing them. `ADR-091` makes email the primary channel, but an API is the correct channel for a
partner that can integrate. The platform currently has **no external authentication** — sessions only — no
idempotency column, and no integration module.

**Decision.**

1. Expose **one** write endpoint, `POST /api/v1/integration/leads`, plus a scoped lookup and a health check.
   The caller supplies enquiries; the platform decides stage, ownership and duplicates.
2. Authenticate with **opaque API keys** (`cgk_live_`/`cgk_test_`), stored as SHA-256 hashes, with scopes,
   rotation, revocation, `last_used_at` and audited attempts. Plaintext is shown once and never logged.
3. Serve the path on a **separate stateless security chain** that accepts no session cookie and disables CSRF
   **for that chain only**. CSRF protects cookie authentication; this path has none. This is the one deliberate
   departure from `AGENTS.md` §6.7 and is recorded here rather than done quietly.
4. Prove idempotency twice: `externalRef` unique per client, and an optional `Idempotency-Key` bound to a body
   hash. A replay returns the original result; reuse with a different body is `409`.
5. Use the **same intake service** as email and the existing CRM create path (`FR-INT-015`). No second pipeline.
6. Provide a **sandbox** selected by the key prefix, with `sandbox = true` rows excluded from the board,
   reports, routing and outbound delivery. Same contract, same code, different data set.
7. Ship **disabled by default**: no active client, no traffic.

**Why API keys.** The partners are small integration teams pushing one endpoint. OAuth2 client credentials
adds a token endpoint, clock handling and secret rotation for no security gain at this scale. The contract is
one header. `Q-070` records the choice for approval; OAuth2, if required later, is an adapter in front of the
same intake service.

**Why a separate chain rather than exempting a URL in the session chain.** The existing chain's CSRF token
mechanism would block every stateless POST, and loosening it globally would weaken the browser surface. A
dedicated chain keeps the browser protections intact and makes the API's trust model explicit.

**Consequences.** A new `api_clients`/`api_client_keys` pair and a `lead_intake` table; an additive
`leads.sandbox` column; a new external authentication path to test and monitor; a published contract partners
will code against, so a breaking change needs a version. The intake service must stop creating a customer per
call and start matching on phone/email (`LI-R-14`), which the email channel needs anyway.

### ADR-093 — Controller and Receptionist are seeded with existing codes only; proposed codes wait

**Context.** `MD-02` and `MD-03` approve the `CONTROLLER` and `RECEPTIONIST` roles, and `SECURITY_DESIGN` §14 lists
their grants. Two of those grants name codes that are not in the catalogue — `users.manage_salespeople` and
`crm.book_appointment` — and are marked *proposed*. §4.3 requires an ADR for any change to the grant table.

**Decision.**

1. Seed both roles in migration `V19_1` (Flyway version 19.1) so the tenancy plan keeps `V20–V23` as `MD-01`
   and the ERD state it.
2. `CONTROLLER` receives the ten existing §14.1 codes: `crm.view_lead`, `crm.move_lead`, `crm.assign_lead`,
   `crm.manage_activity`, `customers.view`, `customers.manage`, `reports.view`, `reports.export`, `users.view`,
   `dashboard.view`.
3. `RECEPTIONIST` receives the three existing §14.2 codes: `customers.view`, `customers.manage`, `dashboard.view`.
4. The two proposed codes are **not** created. Until they are approved and seeded, the Controller cannot manage
   team membership through a dedicated capability and the Receptionist cannot book viewings — there is no
   booking endpoint yet either (`MS-R3`).
5. Neither role is a system role; an administrator may edit their grants at runtime (`ADR-042`).

**Consequences.** The catalogue stays at 44 codes. `crm.assign_lead` lets the Controller see every lead, which is
what `MD-02` asks for within one dealership; until tenancy lands there is only one dealership. The permission
matrix covers both roles, including the refusals `MD-02`/`MD-03` name.

### ADR-094 — Platform permissions use their own catalogue and per-person assignments, outside dealership roles

**Status.** Accepted 2026-12-14 with the final tenancy design approval (13:43); implements `MD-08`. Applied in `V20`.

**Context.** `MD-08` requires platform powers to be held only by designated individuals and to be independent of
dealership RBAC. Dealership roles are edited at runtime (`ADR-042`) and become dealership-scoped in `V22`. The
`permissions` table only admits two-segment codes (`ck_permissions_code`, `V2`).

**Decision.** A separate `platform_permissions` catalogue and a `platform_permission_assignments` table assign
platform codes directly to named users, with reason, grantor, and revocation; no platform roles. The principal holds
platform permissions apart from dealership authorities, and a separate check bean evaluates them. Platform routes run
in a `PLATFORM` database mode with no access to business tables. Detail: TENANCY_DESIGN_REVIEW_2026-12-14 §11.

**Alternatives.** Platform codes in ordinary roles: rejected — `roles.manage` would allow escalation from
dealership to platform. A "platform" pseudo-dealership: rejected — conflicts with one dealership per user and needs
RLS exceptions.

**Consequences.** Two tables in `V20`, a second authorisation path, and platform endpoints under
`/api/v1/platform/**`. No dealership role, `SYSTEM_ADMIN` included, can ever reach a platform power.

### ADR-095 — User activity is a separate, partitioned, best-effort log, not `audit_logs`

**Status.** Accepted 2026-12-14 for **storage only** (`MD-10`). What is captured, where, and who may read it are
decided later by the user.

**Context.** The user requires all user activity to be logged efficiently and visible to an administrator, without
slowing the system. `audit_logs` records security-relevant changes in the same transaction as the change, has an
append-only trigger and five indexes (`SECURITY_DESIGN` §7.2).

**Decision.** A separate `user_activity_log` table (`V21_1`): range-partitioned by month on `occurred_at`, no foreign
keys or triggers, three indexes (BRIN on time; user and dealership b-trees), route templates and public ids only.
When capture is built it is written outside the request transaction, after commit and in batches, so a slow or
failed activity write never slows or fails the user's action. Retention is by dropping whole partitions.

**Alternatives.** Write activity into `audit_logs`: rejected — every request would pay the audit write cost, and
the security trail would be buried in page views. Log files only: rejected — an administrator could not query them
in the product.

**Consequences.** Two records with different guarantees: `audit_logs` (complete, transactional, append-only) and
`user_activity_log` (high-volume, best-effort). Partition maintenance and a viewing permission are needed before
capture starts.

### ADR-142 — Leads leave the board by hand, mistakes are undone, and a customer is entered once

**Status:** Accepted 2026-12-28 (user, 10:49).

**Context.** The board showed at most 500 leads and filled from New Lead, so Won, Handover and Reserved were cut first.
A reassigned lead left its follow-ups with the previous salesperson, a lost lead kept them open, and nothing undid a
mistaken Won or Lost. Reception could enter the same person twice by typing the phone another way, and an enquiry email
with a blank name made a customer called "Email:".

**Decision.**

1. **No limit on the board** (`EP-LBC-001`). A lead leaves it only when someone hides it. The Lost list still shows the
   latest 500 and the total.
2. **Who hides.** System Admin, Sales Manager and Sales Controller, who are the holders of `crm.assign_lead` (it was
   `crm.configure`, which a controller does not hold). One lead from its page, or several with **Select leads** on the
   board or the list (`EP-LBC-030`), all or none, with an undo. Hidden leads are listed to the same people.
3. **Reopen** (`EP-LBC-029`): Sales Manager and System Admin, who are the holders of `crm.configure`. A won lead goes
   back to the stage it was won from with its clock restarted; a lost one stays in its stage with its clock running. It
   is back on the board if it was hidden. **Refused** while the customer has another open lead, because a customer has
   one at a time (`ADR-135`).
4. **Moving to Won asks first**, in the browser, wherever a stage can be changed. The server does not ask.
5. **Follow-ups follow the lead.** Assigning by hand or automatically moves the open ones of the previous salesperson to
   the new one. What another colleague is responsible for stays with them. While a lead is unassigned its follow-ups stay
   where they are, because each needs a person, and move when someone gets it.
6. **Follow-ups close with a lost lead**: cancelled with "Lead marked lost", or completed when the customer had already
   arrived. Reopening opens again only those that the loss cancelled.
7. **One customer per email and phone.** Every way of writing a UK number is compared, on the profile and its extra
   contacts, mobile and landline alike. Forms that take a customer (New enquiry, walk-in, Add customer details) look the
   whole value up as it is typed (`EP-CUST-010`) and fill from the record; another number takes the details out again.
   Creating a second one is still refused with `DUPLICATE_CUSTOMER`.
8. **A name is never a label.** The email reader stops a name where the next field starts; capture drops, and the
   customer forms refuse, a name with a colon, an equals sign, an at sign or a link, or one that is only a field's label.

**Consequences.** No migration and no new permission. A role that was given `crm.configure` without `crm.assign_lead`
can no longer hide leads; no seeded role is like that. Follow-ups already left with a previous salesperson or on a lost
lead, and a customer already named "Email:", are not changed by this. Two enquiries arriving at the same instant can still
make two customers; that is not part of this decision.

### ADR-170 — WhatsApp Intake: a person decides about numbers no customer has

**Status:** Accepted 2026-12-31 (user, 15:33: *"when a whatsAP message lands that is not associated with any number or customer of the site [...] there
will be three functionality we want 1. To mark it as a lead 2. if it looks like a bad message we need to block the user 3. Or send the message to junk
or delete that"*, and 15:36: *"Yes, with permanent delete"*). Replaces answer 8 of `ADR-160` and is an exception to its answer 12. Amends `ADR-161`
points 2 and 10. Numbers 166 to 169 belong to the branch of the code review.

**Context.** Until now every unknown number became a customer and a lead by itself: suppliers, advertising and insults as well. The user wants the
sales team to decide. A first plan with four classes was turned down for these three actions.

**Decision.**
1. **What waits.** A message from a number of no customer opens nothing. Its chat waits under **New** in WhatsApp Intake, with everything the person
   writes after it. So do the chats that waited in the Inbox before: a number two customers share, a hidden one, and one WhatsApp gave to
   somebody else. Nothing changes for the number of a customer. What became a lead before this decision stays one.
2. **Who decides:** `whatsapp.use` with `crm.assign_lead`, as for matching a chat. No new permission. The menu and the bell tell only them.
3. **Lead.** A form with the name, the number and the source; a registration or email from the messages is offered, never filled in. Saving makes the
   customer and the lead, and the whole chat goes there. It is assigned by the usual rules, or to the salesperson chosen in the form. If a customer has the number or the
   email by then, they are named, and a second one is made only when the person says that somebody else shares it. Of two people who press at
   once, one makes the lead and the other is told.
4. **Block User.** Blocked in Cargem at once, and at Meta, where the person can then neither write to the number nor be written to. Meta blocks only somebody
   who wrote in the last 24 hours. Until Meta has done it, what they write goes to **Blocked** without a notice, and Cargem asks Meta again.
   **Unblock** asks Meta first.
5. **Junk.** What the person writes later goes there too, without a notice. **Not junk** takes the chat back, and **Lead** works from there.
6. **Delete** is offered only in Junk and Blocked, asks once more, and erases the messages, their files and the same messages in the saved calls from
   Meta. A blocked person stays blocked. Nothing is deleted by itself.
7. **A customer's chat is never put in junk, blocked or deleted:** the server refuses it as soon as a customer has the number. What is on a lead stays
   there permanently, as `ADR-160` answer 12 says.
8. **Staff who write first from the phone** open no chat in intake (`ADR-165`). It is there once the person answers.

**Consequences.** `V22_76` (additive), `EP-WA-015…019` in place of the list of waiting chats; no new permission, setting or dependency.
- **Meta does not say** what it answers when somebody is unblocked whom it does not block any more, nor whether blocking works for a number that is on a phone
  too. If Meta refuses to unblock, Cargem does so all the same and says that the person may still be blocked at WhatsApp.
- **Deleted messages stay in the backups** until those are overwritten, 30 days on the server (`BACKUP_KEEP_DAYS`).
- **A saved call that was cleaned no longer matches its hash.** The hash stays, so Meta's repetition of it is still recognised. Notices without a message,
  such as a changed number, are not cleaned.
- **When WhatsApp gave the number to somebody else, an empty chat stays after deleting.** Otherwise what they write next would go to the customer who
  had the number before.
- **Opening a chat in intake** does not give the person blue ticks.

### ADR-169 — A refused attempt stays in the audit log

**Status:** Accepted 2026-12-31 (user, 14:48: *"7 to 9 and the library update"*, the findings of the morning's code review). Amends
`SECURITY_DESIGN` §7.3.

**Context.** An audit row is written together with the change it describes, so that neither exists without the other. A refusal undoes
everything that was begun, and the row about the refused attempt went with it.

**Decision.**

1. **A refused attempt is saved by itself, at once,** and stays when the rest is undone. Its `outcome` is `DENIED`.
2. This covers what the rules for accounts refuse: giving somebody a role, or a role a permission, that goes beyond one's own powers; acting on
   the account of somebody who has more of them; changing roles or a status without `users.manage`.
3. The attempt is refused also when its row cannot be saved. The server's log then says so.

**Alternatives.** *Keep everything the request had begun, as a refused sign-in does:* right for a sign-in, which counts its failures; here it
could keep half a change.

**Consequences.** The row needs a second database connection for a moment. A request that the permission check at its address refuses before
anything is begun is answered with `403` as before and is not in the audit log. No migration, endpoint or permission.

### ADR-168 — An email that cannot be fetched or stored waits, and the others go on

**Status:** Accepted 2026-12-31 (user, 14:48, as `ADR-169`). Amends `ADR-102` point 4 and answers `OD-INT-4` for the mailbox. The numbers are
ours; the user did not give any.

**Context.** The reader passed an email when the database had refused it twice, and the enquiry was gone. When Microsoft could not hand one
over, the reader stopped there at every check, and nothing after it arrived.

**Decision.**

1. **Such an email waits** on a list that is saved together with the reader's place in the mailbox. Every check takes the new emails first and
   then the ones that wait.
2. **Three failures in a row end the check:** the fault is then not in the emails. What it did not reach is read at the next one.
3. **A try counts only when the same check stored another email.** While the database takes nothing, nothing is given up, however long that
   lasts.
4. **After three tries that count the email is put aside:** `FAILED`, reason `COULD_NOT_PROCESS`, with its original unless that is what the
   database refuses. Staff find it on Email intake and can add it as a lead. It is still in the mailbox too.
5. **What ends a check at once:** Microsoft refuses the app (`401`, `403`) or asks Cargem to slow down (`429`). Any other answer about an
   email is about that email. An answer that breaks off halfway ends after two minutes; there was no limit before.
6. **The mailbox card** says how many emails wait, and how many the last check put aside.

**Alternatives.** *Stop at the first failure and never pass it:* loses nothing, but one email holds up all later ones. *Try again at once a few
times:* most faults last longer than that.

**Consequences.** The list and the count are in the connector's `config`: no migration, endpoint or permission. The version before does not
know the list but leaves it there: after going back to it, what waits is taken in when this version returns.

### ADR-167 — Every email is read in one pass and within limits

**Status:** Accepted 2026-12-31 (user, 14:48, as `ADR-169`). Extends `INT-R-37`. The limits are ours.

**Context.** Every lead email waits for the one before it, and anybody can write to the mailbox. Some rules for reading a text went over the
same letters again and again, so a long text could take far longer than its length suggests.

**Decision.**

1. **Each step goes through the text once.** Twice the length takes twice the time, whoever wrote it. `EmailReadingTimeTest` holds the rules
   of every sender to that.
2. **Limits far above any real email:** 256 KB of headers, 500,000 lines, 5,000 lines that begin a part. An email beyond them is `FAILED`,
   `UNREADABLE`, and its original is kept. Parts more than ten deep are not read, a sender of more than 10,000 letters counts as none, and
   a subject is cut there.
3. **An email is read once** when it arrives, not twice.

**Alternatives.** *Look at the sender first and read only known ones:* a forwarded copy is recognised by what it quotes, so its text has to be
read. *A time limit for each email:* a slow moment of the server would then cost an enquiry, and the slow rule would stay.

**Consequences.** Real emails read as before: compared with the version before on every sample and on 100,000 samples damaged at random, where
20 differ, each with a broken link. No migration, endpoint, setting or permission.

### ADR-166 — Spring Boot 3.5.16, and newer versions of the libraries under it

**Status:** Accepted 2026-12-31 (user, 14:48: *"7 to 9 and the library update"*). Amends `ADR-004`.

**Context.** Cargem was still on Spring Boot 3.5.0 of May 2025. What came after it in that line are corrections, many of them for security, and
the server is public now. 3.5.16 of June 2026 is the last one that is free.

**Decision.**

1. **Spring Boot 3.5.16** and what belongs to that line: Spring Modulith 1.4.14, springdoc 2.8.17.
2. **Newer than what 3.5.16 brings,** because they have had security corrections since: Tomcat 10.1.63, Jackson 2.21.10, the PostgreSQL driver
   42.7.15, Log4j 2.25.6, Commons Lang 3.22.0. Bouncy Castle, which Cargem names itself, goes to 1.87. Each stays in its main version, and no
   library is added. A line in `build.gradle.kts` goes when Spring Boot brings that version by itself.
3. **Spring Boot 4 is the next step,** as a change of its own: later corrections of Spring itself come only there.

**Alternatives.** *Go to Spring Boot 4 at once:* new main versions of Spring Security, Hibernate and Jackson, all to be tried first. *Pay for
longer support of 3.5:* a yearly cost, and the same work later.

**Consequences.** No migration, endpoint, setting or permission. Open sessions and passwords carry over from the version before, and back
(tried). The API description now names the format of three email fields.

### ADR-165 — Messages staff write in WhatsApp Business on the phone

**Status:** Accepted 2026-12-31 (user, 09:15: *"we will finish setup WhatsApp today"*, and 13:43: *"But I saw some message missed"*). Amends
`ADR-161` point 12.

**Context.** Cargem's number turned out to be in WhatsApp Business on a phone and at Meta's Cloud API at the same time. Meta calls this
coexistence. It showed at 14:19: Meta refused to register the number again (*"Register endpoint is not available for SMB businesses"*). What staff
type on that phone reached the customer and never Cargem, so a chat had gaps. Meta also cuts such a number off when the phone is not used for about two
weeks ([Meta's page](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-business-app-users)), and no
messages look like a quiet day.

**Decision.**
1. **Meta passes these messages on** in calls of their own (field `smb_message_echoes`), which somebody switches on for the app at Meta. Cargem's
   WhatsApp page says when that is missing.
2. **The message stands in the chat, written by "From the phone":** Meta does not say who of the staff it was. Ticks follow Meta and files are kept, as
   for every other message.
3. **It opens no lead.** It goes on the customer's open lead, else on the one closed last, however long ago; it adds no source and brings no hidden lead
   back. Suppliers and colleagues are written to from that phone as well, and a customer who answers gets a lead anyway.
4. **Somebody Cargem does not know:** the message is kept without a lead. It shows as soon as they answer, or on a lead that is made with their number.
   Two customers with the number: the chat waits for a person, as in `ADR-161` point 2.
5. **Changed and deleted messages** arrive for such a number, from both sides. Each is a line of its own, and the message before it stays: messages are
   kept permanently (`ADR-160`, answer 12). A deletion opens no lead and no 24 hours.
6. **A status may come before its message.** It is looked at once more after 30 seconds.
7. **Unread stays unread.** An answer from the phone does not say that the lead's owner has read the message.
8. **The number itself:** its name and picture are changed on the phone. Cargem does not offer to connect it: Meta refuses, and the PIN would have been
   changed for nothing.
9. **Once an hour Cargem asks Meta whether the number is still connected.** If not, the bell tells holders of `integrations.view`.

**Consequences.** `V22_74` changes data only: Meta's calls since the first such message are looked through again, because the version before saved
them and passed them over. No new endpoint, permission, setting or dependency. Whether Meta passes these messages on is read with the app's id and secret,
which Meta wants for this one question. Not here: what was written on the phone before Meta's switch, groups, and messages typed in WhatsApp for
Windows, which Meta does not pass on.

### ADR-164 — Sign-in limits by account and by the visitor's own address, and an update restarts the web server

**Status:** Accepted 2026-12-31 (user, 10:26: *"Fix 1 to 6 and the phone search"*, the findings of the morning's code review). Amends the
limits of `SECURITY_DESIGN` §9 and `US-AUTH-009`.

**Context.** The limits on signing in and on password resets rested mostly on the internet address. Everybody in the office shares one, so a
low limit stops colleagues who all start at nine o'clock, while resets had no limit by account. Behind the Cloudflare tunnel, moreover,
every visitor reaches Cargem over the same connection. The web server reads its settings when it starts, and an update did not start it
again when only a settings file had changed.

**Decision.**

1. **Only wrong sign-ins count.** A right one is given back at once and clears the count of its account.

   | What | By account (the name as typed) | By address |
   |---|---|---|
   | Wrong sign-ins | 10 in five minutes; besides, 5 in a row lock the account for 15 minutes, as before | 30 a minute (was 5 of any kind) |
   | Password resets | 3 an hour (new) | 20 an hour (was 3) |

   What is typed is counted whether or not such an account exists, so being stopped says nothing about it.
2. **The visitor's address behind the tunnel is the one Cloudflare puts on the request** (`CF-Connecting-IP`), and it is believed only when
   the request comes in over Docker's own network. The audit log shows the same address. The settings no longer name a single Docker address,
   which Docker may change. Without the tunnel it is the address of the connection, as before.
3. **`cargemctl` starts the web server afresh** after every update, after going back to the previous version and with `apply`. Cargem is away
   for a second or two then.

**Alternatives.** *A limit by address only, set higher:* one account could still be guessed at from many places. *Lock an account for longer:*
anybody could then lock a colleague out for the day.

**Consequences.** `RATE_LIMIT_LOGIN_PER_MINUTE`, `RATE_LIMIT_FORGOT_PER_HOUR` and the new `RATE_LIMIT_FORGOT_PER_HOUR_PER_ACCOUNT` change the
numbers without a new version. The counts are in the server's memory: a restart clears them, and a second server would need a shared
count. No migration, endpoint or permission.

### ADR-163 — A hidden lead is back on the board when its customer gets in touch

**Status:** Accepted 2026-12-31 (user, 10:26). Amends `ADR-142` point 2.

**Context.** A manager hides a lead that needs nobody for now. A customer has one open lead at a time (`ADR-135`), so what they sent next
joined the hidden one, and nobody saw it.

**Decision.**

1. **Anything new from the customer brings an open hidden lead back:** an enquiry by any way in, also one a colleague enters; a reservation
   email; a WhatsApp message (`ADR-161`), also when a manager puts a waiting chat on the lead; news of their deal from a provider (`ADR-132`);
   a document signed or acknowledged; a file sent through a link.
2. **Not:** opening a document, what staff book or write down themselves, and the one-time reading of old reservation emails. A won or lost
   lead stays as it is: the next enquiry makes a new lead anyway.
3. **The salesperson who has the lead gets a task,** *"Back on the board: the customer got in touch again"*: in the bell at once, on My day,
   due within the hour. Not when they entered the enquiry themselves. A lead that nobody has stands on the board as *Unassigned*.
4. A manager can hide it again at any time.

**Alternatives.** *Make a second lead:* against `ADR-135`. *Only tell the salesperson:* the lead would still be missing from the board
and from what managers count there.

**Consequences.** No migration, endpoint or permission. Audited `LEAD_BOARD_VISIBILITY_CHANGED`, with nobody's name when the system did it.
Leads that are hidden now and have had an enquiry since stay hidden until the next one.

### ADR-162 — A payment counts once, and a deposit can be taken off a lead

**Status:** Accepted 2026-12-31 (user, 10:26). Amends `ADR-136`, `ADR-145` and `ADR-148`, and settles what `ADR-146` left out.

**Context.** The same £99 could be on a lead twice: typed in and then reported by the reservation email, or reported by two emails. The lead then
counted £99 too much, also towards Won. A deposit recorded by mistake or paid back could not be taken off. And when a lead could not be read,
the pop-up of a stage asked for a payment that might be there already.

**Decision.**

1. **An email about a payment that is on the lead adds nothing.** It is the same payment when the amount is the same and the car is the same, or
   one of the two names no car. The email's own row is kept with it, and the payment says *Same payment in a reservation email* and when.
   Another amount or another car is another payment.
2. **Removing.** A Sales Manager or System Admin, the holders of `crm.configure`, takes any deposit off an open, won or lost lead, typed in or
   reported by an email, with a reason of up to 500 characters. The emails about it go with it. It counts nowhere any more: not on the
   lead, its card, other leads on that car, or towards Won.
3. **Nothing is wiped.** It stays in the lead's **History**, and in the earlier enquiries on the customer's next lead: what it was, who
   took it off, when and why.
4. **The lead stays in its stage,** a won one too. What should follow is the manager's decision.
5. **After a removal the same amount is a new payment** when another email reports it.
6. **A correction (`ADR-146`) is matched again:** an email stays with a payment only while the amounts agree, and one that reported the
   corrected amount after the payment was typed joins it.
7. **A pop-up that takes money sends how many payments it showed.** When the lead has another number by now, such as the reservation email that
   came in meanwhile, nothing is recorded and the person looks again.
8. **A lead that could not be read:** the pop-up of a stage says so, offers **Try again** and records nothing until then.

**Not changed.** A lead that has the same £99 twice from before keeps both until a manager removes one: Cargem cannot tell them from two real
payments.

**Alternatives.** *Drop the second email's row:* its date would be lost and the same email would be read as new. *Let whoever typed a deposit
remove it:* the reason in `ADR-146` holds for taking money off as well.

**Consequences.** `V22_73`, additive. One endpoint, `EP-LBC-037`, audited `LEAD_DEPOSIT_REMOVED` with the figures and never the reason's words. The
version before does not know the new columns: after going back to it, removed and repeated payments count again.

### ADR-161 — WhatsApp chats on customers and leads

**Status:** Accepted 2026-12-30 (user, 16:02, the twelve answers in `ADR-160`) and 2026-12-31 (user, 09:15: *"we will finish setup
WhatsApp today"*). Completes `ADR-160` and amends `ADR-099` point 4: WhatsApp is now sent, SMS is still only recorded.

**Context.** Meta's calls were saved and nothing more. A message has to reach the right customer and never somebody else's chat, stay
readable for good, and be answered within Meta's rules.

**Decision.**
1. **One message store.** WhatsApp messages are `lead_messages`, so the timeline, the Inbox and search have them without a copy. Each
   also belongs to a **chat** (`whatsapp_conversations`): one per person and business number.
2. **Whose chat it is.** Meta's id of the person first, then the phone number. One customer has the number: theirs. Nobody: a new
   customer and lead, source WhatsApp, assigned as any other. Two or more customers, a hidden number nobody knows, or a number WhatsApp
   gave to somebody else: the chat **waits for a person** and is on no lead. Only a person changes the customer of a chat. *Changed
   2026-12-31, 15:36 (`ADR-170`):* a number nobody has waits as well, and all of them wait in WhatsApp Intake.
3. **Which lead.** The open lead the chat used last, else the customer's newest open lead, else the one won or lost in the last 30 days
   (with **New lead from this chat**), else a new lead.
4. **Matching and moving** is for holders of `crm.assign_lead`. Moved to another customer, a chat takes all its messages along; moved
   between leads of one customer, the old ones stay and new ones follow. *Added 2026-12-31, 14:00:* the timeline and the Inbox keep
   that; the **WhatsApp tab** shows the whole chat on each of the customer's leads, with a link to the lead new messages arrive on,
   to whoever may open both. A part of a chat looked as if messages were missing.
5. **Who reads and answers:** `whatsapp.use` (new; System Admin, Sales Manager, Sales Controller, Sales Executive) and the lead must be
   one they may open. Whoever the lead is given to sees the whole chat; the previous owner no longer does. Every answer keeps its
   writer's name; the customer sees the one shared number.
6. **Sending.** Free text for 24 hours after the customer's last message, otherwise a template Meta approved. The message is saved
   first, then Meta is asked, with no database connection held meanwhile. Pressing Send twice is one message. After a broken connection
   it says **Not confirmed** and is never sent again by itself. A tick never goes back.
7. **Nothing is sent** from a lead marked do not contact or a test lead, to a number whose chat is another customer's, or to a phone
   outside `WHATSAPP_ALLOWED_RECIPIENTS` while that list is filled in.
8. **Blue ticks** go to the customer only when the lead's owner opens the chat.
9. **Files:** photos, PDFs, voice notes and videos of up to 20 MB are fetched from Meta, checked by content and kept like every other
   file (`ADR-124`). Meta has them for 7 days, Cargem for good. Stickers and Office files are named, not kept. Each opening is audited,
   once per person and hour.
10. **The bell** tells of a new message, of one of the person's own that was not delivered after all, and tells holders of
    `integrations.view` when Meta refuses the access token.
11. **Search** in the Inbox covers every message, name, phone, email and registration.

12. **The number at Meta** is shown on Cargem's WhatsApp page with what is still missing, and connected there (`integrations.manage`) if Meta's own
    page has not done it. The PIN is not kept. Meta refuses a number that is in WhatsApp on a phone (`ADR-165`).
13. **Templates** fill in the customer's first name, the registration, the next viewing and the sender's name where they have parts of those
    names (`WHATSAPP_SETUP`, section 7).
14. **Calls for a number Cargem does not know are kept,** and handled at the first start with that number in the settings.

**Differs from the plan of 30 December:** no tables for numbers and templates. The number is a setting, and templates are read from Meta
(kept five minutes), so there is no second list to go out of date.

**Consequences.** `V22_71` and `V22_72` (additive), 55 permissions, 295 endpoints, no new dependency. **Calls saved since 30 December are
handled at the first start of this version:** on the server, what the test phones wrote then becomes real leads. Not built: files sent by
staff, templates with pictures, a notice when a customer changes their number (a new number is a new chat).

### ADR-160 — WhatsApp through Meta's Cloud API, and one webhook without CSRF

**Status:** Accepted 2026-12-30 (user, 16:02: *"Yes i agree with all the 12 questions"*, to the plan of the same day). Closes the
WhatsApp half of `OD-INT-7`; SMS stays open. Amends `ADR-099` point 4 for WhatsApp once sending is built. Numbers 152 to 157 are used
on a branch that is not merged yet.

**Context.** Staff write to customers from their own phones and Cargem only records what they type. The user wants the conversation
inside Cargem, straight from Meta, without a provider in between. Meta delivers messages by calling a public address. It has no
session and no CSRF token, and `AGENTS` §6.7 allowed no exclusion.

**Decision: the twelve answers.**
1. One shared WhatsApp number for the dealership. 2. A new number is recommended for it. 3. Real messages go to the server only, never
   to a PC. 4. A conversation follows the lead's owner. 5. Sales Managers see all. 6. Sales Controllers may use WhatsApp. 7. The owner,
   managers and System Admin can share a conversation. 8. An unknown number makes a lead, source WhatsApp, assigned as any other
   (since `ADR-170` a person decides).
   9. A message after won or lost stays on the closed lead for 30 days, with a **New lead** button. 10. Three templates to begin with,
   their wording approved by the user. 11. The customer sees blue ticks when the lead's owner opens the message. 12. Messages are kept
   permanently (`ADR-170`: a stranger's chat in junk or blocked may be deleted).

**Decision: the webhook.**
1. **One address, `/api/v1/webhooks/whatsapp`, has its own security chain:** no session, no cookie, no CSRF, only `GET` and `POST`.
   CSRF protects a browser that carries a session; this chain ignores sessions, so there is nothing to protect. Everything beside and
   below the address keeps the ordinary rules.
2. **Meta's signature is the credential:** HMAC-SHA256 of the raw body with the app secret, compared in constant time before the body
   is read. Anything else is `403` and not saved.
3. **Saved first, handled afterwards.** The body goes unchanged into `whatsapp_webhook_events`, one row for a repeated call, and Meta
   gets its `200`. Meta has no way to ask for a past call again.
4. **Receiving off, or a setting missing, answers `503`:** Meta keeps the messages and tries again for up to seven days.
5. A call for a number Cargem is not set up for is kept as `UNKNOWN_NUMBER` and never put on a customer.
6. The app secret and the verify token live in the server's `.env` only. The status screen names what is missing, never a value.
   Neither they nor a message or phone number are logged.

**Amended 2026-12-30 (user, 16:53).** The number the user gave is in use in the WhatsApp Business app: *"do not delete any chat
history"*. It is not registered with the Cloud API in any way that ends its chats. **2026-12-31:** Cargem gets
`+447414466073` (`OD-WA-1`).

**Consequences.** Migrations start at `V22_70`; the vehicle branch holds `V22_50` to `V22_60` and must be renumbered above `V22_70`,
because WhatsApp went live first. No new dependency and no new permission: the status screen uses `integrations.view`. The conversation itself
(numbers, chats, sending, media, templates, the capability `whatsapp.use`) comes with the next phases, each after the user's yes.

### ADR-159 — A handover takes a further deposit, and a lead shows the total it has paid

**Status:** Accepted 2026-12-30 (user, 09:34: *"When a lead move from viewing to handover can you add another input box to put the
deposit amount and a dropdown options of deposit received type. and as we show that £99 so after adding those deposit we will show
the accumulated value of deposit in the card"*, with a picture). Amends `ADR-136` point 5, `ADR-145` and `ADR-146` point 6.
Numbers 152 to 157 are used on a branch that is not merged yet.

**Context.** The £401 is often paid when the handover is arranged, but only Reserved / Deposit and Won asked for money. The card
showed the latest payment, so £99 and then £401 read "£401".

**Decision.**
1. The Handover pop-up also has a **deposit amount** and a list of **how it was received**: card machine, bank transfer, Stripe link
   or cash. Cash is for a Sales Manager or System Admin, as in `ADR-148`.
2. **Both are optional** (our reading; the user did not say): a handover can be booked when nothing is paid. One without the other is
   refused. The fields are there too when the handover is already in the diary.
3. The payment and the booking are kept in one step with the move, or neither is. It is a payment like any other: it counts towards
   Won and can be corrected.
4. The £99 marker shows **everything paid on the lead**: £99 and £401 read "£500". Its tooltip says in how many payments and what
   the latest was. A lead that has paid for two cars shows both together. Other leads on the car are told the total for that car.

**Consequences.** No migration, endpoint or permission. `EP-LBC-004` takes `deposit` with `HANDOVER`; a `reservation` adds `total`
and `payments`, and its `amount` stays the latest payment.

### ADR-158 — The lead page is a workspace

**Status:** Accepted 2026-12-30 (user, 13:24, after trying it on the PC: *"Great Now merge this branch and we will carry forward with
this UI"*). Asked for on 2026-12-29 (user, 14:54, with a picture of the layout: *"redesign the existing Lead Insider / Lead Details page
using the attached screenshot as the primary UI/UX reference"*, *"Preserve 100% of existing lead features, fields, actions,
integrations, API connections, permissions, and business logic"*, *"Do not modify database schemas, backend logic, or API
contracts"*). Until the user's yes it stayed on the branch `feature/redesign-lead-insider-page`. The numbers 152 to 157 belong to the
branch `vehicle-identity-29dec`.

**Context.** The page had grown one card at a time since 15 December: a header, a profile card, an overview bar, an Actions card and
six more in two columns. One well-used lead was 2,380px long on a desk and 6,840px on a phone. What happened last was spread over
two places, the messages and the History dialog.

**Decision.**
1. **Layout** as in the picture; every part and its place is in `UI_UX_SPECIFICATION` section 11.2. Existing dialogs, cards, rules and
   permission checks are used as they are, moved rather than rewritten.
2. **One timeline.** Messages, notes, stage moves, assignments, changes to the customer, corrected deposits, finance steps, documents
   shared by a link or cancelled, registrations, further enquiries, bookings done, arrivals and the loss are one list (`CRM-R-108`).
   *Messages* leaves only the conversation, and the History dialog stays. Only what the server recorded is on it; a booking that is
   still to come is under Appointments.
3. **Log a call** saves a follow-up call that is already done, with the two commands a booked call has (`ACT-R-25`).
4. **Next lead** follows the list or board column the lead was opened from. The order travels with the browser's own navigation:
   lead ids only, nothing stored.
5. **Nothing looks as if it works when it does not.** The picture shows an AI assistant, and quotes; Cargem has neither. The button is
   marked *off* and explains itself, and the tab says there are no quotes. WhatsApp and SMS say that they are recorded, not sent
   (`OD-INT-7`). The picture's tags, voice notes, editing of notes, and make, year and mileage of a car are left out: nothing in
   Cargem holds them. The car's data comes with `vehicle-identity-29dec`.
6. **Look.** Section 0 of the design source, with two things from the picture: the open tab is underlined in ink, and on a desk the
   customer's name in the bar is 17px.
7. **Phone and tablet** (`ADR-141`). The left side is a tab, Details. The large contact buttons and the **Mark lost** and **Move
   stage** bar stay. Where the page itself scrolls the timeline is newest first.

**Alternatives.** *A new look for the same cards:* keeps the length and the two places for what happened. *Leaving out what the
picture does not show* (sending an SMS, hiding from the board, correcting a deposit): refused by the request.

**Consequences.** Front end only: no migration, endpoint, permission or dependency. The page reads the board once (`EP-LBC-001`, at
most every 5 minutes) for the next lead and the site, which the lead itself does not carry. On this page *comments* are now called
*notes*; the Inbox still says comments. The places named for this page in `ADR-115`, `ADR-134` to `ADR-137`, `ADR-145`, `ADR-146`
and `ADR-149` are superseded, not their rules.

**Amended 2026-12-30** (user, 09:43, trying the page: *"Timeline are not showing the Financial approval and finance document sent in
the timeline. It shows till Idd email sent and acknowledgement notification"*).
- **On the timeline:** each step of the finance application (also in the History dialog), a document's link that was copied or opened
  in WhatsApp, and a document that was cancelled. An email names the document or template it was sent from.
- **At once.** An email sent from the Documents tab was recorded, but the timeline showed it only after a reload. Now the page reads
  the lead and its documents again after each step there. It also does so when someone comes back to the window, and when they open a
  tab and what is shown is older than 30 seconds, because the customer acknowledges, signs and uploads on a device of their own.
- **Whose lead.** The server gives documents, links and withdrawn applications per customer and does not say which lead each is of.
  Each counts for the lead that was the customer's newest at the time.
- **Withdrawn finance** is no longer in the lead's card (`EP-DOC-027`). Its steps come from the customer's documents (`EP-DOC-014`,
  `customers.view`), read only when the customer has completed an IDD.
- **Not on it,** because the server does not record it on the lead: who cancelled a document, and a file accepted or rejected.

**Amended 2026-12-30** (user, 12:15, with the left side marked on a picture: *"This area need to be tidy up, remove Open customer link
from here, make the edit button as pencil icon marked source and location should same font hight and simple same background as
location Enquiries needs to be organized as professional UI/UX designer"*).
- **Customer.** The link **Open customer** is gone; the name opens the customer's page, so nothing is lost. **Edit** is a pencil with the
  same words as its tooltip and accessible name. On this page every source is a plain chip, the same as the location; the Customers list
  keeps a colour for each source.
- **The car is one tile, one fact to a line,** always in the same order: deposit, finance, reserved elsewhere, other leads on this car. A
  line without anything to say is left out. Its label is on the left, its value on the right, and it opens what is behind it: Quotes &
  deals, Documents, the notice of `ADR-136`, or the list of other leads below it.
- **Instead of** the row of markers in different shapes and colours, and the pop-up with a red count: other leads on a car are not an
  alert, so the count is a word on its line. `BellMenu` serves bells only again.
- Pencils, copy buttons and arrows stand in one column at the right edge.

**Amended 2026-12-30** (user, 12:58, with the call buttons, the contact lines and the car's lines marked on a picture: *"1. Hide the
Call and call icon button, 2. Decrease the line gap and make the font type and size similar for both red marked box area. or make make
it professionally so it looks cleaner"*).
- **Calling is in one place.** The phone icon and **Call** are gone from the top of the page on a desk and a tablet. **Log a call**, under
  the tabs, opens the same pop-up, and the number in it dials. Every role that sees leads may log calls, so nobody loses the dial link.
  On a phone the large **Call** under the name stays, because there it places the call (`ADR-141`).
- **One text on the left.** The two boxes had one size, but two weights and two line heights (27 and 34px). Now every line of the left
  side is 13px regular and 24px from the next, the distance in the user's first picture. Grey says what a line is about; black or a
  status colour what it says. Only the headings are bold. Sizes for touch are in `UI_UX_SPECIFICATION` section 11.2, point 8.

**With `ADR-159`** (2026-12-30). The deposit line gives everything paid on the lead. It names a car only when all of it was paid for one
other than the car in the tile, and says *Deposit on 2 cars* when it was paid for several. **Quotes & deals** lists each payment with
its car. A payment taken with the handover stands on the timeline with that move.

### ADR-151 — Every step of a lead's history says who did it

**Status:** Accepted 2026-12-29 (user, 12:31: *"This was is good but did not mentioned by whom"*, and *"like this"* with a picture
of "by name (role) · at site" under a reassignment). Extends `ADR-116` from hand-offs to stage changes.

**Decision.**
1. Each step of the History ends with **by name (role) · at site**, in the form hand-offs already had.
2. What the application did by itself says **by System** and from what: an enquiry email, a reservation email, the lead API, or
   automatic assignment.
3. The role and site are those of that moment, kept with the step, so a later change of role does not alter it.
4. Older steps: the person was always recorded. The role is copied from the audit trail's entry of the same moment, and left out
   where there is none. The site is the lead's, which cannot be changed. Nothing is guessed: a step without a person says that it
   was not recorded.

**Consequences.** `V22_49`, additive; it fills only its two new columns. `EP-LBC-002` returns `actorName`, `actorRole` and
`siteName` with each stage step. No new permission: whoever may open the lead already saw the names of its hand-offs.

### ADR-150 — Quiet leads, close viewings, old review emails and the review email

**Status:** Accepted 2026-12-29 (user, 09:49, points 4, 5, 6 and 8). Closes `Q-038`, `C-4`, `C-5` and `C-6`. Amends `ADR-118`
(adds its email) and `ADR-137` (adds the 48-hour warning).

**Decision.**
1. **Quiet leads.** An open lead with an owner, nothing booked ahead and nothing recorded for 48 clock hours nudges its owner,
   and again after each further 48. When two nudges have passed with still nothing recorded (6 days), the holders of
   `crm.assign_lead` see it too. The user gave the 48 hours; "two missed nudges" is the suggestion they were told would be used.
2. **What ends a nudge:** something recorded or booked, never dismissing it. A new owner starts with the full 48 hours. It is
   worked out when asked, with no stored counter (`ENG-R-25`), and nothing is reassigned.
3. **Two viewings of the same car** that start less than 48 hours apart give a warning where the car is booked. Never a refusal.
4. **Review emails.** Every hour the system clears lead emails that have waited more than 7 days: `IGNORED`, as a person's
   Delete does, with `system_cleared_at`. Finance emails and emails that could not be read are left. The original stays.
5. **The 48-hour review counts clock hours**, as built. Its email goes at 08:00 to the holders of `crm.assign_lead`: how many
   leads passed 48 hours since yesterday and how many wait in all, with a link and no names; nothing on a morning with nothing new.
   **The server sends it, not the PC** (user, 29 Dec 12:17), because both would otherwise send it: `compose.server.yml` turns
   `CRM_REVIEW_EMAIL_ENABLED` on. Until the server's `M365_SEND_ENABLED` is true it goes to the server's Mailpit only.

**Alternatives.** *An email for each lead:* too many to read. *Refusing the second viewing:* the user said warn.

**Not part of this.** Snoozing a nudge (`ENG-R-23`), intervals per stage (`ENG-R-20`), a viewing report (`MD-20`).

**Consequences.** `V22_48`, additive. `EP-LBC-035/036`; `EP-ACT-008` takes `type`. The settings are in `application.yml`.
The first run clears every email that is already older than 7 days.

### ADR-149 — Hot, warm and cold: worked out by the system, marked by hand from the card

**Status:** Accepted 2026-12-29 (user, 09:49, point 7: *"Yes thats good and mark the lead board cards by small color and
hovering over that color user can see the state also can change the state"*). Builds `MD-18`.

**Decision.**
1. **Hot:** any one of a reservation or deposit, a visit booked in the next 7 days, a customer who came in during the last 3
   days, finance in progress or approved, two or more enquiries in 7 days. **Cold:** not hot, nothing booked, and either 14 days
   without a sign from the customer or three calls in a row not answered. **Warm:** everything else.
2. **Worked out when shown**, never stored, never from an AI or provider score. It moves no card and changes no order or stage.
3. **By hand:** a person who may move the lead can mark it. The mark keeps who, when and why, wins for 7 days, or until **Back to
   automatic**. Hot to cold needs a reason (`CRM-R-99`). Audited without the reason's words.
4. **On screen (user, 29 Dec 11:59: *"instead of this big icon can you do like color bars on the top make the color more light
   not solid"*, with a picture; it replaces the round mark of that morning):** three light bars along the top of the card, red, yellow
   and blue. The lead's own is longer and stronger, the other two short and faint, so place and length say it as well as colour.
   Hovering, tapping or the keyboard opens the state, why, and the three choices. The same bars in the Leads list; on the
   lead's page the word with its icon, in the same light colours.
5. **Sorting (user, 29 Dec 12:34):** the board's Sort, and each stage's own, also offer **Hot first**, **Warm first** and **Cold
   first**. The others stay below, nothing is hidden, and within one state the longest in the stage comes first.
6. **Calls not answered** are recorded when a call is marked done: **Customer did not answer**.

**Alternatives.** *A nightly job that stores the level:* it would be wrong until the next night and could disagree with the card.

**Consequences.** `V22_46` and `V22_47`, additive. `EP-LBC-034`. CRM learns of finance through a port that the documents module
implements. A customer's reply to a person's own mailbox is not seen, so an email without a reply counts for nothing.

### ADR-148 — What Won needs, and who enters cash

**Status:** Accepted 2026-12-29 (user, 09:49, points 1 and 2: *"no, it needs the further £401 or more"*; *"cash count towards
Won but sales manager need to enter it"*). Builds `MD-16`. Amends `ADR-145` (cash) and `ADR-142` (the question before Won).

**Decision.**
1. A move to Won, by any route, is refused until the payments recorded on the lead come to £401 or more **besides** the £99
   reservation (one payment of exactly £99).
2. What is missing can be typed in the Won pop-up and is saved with the move. The pop-up also says that the lead closes and who can
   reopen it, in place of the browser's question.
3. Every way of paying counts. **Cash** is entered only by the holders of `crm.configure` (Sales Manager, System Admin); the
   choice is hidden from others and the server refuses it.

**Consequences.** No migration. No new permission. Leads that are Won already are not touched. A caller of `EP-LBC-004` that sends
only `WON` is refused when the deposit is short.

### ADR-146 — A deposit typed in by hand is corrected with a reason, and every version is kept

**Status:** Accepted 2026-12-28 (user, 16:06, to "shall I let Sales Managers correct a mistyped deposit, with a reason?").
Closes `OD-STAGE-2`. Follows `ADR-139`, which does the same for a handover's booking.

**Context.** Since `ADR-145` whoever moves a lead into Reserved / Deposit types the amount and how it was paid. A wrong
figure could not be put right on screen: moving the lead out and back only adds a second payment and leaves the first.

**Decision.**
1. **Who.** A Sales Manager or System Admin: the holders of `crm.configure`, as for reopening a lead (`ADR-142`). No new
   permission and no change to who holds one.
2. **What.** The amount (above £0), how it was paid, or both, of a deposit typed by hand. The lead may be open, won or
   lost and in any stage, because what was paid does not depend on that. When a lead has several, the manager says which.
3. **A payment that a reservation email reported is not corrected.** The email is its record (`ADR-136`).
4. **A reason is required**, up to 500 characters, and something has to change.
5. **Every version is kept.** The move that recorded the deposit keeps the words it was saved with. Each correction is
   kept beside it: who, when, why, and the amount and the way of paying before and after. It is a step of its own in the
   lead's History, and in the earlier enquiries shown on the customer's next lead.
6. **One figure everywhere.** The lead's page, its board card, other leads on the same car and the Reserved / Deposit
   pop-up show the corrected amount.
7. **Two people at once.** The second correction is refused and that person is shown the deposit as it now stands.

**Alternatives.** *Add another payment with the right amount:* leaves the wrong one on the lead. *Let whoever typed it
correct it:* the user named Sales Managers, and a second pair of eyes on money is worth the wait. *Change it without
keeping the old figure:* nobody could tell later what was taken at the time.

**Not part of this.** Removing a deposit, for example one typed on the wrong lead: the question the user answered was about
correcting (since 2026-12-31 `ADR-162`). The deposit's registration and date are not changed either.

**Consequences.** Migration `V22_45`, additive. One new endpoint, `EP-LBC-033`, audited `LEAD_DEPOSIT_CORRECTED` with the
figures and never the reason's words. A lead and its earlier enquiries now list their deposits. Whoever is given
`crm.configure` in future can correct deposits too.

### ADR-145 — A stage asks for its details when a lead is moved into it

**Status:** Accepted 2026-12-28 (user, 13:41 and 13:49; questions answered 13:54). Supersedes `ADR-112` §2.

**Context.** A move recorded only who moved the lead and when. The user asked that it also record what happened: how the
customer was contacted, what deposit was paid and how, and when the viewing and the handover are, with reception seeing
the last two in the diary.

**Decision.**
1. **The pop-up belongs to the stage a lead lands in, not to the move.** What a stage asks for is fixed by its code, so it
   holds after the order or a title is changed (`ADR-144`). A stage that is skipped asks nothing.

   | Stage | Asks for | Kept in |
   |---|---|---|
   | `QUALIFIED` (Commu. Started) | At least one of email, SMS, WhatsApp and call; an optional note | The stage history row |
   | `RESERVED_DEPOSIT` | An amount above £0, and card machine, bank transfer, Stripe link or cash | `lead_reservations`, with who recorded it |
   | `BOOKING_VIEWING` | A day and a time | A booking of type `TEST_DRIVE`, now titled **Test Drive / Viewing**, 30 minutes |
   | `HANDOVER` | A day and a time | A booking of type `HANDOVER`, 60 minutes |
   | `NEW_LEAD`, `WON` | Nothing | |

2. **One step.** The details and the move are saved in one transaction by the existing stage command (`EP-LBC-004`), which
   refuses a move without them. Cancelling the pop-up leaves the lead where it was. The arrow, a drag, the lead's page and
   **Move stage** on a phone all open the same pop-up.
3. **Nothing is recorded twice by accident.** A payment already on the lead, or a viewing or handover already booked from
   today on, is shown instead of asked for, with a tick box to add another. How the customer was contacted is asked every
   time a lead lands in Commu. Started.
4. **The bookings are Schedule bookings** (`ADR-137`), made by the same service: with the lead's salesperson, or with
   whoever moves the lead when it has none who can be booked, for the lead's primary registration. Reception sees them in
   the diary, marks the customer arrived and edits them as any other. A lead without a registration can still be booked
   this way, and the same car at the same time is a warning (`ACT-R-18`).
5. **No new permission.** Whoever may move a lead (`crm.move_lead`) may record these details, cash included. This settles
   `C-2` for the deposit typed on a lead; entering cash on an invoice stays with Sales Managers (`MD-15`).
6. **A reservation email** still moves its lead by itself and asks nothing, because it records the money (`ADR-136`).
7. **The board card** has one arrow, forward, in the middle of its foot. A lead goes back by dragging, or with Move stage,
   and still asks first. **Mark lost** is under the names on the lead's page.

**Not part of this.** A deposit is not required before Won (`MD-16`, waiting for `C-1`); there is no viewing report and no
48-hour gap between viewings (`MD-20`).

**Consequences.** Migration `V22_44`, additive. No new endpoint, permission or dependency; the calendar is our own
component. A caller of `EP-LBC-004` that sends only a stage code is refused for these four stages. The green amount on a
lead is its latest payment, not a total. A payment typed wrongly cannot be corrected on screen; the way to correct one is
still to be decided (`OD-STAGE-2`).

**Amended 2026-12-28** (user, 14:48), on point 7: the arrow is at the right end of the card's stage and follow-up line, not
in the middle of its foot. The salesperson's short name moved up beside the registration, so the card has no foot on a PC.

**Amended 2026-12-28** (user, 16:06), on the consequences: a deposit typed wrongly is now corrected on screen by a Sales
Manager or System Admin (`ADR-146`).

### ADR-144 — Reserved / Deposit comes before Booking / Viewing

**Status:** Accepted 2026-12-28 (user, 13:04): *"first New Lead, after that Commu. Started, Reserved / Deposit, then
Booking / Viewing, then Handover, then Won / Sold"*. The title stays "Booking / Viewing".

**Decision.** `V22_43` swaps the two positions on the lead board where the shipped order is still in place. Codes,
history and probabilities are unchanged.

**Consequences.** Everything that reads the order follows it:
- A reservation email still moves an open lead forward only, so a lead already in Booking / Viewing stays there.
- A lead in Booking / Viewing now counts as "Reserved / Deposit or later": it shows its £99 marker, and the
  48-hour review treats it as having secured a reservation. The six leads in Booking / Viewing on the day of the change
  reached it under the old order, so they count too.
- Moving a reserved lead to Booking / Viewing is a move forward and asks nothing; moving it to Commu. Started or New
  Lead still asks first.
- The lead History no longer labels a move "onward" or "back", because older moves were made under the old order
  (`CFG-R-18`).

**Amended the same day (user 13:13).** The order of the working stages is also a setting: the Stage targets screen
moves a stage up or down (`EP-LBC-032` `order`), warns that the order decides what counts as moving on or back, and
keeps a final stage last. The change is audited `SETTING_CHANGED`. This replaces `ADR-143` §2's "the order is not a
setting".

### ADR-143 — Lead stage targets in clock hours, set on screen

**Status:** Accepted 2026-12-28 (user, 12:36). Amends `ADR-084` for the lead board.

**Context.** The client asked for each lead stage's target to be set "in the backend" and counted in clock hours, not
business hours: New Lead 48, Commu. Started 48, Booking / Viewing 48, Reserved / Deposit 24, Handover 24. The board had
a day limit per stage (`max_days`, `ADR-084`) fixed by a migration.

**Decision.**
1. `pipeline_stages` gains `target_hours` (null when the stage has no target; a final stage never has one),
   `warning_hours` (default 12) and `version`. On the lead board a stage with `target_hours` is judged in clock
   hours: *due soon* when `warning_hours` or fewer are left, *overdue* once the target has passed. `max_days` stays for a
   stage without hours. Nothing is moved automatically, as before.
2. A holder of `crm.configure` (System Admin, Sales Manager) changes each stage's title, target and warning hours on the
   board's **Stage targets** screen (`EP-LBC-031`, `EP-LBC-032`). All or nothing, with each stage's version; every
   changed stage is audited `SETTING_CHANGED`. The order and codes are **not** settings.
3. The board card shows time in the stage in hours under two days, and in days after that; the column shows its target.
4. Each stage title opens the Leads list filtered to that stage; the Stage filter on that list is shown to everyone.
5. "Qualified — Communication Started" is retitled **"Commu. Started"** where the shipped title is still in place.

**Not part of this.** The separate 48-hour review of a lead counts *business* hours (user, 28 Dec 10:33) and is not
built. Whether Reserved / Deposit comes before Booking / Viewing was asked and is not changed here.

**Consequences.** Migration `V22_42`, additive. No new permission. The stuck-lead query (`findOlderThan`) still reads
`max_days` and has no caller.

### ADR-147 — Colour schemes, dark mode, and the registration plate

**Status:** Accepted 2026-12-28. The user asked (16:05) for *"color scheme and light and dark mood switching on the top"*,
with a picture of a Theme pill holding four two-tone swatches and a sun switch, and (16:10) for registrations drawn like
a white plate with a blue band. Amends `ADR-072` (Ocean Teal is the default, no longer the only palette in use) and
`ADR-141` §2 (the plate is no longer yellow).

**Decision.**
1. **Four schemes**, those of `SKILL.md` §3: Lime, Lilac, Peach and Teal, each in light and dark. Light Teal stays the
   default and is unchanged.
2. **`ADR-141` still holds in each scheme**: one accent, deep enough to carry white text in light mode, on near-neutral
   surfaces. The pastels of the skill are the swatches, soft fills and chart series; as button colours they fail contrast.
3. **Status colours are the same in every scheme**: red late, amber due soon, green reserved or done. Peach takes a brown
   accent so that it is not read as red or amber.
4. **The control** is in the top bar left of the bell. A phone has it on **More**, because its top bar is for the bell
   and the profile. From 768 to 1099px the profile and Log out buttons show their icons only, to make room.
5. **Kept in the browser** (`cargem.palette`, `cargem.theme`), as the collapsed sidebar is; the choice does not follow a
   person to another device, and people who share a browser share it. Applied before the first paint.
6. **Paper is always light**: dark values are inside `@media screen`.
7. **The plate** is white with a blue band and black letters in every theme, wherever a registration stands on its own. A
   registration inside a sentence stays text. The zero has no slash, as on a real plate.

**Alternatives.** Keeping the choice on the user's account: needs a migration and an endpoint; can be added later without
changing the control. Following the device's own dark setting: not asked for, and it would change the look for people who
chose nothing.

**Consequences.** Frontend only: no migration, endpoint, permission or dependency. `tokens.test.ts` checks the contrast
rules for all eight combinations. The count on a bell now passes contrast in dark mode, which it did not before.

### ADR-141 — The Cargem look, and a phone layout that works like an app

**Status:** Accepted 2026-12-24. The user asked (12:26) for the CRM to be *"more clean, nice and smooth"*, after an Apple
design file, with a phone version that *"feels like an mobile application"*, and accepted the preview (12:41: *"i want all
the functionality works but i like your proposed design, for both mobile and desktop"*). Amends `ADR-072`: its precedence
rule and Ocean Teal stay; its typefaces and pastel accent do not.

**Decision.**
1. **Type.** Apple devices use their own system font. Everywhere else uses Inter, self-hosted (OFL) as the fonts before it
   were. Apple's fonts are licensed only for apps on Apple devices, so they are never served. Funnel Display and
   Schibsted Grotesk go.
2. **Colour.** One deep teal (`--color-accent`) marks what can be pressed or is chosen. Registrations are number-plate
   yellow. Red and amber mean late and due soon. Everything else is black, grey or white.
3. **Shape.** White cards without border or shadow on a grey canvas, 18 px corners, pill buttons, no capitals headings.
4. **Phone (below 768 px).** Bottom tabs (My day, Leads, Diary, Messages, More) replace the sidebar; the board shows one
   stage at a time and cards move with **Move stage** instead of dragging; the lead page has Call, WhatsApp, Email and
   Schedule under the name and Mark lost and Move stage at the foot; dialogs open as sheets; the inbox and chat show the
   list or the conversation; the Diary opens on the day with the week as a strip.
5. **Home screen.** A web manifest and icons let staff add Cargem to a phone's home screen. There is no service worker:
   nothing is cached offline, so customer data is not left on a lost phone.
6. The rules live in `SKILL.md` §0, the values in `tokens.css`, the phone layout in `phone.css`.

**Amended 2026-12-24** (client, 14:32 and 14:45): the lead cards on the board have square corners, on a computer and a
phone; nothing else on the page does. A narrower card without Mark lost (`00de17b`) was tried and withdrawn at the user's
request, so `ADR-112` stands: Mark lost stays on the board card.

**Amended 2026-12-28** (user, 13:41): Mark lost moved from the card to the lead's page after all (`ADR-145`).

**Unchanged.** Every function, permission, route, API and business rule. No dependency was added. The phone calls the same
endpoints with the same checks; Email opens the lead's own form, so what is sent is still recorded.

### ADR-140 — Only reception and managers book for someone else

**Status:** Accepted 2026-12-24 (the user, 11:24: *"What ever type of booking is done it needs to be done by the user who
logged in so i am not sure about the with dropdown option"*; 11:32: *"it for reception and managers only"*; 11:36: *"yes"*
to the new capability held by Receptionist, Sales Manager, Sales Controller and System Administrator). A new capability
and its grants are a security change (AGENTS §11.2); these answers are its approval. Amends `ADR-137` and `ADR-138`.

**Decision.**
1. New capability `diary.book_for_others` (`V22_41`), granted to Receptionist, Sales Manager, Sales Controller and System
   Administrator. An administrator may grant it to another role (ADR-042).
2. Only its holders get the booking form's **With** choice (`EP-ACT-001` returns no `responsible` list otherwise) and may
   name someone else on `EP-ACT-002` (`422` otherwise).
3. Everyone else books as themselves: Logistics and Workshop (who hold `diary.use` only) and salespeople. A holder who
   leaves **With** empty keeps the earlier rule: themselves if they work follow-ups, else the lead's salesperson.
4. Who made a booking was already kept (`created_by`); this decides only who it is **with**.

**Before.** Since `ADR-138` every holder of `diary.use` or `crm.assign_lead` had the choice, so Logistics and Workshop
could book for anyone, and a Logistics booking without a choice went to the lead's salesperson.

### ADR-139 — A handover is edited with a reason, and every edit is kept

**Status:** Accepted 2026-12-24 (the user, 09:34: *"Add Edit functionality in Schedule functionality for Handover categories
also add the reason for edit and keep the history of edit"*).

**Decision.**
1. A vehicle handover that is still open has an **Edit** button on the lead's Schedule card and in the Diary. It changes the
   date, start and end time, vehicle registration and notes. The responsible person and the type are not edited here.
2. A **reason is required** for a handover (`EP-ACT-003` refuses one without it, `422 VALIDATION_FAILED`). Any other
   booking may send a reason; without one it is rescheduled as before and nothing is kept.
3. Every edit with a reason is kept in `crm_activity_edits` (`V22_40`) in the same transaction: who, when, the reason,
   and the start, end, vehicle, title and notes before and after. `EP-ACT-012` lists them newest first to anyone who may
   see the booking; the dialog shows them under the form.
4. The audit event stays `ACTIVITY_UPDATED` with `{"changed": true, "dueAtChanged", "reasonGiven"}`; the reason and
   notes are never in the audit trail (SECURITY_DESIGN §7.2).

**Legacy.** No equivalent is recorded for the FileMaker system; the history is new.

### ADR-138 — Logistics and Workshop roles, the arrival alert to the Sales Controller and System Admin, notes as tasks, walk-ins

**Status:** Accepted 2026-12-21 (the user, 16:55, answering the five questions `ADR-137` left open: *"5. warn 4. Make that
as Tasks 3. booking's owner and the lead's salesperson, sale controller and system admin 2. yes, for walk in customers
1. Yes"*). Two roles and a capability are a security change (AGENTS §11.2); this answer is its approval. Amends `ADR-137`
points 2, 5 and 6 and its "not decided here"; adds `ACT-R-19…22`; closes `OD-ACT-4…6`.
**Decision.**
1. **Logistics and Workshop** (`LOGISTICS`, `WORKSHOP`, new roles, not system roles): `diary.use`, `inventory.view`,
   `dashboard.view`, `chat.use`. They see, book and are booked in the diary and mark arrivals; they do not open the
   customer's profile or the lead (no `customers.*`, no `crm.*`), so in the diary the customer's name is not a link for
   them. A booking can be **with** anyone who works follow-ups or uses the diary, so a handover can be with Logistics.
2. **Who is told a customer arrived:** the person the booking is with, the lead's salesperson, and every holder of the new
   capability `diary.arrival_alerts` (System Admin and Sales Controller). Each person's **Seen** is their own
   (`crm_arrival_seen`), so one person dismissing it does not hide it from the others. `crm_activities.arrival_seen_at`
   (`V22_38`) is no longer read and is kept (additive only). The banner names who the booking is with. No chat message.
3. **A note is a task.** The **Note** tab saves a task in the diary (type Task, title "Note" unless one is given, the note
   as its description, a date and a time), on the lead or on the customer. It no longer writes a comment on the lead's
   communication. A comment on a lead is still written from the lead's communication, as before.
4. **Walk-ins.** Reception books as `ADR-137` point 5 said. When the customer is not found, **New walk-in customer** in the
   dialog creates them (`EP-CUST-001` with first name, last name and a mobile or email; the usual duplicate refusal), then
   the booking is made on them.
5. **The same car twice** stays a warning, not a refusal (`ADR-137` point 8, confirmed).
**Consequences.** `V22_39` (two roles with four grants each, `diary.arrival_alerts` to two roles, `crm_arrival_seen`).
`EP-ACT-009` and `EP-ACT-010` accept `diary.use` and `diary.arrival_alerts` as well as `crm.manage_activity`. The
permission catalogue is 53; there are 13 seeded roles.

### ADR-137 — Schedule: one booking dialog with a tab per kind, a shared diary, and "customer arrived"

**Status:** Accepted 2026-12-21 (the user, 16:25, with three screenshots of a *Create Event* dialog: *"create a new
functionality and called Schedule … Meeting, Test drive, follow up call, Vehicle Handover, Notes or Tasks. on each tab
interface will be different … associated with customer profile and with leads … bring [the follow-up card] on here …
this will create diary that will be shared among the Receptionist, Logistic, Workshop and other users … when the
customer arrive on premisses, she can notify through the system that customer arrived … Receptionist can see the customer
profile, and if some data missing she can fill that up"*). The grant of a new capability to four roles is a security
change (AGENTS §11.2); this request is its approval for the Receptionist and the managers. Extends `ADR-106` (follow-ups)
and `M-BOOKING` §1 (the diary is one list with filters). Adds `ACT-R-9…18`.
**Context:** follow-ups (`crm_activities`, `ADR-106`) already held calls, meetings, emails and tasks on a lead, with a
reminder, My day and the reminder banner. There was no test drive or handover, no end time, no booking without a lead,
no view of everyone's bookings, and reception (no `crm.*` capability, `ADR-093`) saw none of it.
**Decision.**
1. **One store.** A booking is a `crm_activities` row; nothing is duplicated. Two types are added, **Test drive** and
   **Vehicle handover**, and **Call** is labelled **Follow-up call**. `activity_types.on_premises` marks the types where the
   customer comes in (meeting, test drive, handover).
2. **The dialog.** A **Schedule** button on the lead page (header and the Schedule card, which replaces the inline
   follow-up form), on the customer profile, and **New booking** in the diary open one dialog with a tab per kind. Meeting:
   title, date, start, end, description, vehicle (optional). Test drive and handover: date, start, end, description,
   vehicle (required; a hint to bring the driving licence on a test drive). Follow-up call: what it is about, date, time.
   Task: title (required), date, time, description. Every kind: who it is with, the reminder. **Note** writes a comment on
   the lead's communication (`EP-LBC` messages, channel `NOTE`) and is not in the diary.
3. **Customer and car.** A booking belongs to a lead or, when the customer has no open lead, to the customer
   (`crm_activities.customer_id`; `lead_id` becomes optional). Booked on a customer who has an open lead, it goes onto that
   lead (`ADR-135`: one open lead per customer). The vehicle defaults to the lead's primary registration (`ADR-134`).
4. **The diary.** `diary.use` (new) opens **Diary** (`/crm/diary`): every booking of the dealership by day or week,
   filtered by type, with the customer, the car, who it is with and any arrival. Granted to System Admin, Sales Manager,
   Sales Controller and Receptionist. A Sales Executive keeps their own bookings (My day, the lead page).
5. **Reception books.** A `diary.use` holder may book on any customer and choose who the booking is with (any colleague
   who works follow-ups); without `crm.manage_activity` of their own, the booking defaults to the lead's salesperson and
   otherwise must name someone. Booking does not open the lead to them: the lead stays `404` (`ADR-093`).
6. **Customer arrived.** For an open on-premises booking, reception presses **Customer arrived**: `arrived_at` and
   `arrived_by` are recorded once, audited `ACTIVITY_ARRIVAL_RECORDED`. The person the booking is with and the lead's
   salesperson see a green **Customer arrived** banner on every page (checked every 30 seconds, for 12 hours) until they
   press **Seen**.
7. **The profile.** The customer's name in the diary opens the customer profile, where reception fills in what is missing
   (`customers.manage`, `customers.edit_details`, `ADR-104`, `ADR-115`; unchanged).
8. **The same car twice.** When a test drive, handover or meeting names a car already booked at an overlapping time, the
   dialog warns (the other booking's type, times and person, never its customer) and still allows it.
**Not decided here (the user was asked, 16:2x):** Logistics and Workshop roles do not exist yet; whether to create them
with diary access; whether reception should only see, not book; who else the arrival reaches (a chat message as well).
Until answered the defaults above apply.
**Consequences.** `V22_38` (additive: two types, nine columns, `lead_id` optional, the capability and four grants).
`EP-ACT-001` takes `customerPublicId`; `EP-ACT-002` takes `customerPublicId`, `endsAt`, `description`, `vehicleRegistration`,
`vehicleDescription`, and `subject` becomes optional; `EP-ACT-003` takes `endsAt`; `EP-ACT-001…005` accept `diary.use`.
New `EP-ACT-006…011`. The permission catalogue is 52.

### ADR-136 — A reservation email moves its lead to Reserved / Deposit; other leads on that car are told

**Status:** Accepted 2026-12-21 (the user, 13:05, after reading the email intake: *"push that lead to reserve stage
automatically and make a marker £99 reserved like >IDD marker"*, and for the other leads on that registration *"can see
that a notification that one another lead have reservation for that registration"*). The automatic stage move is a
workflow change (AGENTS §11.2); this request is its approval. Builds on `ADR-135` (where an email lands) and `ADR-118`
(Reserved / Deposit is the stage that counts as a reservation secured). Adds `LEAD-R-35` and `INT-R-49`.
**Context:** ClickDealer sends *"A customer made a reservation!"* when a customer pays a reservation online (£99 in every
email seen). The intake read it as an ordinary enquiry (`CLICKDEALER_OTHER`): the email went onto the customer's open
lead as a message, and the amount, the date and the fact of the reservation were lost. 37 such emails had been received
on the local system by 21 Dec.
**Decision.**
1. **Which emails.** From `noreply@clickdealer.co.uk`, a subject beginning *"A customer made a reservation"* is the format
   `CLICKDEALER_RESERVATION`: the customer and registration are read by label as before, plus **Reservation Amount**
   (required, above £0) and **Reservation Date** (day/month/year and time, London time; the email's own time when it has
   none). Without an amount it stays an ordinary enquiry. A *request* to reserve with nothing paid (Auto Trader's
   "Reservation request" lead type, the ClickDealer website's "Application to reserve", eBay's reserve box) is an
   ordinary enquiry.
2. **Where it goes.** The email is captured exactly as any email (`ADR-135`): onto the customer's open lead, or a new
   lead. The reservation is then recorded on that lead (`lead_reservations`: registration, amount, reserved at, the
   email), once per email.
3. **The stage.** An open lead in a stage before **Reserved / Deposit** moves there: a stage-history row with no actor
   and the reason *"Reservation email"*, and a `STATUS_CHANGED` audit event (`by: "reservation email"`; its actor is
   whoever put the email through by hand, none for the mailbox). A lead already at Reserved / Deposit or
   further on (Handover) stays where it is. The system never moves a lead backwards and never touches a won or lost lead
   (after a win or a loss the reservation opens a new lead, `ADR-135` rule 3, and that lead moves). A dealership that
   switched the stage off keeps the reservation and nothing moves.
4. **Reserved.** A lead counts as reserved while it has a recorded reservation, is not lost and stands at Reserved /
   Deposit or later (Handover, Won). Staff who move it back (the customer cancelled) or mark it lost take it out of
   reserved; the recorded reservation stays as history.
5. **The marker.** A reserved lead shows **"£99 reserved"** (the amount, a pound icon, the palette's accent colour)
   beside the IDD and finance markers on its board card, and in the lead page header; hover or focus gives the
   registration and date. A collapsed board card still shows the reservation markers (its IDD and finance markers
   only when opened).
   **Amended 2026-12-21 (user 14:02):** the marker shows the amount only (**"£99"**, no word), green, with the pound icon;
   on the lead page it sits under the customer's name and status line, not among the header buttons.
6. **The other leads.** Every other **open** lead that has the reserved registration among its registrations (primary
   or not) shows **"Reserved elsewhere"** on its card and a notice on its lead page: the registration, amount and date,
   and who holds the reserving lead. The reserving lead's customer is never named; a link to it is given only to whoever
   may open it (its holder, or a caller with `crm.assign_lead`). It shows while the reserving lead is open and reserved:
   once that lead is won, lost or moved back before Reserved / Deposit, the other leads no longer show it.
   **Amended 2026-12-21 (user 15:29):** several leads may reserve the same car; nothing refuses a second reservation. A card shows one
   **"Reserved by {first four letters of the salesperson}"** marker per other reserving lead (up to five, newest first;
   "Reserved · unassigned" when nobody holds it) instead of one "Reserved elsewhere". A reserved lead's page shows,
   beside its **£99** under the customer's name, **"Also open: …"**: every other open lead on the reserved car (not hidden
   from the board, up to 20), by the first four letters of its salesperson, "(reserved)" when it holds a reservation
   too, and a link only for whoever may open it. Never the other customers.
7. **Not a stock reservation.** No vehicle is reserved and no vehicle status changes; no deposit is recorded as a
   payment. `vehicle_reservations` and the reservation rules of `WORKFLOWS` (MS-4) are untouched.
**Alternatives considered.** Move the lead without recording the reservation: the marker and the other leads' notice
need the registration and amount. Reserve the stock vehicle as well: a sales-module decision with its own rules
(`OD-003`), not asked for. An in-app pop-up for the other leads' salespeople, like the assignment notice: more than was
asked; the card marker and the lead page notice are the notification.
**Consequences.**
- New table `lead_reservations` (`V22_37`), additive. `LeadCard` and `LeadDetail` gain `reservation` and
  `reservedElsewhere` (`EP-LBC-001/002/025` amended); no new endpoint, capability or permission.
- The 48-hour review (`ADR-118`) treats a lead moved by a reservation email like one moved by staff.
- Only emails received after this change are read for a reservation. The emails already received stay as they were;
  applying them to their leads is a separate, one-off step that needs approval (it moves existing leads).
  **Amended 2026-12-21 (user 14:07, approved):** the one-off step is `ReservationBackfill`, run at start-up while
  `RESERVATION_BACKFILL_ENABLED=true` (off by default; on for one start, then off). It reads every received email that
  became a lead again and records each reservation email once, through the same path as a new email; a lead a person
  moved after the email arrived keeps the stage they chose. On the local system it recorded 37 and moved 34 open leads
  to Reserved / Deposit; the other 3 were lost and stay lost.
- A Sales Executive sees the name of the colleague who holds the reserving lead, as with `ATTACHED_ELSEWHERE`
  (`ADR-135` rule 5), and nothing else about it.

### ADR-135 — The client's lead flow: one open lead per customer; a new lead only after a win or a loss

**Status:** Accepted 2026-12-21 (client review, relayed by the user at 12:07: *"If a lead came in form same customer
matching email address or phone number system will not open a new profile or no new leads"*; answers at 12:19:
*"remove the "choose primary source" option"*, *"any enquiry after a lost lead open a new lead straight away"*, and for a
won lead *"a new enquiry also open a new lead … system must not open a new profile"*). Supersedes `ADR-133`, `ADR-111`
§1, and `ADR-134` §2 (choosing the source) and §4 (credit). Amends `LEAD-R-11`, `LEAD-R-33` and `INT-R-28`.
**Context:** the client reviewed `ADR-133` and `ADR-134` (built that morning, never released) and restated the workflow
as four rules. `ADR-133` opened a second lead for a known customer's new source or registration, and `ADR-111` held
the rest of a known customer's emails for review; the client wants neither while the customer has an open lead.
**Decision.** On every channel (automatic email, the lead API gateway, the partner API, staff **New enquiry**), through the
one capture rule (`LeadCaptureService`, `MD-14`):
1. **A new email or phone** (no customer holds it): a new profile and a new lead. Unchanged.
2. **One customer matches and has an open lead:** no new profile and **no new lead**. The enquiry goes onto that lead
   (the one already about this registration, else the newest open one):
   - a. its **source** is recorded as a source touch (`INT-R-47`); the lead keeps the source it came in on as its
     **primary source**, which nobody chooses (the choice built under `ADR-134` is removed: `EP-LBC-027` takes a
     registration only), and the sales reports credit it (`leads.source_id`) as before `ADR-134`;
   - b. its **registration** joins the lead's registrations (`lead_registrations`, origin `ENQUIRY`) without changing
     the primary one, and becomes a vehicle of interest of the customer; staff with `crm.move_lead` add a registration
     or make another one primary (`EP-LBC-026/027`, `ADR-134` §1 and §3, unchanged);
   - c. its **message** is added to the lead's conversation, on every channel; the partner API now does this as well.
3. **One customer matches and none of their leads is open** (each was won or lost, at any point, with no waiting
   period): a **new lead on the same profile**, the incoming source and registration its primary ones, assigned and
   announced like any new lead; rule 2 then applies to it. From the new lead, whoever may open it (the Sales Executive it
   is assigned to, a Sales Manager, an administrator) reads the customer's **earlier enquiries** (`EP-LBC-028`): their
   messages, status changes, sources, registrations, who had each and how it ended. This is a read through a lead the
   caller may already open; it opens nothing else: an earlier lead that was a colleague's still answers `404` to a Sales
   Executive and cannot be changed by them.
4. **Two or more customers match:** automatic email waits for review with reason `SEVERAL_CUSTOMERS` (was
   `EXISTING_CUSTOMER`, which is no longer set); on the other channels the lead is made without a customer, as before
   (`LEAD-R-12`).
5. **Staff capture onto a colleague's lead:** when the open lead belongs to someone the caller may not see, the reply is
   `200` with `outcome: ATTACHED_ELSEWHERE`, carrying only the lead's `publicId` and `assignedUserName`; the
   enquiry is on that lead. The form says whose lead it is and does not open it.
**Alternatives considered.** Keep `ADR-133` (a second lead for a new source or registration): rejected by the client,
one open lead per customer. A waiting period after a lost lead before a new one opens: the client said none. Letting a
Sales Executive open the earlier leads themselves: more than was asked; the read through the current lead is enough.
**Consequences.**
- `leads.primary_source_id` (`V22_36`) is no longer read or written. It stays a nullable, unused column; removing it is
  a contract migration for a later release, which needs approval (AGENTS §11.2). It was never released.
- Items already held as `EXISTING_CUSTOMER` become a lead under these rules with **Try again** or **Add as lead**.
- The partner API keeps `status: DUPLICATE` for an enquiry put on an open lead: the partner contract is unchanged.
- A Sales Executive now reads a colleague's earlier conversation with a returning customer. The client asked for exactly
  this; it is recorded here as the access decision (`SECURITY_DESIGN`, `EP-LBC-028`).

### ADR-134 — Several registrations on a lead; the primary registration and source

**Status:** §2 (choosing the source) and §4 (credit) **superseded by ADR-135**: the source a lead came in on is its
primary source, and the reports credit it. §1 and §3 stand. Accepted 2026-12-21 (client, 11:16: "there should be a way to integrate a new vehicle registration number while
the lead is open … then the leads will complete with that registration … select any registration number or source primary
if multiple are there otherwise the incoming one will be primary"; 11:27: "Credit goes only the winning source but till then
system should keep records of all the existing sources").
**Context:** a lead had one registration (`leads.vehicle_vrm`) and one source (`leads.source_id`); other sources were
recorded as touches (`INT-R-47`) but the reports credited `source_id` only.
**Decision.**
1. `lead_registrations` (`V22_36`) lists every registration a lead has had: the enquiry's (`ENQUIRY`) and any added by
   staff (`STAFF`). `leads.vehicle_vrm` stays and **is the primary registration**, so the board, search, repeat-email
   attachment and stock matching are unchanged. `leads.intake_vehicle_vrm` keeps the one received and never changes.
2. `EP-LBC-026` adds a registration to an **open** lead (optionally primary); it also becomes a vehicle of interest of
   the customer and is linked to stock when exactly one vehicle matches. `EP-LBC-027` chooses the primary registration
   (one already on the lead) and/or the primary source (the source it came in on, or one that touched it). Both need
   `crm.move_lead` (Sales Executive, Sales Manager, Sales Controller, System Admin) and are audited
   (`LEAD_REGISTRATION_ADDED`, `LEAD_PRIMARY_CHANGED`). With nothing chosen, the incoming one is primary.
3. A closed lead keeps its primary registration and source: the lead is **won with its primary registration**.
4. **Credit:** every source stays on the record (touches); the sales reports (`EP-CRPT`) count a lead under
   `COALESCE(primary_source_id, source_id)`, so only the primary source at the time of the sale is credited.
   `leads.source_id` (the source it came in on) is not changed.
**Not changed:** the board's Source filter and card tag still show the source the lead came in on.

### ADR-133 — A returning customer's new enquiry is a new lead on the same profile

**Status: Superseded by ADR-135** (2026-12-21, the client's review; never released). Was: Accepted 2026-12-21 (client,
11:16). Amends `ADR-111` §1; does not supersede it.
**Context:** a ClickDealer email for LY19GZN from a customer first captured from Carwow for BW69JGX was held as
Duplicate. The client: the match is right, but "system should open a new lead with same profile instead as the source and
the vehicle registrations are different". `ADR-111` was made for CarGurus phone calls, one email per call, same source
and no registration.
**Decision.** In automatic email intake, when the email or phone matches exactly one customer:
1. a registration none of that customer's leads (open or closed) had, **or** a source none of their leads or source
   touches had, is a **new enquiry**: a new lead on the same profile (`customer_match` `MATCHED`), assigned and
   announced like any new lead;
2. the same registration as an open lead is attached to it, as before;
3. otherwise (same source, and no registration or one already enquired about) it is held as Duplicate (`ADR-111`).
Two or more matching customers are always held (`LEAD-R-12`). Staff capture and the partner API are unchanged.
**Consequence:** a held item can be re-run with **Try again** and is imported under this rule.

### ADR-132 — A lead API gateway: provider adapters, Autotrader deals pulled first

**Status:** Accepted 2026-12-21 (owner, 09:50: *"I approve decisions D1–D5 in section 8"* of
`docs/journal/2026-12-21-lead-api-gateway-plan.md`). Builds on `ADR-069`, `ADR-091` and `ADR-092`; supersedes none.
**Context:** Autotrader's lead emails carry no customer contact (LEAD_EMAIL_FORMATS §2); its Deals API does (name,
email, phone, reservation, appointment, buying signals). CarGurus offers to push leads as ADF XML. More providers
will follow. The partner JSON API (`ADR-092`) exists; nothing pulls from a provider or accepts a provider's own format.
**Decision.**
1. **One gateway, one adapter per provider** in `integration` (`ADR-069`). An adapter authenticates, fetches or
   receives, and maps one provider record to a normalised enquiry; the gateway owns the raw archive
   (`integration_ingestion`), idempotency, sandbox, connector status and audit. A new provider is one adapter, one
   connector row and its secrets in `.env`.
2. **Separate from the email intake (D1):** own package, connectors, channel (`API`) and screen; the email parsers
   are untouched. Both still finish in CRM's one capture rule (`LeadCapturePort`), so an Autotrader deal and its
   email copy give one lead (`ADR-091` §4).
3. **Autotrader first, by polling (D5):** every 5 minutes `GET /deals` per configured advertiser, then the deal,
   its stock item (registration, make, model) and its messages; `dealId` is the idempotency key. Token cached for its
   15 minutes and never logged; `429`/`5xx` back off. Secrets only from `AUTOTRADER_*` environment variables.
   `AUTOTRADER_ENV=sandbox` selects `api-sandbox.autotrader.co.uk`, and every lead it creates is `sandbox = true`.
4. **Deal updates are noted, never acted on (D2):** a later change to a deal is recorded on the lead; the gateway
   never moves a stage, assigns or marks a lead lost.
5. **CarGurus (D3):** ADF push at `/api/v1/gateway/cargurus/leads` is the next phase; CarGurus' email leads stay on
   while it is tested.
6. **Security (D4):** inbound provider paths sit on a stateless chain like `ADR-092` (no cookie, CSRF not
   applicable), each with its provider's authentication (Autotrader HMAC with a 5-minute window; CarGurus' static
   credential stored hashed, plus an IP allow-list), rate limits, body caps and hardened XML. Those inbound paths are
   built with their phases; this decision approves them.
7. The gateway screen uses the existing `integrations.view` (see) and `integrations.manage` (poll now). No new
   capability.
**Consequences.** `LeadCapturePort` gains an API capture beside `captureEmail`. Writing back to Autotrader (messages,
deal outcome, response metrics) is not part of this decision; it waits for Autotrader's Go Live checks. A provider
outage marks only its own connector as failing.

### ADR-131 — Chat attachments: sent with the message, compressed, opened through chat

**Status:** Accepted 2026-12-18 (client, 15:41: *"In team/group chat add options to add attachment files while
uploading use file compression methods"*). Answers the attachments part of `OD-CHAT-4`.
**Context:** `FileStorage` (`ADR-031`, `ADR-124`) already stores JPEG, PNG and PDF checked by magic bytes, with
images re-encoded to drop EXIF and GPS. Its read path `EP-FILE-005` is gated by `documents.view_customer_files`,
which most chat users do not hold and which says nothing about conversation membership.
**Options.** (A) Upload first, attach on send: leaves orphans and a mutable link. (B) **One multipart request
carrying the text and the files**: a message and its files are written in one transaction, or not at all.
(C) Widen `EP-FILE-005` with a per-module visibility hook: changes an existing security boundary.
**Decision.** (B), plus a chat read path.
1. `EP-CHAT-015` sends a message with up to **five** files (JPEG, PNG or PDF, at most 10 MB each after
   compression, 20 MB together). Text is optional when files are attached. The same `clientId` twice stores one
   message and its files once.
2. **Compression.** The browser scales photos to at most 2,000 pixels on the long side and re-encodes them as JPEG
   (quality 0.82; a PNG with transparency stays PNG) before upload, and shows the saving. The server re-encodes every
   image again (`FileStorage`), which also strips EXIF and GPS. PDFs are sent as they are: the format is already
   compressed, and rewriting it risks changing a document.
3. `EP-CHAT-016` opens a file for anyone who may read its message (a current participant, or a former one for
   messages sent before they left); `EP-CHAT-026` opens it for `chat.monitor`. Both send `Content-Disposition:
   attachment` (images are also shown inline in the conversation by `<img>`), `nosniff` and `no-store`, and both are
   audited (`CHAT_ATTACHMENT_OPENED`, `CHAT_CONVERSATION_MONITORED`), with ids only.
4. Attachments are as permanent as messages (`ADR-127`): `chat_attachments` refuses UPDATE and DELETE.
5. Allowed in **private and group** conversations alike: the rule for who may read a message is the same.
**Consequences.** No new library and no new capability (`chat.use` sends, `chat.monitor` reads all). Other file
types (Word, Excel) stay refused until `FileStorage` accepts them under its own decision. Chat files count towards
the storage volume with no expiry (`OD-CHAT-1`).

### ADR-130 — The signed copy of a customer document is a PDF kept with the customer

**Status:** Accepted 2026-12-18 (client, 13:47: the evidence must show *who sent it and when*, with a PDF of the
signed document that any user can download, kept with the customer's documents).
**Context:** `ADR-123` keeps the frozen text, its fingerprint and the signature strokes, and the customer page offers
the browser's Print / Save as PDF (`IDD-R-5`), but staff had no file to download or send on. The rendered text is
only headings, paragraphs, bullets and bold (`TemplateEngine` blocks) and the signature is vector strokes.
**Decision.**
1. When the customer signs or acknowledges through their link, `SignedCopyService` writes an A4 PDF in the same
   transaction and stores it through `FileStorage` (`ADR-031`); `generated_documents.signed_pdf_file_id` points at it
   (`V22_32`). If that fails the signature still stands and the copy is made on the first download.
2. The PDF holds the frozen text, then *Signed (or Acknowledged) by the customer*: typed name, the drawn signature,
   when, **who sent it and when and how** (the first delivery that did not fail), first opened, IP, device, template
   version, fingerprint and the consent shown; every page's footer carries the reference and fingerprint.
3. It is written by `SimplePdf`, our own ~400-line writer using the PDF standard fonts (Helvetica, Courier, WinAnsi):
   **no new dependency**. A character outside WinAnsi prints as `?`.
4. `GET /generated-documents/{publicId}/pdf` (`EP-DOC-032`, `customers.view` + the lead rules of `EP-DOC-028`) is
   always an attachment, `nosniff`, `no-store`, and audited as `DOCUMENT_DOWNLOADED`.
**Alternatives.** A PDF library (OpenHTMLtoPDF/PDFBox): richer layout, but a new dependency (AGENTS §2) for a
document that is text and lines. A provider's sealed PDF: rejected with `ADR-123`.
**Consequences:** no cost; the PDF is not digitally sealed — its integrity rests on the stored fingerprint and the
audit trail, as `ADR-123` decided. Fonts are not embedded, so viewers substitute Helvetica (Arial).

### ADR-129 — Staff email is sent as the person's own Microsoft 365 mailbox

**Status:** Accepted 2026-12-18 (client, 12:06: the email *"will be delivered from their email address instead of
the common sales@cargem.co.uk"*; 12:09: expects the customer to receive the IDD from their cargem.co.uk address).
**Context:** `ADR-085` composes email from the salesperson's address, but delivery was SMTP (`OD-009`), locally
Mailpit, so no customer received anything. The client already has an Entra app for reading `sales@` (`ADR-102`).
Sending as a Gmail or other outside address from our server fails SPF/DMARC and is rejected or filed as spam.
**Decision.**
1. `platform.api.MailTransport`; `EmailPort.sendAs` uses it when switched on (`M365_SEND_ENABLED=true`), else SMTP.
2. `integration` implements it with Graph `POST /users/{sender}/sendMail` (`saveToSentItems`), reusing the `ADR-102`
   app and token. It sends as the profile address only when its domain is in `M365_SEND_DOMAINS` (default: the
   domain of `M365_EMAIL`); otherwise as `M365_SEND_FALLBACK` (default `M365_EMAIL`) with Reply-To the person.
3. Microsoft side: `Application Mail.Send` through Exchange RBAC for Applications, scoped to a group of sending
   mailboxes — never tenant-wide consent (`M365_MAILBOX_SETUP` §6b).
4. A refusal is the lead message's `FAILED` reason (403 names `Mail.Send`); logs carry status and codes only.
**Consequences:** no new dependency (JDK `HttpClient`); no cost; per-person sign-in (Gmail or Outlook OAuth) is not
built. Customer links still need a public `APP_BASE_URL` (`OD-009`).

### ADR-128 — A Customers list for System Admin and Sales Manager

**Status:** Accepted 2026-12-18 (client, 09:40: "For … System admin and sales manager, create a menu to see the list of
customers with details like name, address, phone number, email address, interested inventories or VRM numbers, their
sources of leads, number of leads associated, also filters dropdown by their sources of leads").
**Context:** customers could be reached only from a lead. The customer page (`EP-CUST-002`) already shows contact
details, every enquiry, sources, change history, hand-offs and the documents section (`IDD-R-13`, `ADR-124`), so the
overview the client describes exists; the list does not. No existing capability is held by exactly System Admin and
Sales Manager except `crm.configure`, which means something else.
**Decision.**
1. New capability `customers.directory` (catalog #51), granted to System Admin and Sales Manager (`V22_31`); an
   administrator may grant it to others (`ADR-042`).
2. `EP-CUST-008` `GET /crm/customers` lists the dealership's customers with name, address, phones, email,
   registrations (profile and leads), sources (acquisition source, each lead's source and touches), lead and open-lead
   counts and the latest enquiry; `source`, `q` (name, email, postcode, registration, phone by its last digits),
   `sort` (`recent`, `name`, `leads`), `page`, `size` ≤ 100. `EP-CUST-009` lists the sources for the filter.
3. A **Customers** menu item and `/crm/customers` (`ROUTE-33`); a row opens the existing customer page.
4. The customer page's enquiry rows add **Assigned to** and the outcome (Won, Lost), from `EP-CUST-002`
   `enquiries[].assignedUserName` and `outcome`.
**Consequence:** read-only; no audit event (a list read, like the lead list). Not a new module: it is `crm`.

### ADR-127 — Chat messages are immutable and kept; the daily archive is an index; monitoring is read-only and audited

**Status:** Accepted 2026-12-18 — client brief of 18 Dec §5–§7 ("No user should be able to delete a message",
"Daily archiving is for organisation and retrieval, not deletion", "Admin monitoring must be read-only").
**Context:** the brief requires permanent, unalterable messages, history by calendar day and an audited monitoring
panel. The repository already has an append-only trigger pattern (`V22_26`) and one audit trail (`audit_logs`).
**Decision:** there is no update or delete endpoint for a message, and triggers refuse `UPDATE` and `DELETE` on
`chat_messages`, `chat_membership_history` and `chat_daily_archives` and `DELETE` on `chat_conversations`, for
every database role including the migration owner. Each message stores its UTC instant and its `Europe/London`
day. A nightly job (02:20 London) writes one `chat_daily_archives` row per conversation per finished day; it copies
counts and ids, never content, and never moves, hides or deletes a message. Monitoring access is written to
`audit_logs` (`CHAT_CONVERSATION_MONITORED`, `CHAT_MESSAGES_SEARCHED`) with ids only — no separate access-log
table, so there is one audit trail. Removal from a group ends the participation (`left_at`); the row and an
append-only history entry remain.
**Alternatives:** soft-delete with a flag — rejected, the brief forbids deletion outright; moving old days to an
archive table — rejected, it makes history harder to read and adds a failure mode; a `chat_admin_access_logs` table
— rejected, it would duplicate `audit_logs` (§1a "extend, do not duplicate").
**Consequences:** a mistaken message stays; correction is a future, separately approved feature that keeps the
original (`OD-CHAT-4`). Retention is permanent until `OD-CHAT-1` is answered.

### ADR-126 — Chat updates arrive by polling, not WebSockets

**Status:** Accepted 2026-12-18 (§11.2 does not apply: no dependency, datastore or broker is added).
**Context:** the brief asks for "instantly or near real-time" delivery "where technically feasible" and says not to
introduce unnecessary infrastructure. The stack has no WebSocket or SSE endpoint; sessions are Spring Session JDBC
behind Caddy; the app serves 5–30 staff on one VPS.
**Options:** (A) poll with TanStack Query — the open conversation every 4 s, the list and badge every 15 s, pausing
when the tab is hidden; (B) Server-Sent Events with Spring MVC `SseEmitter` — no new dependency, but a held
connection per tab, a Caddy flush setting and reconnection logic; (C) WebSockets/STOMP — adds
`spring-boot-starter-websocket` and a client library (a new dependency, `AGENTS.md` §2), plus CSRF and session
handling on the socket.
**Decision:** (A). At 30 users it is about 8 small requests a second at most, each an indexed query. A message
appears for the other person within about 4 seconds while their conversation is open.
**Consequences:** (B) can replace the polling of the open conversation later without changing any endpoint;
(C) needs its own ADR and approval.

### ADR-125 — Internal chat is its own `chat` module with three capabilities

**Status:** Accepted 2026-12-18 — the client's brief of 18 Dec (09:04) names the module, the roles and the access
table; that is the §11.2 approval for a new module and for these grants.
**Context:** staff need private and group messaging inside CARGEM (`M-CHAT`). Nothing like it exists (`M-CHAT` §1.1).
**Decision:** a new backend module `com.cargem.chat` (`api`, `internal.{service,web}`), depending only on
`identity.api`, `audit.api` and `platform.api`. Three capabilities: `chat.use` (every role — the brief gives all
authorised users chat), `chat.create_group` (`SYSTEM_ADMIN`, `SALES_MANAGER`, `SALES_CONTROLLER`) and
`chat.monitor` (`SYSTEM_ADMIN`). Group management is decided per group (creator or a manager they appoint) and
additionally needs `chat.create_group`. Every query is scoped to the caller's dealership; another dealership's
conversation is `404`. Tables carry `dealership_id` with composite keys to `dealership_memberships` (`V22`).
**Alternatives:** reuse `teams` for groups — rejected, teams decide lead credit; put chat in `crm` — rejected,
chat is used by staff with no CRM access (finance, HR, reception).
**Consequences:** the grants migration, the permission-matrix tests and the UI permission map change together. A
role created later gets chat only if an administrator grants `chat.use`.

### ADR-124 — Customer uploads in the existing file store, with restricted and audited viewing

**Status:** Accepted 2026-12-17 13:20 — the client approved the two capabilities and their proposed grants ("Uploaded ID
access yes"), the §11.2 approval for this security change. Storage follows `ADR-031`. `OD-CDOC-4` answered: yes.
**Context:** the client wants driving licences and proof of address uploaded by customers, reviewed by staff and
visible only to authorised employees (CUS-DOC-02, -06, -07, -11, -12). `stored_files` exists (`V11`), the
`FileStorage` abstraction is designed (`ADR-031`) but not built, and the catalogue has no capability narrower than
`customers.view` for identity documents.
**Decision (proposed):** build `FileStorage` with the local-volume implementation now (a Docker volume outside the
web root, included in the backup) and the S3-compatible implementation selected by environment when hosting is
decided (`OD-009`). Check content by magic bytes for JPEG, PNG and PDF in our own code (three signatures; no
Apache Tika), refuse everything else, cap at 20 MB, re-encode images with the JDK's ImageIO to drop EXIF/GPS.
Serve only through `GET /files/{publicId}` with attachment, `nosniff` and `no-store`, and audit every view.
Add `documents.view_customer_files` (list and open uploaded customer documents) and `documents.verify` (accept or
reject them). Proposed grants: `SYSTEM_ADMIN`, `SALES_MANAGER`, `SALES_CONTROLLER`, `FINANCE_OFFICER` both;
`SALES_EXECUTIVE` view only, for customers on leads they can see (`OD-CDOC-4`).
**Alternatives:** reuse `customers.view` — rejected, every receptionist would see passports and licences; reuse
`documents.acknowledge` for verification — rejected, it means "record a customer's signature", a different act.
**Consequences:** two catalogue entries, grants in a migration, the generated permission-matrix tests and the UI
map in one change. Until approved, Phase 4 (uploads) is not started; Phases 1–3 do not need these capabilities.

### ADR-123 — Electronic signature approach

**Status:** Accepted 2026-12-17 13:20 — the client chose option (A): "use our own simple signing, where the customer types their name, draws a signature and ticks consent, at no cost". `OD-CDOC-6` closed.
**Context:** DOC-02 asks for online signing of reservation receipts, deposit receipts, collection documents and the
final invoice. `M-DOCUMENTS` `OD-DOC-2` already noted that no provider is named. A provider is a paid third-party
commitment (`AGENTS.md` §11.2).
**Options:** (A) in-house simple electronic signature — typed full name, a signature drawn on a canvas (our own
pointer-event code, no library), an explicit *I agree to sign electronically* tick, and the evidence of `IDD-R-8`
(frozen text hash, version, IP, user agent, UTC time, link); the signature image is stored in the file store and an
evidence block is shown on the signed copy. (B) a third-party provider (DocuSign, Dropbox Sign, Adobe Sign) —
sealed PDF and certificate, at a per-user or per-envelope cost, with credentials, a webhook and a data-processing
agreement. (C) do nothing — staff keep uploading wet-signed scans (`DOC-R-6`), which already works.
**Recommendation:** (A) behind a `SignatureProvider` interface, so (B) can be added for any document that later
needs an advanced signature. Regulated credit agreements are signed on the lender's platform, not here.

### ADR-122 — The IDD is credit-check consent and gates the finance application

**Status:** Accepted 2026-12-17 (client brief: "The IDD is an authorisation for the dealership to carry out a credit
check. It is not an approval of finance"; IDD-11). The status list and the validity period stay open
(`OD-CDOC-3`, `OD-CDOC-1`) with defaults.
**Context:** the legacy booking screen has an *Email IDD* action (`M-BOOKING`, `OD-BOOK-8`, now answered). The new
platform has no finance application at all; the finance module is blocked on `OD-002`.
**Decision:** acknowledging the IDD records consent with evidence in an append-only table. A light
`finance_applications` tracker on the lead (`NOT_STARTED`, `IN_PROGRESS`, `APPROVED`, `DECLINED`, `WITHDRAWN`)
refuses to leave `NOT_STARTED` without a valid acknowledged IDD (`IDD_NOT_ACKNOWLEDGED`), and records the
acknowledgement each application relied on. *Approved*/*Declined* propose the finance message templates; nothing
is sent automatically. When the finance module is built it adopts these rows. No screen calls an IDD "approved".
**Consequences:** a new status set on the lead — not on the vehicle, so the vehicle lifecycle (`AGENTS.md` §6.2) is
untouched. Default validity 90 days, configurable per dealership.

### ADR-121 — One template catalogue for documents and messages, with typed fields

**Status:** Accepted 2026-12-17 (client brief: document and email templating "configurable from the back-end"; the
*Finance approval template* example). Extends `ADR-065`; `DOC-R-1..27` still hold.
**Context:** `M-DOCUMENTS` specified templates for documents only and with free merge fields. The client also wants
email wording editable, and fields the salesperson must complete (monthly payment, term, APR) with a preview.
**Decision:** one catalogue with `kind` = `DOCUMENT` or `MESSAGE`. A version holds subject, body, an ordered list of
typed fields (`TEXT`, `MULTILINE`, `MONEY`, `INTEGER`, `PERCENT`, `DATE`, `CHOICE`) whose source is `SYSTEM` or
`STAFF`, and behaviour flags. The renderer is ours and **logic-less**: `{{key}}` substitution plus paragraphs,
`#` headings, `-` bullets and `**bold**`; every value is escaped for its output. Unknown placeholders are refused on
save. Each send stores its frozen text, values, pinned version and SHA-256.
**Alternatives:** Mustache, Thymeleaf or FreeMarker — rejected for now: a new dependency (`AGENTS.md` §2), and a
templating language with logic lets a template author produce markup in a customer page. A rich-text (WYSIWYG)
editor — rejected for now: needs a UI dependency and stores HTML we would have to sanitise.
**Consequences:** no new dependency; the format is deliberately small and can grow (e.g. tables) by decision.

### ADR-120 — Customer links are tokenised single-purpose pages, not a customer portal

**Status:** Accepted 2026-12-17 (client brief IDD-02/03, DOC-03, CUS-DOC-02). Records the boundary with the
`AGENTS.md` §1 non-goal "a public customer portal", which stands.
**Decision:** a customer opens one issued document or one upload request through a link carrying a 256-bit random
token. Only its SHA-256 is stored; it expires (per template, default 14 days), is revoked on re-send or cancel, is
rate-limited, and returns one indistinguishable response when unknown, expired or revoked. Public endpoints live
under `/api/v1/public/**` with CSRF kept on; the customer has no account, no session beyond CSRF, no navigation
and sees nothing but that document or request. IP comes only from the trusted proxy header.
**Alternatives:** customer accounts with login — that is the portal non-goal; one-time passcodes by SMS — no SMS
provider, and the link already proves possession of the inbox or phone it was sent to. Can be added later for
higher-risk documents.
**Consequences:** five public endpoints (`EP-DOC-020…022`, `024…025`), a public SPA route outside the staff shell,
and an isolation test proving a token from dealership A never resolves in dealership B.

### ADR-119 — Sidebar icons and collapse; a dashboard from real data

**Status:** Accepted 2026-12-17 (management meeting brief §3–§4, reference screenshots supplied in the thread).
**Context:** the sidebar was text only and the dashboard a placeholder showing roles and permissions. The design skill
(`ADR-072`) calls for Lucide line icons; no icon package is installed and adding one needs a recorded decision (§2).
**Decision.** (1) `components/ui/Icon.tsx` renders the needed Lucide icons as inline SVG, path data copied from
`lucide-static` 1.94.0 (ISC licence, attributed in the file). No dependency is added. (2) The sidebar keeps every item,
route, order and permission condition; it collapses to icons with tooltips and accessible names, remembers the choice
in `localStorage` (`cargem.sidebar.collapsed`), and is icons-only below 768px. (3) The dashboard reads the board, My day
and the 48-hour review only: open leads, unassigned, over time in stage, the caller's follow-ups, leads due for review,
pipeline by stage, open leads by salesperson (assigners) and newest leads. A salesperson sees only their own, because the
board is scoped by the API. Reservations, deposits, deal value, forecast and targets are **not shown**: the modules that
hold them are not built (`BD-001…008`, `OD-002`), and the brief forbids invented figures. **Consequences:** the
animated sliding indicator and mobile bottom tab bar in the skill are not built (anime.js would be a dependency; which
items a tab bar drops is a product choice).

### ADR-118 — The 48-hour lead review

**Status:** Accepted 2026-12-17. The management meeting brief (§9.3) approves `MD-07` and answers most of `Q-079`:
"After assignment, monitor the lead for 48 hours. If there is no qualifying reservation or deposit: flag the lead,
notify relevant management users, allow management to review it. Do not automatically reassign the lead." The
temporary-to-permanent assignment proposal was explicitly deferred.
**Decision.**
1. A lead is **due for review** when it is open, not a sandbox lead, has an assignee, has been with that assignee for
   48 hours or more, has never been in Reserved / Deposit or a later stage (current stage or stage history), and has no
   review since it was given to that assignee. "Given" is the latest `lead_assignments` row to the current assignee,
   otherwise the lead's creation.
2. **Clock hours**, not business hours: the brief gives 48 hours without qualification. If the client wants business
   hours this is the single constant `LeadReviewService.REVIEW_AFTER` plus a calendar rule.
3. **Who is notified:** everyone with `crm.assign_lead` in the dealership (Sales Manager, Sales Controller, System
   Admin), in the application: a notice and a "48-hour review" list on My day and the dashboard (`EP-LBC-021`). No
   email; the salesperson is not shown the flag.
4. Due is **computed on read**: no timer, no stored flag, nothing reassigned (as `MD-07` required, "not a second timer").
5. A manager records **Reviewed** (`EP-LBC-022`) into `lead_reviews` (`V22_24`, append-only), audited `LEAD_REVIEWED`
   with the note recorded only as changed. The review covers the current assignment; reassigning is the existing
   separate action (`EP-LBC-005`), after which a new 48 hours starts.
**Answered 2026-12-28 (user 10:33), not built:** the 48 hours count business hours and an email goes out too (`MD-07`).
This replaces points 2 and 3 when built; what a business hour is stays open (`C-6` in MANAGEMENT_DECISIONS).

### ADR-117 — Customer profile origin

**Status:** Accepted 2026-12-17 (management meeting brief §9.7: one universal profile per customer across sites,
recording original creation site, creator, timestamp and subsequent branch interactions).
**Context:** profiles were already one per dealership across its sites and isolated between dealerships (`MD-01`,
`MD-05`, `V22`); creation time existed; creation site and creator did not.
**Decision.** `customers.created_site_id` and `created_by_user_id` (`V22_23`, nullable, composite keys inside the
dealership). Staff creation (`EP-CUST-001`, `EP-LBC-003`) records the creator's site (`siteForNewRecords`) and the
creator; automatic capture records the lead's site and no creator. The profile (`EP-CUST-002` `origin`) shows creation
time, site, creator, and the sites of the customer's enquiries ("subsequent branch interactions"), oldest first.
Profiles created before V22_23 show "Not recorded"; nothing is backfilled or guessed (§11.2 forbids rewriting rows
without approval).

### ADR-116 — Assignment history completeness

**Status:** Accepted 2026-12-17 (management meeting brief §9.4: previous and new salesperson, who acted, their role,
date and time, branch and reason, including initial assignments; audit history and notifications are separate).
**Context:** `lead_assignments` (`V16`) held from, to, actor, reason and time for manual and automatic assignment, but a
lead captured by staff was assigned to its creator without a row, and no role or site was kept.
**Decision.** (1) `V22_22` adds `actor_role` (the actor's role codes, sorted, comma separated; NULL for automatic
routing) and `site_id` (the lead's site at the time), and the type `CREATED` for a lead's first assignment to its
creator. (2) Every hand-off now writes both. (3) `EP-LBC-002` assignment items carry actor name, role and site;
`EP-CUST-007` lists every hand-off on all the customer's leads, newest first, for anyone with `customers.view` and
`crm.view_lead` (the customer is shared in the dealership, `MD-05`; reading confers no ownership). Older rows keep NULL
role and site. Controllers keep assignment and reassignment authority (`MD-02`, reconfirmed by the client 2026-12-17
10:48).

### ADR-115 — Sales executives mark lost on the lead page and fill in missing customer details

**Status:** Accepted 2026-12-17 (client, 09:18: "I logged in as a Sales executive I can not see the mark lost feature
… also do not see the customer details editing feature for those data that are not being filled up during lead
generation"; 09:31: keep Mark lost on each board card, `ADR-112`). **Context:** the lead page showed its Actions card
only with `crm.assign_lead`, so a sales executive, who holds `crm.move_lead`, had Mark lost on the board but not on the
lead. Customer editing was `customers.edit_details` only (`ADR-104`), so a salesperson could not complete a customer the
enquiry left half-empty, nor give a customer to a lead that arrived with no phone or email (`MD-14`).
**Decision.**
1. The lead page shows Actions to anyone with `crm.move_lead` **or** `crm.assign_lead`; each control keeps its own
   permission (Move stage and Mark lost: `crm.move_lead`; Assign: `crm.assign_lead`). Board cards are unchanged.
2. `EP-CUST-003` and `EP-CUST-004` accept `customers.manage` as well as `customers.edit_details`. With
   `customers.manage` alone the server accepts a change **only to a field that is blank**; changing or clearing a recorded
   value is `403 FORBIDDEN`. Removing an extra contact (`EP-CUST-005`) stays `customers.edit_details`. The screen locks
   recorded fields for such a user.
3. `EP-LBC-020` gives an open lead without a customer its customer, with `customers.manage`: a phone or email that
   belongs to one customer links that customer; to several, it is refused for a manager to resolve (`LEAD-R-12`);
   otherwise a customer is created. Once only.
**Reading chosen.** "Fill in what was not filled" was read as blanks only, keeping `ADR-104`'s rule that correcting
recorded details belongs to System Admin, Sales Manager, Sales Controller and Receptionist. No permission code or grant
changes: `customers.manage` (create customers) already belongs to Sales Executive and Director, and Director therefore
also gains fill-in-blanks. **Consequence:** the full-edit alternative (granting `customers.edit_details` to Sales
Executive) was drafted and not adopted.

### ADR-114 — Postcode address lookup (EasyPostcodes)

**Status:** Accepted 2026-12-17 (client, 09:12; the client chose the provider and holds the account). **Decision.** Staff who
edit a customer type a postcode, press Find address, pick from the provider's list, and the address lines, town,
county and postcode are filled in; saving stores them on the customer as any edit does (`EP-CUST-003`). The call
goes **server-side only** (`EP-ADDR-001`, `customers.edit_details`): the key is read from `EASYPOSTCODES_API_KEY`
(never in the repository, the browser or a log), sent once as the `Key` header, the base URL from
`EASYPOSTCODES_BASE_URL`, a 5-second timeout. Without a key the endpoint answers that lookup is not set up and the
address is typed by hand. The postcode is not logged or audited; no geolocation is kept. No new dependency (Spring's
`RestClient`). Cost and the account are the client's (`OD-009` unaffected).

### ADR-113 — Finance emails in their own tab

**Status:** Accepted 2026-12-17 (client, 09:12). Finance houses (payout documents, agreement rejections, accepted and
declined proposals) write to the sales mailbox and crowd the review list. **Decision.** An email whose sender address
contains "finance" (case ignored, in the name or the domain) is a **finance email**: listed only under a **Finance
emails** tab, left out of the main list. It is processed exactly as before (an unknown sender stays in review); the
tab changes where it is shown, nothing else. `integration_ingestion.is_finance` (`V22_21`, filled from the stored original, set on arrival)
makes the split a query rather than a scan. **Amended 2026-12-28 (user, 13:16):** a third tab, **Review emails**, holds
what waits for review; Lead emails leaves those out, and finance emails stay in their own tab (`INT-R-51`).

### ADR-112 — Handover stage, Mark lost on the board, Duplicate lost reason

**Status:** Accepted 2026-12-17 (client, 09:12). **Decision.**
1. **Handover** (`HANDOVER`, 90%, 7 days, warning 2) sits between `RESERVED_DEPOSIT` and `WON` (`V22_20`; Won moves to
   position 6). It means the deposit is paid and the customer is coming to site to collect. It is the signal the
   **workshop** module will use to wash the car and do the final inspection; that module is not built, so today the
   stage is a board column only. Stages stay data (`CFG-R-2`); `OD-CFG-1` gains this stage.
2. **Mark lost on the board.** Each board card offers Mark lost with a reason, at any stage, to anyone who may move
   leads (`crm.move_lead`, which sales executives hold). The same command as the lead page (`ADR-082`); no new endpoint.
3. **Duplicate** becomes a lost reason (`V22_19`). The 10 leads made twice for one customer before `ADR-111` were
   closed with it on the client's instruction, keeping each customer's first lead.

### ADR-111 — Automatic email intake holds existing customers for review

**Status:** Accepted 2026-12-16 (client, 16:36); **§1 superseded by ADR-135** (2026-12-21): a known customer's email now
goes onto their open lead, or opens a new lead when they have none open; only an email matching several customers
waits for review. **Context:** CarGurus sends one "Phone Lead" email per call. A caller who
rang four times became four open leads for one customer: `LEAD-R-11` and `INT-R-28` say a match reuses the customer
and **creates a new lead**, and the only exception was a repeat of an open lead for the same registration (attached),
which phone leads never have. The client asked that a number already on a customer profile create no new lead, and
that System Admin, Sales Manager and Sales Controller decide from the list.

**Decision.**
1. **Automatic email intake only** (the mailbox reader, manual upload, Try again). When the parsed email or phone
   matches an existing customer (main or extra contact, `LEAD-R-10`), or matches more than one, no lead is created.
   The item stays `NEEDS_REVIEW` with reason `EXISTING_CUSTOMER`, shown as **Duplicate**. Nothing is written to the
   lead, customer or touches.
2. **Still attached:** a repeat of that customer's open lead for the same registration is attached to it as before
   (the email lands on the lead's timeline). That is not a new lead.
3. **Review:** the detail lists the customers the email or phone belongs to, linked. **Add as lead** still creates a
   lead (a genuine new enquiry), **Delete** sets `IGNORED` (`ADR-109`).
4. **Not changed:** staff capture (`EP-LBC-003`) and the partner API keep `LEAD-R-11`; the `DUPLICATE` state keeps its
   meaning (the same external reference twice).
5. **Leads already made** before this change are not touched.

**Consequences.** One person no longer floods the board. A returning customer's genuine new enquiry waits for a person
instead of becoming a lead at once; the review list is where it is found.

**Status:** Accepted 2026-12-16 (client, 16:12). **Context:** the `teams` and `team_members` tables (V16) were empty and
had no screen (`OD-014`); the Sales performance filters already offered a team. Automatic assignment (`ADR-103`) had
no idea of absence, so a salesperson on holiday kept receiving leads. The HR module (absence, holidays) is in scope
but not built.

**Decision.**
1. **Teams.** System Admin, Sales Manager and Sales Controller (the `crm.assign_lead` holders) create, rename and
   switch off teams and put sales executives in them. A member is someone who works leads and does not distribute
   them (the same rule as automatic assignment, by capability). **One team per person**: adding someone to a team
   moves them out of the one they were in, so a won lead is credited to one team. `teams` gains `version` (`V22_17`).
   This answers `OD-014`: teams are set up in the application, by those roles.
2. **Team reports.** Sales performance keeps its team and salesperson filters and adds **Won leads by team** (a bar per
   team, plus "No team"), from the same monthly figures, so team totals equal the sum of their members.
3. **Leave.** A day or a date range (`staff_leave`, `V22_18`). Anyone signed in records and cancels their **own**
   leave on My profile; the three roles record and cancel leave for **any** sales executive on a Staff leave page.
   Overlapping leave for one person is refused. Cancelling keeps the row (`cancelled_at`); nothing is erased.
4. **Leave and assignment.** On a day inside someone's leave (Europe/London), automatic assignment skips them; the
   Lead assignment page shows them as on leave. Manual assignment is not blocked: a manager may still choose to.
5. **Interim.** This lives in `crm` as sales availability, not as HR. When the HR module's absence records exist they
   replace `staff_leave` by a recorded decision and a data move.
6. **Audit.** `TEAM_CREATED`, `TEAM_CHANGED`, `TEAM_MEMBER_ADDED`, `TEAM_MEMBER_REMOVED`, `STAFF_LEAVE_ADDED`,
   `STAFF_LEAVE_CANCELLED`: ids and dates only. No grant and no capability changes.

**Consequences.** Reports can be read per team. A person on leave stops receiving automatic leads without anyone
switching assignment off. Leave carries no reason, so it holds no health or personal detail.

### ADR-109 — Email intake review: reading, sources, Delete and Add as lead

**Status:** Accepted 2026-12-16 (client, 14:36). **Context:** the first live day of the mailbox reader (`ADR-102`)
held 227 emails for review: 64 from known lead senders in layouts the sample-based parsers did not know (CarGurus as
HTML only, Auto Trader "unreserved" and "… and sent you a message", ClickDealer reservations, callbacks, collection,
delivery, credit checks and purchase enquiries, Cazoo part-exchange), the rest ordinary mail. Cazoo and Carwow leads
were filed under `EMAIL` because neither source existed.

**Decision.**
1. **Reading.** For a known lead sender only, a labelled-field reader fills what the format parser left empty, and
   reads a layout with no format of its own (`<SOURCE>_OTHER`): name, email, phone and registration found next to
   their labels, the value on the same line or the next. A name, email or phone makes it a lead; none keeps it in
   review. Portal and dealer addresses, and 03/08/09 numbers, are never taken as the customer's. An unknown sender
   is never parsed. The sender still decides the source (`INT-R-33`).
2. **Sources.** `CAZOO` and `CARWOW` become lead sources for every dealership (`V22_16`, weight 3), and the leads
   already made from those emails move off `EMAIL`. Their earlier `lead_source_touches` rows keep `EMAIL`: that table
   is append-only by trigger, a record of what happened at the time. ClickDealer stays `WEBSITE` (the dealer's own
   website).
3. **Delete** sets the documented `IGNORED` state ("confirmed non-sales", `M-INTEGRATION` §6): the row and its
   original stay (one message is still one item, `INT-R-25`), hidden from the default list, audited
   `EMAIL_ITEM_DISMISSED`. Nothing is erased. Only an item without a lead can be deleted.
4. **Add as lead** creates a lead from an item without one, with values the reviewer confirms (pre-filled from the
   reader) and a chosen source, through the same capture path as the reader (`EmailLeadCapture`, so matching and
   the timeline message are the same). The item becomes `IMPORTED` with `parserSource` `MANUAL`.
5. **Who.** The client named System Admin, Sales Manager and Sales Controller. They are exactly the holders of
   `crm.assign_lead`, so the review endpoints accept `integrations.view`/`integrations.manage` **or**
   `crm.assign_lead`. No grant and no capability changes. The mailbox card, Check now and manual upload stay
   `integrations.*` only.
6. **Paging.** 30 per page with a total, newest first.
7. **The list shows sender and subject.** Until now the list held no customer data and the sender and subject were
   only in the detail (`EP-MAIL-003`). A reviewer cannot work through 30 rows without them, and both endpoints have
   the same access, so each row now carries them. The extracted values (name, phone, email) stay in the detail only.

**Consequences.** Review is a worklist people can clear. The reader may take a wrong name from an unusual layout; the
lead shows the whole email, and the customer can be edited (`ADR-104`).

### ADR-108 — Sales performance and analytics: counting definitions

**Status.** Accepted 2026-12-16. The client's brief (10:19) asked for a Sales Performance & Analytics dashboard for System
Admin, Sales Manager and Sales Controller (`FR-CRM-075`, `US-CRM-051`). Read-only; no new table, permission or
dependency. Follows `MET-R-1…17` (one definition, drillable, period shown, server computes) and `FR-CRM-068`.

**Access.** `crm.assign_lead` **and** `reports.view`: exactly those three roles hold both. Scope is the whole
dealership, as for the board today (`OD-013` asks whether managers should be limited to a team or site). Contact details
in lists only with `customers.view`, absent otherwise (`MET-R-4`).

**Common rules.** Dealership-scoped; test leads (`sandbox`) excluded everywhere. A **salesperson** is an active member who
holds `crm.move_lead` and not `crm.assign_lead` (as `ADR-103`). Dates are **Europe/London** days; a period is
`[from, to]` inclusive London dates, default the current month. Shared filters: salesperson, team (members of the team,
`OD-014`), source. **Owner at time t** = the `to_user` of the latest `lead_assignments` row at or before t; for a lead
with no assignment history, its current assignee.

| Section | Definition | Period |
|---|---|---|
| 1. Leads per salesperson | **Open** leads (not won, not lost) **currently** assigned to each salesperson; every salesperson listed, zero included. Unassigned and held-by-a-non-salesperson counts shown beside it | Now |
| 2. Leads by stage | Open leads by the stage they are **currently in** (`Q-075` answered for these graphs by the brief: currently in, never "ever reached"); percent of the total | Now |
| 3. One salesperson's pipeline | Section 2 for one salesperson | Now |
| 4. Slowest-moving | Open leads with **no salesperson action in the last rolling 24 hours**, longest without action first. An action is: a message sent or logged, or a comment, by a person (`lead_messages.actor_user_id`); a stage move by a person (`lead_stage_history.actor_user_id`); a follow-up completed (`crm_activities.completed_by`). Not actions: assignment (manual or automatic), incoming enquiries, reminders, anything with no person. A lead never acted on shows **Never contacted** and its time since creation; no date is invented | Rolling 24 h, now |
| 5. Sold vs lost | **Sold** = `won_at` in the period; **Lost** = `lost_at` in the period. Open leads are neither. With a salesperson or team filter, credited to the owner at that moment | Selected |
| 6. Monthly table | For month M: **Assigned** = leads with an assignment **to** the salesperson in M (each lead once per salesperson; the **total row counts each lead once**, so a reassigned lead is not double-counted); **Won** / **Lost** = outcomes in M credited to the owner at that moment; **Work in progress** = leads open at the **end of M** (or now, for the current month) whose owner at that moment is the salesperson. Assignment-month and outcome-month are deliberately separate: a lead assigned in May and sold in June is "assigned" in May and "won" in June | Month |

**Drill-down.** One endpoint (`EP-CRPT-005`) lists the leads behind any figure, with the same definition and filters,
paginated; its total equals the figure (`MET-R-17`).

**Printing** is the browser's print of the chosen section (or the whole page) with a print header: title, filters,
period and the generated time. No reporting library.

**Performance.** Each section is one aggregate SQL query over indexed columns (`ix_leads_*`, `lead_assignments` by lead);
drill-down is paginated. Live, not pre-aggregated (`MET-R-13`: current figures, small tables); revisit `MET-R-12` when
the legacy 286k vehicles' leads are migrated.

### ADR-107 — Warning when a lead source goes quiet

**Status.** Accepted 2026-12-16, M2 phase 4 as agreed at 09:04. Implements `CRM-R-12` and the CRM module plan's
"see an advert that stops producing" story: *a warning derived from last success, not a manual flag*.

**Decision.**

1. **Last success** for a source is its latest lead that arrived **automatically** (email or API channel of
   `lead_source_touches`). A lead typed in by staff never counts: otherwise one phoned-in AutoTrader enquiry would hide
   a broken AutoTrader feed.
2. **Window** per source, `lead_sources.quiet_after_hours` (`V22_15`). Unset means the default: **48 hours** for a
   source that has ever produced an automatic lead, and **not watched** for one that never has (phone, walk-in). `0`
   switches watching off. Set by `crm.configure` (`EP-LBC-018`).
3. **Status** is derived on every read (`EP-LBC-017`): `QUIET` when now minus last success is longer than the window.
   Nothing is stored, so the warning clears itself when a lead arrives.
4. **Shown** to those who hold `crm.assign_lead` (Sales Manager, Sales Controller, System Admin): a warning at the top
   of Leads and My day, and a **Lead sources** table on the Lead assignment page. No email: `OD-009` (SMTP) is open
   and Microsoft 365 is not reading yet.

**Not decided here.** Business-hours windows (a quiet Sunday) are not modelled; the window is plain hours.

### ADR-106 — Follow-ups and "My day"

**Status.** Accepted 2026-12-16, M2 phase 3 as agreed with the client at 09:04. Builds what was already specified:
`ACT-R-1…8` (M-CRM-ACTIVITIES), `EP-ACT-001…005`, `crm_activities` (`V17`), `US-CRM-044`, `FR-CRM-068`. No new table and
no new permission.

**Decision — follow-ups.**

1. A follow-up is a `crm_activities` row on a lead: type (`activity_types`: Call, Meeting, Email, Task), subject, date
   and time, reminder minutes (defaulted from the type, `ACT-R-3`), responsible person.
2. Scope follows lead visibility: a salesperson schedules only on their own leads and only for themselves; someone with
   `crm.assign_lead` may schedule on any lead and make any active holder of `crm.manage_activity` responsible.
3. Never deleted (`ACT-R-7`): **completed** with an optional outcome, or **cancelled** with a required reason.
4. **Overdue** (`ACT-R-5`) = open and past its time, computed by the server. **Reminder** (`ACT-R-4`) is in-app: the
   app checks every minute and shows a banner from `due − reminder` until it is done. No email, no external calendar
   (`ACT-R-8`, `OD-ACT-3` stays open: overdue only shows red, it does not escalate).
5. Audit `ACTIVITY_SCHEDULED`, `ACTIVITY_UPDATED`, `ACTIVITY_COMPLETED`, `ACTIVITY_CANCELLED`, with type and ids
   only; subject, outcome and reason are recorded as `{"changed": true}` (AGENTS §6.5).

**Decision — My day (`EP-LBC-016`), one definition per number (`FR-CRM-068`).** "Today" is the Europe/London day.

| Number | Counts |
|---|---|
| Open leads | Leads **currently** assigned to the person, not won, not lost, not test leads |
| New today | Assignments **to** the person made today (manual or automatic), whatever has happened since |
| Overdue | The person's open follow-ups whose time has passed |
| Due today | The person's open follow-ups due from now to the end of today |
| By stage | Open leads, by the stage they are **currently in** (never "ever reached") |

A manager's report built later must reuse these definitions.

### ADR-105 — Default Leads view, per person

**Status.** Accepted 2026-12-16. The client asked that a **Sales Executive** opens Leads as the **board**, and that
every user can choose how Leads opens.

**Decision.** A per-person preference in `crm_user_preferences` (`V22_14`), read and set by the person themself
(`EP-LBC-014/015`, gated by `crm.view_lead`). With no choice made, the default is decided by **capability, not role
name** (AGENTS §6.1): `BOARD` for someone who may move leads but not assign them (today: Sales Executive), `LIST` for
everyone else. `BOARD` cannot be chosen without `crm.move_lead`. The choice is made beside the List/Board switch, so it
is where people already look. The List/Board switch still works as before; only the *opening* view changes. Filters in
the address still open the list, so shared links behave as before.

### ADR-104 — Editing customer details, and several phones and emails per customer

**Status.** Accepted 2026-12-16. The client asked (09:25) that a **Sales Manager, Sales Controller, Receptionist or
System Admin** can fill in what an enquiry left out (name, email, address) and that a customer can hold **several phone
numbers and email addresses**. The second is already a requirement (`FR-CRM-057`, `ENG-R-9`); the first is the client's
approval, under AGENTS §11.2, for the new capability below and its grants.

**Decision.**

1. **New capability `customers.edit_details`**, granted to `SYSTEM_ADMIN`, `SALES_MANAGER`, `SALES_CONTROLLER` and
   `RECEPTIONIST` (migration `V22_13`). `customers.manage` keeps creating customers (a Sales Executive still captures
   enquiries and creates walk-ins), but correcting an existing profile needs the new code. Director is not included
   because the client did not name it; adding it is one grant.
2. **`PATCH /customers/{publicId}`** (`EP-CUST-003`) replaces the editable details: title, first, middle and last name,
   company name, email, mobile, telephone, address lines, city, county, postcode, country; optimistic `version`.
3. **`customer_contacts`** (`V22_12`): any number of extra phones and emails per customer, each with a label (`MOBILE`,
   `HOME`, `WORK`, `OTHER`). The profile's own email, mobile and telephone stay as they are and remain the main ones.
   Added and removed with `EP-CUST-004/005`.
4. **Matching uses them** (`FR-CRM-057`): an incoming lead's phone or email is also compared with every extra contact,
   so a customer who writes from a second address is recognised.
5. **No silent duplicates.** An email or phone already held by **another** live customer is refused (`409
   DUPLICATE_CUSTOMER`), on the profile and as an extra contact; merging two customers is a separate, later feature.
6. **Audit** `CUSTOMER_UPDATED` with the **names** of the changed fields, or `{"contact": "added"|"removed", "kind"}`;
   never a value (AGENTS §6.5).

**Consequences.** A Sales Executive now sees customer details read-only. The lead page shows the customer's address and
links to edit; the lead's own "as received" values never change, so what the source sent stays visible.

### ADR-103 — Automatic lead assignment (weighted round-robin)

**Status.** Accepted 2026-12-16. The business rules were approved by the client: `MD-06` (manual and automatic modes,
switchable), `Q-077` (2026-12-14 16:33) and `Q-081` (16:41, and the 2026-12-15 09:12 placeholder). This ADR records
how they are built, and three implementation choices that refine `MD-06` without changing a rule.

**Decision.**

1. **When.** A dispatcher runs every 10 minutes (`cargem.crm.routing.interval`, default `PT10M`) for every dealership
   whose mode is `AUTO`, and on demand (*Assign now*). `MANUAL` (the default) never assigns anything automatically;
   manual assignment works in both modes (`FR-CRM-074`).
2. **Which leads.** Open leads (not won, not lost) with **no** assignee, including hidden ones, ordered by their source's
   **weight, highest first**, then oldest first. Weight changes the order, never the frequency (`Q-077`). A lead
   captured by a member of staff is already assigned to them and is not touched.
3. **Who.** An active member of the dealership, active account, whose roles grant `crm.move_lead` (works leads) and
   **not** `crm.assign_lead` (distributes leads): today exactly **Sales Executive**. This is the "sales role only" of
   `Q-081`(a), decided by capability, never by a role name (`AGENTS` §6.1), so a new sales role needs no code. The rota
   and holiday checks are the placeholder "eligible" (true for everyone) until HR exists (`Q-081`, 2026-12-15). A
   salesperson at or above **`maxOpenLeads`** open leads (default **15**) is not eligible (`Q-081`(a)).
4. **Round-robin by weight.** Leads of exactly the same weight (`Q-081`(b)) share one turn order: the eligible
   salesperson who was **least recently given a lead of that weight** goes next (ties by user id). Someone skipped
   because they were full keeps their place, so they are next once they have room (`AC-US-CRM-045-01`).
5. **When nobody is eligible**, assignment stops and the remaining leads wait unassigned (`Q-077`). The assignment page
   shows how many wait and why. *Notifying the manager* (`AC-US-CRM-045-02`) waits for the notification module.
6. **Per dealership, not global** (refines `MD-06`, which named `system_settings`): `system_settings` has no dealership,
   so a global `AUTO` would switch routing on for every tenant. The mode, `maxOpenLeads` and the last run live in
   `crm_assignment_settings`; turn order in `lead_routing_turns` (migration `V22_11`, additive).
7. **Who switches it.** `crm.configure` (Sales Manager, System Admin) changes the mode and limit, audited
   `SETTING_CHANGED`; `crm.assign_lead` (also Sales Controller) sees the page and may press *Assign now*. `MD-06` says
   "administrator", `Q-077` says "until a manager stops": both hold `crm.configure`.
8. **Records.** Each automatic assignment writes `lead_assignments` type `ROUND_ROBIN` (allowed since V16) with the
   reason "Automatic, weight N", no actor on the assignment, and an audit row `LEAD_AUTO_ASSIGNED` in the same transaction (actor: none for a scheduled run, the person who switched it on or pressed *Assign now* otherwise). A run holds a
   per-dealership advisory lock, so the scheduler and *Assign now* never assign the same lead twice.

**Alternatives.** A cursor "after the last person served" (simpler, but a skipped person loses their turn); weight as
frequency (rejected by the client, `Q-077`); eligibility by a list of role codes in a setting (works, but is a role-name
decision in data; the capability pair already expresses it).

**Consequences.** Managers and controllers never receive automatic leads; to include someone, give them a role with
`crm.move_lead` and without `crm.assign_lead`. Open: notify the manager when leads wait (notification module);
per-person availability (HR rota and holidays); a manual lead with no source is weighted by its source as captured
(`OD-CRM-2`).

### ADR-102 — Automatic reading of the Microsoft 365 lead mailbox

**Status.** Accepted 2026-12-15. The client asked in writing (15:46) for automatic reading of `sales@cargem.co.uk`
every 10 minutes, reading **only** that mailbox, with manual upload kept for now and switched off later once the
automatic reader has proved itself; they created the Entra app and put `M365_EMAIL`, `M365_TENANT_ID`,
`M365_CLIENT_ID` and `M365_CLIENT_SECRET` in the server's `.env`. This is the approval AGENTS §11.2 requires for a
third-party integration; it completes readiness items 2, 8 and 9 of `M-INTEGRATION` §8 for the mailbox.

**Decision.**

1. **Graph, client credentials, read-only.** `GraphMailbox` signs in with the app's client secret and calls only
   `GET /users/{M365_EMAIL}/mailFolders/{M365_FOLDER}/messages` (id, Message-ID, received time; filtered and ordered
   by received time) and `GET /users/{M365_EMAIL}/messages/{id}/$value` (the original MIME). It never sends, marks,
   moves or deletes mail. The mailbox in every URL is the configured one; paging links are followed only when they
   point at that same mailbox. Plain JDK `HttpClient`: **no Microsoft SDK, no new dependency** (AGENTS §2).
2. **Only that mailbox, enforced twice.** The code addresses one mailbox; Microsoft must also restrict the app to it
   (`INT-R-19`) with **Exchange Online RBAC for Applications** (role "Application Mail.Read" scoped to that mailbox),
   and the app must **not** hold a tenant-wide `Mail.Read` grant in Entra, which would bypass the scope. Steps and the
   check are in `docs/engineering/M365_MAILBOX_SETUP.md`. Until that is done, Microsoft would let the app read other
   mailboxes; this application still would not.
3. **Same path as a manual upload** (`INT-R-42/43`). Each message goes to `EmailIngestionService` under connector
   `M365_SALES`: stored whole, parsed per source, made a lead or left for review, exactly like an upload. A message
   the dealership already holds through either connector (by Message-ID) is not downloaded again and never makes a
   second lead (`INT-R-25`); this also stops an upload after the reader, or the reader after an upload, from adding
   a second source touch.
4. **Every `M365_POLL_INTERVAL` (default 10 minutes)**, first check a minute after start-up. A cursor (received
   time of the last message handled) lives in the connector's `config`; the very first check reads back
   `M365_BACKFILL` (default one day), not the whole mailbox. At most `M365_MAX_PER_CHECK` (200) messages per check;
   the rest follow at the next one. Each message is its own transaction; one that cannot be stored waits and is tried
   again (`INT-R-32`; amended by `ADR-168`). A message over 15 MB is recorded `FAILED`
   `TOO_LARGE` and left in the mailbox (`INT-R-33`).
5. **Acts for one dealership** (`M365_DEALERSHIP_CODE`, default `CARGEM`) through a connector principal with no user
   and no authority (`DealershipScoped`, `ADR-096`); lead capture accepts that principal's dealership. Another
   dealership never sees the mailbox's name or state (`EP-MAIL-005`) and cannot trigger it (`EP-MAIL-006`, 404).
6. **Visible, never silent** (`INT-R-38`). The Email intake page shows the mailbox, last and next check, what the
   last check found, and the last error in words; Check now for `integrations.manage`. Logs carry counts only.
7. **Manual upload stays** (`EP-MAIL-002`, `MAIL_MOCK_ENABLED`). Switching it off later is one setting
   (`MAIL_MOCK_ENABLED=false`) and a restart; nothing else changes. Turning the reader off is `M365_ENABLED=false`.

**Alternatives.** The Microsoft Graph Java SDK (a large new dependency for two GET calls); change notifications /
webhooks (need a public HTTPS endpoint, which the local and VPS set-up does not offer yet, and still need polling as
a safety net); IMAP with OAuth (its own consent set-up and a mail-protocol client, for no gain over two Graph calls); a delta query
(more state for no gain at this volume).

**Consequences.** Every message in the folder is stored, including non-lead mail, and appears as "Needs review"
when its sender is not a known source (`INT-R-20/22`); a rule for ignoring known non-lead senders is a follow-up.
Scheduling assumes one backend instance (single VPS); a second instance would need a lock. The client secret
expires on the date set in Entra: rotate it there and in `.env`; the page shows the sign-in failure when it lapses.

### ADR-101 — Controller becomes Sales Controller (`SALES_CONTROLLER`)

**Status.** Accepted 2026-12-15. The client asked in writing (15:34): "make Controller CONTROLLER as Sales Controller
SALES_CONTROLLER". This supersedes only the **code and name** chosen in `ADR-093` and `MD-04`; nothing else in them.

**Decision.** Migration `V22_10` updates the one `roles` row in place: code `SALES_CONTROLLER`, name "Sales
Controller". The row keeps its id, so its ten grants (`role_permissions`) and every user holding it
(`user_roles`) are untouched; no permission is added, removed or regranted. The application never decides access
from a role code (AGENTS §6.1), so no code path changes; tests that named the role are updated. Legacy references to
"Sales Assistant Manager" and "Controller" map to `SALES_CONTROLLER` (`MD-04` mapping).

**Consequences.** Upgrade tests pinned to versions before `V22_10` still name `CONTROLLER`, correctly for those
versions. Historical journals and changelog entries keep the old code as written.

### ADR-100 — Formatted lead email without a new dependency

**Status.** Accepted 2026-12-15. The client asked for a text editor in the email box (15:20), answering the question
left open in `ADR-099` §4.

**Context.** A rich-text editor library (TipTap, Quill, Lexical) is a new dependency (AGENTS §2), and storing or
sending user-written HTML needs a sanitiser on the server (another dependency) because the API, not the screen, is
the boundary (§6.1).

**Decision.** The body of an `EMAIL` message is a **small markup**, not HTML: `**bold**`, `*italic*`,
`__underline__`, `[text](https://…)`, lines `- item` and `1. item`, a blank line between paragraphs, and a
backslash for a literal `\ * _ [ ] - .`. The browser editor (`features/crm/components/RichTextEditor.tsx`) is an
editable area with a toolbar (Bold, Italic, Underline, Bulleted list, Numbered list, Link, Clear formatting) that
writes this markup (`lib/rich-text.ts`); pasting keeps the words only. The server builds the HTML part
(`crm/internal/service/EmailMarkup.java`) by escaping every character of text and allowing only `http(s)` links,
and sends plain-text and HTML alternatives (`EmailPort.sendAs`). The lead page shows stored emails formatted by
building React elements, never `dangerouslySetInnerHTML`. Comments, SMS and WhatsApp stay plain text.

**Alternatives.** A library editor plus a server HTML sanitiser (two dependencies, a larger attack surface, more
than the client asked for); a plain textarea (what the client rejected).

**Consequences.** The browser and server renderers must change together (each file says so; both have tests:
`EmailMarkupTest`, `rich-text.test.ts`). Headings, colours, images and tables are not supported; adding them is a
new decision.

### ADR-099 — Lead screen and conversation after the client's phase 5 test

**Status.** Accepted 2026-12-15. The client asked for every part in writing (14:43) after testing phase 5.

**Context.** Testing the board and lead page, the client found that a lead moved to **Won / Sold** vanished (the board
query showed open leads only), asked for list filters, a card that opens on a click, a different lead page layout,
a Communication panel with Send SMS / email / WhatsApp, and a way for any user to add their own email.

**Decision.**

1. **Won leads stay on the board** in the Won column; lost leads still leave it (`LEAD-R-22`). A holder of
   `crm.configure` (Sales Manager, System Admin) hides a lead from the board and list, or shows it again
   (`EP-LBC-008`, `V22_9`); the list has a "Show hidden leads" check box for them. No other rule changes.
2. **List:** newest lead first (board too, within a stage); source, stage and assignee filters for those who see
   every lead (`crm.assign_lead`), kept in the URL. **Board:** the whole card is the lead link (a stretched link, so
   it stays one keyboard stop); dragging and the Move to list are unchanged; won cards do not move.
3. **Lead page layout** (`M-CRM` §8.1 as built): Actions (move, assign, mark lost) only for `crm.assign_lead`
   holders, as the client named System Admin, Sales Manager and Controller; then Enquiry; then Sources and **Other
   enquiries** side by side; then History (one third) beside **Communication** (two thirds). A Sales Executive moves
   a lead on the board; marking lost from the lead page is a manager action in this layout.
4. **Communication** uses the existing conversation store `lead_messages` (`EP-LBC-009/010`): a comment box
   (`NOTE`), and Send email, Send SMS, Send WhatsApp. **Email** is sent from the salesperson's own address
   (`ADR-085`, `CRM-R-102/103`) after the request commits, with the outcome recorded (`SENT`/`FAILED`);
   locally it goes to Mailpit, in production through the SMTP of `OD-009`. The editor is a plain-text box: a
   rich-text editor would be a new dependency and HTML mail needs sanitising, so it waits for a request.
   **SMS and WhatsApp** have no provider (`OD-INT-7`; first written `OD-INT-2`, an ID already in use, corrected the same day): the dialog records the message and says it was not sent.
5. **My profile** (`/account`) for every user: name, username, roles, **own email** (`EP-AUTH-015`, current
   password required because the email is also a sign-in identifier, `ADR-073`) and change password.

**Alternatives.** Keep won leads off the board and add a "Won" report (rejected by the client); send SMS through a
provider now (needs an account and spend, `AGENTS` §11.2); let a user change their email without a password
(a stolen session could then take over the account through a reset).

**Consequences.** Two new audit actions (`LEAD_MESSAGE_SENT`, `LEAD_BOARD_VISIBILITY_CHANGED`); won leads
accumulate on the board until hidden (the 500-card cap still applies).

### ADR-098 — The generated client and the accessibility check: `openapi-typescript` and `@axe-core/playwright`

**Status.** Accepted 2026-12-15 (M1 phase 5, `M1-11`, `M1-12`). Both are named in the approved stack (`AGENTS` §2:
"generated TypeScript client", "Playwright, axe"; §3: `openapi:generate`); this records which packages. Dev
dependencies only: neither reaches the browser bundle.

**Context.** The frontend's wire types were written by hand, so a renamed server field broke a screen at run time.
`TESTING_STRATEGY` gate G7 asks for zero axe critical or serious violations, and nothing ran axe.

**Decision.**

1. `openapi-typescript` 7.13.0 (MIT) turns `/v3/api-docs` into `frontend/src/generated/openapi.ts` (types only, no
   runtime code). `npm run openapi:generate` regenerates it against a running backend; the file is committed and never
   edited by hand. Feature types (`features/crm/types.ts`, `features/integrations/types.ts`) derive from it and name
   the fields the server always sends, because springdoc marks every field optional. The hand-written `api` client
   stays: no runtime client library is added.
2. `@axe-core/playwright` 4.14.1 (MPL-2.0, used unmodified as a test tool) runs WCAG 2 A and AA rules on each CRM
   screen in `e2e/crm.spec.ts`; a violation fails the test.

**Alternatives.** A runtime client generator (`openapi-fetch`, `orval`): more than types, and a second way to call
the API beside `api-client`. Hand-written types: what was there, and why fields drifted. Axe in Vitest with jsdom:
cannot measure colour contrast, which is the rule that found a real defect here (grey text at 3.19:1).

**Consequences.** Regenerating needs the backend running. Two more dev packages to keep current.

### ADR-097 — QR code for authenticator set-up: `qrcode-generator` in the frontend

**Status.** Accepted 2026-12-15. The user asked for it in writing (12:13: "add the qrcode-generator library to the
frontend so the authenticator set-up screen shows a QR code"). New frontend dependency.

**Context.** Authenticator enrolment (`ADR-075`) showed only a typed setup key. Typing 32 characters on a phone is
slow and error-prone, and the server already returns the `otpauth://` URI an authenticator scans.

**Decision.** Add `qrcode-generator` 2.0.4 (MIT, no dependencies, about 25 kB) and draw the code as React SVG in the
browser (`components/ui/QrCode.tsx`). The secret never leaves the page for an image service; no `innerHTML`, no data
URL, so the CSP is unchanged. The typed key stays on the screen as the fallback. Colours come from two tokens that do
not follow the theme (`--qr-light`, `--qr-dark`), because many scanners cannot read an inverted code.

**Alternatives.** Hand-written QR encoder (no dependency, but Reed–Solomon and masking are easy to get subtly
wrong); server-side image (a Java dependency instead, and the secret crosses another boundary as an image); keep the
typed key only (the user rejected this).

**Consequences.** One more package to keep current. It runs only on the set-up screen.

### ADR-096 — Dealership scoping in the application: Hibernate `@TenantId` for business entities, explicit scoping for identity and audit

**Status.** Accepted 2026-12-14 with the V22 approval (`MD-09`, 15:08). No new dependency.

**Context.** V22 makes the dealership part of every business row and changes permissions to be per dealership
(`ADR-045`, `TENANCY_DESIGN_REVIEW` §4). Row-level security is the second line (`V23`, approved 2026-12-28, not built; `MD-22`), and the
application connects as a role that bypasses it (§0.2). Until then the application alone must keep every read and
write inside the signed-in user's dealership, and it must refuse rather than default (`AGENTS` §6.1a).

**Decision.**

1. **The principal carries the dealership.** `CargemPrincipal` and the partner client both implement
   `platform.api.tenancy.DealershipScoped`. The dealership comes from the user's one live membership, never from a
   header, parameter or body. Permissions come only from roles held in that dealership, and only while the
   membership is `ACTIVE` and the dealership active; otherwise the user holds none and sign-in is refused with
   the ordinary `INVALID_CREDENTIALS` (audit reason `NO_ACTIVE_MEMBERSHIP`). The session check re-reads the
   membership, so a suspension ends live sessions at the next request.
2. **Business entities use Hibernate `@TenantId`.** A `CurrentTenantIdentifierResolver` returns the principal's
   dealership, or `-1` when there is none: every query then matches nothing and every insert fails its foreign
   key, so a missing scope refuses instead of reading all dealerships. Hibernate adds the dealership to every
   query, find-by-id and insert of a scoped entity; repositories need no extra predicate.
3. **Identity and audit are scoped explicitly.** `user_roles`, memberships and `audit_logs` are read during
   sign-in and the session check, before any dealership is in scope, so their queries name the dealership
   themselves. `TenancyContractSchemaTest` fails if an entity on a dealership table has neither `@TenantId` nor
   a recorded reason for explicit scoping.
4. **An administrator acts only inside their dealership.** User administration, recovery (temporary password,
   second-factor reset, invitation, reset email) and role holder counts are limited to live members of the
   administrator's dealership; anyone else answers `404`, exactly like an unknown id. Global role definitions stay
   global (`TQ-2`).

**Alternatives.** A repository predicate on every query: rejected — one forgotten predicate leaks a dealership, and
find-by-id would need replacing everywhere. A Hibernate filter: rejected — it does not apply to find-by-id. A
schema or database per dealership: rejected in `ADR-045`.

**Consequences.** Code that runs with no principal (start-up, scheduled jobs) reads no dealership data through
scoped entities; such code must establish a dealership explicitly when it is built. Database constraints added by
V22 (composite keys to the parent's and the membership's dealership) refuse cross-dealership rows even if the
application is wrong. `TQ-8` (dealership administrators cannot edit global roles) is **not yet enforced**: it must
ship before a second dealership is created.

## 4. Superseded planning assumptions

| Planning draft | Superseded by | Reason |
|---|---|---|
| 37 permissions | ADR-014 (31 codes), now ADR-042 | Consolidated, then replaced by runtime grants |
| 31-code fixed catalog | ADR-042 | Client requires runtime control of every action and menu |
| `data_scope` ALL/SELLABLE/OWN on roles | ADR-010 | Ambiguous for multi-role users; no requirement |
| No row-level scoping (`ADR-010`) | **ADR-045** | Multi-tenancy makes tenant isolation mandatory; the single-site premise no longer holds |
| Single site (`ASM-001`, `OD-007`, `AGENTS.md` §1, `NG4`) | **ADR-046** | The business operates four sites and must add more without code change |
| Site-level module enablement (proposal, 2026-12-04) | **ADR-047** | Withdrawn at the client's direction: modules are present at every site; restriction is by role and permission |
| `vehicles.purchase_price` column | ADR-018 | Duplicate source of truth |
| `sales(vehicle_id)` unique | ADR-024 / ERD §6.3 partial index | Blocked legitimate resale after cancellation |
| Separate `vehicle_images` + `vehicle_documents` | ADR-016, ADR-023 | Two implementations of the same rules |
| Materialised dashboard views | ADR-011 | Unnecessary complexity at this scale |
| Transactional outbox for future integrations | ADR-032 | Consumers now exist, so it is reinstated |
| VAT as metadata only | ADR-030 | Two stock schemes need real VAT arithmetic |
| Local-volume-only file storage | ADR-031 | Volume and future hosting |
| No customer entity | ADR-017 | A sale needs a buyer |
| Greenfield delivery | ADR-029 | A live legacy system exists |
| `OD-PAY-1` as *payroll compliance scope* | **`OD-HR-1`** (2026-12-05) | `OD-PAY-*` now belongs to the payment module (`M-PAYMENT`); an id is never reused for a second question. No answer had been recorded against the old id, so nothing was lost |

## 5. Open decisions

These require business or owner approval. Each lists the default in force until decided.

| ID | Decision needed | Owner | Default if unresolved | Required by |
|---|---|---|---|---|
| OD-001 | Enable MFA (TOTP) after MVP? | Director / Admin | No MFA, compensating controls (AR-01) | **CLOSED 2026-12-08 — approved, see ADR-075** |
| OD-002 | Confirm VAT invoices are issued by an external accounting system, and that stock is sold under the margin scheme **First half answered 2026-12-09 (`Q-003`, `ADR-077`): the platform issues the customer invoice.** Still open: the margin scheme | Finance / Director | VAT recorded as metadata only; no invoices generated | MS-4 |
| OD-003 | Reservation policy: default expiry, deposit requirements, cancellation and refund terms | Sales Manager | 7 days, deposit optional, terms configurable | MS-5 |
| OD-004 | Publication gate values: minimum images, required documents, approval requirements | Inventory Manager | 3 images, `V5C` + `HPI_CHECK`, gates configurable | MS-3 |
| OD-005 | Discount approval: who approves below-minimum sales and whether a margin threshold also triggers approval | Director | `SALES_MANAGER` holds `inventory.approve`; limits configurable | MS-4 |
| OD-006 | Retention schedule sign-off (audit 6 years, customers 7 years, files life of vehicle + 1 year) | Director / accountant | Documented but unenforced | Before release |
| OD-007 | **Closed 2026-12-04:** multi-site is confirmed by the business architecture. Sites are data, unlimited per dealership (ADR-046). Multi-tenancy is also confirmed (ADR-045). | Director | Closed | — |
| OD-008 | Backup RPO/RTO sign-off and off-box destination | Director / Admin | 24 h / 4 h, object storage | MS-7 |
| OD-009 | Hosting, domain and SMTP provider selection; credentials provisioned | Admin | Provider-independent configuration; env vars only | Before staging |
| OD-010 | Final permissions for `HR_MANAGER` and `EMPLOYEE` | Director | As seeded (read-only) | Post-MVP |
| OD-011 | Auto Trader integration timing and account credentials | Director | Not integrated | Post-MVP |
| OD-012 | Whether customer personal data may be stored at all in MVP, or only held in the finance system | Director / DPO | Store minimal customer records (ADR-017) | MS-R3 |
| OD-013 | Should a Sales Manager or Sales Controller see only their own team or site in reports and on the board, instead of the whole dealership? | Client | **ANSWERED 2026-12-28:** the whole dealership, as built (`ADR-108`, `MD-02`) | Before teams are used |
| OD-014 | Teams: which teams exist and who is in each. **Resolved 2026-12-16 by `ADR-110`:** managers set them up in the application | Client | — | Closed |
| OD-PRIV-1 | Confirm the per-set Records/Layouts/Scripts grants for the privilege sets. **Verified 2026-12-02:** the live system has ~23 distinct privilege sets and **80 named accounts**, not 28 sets; `[Full Access]`, `[Read-Only Access]` and `Administrator` confirmed | Director / Admin | Name-derived defaults for the observed sets, flagged provisional | MS-R1 |
| OD-PRIV-2 | Whether any privilege set needs record-level scoping (e.g. Sales sees only own leads) | Director | Matrix-level only | Post-cutover |
| OD-VAT-1 | Margin-scheme invoice presentation: VAT on top, or accounted on the margin | Finance / accountant | Both modes available; default VAT on top, `pending_approval` | MS-R3 |
| OD-VAT-2 | Confirm VAT rate and reclaim treatment per scheme | Finance | 20.00%, flagged `pending_approval` | MS-R2 |
| OD-MIG-1 | FileMaker extraction method and cutover window | Director / Tech Lead | **CLOSED 2026-12-11 — not needed now** | MS-R0 |
| OD-AI-1 | AI provider, data residency and PII handling / DPIA | Director / DPO | Provider chosen by env; no PII to third party without DPIA | MS-R4/R5 |
| OD-WA-1 | **Answered 2026-12-31 (user, 10:27 and 10:29): the new sales number `+447414466073`,** connected directly, without a partner and without Meta's review. The user registered it at Meta and added the payment method the same morning (10:40); nothing in its old WhatsApp chats mattered. `+447481604200`, published in many places, stays on its phone with its chats (30 December, 16:53) and is not connected (our reading of 10:27) | User | Closed. `WHATSAPP_SETUP`, section 0 | Before the first real customer message |
| OD-INT-7 | **WhatsApp answered 2026-12-30 (`ADR-160`): Meta's Cloud API, directly. SMS is still open.** **Added 2026-12-15** (first written as `OD-INT-2`, which already meant the mailbox provider). SMS and WhatsApp provider for lead messages (e.g. Twilio, MessageBird, WhatsApp Business via a provider); a paid service and an account, so it needs the Director (AGENTS §11.2) | Director | Send SMS / Send WhatsApp **record** the message on the lead (`LOGGED`) and say plainly it was not sent | Before staff rely on it |
| OD-INT-1 | Which integrations are active, their accounts and rate limits | Director | Provider-independent adapters; credentials via env | MS-R6 |
| OD-HR-1 | Payroll compliance scope (PAYE/NI, pension, RTI, statutory pay) | Director / accountant | Deferred post-cutover | Post-cutover |
| OD-MOB-1 | Mobile auth model (bearer token vs OAuth2/OIDC) | Director / Tech Lead | Bearer path reserved; not implemented | Post-cutover |
| OD-DUE-1 | Is the 20p lookup provider UKVD, and does one call return MOT and spec data too? | Buyer team lead | Cache everything returned; one paid call per VRM/VIN | MS-R3 |
| OD-DUE-2 | Is VAT on purchase fees always 20%, or does it vary by fee type? | Finance | 20% where the fee's VAT flag is set, `pending_approval` | MS-R3 |
| OD-DUE-3 | What exactly is the "Assured Fee"? | Buyer team lead | Treat as a named fee line with a VAT flag | MS-R3 |
| OD-DUE-4 | Does `Wallet` mean Cargem's own cash, and what distinguishes LE Capital / Infinit? | Director / Finance | Funders modelled as a reference list with a `is_own_cash` flag | MS-R3 |
| OD-DUE-5 | When `On Finance` is Yes, may the purchase proceed and who settles the finance? | Director | Blocks promotion until recorded as settled | MS-R3 |
| OD-DUE-6 | Is there an approval threshold on a payment amount? | Director | No threshold; every payment audited | MS-R3 |
| OD-DUE-7 | Are the alternative address and Invoice To independent or always paired? | Buyer team lead | Independent, both optional | MS-R3 |
| OD-DUE-8 | Who may cancel a paid due-in? | Director | `duein.cancel` holders, audited | MS-R3 |
| OD-DUE-9 | Does promotion always create the purchase invoice, or can they differ? | Finance | Always created together (atomic) | MS-R3 |
| OD-DUE-10 | Retention for invoice images and OCR payloads | Director / DPO | Life of vehicle + 1 year, per retention policy | Before release |
| OD-NEWIN-1 | Confirm the real vehicle status list and order. Does `In Stock` mean available or prepared? | Director / Stock Manager | **ANSWERED 2026-12-11** — keep the stages as described: **New-In, Due-In, In Stock, Reserved, Purchase, Sold, Handover**. They are the operational labels over the 17-value enum; no enum value or transition changes (`Q-078`) | MS-R3 |
| OD-NEWIN-2 | Beyond weekends, are bank holidays excluded from the 48 MPI working hours? | Workshop Manager | Weekends only | MS-R3 |
| OD-NEWIN-3 | Does "48 hours" mean 48 elapsed working hours or 48 clock hours counted on working days? | Workshop Manager | 48 clock hours counted on working days | MS-R3 |
| OD-NEWIN-4 | Keep all 11 tabs, or group into identity / paperwork / money / selling / history? | Director | Keep the 11 labels, grouped into 4 sections | MS-R3 |
| OD-NEWIN-5 | Should the deal-builder quote be versioned and re-printable, or always live? | Sales Manager | Versioned and re-printable | MS-R3 |
| OD-NEWIN-6 | Who may see the Invoice modification log besides super admin? | Director | A dedicated capability, not generic admin | MS-R3 |
| OD-NEWIN-7 | Is `Live on Trade` a consumer listing state or a trade-only flag? | Sales Manager | Trade-only, distinct from publication | MS-R3 |
| OD-NEWIN-8 | When `Reserved`, does the car leave the default stock list? | Sales Manager | Remains listed with a Reserved tag | MS-R3 |
| OD-NEWIN-9 | Is the Valeting task assigned to a role or a person? | Valet Manager | Assigned to a role queue | MS-R3 |
| OD-NEWIN-10 | Do MPI and Health Check run in parallel or strictly in sequence? | Workshop Manager | Sequential, MPI gating HC | MS-R3 |
| OD-LOG-1 | Is geo-fenced tracking required in the 16-week delivery, or can it land with the mobile app later? | Director / Tech Lead | Manual movement ships first; geo-fencing lands with the mobile client | MS-R6 |
| OD-LOG-2 | Is there a device already in each van, and does it stay with the driver? | Director | Device model assumed; no hardware purchased | MS-R6 |
| OD-LOG-3 | Resolved 2026-12-03: a driver **can move several cars on one transporter**, so tracking is per **trip** with a vehicle manifest and multiple stops, not per vehicle. Remaining sub-question: how many cars does the largest transporter carry? | Logistics Controller | Trip aggregate; capacity configurable per trip | MS-R6 |
| OD-LOG-4 | Confirm the site geography: radius circles or polygons, and at what size? | Logistics Controller | Radius circles, size per site, configurable | MS-R6 |
| OD-LOG-5 | Is Thames really never worked on, or is minor work sometimes done there? | Director | Pure storage: time there counts as idle | MS-R6 |
| OD-LOG-6 | What are the real MOT warning thresholds (days, or by band)? | Logistics Controller | 30 days, configurable | MS-R6 |
| OD-LOG-7 | Should a car with open `Repairs` tasks be blocked from moving to Rainham, or only warned? | Workshop Manager | Warn, do not block | MS-R6 |
| OD-LOG-8 | Who dispatches — is `Move To` set centrally or by the delivery driver? | Logistics Controller | Both permitted; every change audited | MS-R6 |
| OD-LOG-9 | Is there a maximum time in `IN_TRANSIT` to alert on, and who is alerted? | Logistics Controller | 8 hours; dispatcher alerted | MS-R6 |
| OD-LOG-10 | Do drivers consent to location tracking, and is there a policy or union constraint? | Director / DPO | Collect only during an active trip; no raw trail retained | Before MS-R6 |
| OD-LOG-11 | How many cars does the largest transporter carry, and is capacity fixed or per vehicle type? | Logistics Controller | Configurable per trip | MS-R6 |
| OD-LOG-12 | When a partly loaded transporter returns with a car still aboard, should that car's location revert silently or require confirmation? | Logistics Controller | Flagged for confirmation | MS-R6 |
| OD-LOG-13 | Can a trip be handed to another driver mid-route, and if so who is tracked? | Logistics Controller | One driver per trip; handover starts a new trip | MS-R6 |
| OD-BOOK-1 | Is the £99 a refundable deposit deducted from the sale, or a non-refundable booking fee? | Director / Sales Manager | Refundable and deducted, flagged `pending_approval` | MS-R3 |
| OD-BOOK-2 | The booking hold is 2 days but `OD-003` records a 7-day reservation default. Two hold types, or is 2 days the new default? | Sales Manager | Two settings: booking hold 2 days, direct reservation 7 days | MS-R3 |
| OD-BOOK-3 | Is a booking required before any viewing, or can a walk-in viewing be recorded without taking the £99? | Sales Manager | Walk-ins recorded without payment; the £99 applies to advance bookings | MS-R3 |
| OD-BOOK-4 | Who may take the £99 and who may approve a PX final value? | Director | `booking.take_payment` and `booking.px.approve` held by sales managers | MS-R3 |
| OD-BOOK-5 | `Deposit`, `Sold` and `N T U` are outcomes, not appointments. Separate field, or keep as categories? | Sales Manager | Kept as categories for parity; funnel counts filter by group | MS-R3 |
| OD-BOOK-6 | Is the STC value binding, or can it change on inspection without documented reason? | Director | Provisional; a change requires a recorded reason | MS-R3 |
| OD-BOOK-7 | Are AutoTrader and WBAC figures entered by hand or fetched from an API? | Director | Entered by hand from the customer's quote, flagged `pending_approval` | MS-R3 |
| OD-BOOK-8 | Does `Email IDD` send an ID document request, and what is retained? | Director / DPO | Sends a request; documents stored as restricted files | MS-R3 |
| OD-BOOK-9 | Multi-site: is a diary per site, per user, or both? | Director | Per user with a site filter, pending `OD-007` | MS-R3 |
| OD-BOOK-10 | Does a no-show release the hold automatically, and is the £99 retained? | Sales Manager | Released at expiry; £99 treatment follows `OD-BOOK-1` | MS-R3 |
| OD-TEN-1 | Is the DMS a product Cargem will **sell**, or an internal system that may be sold later? | Director | Platform layer reserved, not built until answered | MS-R8 |
| OD-TEN-2 | Who operates the platform — Cargem itself, or a separate company? | Director | Cargem as operator, flagged provisional | MS-R8 |
| OD-TEN-3 | Is historical Cargem data migrated as tenant 1, or only open stock? | Director | Full history as tenant 1 | MS-R0 |
| OD-SITE-1 | Do the four sites map to distinct **cost centres**, or only to locations? | Director / Finance | Locations only, cost centre column reserved | MS-R3 |
| OD-SITE-2 | Can a vehicle be **owned** by one site and sold by another, or is ownership dealership-level? | Director / Finance | Ownership at legal-entity level only | MS-R3 |
| OD-SITE-3 | Which sites will have staff holding workshop capabilities at launch? | Workshop Manager | Canning Town and Beckton | MS-R1 |
| OD-SITE-4 | Does Cargem want per-site HR records for temporary staff, or purely central today? | Director / HR | Central only; per-site reserved | MS-R7 |
| OD-SITE-5 | Above what value or for which routes does a vehicle transfer need approval? | Logistics Controller | All transfers between sites require approval | MS-R1 |
| OD-MOD-1 | Which modules does Cargem subscribe to now, and which are future? | Director | All specified modules entitled; seed as such | MS-R1 |
| OD-MOD-3 | Should a "site type" suggest a default privilege set when a site is created? | Director | No default set; explicit assignment only | MS-R1 |
| OD-SUP-1 | Under what conditions may platform support access tenant data, and who approves it? | Director | 60-minute read-only grant, tenant-visible | Before MS-R8 |
| OD-LEG-1 | Will any future dealership share Cargem's legal entity, or is every tenant its own? | Director | Every tenant is its own entity | Post-cutover |

Open decisions are reviewed at the start of every milestone. Any that blocks a milestone is escalated rather than silently defaulted.

### 5.1 Status of decisions reviewed at the MS-0/MS-1 boundary (2026-11-30)

The project owner reviewed the blockers and confirmed the following. **None of these is a final
business decision**; each remains open with an agreed interim position and an explicit constraint
that the corresponding behaviour must be configurable, not hard-coded.

| ID | Interim position agreed | Constraint recorded | Remains open because |
|---|---|---|---|
| OD-003 | 7-day default expiry; deposit optional; deposit amount recorded | Duration, deposit requirement, cancellation and refund terms must all be settings, not constants | Commercial terms are a Sales Manager decision |
| OD-004 | Publish requires price, minimum price, 3 images, `V5C` + `HPI_CHECK`, passing inspection | Gate values and any approval requirement must be settings; a vehicle cannot be published while a gate fails | Inventory Manager sets the real gate values |
| OD-005 | `SALES_MANAGER` holds `inventory.approve` and approves below-minimum sales | Approval must be role-based with configurable thresholds; every request, approval, rejection and change is audited | Director sets the hierarchy and limits |
| OD-009 | Infrastructure stays provider-independent; domain, SMTP, storage and other infrastructure arrive only as environment variables | No provider, domain or paid SMTP service is committed; no credentials are invented or committed | Final deployment plan needs approval |

**Consequences for the codebase, in force from MS-1 onward:**

1. No provisional business value may be written as a literal in application code. OD-003, OD-004 and OD-005 values live in `system_settings` and are read at runtime.
2. `system_settings` gains a `pending_approval` flag and an `approved_by`/`approved_at` pair so a value can be operational while still marked as awaiting business sign-off.
3. The values seeded for these three decisions are recorded with `pending_approval = true` and named in this table. Removing that flag is a governance action, not a code change.
4. Before MS-3, MS-4 and MS-5 begin, these three decisions will be presented again with their recorded defaults and recommended alternatives for explicit approval.
5. Changing an interim value is a `SETTING_CHANGED` audit event with the actor, old value and new value.
