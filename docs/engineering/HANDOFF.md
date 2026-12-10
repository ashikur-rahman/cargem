# HANDOFF — Resume Here

> **Purpose:** everything a fresh session needs to continue without re-reading the whole planning set.
> **Read this first, then run `node scripts/session-start.mjs`, then the newest `docs/journal/` entry.**
> **Last updated:** 2026-12-08 · branch `docs/rebaseline` · the script prints the exact commit.

---

## 0. Where to start, right now

**CRM is specified and its core is built.** Read
[the 2026-12-10 journal](../journal/2026-12-10-crm-spec-and-core.md) first, then
[M-CRM-AUTOMATION](../product/modules/M-CRM-AUTOMATION.md).

**Scope is now Admin + CRM** (`ADR-087`); full inventory is deferred. `docs/product/modules/M-CRM.md` §8.1 is
the lead-screen specification and §5.2 of `M-LEAD-LIFECYCLE` is the Lost rule.

**Built:** `V16`/`V17` (CRM schema + seed), `com.cargem.crm` domain and service, and six endpoints —
`GET /crm/board`, `GET /crm/leads/{id}`, `POST /crm/leads`, `POST /crm/leads/{id}/stage`, `.../lost`, `.../assign`.
88 backend tests pass.

**Not built, in order:** the CRM UI (board, lead screen, settings), the automation dispatcher behind
`EmailPort`/`SmsPort`, activities/messages/reports, weighted round-robin assignment.

**Ask before wiring a real provider:** `Q-019` SMS provider, `Q-020` placeholder list, `Q-023` send capability.

---

**The 2026-12-09 stakeholder meeting has been reconciled.** Read, in this order:

1. [PRODUCTION_READINESS_ASSESSMENT.md](./PRODUCTION_READINESS_ASSESSMENT.md) — the verdict is **not
   production-ready**; it names the seven blockers and what is genuinely built.
2. [CLARIFICATION_REGISTER.md](./CLARIFICATION_REGISTER.md) — `Q-001…Q-016`. Four gate the next modules:
   `Q-003` (invoicing), `Q-011` (reservation multiplicity), `Q-001` (`Report` status), `Q-002` (team).
3. [REQUIREMENTS_RECONCILIATION_2026-12-09.md](./REQUIREMENTS_RECONCILIATION_2026-12-09.md) — every
   stakeholder item classified 1–7 with evidence.
4. [DOCUMENTATION_DEFECTS.md](./DOCUMENTATION_DEFECTS.md) — 24 open defects; **DD-18 is money-producing**.

**Measured, not estimated:** 3 of 20 backend modules, 30 of 156 endpoints, 20 of ~66 tables, 8 of 32 routes,
21 of 316 documented tests automated, **no CI workflows**, and no OpenAPI client despite the API document
claiming one.

**Ten decisions now recorded** (four structural, six clarification answers): roles stay at 9 but
runtime-editable (`Q-006` outstanding); six vehicle status labels over the 17-value enum (`WORKFLOWS` §2.2);
six provisional CRM stages (`M-CRM-CONFIG` §3.0); **four-year retention from the sale date** (`ADR-076`);
**`Report` is a reporting capability, not a status** (`ADR-080`); **sales team is a role, not an entity**
(`ADR-078`); **the platform issues the invoice and a gate-pass barcode** (`ADR-077`, supersedes `NG1`);
**quotation is a Deal Builder document** (`ADR-079`); the **hold is two-stage** (`ADR-081`); **a vehicle may
queue reservations** (`FR-LIFE-004`).

**Next work is blocked on:** the Sales Controller role and the `invoice.create` capability that `ADR-077`
needs, the **gate-pass design** (`Q-017`), and the accountant's batch (`Q-010`, `Q-013`, `Q-014`, `OD-VAT-1`,
`OD-PAY-1`, `BD-012`, `BD-019`).

Before anything else, read
[DEVELOPMENT_READINESS.md](./DEVELOPMENT_READINESS.md) — it states what is ready per area, the four questions
that would improve the build, and the recommended first milestone (`MS-R1` authorisation core).

Quick position: **418 requirements · 224 stories · 662 acceptance criteria · 315 tests · 156 endpoints ·
44 permissions · 76 ADRs · 206 parity rows.** `doc-lint` passes; `verify-vat-examples.mjs` passes.

**Both identity blockers are now resolved in code.**

- **Username is the sign-in identity** (`ADR-073`, `V13`). `users.username` is `NOT NULL UNIQUE`, lowercase,
  and can never contain `@` — which keeps the username and email namespaces disjoint. `email` is **optional
  contact data**. Login takes `{identifier, password}`. The username is the principal name, so sessions,
  revocation and audit actor names all follow it.
- **All 44 permissions are seeded** (`ADR-074`, `V14`). `SYSTEM_ADMIN`=44, `SALES_MANAGER`=24,
  `SALES_EXECUTIVE`=11, `FINANCE_OFFICER`=13, `DIRECTOR`=29 (unchanged by design). The Java `Permissions`
  constants and `PermissionsCatalogTest` are at 44 too — a code that exists in the database but not in code
  would deny everyone silently.

Both were verified against a real PostgreSQL 16 — fresh install **and** the upgrade path with seeded users —
not merely reviewed.

**Read `DEFECT_REGISTER.md` before trusting the build.** It records what was broken and what is still open:
`D-001` (the backend did not compile at `HEAD`) and `D-002`/`D-004` (missing ESLint, nonexistent Checkstyle task)
are **fixed**; `D-005` (role create/delete refusals untested) is open.

**Authentication is now complete enough to build on.** `ADR-075` approved TOTP for all staff and
administrator-assisted recovery, superseding `ADR-027` and closing `OD-001`:

- **Username + password + TOTP**; an email address is never required at any point (`ADR-073`).
- **Recovery is administrator-assisted**: a temporary credential returned once (single-use, expiring, forcing a
  change) and a second-factor reset that requires re-enrolment. Audited, never logging the secret.
- **Restricted sessions** are a real mechanism, not a hint: `RestrictionPolicy` is an allow-list and
  `RestrictedSessionFilter` denies by default.
- **Read `docs/product/ACCOUNT_RECOVERY.md`** before touching any of it.

**Two gaps to know before starting UI work:**

1. **ROUTE-01a and ROUTE-01b are specified but not built.** The server enforces the restriction correctly, so a
   restricted user currently meets a 403 rather than the screen that fixes it.
2. **The TOTP secret is not encrypted at rest** (`AR-08`, `RISK-TOTP-1`). Required before production; needs the
   key-management decision `OD-009`.

**Four questions are outstanding** — three answerable by the client, one by the accountant:

1. The real **vehicle status list and order** (`OD-NEWIN-1`)
2. The **dealer margin formula** — 20% of *what*? (`BD-012`, accountant)
3. Is a **"sales team"** a concept Cargem has today? (`OD-ASSIGN-1`)
4. The real **sales stages**, in order (`OD-CFG-1`)

None of them blocks `MS-R1`.

---

## 1. Where the project actually stands

The programme is a **replatform** of a live **FileMaker Pro 12** dealership system (~286,000 vehicle
records, ~100 tables, 80 accounts), not a greenfield build. It is currently in **requirements capture**:
the client walks through one module at a time, we write the specification, wire it into the requirement
chain, and commit. **No application code is being written**, and only MS-0 (walking skeleton) and MS-1
(identity, RBAC, audit, settings) have been delivered.

**The build order was fixed by the client on 2026-12-05: inventory first (MS-R2), then CRM (MS-R4).** Note
that CRM is **MS-R4**, not MS-R3 — identifiers are permanent and the change is a *build order*, not a
relabel. The deal module (`MS-R3`) is therefore built after CRM (ADR-061, `IMPLEMENTATION_ROADMAP` §1a).

## 2. What is specified

| Module | Document | Rules | State |
|---|---|---|---|
| Due-In — purchase intake | `M-DUE_IN` | 49 | Complete |
| New In — record, arrival, preparation | `M-NEW_IN` | 104 | Complete, awaiting Stock/Marketing depth |
| Logistics — movement, jobs | `M-LOGISTICS` | 73 | Complete, awaiting open-item answers |
| Booking, diary, part exchange | `M-BOOKING` | 33 | Complete |
| CRM — identity, leads, routing | `M-CRM` | 51 | Complete |
| Deal settlement and invoice | `M-PAYMENT` | 23 | Complete |
| Automatic jobs | `M-JOBS` | 33 | Complete |
| Mobile apps | `M-MOBILE` | 44 | Complete |
| Admin metrics | `M-METRICS` | 17 | Complete |

Plus the ten-document package in `docs/product/crm-reservation/` — BRD, FSD, TSD, database design,
workflows, UI, test plan, roadmap, business decisions and traceability, covering customer identity,
reservations, deposits and refunds.

**Not yet walked through:** workshop job cards in depth, finance and commissions, documents and AI search,
HR, the tablet MOT tab, and the Admin tab's action-bar semantics.

`docs/product/END_TO_END_FLOW.md` (currently v1.9) is the one-page picture and is **updated at the end of
every walkthrough** (`AGENTS.md` §8.1). Its §5 coverage table is the authoritative specified/not view.

## 3. The decisions that shape everything

`DECISIONS.md` §2 is the index (60 ADRs). These constrain new work most:

| Ref | Decision | Consequence |
|---|---|---|
| ADR-029 | Replatform, not greenfield | Parity matrix is the scoreboard |
| ADR-030 | VAT by stock scheme (Margin / Standard) | Never compute VAT inline; use the VAT model |
| ADR-040 | Field-level `change_log` | Every mutable entity gets change history — no exceptions |
| ADR-042 | Runtime-editable privilege sets | Capabilities in metadata, **grants in the database** |
| ADR-045 | Shared-schema tenancy with RLS | Every business table carries `tenant_id`; no query without tenant scope |
| ADR-046 | Platform → Tenant → Site → Location area | Sites are **data**; never hard-code Rainham, Beckton, Canning Town or Thames |
| ADR-047 | Module catalogue + tenant entitlement | Modules exist at **every site**; restriction is by role and permission |
| ADR-052 | Viewing takes no hold; reservation does | Many viewings per car, one primary reservation |
| ADR-055 | One PRIMARY reservation + many SECONDARY | Reverses the old one-active-row index; the double-selling guard survives |
| ADR-057 | Two mobile apps, one API | Driver and workshop apps; workshop tablet never requests location |
| ADR-058 | Deadlines create jobs automatically | One open job per vehicle per destination |
| ADR-059 | Metrics defined once, server-side, drillable | Gross profit from the VAT model, never `sale − cost` |
| ADR-060 | Invoice only at zero balance | Tax point moves to final payment (`OD-PAY-1` for the accountant) |
| ADR-061 | Milestone ids are permanent; priority is a build order | Never relabel `MS-R*`; build R2 → R4 (CRM) → R3 (deal) |

## 4. The eight answers the client has given

Recorded here because they override defaults elsewhere.

| Question | Answer |
|---|---|
| Viewing location | **Rainham only**, held as configuration; any viewing for a car elsewhere creates a job immediately |
| Parts purchase | Initiated by a **manager or supervisor**, recorded with initiator |
| Driver devices | **Company phones on a business line** |
| The £99 | A **deductible deposit**, not a fee |
| WhatsApp | Twilio or Meta Cloud API, behind one adapter |
| Conversation storage | **Only the actual conversation**; AI **reviews only** |
| Payment methods | **Cash and bank transfer**; PX, discount and the £99 all deducted as lines |
| Invoice timing | **Only when the balance is zero** |

## 5. Conventions a new session must not break

1. **Never edit an applied migration.** Add a new one.
2. **IDs are permanent.** One exception recorded: `STK-` → `NEWIN-`. Do not create another.
3. **The module document is the source of truth**; the flow document is a view. Where they disagree, the
   module wins and the flow is corrected.
4. **Every walkthrough ends with:** module spec → `FR-` → `US-`/`AC-` → `TST-` → `PAR-` → `OD-` → flow
   document → journal → CHANGELOG → commit → push.
5. **Run `node scripts/doc-lint.mjs`** before every commit. It enforces the whole chain and fails the build
   on a gap.
6. **Measure, never estimate.** Three count errors were made by estimating; `scripts/session-start.mjs`
   prints the real numbers.
7. **Never guess a business rule.** Ask, or record an `OD-` with a proposed default.

## 6. How a walkthrough is processed

1. Read the client's message and screenshots; note what they **emphasise**, not just what is visible.
2. Write the module spec with: position in the flow, the client's words **verbatim** where they set a rule,
   graded fields, `RULE-` ids, what to keep/simplify/drop with reasons, edge cases, permissions, open questions.
3. Wire it in: `FR-` in the PRD, `US-`/`AC-` in USER_STORIES, `TST-` in TESTING_STRATEGY, `PAR-` in
   PARITY_MATRIX, `OD-` in the module doc.
4. Update `END_TO_END_FLOW.md` (§1, §2, §5, §8) and bump its version.
5. Journal + CHANGELOG, then commit and push.

When the client supplies a **correction**, amend the existing document **in place with a dated note** rather
than silently rewriting it, and record the reversal in `DECISIONS.md`. The corrections are the valuable part.

## 7. Measuring the state (never estimate)

```bash
node scripts/session-start.mjs      # the whole briefing, all counts measured
node scripts/doc-lint.mjs           # the requirement chain must pass
```

## 8. What is blocking

| ID | Question | Blocks |
|---|---|---|
| `BD-004` | Which cancellations make a deposit refundable | The refund module's core rule |
| `BD-001` | Are multiple deposits on one vehicle unconditional or manager-approved | Secondary reservations |
| `BD-003` | Who owns the deposit when a different person buys | Refund recipient |
| `BD-008` | Approve refunds before submission, or auto-submit | Refund automation |
| `OD-PAY-1` | Is the tax point the date of final payment | **Needs the accountant** |
| `OD-MET-1` | Real cash balance, or movement record with manual opening | The cash tile |
| `OD-MET-2` | What counts as "a wash" | The client's own example metric |
| `OD-NEWIN-1` | The real vehicle status list and order | Lifecycle and every report |
| `OD-VAT-1` | Margin-scheme invoice presentation | Deal and invoice build |
| `OD-MIG-1` | FileMaker extraction method and cutover window | MS-R0 |

118 of 127 recorded `OD-` decisions remain open, but most carry a workable interim default. The ten
`BD-` decisions have no default at all — they are business policy, and four of them block Phase 2 of the
reservation package.

## 9. Known traps — learned painfully

| Trap | Why it bites |
|---|---|
| Folding logistics status into the vehicle lifecycle | Adds meaningless states; every report must filter them |
| Modelling one assignment per vehicle instead of a job | A six-car load becomes six assignments and a fan-out |
| Treating a colour as a stored value | Brake pads are millimetres; three items are free text |
| Writing "VAT as metadata" | Two stock schemes need real arithmetic; fee VAT is not reclaimed |
| Trusting a naive geo-fence | A car driving past a site is "arrived", all day |
| Computing gross profit as `sale − cost` | Margin-scheme cars are VAT-inclusive; it overstates every sale |
| Showing a queued mobile event as sent | The driver stops chasing it and the car is in the wrong place |
| Dropping the reservation unique index | Two customers both told they have the car |
| Reporting "cash" as a bank balance | The platform only knows movements |
| Estimating a count in a summary | It has been wrong three times; measure it |
| Assuming chat history persists | It does not. The repository is the only memory |

## 10. Resuming on a different machine

This is the process for moving between computers. **The repository carries the context; this chat does not.**

```bash
git clone https://github.com/ashikur-rahman/cargem.git     # first time only
cd cargem
git checkout docs/rebaseline
git pull origin docs/rebaseline

node scripts/session-start.mjs     # prints exactly where work stopped
```

Then open a new session and say:

> *"Read `docs/engineering/HANDOFF.md`, run `node scripts/session-start.mjs`, and continue from the recorded
> next step."*

That is sufficient. Everything needed — position, decisions, answers, blockers, traps, the exact next step —
lives in committed files. Nothing of value exists only in a chat window, and that is deliberate.

**At the end of every session**, before closing the laptop:

```bash
node scripts/doc-lint.mjs
git add -A
git commit -F <message-file>
git push origin docs/rebaseline
```

If `git push` asks for credentials and the terminal cannot prompt, push from a normal terminal window once
— the credential manager caches it, and later pushes work from anywhere.
