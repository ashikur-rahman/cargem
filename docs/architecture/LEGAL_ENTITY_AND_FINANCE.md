# Legal Entity and Financial Ownership

> **Owner:** Technical Architecture & Finance
> **Canonical artefacts:** legal-entity model, VAT registration, ownership vs location, consolidation
> **Status:** Proposed — awaiting client approval. One entity / one VAT for Cargem today.
> **Related:** [ADR-049](../engineering/DECISIONS.md) · [MULTI_TENANCY](./MULTI_TENANCY.md) · [SITES_AND_OPERATIONS](./SITES_AND_OPERATIONS.md) · [VAT_AND_MARGIN_MODEL](../product/VAT_AND_MARGIN_MODEL.md)

---

## 1. The distinction that must not be collapsed

> *"Financial ownership must be associated with the appropriate legal entity, while operational location is
> tracked separately."*

| Concept | Answers | Example |
|---|---|---|
| **Legal entity** | Who owns the asset, who invoices, who is liable for VAT | Hiltop Motors Ltd |
| **Site** | Where the car physically is and who is working on it | Beckton, Rainham |
| **VAT registration** | Which registration number appears on the invoice for this sale | GB123456789 |

A vehicle can be **owned** by entity A, **stored** at Beckton, **repaired** at Canning Town and **sold**
through Rainham. Four different answers to four different questions, about one car.

**Confirmed for Cargem today:** one legal entity, one VAT registration. The model supports more, but nothing
is over-engineered for a case that does not exist yet.

| ID | Rule |
|---|---|
| FIN-R-1 | Every purchase and every sale records the **owning legal entity**. |
| FIN-R-2 | Every purchase and sale also records the **operational site**, for reporting. |
| FIN-R-3 | A vehicle carries `owning_legal_entity_id`; moving it between sites never changes that. |
| FIN-R-4 | A VAT registration belongs to a legal entity, not to a site. A site may be associated with one registration for presentation, but the entity is authoritative. |
| FIN-R-5 | Consolidated reporting groups by legal entity first, then site. |
| FIN-R-6 | Cargem is seeded with one entity and one VAT registration; neither is hard-coded. |

## 2. Why `FIN-R-3` matters commercially

If a transfer between sites changed ownership, every inter-site move would become a **disposal and
acquisition between entities** — a taxable event, an accounting entry, and a reconciliation burden.

Keeping ownership and location separate is what allows a car to move four times before it is sold without
any accounting consequence. That is not a technical nicety; it is what makes the physical operation
possible.

## 3. Entity model

| Entity | Owner | Purpose |
|---|---|---|
| `legal_entities` | Tenant | Company name, registered number, address, active |
| `vat_registrations` | Legal entity | VAT number, scheme, effective dates, active |
| `sites` | Tenant | Operational location (see SITES_AND_OPERATIONS) |
| `vehicle_purchases.legal_entity_id` | — | Who bought it |
| `sales.legal_entity_id` | — | Who sold it |
| `sales.vat_registration_id` | — | Which registration the invoice uses |

| ID | Rule |
|---|---|
| FIN-R-7 | A VAT registration is effective-dated; a historical sale keeps the registration that applied when it was made. |
| FIN-R-8 | An entity cannot be deleted while any purchase, sale or vehicle references it. |
| FIN-R-9 | The margin/standard stock scheme stays a **vehicle** attribute, unchanged by entity or site. |

`FIN-R-9` is worth stating: the VAT scheme decision belongs to the car, not to the company or the location.
Overloading it would break the existing profit model, which is already verified against real records.

## 4. What changes for the existing accounts work

| Area | Before | After |
|---|---|---|
| Cost ledger | One per dealership | One per **tenant**; attribution by entity and site added |
| Purchase | No entity | `legal_entity_id`, site |
| Sale | No entity | `legal_entity_id`, `vat_registration_id`, site |
| Margin snapshot | Unchanged | Unchanged — the scheme stays on the vehicle |
| Reporting | Single view | Entity consolidation, site breakdown |
| Cashflow / overhead | Dealership-wide | Dealership-wide, optionally per site |

**Nothing is removed.** The existing ledger, VAT arithmetic and snapshot rules are untouched; they gain two
columns and a reporting dimension.

## 5. Multi-entity readiness without building it

The brief warns against *assuming* every site is a separate entity, and against assuming there is only one.
The resolution is asymmetric:

- **Build now:** the columns, the reference table and the reporting dimension.
- **Do not build now:** inter-entity transfers, entity-level ledgers, elimination entries for consolidation.
- **Record for later:** `OD-LEG-1` — will any future dealership share Cargem's entity, or is every tenant
  its own?

**Judgement:** the cost of adding `legal_entity_id` today is one column per financial table and a seed row.
The cost of adding it after thousands of purchases and sales exist is a backfill with an unknown correct
answer. That asymmetry is what justifies building the shape now and the behaviour later.

## 6. Open questions

| ID | Question |
|---|---|
| `OD-LEG-1` | Will any future dealership share Cargem's legal entity, or is every tenant its own? |
| `OD-SITE-1` | Do the four sites map to distinct cost centres for reporting? |
| `OD-SITE-2` | Can a vehicle be owned by one site and sold by another, or is ownership dealership-level? |
| `OD-VAT-2` | Confirm the VAT rate and reclaim treatment (still open from the VAT model) |
