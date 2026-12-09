# D-006 — No password recovery for an account without an email address

**Labels:** `type: defect` `area: security` `area: identity` `priority: high`
**Status:** APPROVED and implemented — file this issue, then close it with the evidence below.

---

## The defect

`ADR-073` made `users.email` optional and the username the sign-in identity. That removed the email dependency
from **login** but not from **recovery**: an account with no address could not receive an invitation or a reset
link, and therefore had no recovery path at all.

## The approved decision (2026-12-08)

Administrator-assisted account recovery. Recorded as `ADR-075`, which supersedes `ADR-027` ("No MFA in MVP") and
closes `OD-001`.

1. An email address is **never required** to create an employee account.
2. Normal authentication is **company username + password + TOTP**.
3. Initial credentials and forgotten passwords are issued by an authorised administrator as a **temporary
   credential** — single-use, expiring, and forcing a change at the next sign-in.
4. A lost authenticator requires an **administrator-authorised 2FA reset** and re-enrolment.
5. **Every recovery action is audited**, without the credential or secret.

## Implementation

| Area | Change |
|---|---|
| Schema | `V15__totp_and_recovery.sql` — `totp_secret`, `totp_enrolled_at`, `totp_required`, `totp_last_step`, `password_expires_at` |
| TOTP | `Totp` — RFC 6238 over RFC 4226 HMAC-SHA1, 6 digits, 30 s, ±1 step, replay-protected by stored step. No new dependency |
| Decision | `LoginPolicy` — pure, exhaustive outcome matrix |
| Confinement | `RestrictionPolicy` + `RestrictedSessionFilter` — restricted sessions reach only their allow-list; unknown restriction fails closed |
| Recovery | `AccountRecoveryService` — issue temporary credential, reset factor, begin/confirm enrolment |
| API | `EP-AUTH-011` enrol, `EP-AUTH-012` confirm, `EP-AUTH-013` temporary password, `EP-AUTH-014` factor reset; login gains `totpCode`; responses gain `restriction` |
| Audit | `TOTP_ENROLLED`, `TOTP_RESET`, `TOTP_REQUIREMENT_CHANGED`, `TEMPORARY_PASSWORD_ISSUED` — none records a secret |
| UI | Login shows an optional authenticator field; admin user detail gains "Issue temporary password" and "Reset authenticator" (enrolled only) and a second-factor status row |

## Test evidence

```
$ cd backend && ./gradlew test        → 55 tests, 0 failed
$ cd frontend && npm test             → 13 tests, 0 failed
$ cd frontend && npm run lint         → 0 errors, 0 warnings
```

New suites:

| Suite | Cases | Covers |
|---|---|---|
| `TotpTest` | 9 | RFC 4226 published vectors (counters 0–9), Base32 round-trip, ±1 step drift, malformed input, replay window, provisioning URI |
| `LoginPolicyTest` | 13 | Full decision matrix — wrong password, disabled, expired temporary credential, missing/wrong/replayed code, valid code, must-enrol, waived, password-change precedence |
| `RestrictionPolicyTest` | 7 | Allow-list per restriction, fail-closed on unknown, always-reachable set |
| `UserAccountRecoveryTest` | 11 | Single-use, expiry at the exact deadline, cleared on change, replaces on re-issue, clears lockout, enrolment not trusted until confirmed, reset clears everything, security-version bumps |

## Residual limitation — do not close without reading

**The TOTP secret is stored unencrypted at rest** (`SECURITY_DESIGN` AR-08). Database or backup access yields the
second factor. Encryption depends on key management (`OD-009`) and is **required before production**; tracked as
`RISK-TOTP-1`.

**Not yet automated:** HTTP-level assertions for `EP-AUTH-011…014` — that a restricted session returns 403 on a
business endpoint, and that the temporary password appears in no audit row. The decision logic behind those
outcomes is fully covered; the wiring is not.
