# Session 2026-12-07 — Automated lead acquisition, and two structural conflicts

> **Goal:** integrate automated lead acquisition, distribution and lead-to-deal conversion into the existing
> CRM without duplicating anything.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. Discovery first — what already existed

The brief said not to assume absence. Checked before writing:

| Area | Found |
|---|---|
| `integration` module + `integration.api` boundary | **EXISTING** in `SYSTEM_ARCHITECTURE` §3 — declared, no adapter built |
| Lead intake rules `CRM-R-8…12` | **EXISTING** — one record, idempotent, unmatched held, raw payload stored, failure visible |
| `leads` table with `source_id`, `external_ref`, `raw_payload` | **EXISTING** |
| Customer matching `ADR-056` | **EXISTING** — normalised contacts, never merge, never match on name |
| Integration requirements | **NONE** — no `FR-INT-*` existed at all |
| Connector configuration, email ingestion, sync logs | **NEW** |

So this was mostly **additive around a boundary already designed**, which is why it did not disturb CRM.

## 2. The two conflicts that genuinely change the schema

Both were found by reading the ERD before writing a rule, and both are real:

| Conflict | Existing | Required | Resolution |
|---|---|---|---|
| A lead ↔ many vehicles | `leads.vehicle_id` is **one** | Several per enquiry | `lead_vehicles` join; the column is replaced (`LEAD-R-1`) |
| A deal ↔ many vehicles | `sales.vehicle_id` is **one**, guarded by `ux_sales_live_vehicle` | One or more per deal | `sale_vehicles` join, **and the unique guard moves to it** (`ADR-071`) |

**The second one is the migration risk.** The guard must move in the same migration as the data, or a window
exists in which one car can be sold twice. That is stated in the ADR rather than buried in a migration note.

**And the discipline that keeps it correct:** the deal header gets **no** `vehicle_id`. A header field kept
"for convenience" becomes the column every report joins on, and multi-vehicle deals would silently report only
their first car.

## 3. Where the client's new instruction overrode an existing rule

`ADR-068` (yesterday) said pre-set configuration is **deactivated, never deleted**. This brief requires a
manager to **delete a stage after migrating its leads**.

**Both survive, because they address different things** (`ADR-070`): deletion is permitted **only for a stage
whose leads have been migrated**, and the stage row is **retired, not erased**. The manager gets the outcome they
asked for — the stage leaves the board — and last quarter's funnel still resolves it. A populated stage needs a
destination, a count, a confirmation and a successful migration; a failed migration changes nothing.

## 4. Judgements worth defending

**`LEAD-R-5` — one enquiry with two cars is one lead, not two.** If each vehicle became its own lead, the
customer is contacted twice about one conversation and the conversion metric counts one enquiry as two.

**`INT-R-31` — a later phone call never overwrites the acquisition source.** Trivial to read, and the single
most common way channel attribution is destroyed: the rep rings the customer and `source` becomes "phone", so
the marketing spend that produced the enquiry is unmeasurable for ever.

**`INT-R-20` — an email is never discarded for lacking information.** A sales inbox receives "is the blue one
still available?" with no name and no stock number. Discarding loses the lead; holding it for review costs a
minute. The brief is emphatic about this and it is right.

**`INT-R-5` / `INT-R-6` — provider capability is established before an adapter is built.** Four marketplaces
will not behave alike, and none of their API, webhook or licensing arrangements are stated in the brief. I have
not guessed any of them.

**`CONV-R-3` — the salesperson selects the vehicles.** The brief's own example: a customer enquires about two
cars and buys one. A "convert everything" shortcut would put the wrong car on a finance agreement.

**`PIPE-R-11` carries over** — every stage transition needs a keyboard route. A drag-only pipeline excludes
keyboard and screen-reader users from the sales process.

## 5. What the linter caught this time

Three real defects, and one I have now made **three times**:

1. **`fr-no-story`** on `FR-INT-011…014` and `FR-DEAL-002…004` — I wrote ranges (`FR-INT-010…014`) in the story
   index, and the linter matches explicit ids. Fixed by expanding them.
2. **Role counts** off by one — I set the stated count before deduplicating the grant list.
3. **Three-segment capability names again.** `crm.lead.view` reads to the linter's `module.action` grammar as the
   unknown `crm.lead`. Renamed to `crm.view_lead`.

That third one has now happened three sessions running. The grammar is the convention and a name the linter
cannot parse is a name it cannot check — I should stop reaching for a third segment.

## 6. Files created

- `docs/product/modules/M-INTEGRATION.md` — 39 rules: the gateway, adapters, dashboard, credentials, email
  ingestion, the ingestion service, reliability
- `docs/product/modules/M-LEAD-LIFECYCLE.md` — 46 rules: lead↔vehicle, lead↔customer, distribution, stage
  ownership and deletion, conversion, deal↔vehicle, navigation

## 7. Files amended

- `docs/engineering/DECISIONS.md` — `ADR-069` adapters, `ADR-070` stage retirement, `ADR-071` deal vehicles
- `docs/architecture/SECURITY_DESIGN.md` — capabilities 41–44 (`integrations.manage`, `integrations.view`,
  `crm.view_lead`, `crm.assign_lead`), grants corrected
- `docs/architecture/API_SPECIFICATION.md` — 17 new endpoints; total measured at 152
- `docs/architecture/UI_UX_SPECIFICATION.md` — 6 routes and 5 capability rows
- `docs/architecture/ERD.md` — §6b.5 connector, ingestion, lead-vehicle, assignment and sale-vehicle tables
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-INT-001…020`, `FR-LEAD-001…009`, `FR-ASGN-001…005`,
  `FR-STAGE-001…004`, `FR-CONV-001…007`, `FR-DEAL-001…004`, `FR-NAV-001…003`
- `docs/product/USER_STORIES.md` — 20 stories, 20 acceptance-criteria sections
- `docs/engineering/TESTING_STRATEGY.md` — `TST-INT/LEAD/ASGN/STAGE/CONV/NAV`
- `docs/TRACEABILITY_MATRIX.md` — 52 rows
- `docs/product/END_TO_END_FLOW.md` v1.14
- `docs/engineering/PARITY_MATRIX.md` — `PAR-270…282`; **201 rows, measured**
- `docs/README.md`

## 8. Verified

`doc-lint` passes: **404 FRs, 210 stories, 618 acceptance criteria, 295 tests, 152 endpoints, 44 permissions.**

Parity re-counted by script: **201 rows**.

## 9. What is not specified, and why

**No provider API is described.** The brief names AutoTrader, CarGurus, AA Cars and Cazoo, and says to
investigate each. None of their endpoints, authentication or licensing is stated, and `INT-R-6` forbids
assuming. `OD-INT-1` asks for it.

**The mailbox provider is unknown.** `sales@cargem.co.uk` — Microsoft 365 is a hypothesis the brief itself
raises, not a decision (`OD-INT-2`).

**Salesperson-added stage scope is unresolved.** The brief asks whether it is personal, team-shared or
approval-gated, and says to ask. `OD-STAGE-1`, unanswered deliberately.

**One question may overturn `ADR-071`:** if finance or VAT treatment requires **one sale record per vehicle**,
a multi-vehicle deal may need a parent entity instead of a join. `OD-CONV-1` records it.

## 10. Next step

Documentation is aligned and nothing is implemented, as the brief requires. The blocking questions, in order:

1. **`OD-INT-1`** — provider APIs, webhooks and licensing. Nothing in Phase 2 can start without it.
2. **`OD-INT-2`** — the mailbox provider.
3. **`OD-STAGE-1`** — scope of a salesperson-added stage.
4. **`OD-CONV-1`** — one sale per deal, or one per vehicle? This decides whether `ADR-071` stands.

Unchanged: the build order remains **MS-R2 inventory → MS-R4 CRM → MS-R3 deal** (`ADR-061`); this work lands in
**MS-R6 integrations** and **MS-R3** for the lead and deal changes.
