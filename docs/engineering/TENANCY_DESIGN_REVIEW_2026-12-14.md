# Tenancy Design Review — dealerships, sites, RLS (2026-12-14, revision 4)

> **Status:** Proposal for approval. **Nothing in this document is implemented.** No migration, entity, endpoint
> or security behaviour has been changed to produce it.
> **Revision 4** records the user's ruling on `TQ-1R` (13:06): **users belong to one dealership; a dealership can
> have many sites.** §0.4, §2, §4.1, §7, §8 and §9 are changed to match. **Revision 3** adds the user's further answers of 2026-12-14 13:05 (§0.3) and flags one contradiction on
> `TQ-1`. **Revision 2** folded in the user's direction of 2026-12-14 on `TQ-1`, `TQ-2`, `TQ-4` and `TQ-12` (§0.1) and adds
> the outputs the user asked for: proposed ERD, membership, site access and dealership-role models, table
> structures with constraints, updated RLS, cross-dealership handling, backfill implications and the complete
> question ledger. Revision 1 is in git history (`3bb2ea0`).
> **Inputs:** `MD-01…MD-05`; `ADR-045…051`, `ADR-086`; [MULTI_TENANCY](../architecture/MULTI_TENANCY.md);
> [SITES_AND_OPERATIONS](../architecture/SITES_AND_OPERATIONS.md); [ERD](../architecture/ERD.md) §6.0, §6a, §6b;
> `FR-TEN-001/002`; migrations `V1–V19_1`; the `com.cargem` source; the live schema of a clean `V19_1` database.
> **Status of the direction:** the user called these answers the *proposed management direction*. They are
> recorded here and in the journal, and become `MD-`/`ADR` entries **when the final design is approved** — not
> before.

---

## 0. Summary

### 0.1 Direction received (2026-12-14)

| ID | Decision | Effect on the design |
|---|---|---|
| `TQ-1` | ~~Superseded 13:06 by `TQ-1R` (§0.4): one dealership per user.~~ **Multiple dealership memberships are supported.** Normally one; authorised users (senior management, administrators) may hold several. Every membership is explicit. Roles are evaluated **within** a dealership. Membership of one never implies another. Temporary access stays separate, in `dealership_access_grants` — time-limited, revocable, audited | `dealership_memberships` is many-to-many with one row per (user, dealership); the session carries one **active** dealership; grants are a different table and a different mode (§2, §7) |
| `TQ-2` | **Roles are granted at dealership level; site access is separate.** Example: Sales Manager for Cargem, Rainham and Beckton only. Site access never adds roles or permissions. A dealership administrator may be given all sites. Evaluation = membership ∧ dealership role ∧ site access ∧ ownership. No per-site role definitions without an approved requirement | `user_roles` gains `dealership_id`; `user_sites` holds site access; `dealership_memberships.site_scope` (`ALL`/`LISTED`) expresses "all sites" explicitly (§3, §4). **Supersedes in part** `ADR-048` and `SITE-R-9` (per-site roles) — to be recorded as an ADR on approval |
| `TQ-12` | **`dealership_id` everywhere** — migrations, entities, queries, API contracts, RLS, ERD, documents. Never both names for one relationship | ERD §6a/§6b and `MULTI_TENANCY` are rewritten from `tenant_id`/`tenants` to `dealership_id`/`dealerships` on approval (§1.3) |
| `TQ-4` (part) | **Four sites confirmed**, all Cargem: Rainham, Beckton, Canning Town, Thames. **Default site is Rainham**, held as **configurable data**, not hard-coded. **The yard-area-to-site mapping will come from the user; it must not be invented or auto-assigned** | `dealerships.default_site_id` (§4.1). `stock_locations.site_id` stays **null** until the mapping arrives, and its `NOT NULL` is deferred (§8) |

### 0.3 Further answers (2026-12-14, 13:05) — revision 3

| ID | Answer | Effect |
|---|---|---|
| `TQ-1` | **"One dealership per user"** — this **contradicted** the 12:40 answer ("support multiple dealership memberships; authorised users such as senior management may belong to several") | **Resolved at 13:06 in favour of one dealership per user** — see §0.4 |
| `TQ-2` | Roles are per dealership | Consistent with 12:40 — no change |
| `TQ-3` | **A site is primarily where a vehicle physically is now.** A vehicle moves between sites by purpose — bought at auction and brought to **Beckton**; repairs at the prep centre in **Canning Town**; reserved for a booking → **Rainham**; overflow or tyre changes → **Thames**. Site functions may differ or overlap. **Every site has map coordinates (latitude, longitude) and a configurable radius**, set when the site is configured | `vehicles.current_site_id` is the vehicle's live position, changed only by movement/transfer (`ADR-050`); `sites.geo_lat`, `geo_lng`, `geo_radius_m` are configured per site. **No fixed site function is assumed:** `site_type` stays optional and unseeded. **Not answered:** whether site access restricts which **leads** a manager sees (`TQ-3b`) |
| `TQ-4b` | Existing leads → **Cargem's default site, Rainham** | Backfill reads `dealerships.default_site_id`; no vehicle-based inference |
| `TQ-6` | Codes `RAINHAM`, `BECKTON`, `CANNING_TOWN`, `THAMES`; sites **configurable from the back end**; **current users get access to all four sites** | Seeded as data; site administration endpoints are needed (later slice); current users get `site_scope = ALL` |
| — | **Cargem is both a tenant (a dealership) and the owner/operator of the product** | Cargem staff hold two distinct kinds of authority: dealership roles **in** Cargem, and platform capabilities (issuing grants, onboarding dealerships). These must stay separate: a Cargem dealership administrator is not automatically a platform operator (`TQ-19`) |

### 0.4 `TQ-1R` resolved (2026-12-14, 13:06) — revision 4

> *"Users belong to one dealership. And each dealer can have multiple sites."*

This **supersedes the 12:40 answer** on `TQ-1` (§0.1 row kept for history). Effect on the design:

- `dealership_memberships` stays (it carries `status`, `site_scope` and the join/end history) but a user has **at
  most one non-ended membership**: partial unique index `uq_dm_one_live (user_id) WHERE status <> 'ENDED'`.
  `is_default` and `uq_dm_one_default` are removed.
- **No dealership switch for members.** The session's dealership is the user's one membership. `TQ-18` is closed.
- Moving a person to another dealership is an administrative act: end the old membership, start a new one; both
  audited. Their old dealership's `user_roles` stay inert (`TQ-16`).
- **Temporary cross-dealership access is unchanged** — it is not membership. It remains a separate, read-only,
  time-limited, audited grant (§7), still subject to `TQ-11`, `TQ-14` and `TQ-19`.

### 0.2 Findings that still stand (verified, §6.4)

1. The application and Flyway connect as `cargem`, a **superuser with `BYPASSRLS`**; RLS is ineffective until the
   app uses a separate non-owner role (`TQ-7`, open).
2. `set_config(…, true)` inside each transaction is discarded on `COMMIT` and `ROLLBACK` — pool-safe.
3. The policy function can verify membership or grant **on every statement**, and raises on a missing context.
4. Plain foreign keys cross tenants; composite FKs are required on every child.

---

## 1. Proposed ERD

### 1.1 Tenancy core (new in V20; `user_roles` amended in V21/V22)

```mermaid
erDiagram
    dealerships ||--|{ sites : "has"
    dealerships |o--o| sites : "default_site_id"
    dealerships ||--o{ dealership_memberships : "has members"
    users ||--o{ dealership_memberships : "is member"
    dealership_memberships ||--o{ user_sites : "LISTED scope"
    sites ||--o{ user_sites : "accessed by"
    dealership_memberships ||--o{ user_roles : "roles held in"
    roles ||--o{ user_roles : "granted as"
    roles ||--o{ role_permissions : "carries"
    permissions ||--o{ role_permissions : "in"
    users ||--o{ dealership_access_grants : "grantee"
    dealerships ||--o{ dealership_access_grants : "target"
    sites ||--o{ stock_locations : "areas (mapping pending TQ-5)"

    dealerships {
      bigint id PK
      uuid public_id UK
      varchar code UK
      varchar name
      bigint default_site_id FK
      boolean active
      bigint version
    }
    sites {
      bigint id PK
      uuid public_id UK
      bigint dealership_id FK
      varchar code "UK per dealership"
      varchar name
      varchar site_type "TQ-6"
      boolean active
      bigint version
    }
    dealership_memberships {
      bigint id PK
      bigint user_id FK
      bigint dealership_id FK
      varchar status "ACTIVE SUSPENDED ENDED"
      varchar site_scope "ALL LISTED"
      bigint version
    }
    user_sites {
      bigint id PK
      bigint user_id FK
      bigint dealership_id FK
      bigint site_id FK
      boolean is_primary
      timestamptz revoked_at
    }
    user_roles {
      bigint user_id FK
      bigint dealership_id FK
      bigint role_id FK
    }
    dealership_access_grants {
      bigint id PK
      uuid public_id UK
      bigint grantee_user_id FK
      bigint dealership_id FK
      varchar scope "READ_ONLY"
      timestamptz expires_at
      timestamptz revoked_at
    }
```

### 1.2 Business tables after V22 (column additions only)

| Group | Tables | Columns added |
|---|---|---|
| Shared across sites | `customers`, `customer_vehicle_interests`, `teams`, `team_members`, `api_clients`, `lead_intake`, `numbering_sequences`, `stored_files`, `audit_logs` (nullable), `pipeline_stages`, `lead_sources`, `lost_reasons`, `activity_templates`, `stage_automations` | `dealership_id` |
| Operational | `leads` (`site_id`), `vehicles` (`current_site_id`), `stock_locations` (`site_id`), `api_clients` (`default_site_id`, optional) | `dealership_id` + site column |
| Children of operational rows | `lead_assignments`, `lead_stage_history`, `lead_messages`, `crm_activities`, `lead_vehicles`, `vehicle_files` | `dealership_id` (site read through the parent) |
| New | `dealership_settings` (overrides of non-`SECURITY` keys) | — |
| Global, unchanged | `users`, `user_profiles`, `user_tokens`, `password_history`, `login_attempts`, `permissions`, `roles`, `role_permissions`, `spring_session*`, `vehicle_makes`, `vehicle_models`, `activity_types`, `api_client_keys` | none |

The full per-table reasoning is §5.

### 1.3 ERD document changes on approval

| Change | Where |
|---|---|
| Replace §6.0 with §1.1/§4 of this review (adds `user_sites`, `site_scope`, `default_site_id`, membership status) | ERD §6.0 |
| `tenant_id` → `dealership_id`, `tenants` → `dealerships` in §6a.1–§6a.5, §6a.7, §6b (`TQ-12`) | ERD §6a, §6b |
| `dealership_id` (+ site columns) and composite FKs on every table in §1.2 | ERD per table |
| `user_roles.dealership_id`; key `(user_id, dealership_id, role_id)` | ERD §2 |
| `dealership_settings` | ERD §6b.4 |
| `MULTI_TENANCY` §1 and `SITE-R-7` ("one dealership per user") **stand** (`TQ-1R`); ERD §6.0 ("many") → one; `MULTI_TENANCY` §7 (`V13–V16`) → `V20–V23`; `SITE-R-9` and `ADR-048` per-site roles → superseded by `TQ-2` | `MULTI_TENANCY`, `SITES_AND_OPERATIONS`, `DECISIONS` |

---

## 2. Dealership membership model

**Permanent membership and temporary access are different things in different tables:**

| | `dealership_memberships` | `dealership_access_grants` |
|---|---|---|
| Meaning | The person works for this dealership | A named person may look into another dealership, briefly |
| Granted by | A dealership administrator (`users.manage` in that dealership) | A platform-level capability only (`TQ-11`) |
| Duration | Until ended | Bounded expiry (default 60 min, `ADR-051`) |
| Roles | Dealership roles via `user_roles` | **None**; a fixed read-only set (`TQ-14`) |
| Sites | `site_scope` + `user_sites` | All sites, read-only |
| Writes | As the roles allow | Never (read-only transaction) |
| Session mode | `MEMBER` | `GRANT` |
| Audit | Created, suspended, ended, re-activated, default changed | Issued, entered, left, expired, revoked, refused |

**Rules:**

1. **One dealership per user** (`TQ-1R`, 13:06): at most one membership that is not `ENDED` —
   `uq_dm_one_live (user_id) WHERE status <> 'ENDED'`. `UNIQUE (user_id, dealership_id)` is kept as the target of
   the composite FKs from `user_roles` and `user_sites`; rejoining the same dealership reactivates that row.
2. Moving to another dealership = end the current membership, then create the new one. Both audited.
3. **Session dealership.** Fixed at sign-in from the user's one live membership. There is no member-side switch.
   The only other mode is a cross-dealership grant (§7).
4. Only an `ACTIVE` membership admits a user. `SUSPENDED` and `ENDED` refuse at the next request: a change bumps
   `users.security_version`, which `SecurityVersionFilter` already checks (30 s cache).
5. Membership grants **nothing else** — no site, no role (`TQ-2`).

---

## 3. Site access model

**Recommended structure: a scope flag on the membership plus an explicit list.** The user asked whether a separate
`user_site_memberships` table is appropriate. Yes, one is needed. The documents already name it **`user_sites`**
(`ADR-048`, `SITE-R-8`), so this design uses that name rather than adding a second one (`AGENTS.md` §10).

| `site_scope` | Meaning | `user_sites` rows |
|---|---|---|
| `LISTED` (default) | Only the sites listed | One active row per site |
| `ALL` | Every **active** site of the dealership, including sites created later | None needed |

**Why a flag for "all sites".** The user's rule is that a dealership administrator *may* have all sites. Rows for
every site would silently fail to cover a fifth site added later, and inferring "all" from a role would let a role
grant site access, which `TQ-2` forbids. The flag is explicit, set by a person and audited. **Whether ordinary
roles may ever hold `ALL` is `TQ-15`.**

**Rules:**

1. Site access requires an `ACTIVE` membership of the same dealership — enforced by the composite FK
   `(user_id, dealership_id) → dealership_memberships`.
2. A site must belong to the same dealership — composite FK `(site_id, dealership_id) → sites`.
3. At most one `is_primary` site per user per dealership; it is the default site for records the user creates.
   It falls back to `dealerships.default_site_id`.
4. Revoking sets `revoked_at`/`revoked_by`; the row is kept for history. Re-granting inserts a new row
   (partial unique on active rows).
5. A deactivated site stays in `user_sites` but admits nobody (`SITE-R-4`).
6. **Site access is not RLS.** It is evaluated in services, because customers must stay visible dealership-wide
   (`MD-01`) while leads and vehicles are site-scoped by rule (`TQ-3`).

---

## 4. Dealership-level role assignment and table structures

### 4.1 Proposed DDL (illustrative; this is the content V20 would contain on approval)

```sql
CREATE TABLE dealerships (
  id              BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  public_id       UUID        NOT NULL DEFAULT gen_random_uuid(),
  code            VARCHAR(32) NOT NULL,
  name            VARCHAR(160) NOT NULL,
  default_site_id BIGINT,                                   -- configurable; FK added after sites exist
  active          BOOLEAN     NOT NULL DEFAULT TRUE,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  version         BIGINT      NOT NULL DEFAULT 0,
  CONSTRAINT uq_dealerships_public_id UNIQUE (public_id),
  CONSTRAINT uq_dealerships_code      UNIQUE (code),
  CONSTRAINT ck_dealerships_code      CHECK (code ~ '^[A-Z][A-Z0-9_]{1,31}$')
);

CREATE TABLE sites (
  id             BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  public_id      UUID        NOT NULL DEFAULT gen_random_uuid(),
  dealership_id  BIGINT      NOT NULL,
  code           VARCHAR(32) NOT NULL,
  name           VARCHAR(120) NOT NULL,
  site_type      VARCHAR(16),                               -- values pending TQ-6; nullable until answered
  address_line1  VARCHAR(160), postcode VARCHAR(16), city VARCHAR(80),
  geo_lat        NUMERIC(9,6), geo_lng NUMERIC(9,6), geo_radius_m INTEGER,   -- SITE-R-6
  active         BOOLEAN     NOT NULL DEFAULT TRUE,
  deactivated_at TIMESTAMPTZ,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  version        BIGINT      NOT NULL DEFAULT 0,
  CONSTRAINT fk_sites_dealership FOREIGN KEY (dealership_id) REFERENCES dealerships(id) ON DELETE RESTRICT,
  CONSTRAINT uq_sites_public_id  UNIQUE (public_id),
  CONSTRAINT uq_sites_code       UNIQUE (dealership_id, code),
  CONSTRAINT uq_sites_id_dealership UNIQUE (id, dealership_id),          -- target of composite FKs
  CONSTRAINT ck_sites_type CHECK (site_type IS NULL OR site_type IN ('SALES','INTAKE','WORKSHOP','STORAGE','MIXED'))
);

-- the default site must belong to the same dealership
ALTER TABLE dealerships ADD CONSTRAINT fk_dealerships_default_site
  FOREIGN KEY (default_site_id, id) REFERENCES sites(id, dealership_id) ON DELETE RESTRICT;

CREATE TABLE dealership_memberships (
  id            BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  user_id       BIGINT      NOT NULL,
  dealership_id BIGINT      NOT NULL,
  status        VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',
  site_scope    VARCHAR(8)  NOT NULL DEFAULT 'LISTED',
  joined_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  granted_by    BIGINT,
  ended_at      TIMESTAMPTZ, ended_by BIGINT, end_reason VARCHAR(255),
  version       BIGINT      NOT NULL DEFAULT 0,
  CONSTRAINT fk_dm_user       FOREIGN KEY (user_id)       REFERENCES users(id)       ON DELETE RESTRICT,
  CONSTRAINT fk_dm_dealership FOREIGN KEY (dealership_id) REFERENCES dealerships(id) ON DELETE RESTRICT,
  CONSTRAINT fk_dm_granted_by FOREIGN KEY (granted_by)    REFERENCES users(id)       ON DELETE SET NULL,
  CONSTRAINT fk_dm_ended_by   FOREIGN KEY (ended_by)      REFERENCES users(id)       ON DELETE SET NULL,
  CONSTRAINT uq_dm_user_dealership UNIQUE (user_id, dealership_id),
  CONSTRAINT ck_dm_status     CHECK (status IN ('ACTIVE','SUSPENDED','ENDED')),
  CONSTRAINT ck_dm_site_scope CHECK (site_scope IN ('ALL','LISTED')),
  CONSTRAINT ck_dm_ended      CHECK ((status = 'ENDED') = (ended_at IS NOT NULL))
);
-- TQ-1R (13:06): one dealership per user.
CREATE UNIQUE INDEX uq_dm_one_live ON dealership_memberships (user_id) WHERE status <> 'ENDED';

CREATE TABLE user_sites (
  id            BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  user_id       BIGINT      NOT NULL,
  dealership_id BIGINT      NOT NULL,
  site_id       BIGINT      NOT NULL,
  is_primary    BOOLEAN     NOT NULL DEFAULT FALSE,
  granted_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  granted_by    BIGINT,
  revoked_at    TIMESTAMPTZ, revoked_by BIGINT, revoke_reason VARCHAR(255),
  CONSTRAINT fk_us_membership FOREIGN KEY (user_id, dealership_id)
    REFERENCES dealership_memberships(user_id, dealership_id) ON DELETE RESTRICT,
  CONSTRAINT fk_us_site FOREIGN KEY (site_id, dealership_id) REFERENCES sites(id, dealership_id) ON DELETE RESTRICT,
  CONSTRAINT fk_us_granted_by FOREIGN KEY (granted_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT fk_us_revoked_by FOREIGN KEY (revoked_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT ck_us_primary_active CHECK (NOT is_primary OR revoked_at IS NULL)
);
CREATE UNIQUE INDEX uq_us_active ON user_sites (user_id, site_id) WHERE revoked_at IS NULL;
CREATE UNIQUE INDEX uq_us_one_primary ON user_sites (user_id, dealership_id) WHERE is_primary AND revoked_at IS NULL;

CREATE TABLE dealership_access_grants (
  id              BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  public_id       UUID        NOT NULL DEFAULT gen_random_uuid(),
  grantee_user_id BIGINT      NOT NULL,
  dealership_id   BIGINT      NOT NULL,
  scope           VARCHAR(12) NOT NULL DEFAULT 'READ_ONLY',
  reason          VARCHAR(500) NOT NULL,
  starts_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at      TIMESTAMPTZ NOT NULL,
  granted_by      BIGINT      NOT NULL,
  granted_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  revoked_at      TIMESTAMPTZ, revoked_by BIGINT, revoke_reason VARCHAR(255),
  CONSTRAINT fk_dag_grantee    FOREIGN KEY (grantee_user_id) REFERENCES users(id)       ON DELETE RESTRICT,
  CONSTRAINT fk_dag_dealership FOREIGN KEY (dealership_id)   REFERENCES dealerships(id) ON DELETE RESTRICT,
  CONSTRAINT fk_dag_granted_by FOREIGN KEY (granted_by)      REFERENCES users(id)       ON DELETE RESTRICT,
  CONSTRAINT fk_dag_revoked_by FOREIGN KEY (revoked_by)      REFERENCES users(id)       ON DELETE SET NULL,
  CONSTRAINT uq_dag_public_id  UNIQUE (public_id),
  CONSTRAINT ck_dag_scope      CHECK (scope = 'READ_ONLY'),              -- write scope needs a second approver (ADR-051)
  CONSTRAINT ck_dag_window     CHECK (expires_at > starts_at),
  CONSTRAINT ck_dag_max_window CHECK (expires_at <= starts_at + interval '8 hours'),   -- ceiling: TQ-11
  CONSTRAINT ck_dag_not_self   CHECK (grantee_user_id <> granted_by)
);
CREATE INDEX ix_dag_active ON dealership_access_grants (grantee_user_id, dealership_id) WHERE revoked_at IS NULL;
```

Rules not expressible as constraints, enforced in the service and tested: no grant into a dealership where the
grantee already holds an `ACTIVE` membership, and no overlapping active grant for the same pair.

### 4.2 Dealership-level role assignment

| Today (`V2`) | Proposed |
|---|---|
| `user_roles (user_id, role_id)` — PK `(user_id, role_id)`; a role applies everywhere | `user_roles (user_id, dealership_id, role_id, assigned_at, assigned_by)` — PK `(user_id, dealership_id, role_id)`; composite FK `(user_id, dealership_id) → dealership_memberships` |

- **Evaluation.** Authorities for a session are the permissions of the user's roles **in the active dealership
  only**, and only while the membership is `ACTIVE`. Site access and ownership are then checked in services:
  *membership ∧ dealership role ∧ site access ∧ ownership* (`TQ-2`).
- **Role definitions stay global** (`roles`, `role_permissions`) — no per-site or per-dealership role copies
  (`TQ-2`). Editing a global role once a second dealership exists is still open (`TQ-8`).
- **Code that changes** (on approval, in the V22 application slice): `RoleRepository.findPermissionCodesForUser`
  and `findRolesForUser` gain a dealership parameter; `UserAdminService` (two `UserRole` writes),
  `AdminBootstrapService` (three SQL statements on `user_roles`) and `CargemUserDetailsService.toPrincipal`
  compute authorities per dealership. This is an **authorisation behaviour change** and needs the approval the
  user's boundary reserves.
- **Ending a membership** keeps its `user_roles` rows. They grant nothing while the membership is not `ACTIVE`,
  so a reactivation restores the same roles. Whether to delete them instead is `TQ-16`.

---

## 5. Table-by-table tenancy classification

Unchanged from revision 1 except for the membership/role rows. **D** = `dealership_id`, **S** = site column,
**RLS** = policy on D.

| Class | Tables | Notes |
|---|---|---|
| **Platform-global, no RLS** | `permissions`, `roles`, `role_permissions`, `users`, `user_profiles`, `user_tokens`, `password_history`, `login_attempts`, `spring_session`, `spring_session_attributes`, `vehicle_makes`, `vehicle_models`, `activity_types`, `api_client_keys`, `dealerships` | Read before a dealership is known (login, `SecurityVersionFilter`, API-key lookup), or reference data |
| **Identity-scoped, D, no RLS** | `dealership_memberships`, `user_sites`, `user_roles`, `dealership_access_grants` | Read by authentication and by the policy function; written only through identity services; every read path filters by D |
| **Site master** | `sites` | D; RLS on D (a dealership lists only its own sites); the policy function reads it as owner |
| **Shared across sites — D + RLS** | `customers`, `customer_vehicle_interests`, `teams`, `team_members`, `api_clients`, `lead_intake`, `numbering_sequences`, `stored_files`, `pipeline_stages`, `lead_sources`, `lost_reasons`, `activity_templates`, `stage_automations`, `dealership_settings` | `customers` has **no** S (`MD-01`) |
| **Audit — D nullable + RLS** | `audit_logs` | Platform events have no D (`TQ-10`) |
| **Operational — D + S + RLS** | `leads` (`site_id`), `vehicles` (`current_site_id`), `stock_locations` (`site_id`) | RLS on D only; site rules in services |
| **Children — D + RLS** | `lead_assignments`, `lead_stage_history`, `lead_messages`, `crm_activities`, `lead_vehicles`, `vehicle_files` | Composite FK to the parent; S read through the parent |

Configuration tables, as revision 1 §4 (`TQ-13`, open): `pipeline_stages`, `lead_sources`, `lost_reasons`,
`activity_templates` **dealership-specific**, seeded from a template; `system_settings` **global with
dealership-level overrides** in `dealership_settings` for non-`SECURITY` keys only.

---

## 6. Updated RLS strategy

### 6.1 Roles (`TQ-7`, open — required before V23)

`cargem_owner` owns every object and is used only by Flyway. `cargem_app` is `LOGIN NOSUPERUSER NOBYPASSRLS`,
not an owner, has DML on business tables and **`INSERT, SELECT` only on `audit_logs`**. That restriction is what
`V6` already claims but no migration has ever granted.

### 6.2 The policy function, revised for memberships

```sql
CREATE FUNCTION app_current_dealership_id() RETURNS BIGINT
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
  d    BIGINT := nullif(current_setting('app.dealership_id', true), '')::BIGINT;
  u    BIGINT := nullif(current_setting('app.user_id',       true), '')::BIGINT;
  mode TEXT   := nullif(current_setting('app.access_mode',   true), '');
BEGIN
  IF d IS NULL OR u IS NULL OR mode IS NULL THEN
    RAISE EXCEPTION 'TENANT_CONTEXT_MISSING' USING ERRCODE = '42501';
  END IF;
  IF mode = 'MEMBER' AND EXISTS (
       SELECT 1 FROM dealership_memberships m JOIN dealerships x ON x.id = m.dealership_id
       WHERE m.user_id = u AND m.dealership_id = d AND m.status = 'ACTIVE' AND x.active) THEN
    RETURN d;
  END IF;
  IF mode = 'GRANT' AND current_setting('transaction_read_only') = 'on' AND EXISTS (
       SELECT 1 FROM dealership_access_grants g
       WHERE g.grantee_user_id = u AND g.dealership_id = d AND g.revoked_at IS NULL
         AND now() >= g.starts_at AND now() < g.expires_at) THEN
    RETURN d;
  END IF;
  RAISE EXCEPTION 'TENANT_CONTEXT_NOT_AUTHORISED' USING ERRCODE = '42501';
END $$;
```

Each D table: `ENABLE` + `FORCE ROW LEVEL SECURITY`, and one policy
`USING / WITH CHECK (dealership_id = (SELECT app_current_dealership_id()))`. The sub-select makes it an `InitPlan`,
evaluated once per statement (§6.4 test 11).

**Changes from revision 1:** the mode is explicit, so a membership cannot be presented as a grant or the reverse.
A `GRANT` context is refused unless the transaction is read-only, so the database, not only the app, guarantees
grants never write. An inactive dealership admits nobody.

**Partner API context:** API clients have no user. The app sets `app.access_mode = 'INTEGRATION'` and
`app.user_id` to the client id, and the function gains a branch checking `api_clients.dealership_id` and `active`.
This branch is part of V23, not V20.

**Not in RLS, deliberately:** site access (services, §3); an "all dealerships" branch or bypass flag (none exists).

### 6.3 Application side (unchanged from revision 1 §9)

A `JpaTransactionManager` subclass sets `app.dealership_id`, `app.user_id` and `app.access_mode` with
`set_config(…, true)` in `doBegin`, and `SET TRANSACTION READ ONLY` in `GRANT` mode. The context comes only from
the session's active dealership, the API client or an explicit job loop — never from a request parameter.

### 6.4 Verified behaviour (executed 2026-12-14, PostgreSQL 16.16, scratch database, then dropped)

| # | Check | Result |
|---|---|---|
| 1 | Superuser `cargem`, table `FORCE`d | **Sees all rows** — RLS ignored |
| 2 | App role, no context | `ERROR TENANT_CONTEXT_MISSING` |
| 3 | `set_config(…, true)` inside a transaction | Only that dealership's row |
| 4 | Same connection after `COMMIT` | Setting is `''`; next query refused |
| 5 | Same connection after `ROLLBACK` | Setting is `''` |
| 6 | Context for a dealership without membership or grant | `ERROR TENANT_CONTEXT_NOT_AUTHORISED` |
| 7 | Active grant, `BEGIN READ ONLY` | Reads the other dealership; `INSERT` refused |
| 8 | Grant revoked | Refused on the next statement |
| 9 | Insert a row for another dealership | `new row violates row-level security policy` |
| 10 | Plain FK across dealerships | **Accepted** ⇒ composite FKs required |
| 11 | `EXPLAIN` | `InitPlan` — once per statement |
| 12 | Owner without `FORCE` | Sees all rows |

The revision-2 function (memberships table, explicit mode, read-only check) is **not yet executed**; it is the
first V23 test.

---

## 7. Cross-dealership access handling

| Step | Behaviour |
|---|---|
| Issue | Platform capability only (`TQ-11`). Reason required; expiry required and bounded; grantor ≠ grantee; refused if the grantee is already an `ACTIVE` member; refused if an active grant for the pair exists. Audited |
| Visibility | Administrators of the target dealership can list grants against it (`ADR-051`) |
| Enter | `POST /api/v1/me/support-access {dealershipPublicId}` → active grant for this user and dealership? `GRANT` : 404. Members never call it (`TQ-1R`). Audited |
| While active | Read endpoints only. Authorities = a fixed read-only support set (`TQ-14`), never the grantee's home roles. Every transaction is read-only, and the database refuses a `GRANT` context otherwise |
| Expiry / revocation | Checked by the database per statement and by the app per request; the session returns to the user's own dealership. Audited on detection |
| Never | A role, a membership, a policy branch, or a setting a request can choose |

---

## 8. Data migration and backfill implications

| Area | Implication | Blocked on |
|---|---|---|
| Dealership | Seed `CARGEM` (name "Cargem", legal name per `ADR-049` later) | — |
| Sites | Seed `RAINHAM`, `BECKTON`, `CANNING_TOWN`, `THAMES` under Cargem; `site_type` null (optional, `TQ-3`); coordinates and radius null until configured through site administration | — (answered) |
| Default site | `dealerships.default_site_id` = Rainham, set as data in V20 | — (answered) |
| Memberships | Every non-deleted user → Cargem, `ACTIVE` (one per user, `TQ-1R`) | — |
| Site access for current users | `site_scope = ALL` for every current user (user's answer); not derived from role | — (answered) |
| `user_roles` | V21 adds `dealership_id` = Cargem to every row (no capability changes); V22 swaps the primary key and adds the composite FK. The authorisation code change ships with V22 | Final design approval |
| `stock_locations.site_id` | **Left null.** No yard area is assigned by migration. `NOT NULL` is deferred to a later migration after the user supplies the mapping | `TQ-5` (user to supply) |
| `vehicles.current_site_id` | The vehicle's live position (`TQ-3`). Inventory is not built; a clean database holds no vehicles. Any existing vehicle stays **null** — not defaulted — until its position is known; `NOT NULL` deferred | `TQ-5` |
| `leads.site_id` | Every existing lead → the dealership's **default site** (Rainham, read from `default_site_id`, not a literal) | — (answered) |
| Everything else | `dealership_id` = Cargem; children copied from the parent; guard blocks verify no nulls and parent/child agreement | — |
| Sessions | The principal's serialised shape changes, so everyone signs in once after the V22 release | — |
| Previous app version | Works through V21 (transitional `DEFAULT`); V22 is the contract step and ships with the new app | — |

---

## 9. Complete question ledger (revision 4)

**Nothing in the "open" rows is assumed in the design.** Where the design needs a value before the answer, it is
left null or out, and the table says so.

### 9.1 Answered (direction of 2026-12-14; formal record on final approval)

| ID | Answer |
|---|---|
| `TQ-1R` | **One dealership per user** (13:06); a dealership has many sites. Supersedes the 12:40 answer. Temporary grants unaffected |
| `TQ-18` | Closed by `TQ-1R`: no member-side dealership switch |
| `TQ-2` | Roles per dealership; site access separate; no per-site roles (12:40 and 13:05 agree) |
| `TQ-3a` | Site = where the vehicle physically is; vehicles move between sites by purpose; each site has lat/long and a configurable radius; no fixed site function |
| `TQ-4a` | Four sites, all Cargem; default site Rainham, configurable |
| `TQ-4b` | Existing leads → default site (Rainham) |
| `TQ-6` | Codes `RAINHAM`, `BECKTON`, `CANNING_TOWN`, `THAMES`; configurable from the back end; current users get all four sites |
| `TQ-12` | `dealership_id` everywhere |

### 9.2 Contradiction to resolve

None. `TQ-1R` was resolved at 13:06 (§0.4).

### 9.3 Still open

| ID | Question | Recommendation |
|---|---|---|
| `TQ-3b` | Does site access restrict **which leads** a manager sees (their sites only), or is site only the vehicle's position while lead visibility stays as today (owner; `crm.assign_lead` sees all; `CONTROLLER` all)? | Keep today's lead visibility; use site access for vehicle operations and site administration only, until a requirement says otherwise |
| `TQ-5` | Yard area → site mapping | **User to supply**; column stays null |
| `TQ-7` | Separate `cargem_owner`/`cargem_app` database roles in every environment | Approve — RLS is otherwise ineffective |
| `TQ-8` | Editing global roles once a second dealership exists | Keep global now; dealership-owned roles before a second dealership, as its own decision |
| `TQ-9` | Settings: `SECURITY` platform-only, business keys overridable per dealership | Approve |
| `TQ-10` | Audit: nullable `dealership_id`; platform rows for platform administrators only | Approve |
| `TQ-11` | Who issues cross-dealership grants, and limits | Platform capability `platform.grant_dealership_access`; read-only; default 60 min; ceiling 8 h |
| `TQ-13` | Configuration tables | Four dealership-specific; settings global with overrides |
| `TQ-14` | What a grantee may read | Fixed read-only set: `*.view`, no cost/profit, no exports |
| `TQ-15` | Who may be given `site_scope = ALL` | Any member, set explicitly by a dealership administrator, audited; never implied by a role. Current users get it by migration (`TQ-6`) |
| `TQ-16` | Ended membership: keep or delete its `user_roles` | Keep (inert) |
| `TQ-17` | Who manages memberships and site access in a dealership | `users.manage`; whether `CONTROLLER` may (via the unapproved `users.manage_salespeople`) needs a decision |
| `TQ-19` | **New.** Cargem is a dealership and the product owner. Are platform-operator capabilities (onboard a dealership, issue grants) held by named people **separately** from Cargem's dealership roles? | Yes: a separate platform capability set assigned to named people, never implied by `SYSTEM_ADMIN` in the Cargem dealership |

**Blocking V20 now:** only `TQ-19` (who holds the platform capability that
issues grants — the grant table is in V20, its use is not). Everything else blocks later steps, not V20.

## 10. Security risks, tests and order of work

Revision 1 §11 (risks R1–R13) and §12 (tests) stand. Additional tests for revision 2:

- A membership in dealership B gives no access to dealership A; switching to B recomputes authorities from B's
  roles only.
- Site access without a role grants nothing; a role without site access cannot open another site's lead.
- `site_scope = ALL` covers a site created after the grant; `LISTED` does not.
- A `SUSPENDED`/`ENDED` membership is refused at the next request (security-version bump).
- `user_sites` and `user_roles` cannot reference a dealership the user is not a member of (composite FK).
- A `GRANT` context in a read-write transaction is refused by the database.

**On final approval:** record the decisions (`MD-`/`ADR`, superseding `ADR-048`'s per-site roles and `SITE-R-7/9`)
→ update ERD §6.0, `MULTI_TENANCY`, `SITES_AND_OPERATIONS`, `SECURITY_DESIGN` → V20 with its tests → validate →
V21. Per the user's boundary, none of that starts before approval.
