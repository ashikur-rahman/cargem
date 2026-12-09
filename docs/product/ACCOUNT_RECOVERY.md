# Account Recovery — Administrator-Assisted

> **Owns:** how a member of staff regains access when they cannot use a self-service path.
> **Status:** approved 2026-12-08 (`ADR-075`). Implemented in `AccountRecoveryService`, `Totp`, `LoginPolicy`,
> `RestrictionPolicy`; tests in `TotpTest`, `LoginPolicyTest`, `RestrictionPolicyTest`, `UserAccountRecoveryTest`.
> **Related:** [SECURITY_DESIGN §3.5–3.7](../architecture/SECURITY_DESIGN.md) ·
> [USER_STORIES US-AUTH-010 … 014](./USER_STORIES.md) · [API_SPECIFICATION §2.1](../architecture/API_SPECIFICATION.md)

---

## 1. The governing rule

**An email address is never required to create an employee account, to sign in, or to recover access.**

That single rule is why every recovery path below is administrator-assisted. Email, when present, is *contact
data* — a convenience for sending a link, never a dependency. A workshop technician with no company mailbox and
no wish to give a personal one must be a first-class user.

The normal authentication is **company username + password + TOTP**.

---

## 2. The three recovery situations

| Situation | Who acts | Mechanism | Ends with |
|---|---|---|---|
| First access — the account exists but has never been used | Administrator | Temporary credential, handed over out of band | User signs in once, sets their own password, enrols a factor |
| Forgotten password | Administrator | Temporary credential, handed over out of band | User signs in once, sets their own password |
| Lost or replaced authenticator | Administrator | Second-factor reset | User signs in with password, enrols a new device |

In all three, the administrator has **verified the person out of band** — in person, by phone, by a known
manager. The system cannot verify identity; it can only record that an authorised person asserted it.

---

## 3. Temporary credential — first access and forgotten password

```mermaid
sequenceDiagram
    participant U as Staff member
    participant A as Administrator
    participant S as Cargem API
    participant D as PostgreSQL
    A->>A: verify the person out of band
    A->>S: POST /auth/users/{id}/temporary-password {reason}
    S->>D: hash, must_change_password = true, password_expires_at = now + 24h
    S->>D: security_version + 1 (kill live sessions)
    S->>D: audit TEMPORARY_PASSWORD_ISSUED (no credential)
    S-->>A: {temporaryPassword, expiresAt} — once, in this response
    A->>U: hand over out of band (in person, phone)
    U->>S: POST /auth/login {username, temporaryPassword}
    S-->>U: 200 + restricted session (password change only)
    U->>S: POST /auth/change-password
    S->>D: new hash, must_change_password = false, password_expires_at = null
    S->>D: audit PASSWORD_CHANGED, revoke sessions
    U->>S: sign in again, enrol TOTP if not enrolled
```

### 3.1 Properties

| Property | Behaviour | Where it is enforced |
|---|---|---|
| **Expires** | Default 24 hours (`TEMP_PASSWORD_HOURS`). At the deadline the credential stops working | `UserAccount.isPasswordExpired`; `LoginPolicy` returns `PASSWORD_EXPIRED` |
| **Single use** | Usable once. Changing the password clears it; a second use is impossible | `UserAccount.changePassword` clears hash and expiry |
| **Forces a change** | The session is restricted to the password-change endpoints | `RestrictionPolicy.MUST_CHANGE_PASSWORD`; `RestrictedSessionFilter` |
| **Replaces the previous** | Re-issuing overwrites rather than adding a second live credential | `UserAccount.issueTemporaryPassword` |
| **Clears a lockout** | The administrator has verified the person, so the counter and lock are reset | `issueTemporaryPassword` |
| **Never recoverable** | The value exists only in the issuing response; no endpoint returns it | by construction |

### 3.2 Why it is shown once and never emailed

Emailing it would make an optional field mandatory again, and would put a live credential in a mailbox the
dealership does not control. Showing it once forces an out-of-band handover, which is also the moment identity
is verified.

### 3.3 Failure modes and their meaning

| Symptom | Cause | Resolution |
|---|---|---|
| `401` with the correct temporary password | Expired | Issue a new one |
| `403 RESTRICTED_SESSION` on any page | Password not yet changed | Change the password first |
| `409` when issuing | Reserved for future concurrency; not currently returned | — |

---

## 4. Lost authenticator — second-factor reset

```mermaid
sequenceDiagram
    participant U as Staff member
    participant A as Administrator
    participant S as Cargem API
    participant D as PostgreSQL
    A->>A: verify the person out of band
    A->>S: POST /auth/users/{id}/totp-reset {reason}
    S->>D: clear totp_secret, totp_enrolled_at, totp_last_step
    S->>D: security_version + 1 (kill live sessions)
    S->>D: audit TOTP_RESET
    S-->>A: 204
    U->>S: POST /auth/login {username, password}
    S-->>U: 200 + restricted session (enrolment only)
    U->>S: POST /auth/totp/enrol → secret + otpauth URI (once)
    U->>S: POST /auth/totp/confirm {code}
    S->>D: totp_enrolled_at set, audit TOTP_ENROLLED, security_version + 1
    U->>S: sign in again, now with a code
```

### 4.1 Properties

- **Idempotent.** Resetting an unenrolled user succeeds and is audited with `alreadyUnenrolled: true`. An
  administrator acting on stale information should not have to guess whether it already happened.
- **No bypass.** A reset does **not** let the user in without a factor. It moves them to the enrolment
  restriction, which is the strictest state.
- **Confirmation invalidates the session.** Enrolment bumps `security_version`, so the user signs in again with
  the new factor. This is deliberate: the session that existed before the factor was trusted must not survive it.
- **Re-enrolment is refused while enrolled** (`409 TOTP_ALREADY_ENROLLED`). Without that, a user holding a
  stolen password could quietly replace the attacker's factor — or their own — without an administrator.

---

## 5. State machine

```
                    (no factor)
                        │
        sign in with password
                        │
          ┌─────────────┴─────────────┐
          │ totp_required = true      │ totp_required = false (waived)
          ▼                           ▼
  MUST_ENROL_TOTP                   FULL SESSION
          │
          │ enrol + confirm
          ▼
      (enrolled) ────────────────► FULL SESSION ◄── sign in with code
          │
          │ administrator reset
          ▼
      (no factor) ──────────────► back to MUST_ENROL_TOTP

  temporary credential ────────► MUST_CHANGE_PASSWORD
          │                              │
          │ change password              │ expiry passes
          ▼                              ▼
      (normal password)            refused, new credential needed
```

| Restriction | Session may reach |
|---|---|
| `MUST_CHANGE_PASSWORD` | change-password, totp enrol/confirm, logout, me, csrf |
| `MUST_ENROL_TOTP` | totp enrol/confirm, logout, me, csrf |

Both include logout, `me` and `csrf` so a restriction can never trap a session — a user must always be able to
identify themselves and leave.

---

## 6. Audit

| Event | Recorded | Never recorded |
|---|---|---|
| `TEMPORARY_PASSWORD_ISSUED` | issuer, recipient username, stated reason, expiry | the credential |
| `TOTP_ENROLLED` | username, timestamp | the secret, the code |
| `TOTP_RESET` | username, reason, whether they were enrolled | the old secret |
| `TOTP_REQUIREMENT_CHANGED` | username, old and new value, reason | — |
| `AUTH_LOGIN_FAILED` | reason (`BAD_PASSWORD`, `TOTP_MISSING`, `TOTP_INVALID`, `TOTP_REPLAY`, `PASSWORD_EXPIRED`, `NOT_ACTIVE`, `LOCKED`) | the attempted password or code |

Every recovery action is attributable to a named administrator. There is no "system" recovery path that a
review cannot explain.

---

## 7. What an administrator can and cannot do

**Can:** issue a temporary credential, reset a second factor, clear a lockout by issuing a credential, waive the
second factor for a named account (audited).

**Cannot:** see a password, see a TOTP secret after enrolment, see an existing temporary credential again, issue
one without `users.manage`, or act without producing an audit row.

---

## 8. Out of scope, deliberately

- **Self-service recovery without a factor.** There is no "security questions" path. Questions are weaker than
  the password they reset.
- **SMS recovery.** No verified provider, and number portability makes it a weaker factor than TOTP.
- **Recovery codes.** A future addition; it would be a fourth credential type and needs its own decision.
- **Encryption of the TOTP secret at rest** — required before production, tracked as `RISK-TOTP-1`.

---

*Version 1.0 · approved 2026-12-08 · owner: Security*
