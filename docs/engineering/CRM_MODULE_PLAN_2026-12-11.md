# CRM Module Plan — existing coverage, gaps and proposed extension

> **Status: PROPOSAL for the business rules; the requirements and stories are now allocated.** No application
> code was written. `FR-CRM-061…070` and `US-CRM-037…046` are in the canonical registers; the **business rules**
> they depend on (`Q-071…Q-077`) are not approved, and nothing may be built against an unapproved rule.
>
> **Baseline:** `docs/rebaseline` at `0b6c8c1` · **Session:** 2026-12-11
> **Method:** read the CRM modules, requirement and story registers, ADRs, migrations, backend packages and
> permissions before proposing anything. Where a feature already exists, it is referenced and left unchanged.

---

## D1 — Existing CRM functionality audit

Status vocabulary is `AGENTS.md` §9.1. "Implemented" means code exists and was inspected, not that a UI exists.

| # | Feature | Owner requirement / story | Documentation | Status | Current behaviour | Action |
|---|---|---|---|---|---|---|
| 1 | Customer profile created from a lead | `FR-CRM-008/009`, `US-CRM-005` | `M-CRM` §3 | **Implemented — partial** | `customers` table; create endpoint inserts a customer. `V18` adds match by email then phone for intake. No merge, no contact list | Extend (see #2) |
| 2 | Multiple phones/emails per customer | `FR-CRM-057`, `US-CRM-033`, `ENG-R-9…12` | `M-CRM-ENGAGEMENT` §2.3 | **Documentation only** | No contact tables | Build |
| 3 | Duplicate review and controlled merge | `FR-CRM-057`, `ENG-R-4…6`, `Q-034` answered | `M-CRM-ENGAGEMENT` §2.2 | **Documentation only** | No matcher, no queue, no merge | Build |
| 4 | Lead board, detail, create, stage, lost, assign | `FR-CRM-001…007`, `US-CRM-001…004` | `M-CRM`, `M-LEAD-LIFECYCLE` | **Implemented — backend** | Six endpoints; `crm.view_lead`, `crm.move_lead`, `crm.assign_lead` | UI (WP-1) |
| 5 | Five seeded stages; Lost as an outcome | `ADR-082`, `ADR-084` | `M-CRM` §5 | **Implemented** | `pipeline_stages` seed; `lost_at` + reason; ageing derived | — |
| 6 | Source and channel attribution | `FR-INT-018/026/030` | `M-INTEGRATION` §5 | **Implemented — partial** | `lead_sources` seed; intake records source ≠ channel | Attribution reports |
| 7 | Weighted round-robin routing | `FR-CRM-005`, `US-CRM-003`, `ADR-053` | `M-CRM` §4 | **Documentation only** | `assign` is manual; no cursor, eligibility or weights | Build |
| 8 | Activities (calls, tasks, meetings) | `ACT-R-*`, `M-CRM-ACTIVITIES` | schema `V17` | **Schema only** | Tables exist; no entity, repository, service or endpoint | Build |
| 9 | Conversation store / timeline | `CRM-R-112/113`, `FR-CRM-011`, `US-CRM-007` | `M-CRM-ENGAGEMENT` | **Schema only + one writer** | `lead_messages` exists; intake writes the initial message. No read API, no send | Build |
| 10 | Email send from the lead | `ADR-085`, `CRM-R-114…116` | `M-CRM` §8.1 | **Documentation only** | No `EmailPort` implementation | Build |
| 11 | SMS / WhatsApp | `Q-019`, `Q-050` open | `M-CRM-AUTOMATION` | **Documentation only** | Templates seeded; no provider | Blocked |
| 12 | AI summary and conversion likelihood | `FR-CRM-012`, `ADR-054` | `M-CRM` | **Documentation only** | Advisory only; no provider | Later |
| 13 | Calendar, viewings, bookings | `ADR-052`, `M-BOOKING` | `M-BOOKING` | **Documentation only** | No tables or endpoints in `main` | Build |
| 14 | Reservations, deposits and queue | `FR-CRM-025…051`, `ADR-081` | `M-BOOKING`, `crm-reservation/` | **Documentation only** | No tables or endpoints | Build (MS-R3) |
| 15 | Deal and part-exchange | `FR-DEAL-*` | `M-DEAL` | **Documentation only** | No `sales` package | Build (MS-R3) |
| 16 | Invoice from a deal | `ADR-060`, `ADR-077`, `ADR-090` | `M-PAYMENT` | **Documentation only** | Payment module absent; `invoice.create` capability absent from the catalogue | Build (MS-R3) |
| 17 | Reports and dashboards | `FR-RPT-*`, `ADR-080` | `M-METRICS` | **Documentation only** | No report endpoints or views wired | Build |
| 18 | Follow-up nudges and escalation | `FR-CRM-054`, `ENG-R-20…24` | `M-CRM-ENGAGEMENT` | **Documentation only** | No scheduler; `@EnableScheduling` present and unused | Build |
| 19 | Lost-lead retention and stock matching | `FR-CRM-055/056`, `ADR-089` | `M-CRM-ENGAGEMENT` §5 | **Documentation only** | No matcher | Build |
| 20 | Email acquisition (Graph) | `INT-R-19…42`, `ADR-091` | `M-INTEGRATION` §4 | **Documentation only** | No mailbox connector; parser formats deferred (`Q-065`) | Build connector |
| 21 | Third-party push API | `FR-INT-029…033`, `ADR-092` | `M-LEAD-INTAKE-API` | **Implemented — backend** | `V18`, key filter, intake service, three endpoints; unit tests pass | Issuance + integration tests |
| 22 | Roles and permissions | `ADR-042`, `ADR-078` | `SECURITY_DESIGN` | **Implemented** | 9 roles, 44 codes, runtime grants | Add Receptionist (proposal) |
| 23 | Audit of lead actions | `ADR-040`, `AuditPort` | `SECURITY_DESIGN` §7 | **Implemented** | Append-only `audit_logs`; intake records `LEAD_CREATED` | — |

**Defect found during the audit.** `FR-CRM-056` cites `crm.view_lead_all` and `FR-CRM-057` cites
`crm.customer.manage`, but the catalogue contains only **five** CRM codes: `crm.view_lead`, `crm.move_lead`,
`crm.assign_lead`, `crm.manage_activity`, `crm.configure`. Those two requirements name permissions that do not
exist. Recorded as a defect; do not seed a code until the owning requirement is corrected and approved.

---

## D2 — Gap analysis

Classification uses the brief's vocabulary. "Existing" means the behaviour is documented and referenced, even
when not built; the build status is in D1.

| Client requirement | Classification | Existing reference | Missing behaviour | Proposed change | Module | Priority |
|---|---|---|---|---|---|---|
| Administrator full access | Existing – Complete | `SYSTEM_ADMIN` 44 codes | — | None | Identity | — |
| Sales Manager view/assign/reassign all team leads | Existing – Partial | `FR-CRM-006/007`, `US-CRM-004` | No team-scoped visibility beyond `crm.assign_lead` | Keep; add report scopes | CRM | High |
| Sales Manager create teams, assign controllers | Existing – Partial | `ADR-078`, `ADR-086`, `teams` schema | Teams are schema-only; routing is role-derived | Build team management when approved | CRM | Medium |
| Controller supervises a team | Existing – Documentation only | `US-CRM-004`, `Q-006` answered | No Controller role; no team scope | **New role + scope** (`Q-071`) | Identity/CRM | High |
| Controller views **other teams' performance** | **New** | — | No capability separates performance from data | Add `report.performance.view_all` (proposal) | Reporting | High |
| Receptionist calendar + customer + walk-in | **New** | — | No role, no walk-in surface | **New role and surface** (`Q-071`) | Identity/CRM | High |
| Walk-in source set automatically; existing source preserved | Existing – Partial | `FR-INT-018`, `ENG-R-*` | No reception flow | Set `source=WALK_IN` only on create | CRM | High |
| API lead acquisition | Existing – Documentation only | `FR-INT-001…028` | No provider adapters | Build per capability sheet | Integration | High |
| Email scraping with provider-specific parsers | Existing – Documentation only | `INT-R-19…42`, `ACQ-R-24…26` | No connector or parsers | Build connector; formats `Q-065` | Integration | High |
| Name parsing incl. `full_name` fallback | **New** | `customers.first_name/last_name` | No full-name field, no parser rule | Add `full_name` fallback (`Q-076`) | CRM/ERD | Medium |
| Duplicate email/lead prevention | Existing – Documentation only | `INT-R-39`, `LI-R-10…15` | Built for API, not email | Reuse intake service | Integration | High |
| Failed extraction review queue | Existing – Documentation only | `INT-R-20…23` | No queue | Build `NEEDS_REVIEW` | Integration | High |
| One central customer identity | Existing – Partial | `ENG-R-1…12` | No contacts, no merge; intake matches | Build contacts + merge | CRM | High |
| Conversation preservation + summary | Existing – Documentation only | `CRM-R-112/113`, `FR-CRM-011` | No read API or summary | Build; summary never replaces history | CRM | High |
| Unified activity timeline (all channels) | Existing – Documentation only | `ENG-R-33`, `CRM-R-112` | Schema only | Build read model | CRM | High |
| WhatsApp / Outlook / SMS / calls | Existing – Documentation only | `FR-CRM-058/059`, `ADR-085` | No providers | Build behind ports; provider decisions open | Integration | Medium |
| Manual distribution | Existing – Partial | `US-CRM-004` | Assign endpoint exists; no queue view | Build assignment queue UI | CRM | High |
| Weighted round-robin | Existing – Documentation only | `ADR-053`, `FR-CRM-005` | No algorithm | Formalise weights + cursor (`Q-077`) | CRM | High |
| Salesperson dashboard | **New** | `M-METRICS` partial | No defined cards/filters | Add report spec (D9) | Reporting | Medium |
| Lead stage management | Existing – Complete | `FR-CRM-*, ADR-082/084` | — | None | CRM | — |
| Mandatory lost reason | Existing – Complete | `CRM-R-111`, `FR-CRM-055` | Backend enforced | — | CRM | — |
| Manager performance matrix | **New** | `FR-CRM-050`, `M-METRICS` | No matrix or counting definition | Add report + `Q-075` | Reporting | High |
| Delayed-lead notifications | Existing – Documentation only | `FR-CRM-054`, `ADR-084` | No scheduler | Build | CRM | High |
| Controller dashboard | **New** | — | No team dashboard | Build from manager components, scoped | Reporting | High |
| Lead → Deal conversion | Existing – Partial | `ADR-071`, `M-DEAL` | No conversion rule | Add explicit trigger (`Q-073`) | Sales | High |
| Multiple leads per vehicle | Existing – Complete | `lead_vehicles` PK `(lead_id, vehicle_id)` | Already allowed; no UI | Keep; build UI | CRM/Inventory | — |
| Reservation marker on vehicle | Existing – Partial | `ADR-055/062`, `M-BOOKING` | No marker | Add badge + hover | CRM/Inventory | Medium |
| Multiple viewings, 2-day gap | **New / Clarification** | `ADR-052` allows many viewings | No interval rule | Configurable rule (`Q-074`) | Booking | High |
| Vehicle-level lead/deal reporting | Existing – Partial | `FR-RPT-*`, `M-METRICS` | No vehicle-level definition | Add report (D9) | Reporting | Medium |
| Invoice generation | Existing – Documentation only | `ADR-060/077/090` | Payment module absent | Build with payment; do not duplicate | Finance | High |
| Configurable rules | Existing – Partial | `system_settings`, ADR-003/004/005 | Many rules hard-coded or unseeded | Add keys as each feature lands | Platform | Medium |

---

## D3 — Proposed requirement changes

Only genuine gaps are proposed. Existing IDs are untouched; the new IDs are **allocated** as of 2026-12-11.

| Allocated ID | Requirement | Why new | Depends on |
|---|---|---|---|
| `FR-CRM-061` | A Receptionist may search customers, register a walk-in, view the viewing calendar and the assigned salesperson, without accessing financial or unrestricted lead data. | No role or surface exists | `Q-071` |
| `FR-CRM-062` | A walk-in customer is created with `source=WALK_IN`; an existing customer keeps their original source and receives a visit activity. | Source must not be overwritten | `FR-INT-018` |
| `FR-CRM-063` | A `full_name` is preserved verbatim when a name cannot be split; structured components are stored only when reliable. | No fallback field | `Q-076` |
| `FR-CRM-064` | A Controller may view performance for another team, but that grant never widens customer or lead data access. | Distinct permission required | `Q-071/Q-072` |
| `FR-CRM-065` | A vehicle may carry any number of leads and viewings; a second viewing must respect a configurable minimum interval. | Rule is new and unconfirmed | `Q-074` |
| `FR-CRM-066` | A lead converts to a deal at exactly one commercial trigger, and conversion never deletes or replaces the lead. | Conversion is undefined | `Q-073` |
| `FR-CRM-067` | Vehicle-level reporting shows leads, unique customers, viewings, reservations, deposits, won and lost per vehicle. | Not defined today | D9 |
| `FR-CRM-068` | The salesperson dashboard and manager matrix use one documented counting definition per metric. | Counting ambiguity | `Q-075` |

**Adjustment proposed to an existing rule:** `FR-CRM-005` / `ADR-053` describe weighted routing but do not
define the algorithm. The adjustment adds the formula and cursor semantics; the decision itself is unchanged.

---

## D4 — Stories and acceptance criteria

Allocated as `US-CRM-037…046`; the canonical criteria are in `USER_STORIES.md` and the tests in
`TESTING_STRATEGY.md`. The text below mirrors them for review convenience — **the canonical copy wins** if they
ever differ.

### US-CRM-037 — Register a walk-in customer *(Receptionist)*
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

### US-CRM-038 — See another team's performance without seeing their customers *(Controller)*
```gherkin
AC-US-CRM-038-01
Given a controller holds the performance-report grant
Then team and individual counts are visible for the permitted scope
And no customer name, contact detail or lead record is returned

AC-US-CRM-038-02
Given the grant is absent
Then the same report returns 403
```

### US-CRM-039 — Never miss that a vehicle is reserved *(Salesperson)*
```gherkin
AC-US-CRM-039-01
Given a vehicle has an active reservation or deposit
Then every lead for that vehicle shows a status marker

AC-US-CRM-039-02
Given a viewing is booked but no deposit is taken
Then the marker states Viewing, not Reserved
```

### US-CRM-040 — Book a second viewing without a clash *(Salesperson)*
```gherkin
AC-US-CRM-040-01
Given a vehicle has a viewing on date D
When another viewing is proposed earlier than the configured interval
Then it is refused with the conflicting date
And the existing appointment is unchanged
```

### US-CRM-041 — Understand a customer in one screen *(Salesperson)*
```gherkin
AC-US-CRM-041-01
Given a lead with history
Then a summary shows request, vehicle, interactions, outstanding actions and next action
And every underlying message remains available
```

### US-CRM-042 — Convert a lead into a deal once *(Sales)*
```gherkin
AC-US-CRM-042-01
Given a lead reaches the approved conversion trigger
Then exactly one deal is created and linked
And the lead remains readable with its full history

AC-US-CRM-042-02
Given the trigger is reached twice
Then no second deal is created
```

### US-CRM-043 — Report per vehicle *(Manager)*
```gherkin
AC-US-CRM-043-01
Given a date range
Then each vehicle shows leads, unique customers, viewings, reservations, deposits, won and lost
And vehicles with more than one lead are identifiable
```

### US-CRM-044 — See my day *(Salesperson)*
```gherkin
AC-US-CRM-044-01
Given an assigned lead set
Then cards, today's tasks, upcoming appointments and the pipeline use the same counts as the manager report
```

### US-CRM-045 — Assign by weighted round-robin *(Manager)*
```gherkin
AC-US-CRM-045-01
Given eligible salespeople and a source weight
Then the next lead is assigned by the documented cursor rule
And an unavailable salesperson is skipped without losing their turn

AC-US-CRM-045-02
Given no eligible salesperson
Then the lead stays unassigned and the manager is notified
```

### US-CRM-046 — See an advert that stops producing *(Manager)*
```gherkin
AC-US-CRM-046-01
Given a source produces no leads for the configured window
Then its connector shows a warning derived from last success, not a manual flag
```

Every story inherits the platform gates: permission check, audit event, loading/empty/error/403 states, and a
permission-matrix row.

---

## D5 — RBAC and permission matrix

Existing capabilities relevant here: `crm.view_lead`, `crm.move_lead`, `crm.assign_lead`,
`crm.manage_activity`, `crm.configure`, `reports.view`, `reports.export`, `integrations.manage`.

| Action | Administrator | Sales Manager | Controller *(proposed)* | Salesperson | Receptionist *(proposed)* |
|---|---|---|---|---|---|
| View own leads | ✔ | ✔ | ✔ | ✔ | — |
| View all team leads | ✔ | ✔ | ✔ own team | — | — |
| View any lead in the dealership | ✔ | ✔ | — | — | — |
| Assign within own team | ✔ | ✔ | ✔ | — | — |
| Reassign across teams | ✔ | ✔ | — | — | — |
| Move a lead's stage | ✔ | ✔ | ✔ team | ✔ own | — |
| Mark lost | ✔ | ✔ | ✔ team | ✔ own | — |
| Read conversation history | ✔ | ✔ | ✔ team | ✔ own | — |
| Send email/SMS/WhatsApp | ✔ | ✔ | ✔ team | ✔ own | — |
| Manage activities | ✔ | ✔ | ✔ team | ✔ own | — |
| Configure stages/templates | ✔ | ✔ | — | — | — |
| View own performance | ✔ | ✔ | ✔ | ✔ | — |
| View team performance | ✔ | ✔ | ✔ own team | — | — |
| View **other teams' performance** | ✔ | ✔ | **✔ (new, read-only)** | — | — |
| View financial/cost/commission | ✔ | per grant | — | — | — |
| Search any customer | ✔ | ✔ | ✔ team | ✔ assigned | ✔ |
| Create a customer | ✔ | ✔ | ✔ | ✔ | ✔ |
| Register a walk-in | ✔ | ✔ | ✔ | ✔ | ✔ |
| View the viewing calendar | ✔ | ✔ | ✔ team | ✔ own | ✔ |
| View vehicle/reservation status | ✔ | ✔ | ✔ team | ✔ | ✔ (read) |
| Issue/amend an invoice | ✔ | per finance grant | — | — | — |

**Boundaries, stated explicitly.** Cross-team performance is **aggregate and identity-level for staff**, never
customer-level. A Controller's report must not expose another team's customer names, contacts or lead rows.
A Receptionist may create a customer and see what is needed to receive a visitor; they get no cost, margin,
commission, invoice or unrestricted lead-modification permission.

**Capability gaps found (do not seed silently):** `crm.customer.manage` and `crm.view_lead_all` are referenced
by requirements but absent from the catalogue; `report.performance.view_all` is proposed, not existing. Any new
code is a security change requiring approval (`AGENTS.md` §11.2).

---

## D6 — Process diagrams

Existing diagrams are reused where they already say this; these are the gaps.

### Flow 1 — Lead acquisition (API and email)
```mermaid
flowchart LR
  A[API push or sales mailbox] --> B[Intake record + raw payload]
  B --> C{Source resolved?}
  C -- no --> R[NEEDS_REVIEW]
  C -- yes --> P[Per-source parser]
  P --> V{Validated?}
  V -- no --> R
  V -- yes --> M[Customer match]
  M --> D{Duplicate lead?}
  D -- yes --> X[Do nothing]
  D -- no --> L[Create lead + initial message]
  L --> S[Assignment]
  S --> N[Notify owner]
```

### Flow 2 — Customer identity
```mermaid
flowchart TD
  I[Incoming enquiry] --> E{Phone or email match?}
  E -- yes --> U[Reuse profile]
  E -- no --> A{Ambiguous?}
  A -- yes --> Q[Review queue]
  A -- no --> C[Create profile]
  U --> H[Preserve history]
  C --> H
  Q --> H
```

### Flow 3 — Distribution
```mermaid
flowchart LR
  N[New lead] --> W{Manual or auto?}
  W -- manual --> M[Manager/controller assigns]
  W -- auto --> E{Eligible salesperson}
  E --> C[Weighted cursor]
  C --> A[Assign + audit]
  E -- none --> U[Unassigned + alert]
```

### Flow 4 — Salesperson activity
```mermaid
flowchart LR
  L[Assigned lead] --> H[Review history + summary]
  H --> C[Contact customer]
  C --> F[Follow-up task]
  F --> S[Stage update]
  S --> V[Viewing / reservation / won / lost]
```

### Flow 5 — Appointment
```mermaid
flowchart LR
  C[Customer] --> B[Booking]
  B --> G{Interval rule}
  G -- conflict --> X[Refuse + show dates]
  G -- ok --> A[Appointment saved]
  A --> N[Confirmation queued]
  N --> D[Delivery status recorded]
```

### Flow 6 — Reception walk-in
```mermaid
flowchart LR
  W[Walk-in] --> S[Search customer]
  S --> E{Exists?}
  E -- yes --> P[Reuse + keep source]
  E -- no --> N[Create + source WALK_IN]
  P --> V[Visit activity]
  N --> V
  V --> A[Assign salesperson]
```

### Flow 7 — Multiple leads per vehicle
```mermaid
flowchart LR
  V[Vehicle] --> L1[Lead A]
  V --> L2[Lead B]
  V --> L3[Lead C]
  L1 --> R{Reservation?}
  R -- yes --> M[Marker on vehicle]
  R -- no --> G[Viewing checks]
  M --> G
```

### Flow 8 — Lead to deal
```mermaid
flowchart LR
  L[Lead] --> T{Approved trigger}
  T -- no --> L
  T -- yes --> D{Deal exists?}
  D -- yes --> K[Keep existing]
  D -- no --> C[Create deal + link]
  C --> I[Reservation / invoice]
```

### Flow 9 — Lost and stock matching
```mermaid
flowchart LR
  L[Lead lost + reason] --> P[Retain preferences]
  P --> W{Matching window}
  W -- open --> S[New stock matched]
  S --> N[Notify owner]
  W -- closed --> H[History only]
```

### Flow 10 — Reporting
```mermaid
flowchart LR
  A[Activities, leads, deals] --> V[Defined metrics]
  V --> S[Role scope]
  S --> D[Dashboard]
  D --> R[Report / export]
```

---

## D7 — Data-model impact

No duplicate entities. Each proposed change maps to an existing specification.

| Need | Existing owner | Change |
|---|---|---|
| Multiple contacts | `M-CRM-ENGAGEMENT` §2.3 | New `customer_contacts` table; **already specified**, not built |
| `full_name` fallback | `ERD` `customers` | Additive column `full_name`; name components remain nullable |
| Walk-in visit | `M-CRM-ACTIVITIES` | Activity type `VISIT` (configuration, not a new table) |
| Viewings | `M-BOOKING` | Existing appointment model; add a uniqueness/interval check, not a new table |
| Reservation marker | `M-BOOKING` | Read-only projection over `vehicle_reservations`; no new column |
| Deal conversion | `M-DEAL` / `ADR-071` | Existing deal tables; add `lead_id` link if not already present |
| Vehicle reports | `reporting` | Read-only views `v_vehicle_leads`, `v_sales_performance` |
| Receptionist | Identity | Role row + grants; no schema change |
| Performance grant | Identity | New permission code (approval required) |

**Do not** add a second customer table, a second lead table, a second deal table or a second invoice model.

---

## D8 — Integration assessment

| Channel | Confirmed | Dependency | Status |
|---|---|---|---|
| Provider lead API | Only Auto Trader exposes one | API documentation (`Q-027…033`) | Blocked |
| Email intake | Microsoft 365 Graph, fetch-only (`Q-063/064`) | App registration + `Mail.Read` restricted to one mailbox | Connector buildable |
| Email parsers | Formats deferred (`Q-065`) | One real message per source | Blocked |
| Third-party push API | Built (`ADR-092`) | Key issuance UI | Partial |
| WhatsApp | Wanted | Provider choice (`Q-050`) | Blocked |
| Outlook/email send | `ADR-085`: from salesperson address | Graph send permission | Blocked |
| SMS | Wanted, disabled at launch (`Q-049`) | Provider (`Q-019`) | Deferred |
| Telephone/recordings | Wanted | PBX/CTI and lawful basis (`Q-035…037`) | Blocked |
| Calendar | Internal appointments | None | Buildable |
| Payments/deposits | `ADR-081` defines the business rule | Provider decision | Blocked |
| Invoicing | `ADR-077` defines the gate | Payment module, `invoice.create` | Blocked |

---

## D9 — Reporting specification

**Draft metric definitions** — one definition per metric, used by every dashboard.

| Metric | Definition | Filter |
|---|---|---|
| New leads | Leads created in the period | Date, source, owner, team |
| Contacted | Leads with at least one outbound interaction after creation | Period of interaction |
| Qualified | Leads that **ever reached** `QUALIFIED` in the period | Stage-history based |
| Viewings | Appointments of kind `VIEWING` completed in the period | Date, vehicle, owner |
| Reservations | Reservations created in the period | Date, vehicle, owner |
| Deposits | Leads reaching `DEPOSIT` in the period | Date |
| Won | Leads with `won_at` in the period | Date, owner, team |
| Lost | Leads with `lost_at` in the period | Date, reason |
| Conversion | Won ÷ new leads for the same cohort | Cohort definition required |
| Days in stage | Derived from `entered_stage_at` | Current stage |

**The counting question is unresolved (`Q-075`).** "Leads that reached a stage" and "leads currently in a
stage" produce different numbers; a matrix that mixes them is wrong even when every row is individually
correct. Until answered, dashboards must label the definition on screen.

**Scopes:** salesperson (own), controller (own team + permitted performance-only cross-team), manager
(authorised dealership scope), administrator (all). Export is a separate capability (`reports.export`).

---

## D10 — Outstanding business decisions

New questions only; `Q-037`, `Q-038` and `Q-039` keep their IDs, owners and status.

| ID | Question | Blocks |
|---|---|---|
| `Q-071` | What is the Receptionist's exact grant set, and does the role exist per site? | `FR-CRM-061`, role seed |
| `Q-072` | May a Controller see another team's **aggregate performance only**, or also staff-level rows? Customer data excluded either way. | `FR-CRM-064` |
| `Q-073` | Which single event converts a lead to a deal — deposit, zero balance, handover, or Won — and can a lead have more than one deal? | `FR-CRM-066`, `M-DEAL` |
| `Q-074` | Is the two-day viewing gap calendar days, business days, 48 hours, and measured from the viewing date or the booking date? | `FR-CRM-065` |
| `Q-075` | Does the performance matrix count leads **currently** in a stage or leads that **ever reached** it? | D9, `FR-CRM-068` |
| `Q-076` | Is a single `full_name` fallback acceptable, or must a title/middle name always be captured? | `FR-CRM-063` |
| `Q-077` | In weighted round-robin, does source weight change **eligibility order** or only **frequency**; what happens when eligible staff run out? | `ADR-053`, `US-CRM-045` |

Not re-asked because an `ADR` answers them: invoice gate (`ADR-077`), hold amounts (`ADR-081`), lost
terminal (`ADR-082`), templates (`ADR-083`), SLA (`ADR-084`), email sender (`ADR-085`), retained lost leads
(`ADR-089`), provisional invoice tab (`ADR-090`), email-first (`ADR-091`), intake API (`ADR-092`).

---

## D11 — Implementation dependencies

```mermaid
flowchart LR
  CRM[CRM core] --> ID[Customer identity + contacts]
  CRM --> UI[CRM UI]
  ID --> INT[Email/API intake]
  INT --> ROUTE[Routing + assignment]
  ROUTE --> ACT[Activities + communications]
  ACT --> CAL[Calendar + viewings]
  CAL --> RES[Reservations + deposits]
  RES --> DEAL[Deal conversion]
  DEAL --> FIN[Payment + invoice]
  CRM --> REP[Reporting]
  REP --> PERF[Performance dashboards]
```

| Dependency | Needed by | Note |
|---|---|---|
| Inventory Java model | vehicle links, marker, reports | **No `inventory` package exists**; `lead_vehicles` is unused |
| `invoice.create` capability | invoice generation | Missing from the catalogue |
| Payment module | deal/invoice | Absent |
| Notification module | nudges, escalations, confirmations | Specified, not built |
| Graph permissions | email send and intake | Blocked on IT |
| Docker for Testcontainers | migration verification | Unavailable in this environment |

---

## D12 — Readiness classification

| Story / work package | Readiness |
|---|---|
| CRM board + lead screen (`WP-1`) | **Ready** — endpoints built |
| Contacts + timeline (`WP-2`) | Ready with dependencies — `V18` pattern, no blockers |
| Receptionist walk-in (`US-CRM-037`) | **Awaiting approval** (`Q-071`) |
| Controller performance (`US-CRM-038`) | **Awaiting approval** (`Q-071/Q-072`) |
| Multi-lead marker (`US-CRM-039`) | Ready with dependencies — inventory model |
| Viewing interval (`US-CRM-040`) | **Awaiting approval** (`Q-074`) |
| Conversation summary (`US-CRM-041`) | Ready with dependencies — message read API |
| Lead-to-deal (`US-CRM-042`) | **Rule answered 2026-12-14** (`Q-073`: zero balance); multiple deals per lead open (`Q-080`) |
| Vehicle reports (`US-CRM-043`) | Ready with dependencies — inventory model |
| Salesperson dashboard (`US-CRM-044`) | Ready with dependencies — report views |
| Weighted routing (`US-CRM-045`) | **Rule answered 2026-12-14** (`Q-077`); details open (`Q-081`) |
| Email connector | **Blocked** (`Q-065` formats; Graph permission) |
| Third-party API | **Partial** — built; issuance + integration tests missing |
| Invoice | **Blocked** (`OD-002`, payment module, capability) |

---

## Validation performed

| Check | Result |
|---|---|
| Repository inspected before proposing | Yes — modules, requirements, stories, ADRs, migrations, permissions, packages |
| Baseline | `0b6c8c1`, clean at the time of writing |
| Existing IDs renumbered | No |
| Duplicate entities proposed | No |
| Approved decisions changed | No |
| Story ID consistency | `US-CRM-037…046` allocated; `FR-CRM-061…070` allocated; traceability rows added |
| Permission consistency | **Two referenced CRM codes are absent from the catalogue — recorded as a defect** |
| `doc-lint` | Run after the change; result recorded in the changelog |
| Implementation status claims | Each is tied to a file or an absence stated explicitly |
