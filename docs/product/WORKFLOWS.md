# Cargem Inventory — Workflows and Vehicle Lifecycle

> **Owner:** Product & Engineering
> **Canonical artefacts:** vehicle status enum, `TR-*` transition matrix, workflow definitions
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [PRODUCT_REQUIREMENTS.md](./PRODUCT_REQUIREMENTS.md) · [USER_STORIES.md](./USER_STORIES.md) · [../architecture/ERD.md](../architecture/ERD.md) · [../architecture/API_SPECIFICATION.md](../architecture/API_SPECIFICATION.md) · [../architecture/SECURITY_DESIGN.md](../architecture/SECURITY_DESIGN.md)

---

## 1. Principles

1. A vehicle's status changes **only** through a named command (`POST /vehicles/{id}/transitions` or the owning commercial command). There is no generic "set status" update.
2. Every transition declares exactly one required permission and an ordered list of guards. Guards are evaluated **after** the vehicle row is locked, inside the same transaction as the write.
3. Every transition appends a `vehicle_status_history` row and emits one audit event. Neither is optional.
4. Commercial commands (reserve, sell) change status as a side effect of the business operation, never as a separate client call. This is what makes double sale impossible.
5. Forbidden by construction means: if an edge is not a row in §4, it does not exist in code. There is no "admin override" transition.

## 2. Status enum (17 values)

Stored in `vehicles.status`. This list is identical in [ERD.md §4.4](../architecture/ERD.md), [API_SPECIFICATION.md](../architecture/API_SPECIFICATION.md) (filter enum) and [UI_UX_SPECIFICATION.md](../architecture/UI_UX_SPECIFICATION.md) (badge colours and filter options).

| # | Status | Meaning | Group |
|---|---|---|---|
| 1 | `DRAFT` | Identified in the system; not yet submitted for purchase approval | Pre-purchase |
| 2 | `AWAITING_PURCHASE_APPROVAL` | Submitted; awaiting an approver with `purchases.approve` | Pre-purchase |
| 3 | `PURCHASED` | Purchase approved and recorded; vehicle still with supplier or auction | Pre-purchase |
| 4 | `AWAITING_ARRIVAL` | Collection or transport scheduled, with an expected arrival date | Pre-purchase |
| 5 | `RECEIVED` | Physically on site, stock location assigned, mileage recorded | Intake |
| 6 | `AWAITING_INSPECTION` | Queued for inspection | Inspection |
| 7 | `UNDER_INSPECTION` | Inspection in progress | Inspection |
| 8 | `PREPARATION_REQUIRED` | Inspected; work required before sale | Preparation |
| 9 | `UNDER_PREPARATION` | Work in progress | Preparation |
| 10 | `READY_FOR_SALE` | Passed inspection, preparation complete, priced — not yet published | Sellable |
| 11 | `PUBLISHED` | Advertised and available | Sellable |
| 12 | `RESERVED` | Held for a named customer until an expiry date; the £99 reservation payment has been taken | Commercial |
| 12a | `DEPOSIT` | The customer has confirmed and paid a **£500 total deposit**; an order form has been issued and is signed or outstanding | Commercial |
| 13 | `SOLD` | A live sale exists; awaiting delivery | Commercial |
| 14 | `AWAITING_DELIVERY` | Delivery scheduled | Commercial |
| 15 | `DELIVERED` | Handed over; the sale's cost snapshot remains the one taken at sale | Commercial |
| 16 | `ARCHIVED` | Removed from operational lists; retained for records | Terminal |

**Additional classification used by queries** ([PRD §7.3](./PRODUCT_REQUIREMENTS.md#73-stock-and-ageing)):
- *In stock:* `status NOT IN ('SOLD','AWAITING_DELIVERY','DELIVERED')` and not archived/deleted.
- *Available:* `status IN ('READY_FOR_SALE','PUBLISHED')`.
- *Sellable:* same as available; the precondition for reserve and sell.
- *Terminal:* `DELIVERED`, `ARCHIVED`.

### 2.1 Supporting fields that must never drift

| Field | Rule |
|---|---|
| `vehicles.resume_status` | Set **only** when entering `RESERVED`; holds the sellable status to restore (`READY_FOR_SALE` or `PUBLISHED`). Cleared on leaving `RESERVED`. |
| `vehicles.previous_status` | Set by the archive command; holds the status to restore on unarchive. |
| `vehicles.published_at` | Set on entering `PUBLISHED`, cleared on leaving it. Historical values remain in `vehicle_status_history`. |
| `vehicles.archived_at` | Set iff `status = 'ARCHIVED'`. Enforced by `CHECK ((status = 'ARCHIVED') = (archived_at IS NOT NULL))`. |
| `vehicles.sold_at` | Set on entering `SOLD`; cleared only by sale cancellation. |
| `vehicles.delivered_at` | Set on entering `DELIVERED`; immutable thereafter. |
| `inspection_status` | Denormalised summary of the latest completed inspection: `NOT_INSPECTED`, `PASSED`, `PASSED_WITH_ADVISORIES`, `FAILED`. Updated by the inspection command only. |

### 2.2 Operational labels over the lifecycle

**Decided 2026-12-09; label list confirmed 2026-12-11.** Staff describe a vehicle with **seven working labels** —
the client's own list, kept as described: **New-In, Due-In, In Stock, Reserved, Purchase, Sold, Handover**. They
are a **display layer over the 17-value enum**, not a replacement for it. No status value is removed, no
transition changes, and no report filters on a label — reports filter on the enum. `Q-078` is answered: do not
remap the labels into a different set.

| Operational label | Enum values it covers | Notes |
|---|---|---|
| **New-In** | `RECEIVED`, `AWAITING_INSPECTION`, `UNDER_INSPECTION`, `PREPARATION_REQUIRED`, `UNDER_PREPARATION`, `READY_FOR_SALE` | "We own it, we cannot sell it yet" — the intake-to-ready band |
| **Due-In** | `PURCHASED`, `AWAITING_ARRIVAL` (and the **purchase record's** `DUE_IN`/`BOOKED`/`DELAYED`) | Primarily a *purchase-record* state; the vehicle only exists after promotion |
| **In Stock** | `READY_FOR_SALE`, `PUBLISHED` | The "available / sellable" classification (§2) |
| **Reserved** | `RESERVED`, `DEPOSIT` | Both commercial holds; `DEPOSIT` is the further £401 to £500 |
| **Purchase** | `SOLD` | The sale is agreed. A **display split** of a value the enum already holds; it creates no new status |
| **Sold** | `AWAITING_DELIVERY` | Paid, awaiting handover. Previously collapsed into the single "Sold" label |
| **Handover** | `DELIVERED` | Handed over; `delivered_at` is immutable |
| **Archived** | `ARCHIVED` | A **system label outside the seven operational stages**; retained, not removed |

**The Purchase/Sold/Handover split changes the display, not the lifecycle.** If the client later means something
different by "Purchase", the label moves; the enum and its transitions do not.

**`Report` is not a label and not a status.** The client was explicit on 2026-12-09: reporting is a
**functionality present in every module**, not a state a vehicle passes through (`ADR-080`). It was listed
among the working names at the meeting and is therefore recorded here only to prevent someone adding it to the
enum. The report catalogue it implies lives with the reporting requirements, not with the lifecycle.

**Rules.**

1. A label is derived from the enum, never stored on the vehicle. There is no `operational_label` column.
2. One enum value belongs to exactly one label, so the label layer cannot be ambiguous.
3. `Report` is not a label, a status or a transition. If someone asks for a "Report" filter, they mean a report.
4. If a label is ever promoted to a stored status, that is a lifecycle change: enum + migration + a `TR-`
   row per edge + tests (§4 rules), and it needs an approved `ADR`. It cannot be done by adding a label.

## 3. Lifecycle diagram

```mermaid
stateDiagram-v2
    [*] --> DRAFT : create
    DRAFT --> AWAITING_PURCHASE_APPROVAL : submit
    AWAITING_PURCHASE_APPROVAL --> DRAFT : reject
    AWAITING_PURCHASE_APPROVAL --> PURCHASED : approve
    PURCHASED --> AWAITING_ARRIVAL : schedule collection
    AWAITING_ARRIVAL --> RECEIVED : record arrival
    RECEIVED --> AWAITING_INSPECTION : queue
    AWAITING_INSPECTION --> UNDER_INSPECTION : start
    UNDER_INSPECTION --> PREPARATION_REQUIRED : inspection finds work
    UNDER_INSPECTION --> READY_FOR_SALE : inspection clean
    PREPARATION_REQUIRED --> UNDER_PREPARATION : start work
    UNDER_PREPARATION --> READY_FOR_SALE : work complete
    READY_FOR_SALE --> PUBLISHED : publish
    PUBLISHED --> READY_FOR_SALE : unpublish
    READY_FOR_SALE --> RESERVED : reserve
    PUBLISHED --> RESERVED : reserve
    RESERVED --> PUBLISHED : release to published
    RESERVED --> READY_FOR_SALE : release to ready
    RESERVED --> SOLD : sell
    READY_FOR_SALE --> SOLD : sell
    PUBLISHED --> SOLD : sell
    SOLD --> AWAITING_DELIVERY : schedule delivery
    SOLD --> PUBLISHED : cancel sale
    AWAITING_DELIVERY --> DELIVERED : deliver
    AWAITING_DELIVERY --> PUBLISHED : cancel sale
    READY_FOR_SALE --> ARCHIVED : archive
    PUBLISHED --> ARCHIVED : archive
    DRAFT --> ARCHIVED : archive
    ARCHIVED --> READY_FOR_SALE : unarchive
    DELIVERED --> [*]
```

`RESERVED → PUBLISHED` and `RESERVED → READY_FOR_SALE` both exist because `resume_status` records which one to restore. Likewise `ARCHIVED → <previous>` is a single edge whose target is `previous_status`.

## 4. Transition matrix

Each row is one permitted command. `TR-` IDs are canonical and referenced by tests and the API spec.

| TR | From | To | Command | Permission | Guards (all must pass) | Audit event | Error codes |
|---|---|---|---|---|---|---|---|
| TR-001 | `DRAFT` | `AWAITING_PURCHASE_APPROVAL` | `submit-for-approval` | `inventory.create` | Identity complete: make, model, year, (registration **or** VIN), mileage, fuel, transmission, body, colour; at least one purchase line exists or `purchase_price` recorded; supplier set | `VEHICLE_SUBMITTED` | `422 VALIDATION_FAILED`, `422 MISSING_PURCHASE` |
| TR-002 | `AWAITING_PURCHASE_APPROVAL` | `DRAFT` | `reject` | `purchases.approve` | Reason ≥ 10 chars | `VEHICLE_REJECTED` | `422 REASON_REQUIRED` |
| TR-003 | `AWAITING_PURCHASE_APPROVAL` | `PURCHASED` | `approve-purchase` | `purchases.approve` | Linked purchase header `APPROVED`; actor ≠ creator unless `SYSTEM_ADMIN` | `VEHICLE_PURCHASE_APPROVED` | `422 PURCHASE_NOT_APPROVED`, `403 SELF_APPROVAL_FORBIDDEN` |
| TR-004 | `PURCHASED` | `AWAITING_ARRIVAL` | `schedule-arrival` | `inventory.update` | Expected arrival date not in the past | `VEHICLE_ARRIVAL_SCHEDULED` | `422 INVALID_DATE` |
| TR-005 | `AWAITING_ARRIVAL` | `RECEIVED` | `record-arrival` | `inventory.update` | Arrival date and mileage recorded; stock location set | `VEHICLE_RECEIVED` | `422 VALIDATION_FAILED` |
| TR-006 | `RECEIVED` | `AWAITING_INSPECTION` | `queue-inspection` | `inventory.manage_inspection` | Stock location set | `VEHICLE_QUEUED_FOR_INSPECTION` | `422 STOCK_LOCATION_REQUIRED` |
| TR-007 | `AWAITING_INSPECTION` | `UNDER_INSPECTION` | `start-inspection` | `inventory.manage_inspection` | — | `INSPECTION_STARTED` | — |
| TR-008 | `UNDER_INSPECTION` | `PREPARATION_REQUIRED` | `require-preparation` | `inventory.manage_inspection` | ≥1 completed inspection for the vehicle | `VEHICLE_REQUIRES_PREPARATION` | `422 INSPECTION_REQUIRED` |
| TR-009 | `UNDER_INSPECTION` | `READY_FOR_SALE` | `pass-inspection` | `inventory.manage_inspection` | Latest inspection result ∈ {`PASSED`,`PASSED_WITH_ADVISORIES`}; if advisories, acknowledged by the actor | `INSPECTION_PASSED` | `422 INSPECTION_FAILED`, `422 ADVISORIES_UNACKNOWLEDGED` |
| TR-010 | `PREPARATION_REQUIRED` | `UNDER_PREPARATION` | `start-preparation` | `inventory.manage_preparation` | ≥1 preparation task exists | `PREPARATION_STARTED` | `422 NO_PREPARATION_TASKS` |
| TR-011 | `UNDER_PREPARATION` | `READY_FOR_SALE` | `complete-preparation` | `inventory.manage_preparation` | All **mandatory** tasks `COMPLETED`; `inspection_status ∈ {PASSED, PASSED_WITH_ADVISORIES}` | `PREPARATION_COMPLETED` | `422 PREPARATION_INCOMPLETE`, `422 INSPECTION_REQUIRED` |
| TR-012 | `READY_FOR_SALE` | `PUBLISHED` | `publish` | `inventory.publish` | See §4.1 publication guards | `VEHICLE_PUBLISHED` | `422 PUBLICATION_REQUIREMENTS_UNMET` |
| TR-013 | `PUBLISHED` | `READY_FOR_SALE` | `unpublish` | `inventory.publish` | — | `VEHICLE_UNPUBLISHED` | — |
| TR-014 | `READY_FOR_SALE` | `RESERVED` | `reserve` (via sales command) | `inventory.reserve` | No `ACTIVE` reservation; customer supplied; expiry ≥ today; if `resume_status` unset it becomes `READY_FOR_SALE` | `VEHICLE_RESERVED` | `409 VEHICLE_ALREADY_RESERVED` |
| TR-015 | `PUBLISHED` | `RESERVED` | `reserve` (via sales command) | `inventory.reserve` | As TR-014; `resume_status = PUBLISHED` | `VEHICLE_RESERVED` | `409 VEHICLE_ALREADY_RESERVED` |
| TR-014a | `RESERVED` | `DEPOSIT` | `confirm-deposit` (via sales command) | `inventory.reserve` | A settled additional £401 payment on the same reservation; total settled ≥ the configured deposit total; **deposit status timing per `BD-011`** | `VEHICLE_DEPOSIT_TAKEN` | `409 DEPOSIT_NOT_PAID`, `422 ORDER_FORM_OUTSTANDING` |
| TR-014b | `DEPOSIT` | `RESERVED` | `release-deposit` | `inventory.reserve` | The customer withdraws before sale; the £401 is **not** refunded (`CRM-R-100`); reason required | `DEPOSIT_RELEASED` | `422 REASON_REQUIRED` |
| TR-014c | `DEPOSIT` | `SOLD` | `record-sale` (via sales command) | `inventory.sell` | As TR-017; the reservation's customer is the buyer | `SALE_RECORDED` | `409 VEHICLE_ALREADY_RESERVED` |
| TR-016 | `RESERVED` | `resume_status` | `release-reservation` (cancel or expire) | `inventory.reserve` (manual) / system (expiry) | — | `RESERVATION_CANCELLED` / `RESERVATION_EXPIRED` | — |
| TR-017 | `RESERVED` | `SOLD` | `record-sale` (via sales command) | `inventory.sell` | Active reservation belongs to the sale's customer **or** is cancelled in the same transaction; price ≥ minimum **or** approval present | `SALE_RECORDED` | `409 VEHICLE_ALREADY_RESERVED`, `422 APPROVAL_REQUIRED` |
| TR-018 | `READY_FOR_SALE` / `PUBLISHED` | `SOLD` | `record-sale` (via sales command) | `inventory.sell` | No live sale; price ≥ minimum **or** approval present | `SALE_RECORDED` | `409 VEHICLE_ALREADY_SOLD`, `422 APPROVAL_REQUIRED` |
| TR-019 | `SOLD` | `AWAITING_DELIVERY` | `schedule-delivery` | `inventory.sell` | Delivery date ≥ sale date | `DELIVERY_SCHEDULED` | `422 INVALID_DELIVERY_DATE` |
| TR-020 | `AWAITING_DELIVERY` | `DELIVERED` | `deliver` | `inventory.sell` | Delivery date and mileage recorded; `sales.delivered_at` and `delivery_mileage` set. The snapshot taken at sale creation is **not** recomputed | `VEHICLE_DELIVERED` | `422 VALIDATION_FAILED` |
| TR-021 | `SOLD` / `AWAITING_DELIVERY` | `PUBLISHED` | `cancel-sale` | `inventory.sell` | Reason ≥ 10 chars; sale not delivered; actor holds `inventory.sell` | `SALE_CANCELLED` | `409 CANCELLATION_NOT_PERMITTED`, `422 REASON_REQUIRED` |
| TR-022 | any non-terminal except `SOLD`/`AWAITING_DELIVERY` with live sale | `ARCHIVED` | `archive` | `inventory.archive` | No `ACTIVE` reservation; no live sale; reason recorded; sets `previous_status` | `VEHICLE_ARCHIVED` | `409 ARCHIVE_NOT_PERMITTED` |
| TR-023 | `ARCHIVED` | `previous_status` | `unarchive` | `inventory.archive` | `previous_status` is set and not commercial (`RESERVED`/`SOLD`/`AWAITING_DELIVERY`) | `VEHICLE_UNARCHIVED` | `422 UNARCHIVE_TARGET_INVALID` |
| TR-024 | `DRAFT` | *(deleted)* | `delete-draft` | `inventory.update` | No purchase, cost, reservation, sale, document or image rows; sets `deleted_at` | `VEHICLE_DELETED` | `409 DELETE_NOT_PERMITTED` |

### 4.1 Publication guards (TR-012)

All must pass; the response lists **every** unmet item, not just the first.

| # | Guard | Configured by |
|---|---|---|
| P1 | `selling_price > 0` | — |
| P2 | `min_selling_price > 0` | — |
| P3 | Count of active images ≥ `min_publication_images` | `system_settings` (default 3) |
| P4 | Primary image set | — |
| P5 | Required document categories present for status `PUBLISHED` | `system_settings.publication_documents` (default `V5C`, `HPI_CHECK`) |
| P6 | `inspection_status ∈ {PASSED, PASSED_WITH_ADVISORIES}` | — |
| P7 | `mot_expiry` is null or ≥ today | — |
| P8 | Vehicle not archived or deleted | — |

## 5. Command semantics

### 5.1 Transition request contract

```
POST /api/v1/vehicles/{id}/transitions
{
  "targetStatus": "PUBLISHED",
  "reason": "optional free text, required for reject/cancel/archive",
  "version": 7,
  "context": { "arrivalDate": "2026-12-02", "mileage": 41250, "deliveryDate": "..." }
}
```

- `version` enables optimistic concurrency: mismatch → `412 VERSION_CONFLICT`.
- Server re-reads the vehicle `FOR UPDATE`, re-evaluates the matrix and guards, then writes status + history + audit atomically.
- Response: `200` with the updated vehicle summary and `allowedTransitions[]` — the client never derives the allowed targets itself.
- Unknown target for the current status → `422 INVALID_TRANSITION` with `currentStatus` and `allowedTargets[]`.

### 5.2 Commercial commands

Reservation and sale are separate resources; their commands also move status.

```
POST /api/v1/reservations        { vehicleId, customerId, expiresOn, depositAmount?, depositReference? }
POST /api/v1/sales               { vehicleId, customerId, salePrice, saleType, paymentStatus, salespersonId?, approvalId? }
POST /api/v1/sales/{id}/cancel   { reason }
POST /api/v1/sales/{id}/deliver  { deliveredOn, deliveryMileage }
```

Rules:
- Reservation: `SELECT … FOR UPDATE` vehicle → verify status ∈ {READY_FOR_SALE, PUBLISHED} → verify no active reservation → insert reservation → set status `RESERVED` + `resume_status` → history → audit → `@TransactionalEventListener` after commit.
- Sale: lock vehicle → verify sellable → verify reservation ownership (close it) → verify price against minimum and approval → insert sale with `landed_cost_snapshot` computed inside the transaction → set `SOLD`, `sold_at` → close reservation if open → history → audit.
- Unique partial indexes (`ux_reservation_active_vehicle`, `ux_sales_live_vehicle`) are the final defence; violations map to `409`.
- Lock order for every command: **vehicle → reservation → sale → costs**. Documented to prevent deadlocks.

### 5.3 Reservation expiry

Scheduled job every 5 minutes, `SELECT … FOR UPDATE SKIP LOCKED`:

```
for each reservation where status = 'ACTIVE' and expires_on < today:
    lock vehicle
    if vehicle.status = 'RESERVED' and vehicle.resume_status is not null:
        vehicle.status := resume_status; resume_status := null
        append history (RESERVED → resume_status, actor = system, reason = "reservation expired")
    reservation.status := 'EXPIRED'
    audit RESERVATION_EXPIRED
```

Idempotent: a reservation already `CANCELLED` or `EXPIRED` is skipped, and a vehicle not in `RESERVED` is left untouched.

## 6. Workflow: stock intake

```mermaid
sequenceDiagram
    actor SC as Stock Controller
    participant UI as SPA
    participant API as Inventory API
    participant DB as PostgreSQL
    SC->>UI: New vehicle (4-step wizard)
    UI->>API: POST /vehicles (DRAFT)
    API->>DB: unique check VIN + VRM, allocate stock_id
    DB-->>API: vehicle created
    API-->>UI: 201 vehicle (DRAFT)
    SC->>UI: Add purchase line + supplier
    UI->>API: POST /purchases/{id}/lines
    API->>DB: PURCHASE_LINE cost row (idempotent)
    SC->>UI: Submit for approval
    UI->>API: POST /vehicles/{id}/transitions (AWAITING_PURCHASE_APPROVAL)
    Note over API: guard: identity complete, purchase exists
    API-->>UI: 200 + allowedTransitions
    Note over API: Approver (Finance / Inventory Manager)
    Actor A as Approver
    A->>API: POST /purchases/{id}/approve then transition approve-purchase
    API->>DB: status PURCHASED, history, audit
    SC->>UI: Record arrival (date, mileage, location)
    UI->>API: transitions record-arrival
    API-->>UI: RECEIVED
```

Steps, actors and gates:

| Step | Actor | System behaviour |
|---|---|---|
| 1. Identify | Stock Controller | Creates DRAFT; stock ref allocated; VIN/VRM uniqueness enforced |
| 2. Cost | Stock Controller / Inventory Manager | Purchase header + line; landed cost updates automatically |
| 3. Approve | Finance Officer / Inventory Manager | Purchase approved; self-approval blocked |
| 4. Arrive | Stock Controller | Date, mileage, stock location recorded; `RECEIVED` |
| 5. Inspect | Stock Controller | Template-based inspection; result drives prep or ready |
| 6. Prepare | Stock Controller | Tasks with mandatory flag, due date, cost posted once |
| 7. Publish | Inventory Manager / Stock Controller | Guards P1–P8 must all pass |

## 7. Workflow: inspection and preparation

```mermaid
sequenceDiagram
    actor SC as Stock Controller
    participant API as Inventory API
    participant DB as PostgreSQL
    SC->>API: POST /vehicles/{id}/inspections
    Note over API: template snapshot taken at write time
    API->>DB: vehicle_inspections (+items snapshot), inspection_status
    alt result FAILED or advisories requiring work
        SC->>API: transition require-preparation
        API->>DB: PREPARATION_REQUIRED
        SC->>API: POST /vehicles/{id}/preparation-tasks (mandatory, due date)
        SC->>API: transition start-preparation
        SC->>API: PATCH task {status: COMPLETED, actualCost}
        API->>DB: upsert vehicle_costs (source_type=PREPARATION_TASK, source_id=task)
        SC->>API: transition complete-preparation
        Note over API: guard: all mandatory tasks COMPLETED
    else result PASSED
        SC->>API: transition pass-inspection
        API->>DB: READY_FOR_SALE
    end
```

Cost posting is idempotent by `UNIQUE (source_type, source_id)`: re-completing a task updates the same row rather than adding a second one.

## 8. Workflow: reservation to delivery

```mermaid
sequenceDiagram
    actor SE as Sales Executive
    actor SM as Sales Manager
    participant API as Sales API
    participant DB as PostgreSQL
    SE->>API: POST /reservations {vehicle, customer, expiresOn, deposit}
    API->>DB: SELECT vehicle FOR UPDATE; status RESERVED, resume_status=PUBLISHED
    API->>DB: insert reservation ACTIVE
    Note over API: unique partial index blocks a second active reservation
    SE->>API: POST /sales {vehicle, customer, salePrice, approvalId?}
    API->>DB: SELECT vehicle FOR UPDATE
    alt price below min_selling_price and no approval
        API-->>SE: 422 APPROVAL_REQUIRED
        SM->>API: POST /vehicles/{id}/approvals (inventory.approve)
        SE->>API: retry POST /sales with approvalId
    end
    API->>DB: insert sale (sale_price_snapshot, landed_cost_snapshot)
    API->>DB: vehicle SOLD, sold_at; close reservation
    SE->>API: POST /sales/{id}/deliver {deliveredOn, mileage}
    API->>DB: DELIVERED, delivered_at, delivery_mileage
    Note over API: cost snapshot is frozen at sale creation and never recomputed
```

Cancellation path: `POST /sales/{id}/cancel {reason}` → sale `cancelled_at` set, vehicle returns to `PUBLISHED`, reservation not resurrected, audit `SALE_CANCELLED`. A subsequent sale is permitted because the unique index only covers live sales.

## 9. Workflow: user administration and role change

```mermaid
sequenceDiagram
    actor AD as Administrator
    participant API as Identity API
    participant DB as PostgreSQL
    AD->>API: POST /users {email, name, roleIds}
    API->>DB: users INVITED + user_roles + user_tokens(INVITE)
    API-->>AD: 201 + invitation email queued
    Note over AD: User accepts invitation and becomes ACTIVE
    AD->>API: PUT /users/{id}/roles {roleIds}
    API->>DB: verify actor's grants ⊇ requested grants; user not self
    API->>DB: replace user_roles; security_version + 1
    API->>DB: DELETE FROM spring_session WHERE principal_name = email
    API->>DB: audit ROLE_ASSIGNED / ROLE_REVOKED
    Note over API: SecurityVersionFilter rejects any in-flight stale session within 30s
    AD->>API: PUT /roles/{id}/permissions {codes}
    API->>DB: verify subset of actor's grants; SYSTEM_ADMIN immutable
    API->>DB: replace role_permissions; bump security_version for all holders; delete their sessions
```

Privilege-escalation checks at each write:
1. Target role's permission set ⊆ actor's effective permissions, unless actor is `SYSTEM_ADMIN`.
2. Actor ≠ target for role changes.
3. Removing the last `SYSTEM_ADMIN` assignment, disabling them, or deleting them → `409 LAST_ADMIN_PROTECTED`.
4. `SYSTEM_ADMIN` role permissions are immutable.

## 10. Workflow: price change and discount approval

```
PATCH /api/v1/vehicles/{id}/pricing
{ "sellingPrice": "15495.00", "minSellingPrice": "15000.00", "targetMarginPct": "10.00", "version": 12 }
```

| Case | Requirement |
|---|---|
| Increase or decrease above minimum | `inventory.update_pricing` |
| Selling price below minimum | `inventory.approve` in the same request, or rejected `422 SELLING_BELOW_MINIMUM` |
| Price change on `SOLD`/`DELIVERED`/`ARCHIVED` | `409 VEHICLE_NOT_PRICED` — snapshots on the sale are immutable |
| Any change | Audit `PRICE_CHANGED` with old and new values; the old values appear in audit only for actors with `inventory.view_cost` |

## 11. Workflow: archive and unarchive

| Step | Rule |
|---|---|
| Archive | Allowed from any non-terminal status without an active reservation or live sale. Requires `inventory.archive` and a reason. Sets `archived_at`, `previous_status`. Removes the vehicle from all default lists, dashboards and reports. |
| Effects | Files and costs are retained. Documents remain downloadable by permitted actors. The vehicle cannot be reserved, sold, priced or edited while archived. |
| Unarchive | Restores `previous_status`, clears `archived_at` and `previous_status`. If `previous_status` is commercial, unarchive is refused (`422 UNARCHIVE_TARGET_INVALID`). |
| Audit | `VEHICLE_ARCHIVED` / `VEHICLE_UNARCHIVED` with reason. |

## 12. Role-responsibility matrix (RACI)

| Workflow | Stock Controller | Inventory Manager | Sales Executive | Sales Manager | Finance | Director | Admin |
|---|---|---|---|---|---|---|---|
| Vehicle intake | R | A | I | I | I | I | — |
| Purchase approval | C | A/R | — | — | A/R | I | — |
| Inspection | R | A | — | — | — | — | — |
| Preparation | R | A | — | — | C | — | — |
| Pricing | C | R | I | C | C | I | — |
| Publish | R | A | I | I | — | — | — |
| Reserve | I | I | R | A | — | — | — |
| Sell / discount | — | C | R | A | C | I | — |
| Delivery | — | I | R | A | I | — | — |
| Archive | C | R | — | — | I | A | — |
| Reports / export | — | R | — | C | R | A | — |
| User / role admin | — | — | — | — | — | A | R |
| Audit review | — | C | — | — | C | A | R |

`R` responsible, `A` accountable/approver, `C` consulted, `I` informed.

## 13. Rules for future workflows

When adding a status or transition after MVP:
1. Add the enum value and migration first; update ERD, this matrix and the API enum in the same pull request.
2. Every new edge needs a `TR-` row with permission, guards, audit event and error codes.
3. Add a lifecycle test for the edge and one for its forbidden neighbours.
4. Bump the API minor version only if a client-visible contract changes.
5. Never add a "force" or "override" transition. If a business need appears, model it as a new command with its own permission.
