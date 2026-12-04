# Module Configuration

> **Owner:** Technical Architecture
> **Canonical artefacts:** module catalogue, entitlement model, resolution rule, sharing patterns
> **Status:** Proposed — awaiting client approval. **Corrected 2026-12-04:** site-level module
> configuration was removed at the client's direction.
> **Related:** [ADR-047/048](../engineering/DECISIONS.md) · [MULTI_TENANCY](./MULTI_TENANCY.md) · [SITES_AND_OPERATIONS](./SITES_AND_OPERATIONS.md) · [ADR-039](../engineering/DECISIONS.md) · [ADR-042](../engineering/DECISIONS.md)

---

## 0. Correction: modules are not configured per site

> *"site wise module will not be configured, all modules will be present for all sites but restrictions will
> be applied based upon the user role and permission."*

The earlier draft proposed **three** levels of enablement — catalogue, tenant entitlement, site enablement.
There are now **two**, and site-specific module access is governed entirely by **role and permission**.

| Was | Is now |
|---|---|
| Platform catalogue → tenant entitlement → **site enablement** → user permission | Platform catalogue → tenant entitlement → **user permission** |
| `site_modules` table | **Removed** — not created |
| A site could not offer Workshop | A site offers it, but only users holding workshop capabilities can reach it |

**Why this is better, not just simpler:**

1. **One fewer concept to keep correct.** Site-level enablement is a second place to go wrong, and a
   misconfigured site produces a support call that looks like a bug.
2. **Fewer tables and fewer joins** on every capability check.
3. **The restriction lands where it is actually enforceable** — on the actor, not on an attribute of the
   place. A permission check is already mandatory on every endpoint (`AGENTS.md` §6.1); a site-module check
   would have been an *additional* gate that could be forgotten.
4. **It matches how staff actually move.** A technician who covers two sites carries their capabilities
   with them rather than needing the module enabled at each destination.

## 1. The resolution rule

```
effective capability = platform offers ∧ tenant entitled ∧ user permitted
```

| Level | Question answered | Who sets it |
|---|---|---|
| **Catalogue** | Does the platform offer a Workshop module? | Platform owner |
| **Entitlement** | Has Cargem subscribed to Workshop? | Platform owner / tenant admin per contract |
| **Permission** | May this technician complete an MPI? | Dealership admin via privilege sets (ADR-042, ADR-048) |

| ID | Rule |
|---|---|
| MOD-R-1 | A feature is reachable only when **all three** levels allow it. |
| MOD-R-2 | **Entitlement is not permission.** Being entitled to a module grants nobody access; access comes only from a privilege set. |
| MOD-R-3 | **Site never gates a module.** A site's type may change defaults and reporting, but it never removes a module. |
| MOD-R-4 | Module availability is resolved from data at request time, never compiled in and never branched on a site name. |
| MOD-R-5 | A module absent at either level is absent from the API **and** the menu — the endpoint refuses, it does not merely hide. |
| MOD-R-6 | The resolved set is returned by `/me`, so the client renders what is available rather than guessing. |
| MOD-R-7 | Changing entitlement or a grant takes effect without a deploy. |

## 2. What replaces site-level enablement

The brief's original example was: *"A site without an enabled workshop must not receive workshop
functionality in its operational interface."* That outcome is still achieved — by **permission**, not by
configuration.

| Requirement | Now achieved by |
|---|---|
| Rainham is sales-only | Rainham's staff hold no workshop capabilities; the module never renders for them |
| Canning Town does repairs | Canning Town's technicians hold workshop capabilities |
| A manager visiting another site | Carries their own capabilities, which is usually correct |
| Nobody at a site may run MPI | No privilege set used at that site grants `newin.mpi.complete` |

| ID | Rule |
|---|---|
| MOD-R-8 | Privilege sets are the mechanism for restricting module access per person. |
| MOD-R-9 | Where an entire site must not perform a function, the dealership uses a privilege set scoped to that site's staff, not a site flag. |
| MOD-R-10 | A user's site assignment (`user_sites`) still constrains **which records** they can act on; it does not constrain which modules exist. |

**Trade-off, recorded honestly:** with site-level enablement gone, a Rainham manager *could* be granted
workshop capabilities and would then see the module at Rainham. That is now a **permission decision by the
dealership**, not a structural impossibility. The client has accepted this in exchange for a simpler model —
and it is a reasonable trade, because the person who grants the capability is the person accountable for it.

## 3. The module catalogue

| Module | Sharing pattern across sites | Depends on |
|---|---|---|
| `inventory` | Fully shared | — |
| `logistics` | Fully shared | `inventory` |
| `crm` | Partially shared | `customers` |
| `leads` | Partially shared | `crm` |
| `sales` | Partially shared | `inventory`, `customers` |
| `procurement` | Partially shared | `inventory`, `suppliers` |
| `finance` | Partially shared | `sales` |
| `accounts` | Partially shared | `finance` |
| `workshop` | Available at every site; reached only with workshop capabilities | `inventory` |
| `documents` | Fully shared | — |
| `ai` | Fully shared | `documents` |
| `hr` | Primarily central; per-site staff records allowed | `identity` |
| `payroll` | Central | `hr` |
| `reporting`, `dashboard` | Fully shared | — |
| `integration` | Fully shared | — |

**Note on Workshop and HR:** they remain the patterns the brief described — Workshop is reached by
capability rather than by site flag; HR stays primarily central with optional site-level staff records for
temporary or hourly staff. Neither is enabled or disabled per site.

| ID | Rule |
|---|---|
| MOD-R-11 | A module declares its dependencies; enabling a module without its dependency is refused with a clear error. |
| MOD-R-12 | Enabling a dependent module does **not** silently enable its dependency; the admin is told and must confirm. |
| MOD-R-13 | The catalogue is platform-managed. Tenants choose from it; they cannot invent modules. |

## 4. The sharing patterns, restated

### 4.1 Fully shared — Inventory, Logistics

| ID | Rule |
|---|---|
| MOD-R-14 | One stock pool per dealership, one movement history. Site filtering is a **view**, never a separate pool. |
| MOD-R-15 | Cross-**tenant** inventory visibility is never available, at any permission level. |

### 4.2 Partially shared — CRM, Accounts

| ID | Rule |
|---|---|
| MOD-R-16 | A customer or lead may be associated with one or more sites. |
| MOD-R-17 | Cross-site visibility requires an explicit capability; the default is the user's own sites. |
| MOD-R-18 | Financial activity is attributed to a site for reporting and to a legal entity for ownership. |
| MOD-R-19 | Central finance consolidates across sites **within a tenant**; consolidation never crosses tenants. |

### 4.3 Capability-gated — Workshop, HR

| ID | Rule |
|---|---|
| MOD-R-20 | Workshop capabilities are granted per privilege set; a user without them sees no workshop routes, menus or API responses. |
| MOD-R-21 | Workshop **services** (MPI, health check, repairs, valeting, bodywork) remain configurable per dealership as settings, not per site as enablement. |
| MOD-R-22 | A technician's workshop actions are valid only at their assigned sites (`user_sites`), even though the module exists everywhere. |
| MOD-R-23 | HR is dealership-wide by default; per-site staff records are available for temporary, hourly or contract staff without any site-level module flag. |

`MOD-R-22` is the important one: the module is no longer site-gated, but the **record** still is. A technician
assigned to Canning Town cannot complete an MPI on a Rainham car unless they are also assigned to Rainham.

## 5. Configuration inheritance — settings only

| ID | Rule |
|---|---|
| MOD-R-24 | **Settings** resolve platform → tenant → site, with the most specific winning. **Modules** do not inherit, because they are not per site. |
| MOD-R-25 | A setting can be marked **tenant-locked**, preventing a site from overriding it — used for policy such as the VAT rate or the booking hold. |
| MOD-R-26 | New sites require no module configuration at all; they work immediately, constrained only by their users' permissions. |

`MOD-R-26` is the practical benefit of the change: adding a fifth site is now a data entry, with nothing to
enable.

## 6. Relationship to the existing privilege model

| Check | Question | Source |
|---|---|---|
| Module reachable? | Offered ∧ entitled | this document |
| User permitted? | Does the actor's privilege set grant the capability? | `ADR-042`, `ADR-048` |
| Site in scope? | Is the actor assigned to the record's site, where site scoping applies? | `user_sites` |
| Field visible? | Does the actor hold the field-gating capability? | `SECURITY_DESIGN` §4.5 |

All four must pass. The third is the replacement for site-level module enablement, and it operates on
**records**, not on modules.

## 7. Open questions

| ID | Question |
|---|---|
| `OD-MOD-1` | Which modules does Cargem subscribe to now, and which are future? |
| `OD-MOD-3` | Should workshop capabilities be granted per privilege set only, or should a "site type" provide a suggested default set when a new site is created? |
| `OD-SITE-3` | Which sites will have staff holding workshop capabilities at launch? |
| `OD-SITE-4` | Does Cargem want per-site HR records for temporary staff, or purely central today? |
