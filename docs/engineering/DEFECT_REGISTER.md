# Defect Register

> **Purpose:** record defects found while working, whether or not they are fixed, so none is lost in a chat log.
> A defect that is fixed stays listed with its resolution — the register is a history, not a to-do list.
> **Why a file rather than an issue:** the governance brief requires a GitHub issue per defect, but this
> environment has no `gh` CLI or API token. These entries are written so they can be filed verbatim once a
> token is available. **They are not closed until they exist as issues.**

---

## D-001 — The backend did not compile at `HEAD`

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | **Blocker** — the delivered foundation could not be built |
| **Where** | `RoleAdminController.delete` → `RoleAdminService.delete(long)` |
| **Status** | **FIXED** |

`RoleAdminController` called `service.delete(id)` at `HEAD`. No such method had ever existed in
`RoleAdminService`, so `./gradlew build` failed with `cannot find symbol`. The endpoint
`EP-ROLE-005 DELETE /roles/{id}` **is** specified in `API_SPECIFICATION`, so the correct fix was to implement
the service method, not to remove the call.

**Resolution.** Implemented `RoleAdminService.delete`: 404 for an unknown role, `SYSTEM_ROLE_IMMUTABLE` for a
system role, `ROLE_IN_USE` (409) while any user holds it, then delete its grant rows and the role, and record
`ROLE_DELETED`. Covered by the existing build; **no behavioural test yet** — see D-005.

**Why it matters.** This means any earlier statement that the backend was green was wrong. It was found by
running the build in this session, not by reading the code.

---

## D-002 — `npm run lint` cannot run at all

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | High — the PR template requires a passing lint |
| **Where** | `frontend/package.json` |
| **Status** | **OPEN** |

The script `"lint": "eslint . --max-warnings 0"` exists, but `eslint` is not in `devDependencies` and there is
no `eslint.config.*`. Running it prints `'eslint' is not recognized`.

**Why it is not fixed here.** Adding ESLint and its plugins is a dependency change, and `AGENTS.md` §2 forbids
adding a dependency without a recorded decision. It would also surface an unknown number of existing
violations, which is a piece of work in its own right.

**Proposed resolution.** Add an ADR for the lint toolchain, then add `eslint`, `typescript-eslint`,
`eslint-plugin-react-hooks`, `eslint-plugin-react-refresh` and `eslint-plugin-jsx-a11y`, with a flat config.
Until then the PR template's lint checkbox cannot be honestly ticked.

---

## D-003 — `npm test` was permanently red

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | Medium — a test command people learn to ignore |
| **Where** | `frontend/vite.config.ts` |
| **Status** | **FIXED** |

Vitest had no `include`/`exclude`, so it collected `e2e/*.spec.ts` and failed with
`Playwright Test did not expect test.describe() to be called here`.

**Resolution.** `include: ["src/**/*.{test,spec}.{ts,tsx}"]`, `exclude: ["node_modules/**","dist/**","e2e/**"]`,
and `passWithNoTests: true` so the command reports honestly rather than failing for having nothing to run.

**Related gap.** There were **zero** frontend unit tests. One was added
(`src/styles/tokens.test.ts`, 13 assertions) but React components remain untested.

---

## D-004 — `./gradlew checkstyleMain` does not exist

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | Low — documentation vs build mismatch |
| **Where** | `AGENTS.md` §3 lists `./gradlew spotlessApply checkstyleMain` |
| **Status** | **OPEN** |

`checkstyleMain` is not a task; Gradle reports `Task 'checkstyleMain' not found`. Either the Checkstyle plugin
was never applied or the command list is aspirational.

**Proposed resolution.** Decide whether Checkstyle is wanted. If yes, apply the plugin and add a config. If no,
correct `AGENTS.md` so nobody repeats the failed command.

---

## D-005 — Role deletion and role creation have no behavioural test

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | Medium — security-adjacent behaviour unverified |
| **Where** | `RoleAdminService.delete`, `RoleAdminService.create` |
| **Status** | **OPEN** |

`delete` implements three refusals that are the whole point of the endpoint (system role, role in use, unknown
role) and none is asserted. In a system where an incorrect refusal is a lockout and an incorrect permit is an
escalation, this belongs in the permission matrix.

**Proposed resolution.** Add integration tests to the role suite:
system role → 403 `SYSTEM_ROLE_IMMUTABLE`; role with a holder → 409 `ROLE_IN_USE`; unknown id → 404; a custom
role with no holders → 204 and a `ROLE_DELETED` audit row.

---

## D-006 — The username model leaves a password-recovery gap for accounts with no email

| | |
|---|---|
| **Found** | 2026-12-08 |
| **Severity** | Medium — a real user-facing gap, deliberately not hidden |
| **Where** | `PasswordService` |
| **Status** | **OPEN — by design, pending TOTP** |

With email optional (`ADR-073`), an account with no address cannot receive an invitation or a reset link. The
endpoints now return `EMAIL_REQUIRED` (422) rather than mailing nowhere, and `forgot-password` still returns 202
so nothing is disclosed. But a user with no address has **no self-service recovery**, and an administrator has
no way to set their first password.

**Proposed resolution.** TOTP (Phase 1 §5) supplies the non-email recovery path. Until then, either an
admin-issued one-time password shown once, or a policy that an address is required at creation. This needs a
decision — it is not a bug to be silently patched.

---

*Last updated: 2026-12-08.*
