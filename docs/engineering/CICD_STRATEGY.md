# Cargem Inventory — CI/CD Strategy

> **Owner:** DevOps
> **Canonical artefacts:** pipeline stages, branching policy, environments, deployment and rollback procedure
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [SYSTEM_ARCHITECTURE.md](../architecture/SYSTEM_ARCHITECTURE.md) · [TESTING_STRATEGY.md](./TESTING_STRATEGY.md) · [RISK_REGISTER.md](./RISK_REGISTER.md)

---

## 1. Principles

1. `main` is always deployable. Anything merged to `main` has passed every automated gate.
2. Nobody deploys from a laptop. Production changes come from a tagged pipeline run.
3. Migrations are forward-only. A rollback redeploys the previous image; it never downgrades the schema.
4. Secrets live in the platform's secret store, never in the repository or an image layer.
5. Every deployment is reversible within 10 minutes.

## 2. Repository and branching

Trunk-based development with short-lived branches.

| Branch | Purpose | Lifetime | Rules |
|---|---|---|---|
| `main` | Deployable trunk, auto-deploys to staging | Permanent | Protected: 1 approval, all required checks green, linear history, no force-push, no direct push |
| `feat/<ticket>-<slug>` | Feature | ≤ 3 days | Branch from `main`, squash-merge |
| `fix/<ticket>-<slug>` | Defect | ≤ 2 days | |
| `chore/<slug>` | Tooling/deps | ≤ 1 day | |
| `docs/<slug>` | Documentation | ≤ 3 days | Docs-only changes may skip performance gates but not lint or doc-lint |
| `release/<version>` | Only if a hotfix freezes the trunk | Hours | Cherry-pick hotfixes from `main` |

Commit convention: Conventional Commits (`feat:`, `fix:`, `chore:`, `docs:`, `test:`, `refactor:`), scope optional (`feat(inventory): …`). The PR title becomes the squash commit subject.

Pull request requirements:
- Description states the change, the `FR-`/`US-`/`AC-` references, and the risk.
- Screenshots or a recording for any UI change.
- New endpoints list their permission and their permission-matrix test.
- New/changed schema includes the migration and a rollback note.
- Reviewer checks the acceptance criteria, the security implications and the tests.

## 3. Repository layout

```
cargem-platform/
├── AGENTS.md
├── docs/
├── backend/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradlew, gradlew.bat, gradle/wrapper/
│   ├── src/main/java/com/cargem/…
│   ├── src/main/resources/application.yml, application-{local,staging,prod}.yml
│   ├── src/main/resources/db/migration/V*.sql
│   └── src/test/java/…
├── frontend/
│   ├── package.json, vite.config.ts, tsconfig.json, tailwind.config.ts
│   ├── src/…
│   ├── e2e/…
│   └── src/generated/            # OpenAPI TypeScript client, committed
├── docker/
│   ├── Dockerfile.backend
│   ├── Dockerfile.frontend
│   ├── Caddyfile
│   └── compose.yml, compose.staging.yml
├── scripts/
│   ├── doc-lint.mjs
│   ├── backup.sh
│   ├── restore-drill.sh
│   └── smoke.sh
└── .github/workflows/
```

## 4. Pipeline

```mermaid
graph LR
    A[PR opened] --> B[Lint & format]
    B --> C[Backend unit]
    B --> D[Frontend unit]
    C --> E[Integration: Testcontainers Postgres]
    D --> F[Frontend build + bundle budget]
    E --> G[Permission matrix + lifecycle suites]
    G --> H[SAST: CodeQL/Semgrep]
    D --> I[Dependency scan + licence check]
    F --> J[Image build backend + frontend]
    H --> K[Trivy image scan]
    I --> K
    J --> K
    K --> L[E2E: Playwright against compose]
    L --> M[Accessibility: axe]
    M --> N[Doc-lint + OpenAPI drift]
    N --> O{All gates green?}
    O -->|yes| P[Merge to main]
    O -->|no| Q[Block]
    P --> R[Build & tag images sha-<commit>]
    R --> S[Deploy staging]
    S --> T[Migrate + smoke + ZAP baseline]
    T --> U[Manual approval]
    U --> V[Tag release vX.Y.Z]
    V --> W[Deploy production]
    W --> X[Migrate + smoke + health]
    X --> Y{Rollback needed?}
    Y -->|yes| Z[Redeploy previous tag]
    Y -->|no| AA[Release notes + notify]
```

### 4.1 Stage detail

| Stage | Command / tool | Fail condition | Timeout |
|---|---|---|---|
| 1 Format & lint | `spotlessCheck`, `checkstyleMain`, `eslint`, `prettier --check`, `tsc --noEmit` | Any error/warning | 10 min |
| 2 Backend unit | `./gradlew test --tests '*UnitTest'` | Failure or coverage below gate | 15 min |
| 3 Frontend unit | `pnpm test --run --coverage` | Failure or coverage below gate | 10 min |
| 4 Integration | `./gradlew integrationTest` (Testcontainers Postgres 16) | Failure | 25 min |
| 5 Security suites | `./gradlew securityTest` (matrix, lifecycle, concurrency) | Failure | 20 min |
| 6 SAST | CodeQL (Java, TypeScript) + Semgrep ruleset | High/critical finding | 20 min |
| 7 Dependency scan | OWASP Dependency-Check (backend), `pnpm audit --audit-level=high`, licence allow-list | High/critical CVE or disallowed licence | 15 min |
| 8 Build images | Multi-stage builds, non-root user, digest-pinned base images | Build failure | 20 min |
| 9 Image scan | Trivy (OS + libraries) | High/critical with a fix available | 10 min |
| 10 E2E | `docker compose up` + `pnpm playwright test` | Any journey failing | 30 min |
| 11 Accessibility | axe on every route | Critical/serious violation | 10 min |
| 12 Docs & contract | `node scripts/doc-lint.mjs`; regenerate OpenAPI client and `git diff --exit-code` | Dangling ID, missing trace, client drift | 5 min |
| 13 Staging deploy | SSH deploy of tagged images; Flyway migrate; smoke | Smoke failure | 15 min |
| 14 DAST | ZAP baseline against staging | High finding | 20 min |
| 15 Production deploy | Manual approval, then deploy + migrate + smoke | Smoke failure → rollback | 20 min |

Parallelism: stages 2, 3, 4 and 7 run in parallel after stage 1; 8 depends on 2–6; 9–12 depend on 8.

### 4.1a As built (2026-12-15, M1-0)

`.github/workflows/ci.yml` runs on every pull request and on push to `main`: `spotlessCheck`, `test`, `integrationTest`,
`securityTest` and `build` (backend); `npm run lint`, `npm test` and `npm run build` (frontend); `doc-lint`. **Not yet
built:** SAST, dependency and image scans, image build, Playwright, axe, OpenAPI drift and every deploy stage. Branch
protection requiring these checks is a GitHub setting for the repository owner.

### 4.2 Caching

Gradle build cache and dependency cache keyed by the lockfile hash; pnpm store cache; Docker layer cache with BuildKit. Cache misses slow the pipeline but never change behaviour.

## 5. Build artefacts and versioning

| Artefact | Tag | Contents |
|---|---|---|
| Backend image | `ghcr.io/cargem/platform-backend:<sha>` and `:<version>` | JRE 21 (distroless or Alpine), non-root, `/app` jar, healthcheck |
| Frontend image | `ghcr.io/cargem/platform-frontend:<sha>` | Caddy with the built SPA and the `Caddyfile` |
| Migration set | Inside the backend image | Applied by a one-shot compose job before the app starts |
| SBOM | Per image (CycloneDX) | Attached to the release |
| Release notes | Generated from conventional commits | Human-readable changelog |

Versioning: SemVer, incremented from the commit history at release time (`v1.3.0`). The running image reports its version at `/actuator/info`.

## 6. Configuration and secrets

Names only; no values in the repository.

| Variable | Purpose | Environment |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` / `staging` / `prod` | all |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Database | all |
| `APP_BASE_URL` | Public URL used in reset/invite emails | all |
| `SESSION_COOKIE_NAME` | `__Host-cargem-session` in prod | all |
| `SESSION_IDLE_MINUTES`, `SESSION_ABSOLUTE_HOURS` | Session policy | all |
| `UPLOAD_ROOT` | Volume path | all |
| `MAX_UPLOAD_BYTES` | 20971520 | all |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM` | Email | staging, prod |
| `BOOTSTRAP_ADMIN_EMAIL` | First admin | all |
| `BOOTSTRAP_ADMIN_PASSWORD` | Optional; generated and logged once if absent | all |
| `BOOTSTRAP_ADMIN_DEALERSHIP` | Dealership code the first administrator joins (`V22`). Empty: the only active dealership; never guessed among several | all |
| `BOOTSTRAP_PLATFORM_ADMINS` | Usernames (comma-separated, at least two) given `platform.admin.manage` once at start-up when all are active in an active dealership (`TQ-20`); ignored once any assignment ever existed. Production: `gulam,ashikur` | all |
| `APP_VERSION` | Image version | all |
| `BACKUP_REPOSITORY`, `BACKUP_PASSWORD` | Restic target | prod host only |
| `TZ` | `Europe/London` for display, storage stays UTC | all |

Rules: production secrets are stored in the host's root-only `.env` (or a secret manager) and injected by Compose; they are never in the image, in logs, or in `system_settings` for credentials. Rotating a secret requires a documented restart and an audit note (`SETTING_CHANGED` is not used for env secrets).

## 7. Environments

| Environment | URL | Deploy trigger | Data | TLS |
|---|---|---|---|---|
| Local | `http://localhost:8080` | Manual compose | Demo seed + Mailpit | HTTP |
| Staging | `https://staging.cargem.example.com` | Every merge to `main` | Demo/anonymised; reset monthly | Caddy automatic |
| Production | `https://cargem.example.com` | Tagged release with manual approval | Real | Caddy automatic, HSTS |

Promotion path: PR → `main` → staging → manual approval → production. There is no path from a branch directly to production.

## 8. Deployment procedure (production)

```bash
# On CI (approved job)
export APP_VERSION="v1.4.0"
docker pull ghcr.io/cargem/platform-backend:${APP_VERSION}
docker pull ghcr.io/cargem/platform-frontend:${APP_VERSION}

ssh deploy@vps "cd /srv/cargem && \
  sed -i \"s/^APP_VERSION=.*/APP_VERSION=${APP_VERSION}/\" .env && \
  docker compose pull && \
  docker compose run --rm migrate && \
  docker compose up -d --no-deps backend frontend && \
  docker compose ps"

./scripts/smoke.sh https://cargem.example.com
```

Ordering guarantees:
1. Migration runs **before** the new application starts (expand-migrate-contract pattern: additive migrations must be backward compatible with the previous app version for the duration of the deploy).
2. `--no-deps` prevents accidental database recreation.
3. The previous image tag is retained locally for rollback.
4. Smoke tests run after the app is healthy; failure triggers automatic rollback.

Health checks: `/actuator/health` reports `UP` only when the DB responds and Flyway is at the expected version. Docker `healthcheck` with a 15 s interval, 5 retries, 90 s start period.

## 9. Rollback

| Failure | Action | Data risk |
|---|---|---|
| Smoke fails after deploy | Redeploy the previous `APP_VERSION` tag; restore the DB only if the new migration is non-additive | Low if migrations are additive |
| Runtime error isolated to new code | Redeploy previous tag | None |
| Bad migration | Forward-fix with a new migration; restore from backup only as a last resort (documented, with data-loss window) | High — requires an incident |
| Compromised credentials | Rotate secrets, purge sessions, redeploy, audit review | None |

Rollback drill is part of the pre-release checklist and must be demonstrated in staging.

## 10. Migrations in the pipeline

- Flyway runs as a one-shot `migrate` service built from the backend image, gated by `flyway.validateOnMigrate=true` and a checksum check.
- CI runs migrations against a populated database from the previous release to prove forward compatibility.
- The pipeline rejects a PR that edits an existing applied migration file (checksum mismatch caught by Flyway anyway; review also catches it).
- Destructive changes (drop column/table) require two releases: deprecate, then remove.
- A migration taking longer than 60 s on production-sized data fails the gate (NFR-019) and must be rewritten.

## 11. Backups and disaster recovery

| Item | Detail |
|---|---|
| Database | Nightly `pg_dump -Fc` at 01:30, piped to `restic backup --stdin-from-command` with encryption |
| Files | Nightly `restic backup /data/uploads` in the same run, so DB and files share a snapshot point |
| Destination | Off-box object storage or SFTP target configured by `BACKUP_REPOSITORY` |
| Retention | 7 daily, 4 weekly, 6 monthly |
| Verification | Weekly restore of the latest dump into a scratch database and a row-count assertion; quarterly full restore drill into staging |
| RPO / RTO | 24 hours / 4 hours (NFR-007) |
| Failure alert | Non-zero exit from the backup script sends an alert email; a missed backup is a P2 incident |

Restore drill (scripted in `scripts/restore-drill.sh`):

```bash
restic restore latest --target /tmp/restore
pg_restore -d cargem_restore_drill /tmp/restore/db.dump
psql -d cargem_restore_drill -c "select count(*) from vehicles;"
# Compare against production count captured at the same time; assert within expected delta
```

Evidence (timestamp, counts, duration) is attached to the release record.

## 12. Observability in the pipeline

- Deploy job posts the version, commit sha and migration version to the release log.
- `/actuator/info` exposes `git.commit.id`, `build.version`, `build.time` (from `git-commit-id-maven-plugin` or a generated `build-info.properties`).
- Error budget: if the same endpoint returns 5xx more than 5 times in an hour post-deploy, roll back.
- Log rotation: Docker `json-file` driver with `max-size=50m`, `max-file=5`.

## 13. Release checklist

Pre-release:
- [ ] All gates green on `main`
- [ ] `docs/doc-lint` passing and traceability updated for new IDs
- [ ] Migrations tested against a production-like dump
- [ ] Staging UAT signed for affected areas
- [ ] Backup verified within the last 24 hours
- [ ] Rollback target identified and image present on the host
- [ ] Security scan clean at high/critical
- [ ] Release notes written

During:
- [ ] Tag created from `main`
- [ ] Migration job succeeded
- [ ] Smoke tests passed
- [ ] Health endpoint `UP`, version confirmed

After:
- [ ] Error rate and latency normal for 30 minutes
- [ ] Backup ran successfully the following night
- [ ] Release notes shared with stakeholders
- [ ] Post-release audit spot-check of `AUTH_LOGIN_SUCCEEDED` and one business action

## 14. Hotfix procedure

1. Branch `fix/<ticket>` from `main`.
2. Minimal change plus a regression test.
3. Full pipeline on the PR; merge to `main`.
4. Tag a patch release; deploy with the standard procedure.
5. No direct commits to `main`, no bypassing checks with `--no-verify`, no manual SQL in production except under an incident with a second approver and an audit entry.
