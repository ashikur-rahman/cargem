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

## Test evidence

`backend/src/test/java` — 55 tests, all passing (`./gradlew test`):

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
