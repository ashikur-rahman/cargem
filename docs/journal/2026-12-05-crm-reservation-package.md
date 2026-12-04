# Session 2026-12-05 (second) — CRM, inventory and reservation package

> **Goal:** deliver the requested ten-document package for CRM, inventory integration, reservations,
> deposits, deal conversion and refunds — extending the existing planning set, not replacing it.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. Three answers received and closed

| Question | Answer | Recorded in |
|---|---|---|
| `OD-CRM-4` — does a viewing take the £99? | *"All reservation will take 99."* Reservation takes it; viewing takes nothing | `M-CRM` §10, closed |
| `OD-CRM-5` — WhatsApp provider | Twilio or Meta Cloud API, behind one adapter | `M-CRM` §10, closed |
| `OD-CRM-7` — conversation content | Store **only the actual conversation**; **AI reviews it only** | `M-CRM` §10, closed in part (retention period still open) |

## 2. Two requirements contradict delivered architecture — flagged, not smoothed over

**a) The database forbids the core requirement.**
`ux_reservation_active_vehicle` permits exactly one active reservation per vehicle. The client requires
several customers to hold deposits on one car. This is a **schema reversal**, not a feature addition.

Resolved with `ADR-055`: `hold_rank` (`PRIMARY` / `SECONDARY`), and the unique index narrowed to the primary
slot. The protection the old index gave — two customers never both told they have the car — **survives**;
several deposits become possible. The alternative, dropping the index, would have removed the only
database-level guard against double-selling.

The migration is recorded as genuinely one-way once a second reservation exists (`04` §3.3). That is stated
plainly rather than presented as a routine change.

**b) Deposits are recorded, not accounted.**
`vehicle_reservations.deposit_amount` is documented as *"recorded, not accounted"*, and a `sale_payments`
ledger was explicitly deferred. So Modules I and J are **NEW**, not enhancements — the largest addition in
the package.

## 3. Two apparent contradictions that are not contradictions

**Inventory: advertising date versus readiness gate.** The instruction says marketing's advertising date
moves a car from New In to In Stock; `NEWIN-R-81` makes readiness a hard gate. They reconcile once ordered:

```
New In →(readiness)→ READY_FOR_SALE →(advertising date)→ PUBLISHED
```

Readiness is *eligibility*; the advertising date is *publication*. Both statements hold. The one genuine
collision — advertising a car before preparation — is the **existing readiness override**, which is
attributed and reported, not a second path to `PUBLISHED`.

**Reservation statuses.** The instruction proposes twelve; four exist, and it also forbids conflicting names.
So the twelve were **mapped** rather than adopted: only three genuinely new states are needed
(`PRIMARY`/`SECONDARY` rank, a `transfer_pending` flag, `linked_sale_id`). Refund progress lives on the
refund, not the reservation — one reservation has one refund, and its business state does not change while
money is in flight.

## 4. The design decisions I would defend hardest

| Decision | Why |
|---|---|
| **One primary holder, many secondaries** | Keeps a real database guarantee against double-selling while allowing several deposits. Unlimited equal reservations would make "who has first claim" unanswerable at the counter |
| **Link and transfer are separate operations** | Linking says "this deposit applies to that deal, the reservation is still hers". Transferring says "ownership has moved". Collapsing them moves money on a routine sales action — how a refund reaches the wrong person |
| **The payer never moves implicitly** | Refund defaults to the payer; changing it is its own permission-checked operation |
| **Base price absent from the request contract** | A capability check on a field is useless if the deal endpoint accepts `basePrice` in the payload. It must be read server-side (`FR-RSV-034`) |
| **Refund approval before submission** | Triggered by a sale on a busy forecourt, on an eligibility rule not yet agreed. Auto-submission pays out unattended |
| **Payment rows append-only at the database grant level** | Not an application convention — the role has no `UPDATE`/`DELETE` |

## 5. Files created

`docs/product/crm-reservation/` — `README` (index + findings), `01-BRD`, `02-FSD`, `03-TSD`,
`04-DATABASE-DESIGN`, `05-WORKFLOWS` (15 diagrams), `06-UI-UX-SPEC`, `07-TEST-PLAN` (67 cases),
`08-ROADMAP`, `09-BUSINESS-DECISIONS`, `10-TRACEABILITY`.

## 6. Files amended

- `DECISIONS.md` — `ADR-055` (multiple reservations, one primary), `ADR-056` (internal identity, contacts
  as identifiers)
- `ERD.md` §6.2 — the superseded index kept in a comment beside the replacement, so an implementer sees both
- `M-CRM.md` §10 — three `OD-CRM` questions closed with the client's own words
- `USER_STORIES.md` — `AC-US-BOOK-007-03` amended: a second reservation is refused *without acknowledgement*
  and created as `SECONDARY` *with* it
- `TESTING_STRATEGY.md` — `TST-BOOK-007`/`008` reworded to match `ADR-055`
- `END_TO_END_FLOW.md` v1.7 — stages 20a, 20b and 24a
- `docs/README.md` — package indexed

## 7. Verified

`doc-lint` passes: 30 documents, 211 FRs, 113 stories, 367 criteria, 199 tests, **36 Mermaid diagrams**.
The package adds no `FR-*` to the main catalogue, so the linter's FR→story→test chain is untouched — the new
`FR-RSV-*` family is traced in `10-TRACEABILITY.md` instead.

## 8. What is not specified, and not invented

- **Retail Rating, Initial Price Position, Days @ USL** — visible in the captures, never explained. Recorded
  as open in `M-CRM` §10. No formula guessed.
- **The finance-partner submission process** and **PPC list** — out of scope of this package.
- **Historical deposit backfill** — recommended against (`BD-009`); a ledger with unverifiable rows is worse
  than one with a stated start date.

## 9. Next step

`BD-001`, `BD-004`, `BD-008` and `BD-010` block Phase 2. Each changes *what is built*, not how it is
presented. Until they are answered, the implementation can build the mechanism
(`PENDING_ASSESSMENT`, a human decision) but not the rule.

Highest-value next conversation: **`BD-004`** — which cancellation conditions make a deposit refundable.
It determines whether the refund module pays out automatically, never pays out, or asks every time.
