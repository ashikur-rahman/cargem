# Cargem Platform — Recovery Checklist

> **Owner:** Technical Lead
> **Canonical artefacts:** ordered list of everything outstanding after the interrupted session
> **Status:** Recovery artefact — 2026-11-30
> **Related:** [PROJECT_RECOVERY_REPORT.md](./PROJECT_RECOVERY_REPORT.md) · [RECOVERY_DECISIONS.md](./RECOVERY_DECISIONS.md) · [REMAINING_DEVELOPMENT_ROADMAP.md](./REMAINING_DEVELOPMENT_ROADMAP.md)

Work top to bottom. **Section 1 must be complete before any code is written** — it protects the
existing work. Nothing here is authorised to run until the owner approves the plan.

## 1. Protect existing work (do first, requires owner approval for each)

- [ ] **Free disk space on C:** (REC-CTX-01) — currently 0.85 GB free. Move or clear the Docker
      Desktop data (14 GB), npm cache (2.7 GB) and Gradle/Maven caches off C:, or relocate them via
      config. **No deletion without approval** — see `RECOVERY_DECISIONS.md` RD-002.
- [ ] **Create the first Git commit** (REC-CTX-02) — the tree is entirely untracked. Stage and
      commit on `master` (or rename to a working branch) so the work is recoverable. **Requires
      owner approval** — see RD-003.
- [ ] **Confirm `.gitignore` is correct before the first commit** — verify `build/`, `dist/`,
      `node_modules/`, `.tools/`, `.env` are excluded so the commit stays small and clean.
- [ ] **Set up the persistent dev database** (REC-CTX-03) — decide between Docker Compose Postgres
      (once Docker runs and C: has space) and the local 17 install on a dedicated port + database.
      **Do not use port 5432's service database.** See RD-004.
- [ ] **Stop or adopt the scratch cluster on 55450** — it is an orphan from the crashed session.
      Keep it for local probes, or stop it cleanly. Do not assume it holds project data (it does not).

## 2. Reconcile documentation with reality

- [ ] Update `IMPLEMENTATION_ROADMAP.md` §2a to remove the two stale gaps (profile persistence,
      role deletion — both implemented) — REC-CTX-05.
- [ ] Update `docs/README.md` §6 "Application code: Not started" to reflect MS-0/MS-1 delivered.
- [ ] Mark MS-2 in the roadmap as **schema-only / in progress**, not "not started".
- [ ] Record the recovery findings as a dated entry in `DECISIONS.md` (recovery event, not a design
      change) — owner approval required to edit owned documents.
- [ ] Create `docs/engineering/MILESTONE_REPORTS/` and retro-author `MS-1.md` from the test evidence.

## 3. Restore the build and test baseline

- [ ] Re-run `./gradlew spotlessApply checkstyleMain` and `./gradlew build` so V10–V12 are compiled
      into `build/resources` for the first time.
- [ ] Run `./gradlew test` and `./gradlew securityTest` — confirm the 35-test baseline stays green
      with the new migrations present.
- [ ] Run `./gradlew integrationTest` — confirm Flyway migrates V1–V12 against Testcontainers
      `postgres:16` and Hibernate `ddl-auto: validate` accepts the inventory entities once they exist
      (today it validates only identity tables).
- [ ] Run `node scripts/doc-lint.mjs` after documentation edits — must stay green.
- [ ] Run `pnpm lint` and `pnpm test` in `frontend/` (no unit tests exist yet; confirm the task
      behaves as expected) and `pnpm build`.

## 4. MS-2 — Vehicle core, media, search (the current milestone)

- [ ] Build the `com.cargem.inventory` module skeleton (`api`, `internal.{domain,service,repo,web}`)
      with `@NamedInterface` boundaries matching ArchUnit rules.
- [ ] JPA entities + repositories for `vehicles`, `vehicle_makes`, `vehicle_models`,
      `stock_locations`, `numbering_sequences`, `stored_files`, `vehicle_files` aligned to V10/V11.
- [ ] FR-VEH-001…005: create/edit/detail/delete-draft endpoints with DTOs, validation, `@PreAuthorize`.
- [ ] FR-VEH-002: stock ID allocation `CGM-<year>-<sequence>` under concurrency; duplicate VIN/VRM
      rejection mapped to specific 409 codes.
- [ ] FR-MEDIA-001…006: upload pipeline (magic-byte validation, EXIF re-encode, thumbnails), gated
      `GET /files/{publicId}` with `Content-Disposition`/`nosniff`/`no-store`, audited downloads.
- [ ] FR-SRCH-001…004, 006: trigram search, filters, whitelisted sort, pagination, archived filter.
- [ ] Frontend: inventory list + filter bar, intake wizard, detail shell with tabs, uploader/gallery,
      edit form; loading/empty/error/403 states.
- [ ] Tests: TST-VEH-001…005, TST-SRCH-001…007, TST-FILE-001…011, NFR-001 load test.
- [ ] Regenerate OpenAPI + TypeScript client (client dir `frontend/src/generated` does not yet exist).
- [ ] Update ERD/API/UI/traceability docs for the inventory endpoints and policies.

## 5. Cross-cutting gates still missing for every milestone

- [ ] `.github/workflows/` — lint, unit, security, integration, frontend build, e2e, doc-lint, image
      build/scan (REC-CTX-04).
- [ ] Field-gating (`FieldAccessPolicy`) is designed and tested **before** any cost/margin field is
      exposed (MS-4 dependency).
- [ ] Frontend unit tests (Vitest configured, no specs) and `axe` accessibility checks in e2e.

## 6. Milestone queue after MS-2

- [ ] MS-3 Lifecycle — **blocked** on OD-004 (publication gate values).
- [ ] MS-4 Procurement/pricing — **blocked** on OD-002 (VAT boundary) and OD-005 (discount approver).
- [ ] MS-5 Commercial — **blocked** on OD-003 (reservation terms) and OD-012 (customer data).
- [ ] MS-6 Insight — depends on MS-5.
- [ ] MS-7 Hardening — depends on MS-6; OD-006 (retention), OD-008 (backup) for exit.
- [ ] MS-8 UAT/release — depends on OD-009 (hosting/domain/SMTP).

## 7. Definition of done reminder

A milestone is not complete until the nine conditions in
[IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md) §6 hold, including staging demonstration
and a milestone report in `docs/engineering/MILESTONE_REPORTS/`. Generating code is not completion.
