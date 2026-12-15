# Pre-merge verification and first milestone — 2026-12-15

> **Requested by the user, 2026-12-15 09:54.** Evidence for one decision: whether to merge `docs/rebaseline` into
> `main` and start the first controlled development milestone. Status words follow `AGENTS.md` §9.1. Everything below
> was checked on 2026-12-15 between 09:55 and 10:05 unless a date says otherwise.

---

## A. Merge decision

**Safe to merge: Conditional.** The code is sound: the tests pass and the merge is a fast-forward. Merge once you
accept the four conditions below. None of them needs code first.

| Item | Evidence |
|---|---|
| Repositories | `origin` = `github.com/ashikur-rahman/cargem`; `office` = `github.com/cargem/cargem` |
| Source branch | `docs/rebaseline`, local head **`b2a0706`** (`b2a0706d5ab93f7db13aab676526239d9196cdf2`). Both remotes hold **`429cc1a`**; the 3 newer commits (`33cb46b`, `3d5270c`, `b2a0706`, documentation only) are local and need pushing |
| Target | `origin/main` = **`48776f7`** (2026-12-02). It is an ancestor of the branch: **fast-forward, no conflicts, 0 commits on `main` that the branch lacks** |
| **`office` has no `main` branch** | `git ls-remote office` lists only `docs/rebaseline`, and it is that repository's default branch. "Merge to main" there means **creating** `main` at the same commit |
| Size | 75 commits, 351 files, +57,045 / −908 lines |

**Main changes entering `main`** (everything since 2 December, not only tenancy):

- **Identity (MS-1 completion):** username + password + TOTP sign-in, recovery, temporary credentials (`V13`, `V15`), the
  44-code permission catalogue (`V14`), and the Controller and Receptionist roles (`V19_1`).
- **CRM backend:** customers, lead sources, stages, leads, `lead_vehicles`, assignments, teams (`V16`); activities and
  messages (`V17`); the partner lead intake API (`V18`); customer profile and vehicles of interest (`V19`).
- **Tenancy:** `V20`–`V22_2` (dealerships, sites, memberships, per-dealership data and roles, yard areas), `ADR-096`
  scoping, the `D-015` lockout fix and the platform administrator bootstrap.
- **Frontend:** sign-in, TOTP enrolment, admin screens, Ocean Teal tokens and self-hosted fonts.
- **Planning:** about 120 documents (modules, journal, decisions, the `.commandcode/skills` design skill).

**Tests and validation run today (automated):**

| Command | Result |
|---|---|
| `./gradlew test integrationTest securityTest build spotlessCheck --continue --rerun-tasks` | **165 passed, 0 failed, 0 skipped** (unit 73, integration 41, security 51); build and format check successful; 1 min 17 s |
| `npm test` / `npm run lint` / `npm run build` (frontend) | 13/13 passed; lint clean; build successful |
| `node scripts/doc-lint.mjs` | All checks passed |
| Diff scan for `.env`, keys, dumps, `.eml`, customer email addresses | None found. The only secret-like string is the RFC 6238 TOTP test vector |

> **Correction found while verifying.** Earlier runs used `--rerun`, which Gradle applies only to the **last** task
> named. Those test tasks were up to date, so they were not re-executed. Their results came from the last real run on
> the same inputs, which is still valid evidence, but it was not the fresh run it was reported as. Today's figures use
> `--rerun-tasks` and were re-executed from scratch.

**Outstanding merge risks:**

1. **No independent code review.** `AGENTS` §9 asks for one approval. Everything on the branch was written and checked
   by Claude sessions, and no person has reviewed the diff. *Mitigation:* open a pull request for the record, even if
   you approve it yourself.
2. **No CI.** `.github/workflows/` does not exist (only issue and PR templates), so nothing re-runs the tests on `main`
   after the merge. *Recommendation:* add CI as task M1-0 of the first milestone.
3. **`office` default branch.** After the merge, set `main` as the default branch of `cargem/cargem` in GitHub, or new
   clones will keep starting from `docs/rebaseline`.
4. **Starting the app applies V1–V22_2.** This is safe locally: the local database was empty and has been backed up.
   It is also true of **any** database this code starts against, which is a deploy-time risk and not a merge risk.

---

## B. Tenancy and access compliance

| Item | Status | Evidence |
|---|---|---|
| `V20` | **Implemented and tested**; approved 14 Dec 13:43 within its boundaries (no platform APIs, no bootstrap in the migration, nothing destructive, no change to auth in V20 itself) | `0629271`; `TenancyFoundation*Test` |
| `V21`, `V21_1` | **Implemented and tested** (approved 14:22): dealership columns with a transitional default; activity-log table, storage only | `80e2b6b` |
| `V22`, `V22_1` | **Implemented and tested** (approved 15:08): required dealership columns, composite keys, roles per dealership, four yard areas | `33cd818`; 29 new isolation and contract tests |
| `V22_2` | **Implemented and tested** (approved 16:00): four placeholder yard areas retired | `7fc0056` |
| `V23` (row-level security) | **Not built, not approved.** It needs separate owner and application database roles (`TQ-7`) | — |

**Deviations from approved decisions — two to confirm:**

1. **Invitation acceptance.** When you approved V20 you were told invited users get a **suspended** membership until an
   administrator activates it. V22 introduced an interim rule, recorded in `ADR-096` and review §0.7: a membership
   follows its account, so **accepting an invitation activates the membership** (`PasswordService`, lines 279–283).
   The administrator who sent the invitation is the one granting access, but this differs from what you approved.
   **Question F1.**
2. **`TQ-8`, approved with correction 13:43, is not enforced.** "Global role definitions cannot be modified by a
   dealership administrator." Today any holder of `roles.manage` can edit every global role except `SYSTEM_ADMIN`
   (`RoleAdminService.replacePermissions`; only `is_system` roles are protected, and only `SYSTEM_ADMIN` is a system
   role). This does no harm while Cargem is the only dealership, because Cargem's administrators own those roles. It
   **must** ship before a second dealership exists. It is planned as a first-milestone fix (C2).

Other interim choices recorded in `ADR-096`, within the approval: new users get `LISTED` site scope with no sites
(`TQ-15`); partner-API leads go to the default site. One error was found and fixed: administrator recovery tools now
refuse users outside the administrator's own dealership.

**Platform administrator bootstrap — implemented and tested, not yet usable:**

- `BOOTSTRAP_PLATFORM_ADMINS=gulam,ashikur` assigns `platform.admin.manage` once. It is all or nothing, needs at least
  two people, applies only to existing active members, is audited, and is never done by a migration. Covered by
  `PlatformBootstrapTest` (4 tests).
- **Not ready to fire:** the accounts `gulam` and `ashikur` do not exist, and the variable is not in your `.env`.
- **Confers nothing yet:** the session does not load platform permissions, and no platform endpoint exists
  (review §11.4). That is expected; it is the next platform slice, not part of the CRM milestone.
- Their **dealership roles** are not established. The design records only job titles: Gulam Rabbani, System
  Administrator; Ashikur Rahman, System Architect. **Question F2.**

---

## C. Immediate fixes

**C1. Audit-log bug (`D-017`) — confirmed, low severity.**
- *What happens:* `LeadService.create` (line 193) writes `AuditAction.USER_UPDATED` for a staff-created lead.
  Partner intake correctly writes `LEAD_CREATED` (`LeadIntakeService` lines 147 and 203).
- *Impact:* the audit trail mislabels every lead staff create. No data is lost.
- *Fix:* use `LEAD_CREATED`. One line.
- *Test:* assert exactly one `LEAD_CREATED` row with `entity_type = 'LEAD'` and the lead's dealership, and no
  `USER_UPDATED` row.

**C2. Role-editing protection (`TQ-8`) — confirmed gap, required before a second dealership.**
- *Fix:* role definitions are platform property. Creating, editing or deleting a role requires
  `platform.admin.manage`. `roles.manage` keeps assigning roles to users within one's own dealership. This depends on
  the session carrying platform permissions (review §11.4), so C2 brings that small slice forward: load active
  `platform_permission_assignments` into the principal, plus a `@platformAuthz` check.
- *This changes authorisation* (`AGENTS` §11.2). `TQ-8` already approves the outcome, but the mechanism above is
  **Question F3**.
- *Tests:*
  - a dealership administrator without the platform code receives 403 on role create, edit and delete;
  - a platform administrator succeeds;
  - role assignment to users is unchanged;
  - the permission matrix is regenerated.

---

## D. Development readiness

| Area | Readiness | Basis |
|---|---|---|
| **Database and tenancy foundation** | **Stable enough to build on.** Every CRM table is dealership-scoped and covered by isolation tests. V23 adds database enforcement later without changing application code paths | §B |
| **User access** | **Sufficient for CRM.** Sign-in, TOTP, roles per dealership and the Controller and Receptionist roles are in place. C1 and C2 can run **in parallel** with CRM work and do not have to come first, as long as C2 ships before a second dealership | — |
| **CRM data model** | **Mostly built; its specifications are still "Draft for client review".** `M-CRM`, `M-LEAD-LIFECYCLE`, `M-INTEGRATION` and `M-CRM-CONFIG` are not formally approved. The rules the milestone needs were answered in this thread (`Q-073`, `Q-077`, `Q-080`, `Q-081`, 09:36 lead and source rules), and `MD-06` approves assignment. Already built: `customers`, `leads`, `lead_vehicles`, `lead_assignments`, `customer_vehicle_interests`, `lead_intake`. New: `lead_source_touches`; nullable `leads.customer_id` plus contact name and registration on the lead. **Question F4** asks you to approve the milestone's data model | — |
| **API contracts** | **Partial.** `API_SPECIFICATION` §2.7b, §2.7c and §2.11 cover part of CRM. Endpoints built: board, lead detail and create, stage, lost, assign, customers, partner intake. **There is no generated TypeScript client:** `frontend/src/generated/` does not exist, although `AGENTS` §4 requires one. **Contracts should come before the screens**: write the spec, then the endpoints, then `pnpm openapi:generate`, then the UI | — |
| **Email reader** | **Can start now on fixtures.** Formats for 6 of 7 sources are recorded (`LEAD_EMAIL_FORMATS_2026-12-15`). The live mailbox needs Microsoft 365 credentials (§D.1) | — |
| **UI** | **Design documented and approved:** `ADR-072` (accepted) says the `crm-dashboard` skill is authoritative and Ocean Teal is primary; `DESIGN_REFERENCE`, `DESIGN_CONFLICTS`, `tokens.css` and the contrast test `tokens.test.ts` exist. The frontend has sign-in and admin screens only, and **no CRM screen yet** | — |
| **Automatic assignment** | **Consistent with BD-06 / `MD-06`.** Manual and automatic modes, with an administrator toggle (the "existing on/off" is the designed `lead_assignment_mode` setting, **not built yet**). Every eligibility and fallback detail is your own written answer, not invented: weight sets order (`Q-077`, 14 Dec 16:33); sales role, working today, not on holiday, open-lead cap default 15, exact weights, the toggle stops it (`Q-081`, 16:41); the placeholder that everyone is available (15 Dec 09:12). Out of the first milestone | — |

### D.1 External integrations — what can be built now, and what waits

| Integration | Can be developed now | Requires external access later |
|---|---|---|
| **Email (Microsoft 365, `sales@`)** | `LeadMailSource` interface; a fixture-backed mock that reads `.eml` files; MIME decoding (quoted-printable, base64, four charsets); per-source parsers for Auto Trader, CarGurus ×2, Carwow ×2, Cazoo, eBay, ClickDealer ×2; phone normalisation to E.164; registration extraction; idempotency on Message-ID or source reference; the review queue for unparseable mail; anonymised fixtures and tests | **Credentials:** `M365_TENANT_ID`, `M365_CLIENT_ID`, `M365_CLIENT_SECRET` or a certificate. **Permissions:** Graph `Mail.Read` (application), limited to `sales@cargem.co.uk` by Exchange RBAC for Applications, never tenant-wide; admin consent by an Exchange Organization Management member. **Configuration:** mailbox address, poll interval, processed-folder policy. **Deployment:** none extra, because polling needs no public address |
| **AA** | A parser stub routes AA mail to review | **One real AA lead email** (format). Sender address for source resolution |
| **Auto Trader API** | Client interface, data contract, mock server, matching an API lead to its email duplicate (`INT-R-35`) | **Commercial and API access** (partner agreement); API documentation; credential type (key and secret or OAuth); advertiser or dealer ID; sandbox; rate limits; polling or webhook model. All of checklist §8b is still open |
| **WhatsApp Cloud API** | Webhook controller with `X-Hub-Signature-256` verification; inbound message contract; send interface; mock; tests | **Credentials:** WhatsApp Business Account ID, Phone Number ID, a permanent system-user token, the app secret, and a webhook verify token (we choose it). **Meta setup:** verified Business, app with WhatsApp product, number registered (coexistence if it stays on the Business app). **Deployment:** a **public HTTPS webhook URL**, so it depends on hosting (`OD-009`) |

None of these blocks the first milestone.

---

## E. Development sequence — review of the proposed plan

| Proposed step | Verdict | Change |
|---|---|---|
| 1. Local database and browser check | Correct, but make it a **gate** for the milestone, not a separate phase | Keep first |
| 2. Fix the audit bug and role protection | Correct to do early. Neither blocks CRM; C2 needs your decision on its mechanism | Run **in parallel** with step 3 |
| 3. CRM core | Correct | Write the **API contract first** (spec, then endpoints, then generated client) |
| 4. Email reader | Correct order. Its parsers are independent of CRM screens | Parsers can run **in parallel** with step 3; wiring into lead creation waits for step 3 |
| 5. Screens | Must come **after** the contract and client generation | Keep after 3 |
| 6. Automatic assignment later | Correct | Out of M1 |

---

## F. Proposed first milestone — "M1: CRM foundation"

**Goal:** a salesperson signs in, sees the leads board and creates or opens a lead, with or without contact details.
The lead is linked to a customer and to vehicles by registration. They see every vehicle that customer asked about,
with sources, and a manager assigns the lead manually. Fixture emails from six sources become leads through the same
path. Everything is dealership-isolated and tested.

| # | Task | Reference | Files and modules | Depends on | Acceptance and tests |
|---|---|---|---|---|---|
| M1-0 | **CI**: GitHub Actions running backend `test`, `integrationTest`, `securityTest`, `spotlessCheck`, and frontend test, lint and build | `AGENTS` §3, §9; `CICD_STRATEGY` | `.github/workflows/ci.yml` | Merge | Pull requests to `main` show the checks green |
| M1-1 | **Local DB and browser gate** + demo guide | `AGENTS` §8b | `docs/demos/` | Merge | Accounts `ashikur` and `rabbani` created (System Admin + Sales Manager, `MD-13`), bootstrap fires; app boots on the empty local DB at V22_2; admin signs in; admin screens work; guide written |
| M1-2 | **`D-017`** audit action | `D-017` | `crm/internal/service/LeadService` | — | Test C1 |
| M1-3 | **Role-definition protection** with one audited exception: a new platform permission `platform.roles.manage` (additive migration) lets its holders edit or delete a shared role, never `SYSTEM_ADMIN`; create stays refused for everyone; the session loads platform permissions; the bootstrap also assigns the new code | `MD-12` and its amendment, `TQ-8`, review §11.4 | `identity` (principal, `RoleAdminService`, `PlatformBootstrapService`), migration | — | Holder edits and deletes (audited); non-holder incl. other `platform.admin.manage` holders gets 403; `SYSTEM_ADMIN` still frozen; create 403 for all; matrix passes |
| M1-3a | **Pending membership on invitation**: new `PENDING` state (additive migration); accepting leaves it pending; an administrator of the same dealership activates it, audited | `MD-11` | `identity` (`PasswordService`, membership admin), migration | — | Accepted-but-pending user refused like a non-member; activation audited; cross-dealership activation refused |
| M1-4 | **API contract** for M1 endpoints | `API_SPECIFICATION`; `INT-R-44…47`, `LEAD-R-26…28` | `docs/architecture/API_SPECIFICATION.md` | **F4** | Reviewed spec; no endpoint built outside it |
| M1-5 | **Migration `V23`*** — nullable `leads.customer_id`, `contact_first_name`, `vehicle_registration` on leads; `lead_source_touches` | `LEAD-R-26`, `INT-R-47`, ERD §6b.5 | `db/migration`, `crm` entities | M1-4 | Upgrade test from V22_2; isolation test; schema test |
| M1-6 | **Lead creation and matching service**: contact-less leads; match or create a customer by normalised phone or email; vehicle linking by registration; a source touch on every arrival; repeat enquiry attaches (`INT-R-39`) | `INT-R-36…47`, `LEAD-R-9…14, 26` | `crm/internal/service` | M1-5 | Unit tests for normalisation and matching; integration tests per rule; isolation test |
| M1-7 | **Customer 360 read endpoint**: all the customer's vehicles of interest, open leads and sources | `LEAD-R-27` | `crm` web and service | M1-6 | Permission-matrix test; isolation test; field-gating test (no cost fields) |
| M1-8 | **Source reporting query** for completed deals (data ready; report screen later) | `LEAD-R-28`, `Q-073` | `crm` read model or `v_*` view | M1-6 | Test: a deal's lead keeps its first source |
| M1-9 | **Email parsing library** (no mailbox): MIME decode, six source parsers, review routing; anonymised fixtures | `INT-R-19…47`, `LEAD_EMAIL_FORMATS` | new `integration` package, test fixtures | — | One fixture test per format; unknown format goes to `NEEDS_REVIEW`; no personal data in Git |
| M1-10 | **Wire the parser to M1-6** via a `LeadMailSource` mock | `INT-R-25`, `INT-R-35` | `integration` → `crm.api` | M1-6, M1-9 | End-to-end fixture test: email in, lead out; idempotent on re-run |
| M1-11 | **Generate the TypeScript client** | `AGENTS` §4 | `frontend/src/generated` | M1-7 | `pnpm openapi:generate` committed |
| M1-12 | **Screens**: leads board, lead detail (manual assign), customer 360 — Ocean Teal | `UI_UX_SPECIFICATION`, `ADR-072` | `frontend/src/routes/crm`, `features/crm` | M1-11 | Loading, empty, error and 403 states; axe clean; Playwright happy path |
| M1-13 | **Demo and handoff** | `AGENTS` §8b, §9.2 | `docs/demos/`, journal | All | Browser demo against fixtures; verify script |

\* The number follows the last migration. V23 was reserved for row-level security in the tenancy plan, so the
migration may be numbered `V22_3` or `V24` to keep `V23` for RLS. That is decided in M1-4.

**Definition of Done (each task):** `AGENTS` §9. That means:
- tests executed and passing;
- a permission-matrix entry and an isolation test for every new endpoint;
- the migration is new, never an edit, and upgrade-tested;
- the owning document is updated first and doc-lint passes;
- no secrets and no customer data;
- the journal and handoff are updated.

**Delivery sequence and parallelism:**

- **Sequential, coordinator-owned:** M1-0 → M1-1 → M1-4 → M1-5 → M1-6 → M1-7/M1-8 → M1-10 → M1-11 → M1-12 → M1-13.
  This is the shared schema and contract path, so one owner integrates it.
- **Independent, can be delegated in separate worktrees:**
  - M1-2, which is tiny;
  - M1-3 and M1-3a (identity only);
  - M1-9, a self-contained package with fixtures.
  None of these touches the files of the sequential path, except that M1-3 and M1-3a touch identity only.
- One coordinating agent owns architecture, integration, review and acceptance (`AGENTS` §8a.1). GitHub issues are
  created only after you agree this scope.

**Explicitly out of M1:** automatic assignment, deals and payments, the live mailbox, AA, Auto Trader API, WhatsApp,
V-RLS, platform screens, activity capture.

---

## G0. Answers received 2026-12-15 10:06

- **F1** → `MD-11`: accepting an invitation leaves the membership **pending** until an administrator activates it. Task M1-3a.
- **F2** → `MD-13`: `ashikur` and `rabbani`, both System Admin + Sales Manager; both get the platform codes through the bootstrap.
- **10:13** → `MD-12` amendment: these two may **edit or delete** roles through a separate, audited `platform.roles.manage`.
- **F3** → `MD-12`: role definitions are protected for everyone now, Cargem and platform administrators included. Any platform role editing needs a separate, approved, audited permission. Task M1-3 no longer depends on platform permissions in the session.
- **F4** → `MD-14`: data model approved with five safeguards, recorded as `LEAD-R-29`, `LEAD-R-30`, `INT-R-48`.
- **F5** (merge) — not yet answered.

## G. Questions for you

- **F1.** Should accepting an invitation **activate** the dealership membership (current behaviour since V22)? Or should
  it stay **suspended** until an administrator activates it, as described at V20?
- **F2.** Which **dealership role** should `gulam` and `ashikur` each have in Cargem, for example `SYSTEM_ADMIN`? Should
  both accounts be created as part of M1-1?
- **F3.** For `TQ-8`: may editing role definitions require **platform administrator** authority, so that Cargem's own
  administrators also need it? Or should Cargem administrators keep editing roles while a future second dealership's
  administrators are blocked?
- **F4.** Do you approve the M1 data model:
  - a lead may exist without a customer;
  - the contact first name and registration are stored on the lead;
  - the `lead_source_touches` table?
  The specifications it comes from are still marked "Draft for client review".
- **F5.** Merge as described: fast-forward `main` on `ashikur-rahman/cargem`, **create** `main` on `cargem/cargem`, then
  make it the default branch there?
