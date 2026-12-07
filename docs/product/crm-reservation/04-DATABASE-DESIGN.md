# Document 4 — Database Design

> **Companions:** [TSB](./03-TSD.md) · [FSD](./02-FSD.md) · [ERD](../../architecture/ERD.md)
> **Legend:** **EXISTING** · **EXISTING – ENHANCEMENT** · **NEW**
> **No schema change is made by this document.** It proposes changes and states their migration implications.

---

## 1. What already exists

| Table | Rows of concern | Status |
|---|---|---|
| `customers` | identity, `phone`, `email`, address, consent | **EXISTING** |
| `vehicle_reservations` | one row per reservation, four statuses | **EXISTING** |
| `sales` | deal, snapshots, approval | **EXISTING** |
| `price_history` | price ledger | **EXISTING** |
| `leads`, `lead_sources`, `lead_assignments`, `lead_messages`, `customer_vehicles` | CRM | **EXISTING** (2026-12-05) |
| `vehicles` | 16-status lifecycle | **EXISTING** |
| `change_log`, `audit_logs` | field-level history | **EXISTING** |
| `tasks` | work items, including `SETTLEMENT` | **EXISTING** |

**Not present, and needed:** multiple customer contacts, linked customers, payment transactions, refunds,
reservation shifts/transfers, deal-to-reservation links.

## 2. New tables

### 2.1 `customer_contacts` — **NEW** (`DB-001`)

| Column | Type | Null | Notes |
|---|---|---|---|
| `id` | BIGINT identity | no | PK |
| `tenant_id` | BIGINT | no | RLS scope |
| `customer_id` | BIGINT | no | FK → `customers` ON DELETE CASCADE |
| `type` | VARCHAR(12) | no | `PHONE`, `EMAIL` |
| `value` | VARCHAR(255) | no | As entered |
| `value_normalised` | VARCHAR(255) | no | Digits-only for phone; lower-case for email — **the duplicate-match key** |
| `label` | VARCHAR(24) | yes | `MOBILE`, `HOME`, `WORK`, `OTHER` |
| `is_primary` | BOOLEAN | no | Exactly one per `(customer, type)` |
| `valid_from` / `valid_to` | DATE | yes | Superseded values retained (`FR-RSV-007`) |
| `created_by`, `created_at` | | no | |

Constraints:
- `uq_customer_contacts_value UNIQUE (tenant_id, type, value_normalised)` — **one customer owns a contact value**, which is what makes duplicate detection reliable.
- `ux_customer_contacts_primary UNIQUE (customer_id, type) WHERE is_primary` — one primary per type.
- `ck_customer_contacts_type`, `ck_customer_contacts_shape` (email contains `@`, phone has ≥ 7 digits).

Indexes: `ix_customer_contacts_lookup (type, value_normalised)` — the duplicate-check path, `ix_customer_contacts_customer`.

**Why a separate table rather than columns on `customers`.** The requirement is an unbounded number of
phones and emails with per-contact search. Arrays or JSON columns cannot be indexed for the keystroke
lookup `NFR-001` demands, and cannot enforce "one customer per value" — which is the guarantee that
prevents duplicates in the first place.

### 2.2 `customer_relations` — **NEW** (`DB-002`)

`id`, `tenant_id`, `customer_id` (FK), `related_customer_id` (FK), `relationship` (`SPOUSE`, `PARTNER`,
`PARENT`, `CHILD`, `SIBLING`, `COLLEAGUE`, `OTHER`), `is_reciprocal`, `notes`, `created_at`.

Constraints: `ck_customer_relations_not_self CHECK (customer_id <> related_customer_id)`,
`uq_customer_relations UNIQUE (customer_id, related_customer_id, relationship)`.

**Judgement — two rows for a spouse pair, not one.** A single row would make "who is related to whom"
directional in a way the business does not mean, and every query would need to check both columns. Two
rows, written together with `is_reciprocal`, are simpler to query and impossible to read backwards.

### 2.3 `payment_transactions` — **NEW** (`DB-003`)

Append-only ledger. One row per money movement.

| Column | Type | Null | Notes |
|---|---|---|---|
| `id` | BIGINT identity | no | PK |
| `tenant_id` | BIGINT | no | |
| `public_id` | UUID | no | |
| `reference` | VARCHAR(80) | no | **Unique**; provider or internal reference |
| `reservation_id` | BIGINT | yes | FK → `vehicle_reservations` |
| `sale_id` | BIGINT | yes | FK → `sales` |
| `customer_id` | BIGINT | no | FK → `customers` — **the payer** |
| `direction` | VARCHAR(8) | no | `IN`, `OUT` |
| `kind` | VARCHAR(16) | no | `DEPOSIT`, `REFUND`, `BALANCE`, `OTHER` |
| `amount` | NUMERIC(12,2) | no | Always positive; `direction` carries the sign |
| `method` | VARCHAR(24) | no | `CARD`, `BANK_TRANSFER`, `CASH`, `FINANCE` |
| `status` | VARCHAR(16) | no | `PENDING`, `SETTLED`, `FAILED`, `CANCELLED` |
| `provider_reference` | VARCHAR(120) | yes | Provider's own id |
| `idempotency_key` | VARCHAR(80) | no | **Unique** — retry safety |
| `related_transaction_id` | BIGINT | yes | FK → self; a refund points at its deposit |
| `occurred_at` | TIMESTAMPTZ | no | |
| `created_by`, `created_at` | | no | |

Constraints:
- `uq_payment_transactions_reference`, `uq_payment_transactions_idempotency`.
- `ck_payment_amount CHECK (amount > 0)`; `ck_payment_direction`, `ck_payment_kind`, `ck_payment_status`.
- `ck_payment_owner CHECK (reservation_id IS NOT NULL OR sale_id IS NOT NULL)`.
- **Append-only**: the application role holds `INSERT` and `SELECT` only. No `UPDATE`, no `DELETE`.

Indexes: `ix_payment_reservation`, `ix_payment_customer_occurred`, `ix_payment_status_failed WHERE status = 'FAILED'`.

**Judgement — `direction` plus a positive `amount`, not a signed amount.** A negative amount invites
`ABS()`-style mistakes in reports and makes the refund/deposit sum ambiguous. Direction is explicit and
every sum has to state which side it is adding.

### 2.4 `reservation_shifts` — **NEW** (`DB-004`)

Records link and transfer events. Append-only.

`id`, `tenant_id`, `reservation_id` (FK), `kind` (`LINKED_TO_DEAL`, `UNLINKED`, `OWNERSHIP_TRANSFERRED`,
`PAYER_CHANGED`), `from_customer_id`, `to_customer_id`, `sale_id`, `actor_id`, `reason`,
`approved_by`, `created_at`.

**This table is the audit trail for Module H.** Both the link and the transfer are recorded here, with the
actor and the reason, so "who decided this deposit applies to that deal" is answerable years later.

### 2.5 `refunds` — **NEW** (`DB-005`)

`id`, `tenant_id`, `reservation_id`, `deposit_transaction_id`, `refund_transaction_id`,
`reason`, `eligibility` (`ELIGIBLE`, `NOT_ELIGIBLE`, `PARTIAL`, `PENDING_ASSESSMENT`),
`status` (`ASSESSED`, `APPROVED`, `SUBMITTED`, `CONFIRMED`, `FAILED`, `CANCELLED`),
`approved_by`, `approved_at`, `submitted_at`, `confirmed_at`, `failure_reason`, `created_at`.

Constraints: `ck_refund_amount_positive`; a refund row's `refund_transaction_id` is null until submission.

### 2.6 `customer_merges` — **NEW** (`DB-006`)

`id`, `tenant_id`, `surviving_customer_id`, `merged_customer_id`, `actor_id`, `approved_by`, `reason`,
`moved_counts` (JSONB), `created_at`. The merged customer is retained and marked, never deleted, so old
references still resolve.

## 3. Change to an existing constraint — the important one

### 3.1 The current guard

```sql
CREATE UNIQUE INDEX ux_reservation_active_vehicle
    ON vehicle_reservations (vehicle_id) WHERE status = 'ACTIVE';
```

This permits **exactly one** active reservation per vehicle. The instruction requires several customers to
be able to reserve one car, each with a deposit.

### 3.2 Proposed replacement — a dated queue (revised 2026-12-06)

> **Amended.** This section first proposed a `hold_rank` of `PRIMARY`/`SECONDARY` (`ADR-055`). The client has
> since described the real mechanism — a dated, first-come-first-served queue that advances automatically when
> the holder declines (`ADR-062`). A rank with no promotion rule was half a model: it recorded that customers
> were waiting but not what happened next. **`hold_rank` is replaced by `queue_position`.**

```sql
ALTER TABLE vehicle_reservations
    ADD COLUMN queue_position INT NOT NULL DEFAULT 1,
    ADD COLUMN queue_assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN linked_sale_id BIGINT NULL REFERENCES sales(id) ON DELETE SET NULL,
    ADD COLUMN reserved_customer_id BIGINT NOT NULL REFERENCES customers(id),
    ADD COLUMN deposit_payer_id BIGINT NULL REFERENCES customers(id),
    ADD COLUMN lead_id BIGINT NULL REFERENCES leads(id) ON DELETE SET NULL,
    ADD COLUMN salesperson_id BIGINT NULL REFERENCES users(id);

ALTER TABLE vehicle_reservations
    ADD CONSTRAINT ck_reservations_queue_position CHECK (queue_position > 0);

DROP INDEX ux_reservation_active_vehicle;

-- Position 1 is the single holder of the vehicle. This is ADR-055's guarantee,
-- expressed as "the front of the queue" instead of "the primary".
CREATE UNIQUE INDEX ux_reservation_queue_head
    ON vehicle_reservations (vehicle_id)
    WHERE queue_position = 1 AND status = 'ACTIVE';

-- A customer cannot hold two places in the same queue.
CREATE UNIQUE INDEX ux_reservation_queue_member
    ON vehicle_reservations (vehicle_id, customer_id)
    WHERE status = 'ACTIVE';

CREATE INDEX ix_reservation_queue_order
    ON vehicle_reservations (vehicle_id, queue_position) WHERE status = 'ACTIVE';
```

**Why `queue_position` rather than a rank.** A rank says what a row *is*; a position says *where it stands*,
and standing is what changes. Promotion then becomes "recompute positions", which is a single ordered update,
instead of "flip one row from SECONDARY to PRIMARY and hope nothing else was PRIMARY" — a two-step change with
a window in which a vehicle could briefly have two holders.

### 3.2a Advancing the queue

```sql
-- Inside one transaction, after locking the vehicle:
--   1. close the released reservation
UPDATE vehicle_reservations SET status = 'CANCELLED', cancelled_at = now(),
       cancellation_reason = :reason
 WHERE id = :released AND vehicle_id = :vehicle AND status = 'ACTIVE';

--   2. compact the remaining positions in order
WITH ordered AS (
  SELECT id, row_number() OVER (ORDER BY queue_position, reserved_on) AS pos
    FROM vehicle_reservations
   WHERE vehicle_id = :vehicle AND status = 'ACTIVE'
)
UPDATE vehicle_reservations r SET queue_position = o.pos
  FROM ordered o WHERE r.id = o.id AND r.queue_position <> o.pos;

--   3. the vehicle stays RESERVED if anyone remains, else returns to resume_status
```

| ID | Rule |
|---|---|
| DB-030 | Queue positions are **contiguous from 1** for active reservations on a vehicle. |
| DB-031 | `ux_reservation_queue_head` guarantees exactly one active holder per vehicle at the database level. |
| DB-032 | A customer may hold **at most one active place** in a vehicle's queue. |
| DB-033 | Compaction runs in the same transaction as the release; a partially compacted queue is never visible. |
| DB-034 | `queue_assigned_at` is retained separately from `reserved_on` so an original booking date survives promotion. |

### 3.3 Migration implications (`DB-030`)

| Aspect | Detail |
|---|---|
| Forward-only | New migration; the old index is dropped in the same migration that creates the new one, so no window exists with neither |
| Existing rows | Every existing `ACTIVE` row becomes `PRIMARY` via the default — correct, because the old index guaranteed at most one |
| Data loss | **None.** No column is removed and no row is deleted |
| Application behaviour | The reserve command's "no active reservation" check becomes "no active PRIMARY reservation" |
| Concurrency | `SELECT … FOR UPDATE` on the vehicle still serialises competing reserves; the narrowed index remains the final defence |
| Rollback | Dropping the new index and restoring the old one is possible **only while no vehicle has two active reservations** — so the backwards step must be taken before any secondary reservation exists |
| Locking | `ALTER TABLE` takes an `ACCESS EXCLUSIVE` lock; on 286k legacy vehicles the table is small (reservations only), so the lock is brief |

**Judgement — narrow the index rather than drop it.** Dropping the guard entirely would allow two
*primary* reservations, which is the double-selling failure the index exists to prevent. Narrowing it keeps
a real database-level guarantee rather than trusting application code alone.

### 3.4 Status vocabulary (`DB-031`)

The instruction proposes twelve statuses; four exist. `WORKFLOWS` forbids inventing conflicting names, so:

| Proposed | Mapping | Note |
|---|---|---|
| Pending | `ACTIVE` + `payment_status = PENDING` | Not a separate status — a reservation exists, the deposit has not settled |
| Awaiting Deposit | `ACTIVE` + `payment_status = PENDING` | Same state; `Awaiting Deposit` is the display label |
| Reserved | `ACTIVE` | **Existing** |
| Deposit Paid | `ACTIVE` + settled deposit | Derived from the transaction ledger, not a status column |
| Transfer Pending | `ACTIVE` + `transfer_pending` flag | New flag; avoids a status that duplicates `ACTIVE` |
| Linked to Deal | `ACTIVE` + `linked_sale_id` set | Column, not status |
| Refund Pending | `CANCELLED` + open refund task | The reservation is done; the refund is the open thing |
| Refund Processing | Refund `SUBMITTED` | **Lives on `refunds`**, not on the reservation |
| Refunded | Refund `CONFIRMED` | **Lives on `refunds`** |
| Converted to Sale | `COMPLETED` | **Existing** |
| Cancelled | `CANCELLED` | **Existing** |
| Expired | `EXPIRED` | **Existing** |

**Only three genuinely new reservation states** are needed: `PRIMARY` vs `SECONDARY` rank, a
`transfer_pending` flag, and `linked_sale_id`. Refund progress belongs on the refund, not on the
reservation — one reservation can only have one refund, but the reservation's business state does not
change while money is in flight.

## 4. Amendments to existing tables

| Table | Change | Migration note |
|---|---|---|
| `customers` | `preferred_contact_method`, `do_not_contact` | Additive, defaulted |
| `vehicle_reservations` | `hold_rank`, `linked_sale_id`, `reserved_customer_id`, `deposit_payer_id`, `lead_id`, `salesperson_id`, `transfer_pending` | `reserved_customer_id` backfills from `customer_id`; keep `customer_id` until the new column is live, then deprecate in a later release |
| `sales` | `purchasing_customer_id`, `base_price_snapshot` | Backfill `purchasing_customer_id` from `customer_id` |
| `vehicles` | `published_at` | Nullable |
| `price_history` | `approved_by`, `approved_at` | Nullable |

**Why `customer_id` is kept alongside `reserved_customer_id`.** Renaming in place would break the
delivered code in the same release that introduces the new behaviour. The expand/migrate/contract rule
(`AGENTS.md` §6.6) applies: add, backfill, switch reads, then remove in a later release.

## 5. Relationships

```mermaid
erDiagram
    customers ||--o{ customer_contacts : "has contacts"
    customers ||--o{ customer_relations : "related to"
    customers ||--o{ leads : "raises"
    customers ||--o{ vehicle_reservations : "reserves"
    customers ||--o{ payment_transactions : "pays"
    vehicles ||--o{ vehicle_reservations : "held by"
    leads ||--o{ vehicle_reservations : "originates"
    vehicle_reservations ||--o{ payment_transactions : "deposits"
    vehicle_reservations ||--o{ reservation_shifts : "link and transfer"
    vehicle_reservations ||--o{ refunds : "assessed for"
    sales ||--o{ vehicle_reservations : "linked deal"
    sales ||--o{ payment_transactions : "balance"
    payment_transactions ||--o| refunds : "refund row"
```

## 6. Integrity rules (`DB-020`…`DB-029`)

| ID | Rule |
|---|---|
| DB-020 | A contact value is unique per tenant across all customers. |
| DB-021 | One primary contact per customer per type. |
| DB-022 | A relation never points at itself. |
| DB-023 | One `PRIMARY` active reservation per vehicle; secondaries unrestricted. |
| DB-024 | A payment row is never updated or deleted; the application role has no such grant. |
| DB-025 | Refunds against a reservation may not exceed the settled deposits for it. |
| DB-026 | A refund must reference a deposit transaction on the same reservation. |
| DB-027 | A reservation may link to at most one live sale. |
| DB-028 | `linked_sale_id` and `transfer_pending` are mutually exclusive with `CANCELLED`. |
| DB-029 | Every new table carries `tenant_id` and is covered by an RLS policy. |

## 7. Indexing

| Purpose | Index |
|---|---|
| Duplicate check on keystroke | `ix_customer_contacts_lookup (type, value_normalised)` |
| Primary-slot guard | `ux_reservation_primary_vehicle (vehicle_id) WHERE hold_rank='PRIMARY' AND status='ACTIVE'` |
| Vehicle reservation list | `ix_reservations_vehicle_status (vehicle_id, status)` |
| Deposit reconciliation | `ix_payment_reservation_kind (reservation_id, kind)` |
| Failed refunds worklist | `ix_refunds_status WHERE status IN ('FAILED','SUBMITTED')` |
| Customer history paging | `ix_leads_customer_created (customer_id, created_at DESC)` |
