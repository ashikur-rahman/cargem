# Document 3 — Technical Solution Design (TSD)

> **Companions:** [FSD](./02-FSD.md) · [Database](./04-DATABASE-DESIGN.md) · [Workflows](./05-WORKFLOWS.md)
> **Legend:** **EXISTING** · **EXISTING – ENHANCEMENT** · **NEW**

---

## 1. Existing architecture

**EXISTING.** A modular monolith (`ADR-001`): Java 21, Spring Boot 3.5, Spring Modulith boundaries enforced
by `verify()` and ArchUnit; PostgreSQL 16 with Flyway; React 18 SPA; TanStack Query for server state; a
single VPS behind Caddy. Multi-tenant with `tenant_id` and RLS (`ADR-045`). Modules are catalogued and
entitled per tenant, never per site (`ADR-047`).

Relevant modules: `crm`, `sales`, `inventory`, `finance`, `documents`, `notification`, `integration`,
`identity`, `authz`, `platform`.

**This package adds no new module.** Customer contacts, reservations, deposits and refunds belong in
`sales` (reservation and deal) and `crm` (identity, contacts, leads). Payments cross into `finance` through
its `api` package, which is the only permitted direction (`AGENTS.md` §5.1).

## 2. Where each concern lives

| Concern | Module | Package |
|---|---|---|
| Customer contacts, relations, duplicate check, merge | `crm` | `com.cargem.crm.internal.{domain,service,repo,web}` |
| Reservations, linking, transfer | `sales` | `com.cargem.sales.internal.*` |
| Payment transactions | `finance` | `com.cargem.finance.internal.*` |
| Refund workflow | `finance` + `sales` via `sales.api` | as above |
| Provider calls | `integration` | adapter behind a port |

## 3. Service responsibilities

| Service | Responsibility | Kind |
|---|---|---|
| `CustomerContactService` | Add, supersede, promote primary, normalise values | **NEW** |
| `CustomerDuplicateService` | Keystroke lookup, match explanation, merge | **NEW** |
| `CustomerMergeService` | Move references, record the merge, keep both IDs resolvable | **NEW** |
| `LeadIntakeService` | Existing intake, now resolving a customer first | **EXISTING – ENHANCEMENT** |
| `ReservationService` | Create from four entry points; primary/secondary; expiry; cancel | **EXISTING – ENHANCEMENT** |
| `ReservationLinkService` | Link to a deal, unlink, transfer ownership | **NEW** |
| `DepositService` | Record a deposit as a payment transaction; read the derived total | **NEW** |
| `RefundService` | Assess, approve, submit, confirm, fail | **NEW** |
| `PaymentProviderPort` | Idempotent charge and refund, provider-agnostic | **NEW** (port), adapter **NEW** |
| `HistoryProjectionService` | Customer and vehicle history from the same tables | **NEW** |

## 4. The reservation command — one service, four entry points

**EXISTING pattern extended.** Every command follows controller → service (`@Transactional`) → repository
(`AGENTS.md` §5.5).

```
POST /api/v1/reservations
{
  "vehiclePublicId": "...",
  "reservationKind": "RESERVATION",       // or VIEWING
  "customerPublicId": "...",               // the reserving customer
  "depositPayerPublicId": "...",           // optional, defaults to the reserving customer
  "leadPublicId": "...",                   // optional
  "expiresOn": "2026-12-12",
  "allowSecondary": true                   // required true to create when a primary exists
}
```

Server behaviour, inside one transaction:

1. Lock the vehicle `SELECT … FOR UPDATE` (`WORKFLOWS` §7 lock order: vehicle → reservation → sale → costs).
2. Verify status ∈ {`READY_FOR_SALE`, `PUBLISHED`}; otherwise `409 VEHICLE_NOT_SELLABLE`.
3. Count active `PRIMARY` reservations on the vehicle.
4. If none → insert `hold_rank = PRIMARY`; set the vehicle `RESERVED` and `resume_status`.
5. If one exists → require `allowSecondary`; insert `hold_rank = SECONDARY`; **do not** change vehicle status.
6. If `reservationKind = RESERVATION`, create a `payment_transactions` row `kind = DEPOSIT`, `status = PENDING`.
7. Append history, emit audit, publish after-commit event.

**Judgement — a secondary reservation must not touch `vehicles.status`.** The vehicle is already `RESERVED`
for the primary holder. Flipping it again would clear `resume_status` and, on expiry of the secondary,
release a vehicle that is still held. The primary reservation alone owns the vehicle's status.

## 5. Linking and transferring

### 5.1 Link (`POST /api/v1/reservations/{id}/link`)

```
{ "salePublicId": "...", "reason": "Wife reserved, husband purchasing" }
```

Sets `linked_sale_id`, writes a `reservation_shifts` row `kind = LINKED_TO_DEAL`. **Changes no customer,
no amount and no payment.** Permission `reservation.link`.

### 5.2 Transfer (`POST /api/v1/reservations/{id}/transfer`)

```
{ "toCustomerPublicId": "...", "reason": "...", "approvedByPublicId": "..." }
```

Sets `reserved_customer_id` to the new customer, writes `reservation_shifts` `kind =
OWNERSHIP_TRANSFERRED`, and **leaves `deposit_payer_id` unchanged**. Permission `reservation.transfer`
(`BD-002` decides whether approval is mandatory).

**Judgement — the payer never moves implicitly.** Moving the payer with ownership would rewrite who is owed
the money on the strength of a sales-screen action. A separate `PAYER_CHANGED` shift exists for the case
where the business genuinely decides that too, and it is its own permission-checked operation.

## 6. Refund flow and idempotency

```
assess → APPROVED → SUBMITTED → (provider) → CONFIRMED
                            └──────────────► FAILED → retry → SUBMITTED …
```

- The idempotency key is derived from `reservation_id + deposit_transaction_id + attempt_number`, so a
  genuine retry reuses the key and the provider collapses it, while a deliberate second refund gets a new
  one.
- `SUBMITTED` is written **before** the provider call, in the same transaction as the `payment_transactions`
  row. If the provider times out, the row stays `SUBMITTED` and is reconciled — never `CONFIRMED`.
- The provider's reference is stored on confirmation.
- A `FAILED` refund keeps its error text and appears in the reconciliation worklist (`FR-RSV-069`).

## 7. Security and permissions

New capabilities, registered in the privilege catalogue (`ADR-042`):

| Capability | Meaning |
|---|---|
| `crm.customer.contact.manage` | Add, supersede and promote contacts |
| `crm.customer.merge` | Merge two profiles |
| `reservation.link` | Link a reservation to another customer's deal |
| `reservation.transfer` | Transfer reservation ownership |
| `reservation.secondary.create` | Create a secondary reservation |
| `finance.deposit.refund` | Approve and submit a refund |
| `finance.deposit.view` | Read deposits and refunds |

All are **deny by default**. Every endpoint carries `@PreAuthorize("@authz.has(...)")` or is on the explicit
public list (`AGENTS.md` §6.1). Field gating applies to `deposit_payer_id` and provider references.

## 8. Audit

| Event | Payload |
|---|---|
| `CUSTOMER_CONTACT_ADDED` | customer, type, masked value |
| `CUSTOMER_MERGED` | survivor, merged, moved counts, reason |
| `RESERVATION_CREATED` | vehicle, customer, rank, kind |
| `RESERVATION_LINKED` | reservation, sale, actor, reason |
| `RESERVATION_TRANSFERRED` | reservation, from, to, actor, approver, reason |
| `DEPOSIT_RECORDED` | reservation, amount, method, reference |
| `REFUND_APPROVED` / `SUBMITTED` / `CONFIRMED` / `FAILED` | refund, amount, provider reference or error |
| `PRICE_CHANGE_REFUSED` | actor, vehicle, attempted value |

Contact values are **masked** in audit payloads — the audit log must not become a second store of personal
data (`AGENTS.md` §6.5).

## 9. Provider integration

Behind `PaymentProviderPort`:

```java
interface PaymentProviderPort {
    ProviderResult charge(ChargeRequest request);     // idempotent on request.idempotencyKey()
    ProviderResult refund(RefundRequest request);     // idempotent on request.idempotencyKey()
    ProviderResult fetch(String providerReference);   // reconciliation
}
```

**Judgement — `fetch` is part of the port from day one.** Without a reconciliation read, a timed-out
submission can never be resolved, and `SUBMITTED` becomes a permanent state that nobody trusts.

## 10. Frontend components

| Component | Kind |
|---|---|
| `CustomerContactsEditor` — Add Another (+) rows | **NEW** |
| `DuplicateWarningDialog` — shows the matched field and prior activity | **NEW** |
| `ReservationList` on the vehicle profile, with rank and refund columns | **NEW** |
| `ReservationActions` — link, transfer, cancel, refund | **NEW** |
| `ReservationTransferDialog` — target customer, reason, approver | **NEW** |
| `DepositPanel` — amount, payer, method, reference, status | **NEW** |
| `RefundPanel` — eligibility, approval, submission, provider state | **NEW** |
| `CustomerHistoryTimeline`, `VehicleHistoryTimeline` | **EXISTING – ENHANCEMENT** |

All server state goes through TanStack Query; no client-side caching of money. Every screen implements
loading, empty, error and 403 states (`AGENTS.md` §7).

## 11. Data migration

| Step | Action |
|---|---|
| 1 | Create the new tables; backfill `customer_contacts` from `customers.phone`/`email` as primaries |
| 2 | Add `reserved_customer_id` to reservations, backfill from `customer_id` |
| 3 | Swap the primary index (`04` §3.2) in one migration |
| 4 | Add `purchasing_customer_id` to sales, backfill from `customer_id` |
| 5 | Switch reads to the new columns; keep the old ones |
| 6 | Contract later — drop `customer_id` from reservations only after a full release cycle |

**No legacy backfill of payments is proposed.** Historical FileMaker deposits are not reconstructable with
provider references, and inventing transaction rows would make the ledger untrustworthy from the outset.
Existing deposits stay on `vehicle_reservations.deposit_amount` as legacy display data and are flagged as
such (`BD-009`).

## 12. API surface (`API-001`…`API-018`)

| ID | Endpoint | Purpose |
|---|---|---|
| API-001 | `GET /customers/{id}/contacts` | List contacts |
| API-002 | `POST /customers/{id}/contacts` | Add a contact |
| API-003 | `PATCH /customers/{id}/contacts/{cid}` | Supersede or promote |
| API-004 | `GET /customers/duplicate-check?type=&value=` | Keystroke lookup |
| API-005 | `POST /customers/{id}/merge` | Merge into another |
| API-006 | `POST /customers/{id}/relations` | Link a related person |
| API-007 | `POST /reservations` | Create (four entry points) |
| API-008 | `GET /reservations/{id}` | Detail |
| API-009 | `GET /vehicles/{id}/reservations` | All, with rank and refund state |
| API-010 | `POST /reservations/{id}/link` | Link to a deal |
| API-011 | `POST /reservations/{id}/transfer` | Transfer ownership |
| API-012 | `POST /reservations/{id}/cancel` | Cancel with reason |
| API-013 | `POST /reservations/{id}/deposits` | Record a deposit |
| API-014 | `GET /reservations/{id}/deposits` | Deposits and refunds |
| API-015 | `POST /refunds/{id}/approve` | Approve |
| API-016 | `POST /refunds/{id}/submit` | Submit to the provider |
| API-017 | `POST /refunds/{id}/reconcile` | Fetch provider state |
| API-018 | `GET /customers/{id}/history`, `GET /vehicles/{id}/history` | History projections |

`GET /vehicles` and any stock selection continue to exclude non-sellable statuses (`FR-RSV-023`).
