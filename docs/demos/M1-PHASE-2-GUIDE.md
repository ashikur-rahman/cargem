# M1 Phase 2 — browser test guide (2026-12-15)

> **What this phase delivers:** pending dealership access for new users (`MD-11`), protected role definitions with the
> audited `platform.roles.manage` exception for `ashikur` and `rabbani` (`MD-12`, `MD-13`), and the staff-lead audit fix
> (`D-017`). **Status:** Implemented and **Tested** (automated, below). **Demonstrated** once you complete these steps.
> Do the phase 1 guide first: these steps need the `ashikur` and `rabbani` accounts.

Application: http://localhost:8089 · Database now at **V22.4** (10:35). `.env` now holds
`BOOTSTRAP_PLATFORM_ADMINS=ashikur,rabbani`; the server log says it is waiting for both accounts.

## Steps and expected results

| # | Do | Expect |
|---|---|---|
| 1 | As `admin`, create a user (phase 1, step 6) | Their page shows **Dealership access: Waiting for activation** |
| 2 | Issue that user a temporary password *without* pressing Activate access, and try to sign in as them | Refused: "Invalid username or password." |
| 3 | As `admin`, press **Activate access**, then sign in as them again | Accepted; the "Choose your password" screen |
| 4 | Once `ashikur` and `rabbani` have both finished signing in (phase 1), restart the backend: `docker restart cargem-backend` | Log line "Platform bootstrap complete: platform.admin.manage and platform.roles.manage assigned to [ashikur, rabbani]"; it never runs again |
| 5 | As `admin` (no platform permission), open Administration → Roles → **Sales Executive** | Read-only, with the note that only a platform administrator with role-editing permission can change roles |
| 6 | Sign in as `ashikur`, open the same role, tick one more permission, **Save permissions** | Saved |
| 7 | As `ashikur`, open **System Administrator** | Still read-only: nobody can edit it |
| 8 | As `ashikur`, press **Delete role** on a role that people still hold | Refused: "This role is still given to people…" |

Every change in steps 3, 6 and 8 is in the audit log (`USER_REACTIVATED` with `membership: ACTIVE`,
`ROLE_PERMISSIONS_CHANGED`, `ACCESS_DENIED` or `ROLE_DELETED`).

**Undo step 6 afterwards** by unticking the permission again, because role definitions are shared.

## Automated evidence (2026-12-15 10:31)

`./gradlew test integrationTest securityTest build spotlessCheck --continue --rerun-tasks`: **173 passed, 0 failed, 0
skipped** (unit 73, integration 41, security 59). New: `RoleDefinitionProtectionTest` (5), `PendingMembershipTest` (2),
`CrmDealershipIsolationTest.staffCreatedLeadIsAuditedAsLeadCreated` (1); `PlatformBootstrapTest` now expects both codes.
Frontend: lint, type check, 13/13 unit tests and build pass.

## Known limits

- There is still no screen for creating a role: that is refused for everyone (`MD-12`).
- Accepting an emailed invitation has no screen; the temporary-password route is the supported one.
