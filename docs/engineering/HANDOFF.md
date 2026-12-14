# HANDOFF — Resume Here

> **Purpose:** everything a fresh session needs to continue without re-reading the whole planning set.
> **Read this first, then run `node scripts/session-start.mjs`, then the newest `docs/journal/` entry.**
> **Last updated:** 2026-12-14 · branch `docs/rebaseline` · the script prints the exact commit.

---

## 0. Where to start, right now

### 0.0 Baseline verified 2026-12-14 — read this before anything below

[The 2026-12-14 journal](../journal/2026-12-14-baseline-verification.md) is the current position. **Measured,
executed:** Flyway `V1–V19` apply to a clean PostgreSQL 16 (`V19` included); `./gradlew test` **71/71**;
`./gradlew securityTest` **26/26**; `./gradlew integrationTest` **0 tests — empty suite, not a pass** (`D-011`);
frontend build clean, `npm test` **13/13**, lint clean. The "88 backend tests" below is superseded.

**The application did not start against PostgreSQL before this session** — three boot defects (`D-007` CHAR
mapping, `D-008` missing `IdentityPort` implementation, `D-009` stale JPQL) plus stale security fixtures
(`D-010`). All fixed; see `DEFECT_REGISTER`.

**Machine note:** on Docker Engine 29, Testcontainers 1.21.0 needs `%USERPROFILE%\.docker-java.properties` with
`api.version=1.44` (`D-012`). Without it every `@SpringBootTest` fails with "Could not find a valid Docker
environment".

**Phase 1 slice 1 done (same day):** `CONTROLLER` (10 codes) and `RECEPTIONIST` (3 codes) seeded by `V19_1`
(`ADR-093`), existing §14 codes only — `users.manage_salespeople` and `crm.book_appointment` are still not
created. `PermissionMatrixTest` covers both roles' grants and refusals; `securityTest` **31/31**. It also caught
`D-013` (lead creation 500 since `V19`), now fixed. Tenancy keeps `V20–V23`.

**Next action:** review the tenancy schedule `V20–V23` (ERD §6.0) with the user **before** `V20` runs on any real
database; then `V20` dealerships/sites/memberships + Cargem tenant + four sites, with the first
`@Tag("integration")` isolation tests (`D-011`).

### 0.0a Earlier position (2026-12-10/11)

**CRM is specified and its core is built.** Read
[the 2026-12-10 journal](../journal/2026-12-10-crm-spec-and-core.md) first, then
[M-CRM-AUTOMATION](../product/modules/M-CRM-AUTOMATION.md).

**Scope is now Admin + CRM** (`ADR-087`); full inventory is deferred. `docs/product/modules/M-CRM.md` §8.1 is
the lead-screen specification and §5.2 of `M-LEAD-LIFECYCLE` is the Lost rule.

**Built:** `V16`/`V17` (CRM schema + seed), `com.cargem.crm` domain and service, and six endpoints —
`GET /crm/board`, `GET /crm/leads/{id}`, `POST /crm/leads`, `POST /crm/leads/{id}/stage`, `.../lost`, `.../assign`.
88 backend tests pass.

**Not built, in order:** the CRM UI (board, lead screen, settings), the automation dispatcher behind
`EmailPort`/`SmsPort`, activities/messages/reports, weighted round-robin assignment.

**Ask before wiring a real provider:** `Q-019` SMS provider, `Q-020` placeholder list, `Q-023` send capability.

### 0.1 CRM acquisition and engagement — captured 2026-12-10

The 2026-12-10 client meeting added nine requirements. They are **specified, not built**, and most provider
detail is **blocked on API documentation we do not have**.

| Document | Owns |
|---|---|
| [M-LEAD-ACQUISITION](../product/modules/M-LEAD-ACQUISITION.md) | Auto Trader and CarGurus lead fields, message-body availability, channels, buying signals, advert metrics, the per-provider capability sheet |
| [M-CRM-ENGAGEMENT](../product/modules/M-CRM-ENGAGEMENT.md) | Customer identity across channels, follow-up nudges, lost-lead retention and stock matching, caller identification, recording references, the unified timeline |
| [CRM_GAP_ANALYSIS_2026-12-10](./CRM_GAP_ANALYSIS_2026-12-10.md) | Requirement-by-requirement reconciliation, API assessment, data-model impact, readiness |

New requirements `FR-CRM-052…060`, stories `US-CRM-028…036`, tests `TST-CRM-028…036`. Decisions `ADR-088`
(provider intelligence is provider data, never blended with ours) and `ADR-089` (lost leads are retained and
matched, never auto-contacted).

**The key distinction, do not collapse it:** the client saw fields in the providers' **web interfaces**. That
proves the providers hold the data, not that an API exposes it. `ACQ-R-1` records this; every provider connector
stays **disabled** until its capability sheet is complete.

**Buildable now, with no provider dependency:** customer contacts (`FR-CRM-057`), follow-up nudges
(`FR-CRM-054`), lost-lead retention (`FR-CRM-055`), stock matching behind configuration (`FR-CRM-056`), the
caller-lookup surface (`FR-CRM-058`).

**Blocked on the client/provider:** message body (`Q-028`), provider field set (`Q-027`), history window
(`Q-032`), buying signals (`Q-030`), advert metrics (`Q-031`), telephony (`Q-035`), recordings (`Q-036/037`).

### 0.2a Workflow review 2026-12-10 — proposal, not approved

[WORKFLOW_REVIEW_2026-12-10](./WORKFLOW_REVIEW_2026-12-10.md) reconciles the client's **full business
operation** — acquisition and OCR, transport, New In, workshop and WIP, reservations, reporting and AI —
against the specification. It is a planning report: **no requirement, `ADR`, milestone or module boundary was
changed.**

**Four questions block the affected builds:** `Q-045` (WIP basis — committed vs incurred), `Q-046` (HPI/finance
settlement), `Q-055` (Hot/Warm/Cold ownership), `Q-059` (business customer model). None blocks CRM.

**The CRM slice is unaffected and continues.** Milestones are unchanged: `MS-R2` inventory, `MS-R4` CRM, then
`MS-R3` deal and `MS-R5` workshop/logistics/OCR.

**The one accounting conflict:** `vehicle_costs` records only *incurred* cost, and landed cost is the sum of
live rows (`ERD` §5.4, `VAT-8`). WIP needs committed spend, which must **not** be written to that ledger —
the proposal is a read-only `v_workshop_wip` (`Q-045`).

**The transcript itself was not supplied**, so the analysis is against the brief's requirement enumeration;
`R-15` records that gap. **Next session:** answer the four questions, then continue `WP-1` (CRM board and lead
screen) — do not start Due-In, workshop, WIP or AI work.

**Email-first acquisition, decided 2026-12-10 (`ADR-091`).** Only **Auto Trader** exposes an API; CarGurus, AA,
Carwow, Cazoo, eBay Motors Group and ClickDealer deliver leads by **email** to `sales@cargem.co.uk`, and Auto
Trader also emails. The sales mailbox is therefore the **primary** channel, and the email connector moves into
the CRM slice (`MS-R4`); the remaining API adapters stay `MS-R6`. Rules: `INT-R-33…37`, `FR-INT-026…028`.
**The parsers cannot be written without one real message per source (`Q-065`)** — that, the mailbox provider
(`Q-063`) and the live-vs-dedicated inbox choice (`Q-064`) are the unblocking set.

**Mailbox answered 2026-12-10.** Microsoft 365, read through **Graph**, **fetch-only**: `sales@cargem.co.uk` is
used only to fetch leads and never to send. A new enquiry stores the initial message; replies come from the
assigned salesperson (`ADR-085`). A known customer gains the vehicle interest; an enquiry about a vehicle they
already have an open lead for creates no new lead (`INT-R-39`; `Q-069` asks whether the message is archived or
deleted). **`Q-065` is deferred to parser development**, so the connector is buildable now and the parsers are
not.

**Third-party lead intake API, specified 2026-12-10 (`ADR-092`).** [M-LEAD-INTAKE-API](../product/modules/M-LEAD-INTAKE-API.md)
is the partner contract: `POST /api/v1/integration/leads`, hashed API keys (`cgk_live_` / `cgk_test_`),
idempotency on `externalRef` plus `Idempotency-Key`, customer matching on phone/email, and a sandbox selected by
the key prefix.

**Built 2026-12-10:** `V18` (`api_clients`, `api_client_keys`, `lead_intake`, additive `leads.vehicle_vrm` and
`leads.sandbox`), `ApiKeyService` + `ApiKeyAuthenticationFilter` on a separate stateless chain, `LeadIntakeService`,
`LeadIntakeController` (push, lookup, health), and `LeadIntakeRulesTest`. **`gradlew test` passes; formatting
applied; the PostgreSQL integration suite was not run (Docker was unavailable).** **Not built:** admin key
issuance, sandbox reset, rate limiting, and the integration tests. Do not issue a live key yet.

### 0.2b CRM module plan 2026-12-11 — proposal

[CRM_MODULE_PLAN_2026-12-11](./CRM_MODULE_PLAN_2026-12-11.md) audits the CRM against the client's expanded
brief: 23 features classified, 10 process diagrams, an RBAC matrix, a reporting specification and readiness by
story. **The business rules are a proposal; the requirements and stories are allocated.**
`FR-CRM-061…070`, `US-CRM-037…046`, `TST-CRM-037…046` and their trace rows were added. No role or permission
was seeded.

**Most of the brief is already specified**, not missing: pipeline, lost reasons, acquisition, identity,
nudges, reservations and invoicing all have owners. The genuinely new work is the **Receptionist role and
walk-in flow**, the **Controller cross-team performance grant**, a **configurable viewing interval**, an
explicit **lead → deal conversion trigger**, and **vehicle-level reporting**.

**Defect found:** requirements cite `crm.customer.manage` and `crm.view_lead_all`, but the catalogue contains
only five CRM codes. Do not seed either code until the owning requirement is corrected and approved.

**Seven questions block the new work:** `Q-071` Receptionist grants · `Q-072` Controller cross-team scope ·
`Q-073` deal conversion · `Q-074` viewing interval · `Q-075` performance counting · `Q-076` name fallback ·
`Q-077` weighted round-robin. **Next task remains `WP-1`** (CRM board and lead screen); do not implement the
receptionist flow, round-robin, or deal conversion before these are answered.

**Answers received 2026-12-11.** Refunds: only the **£99** is refundable (`BD-004`); multiple deposits are
allowed (`BD-001`); one car sells to one customer (`BD-003`); auto-submit with a manager/admin **Refund** button
for multiple reservations (`BD-008`). Tax point = final payment (`OD-PAY-1`); wash defined (`OD-MET-2`);
`OD-MIG-1` closed. A **deal** is a completed lead that produced a purchase (`Q-026`), stored separately with its
lead count. **`Q-029` supersedes its earlier answer:** telephone leads expose **only the number**, not caller
details. Telephony and recordings are deferred (`Q-035…037`). `OD-NEWIN-1` is answered: the seven stage labels
are kept (`Q-078`).

**Customer profile built 2026-12-11 (`V19`).** Identity, licence, company, address and contact fields; source is
a FK to `lead_sources`; VRM lives in `customer_vehicle_interests`, not on the customer. Endpoints
`POST /crm/customers` and `GET /crm/customers/{publicId}`, guarded by `customers.manage`/`customers.view`.
**`V19` is not yet applied to PostgreSQL — Docker was unavailable.**

### 0.2c Management decisions 2026-12-11 — reconciled

[MANAGEMENT_DECISIONS](./MANAGEMENT_DECISIONS.md) records `MD-01…MD-07` (the brief's `BD-01…BD-07`; the `MD-`
prefix avoids collision with the existing `BD-001…BD-010`).

- **MD-01:** a dealership is a **separate tenant** with **multiple sites**. Customers are shared across the
  sites of one dealership and **never** across dealerships. Cross-dealership visibility is an explicit,
  time-boxed, audited system-administrator grant — never a role default. **No `tenant_id` exists today**;
  the tenancy plan is `V20–V23` in the ERD.
- **MD-02:** `CONTROLLER` is a distinct role — all teams, customers outside its team, assign/reassign, team
  membership/profile only, no user creation, no role changes, no cash. Supersedes `Q-072`.
- **MD-03:** `RECEPTIONIST` — walk-in customers and viewing scheduling only; no leads. `Q-071` answered.
- **MD-04:** Sales Assistant Manager is not a role; `CONTROLLER` is canonical.
- **MD-05:** customers shared within a dealership; lead ownership stays separate; assignment records previous
  and new owner, actor and reason.
- **MD-06:** manual **and** automatic assignment; admin controls the mode. The algorithm is **open** (`Q-077`).
- **MD-07:** 48-hour review is **open** (`Q-079`); not built.

**Documentation added:** `MANAGEMENT_DECISIONS.md`, `issues/BACKLOG_2026-12-11.md`, `SECURITY_DESIGN` §14,
ERD §6.0, `FR-TEN-001/002`, `FR-UAM-001/002`, `FR-CRM-071…074`, stories `US-TEN-001/002`, `US-UAM-001/002`,
`US-CRM-047…050`, their tests and trace rows.

**Next action:** verify the baseline with Docker (`V1–V19` applied, `securityTest`/`integrationTest`), then start
the tenancy `V20` review. Do not seed roles or migrate tenancy until the `V20–V23` schedule is reviewed.

---

**The 2026-12-09 stakeholder meeting has been reconciled.** Read, in this order:

1. [PRODUCTION_READINESS_ASSESSMENT.md](./PRODUCTION_READINESS_ASSESSMENT.md) — the verdict is **not
   production-ready**; it names the seven blockers and what is genuinely built.
2. [CLARIFICATION_REGISTER.md](./CLARIFICATION_REGISTER.md) — `Q-001…Q-016`. Four gate the next modules:
   `Q-003` (invoicing), `Q-011` (reservation multiplicity), `Q-001` (`Report` status), `Q-002` (team).
3. [REQUIREMENTS_RECONCILIATION_2026-12-09.md](./REQUIREMENTS_RECONCILIATION_2026-12-09.md) — every
   stakeholder item classified 1–7 with evidence.
4. [DOCUMENTATION_DEFECTS.md](./DOCUMENTATION_DEFECTS.md) — 24 open defects; **DD-18 is money-producing**.

**Measured, not estimated:** 3 of 20 backend modules, 30 of 156 endpoints, 20 of ~66 tables, 8 of 32 routes,
21 of 316 documented tests automated, **no CI workflows**, and no OpenAPI client despite the API document
claiming one.

**Ten decisions now recorded** (four structural, six clarification answers): roles stay at 9 but
runtime-editable (`Q-006` outstanding); six vehicle status labels over the 17-value enum (`WORKFLOWS` §2.2);
six provisional CRM stages (`M-CRM-CONFIG` §3.0); **five CRM stages plus Lost as a terminal outcome**
(`ADR-082`); **four-year retention from the sale date** (`ADR-076`);
**`Report` is a reporting capability, not a status** (`ADR-080`); **sales team is a role, not an entity**
(`ADR-078`); **the platform issues the invoice and a gate-pass barcode** (`ADR-077`, supersedes `NG1`);
**quotation is a Deal Builder document** (`ADR-079`); the **hold is two-stage** (`ADR-081`); **a vehicle may
queue reservations** (`FR-LIFE-004`).

**Next work is blocked on:** the Sales Controller role and the `invoice.create` capability that `ADR-077`
needs, the **gate-pass design** (`Q-017`), and the accountant's batch (`Q-010`, `Q-013`, `Q-014`, `OD-VAT-1`,
`OD-PAY-1`, `BD-012`, `BD-019`).

Before anything else, read
[DEVELOPMENT_READINESS.md](./DEVELOPMENT_READINESS.md) — it states what is ready per area, the four questions
that would improve the build, and the recommended first milestone (`MS-R1` authorisation core).

Quick position: **427 requirements · 233 stories · 689 acceptance criteria · 324 tests · 156 endpoints ·
44 permissions · 89 ADRs · 206 parity rows.** `doc-lint` passes; `verify-vat-examples.mjs` passes.
*(Measured 2026-12-10. A historical baseline of 252 requirements / 136 stories / 60 ADRs predates nine module
walkthroughs; the difference is reported in `CRM_GAP_ANALYSIS_2026-12-10` §1 and no register was edited to
match it.)*

**Both identity blockers are now resolved in code.**

- **Username is the sign-in identity** (`ADR-073`, `V13`). `users.username` is `NOT NULL UNIQUE`, lowercase,
  and can never contain `@` — which keeps the username and email namespaces disjoint. `email` is **optional
  contact data**. Login takes `{identifier, password}`. The username is the principal name, so sessions,
  revocation and audit actor names all follow it.
- **All 44 permissions are seeded** (`ADR-074`, `V14`). `SYSTEM_ADMIN`=44, `SALES_MANAGER`=24,
  `SALES_EXECUTIVE`=11, `FINANCE_OFFICER`=13, `DIRECTOR`=29 (unchanged by design). The Java `Permissions`
  constants and `PermissionsCatalogTest` are at 44 too — a code that exists in the database but not in code
  would deny everyone silently.

Both were verified against a real PostgreSQL 16 — fresh install **and** the upgrade path with seeded users —
not merely reviewed.

**Read `DEFECT_REGISTER.md` before trusting the build.** It records what was broken and what is still open:
`D-001` (the backend did not compile at `HEAD`) and `D-002`/`D-004` (missing ESLint, nonexistent Checkstyle task)
are **fixed**; `D-005` (role create/delete refusals untested) is open.

**Authentication is now complete enough to build on.** `ADR-075` approved TOTP for all staff and
administrator-assisted recovery, superseding `ADR-027` and closing `OD-001`:

- **Username + password + TOTP**; an email address is never required at any point (`ADR-073`).
- **Recovery is administrator-assisted**: a temporary credential returned once (single-use, expiring, forcing a
  change) and a second-factor reset that requires re-enrolment. Audited, never logging the secret.
- **Restricted sessions** are a real mechanism, not a hint: `RestrictionPolicy` is an allow-list and
  `RestrictedSessionFilter` denies by default.
- **Read `docs/product/ACCOUNT_RECOVERY.md`** before touching any of it.

**Two gaps to know before starting UI work:**

1. **ROUTE-01a and ROUTE-01b are specified but not built.** The server enforces the restriction correctly, so a
   restricted user currently meets a 403 rather than the screen that fixes it.
2. **The TOTP secret is not encrypted at rest** (`AR-08`, `RISK-TOTP-1`). Required before production; needs the
   key-management decision `OD-009`.

### 0.2 Repository, stage and next session

**Repository:** `https://github.com/ashikur-rahman/cargem` · branch **`docs/rebaseline`** · remote in sync at the
commit named in `git log -1`. Working tree clean as at 2026-12-10. Do not switch branches or reset.

**Where the programme is:** requirements capture with the first CRM slice **implemented**. `MS-0` and `MS-1`
delivered; CRM core (`V16`/`V17` + `com.cargem.crm`) built at `MS-R4` scope. The authoritative build order is
`MS-R0 → MS-R1 → MS-R2 → MS-R4 (CRM) → MS-R3 (deal) → MS-R5 → MS-R6 → MS-R7` (`ADR-061`, `IMPLEMENTATION_ROADMAP`
§1a), **except that the client's 2026-12-10 decision moves CRM ahead of inventory for this slice** (`ADR-087`):
`MS-R1` → CRM (`MS-R4`) with admin, then inventory (`MS-R2`). Identifiers are unchanged; only the order moved.
`MS-R0` is the re-baseline/migration harness and precedes `MS-R1`.

**Next session, in order:**

1. Build the CRM UI against the existing API: `/crm/pipeline` board (five columns, days-in-stage chip, drag to
   move) and `/crm/leads/:publicId` (customer, vehicle, communication, timeline, Lost dialog). Specification:
   `M-CRM` §8.1, `CRM-R-101…116`.
2. Build the provider-independent engagement work: `customer_contacts`, lost-lead retention, follow-up nudges
   (`FR-CRM-054/055/057`). Migrations `V18`–`V20` as sequenced in the gap analysis §4.5.
3. Only then the automation dispatcher, behind logging adapters until `Q-019`/`Q-023` answered.
4. **Do not** build a provider adapter before its capability sheet is complete, and **do not** fill a provider
   field we have not confirmed.

**Must not change:** the five lead stages or `Lost`-as-outcome (`ADR-082`); the 44-code capability catalog;
`ADR-069` adapter boundary; the `V16`/`V17` migrations (applied — add new ones).

**Validation before any commit:** `node scripts/doc-lint.mjs`, `cd backend && ./gradlew test`, `./gradlew build`,
and `cd frontend && npm run lint && npm run build`.

**Session continuity:** the durable record of the 2026-12-10 work — what was read, what changed, which ids,
which validation ran — is [the journal entry](../journal/2026-12-10-crm-acquisition-and-engagement.md). The
journal is the history; this file is the operating position. When they disagree about status, the journal's
date wins for what happened, and this file is corrected.

---

## 1. Where the project actually stands

The programme is a **replatform** of a live **FileMaker Pro 12** dealership system (~286,000 vehicle
records, ~100 tables, 80 accounts), not a greenfield build. Requirements capture continues module by module, and
the **first CRM slice is now implemented** (`V16`/`V17` + `com.cargem.crm`): identity, RBAC, audit and settings
(`MS-0`, `MS-1`) plus the CRM lead board and lead API (`MS-R4` scope).

**Delivery order is now Admin + CRM.** The client fixed the next slice on 2026-12-10 as the admin panel
(user access, connectors) plus a fully functional CRM (`ADR-087`); full inventory is deferred behind it. CRM is
still **MS-R4**, not MS-R3 — identifiers are permanent and a priority change is a *build order*, not a relabel
(`ADR-061`). The deal module (`MS-R3`) follows CRM; inventory (`MS-R2`) keeps its identifier and is sequenced
after this slice.

## 2. What is specified

Rule counts are **measured** from each document, not estimated.

| Module | Document | Rules | State |
|---|---|---|---|
| Due-In — purchase intake | `M-DUE_IN` | 49 | Complete |
| New In — record, arrival, preparation | `M-NEW_IN` | 104 | Complete, awaiting Stock/Marketing depth |
| Logistics — movement, jobs | `M-LOGISTICS` | 73 | Complete, awaiting open-item answers |
| Booking, diary, part exchange | `M-BOOKING` | 64 | Complete |
| CRM — identity, leads, routing, lead screen | `M-CRM` | 106 | Complete |
| CRM — acquisition from Auto Trader / CarGurus | `M-LEAD-ACQUISITION` | 23 | Complete; **provider APIs unconfirmed** |
| CRM — identity, nudges, lost leads, contact | `M-CRM-ENGAGEMENT` | 57 | Complete |
| CRM — stage automations, templates, ageing | `M-CRM-AUTOMATION` | 10 (+`AGE-R-1…10`) | Complete |
| CRM — activities, reminders, pipeline | `M-CRM-ACTIVITIES` | 35 | Complete |
| CRM — configuration, stages, labels | `M-CRM-CONFIG` | 53 | Complete |
| CRM — lead lifecycle, conversion | `M-LEAD-LIFECYCLE` | 56 | Complete |
| Deal settlement and invoice | `M-PAYMENT` | 32 | Complete |
| Automatic jobs | `M-JOBS` | 33 | Complete |
| Mobile apps | `M-MOBILE` | 44 | Complete |
| Admin metrics | `M-METRICS` | 17 | Complete |
| Documents | `M-DOCUMENTS` | 27 | Complete |
| Global settings | `M-SETTINGS` | 10 | Complete |
| Integration connectors | `M-INTEGRATION` | 43 | Complete; live adapters blocked |

Plus the ten-document package in `docs/product/crm-reservation/` — BRD, FSD, TSD, database design,
workflows, UI, test plan, roadmap, business decisions and traceability, covering customer identity,
reservations, deposits and refunds.

**Not yet walked through:** workshop job cards in depth, finance and commissions, documents and AI search,
HR, the tablet MOT tab, and the Admin tab's action-bar semantics.

`docs/product/END_TO_END_FLOW.md` (currently v1.9) is the one-page picture and is **updated at the end of
every walkthrough** (`AGENTS.md` §8.1). Its §5 coverage table is the authoritative specified/not view.

## 3. The decisions that shape everything

`DECISIONS.md` §2 is the index (60 ADRs). These constrain new work most:

| Ref | Decision | Consequence |
|---|---|---|
| ADR-029 | Replatform, not greenfield | Parity matrix is the scoreboard |
| ADR-030 | VAT by stock scheme (Margin / Standard) | Never compute VAT inline; use the VAT model |
| ADR-040 | Field-level `change_log` | Every mutable entity gets change history — no exceptions |
| ADR-042 | Runtime-editable privilege sets | Capabilities in metadata, **grants in the database** |
| ADR-045 | Shared-schema tenancy with RLS | Every business table carries `tenant_id`; no query without tenant scope |
| ADR-046 | Platform → Tenant → Site → Location area | Sites are **data**; never hard-code Rainham, Beckton, Canning Town or Thames |
| ADR-047 | Module catalogue + tenant entitlement | Modules exist at **every site**; restriction is by role and permission |
| ADR-052 | Viewing takes no hold; reservation does | Many viewings per car, one primary reservation |
| ADR-055 | One PRIMARY reservation + many SECONDARY | Reverses the old one-active-row index; the double-selling guard survives |
| ADR-057 | Two mobile apps, one API | Driver and workshop apps; workshop tablet never requests location |
| ADR-058 | Deadlines create jobs automatically | One open job per vehicle per destination |
| ADR-059 | Metrics defined once, server-side, drillable | Gross profit from the VAT model, never `sale − cost` |
| ADR-060 | Invoice only at zero balance | Tax point moves to final payment (`OD-PAY-1` for the accountant) |
| ADR-061 | Milestone ids are permanent; priority is a build order | Never relabel `MS-R*`; build R2 → R4 (CRM) → R3 (deal) |

## 4. The eight answers the client has given

Recorded here because they override defaults elsewhere.

| Question | Answer |
|---|---|
| Viewing location | **Rainham only**, held as configuration; any viewing for a car elsewhere creates a job immediately |
| Parts purchase | Initiated by a **manager or supervisor**, recorded with initiator |
| Driver devices | **Company phones on a business line** |
| The £99 | A **deductible deposit**, not a fee |
| WhatsApp | Twilio or Meta Cloud API, behind one adapter |
| Conversation storage | **Only the actual conversation**; AI **reviews only** |
| Payment methods | **Cash and bank transfer**; PX, discount and the £99 all deducted as lines |
| Invoice timing | **Only when the balance is zero** |

## 5. Conventions a new session must not break

1. **Never edit an applied migration.** Add a new one.
2. **IDs are permanent.** One exception recorded: `STK-` → `NEWIN-`. Do not create another.
3. **The module document is the source of truth**; the flow document is a view. Where they disagree, the
   module wins and the flow is corrected.
4. **Every walkthrough ends with:** module spec → `FR-` → `US-`/`AC-` → `TST-` → `PAR-` → `OD-` → flow
   document → journal → CHANGELOG → commit → push.
5. **Run `node scripts/doc-lint.mjs`** before every commit. It enforces the whole chain and fails the build
   on a gap.
6. **Measure, never estimate.** Three count errors were made by estimating; `scripts/session-start.mjs`
   prints the real numbers.
7. **Never guess a business rule.** Ask, or record an `OD-` with a proposed default.

## 6. How a walkthrough is processed

1. Read the client's message and screenshots; note what they **emphasise**, not just what is visible.
2. Write the module spec with: position in the flow, the client's words **verbatim** where they set a rule,
   graded fields, `RULE-` ids, what to keep/simplify/drop with reasons, edge cases, permissions, open questions.
3. Wire it in: `FR-` in the PRD, `US-`/`AC-` in USER_STORIES, `TST-` in TESTING_STRATEGY, `PAR-` in
   PARITY_MATRIX, `OD-` in the module doc.
4. Update `END_TO_END_FLOW.md` (§1, §2, §5, §8) and bump its version.
5. Journal + CHANGELOG, then commit and push.

When the client supplies a **correction**, amend the existing document **in place with a dated note** rather
than silently rewriting it, and record the reversal in `DECISIONS.md`. The corrections are the valuable part.

## 7. Measuring the state (never estimate)

```bash
node scripts/session-start.mjs      # the whole briefing, all counts measured
node scripts/doc-lint.mjs           # the requirement chain must pass
```

## 8. What is blocking

| ID | Question | Blocks |
|---|---|---|
| `BD-004` | Which cancellations make a deposit refundable | The refund module's core rule |
| `BD-001` | Are multiple deposits on one vehicle unconditional or manager-approved | Secondary reservations |
| `BD-003` | Who owns the deposit when a different person buys | Refund recipient |
| `BD-008` | Approve refunds before submission, or auto-submit | Refund automation |
| `OD-PAY-1` | Is the tax point the date of final payment | **Needs the accountant** |
| `OD-MET-1` | Real cash balance, or movement record with manual opening | The cash tile |
| `OD-MET-2` | What counts as "a wash" | The client's own example metric |
| `OD-NEWIN-1` | The real vehicle status list and order | Lifecycle and every report |
| `OD-VAT-1` | Margin-scheme invoice presentation | Deal and invoice build |
| `OD-MIG-1` | FileMaker extraction method and cutover window | MS-R0 |
| `Q-026` | Is an Auto Trader "deal" the same object as a CARGEM lead | Provider adapter design |
| `Q-027` | Which fields each provider actually returns | Every provider adapter |
| `Q-028` | Can the message body be retrieved, and how | The enquiry screen's core value |
| `Q-029` | Do telephone leads expose customer details | Telephone-lead handling |
| `Q-030` | Which endpoints expose buying signals | Customer intelligence |
| `Q-031` | Advert metrics endpoint and period | Advert performance |
| `Q-032` | How much history is available | Initial sync design |
| `Q-033` | Webhooks and signature scheme | Inbound ingestion (`ACQ-R-22`) |
| `Q-034` | Duplicate-customer review and merge authority | Multi-contact identity |
| `Q-035` | Which telephony system and integration path | Caller identification |
| `Q-036` | Recording retrieval by API | Recording references |
| `Q-037` | Lawful basis and retention for recordings | Recording links at all |
| `Q-038` | Follow-up interval and escalation | Nudges |
| `Q-039` | Stock-matching weights and threshold | Lost-lead matching |
| `Q-040` | Reactivation versus a new lead | Lost-lead lifecycle |
| `Q-041` | Who may override a suppressed match | Matching controls |
| `Q-042` | Leaver's open leads | Ownership continuity |
| `Q-043` | Escalation recipient for nudges | Nudge escalation |

The 64 `OD-` rows in `DECISIONS` §5 remain the standing register; the `Q-` ids are the clarification questions
raised since 2026-12-09 and are categorised in [CLARIFICATION_REGISTER](./CLARIFICATION_REGISTER.md) §3. Most
`OD-` rows carry a workable interim default; the eight **BLOCKED** `Q-` rows cannot progress without provider
documentation or the client's telephony details, and that is the client's action.

## 9. Known traps — learned painfully

| Trap | Why it bites |
|---|---|
| Folding logistics status into the vehicle lifecycle | Adds meaningless states; every report must filter them |
| Modelling one assignment per vehicle instead of a job | A six-car load becomes six assignments and a fan-out |
| Treating a colour as a stored value | Brake pads are millimetres; three items are free text |
| Writing "VAT as metadata" | Two stock schemes need real arithmetic; fee VAT is not reclaimed |
| Trusting a naive geo-fence | A car driving past a site is "arrived", all day |
| Computing gross profit as `sale − cost` | Margin-scheme cars are VAT-inclusive; it overstates every sale |
| Showing a queued mobile event as sent | The driver stops chasing it and the car is in the wrong place |
| Dropping the reservation unique index | Two customers both told they have the car |
| Reporting "cash" as a bank balance | The platform only knows movements |
| Estimating a count in a summary | It has been wrong three times; measure it |
| Assuming chat history persists | It does not. The repository is the only memory |

## 10. Resuming on a different machine

This is the process for moving between computers. **The repository carries the context; this chat does not.**

```bash
git clone https://github.com/ashikur-rahman/cargem.git     # first time only
cd cargem
git checkout docs/rebaseline
git pull origin docs/rebaseline

node scripts/session-start.mjs     # prints exactly where work stopped
```

Then open a new session and say:

> *"Read `docs/engineering/HANDOFF.md`, run `node scripts/session-start.mjs`, and continue from the recorded
> next step."*

That is sufficient. Everything needed — position, decisions, answers, blockers, traps, the exact next step —
lives in committed files. Nothing of value exists only in a chat window, and that is deliberate.

**At the end of every session**, before closing the laptop:

```bash
node scripts/doc-lint.mjs
git add -A
git commit -F <message-file>
git push origin docs/rebaseline
```

If `git push` asks for credentials and the terminal cannot prompt, push from a normal terminal window once
— the credential manager caches it, and later pushes work from anywhere.
