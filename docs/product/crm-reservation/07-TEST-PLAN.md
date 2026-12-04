# Document 7 — Test Plan

> **Companions:** [FSD](./02-FSD.md) · [Database](./04-DATABASE-DESIGN.md) · [TESTING_STRATEGY](../../engineering/TESTING_STRATEGY.md)
> **Priority:** P1 release-blocking · P2 must before cutover · P3 could follow.
> **Status:** all cases are `Not run` — no code exists for these features yet.

Every case is designed to be run as an integration test against Testcontainers Postgres, with the provider
stubbed behind `PaymentProviderPort`. Cases that assert refusal are as important as those that assert
success, and most defects in this area are failures to refuse.

---

## 1. Duplicate customer

| ID | Scenario | Preconditions | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|---|
| TC-001 | Existing customer re-enters the same phone | CUS-098 exists with 07700 900123 | Type that number on New Customer | Duplicate modal names **phone** and CUS-098; no second profile until a choice is made | P1 | Not run |
| TC-002 | Additional email belongs to another customer | CUS-098 has `s.hall@x.com` | Add that email to CUS-200 | Modal names **email** and CUS-098 | P1 | Not run |
| TC-003 | Phone formatting differences | CUS-098 has `07700 900123` | Type `07700900123` | Still matched — comparison is on digits | P1 | Not run |
| TC-004 | Email case differences | Stored `S.Hall@X.com` | Type `s.hall@x.com` | Still matched | P1 | Not run |
| TC-005 | Name match alone | CUS-098 "Sarah Hall" | Type "Sarah Hall", new phone and email | **No** duplicate claim; new profile allowed | P1 | Not run |
| TC-006 | Create anyway | Duplicate modal shown | Choose "Create new anyway" with reason | Second profile exists; reason recorded in audit | P2 | Not run |
| TC-007 | Merge two profiles | Two profiles, one lead each | Admin merges | One surviving profile; both leads present; merged ID still resolvable | P1 | Not run |
| TC-008 | Merge hidden from salesperson | No `crm.customer.merge` | Attempt `POST /customers/{id}/merge` | `403`, audited | P1 | Not run |
| TC-009 | Historical contact still matches | Old phone superseded 2 years ago | Type the old number | Matched, labelled "previous contact" | P2 | Not run |

## 2. Multiple contacts

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-010 | Add a second phone | Add Another (+) | Two phones; one primary; form not submitted | P1 | Not run |
| TC-011 | Promote second phone to primary | Set primary | Previous primary demoted in the same transaction; exactly one primary | P1 | Not run |
| TC-012 | Duplicate value on the same customer | Add the same number twice | `409 CONTACT_EXISTS` | P1 | Not run |
| TC-013 | Remove the only phone | Delete last phone | Refused | P2 | Not run |
| TC-014 | Linked spouse | Link husband to wife as spouse | Two customer records, two rows in relations, reciprocal | P1 | Not run |
| TC-015 | Related persons stay separate | Complete scenario above | Each retains its own leads, deals and consent | **P1** | Not run |

## 3. Leads and multiple salespeople

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-016 | Same customer, three salespeople | Three reps each create a lead | Three leads, **one** customer; enquiry count reports 1 customer | P1 | Not run |
| TC-017 | New enquiry for another vehicle | Existing customer, different car | New lead, same customer | P1 | Not run |
| TC-018 | Repeat enquiry same vehicle | Existing open lead | Warning; reopen or second lead with reason | P2 | Not run |
| TC-019 | Lead without a customer | Intake missing identity | Held unmatched, never a customerless permanent lead | P2 | Not run |
| TC-020 | Reporting counts customers | Three leads one customer | Enquiry metric = 1; workload metric = 3 | P1 | Not run |

## 4. Inventory visibility and price

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-021 | New In excluded from picker | Vehicle in New In | Search stock | Absent from results | P1 | Not run |
| TC-022 | Direct request for New In | `POST /reservations` with that vehicle | `409 VEHICLE_NOT_SELLABLE` naming New In | P1 | Not run |
| TC-023 | Marketing changes price | Marketing role | Change price | Recorded with old, new, delta, actor, timestamp | P1 | Not run |
| TC-024 | Salesperson changes price | Sales role | Attempt the change | `403`, audited as `PRICE_CHANGE_REFUSED` | P1 | Not run |
| TC-025 | Salesperson crafts a base price in the deal | Sales role | `POST /sales` with an extra `basePrice` | Field ignored or rejected; server uses the vehicle price | **P1** | Not run |
| TC-026 | Marketing change does not alter an open quote | Quote raised, price changed | Reopen the quote | Quote shows its snapshot | P1 | Not run |
| TC-027 | Publication requires readiness | Ready car, no advertising date | Publish | Refused | P1 | Not run |
| TC-028 | Publication after readiness plus date | Both set | Publish | `PUBLISHED` | P1 | Not run |
| TC-029 | Override path is attributed | Override used | Publish | Publishes, marked overridden, approver and reason recorded | P1 | Not run |

## 5. Reservations

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-030 | Reserve with deposit | Sellable car | Reserve, pay £99 | Reservation ACTIVE PRIMARY; deposit SETTLED with reference | P1 | Not run |
| TC-031 | Viewing takes no deposit | Viewing kind | Create | No payment row; vehicle not reserved | P1 | Not run |
| TC-032 | Several viewings on one car | Three viewings | Create all | All succeed; car stays sellable | P1 | Not run |
| TC-033 | Concurrent primary reservations | Two requests at once | Fire simultaneously | One PRIMARY, one `409` naming the holder | **P1** | Not run |
| TC-034 | Secondary reservation | Primary exists, `allowSecondary` | Create | SECONDARY created; **vehicle status unchanged** | P1 | Not run |
| TC-035 | Secondary without acknowledgement | `allowSecondary = false` | Create | `409` naming the primary holder | P1 | Not run |
| TC-036 | Secondary expiry does not release the car | Primary active, secondary expires | Run the expiry job | Secondary `EXPIRED`; vehicle still `RESERVED` | **P1** | Not run |
| TC-037 | Four entry points share validation | Create from each screen | Attempt all four | Identical rules, identical errors | P1 | Not run |
| TC-038 | Duplicate reservation same customer same car | Second attempt | Create | Refused, offers the existing reservation | P2 | Not run |

## 6. Family scenario — link and transfer

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-039 | Wife reserves and pays | Wife creates RESERVATION, pays | Owner wife, payer wife | P1 | Not run |
| TC-040 | Husband buys, link | Husband's profile; link reservation to his sale | Owner **wife**, payer **wife**, purchaser **husband** | **P1** | Not run |
| TC-041 | Link moves no money | After TC-040 | Inspect payment rows | No new transaction; no change to the deposit | **P1** | Not run |
| TC-042 | Transfer requires permission | Salesperson | `POST /transfer` | `403`, audited | P1 | Not run |
| TC-043 | Transfer by manager | Manager with approval | Transfer | Owner husband; payer still wife; shift row with reason and approver | P1 | Not run |
| TC-044 | Transfer preserves history | After TC-043 | Open reservation | Original reserver and original payment still visible | P1 | Not run |
| TC-045 | Refund goes to the payer | Wife paid, husband purchased | Refund assessed | Recipient is the **wife** | **P1** | Not run |
| TC-046 | Second link refused | Already linked to sale A | Link to sale B | `409`, unlink first | P2 | Not run |

## 7. Deposits and refunds

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-047 | Deposit has a unique reference | Record two deposits | Read references | Both unique | P1 | Not run |
| TC-048 | Payment row cannot be edited | Any role, including admin | Attempt update | Refused at the database grant | **P1** | Not run |
| TC-049 | Refund on sale of the vehicle | Primary sold, secondary active | Complete the sale | Secondary listed with an assessment; **no automatic refund** | P1 | Not run |
| TC-050 | Refund success | Approved refund | Submit; provider confirms | `CONFIRMED`; provider reference stored; reservation closed | P1 | Not run |
| TC-051 | Refund failure | Provider rejects | Submit | `FAILED` with reason; remains in the worklist | P1 | Not run |
| TC-052 | Refund timeout | Provider times out | Submit | Stays `SUBMITTED`; reconcile resolves it | P1 | Not run |
| TC-053 | Duplicate submission | Submit twice quickly | Submit twice | One provider transaction; idempotency key identical on retry | **P1** | Not run |
| TC-054 | Partial refund | £99 deposit, £50 refunded | Refund partially | Deposit retains a balance; totals correct | P2 | Not run |
| TC-055 | Refund exceeds deposit | £99 deposit | Attempt £150 | Refused | P1 | Not run |
| TC-056 | Not-eligible deposit | Policy excludes | Assess | `NOT_ELIGIBLE` with reason; no refund task | P2 | Not run |
| TC-057 | Refund without approval | Skip approval | Submit | Refused | P1 | Not run |

## 8. History consistency

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-058 | Both directions agree | Wife reserved, husband bought | Open customer and vehicle histories | Every reservation appears in both; counts identical | **P1** | Not run |
| TC-059 | Non-purchaser still appears | After TC-058 | Vehicle history | Wife shown as original reserver | P1 | Not run |
| TC-060 | No duplicated history rows | Any scenario | Compare sources | Histories are projections; no copies | P2 | Not run |

## 9. Security and isolation

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-061 | Tenant isolation | Two tenants with customers | Cross-tenant read and write | Refused; RLS enforced | **P1** | Not run |
| TC-062 | Contact values masked in audit | Add a contact | Read the audit row | Masked, not the full value | P1 | Not run |
| TC-063 | Field gating on deposits | No `finance.deposit.view` | Fetch a reservation | Deposit fields **absent**, not null | P1 | Not run |
| TC-064 | Unannotated endpoint | New endpoint added | Build | Fails the unannotated-mutating check | P1 | Not run |

## 10. Concurrency

| ID | Scenario | Steps | Expected | Pri | Status |
|---|---|---|---|---|---|
| TC-065 | Two primaries on one vehicle | Fire two reserve commands | Simultaneous | Exactly one PRIMARY; other `409` | **P1** | Not run |
| TC-066 | Sale while a secondary is being created | Concurrent | Fire both | No lost update; lock order vehicle → reservation → sale honoured | P1 | Not run |
| TC-067 | Merge while a lead is created | Concurrent | Fire both | Lead lands on the survivor or is re-pointed; nothing orphaned | P2 | Not run |

## 11. Acceptance scenario coverage

The 18 scenarios required by the instruction map as follows.

| # | Scenario | Test |
|---|---|---|
| 1 | Existing customer re-enters the same phone | TC-001 |
| 2 | Existing customer adds an additional email | TC-002 |
| 3 | Wife and husband with linked contacts | TC-014, TC-015 |
| 4 | Customer changes phone and email | TC-009 |
| 5 | Same customer approaches three salespeople | TC-016, TC-020 |
| 6 | Existing customer enquires about another vehicle | TC-017 |
| 7 | Salesperson selects a New In vehicle | TC-021, TC-022 |
| 8 | Marketing changes the retail price | TC-023 |
| 9 | Salesperson attempts to change the base price | TC-024, TC-025 |
| 10 | Customer reserves and pays a deposit | TC-030 |
| 11 | Wife reserves, husband purchases | TC-039…TC-046 |
| 12 | Multiple customers reserve the same vehicle | TC-033, TC-034 |
| 13 | Vehicle sold to one of them | TC-049 |
| 14 | Other reservations reviewed for refund | TC-049, TC-056 |
| 15 | Refund successful | TC-050 |
| 16 | Refund fails | TC-051, TC-052 |
| 17 | Reservation linked to another deal | TC-040, TC-046 |
| 18 | Customer and vehicle histories consistent | TC-058, TC-059 |
