# Tenancy Design Review — dealerships, sites, RLS (2026-12-14)

> **Status:** Proposal for approval. **Nothing in this document is implemented.** No migration, entity, endpoint
> or security behaviour was changed to produce it.
> **Asked for by:** the user's tenancy review brief of 2026-12-14 (13 required outputs, §1–§13 below).
> **Inputs:** `MD-01…MD-05`; `ADR-045…051`, `ADR-086`; [MULTI_TENANCY](../architecture/MULTI_TENANCY.md);
> [SITES_AND_OPERATIONS](../architecture/SITES_AND_OPERATIONS.md); [ERD](../architecture/ERD.md) §6.0, §6a, §6b;
> `FR-TEN-001/002`; migrations `V1–V19_1`; the `com.cargem` source; the live schema of a clean `V19_1` database.
> **Evidence method:** schema read from PostgreSQL 16 after Flyway `V1–V19_1`; RLS behaviour tested in a scratch
> database (§8.4). A claim marked *to verify* has not been executed.

---

## 0. Summary

1. **The plan is sound, with one correction.** My earlier suggestion — `FORCE ROW LEVEL SECURITY` alone, keeping
   the current database user — is **not sufficient**. Every environment today connects as `cargem`, a
   **superuser with `BYPASSRLS`** (`pg_roles`, measured), and Flyway runs as the same user. A superuser ignores RLS
   even with `FORCE` (§8.4, test 1). RLS only works if the application connects as a **separate non-superuser,
   non-owner role**, which is what `MULTI_TENANCY` §4 already specifies. This needs your approval (`TQ-7`).
2. **Transaction-scoped context is safe with the pool.** `set_config('app.dealership_id', …, true)` is discarded on
   both `COMMIT` and `ROLLBACK`, so a pooled connection cannot carry one request's dealership into the next (§8.4,
   tests 3–5). Set it in the transaction manager's `doBegin`, not in a filter (§9).
3. **The database can verify membership itself.** A `SECURITY DEFINER` policy function refuses a dealership the
   user is neither a member of nor granted, and raises on a missing context instead of returning zero rows (tests
   2, 6, 8). Cross-dealership access becomes a **context switch checked by the database**, not a bypass (§10).
4. **Plain foreign keys leak across tenants.** Referential checks bypass RLS, so a lead in dealership 1 can point at
   a customer in dealership 2 (test 10). Child tables need **composite foreign keys** `(parent_id, dealership_id)`.
5. **The documents disagree with each other in three places** that you need to settle (§13): one dealership per
   user (`MULTI_TENANCY` §1, `SITE-R-7`) vs many (`ERD` §6.0); per-site roles (`ADR-048`, `SITE-R-9`) vs dealership
   roles; and `tenant_id` (`ADR-045`, ERD §6a/§6b) vs `dealership_id` (`MD-01`, ERD §6.0).

---

## 1. Updated dealership/site architecture proposal

```
Platform                       platform operators; dealership accounts; access grants
 └── Dealership (tenant)       Cargem = dealership 1          ← RLS boundary (MD-01, ADR-045)
       ├── Site                Rainham · Beckton · Canning Town · Thames   (ADR-046, SITE-R-2)
       │     └── Location area Forecourt A, Workshop …  (today's stock_locations, SITE_AND_OPERATIONS §1)
       ├── Shared              customers, configuration, teams, users' memberships
       └── Operational         leads, vehicles, (later) reservations, jobs, movements — dealership + site
```

| Principle | Rule | Source |
|---|---|---|
| Tenant boundary | `dealership_id` on every business row; RLS keyed on it; never `site_id` | `MD-01`, `ADR-045`, ERD §6.0 |
| Sites are data | Seed records with `site_type`; never branched on by name | `ADR-046`, `SITE-R-1…3`, `AGENTS.md` §6.1a |
| Site never gates a module | Capabilities come from roles; sites narrow *which records*, not *which features* | `ADR-047` |
| Customers shared | One customer per person per dealership, visible at every site; no `site_id` | `MD-01`, `MD-05`, user brief §2 |
| Lead ownership separate | Reading a customer never grants a lead | `MD-05`, `SECURITY_DESIGN` §14.3 |
| Operational context | Leads and vehicles carry the site where the work happens | User brief §3, ERD §6a.2, §6a.7 |
| Transfers move, never copy | A vehicle changes `current_site_id`; no duplicate row | `ADR-050`, `SITE-R-14` |
| No standing cross-tenant access | Only an explicit, expiring, revocable, audited grant | `MD-01`, `ADR-051`, `FR-TEN-002` |

**How vehicle location, lead routing and site access interact** (user brief §3):

| Situation | Behaviour proposed | Why |
|---|---|---|
| Vehicle location | `vehicles.current_site_id` (organisational) + `stock_location_id` (area **within that site**, enforced by a composite FK) | `SITE-R-14/18`; areas are one level below sites |
| Lead's site at intake | First match wins: the vehicle's `current_site_id` when the VRM matches stock → the API client's / mailbox's configured default site → the dealership's default site | A lead is worked where the car is; partners and mailboxes may be site-specific |
| Lead's site, manual | The creator's primary site, editable by a user with access to the target site | Walk-ins happen at the desk where they arrive |
| Vehicle moves after the enquiry | The lead **keeps** its site; a manager may move the lead explicitly | The customer relationship is with the selling site; silent moves would re-route work. **`TQ-3`** |
| Manual assignment | The assignee must have access to the lead's site and hold `crm.view_lead` | Prevents assigning work to someone who cannot open it |
| Automatic assignment | Not built — algorithm open (`MD-06`, `Q-077`); the site rule above is only the eligibility filter it will use | `MD-06` |
| Customer | Visible dealership-wide to `customers.view`, regardless of site; matching on phone/email is dealership-wide, so a Beckton enquiry finds the Rainham customer | User brief §2; `LeadIntakeService.matchCustomer` |

---

## 2. Table-by-table tenancy classification

Every one of the 40 tables in the `V19_1` schema (measured). **D** = `dealership_id`, **S** = `site_id`,
**RLS** = policy on `dealership_id`. "Denormalised" means the column is copied from the parent so the child can
carry its own policy and a composite FK.

### 2.1 Platform-global — no `dealership_id`, no RLS

| Table | Reason |
|---|---|
| `permissions` | The capability catalogue is code metadata (`ADR-042`, `SECURITY_DESIGN` §4.2) |
| `roles`, `role_permissions` | Global **for V20–V23** — see `TQ-8`: editing a global role changes it for every dealership |
| `users` | Global identity: one person, one login, possibly several memberships. Read **before** a tenant is known (login, `SecurityVersionFilter`, bootstrap) |
| `user_profiles`, `user_tokens`, `password_history`, `login_attempts` | Identity and credential data, read during authentication |
| `spring_session`, `spring_session_attributes` | Infrastructure; written outside any business context |
| `vehicle_makes`, `vehicle_models` | Shared reference catalogue (`V12`) |
| `activity_types` | Code-referenced behaviour (`CALL`, `EMAIL`, `TASK` …); not asked about, proposed global |
| `api_client_keys` | Looked up by key hash **to discover** the tenant (`ApiKeyAuthenticationFilter`); holds hashes only; scoped through its client |
| *new* `dealerships` | The tenant root itself |
| *new* `dealership_memberships`, `user_sites`, `dealership_access_grants` | Read by the policy function to decide the context; no RLS, written only through identity services |

### 2.2 Dealership-scoped, shared across sites — D + RLS

| Table | Notes |
|---|---|
| `customers` | **No `site_id`** (`MD-01`). Duplicate checks (`CustomerProfileService`, `LeadIntakeService.matchCustomer`) become dealership-scoped automatically under RLS |
| `customer_vehicle_interests` | Denormalised D; composite FK to `customers` |
| `teams` | `code` unique per dealership; optional `site_id` later (`ADR-086` — schema only) |
| `team_members` | Denormalised D |
| `api_clients` | D + optional `default_site_id` (lead routing, §1) |
| `lead_intake` | D; idempotency `(client_id, external_ref)` is already client-scoped |
| `numbering_sequences` | D; key becomes `(dealership_id, key)` — each dealership numbers its own stock (`CGM` prefix today) |
| `stored_files` | D; storage key prefixed by dealership (`MULTI_TENANCY` §3) |
| `audit_logs` | D **nullable** — platform/authentication events have no tenant. See `TQ-10` |
| `user_roles` | D — a role is held **in** a dealership. Not RLS-protected (read during login); filtered by the active context |
| Config tables | §4 |

### 2.3 Operational — D + S + RLS (on D only)

| Table | `site_id` meaning | Notes |
|---|---|---|
| `leads` | The site working the enquiry | ERD §6a.2 already specifies `site_id NOT NULL`; backfill `TQ-4` |
| `vehicles` | `current_site_id` (ERD §6a.7) | One row across transfers (`ADR-050`). `stock_id`, `registration_number`, `vin` become **unique per dealership** |
| `stock_locations` | The site the area belongs to | Existing four areas need a site — `TQ-5` |

### 2.4 Children of operational rows — denormalised D, site inherited from the parent

`lead_assignments`, `lead_stage_history`, `lead_messages`, `crm_activities`, `lead_vehicles`, `vehicle_files`.
Site is read through the parent; copying it would go stale on a transfer.

### 2.5 Future tables (rule, not a list)

Reservations, sales, jobs, movements, transfers, documents: **D + RLS always; S where the record is operational.**
A review rule plus the catalogue test in §12 (every table with `dealership_id` has RLS enabled, forced and a policy)
keeps a new table from being merged without its policy.

---

## 3. Membership and site-access model

Four separate concepts, four separate stores. None implies another.

| Concept | Store | Grants | Does **not** grant |
|---|---|---|---|
| **Dealership membership** | `dealership_memberships (user_id, dealership_id, status, is_default, joined_at, ended_at, ended_by)` | The right to *enter* the dealership's context | Any site, any capability |
| **Site access** | `user_sites (user_id, site_id, dealership_id, is_primary, granted_at, granted_by, revoked_at)` | Which sites' operational records the user works on | Capabilities; other dealerships |
| **Role / permission** | `user_roles (user_id, role_id, dealership_id, …)` → `role_permissions` | Capabilities, evaluated by `@PreAuthorize` | A dealership or site |
| **Temporary cross-dealership** | `dealership_access_grants` (§10) | Read-only entry into one other dealership until expiry | Membership, roles, sites, writes |

**Effective access** = context dealership (membership **or** active grant) ∧ capability (role in that dealership)
∧ record scope (site access, ownership rules). This is `ADR-048`'s intersection, with the grant added.

**Are the four ERD §6.0 tables sufficient?** **No — one is missing.** `dealership_memberships` alone cannot express
"Rainham and Thames but not Beckton". `user_sites` is required, and it is the table `ADR-048` and `SITE-R-8`
already name. `user_roles` also needs `dealership_id`, otherwise a role granted for Cargem would apply in any future
dealership the person joins.

**What site access actually restricts** is a business decision (`TQ-3`). Proposed defaults, chosen to preserve
today's behaviour for Cargem:

| Record | Proposed scope | Today |
|---|---|---|
| Customers | Dealership-wide | Global (one tenant) |
| Leads — own | Always visible to the owner | Same (`LeadService.board`) |
| Leads — others | `crm.assign_lead` holders see leads at **their sites**; `CONTROLLER` all sites (`MD-02`) | `crm.assign_lead` sees all |
| Vehicles | Dealership-wide read (`SITE-R-21/22`); default filter = the user's sites (`SITE-R-23`) | Not built (MS-R2) |
| Writes to operational rows | Require access to the record's site | n/a |
| No site assignment | Customers and own leads only; flagged in user administration (`SITE-R-10`) | n/a |

**Per-site roles** (`SITE-R-9`, `ADR-048`: "manager at Rainham, read-only at Beckton") are **not** proposed for
V20–V23 — `TQ-2`.

---

## 4. Configuration table classification

| Table | Recommendation | Reasoning | Impact |
|---|---|---|---|
| `pipeline_stages` | **Dealership-specific**, seeded from a platform template; the five stage *codes* and `Lost` are fixed (`ADR-082`), labels/days/notifications editable | `leads.stage_id` and `lead_stage_history` FK to it; a per-dealership row keeps those FKs inside the tenant and lets each dealership tune `max_days`/`warning_days` (`M-CRM-CONFIG`). Code looks stages up **by code** (`LeadService`, `LeadIntakeService` `NEW_LEAD`), which keeps working under RLS | Unique `(board, code)` → `(dealership_id, board, code)`; a provisioning step seeds a new dealership; no API change |
| `lead_sources` | **Dealership-specific**, seeded from a template | ERD §6a.1 already says per tenant; `weight` drives routing (`ADR-053`), `is_active` and adapter credentials are a dealership's own (`MULTI_TENANCY` §3 integrations) | Unique `code` → `(dealership_id, code)`; `customers.acquisition_source_id` and `leads.source_id` become composite FKs |
| `lost_reasons` | **Dealership-specific**, seeded from a template | A configurable list each dealership reports on; `leads.lost_reason_id` FK must stay in-tenant | Unique per dealership |
| `activity_templates` | **Dealership-specific** | Bodies carry the dealership's name, signature and sender; `stage_automations` and `lead_messages` reference them | Unique per dealership; `stage_automations` becomes D too |
| `system_settings` | **Global with dealership-level overrides** | `V8` mixes two kinds: `SECURITY` (password length, lockout, idle timeout — mirror `cargem.security.*` and protect the platform) and business policy (`SALES`, `INVENTORY`, `REPORTING` — reservation expiry, discount approval). Security must stay platform-wide; business policy is a dealership's own | Keep `system_settings` as platform defaults; add `dealership_settings (dealership_id, key, value, …, version)` for overrides of **non-`SECURITY`** keys only; the settings service resolves override → default. `/api/v1/settings` gains a dealership view; platform keys become platform-admin only (`TQ-9`) |

**Why not global-with-overrides for the four CRM tables?** Overrides need a second table per catalogue and a
join on every read, and the FK from a lead would point at a global row whose meaning differs per tenant. A
per-dealership copy is simpler, keeps every FK inside the tenant, and costs only a provisioning step.

**Existing data:** every current row is Cargem's and is backfilled to dealership 1 (§7). No API contract changes;
administration screens (not yet built, `M-CRM-CONFIG`) edit the active dealership's rows.

---

## 5. ERD changes required

| Change | Where |
|---|---|
| §6.0: add `user_sites`; `dealership_memberships` gains `status`, `is_default`, `ended_at`, `ended_by`; `sites` gains `site_type`, address, geo centre/radius (`SITE-R-3/6`); `dealership_access_grants` gains `public_id`, `scope`, `revoked_by`, `revoke_reason` | ERD §6.0 |
| Replace `tenant_id`/`tenants` with `dealership_id`/`dealerships` in §6a.1–§6a.5, §6a.7, §6b (specified-not-built sections) — **after `TQ-12`** | ERD §6a, §6b |
| Add D (and S where §2 says) to every table in §2.2–§2.4, with composite FKs and per-dealership unique constraints | ERD §1–§7 per table |
| `stock_locations.site_id`; `vehicles.current_site_id` with composite FK `(stock_location_id, current_site_id)` | ERD §5 |
| New `dealership_settings` | ERD §6b.4 |
| `user_roles.dealership_id` | ERD §2 |
| `numbering_sequences` key `(dealership_id, key)` | ERD §7 |
| `MULTI_TENANCY` §7 still schedules tenancy as `V13–V16` (numbers since used); `MULTI_TENANCY` §1 and `SITE-R-7` say "one dealership per user" while ERD §6.0 says many | Correct after `TQ-1`; record as documentation defects |

---

## 6. V20–V23 migration dependency plan

Each step is shippable on its own, leaves the previous application version working, and has its own tests
(`AGENTS.md` §6.6, expand/migrate/contract).

| Step | Content | Depends on | Previous app version still works? | Rollback |
|---|---|---|---|---|
| **V20** | `dealerships`, `sites`, `dealership_memberships`, `user_sites`, `dealership_access_grants`; seed Cargem (`CARGEM`) and four sites; every existing user → Cargem member; site access per `TQ-6` | `V19_1` | Yes — new tables only | Compensating migration drops the five tables |
| **V21** | Nullable D (and S) on every table in §2; `dealership_settings`; backfill D = Cargem (looked up by code, never a literal id); S per `TQ-4/5`; **transitional `DEFAULT`** = Cargem's id so the old version's inserts still land | V20 | Yes — the default fills D | Columns are additive; a compensating migration drops them |
| **V22** | `NOT NULL`; drop the transitional default; composite FKs (`NOT VALID` then `VALIDATE`); per-dealership unique indexes **created before** the global ones are dropped; `numbering_sequences` key change. Ships **with** the application version that sets D from the context | V21 + app release | **No** — the old version omits D. This is the contract step; deploy the app first in the same release | Re-add defaults and drop the constraints in a compensating migration |
| **V23** | Policy function; `ENABLE` + `FORCE ROW LEVEL SECURITY` and one policy per D table; grants to the application role | V22 + `TQ-7` roles in every environment + app tenant context | Only an app that sets the context; the old one fails closed | Compensating migration: `NO FORCE` / `DISABLE ROW LEVEL SECURITY` — isolation then rests on the app layer only |

**Ordering constraint that is easy to miss:** V23 cannot run until the application connects as the non-owner role
**in every environment, including Testcontainers** — otherwise the tests pass as a superuser and prove nothing.

---

## 7. Existing data backfill strategy

- **What data exists:** nothing is deployed (`OD-009`). Real rows exist only in your local `docker_pgdata` dev
  database. The 286,000 legacy vehicles arrive later through the `MS-R0` harness, **after** tenancy, already
  carrying D and S — so the backfill is small today and the 60-second rule (`AGENTS.md` §6.6) is not at risk.
- **Dealership:** every row → Cargem, selected by `code = 'CARGEM'` inside the migration.
- **Users:** every non-deleted user → Cargem membership. Site access per `TQ-6` (all four for current users is the
  behaviour-preserving default).
- **`user_roles`:** D = Cargem for every row — nobody's capabilities change.
- **Leads:** S = the vehicle's site when `vehicle_vrm` matches a Cargem vehicle, else the default site (`TQ-4`).
- **Vehicles:** S from `stock_location → site` (`TQ-5`), else the default site.
- **Children:** D copied from the parent in the same statement as the parent backfill.
- **Configuration:** existing rows become Cargem's copy; they are also the template for the next dealership.
- **Verification inside each migration:** a guard block (as in `V14`, `V19_1`) fails if any row is left with
  null D, or a child's D differs from its parent's.

---

## 8. RLS policy design

### 8.1 Roles (`TQ-7`)

| Role | Attributes | Used by |
|---|---|---|
| `cargem_owner` | Owns every object; `NOLOGIN` in production except for migrations | Flyway (`spring.flyway.user`) |
| `cargem_app` | `LOGIN NOSUPERUSER NOBYPASSRLS`, **not** owner; `SELECT/INSERT/UPDATE/DELETE` on business tables; **`INSERT, SELECT` only on `audit_logs`** | The application datasource |

This also makes `V6`'s comment true for the first time: it claims the application role has `INSERT` and `SELECT`
only on `audit_logs`, but no migration has ever issued a grant — the app currently runs as the superuser owner.
`application.yml` already defaults the username to `cargem_app`; `docker/compose.yml` and the test profile use
`cargem`.

### 8.2 Policy shape

```sql
-- per D table; the function runs once per statement (InitPlan, §8.4 test 11)
ALTER TABLE leads ENABLE ROW LEVEL SECURITY;
ALTER TABLE leads FORCE ROW LEVEL SECURITY;
CREATE POLICY leads_dealership ON leads
  USING      (dealership_id = (SELECT app_current_dealership_id()))
  WITH CHECK (dealership_id = (SELECT app_current_dealership_id()));
```

`app_current_dealership_id()` is `STABLE SECURITY DEFINER`, owned by `cargem_owner`, `search_path` pinned. It
reads `app.dealership_id`, `app.user_id` and `app.access_mode`, and **raises** (`42501`) when:

- either setting is missing or empty — *missing context is refused, not treated as "no rows"*;
- the user has no active membership **and** no active, unexpired, unrevoked grant for that dealership.

`audit_logs` (nullable D) gets a read policy of `dealership_id = current` for tenant reads; platform rows
(`D IS NULL`) are read only through a platform-admin path (`TQ-10`).

### 8.3 What RLS deliberately does not do

- **No site policy.** Site rules depend on capability and ownership (§3) and belong in services; putting them in
  RLS would block the dealership-wide customer sharing `MD-01` requires.
- **No "all tenants" branch, no bypass setting.** Platform work uses a grant (§10) or the owner role in a
  maintenance procedure — never a flag a request path could set.

### 8.4 Verified behaviour (executed 2026-12-14, PostgreSQL 16.16, scratch database, then dropped)

| # | Check | Result |
|---|---|---|
| 1 | Superuser `cargem`, table `FORCE`d | **Sees all rows** — RLS ignored |
| 2 | App role, no context | `ERROR TENANT_CONTEXT_MISSING` |
| 3 | `set_config(…, true)` inside a transaction | Only dealership 1's row |
| 4 | Same connection after `COMMIT` | Setting is `''` (empty, not null); next query refused |
| 5 | Same connection after `ROLLBACK` | Setting is `''` |
| 6 | Context for a dealership without membership or grant | `ERROR TENANT_CONTEXT_NOT_AUTHORISED` |
| 7 | Active grant, `BEGIN READ ONLY` | Reads dealership 2; `INSERT` refused: "read-only transaction" |
| 8 | Grant revoked | Refused on the next statement — immediate |
| 9 | Insert a row for another dealership | `new row violates row-level security policy` |
| 10 | Plain FK: lead (dealership 1) → customer (dealership 2) | **Accepted** — RI checks bypass RLS ⇒ composite FKs required |
| 11 | `EXPLAIN` of a policy-filtered query | `InitPlan` — function evaluated once per statement |
| 12 | Owner without `FORCE` | Sees all rows ⇒ app must not be owner, and `FORCE` is still set |

Because `current_setting` returns `''` once a custom setting has been used on a connection, the function must use
`nullif(…, '')` — a naive `::bigint` cast would error on reused connections and succeed on fresh ones.

---

## 9. Application tenant-context design

### 9.1 Where the context comes from

| Caller | Context source |
|---|---|
| Browser session | Session attribute *active dealership* (default = the membership marked `is_default`; switchable). Re-validated per request: membership through the `SecurityVersionFilter` path, grants **every request** (expiry is immediate) |
| Partner API (`/api/v1/integration/**`) | `api_clients.dealership_id` of the authenticated key (`ApiKeyAuthenticationFilter`) |
| Startup / bootstrap (`AdminBootstrapService`) | None — touches only global identity tables plus the Cargem membership |
| Scheduled jobs (none exist today) | Iterate dealerships explicitly, one transaction per dealership (`MULTI_TENANCY` §3) |

Never from a header, query parameter or body (`AGENTS.md` §6.1a).

### 9.2 Where it is applied

A `TenantContext` holder in `platform.api` (dealership, user, accessible sites, mode `MEMBER`|`GRANT`) and a
**`JpaTransactionManager` subclass** whose `doBegin` runs, on the transaction's own connection:

```sql
SELECT set_config('app.dealership_id', ?, true),
       set_config('app.user_id', ?, true),
       set_config('app.access_mode', ?, true);
-- and, in GRANT mode, SET TRANSACTION READ ONLY
```

Why there, checked against the code:

- **Every database access in a request goes through that transaction manager.** `spring.jpa.open-in-view: false`;
  15 classes declare `@Transactional`; repository calls outside them get Spring Data's own transaction; the one
  `REQUIRES_NEW` (`SessionRevocationService`) opens a new transaction and therefore runs `doBegin` again. A filter
  setting the value on "the" connection would miss all of these, because each transaction may get a different
  pooled connection.
- **Pool safety** comes from `is_local = true` (§8.4 tests 4–5), not from cleanup code that might not run.
- **Statements outside any transaction** (autocommit) get no context and are refused by the database — the
  fail-closed default. Today only `MetaController` (`SELECT 1`) and bootstrap do this, on non-RLS tables.
- `JpaTransactionManager` binds the JDBC connection during `doBegin` when a `DataSource` is configured, so the
  `set_config` runs on the connection the transaction then uses — ***to verify*** by the pooled-connection test in
  §12 (pool size 1), not assumed.
- **Hibernate second-level and query caches are not enabled** — keep it that way; a shared cache would serve one
  tenant's entity to another. Recorded as a review rule.
- **Writes:** a `TenantScoped` mapped superclass sets `dealership_id` from the context in `@PrePersist`; RLS
  `WITH CHECK` is the backstop (§8.4 test 9).
- **Not found, not forbidden:** another dealership's `publicId` returns 404 because the row is invisible
  (`MULTI_TENANCY` §3.2).
- **Async / after-commit work** (`@TransactionalEventListener(AFTER_COMMIT)`) must copy the context; a
  `TaskDecorator` does it for executors.
- **Session compatibility:** adding the active dealership to the session changes the serialised principal
  (`CargemPrincipal` has no `serialVersionUID`); existing sessions become unreadable at deploy, so everyone signs in
  again once. Acceptable; noted.

---

## 10. Cross-dealership access design

| Element | Design | Source |
|---|---|---|
| Who issues | A **platform** capability, not a dealership role. `SYSTEM_ADMIN` today is a dealership-level role (it holds every Cargem capability), so a Cargem administrator must not be able to grant themselves into another dealership. Proposed code: `platform.grant_dealership_access` — a security change, `TQ-11` | `MD-01`, `ADR-051`, `FR-TEN-002` |
| Grant row | grantee, target dealership, reason (required), scope `READ_ONLY` (write needs a second approver — not built), `starts_at`, `expires_at` (default 60 min, configurable ceiling), `granted_by`, `revoked_at/by/reason` | `ADR-051` |
| Guards | Grantor ≠ grantee; expiry required and bounded; no grant to a dealership the user is already a member of | — |
| Use | The user **enters** the dealership: `POST /api/v1/me/context {dealershipPublicId}` → server checks membership or active grant → session's active dealership becomes the target with mode `GRANT` | — |
| Database check | The policy function re-verifies the grant on **every statement** (§8.4 tests 7–8); `GRANT` mode forces a read-only transaction | — |
| Capability while in a grant | Read endpoints only; the role used is a fixed read-only support set, not the grantee's home roles | `ADR-051` "read-only by default" |
| Audit | Issue, revoke, enter, leave, expiry (detected on next request), and refused attempts; tenant administrators can list grants against their dealership | `ADR-051`, `FR-TEN-002` |
| What it is not | Not a role, not a membership, not a policy branch, not a setting a request can set | `MD-01` |

---

## 11. Security risks and mitigations

| # | Risk | Mitigation |
|---|---|---|
| R1 | App connects as superuser/owner ⇒ RLS silently off | Separate roles (`TQ-7`); startup check refuses to run if `rolbypassrls` or ownership; test asserts it |
| R2 | Context leaks between pooled connections | `set_config(…, true)` only; test with pool size 1; ArchUnit/grep rule forbids `set_config(…, false)` and `SET app.` |
| R3 | Plain FK crosses tenants (§8.4 test 10) | Composite FKs on every child; guard queries in V22 |
| R4 | Global unique index leaks existence across tenants ("registration already exists") | Per-dealership unique indexes; `users.username/email` stay global by design (`TQ-1`) |
| R5 | New table merged without a policy | Catalogue test: every table with `dealership_id` has RLS enabled + forced + ≥1 policy |
| R6 | Security-definer function abused | `search_path` pinned, owned by `cargem_owner`, no dynamic SQL, `EXECUTE` granted to `cargem_app` only |
| R7 | Grant outlives intent | Bounded expiry; checked per statement; revocation immediate |
| R8 | Global roles edited by one dealership's admin affect all (`role_permissions`) | `TQ-8` |
| R9 | Platform audit events visible to a dealership | Nullable D + separate read path (`TQ-10`) |
| R10 | Session serialised with an old shape | One forced re-login at deploy |
| R11 | Background job runs without context and "sees nothing" quietly | Missing context **raises** (§8.4 test 2), so the job fails loudly |
| R12 | A user in several dealerships acts in the wrong one | Explicit active-dealership indicator in the UI; context switch audited |
| R13 | Testcontainers runs as superuser, so isolation tests pass vacuously | Test init script creates both roles; app datasource uses `cargem_app` in tests |

---

## 12. Test strategy

All new tests carry `@Tag("integration")` (closing `D-011`) and run on Testcontainers **as `cargem_app`**.

| Slice | Tests |
|---|---|
| V20 | Tables, constraints and seeds (Cargem + four sites, codes unique per dealership); every user a Cargem member; membership ≠ site access ≠ role; grant constraints (expiry required, grantor ≠ grantee) |
| V21 | Migration on a **seeded** `V19_1` database: every row backfilled, child D equals parent D, counts unchanged; previous app version still inserts (transitional default) |
| V22 | `NOT NULL`/composite FK refuse a cross-tenant reference; per-dealership uniqueness allows the same registration in two dealerships and refuses it twice in one |
| V23 / context | **Tenant A/B** per endpoint: by id → 404, list, search, write (`MULTI_TENANCY` §3.2); **missing context** → refused (plain `JdbcTemplate` query on a business table raises); **pooled leak** → with pool size 1, a transaction for A then one without context is refused; `REQUIRES_NEW` gets the context; superuser/owner startup check |
| Sites | Customer created by a Rainham user is visible to a Beckton user; a second enquiry at Beckton **reuses** the customer (no duplicate); Beckton user reading the customer still cannot open or reassign the Rainham salesperson's lead (`MD-05`); manual assignment to a user without access to the lead's site is refused |
| Grants | No grant → refused; active grant → read works, write refused; expiry and revocation take effect on the next request; every step audited; the target dealership's admin can list the grant |
| Catalogue | Every D table has RLS enabled, forced and a policy; no `set_config(…, false)` in the code |

Existing suites keep running: unit 71, security 31 (`journal 2026-12-14`).

---

## 13. Questions requiring your approval

Each has a recommendation; nothing below is assumed in code.

| ID | Question | Recommendation |
|---|---|---|
| `TQ-1` | **One dealership per user, or several?** `MULTI_TENANCY` §1 and `SITE-R-7` record "one dealership per user (confirmed 2026-12-04)"; ERD §6.0 says "may belong to more than one" | Schema allows several (cheap now, costly later); **the product permits one active membership per user at launch**; other dealerships only through grants. Usernames and emails stay globally unique |
| `TQ-2` | **Per-site roles at launch?** `ADR-048`/`SITE-R-9` (accepted) allow a different role per site | **Defer.** Roles are per dealership; sites narrow records, not capabilities. Record the deferral as an ADR so `ADR-048` is not silently contradicted |
| `TQ-3` | **What does site access restrict?** | As §3: customers dealership-wide; managers see leads at their sites, Controller all sites; vehicles dealership-wide read with a site default filter; writes need site access; a lead keeps its site when the vehicle moves |
| `TQ-4` | **Lead site at backfill, and the default site** | New leads must have a site (V22 `NOT NULL`). Existing leads: vehicle's site where matched, else Cargem's default site — **which site is Cargem's default?** |
| `TQ-5` | **Which site holds each existing area** — `FORECOURT-A`, `FORECOURT-B`, `WORKSHOP`, `OFFSITE`? | Your answer; no default proposed |
| `TQ-6` | **Seed details:** codes `CARGEM`; `RAINHAM`, `BECKTON`, `CANNING_TOWN`, `THAMES`; each site's `site_type` (`SALES`/`INTAKE`/`WORKSHOP`/`STORAGE`/`MIXED`, `SITE-R-3`); current users get access to **all four** sites | Codes as listed; all-four access for current users (no behaviour change); `site_type` needs your answer |
| `TQ-7` | **Database roles in every environment:** `cargem_owner` (Flyway) and `cargem_app` (application), created by an init script in Compose and Testcontainers and by the operator in production | Approve — RLS is ineffective without it (§8.4 tests 1, 12). It changes `docker/compose.yml`, the test profile and the deployment runbook |
| `TQ-8` | **Role editing once a second dealership exists:** `roles`/`role_permissions` are global, so a Cargem admin editing `SALES_EXECUTIVE` would change it everywhere | For V20–V23 keep roles global and allow grant edits only while there is one dealership; before onboarding a second, add dealership-owned roles (`roles.dealership_id` nullable = platform template) — separate decision |
| `TQ-9` | **Settings:** split `SECURITY` keys (platform) from business keys (dealership override) | Approve as §4 |
| `TQ-10` | **Audit for platform events:** nullable `dealership_id`; platform rows visible only to platform administrators | Approve |
| `TQ-11` | **Who issues cross-dealership grants:** a new platform capability (`platform.grant_dealership_access`), read-only scope only, default 60 minutes | Approve the capability and limits; it is a security change (`AGENTS.md` §11.2) |
| `TQ-12` | **Naming:** `dealership_id` everywhere (columns, ERD §6a/§6b, `MULTI_TENANCY`), retiring `tenant_id` | Approve — `MD-01` and your brief use dealership; code has neither yet |
| `TQ-13` | **Config tables** as §4: stages, sources, lost reasons, templates dealership-specific (seeded from a template); settings global with dealership overrides | Approve |

**On approval**, the order is: update the owning documents (ERD §6.0, `MULTI_TENANCY`, `SITES_AND_OPERATIONS`,
`SECURITY_DESIGN`, `DECISIONS`) → V20 with its tests → validate → V21. Per your boundary, none of that starts until
you approve.
