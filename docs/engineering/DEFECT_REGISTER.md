# Defect Register

> **Purpose:** record defects found while working, whether or not they are fixed, so none is lost in a chat log.
> A defect that is fixed stays listed with its resolution and evidence — the register is a history, not a
> to-do list.
>
> **GitHub status:** the governance brief requires one issue per defect. This environment has **no `gh` CLI and
> no API token**, so issues cannot be filed from here. Each entry that is ready to file has a matching body in
> [`docs/engineering/issues/`](./issues/), written to be pasted verbatim. **No issue is claimed to exist.**
> A defect is only closed in GitHub when someone files it there and closes it.

---

## D-001 — The backend did not compile at `HEAD`

| | |
|---|---|
| **Found** | 2026-12-08 · **Severity** Blocker · **Status** **FIXED** |
| **Where** | `RoleAdminController.delete` → `RoleAdminService.delete(long)` |

`RoleAdminController` called `service.delete(id)` at `HEAD`. No such method had ever existed, so
`./gradlew build` failed with `cannot find symbol`. `EP-ROLE-005` **is** specified, so the correct fix was to
implement the service method, not to remove the endpoint.

**Resolution.** Implemented `RoleAdminService.delete`: 404 for an unknown role, `SYSTEM_ROLE_IMMUTABLE` for a
system role, `ROLE_IN_USE` (409) while any user holds it, then delete its grant rows and the role, and record
`ROLE_DELETED`.

**Evidence.** `./gradlew build` → `BUILD SUCCESSFUL`. Behavioural tests still absent → **D-005**.

---

## D-002 — `npm run lint` cannot run

| | |
|---|---|
| **Found** | 2026-12-08 · **Severity** High · **Status** **FIXED** |
| **Where** | `frontend/package.json`, `frontend/eslint.config.js` |

The script `"lint": "eslint . --max-warnings 0"` existed, but `eslint` was not installed and there was no
configuration, so it printed `'eslint' is not recognized`.

**Resolution.** Installed and configured a real toolchain rather than deleting the script:

- `eslint@9` with flat config, `@eslint/js`, `typescript-eslint@8`,
  `eslint-plugin-react-hooks`, `eslint-plugin-react-refresh`, `eslint-plugin-jsx-a11y`, `globals`
- `frontend/eslint.config.js` ignores build output and the generated client, applies the recommended JS and TS
  sets, React hooks, React Fast Refresh and accessibility rules, allows `_`-prefixed unused parameters, and
  gives Node globals to `e2e/`, config files and `scripts/`
- Three genuine findings were fixed rather than suppressed:
  1. `formatDate` lived inside `UsersPage` and was imported by `UserDetailPage` — moved to `src/lib/format.ts`
     as `AGENTS.md` §7 requires, which also removed a Fast Refresh violation
  2. `autoFocus` on the login identifier field failed `jsx-a11y/no-autofocus`; removed
  3. Node tooling scripts were being linted with browser globals; scoped correctly

**Evidence.** `cd frontend && npm run lint` → exit 0, **0 errors, 0 warnings**. `npm run build` and `npm test`
still pass.

---

## D-003 — `npm test` was permanently red

| | |
|---|---|
| **Found** | 2026-12-08 · **Severity** Medium · **Status** **FIXED** |
| **Where** | `frontend/vite.config.ts` |

Vitest had no `include`/`exclude`, so it collected `e2e/*.spec.ts` and failed with
`Playwright Test did not expect test.describe() to be called here`.

**Resolution.** `include: ["src/**/*.{test,spec}.{ts,tsx}"]`, `exclude: [node_modules, dist, e2e]`,
`passWithNoTests: true` so the command is honest when there is nothing to run.

**Evidence.** `npm test` → 13/13. The frontend now has one real suite (`tokens.test.ts`) instead of none.

---

## D-004 — `./gradlew checkstyleMain` does not exist

| | |
|---|---|
| **Found** | 2026-12-08 · **Severity** Low · **Status** **FIXED (documentation corrected)** |
| **Where** | `AGENTS.md` §3 |

**Investigation.** Checkstyle was never configured:

- `backend/build.gradle.kts` applies `java`, Spring Boot, dependency-management and **Spotless** — no Checkstyle
  plugin
- `glob checkstyle*.xml|properties` → **no files**
- `./gradlew tasks --all | grep checkstyle` → **no task**

So the documented command could never have worked.

**Resolution.** Corrected `AGENTS.md` to reference the tasks that exist. Formatting is already enforced by
Spotless (`googleJavaFormat 1.22.0`, `removeUnusedImports`, `trimTrailingWhitespace`, `endWithNewline`), which
is a formatting tool, not a rules engine. Adding Checkstyle would be a new quality gate with its own ruleset
decision, so it is **not** claimed here; if wanted, it needs its own record.

**Evidence.** `./gradlew spotlessApply` → `BUILD SUCCESSFUL`; `./gradlew build` → `BUILD SUCCESSFUL`.

---

## D-005 — Role create/delete refusals have no behavioural test

| | |
|---|---|
| **Found** | 2026-12-08 · **Severity** Medium · **Status** **OPEN** |
| **Where** | `RoleAdminService.delete`, `RoleAdminService.create` |

`delete` implements three refusals that are the whole point of the endpoint, and none is asserted. In a system
where a wrong refusal is a lockout and a wrong permit is an escalation, this belongs in the permission matrix.

**Proposed resolution.** Integration tests: system role → 403 `SYSTEM_ROLE_IMMUTABLE`; role with a holder → 409
`ROLE_IN_USE`; unknown id → 404; custom role with no holders → 204 plus a `ROLE_DELETED` audit row.

---

## D-006 — No password recovery for an account without an email — **RESOLVED by decision**

| | |
|---|---|
| **Found** | 2026-12-08 · **Approved** 2026-12-08 · **Status** **RESOLVED — implemented** |
| **Decision** | Administrator-assisted account recovery (`ADR-075`) |
| **Where** | `AccountRecoveryService`, `AuthenticationService`, `LoginPolicy`, `Totp`, `RestrictionPolicy` |

**The defect.** With email optional (`ADR-073`), an account with no address could not receive an invitation or
reset link and had **no** recovery path.

**The approved decision, implemented.**

1. An email address is never required to create an employee account.
2. Normal authentication is company username + password + **TOTP**.
3. Initial credentials and forgotten passwords are issued by an authorised administrator as a **temporary
   credential** — single-use, expiring, and forcing a change at the next sign-in.
4. A lost authenticator requires an **administrator-authorised reset** and re-enrolment.
5. **Every recovery action is audited**, without the credential or secret.

**What this changed in code.**

| Area | Change |
|---|---|
| Schema | `V15`: `totp_secret`, `totp_enrolled_at`, `totp_required`, `totp_last_step`, `password_expires_at` |
| TOTP | `Totp` — RFC 6238/4226, 6 digits, 30 s, ±1 step, replay-protected by stored step |
| Decision | `LoginPolicy` — pure, exhaustive matrix |
| Confinement | `RestrictionPolicy` + `RestrictedSessionFilter` — a restricted session reaches only its allow-list |
| Recovery | `AccountRecoveryService` — issue temporary credential, reset factor, enrol, confirm |
| API | `EP-AUTH-011…014`; login gains `totpCode`; responses gain `restriction` |
| Audit | `TOTP_ENROLLED`, `TOTP_RESET`, `TOTP_REQUIREMENT_CHANGED`, `TEMPORARY_PASSWORD_ISSUED` |
| UI | Login code field; admin "Issue temporary password" and "Reset authenticator"; second-factor status |

**Residual limitation, recorded not hidden.** The TOTP secret is **not encrypted at rest**
(`SECURITY_DESIGN` AR-08). Database or backup access yields the second factor. Encryption depends on key
management (`OD-009`) and is required before production — tracked as `RISK-TOTP-1`.

**Evidence.** See §Test evidence below.

---

## D-007 — The application could not start against PostgreSQL: CHAR columns mapped as VARCHAR

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Critical · **Status** **FIXED** |
| **Where** | `ApiClientKey.keyHash`, `LeadIntake.requestHash` (`V18`, `CHAR(64)`); `Customer.country` (`V19`, `CHAR(2)`) |

`spring.jpa.hibernate.ddl-auto: validate` refused all three columns, so the Spring context failed on boot. Every
`@SpringBootTest` failed; the unit suite never boots the context and did not notice.

**Resolution.** Mapped as `@JdbcTypeCode(SqlTypes.CHAR)`. No migration: the applied schema is left exactly as it
is and `V20` stays free for tenancy. `V9` chose to *retype* a hash column to `VARCHAR` for the same mismatch; a
later migration may do the same for `V18`, which is a schema change and is not taken here.

## D-008 — `IdentityPort` had no implementation

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Critical · **Status** **FIXED** |
| **Where** | `com.cargem.identity.api.IdentityPort`, required by `LeadService` |

The CRM core depends on the identity port; nothing implemented it, so `LeadService` could not be created and the
context failed. **Resolution.** `identity.internal.service.IdentityPortAdapter`: the current user comes from the
session principal (the same permission set `@PreAuthorize` evaluates); roles and per-user permissions are read
from the database.

## D-009 — `LoginAttemptRepository.countRecentFailures` referenced a removed attribute

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** High · **Status** **FIXED** |
| **Where** | `LoginAttemptRepository` |

The JPQL still named `emailAttempted`, renamed to `identifierAttempted` in `V13`. Spring validates derived
queries on start-up, so the context failed. The method has no caller. **Resolution.** Query points at
`identifierAttempted`.

## D-010 — Security-suite fixtures predated `ADR-073`/`ADR-075`

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** High · **Status** **FIXED** |
| **Where** | `support/HttpSession`, `support/TestUserFactory`, `support/ReferenceIds`, three payloads in the suites |

Login and forgot-password sent `email` where the contract takes `identifier`; two-character usernames broke
`ck_users_username_format`; session counting looked up the email as the principal name; and test users had no
second factor, so every session was restricted. **Resolution.** The fixtures enrol a real TOTP secret and sign in
with a never-reused code; payloads use `identifier`/`username`. **No assertion was changed or removed.**

## D-011 — `integrationTest` is an empty suite

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Medium · **Status** **RESOLVED 2026-12-14** (V20 tests carry the tag) |
| **Where** | `backend/build.gradle.kts` `integrationTest` |

The task selects `@Tag("integration")`, and no test carries that tag. It reports `BUILD SUCCESSFUL` with **zero
tests**, which reads as a pass. **Proposed resolution.** The first tenancy isolation tests carry the tag; until
then report the suite as "no tests", never as passing.
**Resolution.** `TenancyFoundationSchemaTest` (14) and `TenancyFoundationUpgradeTest` (4) are tagged `integration`;
`./gradlew integrationTest --rerun` ran 18 tests, 18 passed (2026-12-14).

## D-012 — Testcontainers 1.21.0 cannot reach Docker Engine 29

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Medium · **Status** **OPEN (workaround on one machine)** |
| **Where** | `testRuntimeClasspath`: Testcontainers 1.21.0, docker-java 3.4.2 |

docker-java defaults to Docker API 1.32; Engine 29 accepts 1.40 and above, so Testcontainers reports "Could not
find a valid Docker environment" although Docker is running. **Workaround (machine-local, not in the repo):**
`%USERPROFILE%\.docker-java.properties` containing `api.version=1.44`. **Proposed resolution:** move to a
Testcontainers release that negotiates the version. That is a dependency-version change and waits for approval
(§2, §11.2).

## D-013 — Creating a lead for a new customer failed with 500 since `V19`

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Critical · **Status** **FIXED** |
| **Where** | `Customer.country`; every path that builds a `Customer` outside `CustomerProfileService` |

`V19` made `customers.country` `NOT NULL DEFAULT 'GB'`. Hibernate inserts every mapped column, so a `Customer`
built by `POST /crm/leads` (and the intake path) inserted an explicit `NULL` and the database refused it. Found by
the first HTTP test of lead creation. **Resolution.** The entity carries the column's default (`"GB"`) and the
setter falls back to it; `CustomerProfileService` already defaulted the same way.

## D-014 — Lead assignment is audited as `ROLE_ASSIGNED`

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Low · **Status** **FIXED 2026-12-15** (M1-2; test `CrmDealershipIsolationTest.staffCreatedLeadIsAuditedAsLeadCreated`) |
| **Where** | `LeadService.assign` |

The audit row for a lead assignment uses the role-assignment action, so an audit search for role changes returns
lead assignments too. The `lead_assignments` history row itself is correct. **Proposed resolution:** use the lead
assignment action from `SECURITY_DESIGN` §7.2 (or add it there first) in the Phase 2 assignment-history slice.

## D-015 — A refused sign-in is rolled back whole: no failure count, no attempt row, no audit row

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** High · **Status** **FIXED 2026-12-14** (fix approved by the user 16:00) |
| **Where** | `AuthenticationService.authenticate` (`@Transactional`, throws `DomainException` on refusal) |

`authenticate` records the refusal — `registerFailedLogin`, the `login_attempts` row and `AUTH_LOGIN_FAILED` — and
then throws `INVALID_CREDENTIALS` inside the same transaction. The exception rolls all three back. So the lockout
after repeated failures never engages, `login_attempts` never holds a failure, and no refused sign-in reaches the
audit trail. The per-username request throttle in `AuthController` (10 per 5 minutes) is in memory and still
works; it is the only brake today. Present since `e2df4ef` (`D-006`); not caused by V22.

**Evidence.** A probe test on 2026-12-14: three wrong-password sign-ins each returned `401`, then
`users.failed_attempts = 0`, `login_attempts = 0`, `AUTH_LOGIN_FAILED` rows `= 0`. The same code is at `HEAD`.

**Resolution (16:00).** `authenticate` is `@Transactional(noRollbackFor = DomainException.class)`: a refusal commits its failure count, attempt row and audit row, and still returns the uniform `INVALID_CREDENTIALS`. `AuthenticationTest.refusalsAreRecordedAndLock` proves five refusals leave five attempt rows, five `AUTH_LOGIN_FAILED` rows, one `LOGIN_LOCKED` and a lock that refuses even the right password; `IdentityDealershipIsolationTest` now asserts the `NO_ACTIVE_MEMBERSHIP` audit rows.

**Proposed resolution.** Keep the refusal's writes when refusing: `@Transactional(noRollbackFor =
DomainException.class)` on `authenticate`, or record the failure in a `REQUIRES_NEW` step. Add the test the
isolation suite could not write: a refused sign-in leaves its audit row (`NO_ACTIVE_MEMBERSHIP` included) and a
failure count, and the fifth failure locks the account.

## D-016 — Every partner intake failed with 500: audit actor `0` violated the users foreign key

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Critical · **Status** **FIXED** |
| **Where** | `LeadIntakeService` → `AuditService.recordForActor(0L, "api:…")` |

A partner client is not a user, so the intake recorded its audit row with actor id `0`.
`audit_logs.actor_user_id` references `users(id)`; the insert failed, the repository call marked the transaction
rollback-only, and the intake answered `500` with nothing saved. Found by the first end-to-end intake test
(`CrmDealershipIsolationTest`). **Resolution.** `recordForActor` records no user id for an actor id of `0` or less;
the actor stays named by its `api:<client>` label. The contract is written on `AuditPort.recordForActor`.
**Related risk, not changed:** any failed audit insert marks the caller's transaction rollback-only, although
`AuditService` logs and swallows the exception — so an audit failure always fails the business action.

## D-017 — Creating a lead is audited as `USER_UPDATED`

| | |
|---|---|
| **Found** | 2026-12-14 · **Severity** Low · **Status** **FIXED 2026-12-15** (M1-2; test `CrmDealershipIsolationTest.staffCreatedLeadIsAuditedAsLeadCreated`) |
| **Where** | `LeadService.create` |

Staff-created leads are audited with action `USER_UPDATED` (entity type `LEAD`, reason "lead created"); partner
intake uses `LEAD_CREATED`. An audit search by action misses staff-created leads. Same family as `D-014`.
**Proposed resolution:** use `LEAD_CREATED`, in the same slice as `D-014`.

---

## Test evidence

**2026-12-14 baseline (executed, Docker Engine 29, PostgreSQL 16):** `./gradlew test` 71/71 pass;
`./gradlew securityTest` 26/26 pass after `D-007…D-010`; `./gradlew integrationTest` **0 tests** (`D-011`);
`spotlessCheck` clean; Flyway `V1–V19` applied to a clean database; frontend `npm run build` clean,
`npm test` 13/13, `npm run lint` 0 warnings. Detail in `docs/journal/2026-12-14-baseline-verification.md`.
After Phase 1 slice 1 (`V19_1`): `./gradlew test` 71/71, `./gradlew securityTest` **31/31**, `./gradlew build`
successful.
After `V22` (2026-12-14, final tree): `./gradlew test` **73/73**, `integrationTest` **41/41**, `securityTest` **46/46**,
`build` and `spotlessCheck` successful, `doc-lint` passed. `D-015` fixed afterwards; see the final counts in the 16:00 journal section.

*Historical, 2026-12-08:* `backend/src/test/java` — 55 tests, all passing (`./gradlew test`):

| Suite | Cases | Covers |
|---|---|---|
| `TotpTest` | 9 | RFC 4226 published vectors for counters 0–9, Base32 round-trip, ±1 step drift, malformed input refused, replay window, provisioning URI |
| `LoginPolicyTest` | 13 | The full decision matrix: wrong password, disabled, expired temporary credential, missing/wrong/replayed code, valid code, must-enrol, waived, must-change-password precedence |
| `RestrictionPolicyTest` | 7 | Allow-list per restriction, unknown restriction fails closed, always-reachable set, authority discovery |
| `UserAccountRecoveryTest` | 11 | Temporary credential single-use, expiry at the exact deadline, cleared on change, replaces on re-issue, clears lockout; enrolment not trusted until confirmed; reset clears everything; security version bumps |
| `PermissionsCatalogTest` | 5 | 44 codes, every constant catalogued, every code reachable |
| `MoneyTest`, `ModuleBoundaryTest` | 12 | Unchanged regression |

`frontend` — 13 tests passing (`npm test`), lint 0/0 (`npm run lint`), typecheck and build clean.

**Not yet automated**, and therefore still open in the integration suite: the HTTP-level assertions for
`EP-AUTH-011…014` (403 on a restricted session, the temporary password appearing in no audit row). The pure
logic that decides those outcomes is fully covered; the wiring is not. See `D-005` for the same gap in role
administration.

---

*Last updated: 2026-12-08.*
