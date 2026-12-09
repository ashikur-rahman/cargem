# Session 2026-12-08 (third) — username identity and the 44-code permission catalog

> **Goal:** implement the two decisions the client gave — **B** (username column, either identifier) and
> **A** (seed all 44 permissions now).
> **Status:** complete. Migrations verified against a real PostgreSQL 16, backend and frontend build green.

## 1. Username is now the sign-in identity (`ADR-073`)

`users.email` was `CITEXT NOT NULL UNIQUE` and the login, principal name, session revocation and audit actor
were all keyed on it. The brief requires that a personal email is never mandatory for login or recovery.

`V13` adds `username CITEXT NOT NULL`, backfills it, adds a unique constraint and a format check, and makes
`email` nullable. `login_attempts.email_attempted` became `identifier_attempted`.

| Aspect | Before | After |
|---|---|---|
| Sign-in identity | email | **username** |
| Principal name / revocation key | email | **username** |
| Login payload | `{email, password}` | `{identifier, password}` |
| Email | `NOT NULL` | **optional** |

**The namespace rule.** `ck_users_username_format` forbids `@` in a username, so the username and email
namespaces are **disjoint**. Resolution is username-first with no ambiguity and no precedence rule to remember.
The constraint removes a class of bug instead of adding a guard.

**The backfill, and a bug in it.** Lowercase **first**, then strip characters outside `[a-z0-9._-]`, then trim
punctuation, then de-duplicate by row number. My first version sanitised *before* lowercasing, so `J.Smith`
became `.mith`. Caught by seeding realistic rows and reading the output. Now verified:

```
john.smith@cargem.co.uk  -> john.smith
john.smith@hiltop.co.uk  -> john.smith2   (collision)
J.Smith@cargem.co.uk     -> j.smith       (uppercase)
@weird.local             -> user          (nothing usable)
ab@x.co                  -> user2         (too short)
```

**The gap this opens, stated plainly.** An account with no address cannot receive an invitation or reset link.
Those endpoints now return `EMAIL_REQUIRED` (422) instead of mailing nowhere, and `forgot-password` still
returns 202 so nothing leaks — but **self-service recovery does not exist for such an account** until TOTP.
Filed as `D-006`; it needs a decision, not a silent patch.

## 2. All 44 permissions seeded (`ADR-074`)

`V14` adds the 13 codes that `SECURITY_DESIGN §4.2` specified but `V5` never seeded, and grants them exactly as
§4.3 lists. `V5` is applied and was **not** edited; its guard and its "31 codes" comment are now historical and
`V14` carries its own guard.

| Role | Before | After |
|---|---|---|
| `SYSTEM_ADMIN` | 31 | **44** |
| `SALES_MANAGER` | 14 | **24** |
| `SALES_EXECUTIVE` | 6 | **11** |
| `FINANCE_OFFICER` | 10 | **13** |
| `DIRECTOR` / `INVENTORY_MANAGER` / `STOCK_CONTROLLER` / `HR_MANAGER` / `EMPLOYEE` | — | unchanged, by design |

`DIRECTOR` deliberately does **not** take the CRM or documents codes. That is a business decision, recorded so
nobody "fixes" it by accident.

**The Java half is the half that matters.** `Permissions` gained 13 constants and `PermissionsCatalogTest` now
asserts 44. Without that, a permission could exist in the database and be unreachable in code — denying
everyone silently, with no error anywhere.

## 3. The backend did not compile at `HEAD` (`D-001`)

Running the build revealed `RoleAdminController.delete` calling `RoleAdminService.delete(long)`, which had never
existed. `EP-ROLE-005` *is* specified, so the right fix was to implement the method: 404 unknown, 403
`SYSTEM_ROLE_IMMUTABLE`, 409 `ROLE_IN_USE` while held, then delete grants and role, audit `ROLE_DELETED`.

This means **any earlier claim that the backend was green was wrong.** It was found by building, not by reading.

## 4. Migrations verified against real PostgreSQL, not just reviewed

Docker Desktop was started and a throwaway `postgres:16-alpine` ran every migration from `V1` to `V14`:

- fresh database: all 14 apply, `permissions=44`, every role count matches §4.3 exactly
- `username` `NOT NULL`, `email` nullable, `identifier_attempted` present
- constraints reject `has@at`, `ab`, `UPPER`; a `NULL` email inserts; a duplicate username is rejected
- **upgrade path**: `V1..V12`, seed realistic users, then `V13..V14` — backfill correct, 5/5 distinct, 0 nulls

The container was removed afterwards.

## 5. Verification

```
backend  ./gradlew build           BUILD SUCCESSFUL (compile, tests, spotless)
         ./gradlew test            17/17 pass, including the 44-code catalog test
frontend npm run build             clean
         npm test                  13/13 pass
         npx tsc -b                clean
docs     node scripts/doc-lint.mjs All checks passed — 44 permissions
```

## 6. Files changed

**Migrations** — `V13__username_identity.sql`, `V14__permission_catalog_44.sql` (new).

**Backend** — `UserAccount`, `LoginAttempt`, `UserAccountRepository`, `CargemPrincipal`,
`CargemUserDetailsService`, `SecurityVersionFilter`, `AuthenticationService`, `PasswordService`, `AuthController`,
`AuthDtos`, `AdminDtos`, `UserAdminService`, `RoleAdminService`, `AdminBootstrapService`,
`BootstrapAdminInitialiser`, `CargemProperties`, `ErrorCode`, `Permissions`, `PermissionsCatalogTest`,
`TestUserFactory`, `application.yml`.

**Frontend** — `features/auth/{api,hooks,types}.ts`, `routes/login/LoginPage.tsx`,
`features/admin/{api,types}.ts`, `routes/admin/UsersPage.tsx`, `routes/admin/UserDetailPage.tsx`.

**Docs** — `ADR-073`, `ADR-074`, `ERD` §3.1/§3.9, `API_SPECIFICATION` EP-AUTH-001, `SECURITY_DESIGN` §4.2/§4.3
counts, new `docs/engineering/DEFECT_REGISTER.md`.

**Infrastructure** — `docker/compose.yml` gained `BOOTSTRAP_ADMIN_USERNAME`.

## 7. Open, in priority order

1. **`D-006`** — no password recovery for an account without an email. Needs TOTP or a policy decision.
2. **`D-002`** — `npm run lint` cannot run; ESLint is declared but not installed.
3. **`D-005`** — role create/delete refusals have no behavioural test.
4. **`D-004`** — `checkstyleMain` does not exist despite `AGENTS.md`.
5. **2FA** — Phase 1 §5 is entirely unbuilt; `V13` makes usernames usable but not yet TOTP-protected.

## 8. Next step

Both client decisions are implemented and verified. The remaining Phase 1 blockers are now **not** identity or
permissions: they are the TOTP enrolment flow and the ESLint toolchain decision.
