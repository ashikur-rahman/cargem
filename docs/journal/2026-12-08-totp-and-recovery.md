# Session 2026-12-08 (fourth) — D-006 approved: administrator-assisted recovery and TOTP

> **Goal:** the client approved `D-006` with administrator-assisted account recovery, and asked for `D-002`
> (ESLint) and `D-004` (Checkstyle) to be resolved as separate tooling defects.
> **Status:** all three implemented, tested, and verified — migrations against a real PostgreSQL 16.
> **Decisions:** `ADR-075` (supersedes `ADR-027`), closing `OD-001`.

## 1. The decision, and why it forced a design

> "Cargem must not require an email address when creating an employee account. Normal authentication will use
> company username + password + TOTP."

Those two sentences interact. Every conventional recovery path — invitation, reset link, forgot-password — is
email-based. Removing the email dependency while **adding** a second factor means a user with no address would be
stranded the first time they forgot a password or dropped a phone. So every recovery path had to gain an
administrator-assisted form, and that is what was built.

## 2. What exists now

| Concern | Implementation |
|---|---|
| Second factor | `Totp` — RFC 6238 over RFC 4226 HMAC-SHA1, 6 digits, 30 s period, ±1 step, replay-protected by stored step. **No new dependency** |
| Decision | `LoginPolicy` — pure and exhaustively tested; the service only gathers facts and applies consequences |
| Confinement | `RestrictionPolicy` + `RestrictedSessionFilter` — a restricted session reaches only its allow-list, and an unknown restriction **fails closed** |
| Recovery | `AccountRecoveryService` — temporary credential, factor reset, enrol, confirm |
| Schema | `V15` — `totp_secret`, `totp_enrolled_at`, `totp_required`, `totp_last_step`, `password_expires_at` |
| API | `EP-AUTH-011…014`; login gains `totpCode`; responses gain `restriction` |
| Audit | `TOTP_ENROLLED`, `TOTP_RESET`, `TOTP_REQUIREMENT_CHANGED`, `TEMPORARY_PASSWORD_ISSUED` — none records a secret |
| UI | Login code field; admin "Issue temporary password" and "Reset authenticator"; second-factor status row |

**The temporary credential** is returned exactly once, in the issuing response. There is no endpoint that returns
it again, it is never emailed, never logged and never audited. `UserAccountRecoveryTest` asserts it expires at the
exact deadline, is single-use, forces a change, replaces rather than duplicates on re-issue, and clears a lockout
because the administrator has verified the person.

**Why the algorithm is hand-written.** RFC 6238 is sixty lines with published vectors, and `AGENTS.md` §2 forbids
a new dependency without a record. `TotpTest` runs the RFC 4226 vectors for counters 0–9, so the HMAC, the
dynamic truncation and the modulus are all proven — not just the happy path.

## 3. Three defects closed

**`D-002` ESLint.** The script had always existed and ESLint had never been installed. Installed a real toolchain
(ESLint 9 flat config, typescript-eslint, react-hooks, react-refresh, jsx-a11y) and fixed three genuine findings
rather than suppressing them: `formatDate` moved from `UsersPage` to `src/lib/format.ts` as `AGENTS.md` §7
requires (which also removed a Fast Refresh violation), `autoFocus` removed from the login field, and Node globals
scoped for tooling scripts. **`npm run lint` → 0 errors, 0 warnings.**

**`D-004` Checkstyle.** Investigated three ways: no plugin in `build.gradle.kts`, no config file, no task. The
command could never have worked. Corrected `AGENTS.md` to reference the tasks that exist, and recorded that
Spotless is the only style gate and that adding a Checkstyle ruleset is a separate quality-gate decision — **not
claimed as done**.

**`D-006` recovery.** Closed by the approved decision, with the residual limitation stated: the TOTP secret is
**not encrypted at rest** (`AR-08`, `RISK-TOTP-1`), which depends on key management (`OD-009`).

## 4. GitHub — what I could and could not do

> "Record the resolution and test evidence in GitHub. Do not silently close either defect."

This environment has **no `gh` CLI and no API token**, so I cannot file or close issues from here. Rather than
skip it or pretend, I wrote each issue body ready to paste verbatim into
`docs/engineering/issues/D-002-eslint.md`, `D-004-checkstyle.md` and `D-006-recovery.md`, and the register states
plainly that **no issue is claimed to exist**. Filing them needs a token; the content is done.

## 5. Documentation updated

- `SECURITY_DESIGN` §3.1 mechanism table, §3.2 login flow rewritten, §3.3 password policy, and **new** §3.5
  second factor, §3.6 restricted sessions, §3.7 administrator-assisted recovery; §7.2 audit catalogue; §7.4
  redaction; threat T-01 and accepted risk AR-01 closed, AR-08 added
- **`docs/product/ACCOUNT_RECOVERY.md`** — new: the three recovery situations, both sequence diagrams, the state
  machine, the audit table, and what an administrator can and cannot do
- `PRODUCT_REQUIREMENTS` — `FR-AUTH-012…015`, and `FR-RBAC-002` corrected to username-first
- `USER_STORIES` — `US-AUTH-010…014` with 17 acceptance criteria
- `TESTING_STRATEGY` — `TST-AUTH-016…021`, annotated with which are automated today
- `TRACEABILITY_MATRIX` — four new rows
- `API_SPECIFICATION` — `EP-AUTH-001` amended, `EP-AUTH-005` identifier-based, `EP-AUTH-011…014` added, plus
  the restricted-session and credential-shaped-response notes; total 156
- `UI_UX_SPECIFICATION` — ROUTE-01 rewritten, **new** ROUTE-01a and ROUTE-01b, admin user detail recovery
  actions
- `AGENTS.md` §6.1 rewritten; §3 command corrected

## 6. Verification

```
backend   ./gradlew build        BUILD SUCCESSFUL
          ./gradlew test         55 tests, 0 failed
frontend  npm run lint           0 errors, 0 warnings
          npm run build          clean
          npm test               13/13
docs      node scripts/doc-lint.mjs   All checks passed — 418 FRs, 224 stories, 662 ACs, 315 tests,
                                      156 endpoints, 44 permissions, 38 diagrams
```

**Migrations verified against a throwaway `postgres:16-alpine`, not reviewed.** All 15 apply on a fresh
database; the five new columns exist with the right nullability; `totp_required` defaults true; a user with no
email and no factor inserts; `totp_enrolled_at` without a secret is **rejected** by
`ck_users_totp_enrolled_needs_secret`; a secret without enrolment is allowed (pending); both together is allowed
(confirmed); `password_expires_at` round-trips. Container removed afterwards.

## 7. Open

1. **`RISK-TOTP-1` / `AR-08`** — TOTP secret unencrypted at rest. Required before production; needs `OD-009`.
2. **`D-005`** — role create/delete refusals still untested.
3. **Integration tests for `EP-AUTH-011…014`** — the decision logic is fully covered, the HTTP wiring is not.
4. **ROUTE-01a / ROUTE-01b are specified, not built** — the restriction is enforced server-side today, so the
   client currently lands on a 403 page instead of the screen that fixes it. This is the next UI task.

## 8. Next step

Build ROUTE-01a and ROUTE-01b and route the client there from `restriction` on login/`me`. Until they exist, the
server enforces correctly but the user experience of a restricted session is a wall rather than a path.
