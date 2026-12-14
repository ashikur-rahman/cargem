# 2026-12-14 — Phase 0 baseline verification

Owner: Claude (implementing engineer), on the client's Windows machine. Brief: "User access management + CRM
implementation brief", Phase 0 then Phase 1.

## Goal

Verify the baseline with Docker for the first time: `V1–V19` applied to a clean PostgreSQL, and the backend and
frontend suites actually executed. HANDOFF §0.2c named this as the next action.

## Starting position (verified, not assumed)

- Branch `docs/rebaseline`, HEAD `a4742da`, working tree clean, nothing unpushed.
- `session-start.mjs` ran; HANDOFF §0, §0.2a–c and the 2026-12-11 journal read.
- Docker Engine 29.10.1 running; Java 21.0.13 (Temurin); Node 22.23.
- The brief's §3 summary matched the repository: 9 roles seeded, 44 permission codes, no `tenant_id` or
  `dealership_id` column anywhere (queried), CRM UI not built, no CI.
- **Difference from HANDOFF:** HANDOFF §0 says "88 backend tests pass". The unit suite measures **71**; the 26
  security tests had never run. The 88 cannot be reproduced and is superseded by the counts below.

## What was run, and the result

| Step | Command | Result |
|---|---|---|
| Migrations | Flyway 10.22 (`flyway/flyway:10-alpine`) `migrate` against a throwaway `postgres:16-alpine` on port 55499 | **19 of 19 applied**, `V19` included, schema at v19, 1.2 s |
| Seed sanity | `psql` | 44 permissions; 9 roles; 40 tables; 0 tenant columns |
| Unit | `./gradlew test --rerun` | **71/71 pass** |
| Integration | `./gradlew integrationTest --rerun` | **0 tests** — no test is tagged `integration` (`D-011`). Not a pass |
| Security, first run | `./gradlew securityTest --rerun` | **26/26 fail** — Testcontainers could not reach Docker (`D-012`) |
| Security, final | `./gradlew securityTest --rerun` | **26/26 pass**, after `D-007…D-010` |
| Format | `./gradlew spotlessCheck` | clean |
| Frontend | `npm run build` · `npm test` · `npm run lint` | build clean · **13/13 pass** · 0 warnings |
| Docs | `node scripts/doc-lint.mjs` | all checks passed |

The existing `docker_pgdata` development volume was **not touched**; the throwaway container
`cargem-baseline-pg` was used instead.

## What the first real run exposed

**The application could not start against PostgreSQL.** Every `@SpringBootTest` failed on context load, through
three stacked defects. The unit suite never boots the context, which is why the earlier sessions reported green.

1. `D-007` — `V18` `CHAR(64)` hash columns and `V19` `CHAR(2)` country, mapped as `VARCHAR`; schema validation
   refuses them. Fixed with `@JdbcTypeCode(SqlTypes.CHAR)` — no migration, so `V20` stays free.
2. `D-008` — `IdentityPort` had no implementation; `LeadService` could not be built. Added
   `IdentityPortAdapter`.
3. `D-009` — a JPQL query named `emailAttempted`, renamed in `V13`. Pointed at `identifierAttempted`.

Then the fixtures: `D-010` — the suites predated `ADR-073` (login takes `identifier`; usernames ≥ 3 chars;
username is the session principal) and `ADR-075` (every user needs TOTP, else the session is restricted). The
fixture now enrols a real secret and signs in with a never-reused code. **No assertion was changed.**

Environment: `D-012` — Testcontainers 1.21.0 speaks Docker API 1.32 by default; Engine 29 needs ≥ 1.40. Worked
around on this machine only with `%USERPROFILE%\.docker-java.properties` = `api.version=1.44`. A Testcontainers
upgrade is the real fix and is a dependency change awaiting approval.

## Files changed

- `backend/src/main/java/com/cargem/crm/internal/domain/{ApiClientKey,LeadIntake,Customer}.java` — CHAR mapping
- `backend/src/main/java/com/cargem/identity/internal/service/IdentityPortAdapter.java` — new
- `backend/src/main/java/com/cargem/identity/internal/repo/LoginAttemptRepository.java` — attribute name
- `backend/src/test/java/com/cargem/support/{HttpSession,TestUserFactory,ReferenceIds}.java` — fixtures
- `backend/src/test/java/com/cargem/identity/{AuthenticationTest,EscalationTest,PermissionMatrixTest}.java` —
  request field names only
- `docs/engineering/DEFECT_REGISTER.md` — `D-007…D-012`, test evidence
- `docs/engineering/HANDOFF.md`, `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`, this file

## Status (§9.1)

- `V1–V19`: **Tested** — applied to a clean PostgreSQL 16 by Flyway, and again by Testcontainers in the security
  run.
- Identity/authorisation HTTP behaviour: **Tested** — 26 security cases executed against a real database.
- CRM endpoints: **Implemented**; the context that serves them now starts, but no CRM HTTP test exists yet.
- Nothing is **Demonstrated** or **Deployed**.

## Open

- `D-011` empty integration suite; `D-012` Testcontainers version; `D-005` role-delete refusals untested.
- The proposed codes `users.manage_salespeople` and `crm.book_appointment` are still unapproved.

## Phase 1 slice 1 — Controller and Receptionist seeded (same day)

**Classification before work (§1a):** both roles *specified* (`MD-02`, `MD-03`, `SECURITY_DESIGN` §14) and
*absent* from the database. All ten non-proposed §14 codes exist (queried); `users.manage_salespeople` and
`crm.book_appointment` do not. No customer delete endpoint exists, so `customers.manage` grants Reception no
deletion. No frontend role map exists — the UI is driven by permission codes from `/me` — so there is no UI map
to update.

**Numbering.** The role seed is `V19_1` (Flyway version 19.1), not `V20`, so the tenancy plan keeps `V20–V23`
exactly as `MD-01`, the ERD and the backlog state it. This supersedes the "V20, tenancy shifts to V21–V24" line
written earlier in this entry.

**Changed:**

- `DECISIONS.md` — `ADR-093` (existing codes only; proposed codes wait).
- `SECURITY_DESIGN.md` — §4.3 rows `CONTROLLER` (10) and `RECEPTIONIST` (3); §14 seeded note.
- `backend/src/main/resources/db/migration/V19_1__seed_controller_receptionist.sql` — roles, grants, guard.
- `PermissionMatrixTest` — five cases: exact grant sets; Controller board/lead create/assign/customers/users;
  Controller refused user creation, role change (target's roles verified unchanged), roles and settings;
  Reception creates and reads customers; Reception refused board, lead read, lead create, lead assign, user list
  and user creation.
- `Customer.java` — `D-013`: the first HTTP lead-create test returned 500; `country` now carries its default.

**Run:** Flyway applied `V19_1` to the throwaway database (19 → 19.1, guard passed; CONTROLLER 10, RECEPTIONIST
3). `./gradlew test securityTest --rerun`: unit **71/71**, security **31/31**. `./gradlew build` successful.
`doc-lint` passes.

**Satisfies:** `TST-UAM-001` (cash is refused by construction — no `payment.*` code exists or is granted).
`TST-UAM-002` **partly**: the viewing-booking half needs `crm.book_appointment` and a booking endpoint, neither
of which exists.

**Status (§9.1):** both roles **Tested** at the API boundary. Not demonstrated in a browser: no admin UI shows them
yet beyond the existing role list.

**Observed, not fixed:** `D-014` — lead assignment is audited as `ROLE_ASSIGNED`.

## Tenancy design review (same day) — analysis only

The user approved the multi-dealership direction but asked for a full architecture and database scope review
**before** V20, with an explicit boundary: no migrations, no entity, authentication or authorisation change.

**Produced:** [TENANCY_DESIGN_REVIEW_2026-12-14](../engineering/TENANCY_DESIGN_REVIEW_2026-12-14.md) — the 13
required outputs and questions `TQ-1…TQ-13`.

**Inspected:** the live `V19_1` schema (40 tables, all FKs and unique indexes), Flyway history, `application*.yml`
(Hikari, `open-in-view: false`, Spring Session JDBC), transaction usage (15 `@Transactional` classes, one
`REQUIRES_NEW`, no `@Scheduled`), `CargemPrincipal`, `SecurityVersionFilter` (30 s cache), the API-key filter,
customer matching, `ADR-045…051`, `ADR-086`, `MULTI_TENANCY`, `SITES_AND_OPERATIONS`, ERD §6.0/§6a/§6b.

**Executed:** twelve RLS/`set_config` checks in a scratch database inside the throwaway container, which was then
dropped. All behaved as the design needs.

**Corrections to my own earlier advice:** "FORCE RLS without a new role" is insufficient — every environment
connects as `cargem`, a superuser with `BYPASSRLS`, which ignores RLS even when forced. `MULTI_TENANCY` §4 had
it right.

**Documentation conflicts found (not fixed; awaiting `TQ-1/2/12`):** one vs many dealerships per user
(`MULTI_TENANCY` §1, `SITE-R-7` vs ERD §6.0); per-site roles (`ADR-048`, `SITE-R-9`); `tenant_id` vs
`dealership_id`; `MULTI_TENANCY` §7 schedules tenancy as `V13–V16`; `V6` claims an app role with restricted
`audit_logs` grants that no migration creates.

## Tenancy design review, revision 2 (same day) — analysis only

**Direction received from the user** (called "proposed management direction"; recorded formally on final
approval): `TQ-1` multiple dealership memberships, explicit, with grants kept separate; `TQ-2` roles per
dealership and site access separate, with no per-site roles (supersedes in part `ADR-048` and `SITE-R-9`);
`TQ-12` `dealership_id` everywhere; `TQ-4a` four sites confirmed, default site Rainham as configurable data,
and the yard-area mapping to come from the user — **never invented**.

**Revision 2 adds:** a proposed ERD (mermaid), membership and site-access models
(`dealership_memberships.site_scope` ALL/LISTED plus `user_sites`, the name `ADR-048` already uses), dealership
role assignment (`user_roles.dealership_id`, composite FK to membership), illustrative DDL with constraints, a
revised policy function (explicit MEMBER/GRANT mode, grant only in read-only transactions), backfill implications
and a question ledger: 4 answered, 10 open, 5 new (`TQ-14…TQ-18`).

**Inspected for the role change:** `user_roles` is touched by `RoleRepository` (3 native queries),
`UserAdminService` (2 writes) and `AdminBootstrapService` (3 statements).

## Tenancy design review, revision 3 (same day) — analysis only

Further answers at 13:05: roles per dealership (agrees with 12:40); a site is where the vehicle physically is,
with purpose-driven moves (Beckton intake, Canning Town prep/repairs, Rainham reservations, Thames
overflow/tyres) and per-site latitude, longitude and configurable radius; existing leads → default site Rainham;
site codes confirmed, configurable from the back end; current users get all four sites; Cargem is both a
dealership and the product owner.

**Contradiction recorded, not resolved:** `TQ-1` was "multiple memberships" at 12:40 and "one dealership per user"
at 13:05. Logged as `TQ-1R`; the design supports either and nothing is chosen. New `TQ-19`: separate platform
capabilities from Cargem's dealership roles. Still open: `TQ-3b`, `TQ-5`, `TQ-7…11`, `TQ-13…18`.

## Tenancy design review, revision 4 (13:06)

The user resolved `TQ-1R`: *"Users belong to one dealership. And each dealer can have multiple sites."* The review now
uses one live membership per user (`uq_dm_one_live`), drops `is_default` and the member dealership switch, and closes
`TQ-18`. Cross-dealership grants are unchanged. `MULTI_TENANCY` §1 and `SITE-R-7` stand; ERD §6.0 is to be corrected
on approval. Only `TQ-19` now blocks V20.

## Tenancy design review, revision 5 (13:13) — platform authority

The user approved `TQ-19` as a management decision: platform powers only for designated individuals, through
separate platform permissions independent of dealership RBAC. Recorded as `MD-08` (approved). Assessed the
assignment model and recommended a separate catalogue plus per-person assignments (`ADR-094`, **Proposed**).
Finding: `V2`'s `ck_permissions_code` admits two-segment codes only, so the three-segment `platform.*` names cannot
live in `permissions` anyway. Review §11 covers identity/RBAC, membership, support access, RLS (`PLATFORM` mode with no
business-table branch), API, ERD and tests. New questions `TQ-20…TQ-26`; `TQ-22` blocks V20's seed.

**Reading chosen:** the owning documents (ERD, SECURITY_DESIGN, API_SPECIFICATION, MULTI_TENANCY, TESTING_STRATEGY)
are changed in the final-approval pass with the rest of the design, so none describes unapproved tables. Only the
approved decision (`MD-08`) and the proposed ADR are recorded now.

## Tenancy design review, revision 6 (13:19)

`TQ-22` approved: `platform.support_access.use` and `platform.audit.view` join the platform catalogue (eight codes).
`TQ-20` answered: first platform administrators Gulam Rabbani (System Administrator) and Ashikur Rahman (System
Architect), assigned at first start-up from a setting; their usernames are `TQ-20a`. Recorded in `MD-08`. No open
question now blocks V20; the complete design goes to the user for final review.

## V20 — tenancy foundation (13:43 approval)

**Approval.** `MD-09`: design revision 6 approved; V20 only. Three corrections applied to the review (rev 7):
site access never restricts lead visibility; global roles protected; support access by explicit allow list.

**Classification (§1a).** Dealerships, sites, memberships, site access, support grants and platform permissions were
*specified but not built*; `stock_locations` exists and is untouched. Nothing duplicated.

**Changed.**
- `backend/src/main/resources/db/migration/V20__tenancy_foundation.sql` — new: seven tables, seeds, existing-user
  memberships, `ck_permissions_not_platform` on `permissions` (additive), guard block.
- `backend/src/test/java/com/cargem/platform/TenancyFoundationSchemaTest.java` — new, 14 tests.
- `backend/src/test/java/com/cargem/platform/TenancyFoundationUpgradeTest.java` — new, 4 tests (V19_1 → V20 with users).
- Docs: review rev 7, ERD §6.0, `ADR-094` accepted, `MD-09`, `D-011` resolved, HANDOFF, CHANGELOG, SESSION_JOURNAL.

**Decisions taken while building (reported to the user).** `site_type` omitted — no approved values; an
`INVITED` account gets a `SUSPENDED` membership (the approval asked for status validation); the
`ck_permissions_not_platform` constraint was added so no dealership role can hold a `platform.*` code even by name.

**Tested.**
- Flyway 10.22 on a clean `postgres:16-alpine`: 21 migrations applied, at v20; 1 dealership, 4 sites, default
  RAINHAM, 8 platform codes, 0 assignments, 0 memberships, 47 tables. (Run before `ck_permissions_not_platform` was
  added; the final file on a clean database is covered by `TenancyFoundationSchemaTest`, whose Testcontainers database
  applies V1–V20.)
- Flyway on the V19_1 throwaway database seeded with 7 users (ACTIVE ×3 incl. no email, INVITED, SUSPENDED,
  DISABLED, deleted), re-run with the final file: applied; memberships ACTIVE ×3, SUSPENDED ×3, ENDED ×1, all `ALL`;
  the 39 pre-existing tables (Flyway history excluded) have identical row counts and content hashes before and after.
- `./gradlew integrationTest --rerun` 18/18; `./gradlew test --rerun` 71/71; `./gradlew securityTest --rerun`
  31/31; `./gradlew build` successful (spotlessCheck clean). Frontend not changed and not re-run.

**Limitations.** No application code reads the new tables. Users created after V20 (including the start-up admin)
get no membership until V22's code creates them — V21/V22 must backfill again. `MULTI_TENANCY`, `SECURITY_DESIGN`,
`API_SPECIFICATION`, `TESTING_STRATEGY` and ERD §6a/§6b (`tenant_id`) are not yet rewritten; they belong to the
V21/V22 pass. No database roles (`TQ-7`) yet. The V20 migration ran only on throwaway databases.

## V21 — dealership columns, and the activity log table (14:22)

**Request.** "start v21" (read as acceptance of V20); usernames `gulam`, `ashikur` (`TQ-20a`); log all user activity
efficiently for administrators, "for now, just add a table" (`MD-10`); and what the yard-area mapping needs.

**Inspected (§1a).** Rev 1 §6 migration plan (V21 = nullable D + transitional default), rev 7 §5 classification and
§8 backfill; every table at V20 (46 + Flyway); `V6` (audit_logs has BEFORE UPDATE/DELETE triggers — so the backfill
must not UPDATE audit rows); `stock_locations` seed (`V12`: four placeholder areas); `audit_logs` design.
Classification: dealership columns *specified, not built*; activity logging *absent* (audit_logs is a different
guarantee, not a duplicate).

**Key technique.** `ADD COLUMN … DEFAULT <Cargem id>` — PostgreSQL keeps a constant default in the catalogue, so
existing rows read Cargem with no rewrite and no UPDATE (the audit trigger never fires; instant on large tables), and
the unchanged application's inserts land in Cargem. V22 drops the defaults.

**Changed.**
- `backend/src/main/resources/db/migration/V21__dealership_columns.sql` — new.
- `backend/src/main/resources/db/migration/V21_1__user_activity_log.sql` — new.
- `backend/src/test/java/com/cargem/platform/TenancyColumnsTest.java` — new, 5 tests (unchanged app against V21).
- `backend/src/test/java/com/cargem/platform/TenancyColumnsUpgradeTest.java` — new, 4 tests (populated V20 → V21_1).
- `TenancyFoundationUpgradeTest` now targets exactly V20; `TenancyFoundationSchemaTest` yard-area check and cleanup
  (DELETE, because `audit_logs` now references grants) adjusted. No assertion weakened.
- Docs: ERD §6.0 (V21) and §6.0b (activity log), §6a/§6b `tenant_id` → `dealership_id` (19 places, `TQ-12`);
  `MD-10`, `ADR-095`; `MD-08`/`MD-09` updates; review `TQ-5`, `TQ-20a`.

**Tested.**
- `./gradlew integrationTest --rerun` 27/27; `./gradlew test --rerun` 71/71; `./gradlew securityTest --rerun` 31/31;
  `./gradlew build` successful.
- Throwaway database: V19_1 + 7 users → V20 → then a user, a customer, a lead and an audit row added → V21, V21_1
  applied. All 46 pre-existing tables identical on their original columns, except `dealership_memberships` (+1 row for
  the post-V20 user, `ACTIVE`). 28 tables carry `dealership_id`; the lead is CARGEM/RAINHAM; no audit row lacks a
  dealership; no yard area has a site; activity log empty; no platform assignment.

**Not done, deliberately.** Platform bootstrap for `gulam`/`ashikur` (separate application mechanism; touches
start-up admin code — awaiting the go-ahead now that the usernames exist). `dealership_settings` (rev 1 plan) —
deferred to the slice that reads it. Activity capture, viewing permission and partition maintenance (`MD-10`).

## V22 — dealership contract, and V22_1 yard areas (15:08 approval)

**Request.** "Rainham: Forecourt, Beckton: Prep Site B, Canning Town: Prep Site A, Thames: Storage Site, And yes I
approveV22" — V22 as described to the user (fields required, records kept within their own dealership, roles
checked per dealership, which changes how permissions work), and `TQ-5` answered.

**Inspected (§1a).** Every entity, repository and native query touching a dealership table; the identity chain
(principal, user-details service, session check, login policy, user and role administration, recovery,
invitation, bootstrap); the CRM services (lead, intake, customer, API keys); `IdentityPort` and its callers; the
review rev 7 §4/§8 and §10 test list. Classification: per-dealership scoping *specified, not built*; membership
admission *specified, not built*; yard areas *absent* (four placeholders only).

**Decided (recorded).** `ADR-096`: `@TenantId` with a resolver for CRM entities, explicit scoping for identity and
audit, `-1` when there is no dealership. Interim rule: a membership follows its account until memberships are
managed on their own. New users get `LISTED` site scope and no sites (`TQ-15`). Partner leads go to the default
site. `TQ-8` enforcement deferred to before a second dealership exists (reason in review §0.7). `TQ-5a` (the four
placeholders) left to the user.

**Changed.**
- Migrations (new): `V22__dealership_contract.sql`, `V22_1__yard_areas.sql`.
- Platform: `platform/api/tenancy/DealershipScoped.java`, `platform/internal/tenancy/DealershipTenantResolver.java`
  (new); `platform/config/CargemProperties.java`, `application.yml` (`BOOTSTRAP_ADMIN_DEALERSHIP`).
- Identity: `identity/api/IdentityPort.java`; `internal/repo/MembershipRepository.java` (new),
  `RoleRepository.java`, `UserRoleRepository.java`; `internal/domain/UserRole.java`;
  `internal/security/CargemPrincipal.java`, `PrincipalFactory.java` (new), `CargemUserDetailsService.java`,
  `SecurityVersionFilter.java`; `internal/service/LoginPolicy.java`, `AuthenticationService.java`,
  `UserAdminService.java`, `RoleAdminService.java`, `PasswordService.java`, `AccountRecoveryService.java`,
  `ActorDealership.java` (new), `AdminBootstrapService.java`, `BootstrapAdminInitialiser.java`,
  `IdentityPortAdapter.java`.
- Audit: `audit/api/AuditPort.java` (javadoc), `audit/internal/repo/AuditLog.java`,
  `audit/internal/service/AuditService.java`.
- CRM: `@TenantId` on `ApiClient`, `Customer`, `CustomerVehicleInterest`, `Lead` (+ `siteId`), `LeadAssignment`,
  `LeadIntake`, `LeadMessage`, `LeadSource`, `LeadStageHistory`, `LostReason`, `PipelineStage`; `ApiKeyService`,
  `LeadIntakeService`, `LeadService`.
- Tests: new `CrmDealershipIsolationTest` (8), `IdentityDealershipIsolationTest` (7), `TenancyContractSchemaTest`
  (6), `TenancyContractUpgradeTest` (8), `support/SecondDealership.java`; `LoginPolicyTest` +2;
  `TestUserFactory` (memberships, `createActiveIn`, `createActiveWithoutMembership`); `EscalationTest` role insert;
  `TenancyColumnsTest`, `TenancyColumnsUpgradeTest` (now targets V21_1), `TenancyFoundationSchemaTest` (yard areas
  and cleanup). No assertion weakened.
- Config: `.env.example`, `docker/compose.yml`.
- Docs: `DECISIONS` (`ADR-096`), `MANAGEMENT_DECISIONS` (`MD-09`), `TENANCY_DESIGN_REVIEW` (§0.7, `TQ-5`, `TQ-5a`),
  `ERD` (§3.5, §4.3, §6.0, §7.4, §13; and the repair below), `MULTI_TENANCY` (§3.1, §3.2, §7 as built),
  `SECURITY_DESIGN` (§3.2, §4.1), `TESTING_STRATEGY` (§4.8 note), `CICD_STRATEGY`, `DEFECT_REGISTER` (`D-015`…`D-017`),
  `HANDOFF`, `CHANGELOG`, `SESSION_JOURNAL`.

**Found and fixed on the way.**
- The session check recursed (`StackOverflowError`) when Spring Session opened a transaction to load the security
  context: the resolver now answers "no dealership" to that inner, session-table-only read.
- Administrator recovery (temporary password, second-factor reset, invitation, reset email) accepted any user id:
  now limited to the administrator's own dealership, `404` otherwise.
- `D-016`: every partner intake had failed with 500 (audit actor `0` vs the users key). Fixed in `AuditService`.
- **ERD repair:** the V21 session's edit had pasted a second copy of the ERD's first 700 lines into §6.0b (a `` $` ``
  in a Perl replacement). Restored; the file now differs from V20's only by the intended V21 and V22 changes.

**Found, not fixed (needs approval).** `D-015`: a refused sign-in rolls back its own failure count, attempt row
and audit row, so lockout never engages. Pre-existing (`e2df4ef`). It is a sign-in change (§11.2). `D-017`: staff
lead creation audited as `USER_UPDATED` (low).

**Tested.**
- Throwaway database: V21_1 plus a late user without a membership, a role row and a session → V22, V22_1 applied.
  Full per-table snapshot: only `dealership_memberships` (+1, `SUSPENDED`), `spring_session` (1 → 0) and
  `stock_locations` (4 → 8) differ. Nullable dealership columns only on the three audit/activity tables; no
  defaults; both new keys; four areas at their sites, placeholders at none.
- `./gradlew test --rerun` 73/73; `./gradlew integrationTest --rerun` 41/41; `./gradlew securityTest --rerun`
  46/46; `./gradlew build spotlessCheck --rerun` successful; `node scripts/doc-lint.mjs` all checks passed.
  Re-run on the final tree before the commit: same counts, all green.

**Status (§9.1).** V22/V22_1 **Implemented and Tested** (automated). **Not demonstrated** in a browser: the only
visible change is that everyone signs in again. **Not deployed**; not applied to any real database.

**Not done, deliberately.** `V23` (RLS), the platform bootstrap for `gulam`/`ashikur`, platform APIs, site-access
management, membership management as its own screen, `TQ-8` enforcement, activity capture.

## D-015 fix, yard retirement, platform bootstrap (16:00 approval)

**Request.** "1. Fix a security bug you found 2. Retire it 3. Yes, build the one-time setup that makes gulam and
ashikur platform administrators", plus: update changelog and handoff, push to both GitHub repositories, and report
what must be done before development starts.

**Inspected.** `AuthenticationService.authenticate` (refusal path), `V12`/`V22_1` yard areas, review §11.3–§11.5
and `TQ-20`, `BootstrapAdminInitialiser`, the audit catalogue (`SECURITY_DESIGN` §7.2), `application.yml` Flyway
settings.

**Changed.**
- `D-015`: `AuthenticationService.authenticate` is `@Transactional(noRollbackFor = DomainException.class)`.
  New `AuthenticationTest.refusalsAreRecordedAndLock`; `IdentityDealershipIsolationTest` asserts the
  `NO_ACTIVE_MEMBERSHIP` audit rows it previously could not.
- `TQ-5a`: `V22_2__retire_placeholder_yard_areas.sql` sets the four `V12` placeholders inactive (rows kept), with
  guards. `TenancyContractUpgradeTest` targets 22.2.
- `TQ-20`: `PlatformBootstrapService` + `PlatformBootstrapInitialiser` (new), `BOOTSTRAP_PLATFORM_ADMINS`
  (`CargemProperties`, `application.yml`, `.env.example`, `docker/compose.yml`, `CICD_STRATEGY`), audit action
  `PLATFORM_PERMISSION_ASSIGNED` (`AuditAction`, `SECURITY_DESIGN` §7.2). Rules: once ever, at least two names, all
  or nothing, existing active members only, no account created, security version bumped. `PlatformBootstrapTest`
  (4).
- Docs: `DEFECT_REGISTER` (`D-015` fixed), `SECURITY_DESIGN` §3.2, `ERD` §6.0/§13, `TENANCY_DESIGN_REVIEW`
  (`TQ-5a`, §11.3 as built), `MANAGEMENT_DECISIONS` `MD-09`, new `READINESS_BEFORE_DEVELOPMENT_2026-12-14.md`.

**Tested.** `./gradlew spotlessApply test integrationTest securityTest build spotlessCheck --continue --rerun`:
exit 0; test 73/73, integrationTest 41/41, securityTest 51/51, 0 skipped. `node scripts/doc-lint.mjs`: all checks
passed.

**Limitation.** The principal does not yet read platform permissions and no platform endpoint exists, so the two
assignments confer nothing usable until those are built. `gulam` and `ashikur` must exist as active accounts first.

**Status (§9.1).** Implemented and Tested (automated). Not demonstrated, not deployed.

## Next action

Follow `READINESS_BEFORE_DEVELOPMENT_2026-12-14.md` §6: user reviews and merges `docs/rebaseline`; back up and migrate
the local database (starting the app applies V20–V22_2 automatically); create `gulam`/`ashikur`; browser
walkthrough; enforce `TQ-8`; then CRM core on the unblocked parts. **Not authorised:** V23, platform APIs, activity
capture, applying migrations to any real database.

## Q-073 and Q-077 answered (16:33)

Recorded, not built. `Q-073`: a lead becomes a deal at zero balance (deposit paid, car bought, nothing due); deals
in their own table; leads linked to inventory vehicles so managers can count leads per car for purchasing
(planned `lead_vehicles`). `Q-077`: source weight sets the order, not the frequency; equal weights round-robin across
the sales team; with nobody eligible the leads wait and the dispatcher re-checks every 10 minutes until a manager
stops it. New follow-ups `Q-080` (more than one deal per lead) and `Q-081` (eligibility, exact weights or bands,
stop control). Files: `CLARIFICATION_REGISTER`, `MANAGEMENT_DECISIONS` `MD-06`, `CRM_MODULE_PLAN_2026-12-11`,
`READINESS_BEFORE_DEVELOPMENT_2026-12-14`, `CHANGELOG`, `HANDOFF`. `doc-lint` passed. Next action unchanged, plus
`Q-080`/`Q-081` to the user.

## Q-080 and Q-081 answered (16:41)

Recorded, not built. `Q-080`: one deal per lead; a second purchase always needs a new lead. `Q-081`: eligible =
sales role only, working today, not on holiday, below a configurable open-lead cap (default 15); "same weight" means
exactly equal; stopping is the existing on/off setting (`MD-06`). Found: the new system has no rota or holiday data
yet, so automatic assignment depends on the HR rota/holiday work. Files: `CLARIFICATION_REGISTER`, `MD-06`,
`CRM_MODULE_PLAN_2026-12-11`, readiness report, `CHANGELOG`, `HANDOFF`. `doc-lint` passed.

## End of day (16:50)

User: "push all the changes in git repo, will develop feature tomorrow". `HANDOFF` §0.00 written as the start point for
2026-12-15; all commits pushed to `origin` and `office`. Next action: HANDOFF §0.00 list, item 1.
