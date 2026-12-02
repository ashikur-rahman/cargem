# MS-1 — Identity, authentication, authorization, user admin — Delivery Report

> **Owner:** Technical Lead
> **Status:** Retrospective — reconstructed from build evidence on 2026-11-30 after the interrupted session
> **Milestone:** MS-1 (see [IMPLEMENTATION_ROADMAP.md](../IMPLEMENTATION_ROADMAP.md) §2)
> **Related:** [PROJECT_RECOVERY_REPORT.md](../PROJECT_RECOVERY_REPORT.md)

## 1. Scope delivered

FR-AUTH-001…011 · FR-RBAC-001…012 (as defined in [IMPLEMENTATION_ROADMAP.md](../IMPLEMENTATION_ROADMAP.md) §4).

## 2. Evidence

| Artefact | Result |
|---|---|
| `AuthenticationTest` | 11 tests, 0 failures |
| `EscalationTest` | 8 tests, 0 failures |
| `PermissionMatrixTest` | 7 tests, 0 failures |
| `PermissionsCatalogTest`, `MoneyTest`, `ModuleBoundaryTest` | 0 failures |
| Frontend `tsc -b` | Exit 0 |
| Frontend production bundle | `frontend/dist/` built |
| Seed integrity | 31 permissions, 9 roles, 135 grants (V5 guard) |

Source: `backend/build/test-results/` (timestamped 2026-11-30 21:38) and the `src` tree.

## 3. What works

- Session authentication (Spring Session JDBC), CSRF, Argon2id hashing, login/logout/me.
- Password reset (single-use token, revokes sessions), invitation/accept, change password, rate limiting.
- User administration: list, create, update, status changes, role assignment; **profile fields persisted**.
- Role administration: list, detail, create, **delete** (system-role and in-use refusals), permission replacement.
- Privilege-escalation guards with distinct error codes; immediate revocation via `SecurityVersionFilter`.
- Audit events emitted across auth, user and role actions, in the same transaction as the change.
- Provisional settings with `pending_approval` for OD-003/004/005.

## 4. Known gaps carried forward

| Gap | Note | Belongs to |
|---|---|---|
| Role delete not exposed in the Roles UI | API exists; `RolesPage` shows system badge only | MS-2 polish |
| No frontend unit tests | Vitest configured, zero specs | cross-cutting |
| Notification and audit-query UIs absent | By design | MS-7 |
| SMTP is console-only locally | Mailpit in Compose; no provider | OD-009 |

## 5. Definition-of-done assessment

| Condition (roadmap §6) | Met? |
|---|---|
| Must FRs implemented and traced to passing tests | Yes (identity scope) |
| Permission matrix includes every endpoint | Yes (7 matrix tests green) |
| Audit events emitted and verified | Yes |
| OpenAPI + TS client regenerated | Client generation not yet wired (`frontend/src/generated` absent) — carried |
| UI states: loading, empty, error, 403 | Yes |
| Accessibility for new routes | Partial — axe not yet automated |
| Docs updated same PR | Yes for identity; two stale gaps now corrected in recovery docs |
| Deployed to staging and demonstrated | **No** — no CI, no staging (OD-009) |
| No S1/S2 defects in scope | Yes |

## 6. Verdict

MS-1 is **functionally complete and test-green on the developer machine**. It is **not** formally
closed against roadmap §6 because staging deployment and the generated client are outstanding. These
are recorded in [RECOVERY_CHECKLIST.md](../RECOVERY_CHECKLIST.md) rather than treated as regressions.
