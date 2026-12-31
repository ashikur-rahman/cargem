# Windows 11 Development Setup

> Owner: DevOps / Technical Lead
> Applies to: Windows 11, `C:\cargem-platform`
> Last verified against: repository inspected 2026-12-01

This guide makes a fresh Windows 11 PC able to build, test and run the Cargem platform with one command. Every version below is derived from the repository, not chosen by preference.

## 1. Quick start

Open **PowerShell as Administrator** on a fresh PC:

```powershell
cd C:\cargem-platform
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\scripts\setup-windows.ps1 -InstallDocker -InstallVSCode -VerifyMigrations
```

Then verify and start:

```powershell
.\scripts\verify-environment.ps1
.\scripts\start-local.ps1
```

Non-elevated installs are attempted user-scope first. Anything that genuinely needs administrator rights is reported as a manual action instead of being forced. A Windows restart is only requested after `wsl --install`.

If the repository is cloned elsewhere, run the scripts from that clone; they resolve the repository root from their own location.

## 2. Versions derived from the repository

| Component | Version | Source of truth |
|---|---|---|
| Java | **21** | `backend/build.gradle.kts` toolchain; `Dockerfile.backend` uses `eclipse-temurin:21` |
| Gradle | **8.10.2** (wrapper) | `backend/gradle/wrapper/gradle-wrapper.properties` |
| Spring Boot | **3.5.16** (newer versions of five libraries under it: `ADR-166`) | `backend/build.gradle.kts` |
| Spring Modulith | 1.4.14 | `backend/build.gradle.kts` |
| springdoc-openapi | 2.8.17 | `backend/build.gradle.kts` |
| ArchUnit | 1.3.0 | `backend/build.gradle.kts` |
| PostgreSQL | **16** (`postgres:16-alpine`) | `docker/compose.yml`; Testcontainers `jdbc:tc:postgresql:16` |
| PostgreSQL host port | **55433** | `docker/compose.yml`, `.env.example` |
| Node.js | **22** | `docker/Dockerfile.frontend` (`node:22-alpine`) |
| npm | bundled with Node 22 | `frontend/package-lock.json` (lockfile v3) |
| React | 18.3.1 | `frontend/package.json` |
| TypeScript | 5.6.3 | `frontend/package.json` |
| Vite | 5.4.11 | `frontend/package.json` |
| Vitest | 2.1.5 | `frontend/package.json` |
| Playwright | 1.65.1 | `frontend/package.json` |
| Docker Desktop | 4.101.0 (latest at setup time) | installed with winget; WSL2 backend |
| Git for Windows | 2.56.1 (latest at setup time) | winget |
| VS Code | 1.148.0 (latest at setup time) | winget |

### 2.1 Important: this repository uses npm, not pnpm

The task brief mentions `pnpm-lock.yaml`, but the repository contains **`frontend/package-lock.json` (lockfile v3)** and **no** `pnpm-lock.yaml`, `packageManager` field or `.npmrc`. The Playwright config starts the dev server with `npm run dev`, and `docker/Dockerfile.frontend` runs `npm ci`. npm is therefore the documented package manager.

The scripts detect the lockfile and use `npm ci` today. If a `pnpm-lock.yaml` is added later, they switch to `corepack` + `pnpm install --frozen-lockfile` automatically. Do not add pnpm just to satisfy the brief: that would create a second lockfile and break reproducibility.

Some older documents (`RECOVERY_CHECKLIST.md`, `CICD_STRATEGY.md`) still say `pnpm`. They are planning documents, superseded by the committed lockfile and Dockerfile. The owning documents should be corrected through the normal documentation process.

## 3. Scripts

### `scripts/setup-windows.ps1`

Idempotent. It:

- detects Windows version/build, 64-bit architecture, RAM, free disk, and administrator rights;
- checks and installs only missing tools with winget (Git, Temurin 21, Node 22; optional Docker Desktop and VS Code);
- refreshes `PATH` and sets `JAVA_HOME` for the session;
- creates `.env` from `.env.example` **only when absent** and never prints values;
- pins the local stack to `DB_PORT=55433` without changing any repository file;
- starts only the `postgres` service and waits for its health check;
- resolves backend dependencies with the repository's Gradle wrapper;
- installs frontend dependencies with the lockfile's package manager;
- installs Playwright Chromium from the project-local Playwright version;
- with `-VerifyMigrations`, boots the backend on port 18080 once, confirms Flyway history, then stops it;
- writes `build/setup-report-<timestamp>.md` and `.json` (build output is git-ignored).

Useful switches: `-SkipInstalls`, `-SkipBackend`, `-SkipFrontend`, `-SkipPlaywright`, `-InstallDocker`, `-InstallVSCode`, `-VerifyMigrations`, `-MinimumRamGb`, `-MinimumDiskGb`.

It exits non-zero if any check fails.

### `scripts/verify-environment.ps1`

Read-only. Reports **PASS**, **FAIL**, **WARNING** or **SKIPPED** for: repository layout, Gradle wrapper, lockfile, `.env`, `DB_PORT`, Git, Java 21, Node 22, package manager, Docker, Docker daemon, Compose, VS Code, WSL2, PostgreSQL container health, database connectivity, Flyway history, Gradle readiness, frontend readiness and Playwright Chromium. Exits non-zero only when a blocking check fails.

### `scripts/start-local.ps1`

Starts `postgres` and `mailpit` with `docker compose`, waits for PostgreSQL health on 55433, and prints the exact backend/frontend commands. Use `-WithApps` to open both in separate PowerShell windows, or `-SkipMailpit` to start only PostgreSQL.

### `scripts/stop-local.ps1`

Runs `docker compose stop` by default. `-RemoveContainers` runs `docker compose down` **without `-v`**. The script never deletes the `pgdata` or `uploads` volumes.

## 4. Database

The development database is the Compose service:

```yaml
postgres:
  image: postgres:16-alpine
  environment:
    POSTGRES_DB: cargem
    POSTGRES_USER: cargem
    POSTGRES_PASSWORD: cargem
  ports:
    - "55433:5432"
  volumes:
    - pgdata:/var/lib/postgresql/data
```

- Host port **55433**, never 5432. Port 5432 may belong to an unrelated PostgreSQL service; do not touch it and never point Cargem at it.
- Credentials come from `.env` (git-ignored). `.env.example` is the template.
- `pgdata` is a named Docker volume. It is persistent and is never overwritten or deleted by these scripts.
- Flyway runs automatically on backend startup (`spring.flyway.enabled: true`, `ddl-auto: validate`). Migrations V1–V12 are forward-only; never edit an applied migration.
- The `e2e` Spring profile defaults to port 55434. Because Compose publishes 55433, run the E2E backend with `DB_PORT=55433` (same development database) or publish a separate database. The setup does not silently change the compose port.

### 4.1 Known repository inconsistency (reported, not silently fixed)

`application-local.yml` defaults to `${DB_PORT:5433}` while `.env.example` and `docker/compose.yml` use 55433. The setup scripts set `DB_PORT=55433` in the process environment, which overrides both defaults. The repository file itself is left unchanged because editing application configuration requires owner approval. The same applies to the `e2e` default of 55434.

## 5. Validation commands

Run from the repository root unless stated otherwise.

### Backend (from `backend/`)

```powershell
.\gradlew.bat spotlessApply checkstyleMain build
.\gradlew.bat test
.\gradlew.bat securityTest
.\gradlew.bat integrationTest
```

Current result on this repository (2026-12-01): **all four commands fail at `:compileJava`**. This is a pre-existing source defect, not an environment problem:

```
RoleAdminController.java:64: error: cannot find symbol
    service.delete(id);
  symbol: method delete(long)
  location: variable service of type RoleAdminService
```

`RoleAdminService` has no `delete` method. Until that is implemented (with the documented system-role and in-use guards plus audit), no backend build, test, security, integration, Flyway or Playwright validation can run. The setup intentionally does not invent that business logic.

Additional findings:

- `checkstyleMain` is **not configured** in `backend/build.gradle.kts`; Gradle reports "Task 'checkstyleMain' not found". Add the Checkstyle plugin or correct the documentation.
- `spotlessCheck` fails with formatting violations. `spotlessApply` was **not** run automatically because the repository has zero git commits (the working tree is the only record); run it only when the owner can review the diff.
- `integrationTest` and `securityTest` use Testcontainers and require a running Docker daemon. They start their own ephemeral PostgreSQL 16 container.

### Frontend (from `frontend/`)

```powershell
npm ci
npm run build
npm test
node ..\scripts\doc-lint.mjs
```

Current results on this repository (2026-12-01):

| Command | Result | Cause |
|---|---|---|
| `npm run build` | PASS | TypeScript and Vite build the bundle |
| `npm test` | FAIL | Vitest has no config and picks up `e2e/*.spec.ts`; it fails with "Playwright Test did not expect test.describe() to be called here" |
| `npm run lint` | FAIL | `eslint` is not in `devDependencies` and no ESLint config exists |
| `node ..\scripts\doc-lint.mjs` | PASS | 18 files, all checks passed |

`npm test` is not a "no tests" situation: the E2E specs are being collected by Vitest. The fix is a `vitest.config.ts` that includes `src/**/*.{test,spec}.ts` and excludes `e2e/**`; that is a source/config change, so it is reported rather than applied.

### Documentation (from repository root)

```powershell
node scripts\doc-lint.mjs
```

### End-to-end

Playwright needs the real backend on 8080 and the Vite dev server on 5173.

```powershell
# Terminal 1 - backend, E2E profile on the local database
cd backend
$env:SPRING_PROFILES_ACTIVE = "e2e"
$env:DB_PORT = "55433"
.\gradlew.bat bootRun

# Terminal 2 - frontend
cd frontend
npm run dev

# Terminal 3 - tests
cd frontend
npx playwright test e2e\auth.spec.ts e2e\admin.spec.ts
```

The `e2e` profile raises the login rate limit and disables secure cookies for localhost only. It must never be used in production.

Current result: Playwright loads **12 tests in 2 files** and Chromium is installed, but the suite cannot execute until the backend compiles (`RoleAdminService.delete`). `npx playwright test --list` passes.

## 6. Security and safety

- `.env` is git-ignored and is never written to reports or logs.
- No credentials or API keys are printed by any script.
- No Docker volume is deleted; `stop-local.ps1` never passes `-v`.
- No repository configuration, migration, business logic or production setting is modified.
- No Windows security policy, antivirus or Defender setting is changed.
- No global npm package is installed. Playwright is invoked from `frontend/node_modules`.
- The database port remains 55433 and never collides with 5432.
- Docker Desktop is installed only when explicitly requested and licensing permits. Windows 11 Home needs WSL2; installation and `wsl --install` require administrator approval and may require a restart.
- Administrator-level changes are reported, not forced.

## 7. Troubleshooting

| Symptom | Action |
|---|---|
| `docker` not found | Install Docker Desktop with `winget install --id Docker.DockerDesktop --exact` from an elevated shell; ensure WSL2 is installed and the PC restarted. |
| Docker daemon not running | Start Docker Desktop and wait for "Engine running". |
| `wsl --status` says not installed | Elevated: `wsl --install`, then restart Windows. Enable virtualization in firmware if prompted. |
| `gradlew.bat` fails with wrong Java | Install Temurin 21, open a new shell, confirm `java -version`. |
| Port 55433 already in use | Find the owner with `Get-NetTCPConnection -LocalPort 55433`; stop that service. Do not change the project port. |
| PostgreSQL container unhealthy | `docker logs cargem-postgres`; the volume may be from an incompatible major version. Do not delete it without approval. |
| `npm ci` fails | Confirm `node --version` is 22 and `package-lock.json` is unchanged. |
| Playwright browser missing | From `frontend/`: `npx playwright install chromium`. |
| Vitest fails loading `e2e/*.spec.ts` | Expected today; add a Vitest config excluding `e2e/**`. Do not disable the test task. |

## 8. Current validation summary (2026-12-01)

| Area | Result |
|---|---|
| Toolchain install (Git, Temurin 21, Node 22, Docker Desktop, WSL2, VS Code) | PASS |
| Docker engine / Compose | PASS |
| PostgreSQL 16 health on 55433 | PASS |
| Database connectivity (`SELECT 1`) | PASS |
| Backend dependency resolution | FAIL - repository does not compile |
| Frontend install / build | PASS |
| Frontend unit tests | FAIL - Vitest collects Playwright specs |
| Frontend lint | FAIL - ESLint absent |
| Doc lint | PASS |
| Playwright browser + discovery | PASS (12 tests listed); execution blocked by backend |
| Flyway migrations | Blocked - backend cannot start |

## 9. Manual actions after setup

The setup report lists any remaining actions. Typical items on this PC:

1. Fix the compile blocker: implement `RoleAdminService.delete(long)` per the documented rules, or remove the `DELETE /roles/{id}` controller method until it is implemented.
2. Add a Vitest config that excludes `e2e/**`, or move the Playwright specs outside Vitest's default include.
3. Add ESLint and a config, or remove the `lint` script until it exists.
4. Add the Checkstyle plugin or correct the documented `checkstyleMain` command.
5. Review and run `spotlessApply` when a git baseline exists.
6. Correct stale `pnpm` references in planning documents (owner decision).
7. Reconcile `application-local.yml` (`5433`) with `.env.example`/compose (`55433`) (owner approval required).
8. Docker Desktop licensing: confirm the company qualifies for the free tier (under 250 employees and under USD 10M revenue) or purchase a licence.
