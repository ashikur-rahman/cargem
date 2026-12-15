# M1 Phase 1 — browser test guide (2026-12-15)

> **What this phase delivers:** the merged system running locally on the migrated database, the first two named
> administrator accounts, and the account set-up screens without which nobody could finish signing in.
> **Status (`AGENTS` §9.1):** Implemented; automated checks run (lint, type check, unit tests, build). **Demonstrated**
> only once you complete the steps below.

## Start

The stack is already running. If it is not:

```
docker compose --env-file .env -f docker/compose.yml up --build -d
```

| What | Where |
|---|---|
| Application | http://localhost:8089 |
| Mail catcher (local only) | http://localhost:8025 |
| API health | http://localhost:8089/api/v1/meta/health |

Database: `cargem-postgres`, now at migration **V22.2** (26 migrations applied 10:19). The empty pre-migration database
is backed up at `C:\cargem-backups\cargem-before-v20-2026-12-15.dump`.

## Steps and expected results

| # | Do | Expect |
|---|---|---|
| 1 | Open http://localhost:8089 | Sign-in page, Ocean Teal |
| 2 | Sign in as `admin` with the `BOOTSTRAP_ADMIN_PASSWORD` from your `.env`; leave the code blank | **"Set up your authenticator"** screen (new) |
| 3 | Start set-up; in your authenticator app add an account by **setup key**, type the key shown, time-based; enter the 6-digit code | Back on sign-in: "Authenticator set up…" |
| 4 | Sign in again with password **and** code | Dashboard |
| 5 | Administration → Users → **Invite user** (new screen) | Form: username, email (optional), names, job title, roles |
| 6 | Create `ashikur`, ashikur.rahman@cargem.co.uk, Ashikur Rahman, roles **System Administrator** and **Sales Manager** | Opens his user page, status *Invited* |
| 7 | On his page: **Activate access** (phase 2 renamed it from Reactivate), then **Issue temporary password** | Status *Active*, Dealership access *Active*; a temporary password shown **once**. Give it to him in person, not by email |
| 8 | Repeat 6–7 for `rabbani`, gulam.rabbani@cargem.co.uk, Gulam Rabbani, same two roles | Same |
| 9 | Sign out. Sign in as `ashikur` with the temporary password | **"Choose your password"** screen (new) |
| 10 | Enter the temporary password and a new one (12+ characters) twice | Back on sign-in: "Password saved…" |
| 11 | Sign in with the new password, no code | Authenticator set-up, as in step 3; then sign in with the code |
| 12 | Try something that should fail: sign in with a wrong code | "Invalid username or password." (never says which part was wrong) |

## Known limits of this phase

- Phase 2 (built 10:35) changes step 7: the button is **Activate access**, and a new user waits as "Waiting for activation" until it is pressed (`MD-11`).
- **Platform permissions are not assigned yet.** `BOOTSTRAP_PLATFORM_ADMINS` stays unset until phase 2 adds
  `platform.roles.manage`, because the bootstrap runs only once ever.
- **Role editing is not yet restricted** (`MD-12`, phase 2).
- The invitation **email link** has no screen; the temporary password route above is the supported one (`ADR-073`).
- No QR code: the authenticator key is typed in, because adding a QR library needs a recorded decision.
- The new screens have no automated browser test yet (Playwright is phase 5).
