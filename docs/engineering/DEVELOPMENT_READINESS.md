# Development Readiness — Admin/User Access, CRM and Inventory

> **Purpose:** the gap analysis requested before development starts. What is ready, what is not, and what
> must be answered first — for the three areas the client named: **admin user access**, **CRM** and
> **inventory**.
> **Prepared:** 2026-12-07 · Documentation only; no code written.
> **How to read it:** every gap has an owner and a blocking severity. `BLOCKER` means the affected feature
> cannot be built correctly. `DEFER` means it can be built with a stated assumption.

---

## 1. Bottom line

| Area | Readiness | Can we start? |
|---|---|---|
| **Admin / User access** (MS-R1 authorisation core) | **High** | **Yes.** 44 capabilities, runtime privilege sets, menu model, field gating, all decided. |
| **Inventory** (MS-R2) | **High**, with two gaps | **Yes**, except the profit display, which needs `BD-012`. |
| **CRM** (MS-R4) | **Medium-high** | **Yes** for intake, matching, distribution, boards and conversion. Live provider connections are blocked but mock connectors are not. |

**Three of the four questions below are answerable by you in one message each. One needs your accountant.**

---

## 2. Admin / User access — the foundation

This is **MS-R1**, and it is genuinely ready. It is also the right thing to build first, because everything
else depends on it: inventory screens and CRM screens both need `@PreAuthorize`, field gating and the menu.

### 2.1 What is decided

| Item | Document | State |
|---|---|---|
| 44 capabilities in a catalogue | `SECURITY_DESIGN` §4.2 | Complete |
| Runtime-editable privilege sets | `ADR-042`, `ADR-048` | Complete |
| Grant matrix and role seeding | `SECURITY_DESIGN` §4.3 | Complete, 44 permissions mapped to 9 roles |
| Field gating (`FieldAccessPolicy`) | `SECURITY_DESIGN` §4.5 | Complete |
| Server-driven menu and `/me` | `ADR-043` | Complete |
| Site and tenant scope | `ADR-045`, `ADR-046`, `ADR-048` | Complete |
| Per-field change log | `ADR-040` | Complete |

### 2.2 The gaps

| # | Gap | Severity | Owner |
|---|---|---|---|
| **A1** | **The 28 named privilege sets are seeded as names, not as grants.** The client supplied 29 names; the live FileMaker system has ~23 sets and 80 accounts. Which capability each set holds is **not yet mapped**. | **BLOCKER for a real deployment.** Not a blocker for building the mechanism — seed the 9 documented roles first. | Client / Admin |
| **A2** | `OD-PRIV-1` — the per-set Records/Layouts/Scripts grants were **verified from the live system** but not yet converted into the 44-capability model. | Medium | Engineering, after A1 |
| **A3** | No decision on **who may edit privilege sets** beyond `roles.manage`. In a 5–30 person dealership, giving that to one person is a single point of failure. | Low — default to `SYSTEM_ADMIN` + `DIRECTOR` | Client |

**Judgement — build the mechanism, defer the mapping.** A1 does not stop MS-R1: the engine, the tables, the
evaluator and the matrix suite are all buildable and testable against the 9 documented roles. The 28-set
mapping is a **data** exercise that can happen in parallel, and the system will not be wrong while it waits.
What must not happen is *inventing* 28 grant sets — that is exactly the `ADR-042` mistake in reverse.

---

## 3. Inventory — the deepest specification

104 rules in `M-NEW_IN`, 17 lifecycle statuses, 27 transitions, a cost ledger, MPI and health check. It is the
most complete module in the set.

### 3.1 The gaps

| # | Gap | Severity | Owner |
|---|---|---|---|
| **I1** | **`OD-NEWIN-1` — the real vehicle status list and order.** I derived 17 statuses from screenshots and the live Admin tab; the client's mental model may differ, and every report filters on this. | **BLOCKER for reporting.** Not for the record itself. | Client — one screenshot of the live status dropdown settles it |
| **I2** | **`BD-012` — the dealer margin formula.** The *rate* is confirmed at 20%; the **base** is not. `SET-R-9` stores it but consumes nothing. | **BLOCKER for the profit display** | Client / accountant |
| **I3** | `OD-VAT-1` — how a margin-scheme invoice presents tax to the customer. Internal arithmetic is settled (`VAT-8…14`); presentation is not. | Blocks the customer document, not the deal | Accountant |
| **I4** | `OD-DUE-11…14` — four Due-In save-gate questions (hard vs soft save, funding start, completed meaning, cancellable after completion). | Medium — Due-In is MS-R3, not MS-R2 | Client |

**`I2` is the one that worries me most for inventory**, because profit is the number a dealership watches.
But note the precise scope: **VAT calculation is fully specified and verified** (`VAT-8…14`, both worked
examples, `verify-vat-examples.mjs`). What is undefined is the separate **dealer margin rate** applied on top.
Those are different numbers and the documents now keep them apart.

---

## 4. CRM — the broadest specification

90 rules in `M-CRM`, 50 in `M-LEAD-LIFECYCLE`, 53 in `M-CRM-CONFIG`, 25 in activities, 43 in integration.

### 4.1 The gaps

| # | Gap | Severity | Owner |
|---|---|---|---|
| **C1** | `BD-016` — four marketplace APIs, authentication, licensing unconfirmed | **BLOCKER for live adapters only.** Mock connectors cover the framework. | Client → providers |
| **C2** | `BD-017` — the mailbox provider for `sales@cargem.co.uk` is unknown | Blocks live email only; the abstraction is buildable | Client → IT |
| **C3** | `OD-CFG-1` — **the real pre-set stage list** for Cargem's sales process. The reference product's stages are a SaaS company's. | **Medium.** The board cannot be seeded correctly without it | Client |
| **C4** | `OD-CFG-4` — pre-set **lost reasons** for a car dealership. "Trial expired" is not one. | Low — start with a short seeded list | Client |
| **C5** | `OD-CFG-2` — should stages carry **probability** at all, or is the funnel purely categorical? | Medium — changes weighted forecasting | Client |
| **C6** | `OD-ASSIGN-1` — **is a "team" a concept Cargem has today**, or must it be created? `ASSIGN-R-2` assumes it maps to existing structures. | **Medium** — the distribution model depends on it | Client |
| **C7** | `OD-CFG-6` — are custom fields permitted on leads and deals, or is the field set fixed for launch? | Low | Client |

**`C3` and `C6` are the two that would actually bite.** C3 because a board seeded with invented stages gets
reorganised on day one, and C6 because the manager → controller → team → salesperson hierarchy is central to
the brief but I have never seen how Cargem represents a team.

---

## 5. What is genuinely ready to build

**No further decisions needed:**

- MS-R1 authorisation engine, privilege tables, evaluator, field gating, menu, matrix suite
- Tenant and site scope, RLS, isolation tests
- The change log and the record history panel
- The module kit (entity descriptors, generated CRUD, schema-driven UI)
- Inventory: vehicle record, lifecycle and transitions, cost ledger, MPI and health check, documents
- Inventory VAT: both schemes, verified against the worked examples
- CRM: lead intake framework, customer matching, vehicle matching, distribution, board configuration,
  mock connectors, email ingestion abstraction, lead→deal conversion structure

**Buildable with a stated assumption** (record the assumption, do not hide it):

- Inventory profit display — build the columns, leave the margin rate inert (`SET-R-9`)
- CRM boards — seed with a short provisional stage list, marked as provisional in configuration
- Live connectors — build adapters, leave them disabled behind the readiness checklists

---

## 6. The four questions to answer before development

| # | Question | Who | What it unblocks |
|---|---|---|---|
| **1** | **The real vehicle status list and order** — a screenshot of the live dropdown | You | `OD-NEWIN-1`; every inventory report |
| **2** | **The dealer margin formula** — 20% of *what*? | You / accountant | `BD-012`; the profit column |
| **3** | **Is a "sales team" a thing Cargem has today?** And if so, who is in which team? | You | `OD-ASSIGN-1`; the distribution model |
| **4** | **The real sales stages** — the order a car actually goes through, start to sold | You | `OD-CFG-1`; the CRM board |

**Question 2 can go to the accountant alongside the four invoicing questions (`BD-019`) and the tax-point
question (`OD-PAY-1`)** — they are the same conversation and should be asked together.

---

## 7. What I would build first, and why

The client's stated order is inventory → CRM → deal (`MS-R2` → `MS-R4` → `MS-R3`, `ADR-061`). I agree with
that order, with **one addition before it**:

**`MS-R1` first**, then inventory. The reason is not process preference: inventory and CRM screens both need
`@PreAuthorize`, field gating and the menu, and **retrofitting authorisation onto built screens is the single
most expensive mistake available here.** MS-R1 is also the highest-confidence area of the three, so it
carries the least risk of rework.

**Not** a separate "admin module". The admin surface is a set of screens over MS-R1's tables, not a second
system.

---

## 8. Risks worth naming

| Risk | Why it matters | Mitigation |
|---|---|---|
| **28 privilege sets invented rather than mapped** | The live system's real grants are the authority; guessing produces a system staff cannot use | Build the engine; map from the live system (A1) |
| **Profit displayed before `BD-012`** | A plausible number with the wrong base is worse than no number | The rate stays inert until answered |
| **Stages seeded from the reference product** | A board that does not match how the desk works gets ignored | `OD-CFG-1` |
| **Authorisation retrofitted** | Expensive and easy to get wrong | MS-R1 first |
| **Live connectors attempted without provider access** | Wasted work and possible T&Cs breach | Mock connectors + readiness checklists |
| **Scope creep from reference screenshots** | They show capability, not requirements | `M-CRM-CONFIG` §10 records what is deliberately not copied |

---

## 9. Summary for the decision

**Development can start tomorrow** on `MS-R1` — the authorisation core, which is the foundation and the
highest-confidence area — with no further answers.

**Inventory can start the day after**, except the profit column.

**CRM can start in parallel** for everything except live provider connections.

**Four questions would improve the build, and two of them would prevent rework**: the real status list (`1`)
and the real sales stages (`4`). Neither blocks starting; both are cheaper to answer now than to fix later.
