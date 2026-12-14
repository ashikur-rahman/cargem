# 2026-12-14 — Phase 0 baseline verification

Owner: Claude (implementing engineer), on the client's Windows machine. Brief: "User access management + CRM
implementation brief", Phase 0 then Phase 1.

## Goal

Verify the baseline with Docker for the first time: `V1–V19` applied to a clean PostgreSQL, and the backend and
frontend suites actually executed. HANDOFF §0.2c named this as the next action.

## Starting position (verified, not assumed)

- Branch `docs/rebaseline`, HEAD `a4742da`, working tree clean, nothing unpushed.
- `session-start.mjs` ran; HANDOFF §0, §0.2a–c and the 2026-12-11 journal read.
- Docker Engine 29.10.1 running; Java 21.0.13 (Temurin); Node 22.23.
- The brief's §3 summary matched the repository: 9 roles seeded, 44 permission codes, no `tenant_id` or
  `dealership_id` column anywhere (queried), CRM UI not built, no CI.
- **Difference from HANDOFF:** HANDOFF §0 says "88 backend tests pass". The unit suite measures **71**; the 26
  security tests had never run. The 88 cannot be reproduced and is superseded by the counts below.

## What was run, and the result

| Step | Command | Result |
|---|---|---|
| Migrations | Flyway 10.22 (`flyway/flyway:10-alpine`) `migrate` against a throwaway `postgres:16-alpine` on port 55499 | **19 of 19 applied**, `V19` included, schema at v19, 1.2 s |
| Seed sanity | `psql` | 44 permissions; 9 roles; 40 tables; 0 tenant columns |
| Unit | `./gradlew test --rerun` | **71/71 pass** |
| Integration | `./gradlew integrationTest --rerun` | **0 tests** — no test is tagged `integration` (`D-011`). Not a pass |
| Security, first run | `./gradlew securityTest --rerun` | **26/26 fail** — Testcontainers could not reach Docker (`D-012`) |
| Security, final | `./gradlew securityTest --rerun` | **26/26 pass**, after `D-007…D-010` |
| Format | `./gradlew spotlessCheck` | clean |
| Frontend | `npm run build` · `npm test` · `npm run lint` | build clean · **13/13 pass** · 0 warnings |
| Docs | `node scripts/doc-lint.mjs` | all checks passed |

The existing `docker_pgdata` development volume was **not touched**; the throwaway container
`cargem-baseline-pg` was used instead.

## What the first real run exposed

**The application could not start against PostgreSQL.** Every `@SpringBootTest` failed on context load, through
three stacked defects. The unit suite never boots the context, which is why the earlier sessions reported green.

1. `D-007` — `V18` `CHAR(64)` hash columns and `V19` `CHAR(2)` country, mapped as `VARCHAR`; schema validation
   refuses them. Fixed with `@JdbcTypeCode(SqlTypes.CHAR)` — no migration, so `V20` stays free.
2. `D-008` — `IdentityPort` had no implementation; `LeadService` could not be built. Added
   `IdentityPortAdapter`.
3. `D-009` — a JPQL query named `emailAttempted`, renamed in `V13`. Pointed at `identifierAttempted`.

Then the fixtures: `D-010` — the suites predated `ADR-073` (login takes `identifier`; usernames ≥ 3 chars;
username is the session principal) and `ADR-075` (every user needs TOTP, else the session is restricted). The
fixture now enrols a real secret and signs in with a never-reused code. **No assertion was changed.**

Environment: `D-012` — Testcontainers 1.21.0 speaks Docker API 1.32 by default; Engine 29 needs ≥ 1.40. Worked
around on this machine only with `%USERPROFILE%\.docker-java.properties` = `api.version=1.44`. A Testcontainers
upgrade is the real fix and is a dependency change awaiting approval.

## Files changed

- `backend/src/main/java/com/cargem/crm/internal/domain/{ApiClientKey,LeadIntake,Customer}.java` — CHAR mapping
- `backend/src/main/java/com/cargem/identity/internal/service/IdentityPortAdapter.java` — new
- `backend/src/main/java/com/cargem/identity/internal/repo/LoginAttemptRepository.java` — attribute name
- `backend/src/test/java/com/cargem/support/{HttpSession,TestUserFactory,ReferenceIds}.java` — fixtures
- `backend/src/test/java/com/cargem/identity/{AuthenticationTest,EscalationTest,PermissionMatrixTest}.java` —
  request field names only
- `docs/engineering/DEFECT_REGISTER.md` — `D-007…D-012`, test evidence
- `docs/engineering/HANDOFF.md`, `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`, this file

## Status (§9.1)

- `V1–V19`: **Tested** — applied to a clean PostgreSQL 16 by Flyway, and again by Testcontainers in the security
  run.
- Identity/authorisation HTTP behaviour: **Tested** — 26 security cases executed against a real database.
- CRM endpoints: **Implemented**; the context that serves them now starts, but no CRM HTTP test exists yet.
- Nothing is **Demonstrated** or **Deployed**.

## Open

- `D-011` empty integration suite; `D-012` Testcontainers version; `D-005` role-delete refusals untested.
- The proposed codes `users.manage_salespeople` and `crm.book_appointment` are still unapproved.

## Next action

Phase 1, slice 1 — seed `CONTROLLER` and `RECEPTIONIST` with the **existing** codes in `SECURITY_DESIGN` §14 as
migration `V20`, without the two proposed codes, and extend `PermissionMatrixTest` with both roles' grants and
refusals. Tenancy then moves to `V21–V24`; its schedule is reviewed with the user before it runs on a real
database.
