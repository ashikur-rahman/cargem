# Architecture Alignment — Audit, Traceability and Change Register

> **Owner:** Technical Lead
> **Canonical artefacts:** the audit of existing assumptions, the change register, the preservation matrix, the impact assessment
> **Status:** Proposed — awaiting client approval. **Documents only; no code, no migration.**
> **Basis:** the multi-tenant / multi-site business architecture supplied by the client (2026-12-04)
> **Related:** [MULTI_TENANCY](../architecture/MULTI_TENANCY.md) · [SITES_AND_OPERATIONS](../architecture/SITES_AND_OPERATIONS.md) · [MODULE_CONFIGURATION](../architecture/MODULE_CONFIGURATION.md) · [LEGAL_ENTITY_AND_FINANCE](../architecture/LEGAL_ENTITY_AND_FINANCE.md)

---

## 1. What this alignment is, and is not

**Is:** an extension of an existing, substantial design. Every requirement, workflow, business rule and
module specification already written is **preserved**. The new architecture adds an organisational and
commercial layer on top.

**Is not:** a rebuild, a simplification, or a reason to remove any feature. Nothing in this document
deletes a requirement.

| Measure | Before | After the association |
|---|---|---|
| ADRs | 44 | 44 + **7 proposed** (`ADR-045…051`) |
| Functional requirements | 186 | 186 + `FR-TEN-*`, `FR-SITE-*`, `FR-PLAT-*` (additive) |
| Module specs | 4 (243 rules) | 4, **all rules intact** |
| Entities | ~35 tables | ~35 + **11 new**, ~16 extended |
| Parity rows | 109 | 109 + platform/site/transfer rows |
| Milestones | MS-R0…R7 | MS-R0…R7 **+ MS-R8**, with MS-R1 expanded |

## 2. The audit — assumptions that conflict

| # | Location | Assumption | Verdict |
|---|---|---|---|
| 1 | `ADR-010` | "No row-level data scoping… single-site dealership has no need to hide stock" | **Supersede** — tenancy makes scoping mandatory |
| 2 | `ASM-001` | "Cargem trades in the UK, GBP only, **single site**" | **Amend** |
| 3 | `OD-007` | "Single site", overdue since "Before MS-2" | **Close** — answered by this brief |
| 4 | `AGENTS.md` §1 | "single site, GBP only" | **Amend** |
| 5 | `PRODUCT_REQUIREMENTS` `NG4` | Multi-site / branch separation is a non-goal | **Remove from non-goals** |
| 6 | `SECURITY_DESIGN` §4.1 | No row-level scoping "matches a single-site dealership" | **Amend** |
| 7 | `SECURITY_DESIGN` `AR-02` | Accepted risk: no row-level scoping | **Withdraw** — no longer acceptable |
| 8 | `stock_locations` (`V12`) | Seeded `FORECOURT-A/B`, `WORKSHOP`, `OFFSITE` | **Extend** — these are yard areas, one level below a site |
| 9 | `SYSTEM_ARCHITECTURE` §1 | One deployable, one database, **one dealership** | **Extend** — stays one deployable, now multi-tenant |
| 10 | `MODULE_CONFIGURATION` draft | Site-level module enablement | **Corrected 2026-12-04** — modules are not site-configured |

**Note on #10:** my own earlier draft in this alignment introduced `site_modules` and a three-level model.
The client corrected it: **modules are present at every site; restrictions are applied by role and
permission.** The table is removed and the resolution rule is now three levels, not four. This is recorded
here rather than quietly edited, because it changed a proposal this session made.

## 3. What makes this affordable — the three delivered decisions

| Decision | Why it carries the weight |
|---|---|
| **ADR-039** metadata-driven module kit | The module catalogue and entitlements are **metadata**. The brief's "do not hardcode module availability" is satisfied by a mechanism already chosen. |
| **ADR-042** runtime privilege sets | Capabilities are metadata, grants are data. Tenant and site **scope** become another dimension of the grant — not a new security mechanism. |
| **ADR-040** field-level `change_log` | Cross-tenant configuration changes and support access are auditable with what is already built. |

**The honest position:** the expensive part of multi-tenancy is usually retrofitting identity and
authorisation. Here those are already metadata-driven, and only two feature areas have shipped. This is the
**cheapest moment** to add tenancy; after MS-R2 carries real vehicle data it becomes a different order of
problem.

## 4. Change register — decisions

| ID | Decision | Action | Supersedes |
|---|---|---|---|
| `ADR-045` | Shared schema + `tenant_id` + PostgreSQL RLS | **New** | `ADR-010` (row-scoping stance) |
| `ADR-046` | Platform → Tenant → Site → Location area hierarchy | **New** | — |
| `ADR-047` | Module catalogue + tenant entitlement; **no site-level module config** | **New** | — |
| `ADR-048` | Tenant- and site-scoped authorisation | **New** — extends `ADR-042` | — |
| `ADR-049` | Legal entity and financial ownership separate from operational site | **New** | — |
| `ADR-050` | Vehicle transfer is a first-class movement, never a duplicate | **New** — extends `M-LOGISTICS` | — |
| `ADR-051` | Platform support access explicit, time-boxed, audited, no standing access | **New** | — |

**Not re-decided, explicitly:** `ADR-001` (modular monolith), `ADR-002` (sessions), `ADR-005` (PostgreSQL +
Flyway), `ADR-008`→`ADR-030` (money and VAT), `ADR-026` (forward-only migrations), `ADR-039`, `ADR-042`,
`ADR-034` (AI governance), `ADR-041` (mobile contract).

**`OD-007` closed.** Multi-site is confirmed. `OD-PRIV-2` (record-level scoping) is **resolved in part**:
tenant isolation is mandatory, and site scoping applies where a capability requires it.

## 5. Preservation matrix — all 22 client-listed requirements

| # | Requirement | Status | Owning document |
|---|---|---|---|
| 1 | Due-In is the purchase entry point | **Preserved** | `M-DUE_IN` §1 |
| 2 | Vehicle identification and VRM lookup | **Preserved** | `DUE-R-13…18` |
| 3 | Lookup responses saved (20p reuse) | **Preserved** | `DUE-R-13…18` |
| 4 | Purchase invoice + OCR | **Preserved** | `DUE-R-19…23` |
| 5 | Seller and funder information | **Preserved** | `M-DUE_IN` §4.4, §5.2 |
| 6 | Purchase payment processing | **Preserved** | `DUE-R-5…8` |
| 7 | Atomic add-to-stock + invoice | **Preserved** | `DUE-R-7` |
| 8 | Default Valeting task | **Preserved** | `NEWIN-R-1` |
| 9 | New In status | **Preserved** | `M-NEW_IN` §1 |
| 10 | In Transit / Arrived | **Preserved** | `NEWIN-R-2`, `M-LOGISTICS` §3 |
| 11 | Arrival vs sale-ready dates | **Preserved** | `NEWIN-R-84…88` |
| 12 | Admin document entry + storage | **Preserved** | `NEWIN-R-54…61` |
| 13 | MPI deadline and workflow | **Preserved** | `NEWIN-R-25…29` |
| 14 | Health Check workflow | **Preserved** | `M-NEW_IN` §8.2 |
| 15 | Workshop tasks and repairs | **Preserved** | `NEWIN-R-62…83` |
| 16 | Parts ordering, returns, costs | **Preserved** | `NEWIN-R-71a…71f` |
| 17 | Preparation and valeting | **Preserved** | `M-NEW_IN` §8b.7 |
| 18 | Pricing and approval | **Preserved** | `M-NEW_IN` §6 |
| 19 | In Stock and availability | **Preserved** | `NEWIN-R-81…81d` |
| 20 | Sales invoice and handover | **Preserved** | `M-BOOKING`, `WORKFLOWS` TR-017…021 |
| 21 | Audit trails and accountability | **Preserved** | `ADR-040` |
| 22 | Reporting and analytics | **Preserved** | `dashboard`, `reporting` |

**Also preserved, discovered beyond the client's list:** booking with £99 and a 2-day hold; PX provisional
(STC) and final values; the purchase-to-arrival delivery metric; the MPI 48-working-hour rule; the
parts-arrival gate; the readiness override; the diary filter model; job-based logistics; the existing
logistics application as a parity target; and the full legacy parity matrix (109 rows).

## 6. Impact assessment, per module

| Module | Preserved | Change | DB | API | Perm | UI |
|---|---|---|---|---|---|---|
| Due-In | 49 rules | Tenant + site context | `tenant_id`, `site_id` | Scoped | Per tenant | Site shown |
| New In | 88 rules | Site context on arrival, MPI, workshop | `tenant_id`, `site_id` | Scoped | Workshop by capability | Unchanged |
| Logistics | 73 rules | Transfers as first-class | `vehicle_transfers` | Transfer endpoints | Site-scoped moves | Site switcher |
| Booking/PX | 33 rules | Site on booking, entity on PX | `tenant_id`, `site_id`, `legal_entity_id` | Scoped | Per site | Diary site filter |
| Workshop | Tasks, parts | Capability-gated, not site-gated | inherited | Refused without capability | Capability per set | Hidden without capability |
| HR | Employees, rota | Central with optional site records | `tenant_id`, `site_id?` | Scoped | Central vs site | Scope filter |
| CRM | Customers, leads | Site association; consolidated view | `tenant_id` | Scoped | Cross-site capability | Site filter |
| Accounts | Ledger, VAT | Entity + site attribution | `legal_entity_id` | Scoped | Finance per entity | Consolidation |
| Documents/AI | Storage, search | Tenant-scoped keys and retrieval | `tenant_id` | Scoped | Per tenant | — |
| Integrations | Gateway, outbox | Per-tenant credentials | `tenant_id` | Scoped | Per tenant | Admin per tenant |

**No functional requirement is removed by any row of this table.**

## 7. Revised roadmap

| Milestone | Change |
|---|---|
| `MS-R0` | **Unchanged** — migration harness, legacy extraction |
| `MS-R1` | **Expanded** — module kit + privilege model **+ tenancy foundation + sites + module entitlements + authorisation scoping + isolation test suite** |
| `MS-R2` | Scope unchanged; inventory tables carry `tenant_id`/`site_id` from creation |
| `MS-R3` | Deal parity; legal entity and site on purchase and sale |
| `MS-R4` | CRM; site association and cross-site capability |
| `MS-R5` | Workshop; capability-gated; transfers |
| `MS-R6` | Integrations; per-tenant credentials |
| `MS-R7` | HR; central with optional site records; hardening |
| **`MS-R8`** | **New** — platform administration: tenant lifecycle, plans, entitlements, catalogue, support access |
| Cutover | **Unchanged** — parallel run, parity sign-off, switch |

**Sequencing judgement:** tenancy in MS-R1, not a separate milestone. Building MS-R2…R7 first and
retrofitting `tenant_id` afterwards is the expensive path, and it is exactly the path the ordering avoids.

## 8. Outstanding questions requiring client approval

| ID | Question | Blocks |
|---|---|---|
| `OD-TEN-1` | Is the DMS a product Cargem will sell, or an internal system that may be sold later? | Scope of MS-R8 |
| `OD-TEN-2` | Who operates the platform — Cargem or a separate company? | SaaS legal entity |
| `OD-TEN-3` | Is historical Cargem data migrated as tenant 1, or only open stock? | Migration design |
| `OD-SITE-1` | Do the four sites map to distinct cost centres? | Accounts granularity |
| `OD-SITE-2` | Can a vehicle be owned by one site and sold by another? | Purchase/sale ownership |
| `OD-SITE-3` | Which sites will have staff holding workshop capabilities? | Seed privilege sets |
| `OD-SITE-4` | Does Cargem want per-site HR records for temporary staff? | HR scope |
| `OD-SITE-5` | Above what value or for which routes does a transfer need approval? | Transfer rules |
| `OD-MOD-1` | Which modules does Cargem subscribe to now? | Entitlement seed |
| `OD-MOD-3` | Should a "site type" suggest a default privilege set when a site is created? | Onboarding convenience |
| `OD-SUP-1` | Under what conditions may platform support access tenant data? | Support policy |
| `OD-LEG-1` | Will future dealerships share Cargem's legal entity? | Entity↔tenant cardinality |

## 9. Approval gate

**Until this alignment is approved, no migration, schema change or code is written.** On approval the work
is documentation only, then a review, then implementation in the order of §7.

The three genuine reversals, stated plainly because they need a decision rather than a document:

1. **`ADR-010` said no row-level scoping.** Tenancy makes it mandatory. Superseding it reverses a
   deliberate earlier choice — that reversal is the point of `ADR-045`.
2. **`stock_locations` holds yard areas, not sites.** The four Cargem sites become a new level *above* them;
   the seeded rows are not wrong, they are one level too low.
3. **Site-level module configuration was proposed and then withdrawn.** Modules are present everywhere;
   access is decided by role and permission. This simplifies the model and shifts the control to the place it
   can actually be enforced.
