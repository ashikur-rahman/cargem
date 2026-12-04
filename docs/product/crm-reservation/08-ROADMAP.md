# Document 8 — Implementation Roadmap

> **Companions:** [BRD](./01-BRD.md) · [FSD](./02-FSD.md) · [TSD](./03-TSD.md) · [Decisions](./09-BUSINESS-DECISIONS.md) · [IMPLEMENTATION_ROADMAP](../../engineering/IMPLEMENTATION_ROADMAP.md)
> This package sits **inside** `MS-R3` (deal and commercial parity) and `MS-R4` (CRM). It does not add a
> milestone; it details what those milestones contain.

---

## Phase 1 — CRM and inventory integration

**Objective.** One customer identity, and trustworthy stock visibility.

| Deliverable | Requirements | Depends on |
|---|---|---|
| `customer_contacts`, `customer_relations` | FR-RSV-002…009 | — |
| Duplicate detection with keystroke lookup | FR-RSV-010…014 | contacts |
| Customer merge with audit | FR-RSV-015 | duplicate detection |
| Lead→customer resolution and duplicate-lead warning | FR-RSV-016…021 | contacts |
| Inventory visibility guarantees and tests | FR-RSV-023…025 | — |
| Publication by advertising date, behind readiness | FR-RSV-026, FR-RSV-027 | `NEWIN-R-81` |

**Exit criteria.** A returning customer typing a known phone sees the existing profile in under 300 ms; a
customer with three salespeople has one record and three leads; New In vehicles are provably absent from
selection and provably refused by the API.

**Risks.** Contact data quality from the legacy import — many legacy records have one phone and no email, so
the first duplicates will surface in the first week of use.

---

## Phase 2 — Reservation and deposit management

**Objective.** Reservations that can coexist, and deposits that are real money records.

| Deliverable | Requirements | Depends on |
|---|---|---|
| Reservation columns and `hold_rank`; narrowed unique index | DB-023, `04` §3 | Phase 1 |
| One reservation service with four entry points | FR-RSV-035…038 | index change |
| Secondary reservations | FR-RSV-039, FR-RSV-040 | `BD-001` |
| `payment_transactions` ledger and `PaymentProviderPort` | FR-RSV-042, FR-RSV-058…064 | provider account |
| Deposit collection with idempotency | FR-RSV-041 | ledger |
| Vehicle profile reservation panel | FR-RSV-045 | all above |

**Exit criteria.** Two customers hold deposits on one car, one is `PRIMARY`; a concurrent double-reserve
yields exactly one success; no payment row can be updated by any role.

**Risks.** The index migration is the one irreversible step (`04` §3.3) — once a second reservation exists
on a vehicle, rolling back requires removing it first. Run it in a release with no other schema change.

**This is the phase where `BD-001` and `BD-010` must be answered.** Both change what is built, not how.

---

## Phase 3 — Deal conversion, linking and refunds

**Objective.** The wife-reserves-husband-buys case, and money returned with evidence.

| Deliverable | Requirements | Depends on |
|---|---|---|
| `reserved_customer_id` / `deposit_payer_id` / `purchasing_customer_id` | FR-RSV-049, FR-RSV-050 | Phase 2 |
| Link reservation to a deal | FR-RSV-051, FR-RSV-053 | above |
| Transfer with approval and shift history | FR-RSV-052, FR-RSV-054, FR-RSV-056 | `BD-002` |
| Base price snapshot and server-side price | FR-RSV-031…034 | — |
| Refund assessment on sale | FR-RSV-065, FR-RSV-072 | Phase 2 |
| Refund approval, submission, confirmation | FR-RSV-066…071 | `BD-004`, `BD-008` |
| Refund reconciliation worklist | FR-RSV-069 | provider `fetch` |
| Customer and vehicle history projections | FR-RSV-073…077 | all above |

**Exit criteria.** Wife reserves and pays; husband purchases; the reservation is linked; the wife's deposit
is refunded to her on approval with a provider reference; every step appears in both histories.

**Risks.** `BD-004` (eligibility) is unresolved and blocks the refund assessment logic. Until it is answered,
the implementation can only build the *mechanism* (`PENDING_ASSESSMENT` with a human decision), not the rule.

---

## Phase 4 — Reporting, analytics and operational improvement

**Objective.** Make the new data answer business questions.

| Deliverable | Notes |
|---|---|
| Deposit reconciliation report | Settled, pending, failed, refunded by period |
| Refund ageing | Target time from sale to refund confirmed |
| Duplicate-customer report | Weekly list for admin action |
| Reservation conversion | Primary versus secondary conversion rate |
| Price-change effect | Delta versus days-to-sale, by vehicle |
| Channel attribution | Sale attributed to the lead and source |
| Lead-routing fairness | Distribution and conversion by representative |

---

## Dependencies

```mermaid
flowchart LR
    P1["Phase 1<br/>identity and visibility"] --> P2["Phase 2<br/>reservations and deposits"]
    P2 --> P3["Phase 3<br/>linking, deals, refunds"]
    P3 --> P4["Phase 4<br/>reporting"]
    BD1["BD-001<br/>secondaries"] -.-> P2
    BD10["BD-010<br/>secondary deposits"] -.-> P2
    BD2["BD-002<br/>transfer approval"] -.-> P3
    BD4["BD-004<br/>refund eligibility"] -.-> P3
    BD8["BD-008<br/>auto or approve"] -.-> P3
    PROV["Provider account<br/>and credentials"] -.-> P2
```

## Technical risks

| Risk | Phase | Mitigation |
|---|---|---|
| Index migration is one-way once secondaries exist | 2 | Separate release; no other schema change; documented rollback precondition |
| Provider account not available in time | 2 | Port and stub first; deposit collection can ship `PENDING` with manual settlement |
| Duplicate detection too slow at volume | 1 | Normalised indexed column, not a scan; measured against `NFR-001` before merge |
| Legacy customer data creates duplicate noise | 1 | Reporting, not blocking; staff resolve with the modal |
| Refund eligibility rule arrives late | 3 | Build `PENDING_ASSESSMENT` path first so the mechanism ships without the rule |

## Recommended delivery order

1. **Answer `BD-001`, `BD-004`, `BD-008`, `BD-010`** before Phase 2 starts. Each changes the build, not the
   polish.
2. Phase 1 end to end, including the negative tests, before touching reservations.
3. Phase 2 in its own release — the index change must not share a release with anything else.
4. Phase 3 behind `BD-002` and `BD-004`.
5. Phase 4 after two weeks of real deposits, so the reports describe real behaviour.
