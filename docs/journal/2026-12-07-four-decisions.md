# Session 2026-12-07 (second) — Four decisions: framework yes, live access no, accounting pending

> **Goal:** record the client's answers to `OD-INT-1`, `OD-INT-2`, `OD-STAGE-1` and `OD-CONV-1`.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. What the four decisions actually say

| ID | Answer | Effect |
|---|---|---|
| `OD-INT-1` | Provider APIs **unconfirmed** — build the generic framework, keep live marketplaces **disabled** | 43 integration rules; per-provider readiness checklists |
| `OD-INT-2` | Mailbox provider **unconfirmed** — do not assume Microsoft 365; build against an abstraction | `INT-R-43` |
| `OD-STAGE-1` | Salesperson may add a stage **within an authorised board's scope** | Stage gains a **scope**: personal, team, company |
| `OD-CONV-1` | **CRM shape approved; accounting treatment not.** `ADR-071` may not be finalised | `ADR-071` demoted to **provisional** |

## 2. `ADR-071` had to be un-accepted

I had marked it **Accepted** yesterday. The client's instruction is explicit:

> *"Do not finalise ADR-071 or implement irreversible accounting assumptions until this clarification is
> resolved."*

It is now **PROVISIONAL**, with a table splitting what is safe to build from what is blocked:

| Safe — the CRM shape confirmed | Blocked — the accountant |
|---|---|
| One customer, one deal reference | Whether each vehicle needs **its own invoice** |
| One or many vehicles | Whether **VAT and tax point** are per vehicle |
| Separate vehicle-level price and discount lines | Whether several vehicles sit in **one accounting sale** |
| Consolidated overview | Whether a **finance agreement** needs its own transaction |

**And the design constraint that keeps both doors open:** every vehicle line can carry its **own** invoice
reference, tax-point date and financial transaction (`FR-DEAL-005`). So one invoice per deal or one per vehicle
is a **projection over the lines**, not a schema change. The CRM layer is buildable today; only the invoicing
projection waits.

That is the useful outcome here — I did not have to guess the accounting model to make progress, because the
line structure supports either.

## 3. The mock connector is what stops this stalling

`INT-R-40` makes a **mock connector a first-class connector type**: it appears in the dashboard like a real one
and runs the same ingestion path.

Without it, the whole framework would be unverifiable until a marketplace grant arrived, and every defect
would surface on the day of the first real lead. With it, normalise → match → route → notify → log is built and
proven now, and a live adapter becomes a mapping exercise.

**`INT-R-43` is the same idea for email.** The decision warns specifically against assuming Microsoft 365, so
the parser and attachment handling are written against an internal interface. Choosing a provider later is an
adapter, not a CRM change.

## 4. The stage scope is one column, not three mechanisms

`OD-STAGE-1` offered three possible scopes. The client's answer is that **all three coexist**, which sounds
like three mechanisms and is not:

| Scope | Visible to |
|---|---|
| `PERSONAL` | Its author only |
| `TEAM` | Everyone with access to that board |
| `COMPANY` | Everyone, under management control |

A `scope` column plus an owner or team reference explains all three (`STAGE-R-3`, `FR-STAGE-005`). The
capability split matters too: a salesperson may **add** a rung to their own ladder but may not **remove** one
from anybody's (`STAGE-R-2` vs `STAGE-R-4`), because one without the other is how a board silently loses history.

`STAGE-R-8` records the deliberate non-decision: **no manager approval for personal stages**, per the client's
instruction; tighter control on shared boards is a permission to switch on, not a workflow to build.

## 5. A documentation defect I caused, caught and fixed

Replacing §5 of `M-LEAD-LIFECYCLE` left the **old rule table** in place below the new one, so `STAGE-R-1…7`
each appeared twice — 16 rows for 9 rules.

The linter does not check module rule-id uniqueness (it has not since the `M-CRM` incident), so I caught it by
running my own duplicate scan after the edit. **This is the second time this exact pattern has happened** —
inserting a replacement section without removing the original. Worth stating plainly rather than fixing
quietly: it is a repeatable mistake and it needs a check, not more care.

## 6. Files amended

- `docs/engineering/DECISIONS.md` — `ADR-071` marked **PROVISIONAL** with the safe/blocked split and the
  projection constraint
- `docs/product/modules/M-INTEGRATION.md` — `INT-R-40…43`; §8a build-now vs blocked; **§8b readiness checklists**
  for AutoTrader, CarGurus, AA Cars, Cazoo, the website and the mailbox
- `docs/product/modules/M-LEAD-LIFECYCLE.md` — §5 rewritten as `STAGE-R-1…9` with the scope model; `OD-STAGE-1`
  closed and removed; stale duplicate block deleted
- `docs/product/crm-reservation/09-BUSINESS-DECISIONS.md` — `BD-016…019`
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-INT-021…025`, `FR-STAGE-005…007`, `FR-DEAL-005…006`
- `docs/product/USER_STORIES.md` — `US-INT-008…010`, `US-STAGE-003`, `US-CONV-005` plus criteria
- `docs/engineering/TESTING_STRATEGY.md` — `TST-INT-008…010`, `TST-STAGE-003`, `TST-CONV-005`
- `docs/TRACEABILITY_MATRIX.md` — 10 rows
- `docs/engineering/PARITY_MATRIX.md` — `PAR-283…287`; **206 rows, measured**
- `docs/CHANGELOG.md`

## 7. Verified

`doc-lint` passes: **414 FRs, 215 stories, 629 acceptance criteria, 300 tests, 152 endpoints, 44 permissions.**

Rule-id uniqueness in `M-LEAD-LIFECYCLE` verified by script: **50 rules, 0 duplicates.**
Parity re-counted by script: **206 rows** (204 NEW, 1 GREEN, 1 DEFERRED).

## 8. What can be built now, and what cannot

**Permitted immediately** — the whole generic layer: connector framework, settings UI, mock adapters, email
abstraction and parsing against test data, normalisation, customer and vehicle matching, distribution, board
configuration, role access, and the deal↔vehicle relationship.

**Blocked, pending external confirmation:**

| Blocked | Waiting on |
|---|---|
| Every live marketplace adapter | `BD-016` — provider documentation, credentials and licensing |
| Live mailbox connection | `BD-017` — the actual mailbox provider |
| Invoicing, VAT and tax-point projection | `BD-019` — the accountant's four answers |

**One connector is not blocked by anybody:** the Cargem website form. `M-INTEGRATION` §8b lists it with four
items and no third party, which makes it the first genuinely live connector and a real proof of the pipeline
before any marketplace grant arrives.

## 9. Next step

Nothing in this batch blocks the build. The remaining questions are external, and each has a named owner:

1. **`BD-016`** — approach each provider for API documentation, credentials and licensing. Four separate
   conversations, and none can be started by engineering.
2. **`BD-017`** — establish who hosts `sales@cargem.co.uk`. A single question to whoever manages Cargem's email.
3. **`BD-019`** — put the four accounting questions to the accountant, **alongside `OD-PAY-1`** (the tax point),
   which is the same conversation.

`OD-STAGE-1` is closed and needs nothing further.
