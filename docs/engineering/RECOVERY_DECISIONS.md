# Cargem Platform — Recovery Decisions

> **Owner:** Technical Lead
> **Canonical artefacts:** `RD-*` recovery decisions, decisions that cannot be reconstructed
> **Status:** Recovery artefact — 2026-11-30
> **Related:** [PROJECT_RECOVERY_REPORT.md](./PROJECT_RECOVERY_REPORT.md) · [RECOVERY_CHECKLIST.md](./RECOVERY_CHECKLIST.md) · [DECISIONS.md](./DECISIONS.md)

Two classes of decision are recorded here:

- **RD-*** — new decisions created by the recovery itself (environment, process). These are mine to
  recommend but **the owner's to approve**; none is executed yet.
- **OD-* status** — the existing open business decisions from [DECISIONS.md](./DECISIONS.md) §5. They
  are **preserved unchanged**; this document only restates where the repository shows them biting.

No business decision has been taken or defaulted silently. Where a value was already running, it is
the previously agreed interim position and is flagged `pending_approval` in `system_settings`.

---

## 1. Recovery decisions (RD)

### RD-001 — Treat the working tree as the sole record

| Field | Value |
|---|---|
| Description | Zero commits exist; every file is untracked. There is no history to diff against or restore from. |
| Documented default | None — this state was never intended. |
| Current evidence | `git status` → `## No commits yet on master`; `git count-objects` → `count: 0`. |
| Recommended approach | Freeze changes until the disk issue (RD-002) is fixed, then make one baseline commit (RD-003). Inspect before editing; never delete or `git clean`. |
| Impact | Total — every later action depends on the tree surviving intact. |
| Blocks next milestone? | **Yes** (indirectly): MS-2 work should not start until the work is under version control. |
| Owner approval required? | Yes. |

### RD-002 — Free disk space on C: before any build

| Field | Value |
|---|---|
| Description | C: has **0.85 GB free of 186 GB**. Builds, Docker and caches write to C: and the previous session died from this. |
| Documented default | None. |
| Current evidence | `Get-PSDrive` C: free 0.85 GB. Largest consumers: `C:\Users` 87.7 GB (of which Docker 14.2 GB, npm-cache 2.7 GB), `C:\Windows` 47.5 GB, `C:\Program Files` 17.2 GB. |
| Recommended approach | Relocate Docker Desktop's data root and npm/Gradle caches to D: (or prune them) **with owner approval**; keep the repo and `.tools` on D:. Nothing deleted without sign-off. |
| Impact | Build/test reliability; risk of a second crash. |
| Blocks next milestone? | **Yes** — MS-2 cannot be built or tested safely. |
| Owner approval required? | Yes (deletion/move of caches). |

### RD-003 — Make the baseline commit

| Field | Value |
|---|---|
| Description | No commit exists. The first commit is the only safety net. |
| Current evidence | `.gitignore` correctly excludes `build/`, `dist/`, `node_modules/`, `.tools/`, `.env` — a clean baseline is possible. |
| Recommended approach | After RD-002, `git add` the tracked source and docs (gitignore keeps artefacts out) and commit **on authorisation**. Do not push. |
| Impact | Recoverability; ability to review future changes. |
| Blocks next milestone? | Yes. |
| Owner approval required? | Yes — **no commit without the owner's explicit request.** |

### RD-004 — Choose the persistent development database

| Field | Value |
|---|---|
| Description | No persistent database holds the schema. Port 5432 is an unrelated service; 55450 is an orphan scratch cluster with no `cargem` database. |
| Documented default | `docker compose up` with Postgres 16 on `${DB_PORT:-55433}` (`docker/compose.yml`). |
| Current evidence | `cargem` database absent on 55450; Docker not running; `application-local.yml` expects 5433, `.env.example` expects 55433 — an inconsistency. |
| Recommended approach | Once Docker runs (needs RD-002), use Compose Postgres on 55433 and let Flyway migrate. Keep the 17 install only as a manual probe. **Never** point the app at 5432's service DB. |
| Impact | Ability to run and demonstrate the app. |
| Blocks next milestone? | Yes — MS-2 needs a live database with V10–V12. |
| Owner approval required? | Yes (environment change). |

### RD-005 — Reconcile the docs with the code

| Field | Value |
|---|---|
| Description | The roadmap and `docs/README.md` understate progress (profile persistence and role deletion are marked missing; README says code not started). |
| Current evidence | `PROJECT_RECOVERY_REPORT.md` §6. |
| Recommended approach | On approval, update the owning documents (§8 of `AGENTS.md`) — roadmap §2a, README §6, roadmap MS-2 row — and log a dated recovery note in `DECISIONS.md`. |
| Impact | Status accuracy; prevents redoing delivered work. |
| Blocks next milestone? | No, but should precede MS-2 to avoid duplicate work. |
| Owner approval required? | Yes (documentation edits). |

### RD-006 — Establish the milestone report process

| Field | Value |
|---|---|
| Description | `docs/engineering/MILESTONE_REPORTS/` does not exist, though the governance model requires a report per milestone. |
| Recommended approach | Create the directory and retro-author `MS-1.md` from the green test evidence; add `MS-2.md` on delivery. |
| Impact | Governance and traceability. |
| Blocks next milestone? | No. |
| Owner approval required? | No (additive artefact), but included in the approved plan. |

---

## 2. Existing open decisions — preserved, with where they bite

Restated from [DECISIONS.md](./DECISIONS.md) §5 and §5.1. **Nothing changed.** The `pending_approval`
settings in `system_settings` reflect the agreed interim positions below.

| ID | Decision | Interim position in force | Where the repo shows it | Blocks |
|---|---|---|---|---|
| OD-002 | VAT/invoicing boundary | VAT as metadata only; no invoices | `vehicles.vat_flag` exists; no invoicing code | MS-4 |
| OD-003 | Reservation terms | 7-day expiry, deposit optional | `reservation_expiry_days`, `reservation_deposit_required` → `pending_approval` (OD-003) | MS-5 |
| OD-004 | Publication gate values | 3 images, `V5C`+`HPI_CHECK`, approval | 4 `publication_*` settings → `pending_approval` (OD-004) | **MS-3** |
| OD-005 | Discount approver | `SALES_MANAGER` via `inventory.approve` | `discount_approval_*` settings → `pending_approval` (OD-005) | MS-4 |
| OD-006 | Retention schedule | Documented, unenforced | No purge jobs | Release |
| **OD-007** | **Single-site vs multi-site** | **Single site** | **V. Required by "Before MS-2"** | **MS-2** |
| OD-008 | Backup RPO/RTO | 24 h / 4 h | `scripts/backup.sh` absent from tree as runnable evidence | MS-7 |
| OD-009 | Hosting/domain/SMTP | Provider-independent, env vars only | `.env.example`, `application.yml` placeholders; no provider committed | Staging |
| OD-010 | `HR_MANAGER`/`EMPLOYEE` permissions | As seeded (read-only) | `V5__seed_roles_permissions.sql` | Post-MVP |
| OD-011 | Auto Trader timing | Not integrated | — | Post-MVP |
| OD-012 | Customer personal data | Store minimal records | No customer schema yet | MS-5 |

### 2.1 The decision that gates the *next* milestone

**OD-007 requires resolution before MS-2 begins** ("Required by: Before MS-2"). Its documented
default is **single site**, and `AGENTS.md` §1 states single-site explicitly, so the interim
position is coherent. But because MS-2 is the next milestone and OD-007's due date has arrived, it
must be **explicitly re-confirmed** rather than assumed. If multi-site scoping were ever required,
every inventory query, unique constraint and filter would change shape — it must be settled now,
not retrofitted.

**Recommendation:** re-confirm single-site for MVP (matching `ASM`/`ADR-010` and `AGENTS.md`), and
record the confirmation in `DECISIONS.md` §5.1. This unblocks MS-2 without touching code.

---

## 3. What was reconstructed vs. what could not be

| Question | Reconstructed? | Basis |
|---|---|---|
| What milestones are delivered? | Yes | Test XML, build artefacts, source tree |
| Is MS-2 built? | Yes — schema only | Java tree has no `inventory` package |
| What DB was used? | Yes — Testcontainers + orphan 55450 | JVM logs, live probes |
| Why did the session stop? | Yes — C: full | Disk measurement |
| What was the previous agent's next action? | Partially | Logs show "apply migrations and verify inventory schema" was the intent; V10–V12 unbuilt implies it stopped mid-MS-2 |
| Any uncommitted design decisions made in code? | **No evidence of divergence** — code matches docs, with the two stale-gap exceptions in §6 of the recovery report |
| Any lost work outside the tree? | Unknown — no git history or stash exists to compare |

The last row is the only genuinely unrecoverable uncertainty: without version control, there is no
way to prove nothing was lost. The remedy is RD-003.
