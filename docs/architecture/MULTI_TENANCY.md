# Multi-Tenancy Architecture

> **Owner:** Technical Architecture
> **Canonical artefacts:** tenancy model, isolation strategy, RLS policy shape, support access
> **Status:** Proposed — awaiting client approval. No code or migration exists yet.
> **Related:** [ADR-045/046/051](../engineering/DECISIONS.md) · [SITES_AND_OPERATIONS](./SITES_AND_OPERATIONS.md) · [MODULE_CONFIGURATION](./MODULE_CONFIGURATION.md) · [SECURITY_DESIGN](./SECURITY_DESIGN.md) · [ARCHITECTURE_ALIGNMENT](../engineering/ARCHITECTURE_ALIGNMENT.md)

---

## 1. The three levels

```
Platform            the DMS itself — operated by the platform owner
   └── Tenant       a dealership (Cargem, Autobots, AutoMagic …)
          └── Site  a location within the dealership (Rainham, Beckton, Canning Town, Thames …)
                 └── Location area  a yard area within a site (Forecourt A, Workshop, …)
```

| Level | Owns | Cannot see |
|---|---|---|
| **Platform** | Dealership accounts, plans, module catalogue, platform settings, support grants | Tenant business data, without an active support grant |
| **Tenant** | Users, roles, sites, inventory, customers, finance, documents, settings | Any other tenant, at all |
| **Site** | Its staff, its operations, its local reporting | Other sites' local detail, except where the dealership grants cross-site access |

**Confirmed by the client (2026-12-04):** shared schema with `tenant_id` and PostgreSQL Row-Level Security;
one legal entity and one VAT registration for Cargem today; **one dealership per user**.

## 2. Why shared schema + RLS (ADR-045)

| Option | Verdict |
|---|---|
| **Shared schema, `tenant_id` + RLS** | **Chosen.** One migration path, one connection pool, straightforward consolidation for a group owner, and RLS provides defence in depth against an application bug. |
| Schema per tenant | Rejected for now: migrations must run per schema, and cross-tenant reporting becomes awkward. |
| Database per tenant | Rejected for now: strongest isolation but the highest operational cost for a 1–2 developer team running one VPS. |

**Reversal recorded:** `ADR-010` explicitly decided *against* row-level scoping, on the grounds that a
single-site dealership had no need to hide stock. Multi-tenancy makes scoping mandatory. `ADR-010` is
**superseded**, not edited — the reasoning it recorded was correct for the world it was written in.

**`AR-02`** ("accepted risk: no row-level data scoping") is **withdrawn**. It is no longer an accepted risk;
it is a defect.

## 3. Isolation strategy, by layer

| Layer | Control | Failure mode if absent |
|---|---|---|
| **Database** | `tenant_id NOT NULL` on every business table; RLS policy on each, keyed to a per-request session variable | One missing `WHERE` clause leaks a tenant's stock |
| **Application** | A mandatory tenant context resolved from the session before any repository call; the data layer refuses to build a query without one | A developer forgets; nothing catches it |
| **API** | Tenant derived from the authenticated principal only — **never** from a header, query parameter or body field | A client could ask for another tenant |
| **Files** | Storage key prefixed by tenant; download checks tenant **and** permission | A guessed key reads another tenant's V5C scan |
| **Jobs** | Scheduled work iterates tenants explicitly, each in its own context | A nightly job processes everyone's data under one tenant |
| **Integrations** | Credentials held per tenant; outbound calls carry tenant context for attribution and rate limiting | Tenant A's AutoTrader listing posts to Tenant B's account |
| **Exports and reports** | Filters applied in the query, never after fetching | A CSV contains another tenant's rows |
| **AI / document search** | Retrieval filtered by tenant before ranking | Semantic search returns another tenant's document |

### 3.1 The rule that makes it enforceable

> **No query may execute without a tenant scope.** The data layer refuses, rather than defaulting to
> "all tenants". A default of "all" is how these systems leak.

This is a **build-time enforced** rule, not a convention: a base repository that throws when the context is
absent, plus an ArchUnit-style test that fails if a new repository bypasses it.

**As built (`V22`, 2026-12-14, `ADR-096`).** The mechanism is Hibernate `@TenantId`, not a base repository: the
resolver supplies the principal's dealership to every query, find-by-id and insert of a scoped entity. With no
dealership it supplies `-1`, so reads match nothing and writes fail their foreign key — never "all". The build-time
check is `TenancyContractSchemaTest`, which fails if an entity on a table with `dealership_id` has neither
`@TenantId` nor a recorded reason for explicit scoping (`user_roles`, `audit_logs`). The database adds composite keys
that refuse a cross-dealership row whatever the application does. RLS is `V23`, approved 2026-12-28 and not built (`MD-22`).

### 3.2 The isolation test suite

For every tenant-scoped endpoint, a generated test proves **tenant A cannot reach tenant B's row** by:

1. **id** — a direct fetch of B's public id returns 404, not 403 (no existence leak);
2. **list** — B's rows are absent from A's list, count and pagination;
3. **search** — a keyword that matches B's data returns nothing;
4. **export** — a report run as A contains no B rows;
5. **file** — a download of B's stored file is refused;
6. **write** — an update or delete addressed to B's row changes nothing.

**This suite is a release gate.** Isolation claimed in this document is an intention; isolation proven by a
test per endpoint is a control. `TESTING_STRATEGY` gains it; `MVP_ACCEPTANCE_CHECKLIST` requires it.

**As built (`V22`):** `CrmDealershipIsolationTest` and `IdentityDealershipIsolationTest` cover id, list and write for
every CRM and user-administration endpoint, partner intake, recovery actions and sign-in admission. Search, export
and file cases arrive with the endpoints that have them.

## 4. RLS shape

Each business table gains a policy of the form:

```sql
-- conceptual, not yet written as a migration
CREATE POLICY tenant_isolation ON vehicles
  USING (tenant_id = current_setting('cargem.tenant_id')::BIGINT);
```

The session variable is set once per request inside the transaction, from the authenticated principal.
Notes that matter:

- The application role is **not** the table owner; RLS is bypassed for table owners unless `FORCE ROW LEVEL
  SECURITY` is set. It will be set, so a mistake in the application role does not silently read everything.
- Migrations and the platform maintenance role use a **separate role** that may bypass RLS, and that role is
  used only by Flyway and by platform administration — never by a request path.
- Partial unique indexes (for example one live sale per vehicle) become **tenant-scoped** unique indexes.

## 5. Platform administration and support access (ADR-051)

> *"The platform administrator must not automatically have unrestricted access to dealership financial or
> operational data."*

| Rule | Detail |
|---|---|
| No standing access | A platform administrator has **no** access to tenant business tables through the product UI |
| Explicit grant | Support access is a recorded grant: tenant, actor, reason, scope, expiry |
| Time-boxed | Default **60 minutes**, maximum configurable; expires automatically |
| Audited | Grant creation, use and expiry all emit audit events; the tenant can see the grant |
| Read-mostly | Default scope is read-only; write access requires a second approval |
| Tenant-visible | The tenant administrator can see active grants against their dealership |

**Judgement:** this is the single most commercially sensitive rule in the platform layer. A SaaS product
whose vendor can read a dealership's margins, customer list and staff salaries without a trace will not be
bought by a dealer who thinks about it. Making the grant visible to the tenant is what turns it from a
backdoor into a support feature.

## 6. What is *not* changing

- **ADR-001** — one deployable, one database. Tenancy uses the same database, not a service per tenant.
- **ADR-002** — server-side sessions. A session carries the tenant; no token change needed.
- **ADR-005** — PostgreSQL 16 and Flyway. RLS is a PostgreSQL feature, and migrations stay forward-only.
- **ADR-040** — `change_log`. It gains `tenant_id` and becomes the record of cross-tenant configuration
  change too.
- **ADR-042** — runtime privilege sets. Grants gain tenant and optional site scope; the mechanism stands.

## 7. Migration path for the delivered schema

> **Superseded in practice (2026-12-14).** `V13`–`V16` were used for other work. Tenancy was delivered as `V20`
> (dealerships, sites, memberships, platform authority), `V21` (dealership columns, expand), `V22` (contract: required,
> composite keys, per-dealership roles) and `V22_1` (yard areas); `V23` (RLS) was approved 2026-12-28 and is not built (`MD-22`). See
> [TENANCY_DESIGN_REVIEW_2026-12-14](../engineering/TENANCY_DESIGN_REVIEW_2026-12-14.md) and ERD §6.0. The table below is
> the original plan, kept as a record.

`V1…V12` are applied and must not be edited. The path is additive, following `ADR-026` expand/migrate/
contract:

| Step | Migration | Content |
|---|---|---|
| Expand | `V13` | Create `tenants`; seed Cargem as tenant 1; backfill `tenant_id` on every delivered table as `NOT NULL DEFAULT 1`; drop the default afterwards |
| Expand | `V14` | RLS policies and `FORCE ROW LEVEL SECURITY` on delivered business tables |
| Expand | `V15` | `sites`; link `stock_locations.site_id`; seed Rainham, Beckton, Canning Town, Thames |
| Expand | `V16` | Module catalogue and tenant entitlements; seed the modules and Cargem's entitlement. **No site-level module table** — modules are not configured per site (2026-12-04). |
| Contract | later | Remove transitional defaults once every table is tenant-scoped |

**A backfill to tenant 1 is safe precisely because Cargem is the only tenant today.** The cost of doing
this now is a handful of migrations; the cost of doing it after MS-R2 carries real vehicle data is a
different order of magnitude.

## 8. Open questions

| ID | Question |
|---|---|
| `OD-TEN-1` | Is the DMS a product Cargem will sell, or an internal system that may be sold later? |
| `OD-TEN-2` | Who operates the platform — Cargem itself, or a separate company? |
| `OD-TEN-3` | Is historical Cargem data migrated as tenant 1, or is only open stock migrated? |
| `OD-SUP-1` | Under what conditions, and with whose approval, may platform support access tenant data? |
