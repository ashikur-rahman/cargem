# Document 1 — Business Requirements Document (BRD)

> **Feature set:** Customer CRM, Lead Management, Inventory Integration, Vehicle Reservation, Deposit
> Management, Deal Conversion and Refund Management
> **Status:** Draft for business approval
> **Companions:** [FSD](./02-FSD.md) · [TSD](./03-TSD.md) · [Database](./04-DATABASE-DESIGN.md) · [Workflows](./05-WORKFLOWS.md) · [Test plan](./07-TEST-PLAN.md) · [Decisions](./09-BUSINESS-DECISIONS.md)

---

## 1. Executive summary

Cargem sells cars from four sites using a FileMaker Pro 12 system being replaced by this platform. The
replacement has specified purchase intake (Due-In), preparation (New In), movement between sites
(Logistics), booking and part exchange, and the sales channel (CRM).

Three problems remain unsolved by that specification, and they are the reason for this document:

1. **Customer identity is not stable.** A customer is currently identified by phone, email or name. Two
   salespeople can create two profiles for one person, or one profile for two people. The business cannot
   answer "everything we know about this customer" with confidence.
2. **A deposit creates no accountable record.** A reservation records an amount but the money is not
   accounted. When a second customer reserves the same car, there is no defensible way to say who is owed
   what, or by whom.
3. **Selling a car leaves deposits stranded.** When one reservation becomes a sale, the others must be
   cancelled and possibly refunded, and today there is no process that identifies, assesses, approves and
   evidences that refund.

This document defines the business requirements to close those three gaps while **preserving everything
already specified**.

## 2. Business background

Cargem operates four sites: **Rainham** (sales), **Beckton** (intake), **Canning Town** (workshop and
preparation) and **Thames** (overflow storage). Staff work in sales, marketing, buying, finance, workshop
and administration. The sales function is one manager, two controllers and five representatives.

A vehicle's journey is: purchased at auction or privately (**Due-In**) → promoted to stock → prepared
(**New In**: MPI, health check, repairs, valeting, pricing) → **In Stock** at Rainham → advertised →
enquired about → viewed → reserved → sold → delivered.

CRM begins at **In Stock**. This package specifies what happens from the first enquiry to the point where
money must be returned.

## 3. Business objectives

| ID | Objective | Measure |
|---|---|---|
| OBJ-1 | One customer record per legal person | Zero duplicate profiles created from a known phone or email |
| OBJ-2 | Every enquiry attributable to a customer and a channel | 100% of leads carry a customer ID and a source |
| OBJ-3 | No double-selling | At most one *primary* holder per vehicle at any instant |
| OBJ-4 | Every deposit traceable to a payer and a refund state | 100% of deposits have a transaction reference and an owner |
| OBJ-5 | Refunds evidenced, never assumed | No refund marked complete without provider confirmation |
| OBJ-6 | Retail price controlled by marketing alone | Zero price writes by sales roles |
| OBJ-7 | Complete history in both directions | Customer→vehicles and vehicle→customers reconcile exactly |

## 4. Existing operational problems

| ID | Problem | Consequence today |
|---|---|---|
| PRB-1 | Identity keyed on phone/email | Duplicate profiles; history split across records |
| PRB-2 | Duplicate leads from multiple salespeople | Reporting inflates enquiry volume; two reps chase one customer |
| PRB-3 | One profile used for a couple | Two legal persons merged; consent and refunds ambiguous |
| PRB-4 | Deposit recorded, not accounted | Disputes cannot be settled from the system |
| PRB-5 | No reservation ownership model | A wife's deposit against a husband's purchase is untracked |
| PRB-6 | Other reservations not systematically closed on sale | Deposits linger; customers chase; staff reconcile by memory |
| PRB-7 | Price changes unattributed | Margin erosion with no accountable actor |

## 5. Stakeholders

| Stakeholder | Interest | Influence |
|---|---|---|
| Director | Margin, control, audit | High |
| Sales Manager | Fair lead distribution, team performance | High |
| Sales Controllers (2) | Team assignment, no double-chasing | Medium |
| Sales Representatives (5) | Clear leads, ability to take a deposit | Medium |
| Marketing | Sole control of retail price and publication | High |
| Finance | Deposits reconciled, refunds evidenced | High |
| Buying Team | Sees funded stock return to Due-In | Medium |
| Administrator | Permissions, audit, support | Medium |
| Customer | Being recognised, being refunded correctly | — |

## 6. Functional requirements (business level)

| ID | Requirement | Priority |
|---|---|---|
| BR-001 | The system must hold a permanent internal **Customer ID** that does not depend on phone, email or postcode. | Must |
| BR-002 | A customer profile must support multiple emails, multiple phones, additional contact persons and relationship types. | Must |
| BR-003 | Two related legal individuals must be **linkable** without being merged into one identity. | Must |
| BR-004 | Duplicate detection must run on phone and email **as they are typed**, and must never silently create a second profile. | Must |
| BR-005 | A customer may hold many leads over time; each lead has its own ID and references the customer. | Must |
| BR-006 | The same customer approaching three salespeople must not be counted as three enquiries in reporting. | Must |
| BR-007 | Vehicles not yet prepared (New In) must not appear in normal sales stock selection. | Must |
| BR-008 | Only marketing may set or change the base retail price; every change is attributed and audited. | Must |
| BR-009 | A reservation must have its own ID and record the reserving customer, vehicle, lead, salesperson, date, status and deposit. | Must |
| BR-010 | A reservation may be created from the customer, lead, vehicle or deal workflow, all through one service. | Must |
| BR-011 | Multiple reservations may exist against one vehicle; the vehicle profile must show all of them. | Must |
| BR-012 | Exactly one reservation may be the **primary** holder of a vehicle at any instant. | Must |
| BR-013 | The system must distinguish **original reserving customer**, **actual purchasing customer** and **deposit payer**. | Must |
| BR-014 | A reservation may be **linked** to another customer's deal without changing its owner. | Must |
| BR-015 | A reservation's **ownership** may be **transferred** only with permission and audit. | Must |
| BR-016 | Every deposit must carry a unique transaction reference, a payer and a refund status. | Must |
| BR-017 | Payment records must never be deleted or overwritten. | Must |
| BR-018 | On sale, all other reservations on that vehicle must be identified and assessed for refund. | Must |
| BR-019 | A refund must not be marked successful on submission; provider confirmation is required. | Must |
| BR-020 | A failed refund must remain visible for reconciliation. | Must |
| BR-021 | Customer and vehicle profiles must each show the complete history, from both directions, without duplicating transactions. | Must |
| BR-022 | Sensitive operations must be permission-controlled and audited. | Must |
| BR-023 | A reservation takes the £99 deposit; a viewing appointment takes nothing. | Must |
| BR-024 | AI may summarise and score conversations but must never change a record. | Must |
| BR-025 | Only the actual conversation exchanged with the customer is stored. | Must |

## 7. Non-functional requirements

| ID | Requirement | Target |
|---|---|---|
| NFR-001 | Duplicate check latency on keystroke | ≤ 300 ms p95 at 250k customers |
| NFR-002 | Reservation creation, end to end | ≤ 800 ms p95 |
| NFR-003 | Customer history first page | ≤ 500 ms p95 |
| NFR-004 | Refund submission is idempotent | Repeated submission produces one provider transaction |
| NFR-005 | Every sensitive action is auditable | 100%, within the same transaction as the change |
| NFR-006 | Tenant isolation | No cross-tenant read or write, proven by test |
| NFR-007 | Availability of reservation and refund endpoints | No planned downtime for price or deposit changes |
| NFR-008 | Money | `NUMERIC(12,2)`, serialised as a string, never floating point |

## 8. Business rules

| ID | Rule |
|---|---|
| BRL-001 | Identity is internal and permanent. Phone and email are **identifiers of** a customer, never the key. |
| BRL-002 | Related individuals are **linked**, never merged. Merging two legal persons is a data-protection error, not a convenience. |
| BRL-003 | A match on phone or email **warns and offers the existing profile**; it does not block a legitimate new enquiry. |
| BRL-004 | Where identity is uncertain, staff must verify. The system never auto-merges. |
| BRL-005 | A lead is an enquiry, not a customer. One customer may have many leads. |
| BRL-006 | Reporting counts **customers**, not leads, when stating enquiry volume. |
| BRL-007 | Only a vehicle in `READY_FOR_SALE` or `PUBLISHED` may be reserved. |
| BRL-008 | Only one reservation per vehicle may be `PRIMARY`/`ACTIVE`; others must be `SECONDARY`. |
| BRL-009 | A price change is a record, not an edit: old value, new value, actor, timestamp. |
| BRL-010 | A deposit is owned by its **payer** until a refund or a documented transfer resolves it. |
| BRL-011 | Linking a reservation to another customer's deal does **not** move the money. |
| BRL-012 | Transferring a reservation is an ownership change, not a link, and needs approval. |
| BRL-013 | Selling a vehicle never deletes another customer's reservation or deposit. |
| BRL-014 | A refund is complete only on provider confirmation. |

## 9. Scope

**In scope:** customer identity and contacts, duplicate detection, lead management, inventory status
visibility, retail price control, reservations (including multiple per vehicle), deposits, reservation
linking and transfer, refund assessment and processing, customer and vehicle history, permissions and audit.

**Out of scope:** payroll; the mobile app itself; the public customer portal; accounting double-entry; the
payments provider's own reconciliation UI; part-exchange valuation (specified separately in `M-BOOKING`);
logistics and workshop execution (specified separately).

## 10. Assumptions

| ID | Assumption | If wrong |
|---|---|---|
| ASM-1 | One payments provider handles card and bank deposits behind one adapter | Two adapters and a provider-choice field are needed |
| ASM-2 | Deposits are taken in GBP only | Currency handling must be added |
| ASM-3 | A customer profile may hold many leads, and a lead belongs to one customer | Lead-per-contact modelling changes |
| ASM-4 | Marketing is a distinct role from Sales | Price control must be re-specified |
| ASM-5 | The existing reservation lifecycle is reused, not replaced | A parallel status machine would be introduced — explicitly forbidden |
| ASM-6 | Refunds are made to the original payer unless explicitly reassigned | Every refund needs a decision |

## 11. Risks

| ID | Risk | Impact | Mitigation |
|---|---|---|---|
| RSK-1 | Multiple reservations cause double-selling | Severe — two customers promised one car | One *primary* holder only; `409` names the existing holder |
| RSK-2 | Duplicate customers persist because staff ignore the warning | High — history stays split | Warn on keystroke, show matched field and prior activity; report duplicates weekly |
| RSK-3 | Refund paid twice on retry | High — money lost | Idempotency key per refund; provider reference stored |
| RSK-4 | Deposit ownership disputed | Medium — complaint | Record payer separately from reserving customer from day one |
| RSK-5 | Price changed by a sales role | Medium — margin loss | Capability-gated write, attributed history, no override |
| RSK-6 | Reservation status fetches invent new names | Medium — two vocabularies | Status mapping table; new names only where no existing equivalent |
| RSK-7 | Refund integration unavailable at cutover | Medium — manual backlog | Refunds queue and retry; never auto-marked complete |

## 12. Decisions requiring business approval

Nine are recorded in [09-BUSINESS-DECISIONS](./09-BUSINESS-DECISIONS.md). The four that block build:

| ID | Question |
|---|---|
| `BD-001` | Are multiple deposits on one vehicle permitted in all cases, or only with manager approval? |
| `BD-002` | Does transferring a reservation require manager approval? |
| `BD-003` | Who legally owns a deposit when a different person buys the car? |
| `BD-004` | Which cancellation conditions make a deposit refundable? |
