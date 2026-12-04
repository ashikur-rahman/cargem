# Document 10 — Requirement Traceability Matrix

> Every business requirement maps to a functional requirement, a technical realisation and a test case.
> `doc-lint` fails if an `FR-*` in the requirements catalogue has no story, but this matrix covers the
> `crm-reservation` package specifically and is checked by review rather than by the linter.

---

## BR → FR → DB/API → TC

| BR | FR | DB | API | TC |
|---|---|---|---|---|
| BR-001 internal customer ID | FR-RSV-001 | `customers.public_id` (EXISTING) | — | TC-001 |
| BR-002 multiple contacts | FR-RSV-002…005, 008 | DB-001, DB-002 | API-001…003, API-006 | TC-010…015 |
| BR-003 linkable individuals | FR-RSV-005 | DB-002 | API-006 | TC-014, TC-015 |
| BR-004 duplicate detection | FR-RSV-010…014 | DB-001, DB-020 | API-004 | TC-001…005, TC-009 |
| BR-005 many leads per customer | FR-RSV-016, FR-RSV-017 | `leads.customer_id` | — | TC-016, TC-017 |
| BR-006 no inflated enquiry counts | FR-RSV-018, FR-RSV-021 | — | — | TC-016, TC-020 |
| BR-007 New In excluded from sales | FR-RSV-023, FR-RSV-024 | EXISTING | — | TC-021, TC-022 |
| BR-008 price controlled by marketing | FR-RSV-028, FR-RSV-029 | `price_history` | — | TC-023, TC-024 |
| BR-009 reservation record | FR-RSV-035…037 | `vehicle_reservations` | API-007 | TC-030, TC-037 |
| BR-010 one service, four entry points | FR-RSV-036, FR-RSV-037 | — | API-007 | TC-037 |
| BR-011 multiple reservations | FR-RSV-043…045 | DB-023 | API-009 | TC-033, TC-034 |
| BR-012 one primary holder | FR-RSV-043 | DB-023 | — | TC-033, TC-065 |
| BR-013 reserver vs purchaser vs payer | FR-RSV-049, FR-RSV-050 | `04` §3.2 | API-010, API-011 | TC-039…TC-045 |
| BR-014 link without ownership change | FR-RSV-051, FR-RSV-053 | DB-004 | API-010 | TC-040, TC-041 |
| BR-015 transfer with permission | FR-RSV-052, FR-RSV-056 | DB-004 | API-011 | TC-042, TC-043 |
| BR-016 deposit reference and payer | FR-RSV-058, FR-RSV-059 | DB-003 | API-013 | TC-047 |
| BR-017 payments never altered | FR-RSV-060, FR-RSV-084 | DB-024 | — | TC-048 |
| BR-018 assessment on sale | FR-RSV-046, FR-RSV-065 | DB-005 | API-009 | TC-049 |
| BR-019 confirmation required | FR-RSV-068 | DB-005 | API-016, API-017 | TC-050, TC-052 |
| BR-020 failures stay visible | FR-RSV-069 | DB-005 | API-017 | TC-051, TC-052 |
| BR-021 history both directions | FR-RSV-073…077 | — | API-018 | TC-058…TC-060 |
| BR-022 permissions and audit | FR-RSV-078…084 | — | — | TC-042, TC-061…TC-064 |
| BR-023 reservation takes £99, viewing none | FR-RSV-041 | DB-003 | API-007, API-013 | TC-030, TC-031 |
| BR-024 AI advisory only | `FR-CRM-012` (EXISTING) | — | — | (existing suite) |
| BR-025 actual conversation only | `FR-CRM-011` (EXISTING) | `lead_messages` | — | (existing suite) |

## FR → TC completeness

| FR range | Test cases |
|---|---|
| FR-RSV-001…009 | TC-001…TC-015 |
| FR-RSV-010…015 | TC-001…TC-009 |
| FR-RSV-016…022 | TC-016…TC-020 |
| FR-RSV-023…027 | TC-021, TC-022, TC-027…TC-029 |
| FR-RSV-028…034 | TC-023…TC-026 |
| FR-RSV-035…042 | TC-030…TC-038 |
| FR-RSV-043…048 | TC-033…TC-036, TC-065 |
| FR-RSV-049…057 | TC-039…TC-046 |
| FR-RSV-058…064 | TC-047, TC-048, TC-054, TC-055 |
| FR-RSV-065…072 | TC-049…TC-053, TC-056, TC-057 |
| FR-RSV-073…077 | TC-058…TC-060 |
| FR-RSV-078…084 | TC-042, TC-048, TC-061…TC-064 |

## Status marker summary

| Marker | Count | Areas |
|---|---|---|
| **EXISTING** | 21 | customer ID, leads, vehicle statuses, readiness gate, reservation core, price history, audit |
| **EXISTING – ENHANCEMENT** | 12 | customer profile tabs, deposit column, reservation fields, deal line model, history views |
| **NEW** | 51 | contacts, relations, merge, duplicate detection, secondary reservations, payments, refunds, shifts, history projections |
| **BUSINESS DECISION REQUIRED** | 10 | the `BD-*` register |

## What is NOT traceable, and why

| Item | Reason |
|---|---|
| Retail Rating, Initial Price Position, Days @ USL semantics | Visible in the captures, never explained by the client. Recorded in `M-CRM` §10 as open; **not invented here**. |
| Finance-partner submission process | Out of scope of this package; belongs to `finance`. |
| PPC list behaviour | Same as above. |

These are stated so a reviewer can see the boundary of what this package can be held to.
