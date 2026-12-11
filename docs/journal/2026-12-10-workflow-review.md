# 2026-12-10 — Full workflow review (planning only)

## 1. Goal

Reconcile the client's complete business operation — CRM, acquisition and OCR, transport, New In, workshop and
WIP, reservations, reporting and AI — against the existing specification, and produce a dependency-aware plan
**without** changing the immediate CRM delivery or any approved decision.

## 2. What was actually possible

**The transcript was not supplied.** The brief contained a requirement enumeration (§4), not the meeting
transcript. The review is therefore against that enumeration, and the report says so at the top and in the
validation table (`R-15`). Any requirement not named there is unanalysed. This is the report's main
limitation, and the next session should treat the transcript as the missing input if one exists.

No requirement was invented. Every new requirement carries a question rather than an assumed answer.

## 3. What was produced

`docs/engineering/WORKFLOW_REVIEW_2026-12-10.md`, ten deliverables:

1. Executive summary.
2. A 56-row reconciliation matrix using the brief's seven classifications; `EXISTING_IMPLEMENTED` only where
   code was verified.
3. A 20-stage end-to-end process with the cross-module dependency named per stage.
4. A 16-module impact assessment, every item assigned to an existing module — **no new module proposed**.
5. The CRM A/B/C split: A finishes the agreed scope, B follows the first walkthrough, C waits on providers.
6. Data and architecture assessment, including the WIP separation table.
7. Eighteen new questions, `Q-045…Q-062`.
8. A 17-work-package roadmap with dependencies, complexity and execution order.
9. A 15-risk register.
10. A handoff proposal, applied as `HANDOFF.md` §0.2a.

## 4. The decision that mattered

**WIP versus landed cost.** `vehicle_costs` records only *incurred* cost; landed cost is the sum of live rows
(`ERD` §5.4, `VAT-8`). The client wants ordered, allocated, consumed, returned and wasted money visible at any
moment. Adding committed rows to that ledger would inflate landed cost and every margin figure.

Proposal: a **read-only** `v_workshop_wip` over order lines and task costs, separating `committed`,
`received`, `consumed`, `credited`, `unrecovered`. No writes, no new ledger, no change to `vehicle_costs`.

This is `Q-045` and it blocks the WIP build, not CRM.

## 5. What was deliberately not done

- No source, schema, migration, API or frontend change.
- No `ADR`, milestone or requirement changed. `MS-R4` is still CRM, `MS-R2` still inventory.
- No new module. No new dependency. No vector store.
- No GitHub issue created or closed.
- No re-ask of questions an existing `ADR` already answers.

## 6. Questions added

`Q-045…Q-062` in the register. Four block affected builds:

| ID | Question | Blocks |
|---|---|---|
| `Q-045` | WIP at committed cost, incurred cost, or both? | WIP view and reports |
| `Q-046` | HPI/finance settlement: cost line, separate payment, or both? | Due-In guard (`OD-DUE-5`) |
| `Q-055` | Hot/Warm/Cold: manual, derived, or imported? | CRM extension B |
| `Q-059` | Business customer: company record or a name field? | CRM schema (`V18–V20`) |

The deferrable set was renumbered sequentially when entered in the register; the draft-label mapping is in the
report's D7.

## 7. Files changed

| File | Change |
|---|---|
| `docs/engineering/WORKFLOW_REVIEW_2026-12-10.md` | **New** — the full report |
| `docs/engineering/CLARIFICATION_REGISTER.md` | New §4 (`Q-045…Q-062`); summary renumbered to §5 and updated to 62 |
| `docs/engineering/HANDOFF.md` | New §0.2a — proposal, four blockers, CRM unaffected, transcript gap |
| `docs/CHANGELOG.md` | 2026-12-10 (third) entry |
| `docs/engineering/SESSION_JOURNAL.md` | This row |
| `docs/journal/2026-12-10-workflow-review.md` | This entry |

## 8. Open questions and next step

- **Blocking:** `Q-045`, `Q-046`, `Q-055`, `Q-059`.
- **Missing input:** the meeting transcript, if one exists beyond the brief's enumeration.
- **Next step:** answer the four questions, then continue the CRM UI (`WP-1`: `/crm/pipeline` and
  `/crm/leads/:publicId` against the six built endpoints). Do **not** start Due-In, workshop, WIP or AI work.

**Status of this work: Specified / planned only.** Nothing in this review is implemented, tested or
demonstrated. The report is a proposal awaiting answers, not a delivery.

## 9. Amendment — email-first acquisition (same day)

After the review was written, the client confirmed the channel position: **only Auto Trader exposes an API.**
CarGurus, AA, Carwow, Cazoo, eBay Motors Group and **ClickDealer** (the Cargem website provider) send leads by
email to `sales@cargem.co.uk`, and Auto Trader also sends an email copy. Recorded as **`ADR-091`**.

**What this changed, and what it did not.**

- The mailbox becomes the **primary** channel; `M-INTEGRATION` §2.1 was corrected because it still listed
  CarGurus, AA Cars and Cazoo as API sources — a real contradiction between the spec and the business.
- `INT-R-33…37` added: multi-source mailbox, per-source parsing proven against a real message, Auto Trader
  cross-channel dedupe, customer created only from a verified identifier, and email treated as untrusted input.
- `ACQ-R-24…26` and `FR-INT-026…028` record the same at module and requirement level, at `MS-R4`.
- The email connector moves into the CRM slice; the API adapters stay `MS-R6`. Milestones keep their identifiers.
- I did **not** rewrite the report's D2 or D8: the report is a dated proposal, so it carries an amendment
  instead (`AGENTS.md` §8.1 discipline applied to a planning document).

**Explicitly not done: no parser was written.** Six parsers built from a description would look finished and fail
on the first live lead. The unblocking set is `Q-063` (mailbox provider), `Q-064` (live inbox vs dedicated
address) and **`Q-065` (one real message per source)**. `Q-066` settles the Auto Trader duplicate rule; `Q-067`
and `Q-068` can follow.

**Words matter here:** the client said "scraping or extracting customer details from the email messages". We
extract from **what the provider sends**. We do not scrape provider websites or portals — that is a different
activity, with different terms and different failure modes.

## 10. The flow document had drifted — corrected

The client asked whether today's workflows were reflected in `END_TO_END_FLOW.md`. They were not: it was still
**v1.14, last updated 2026-12-07**, while four commits today changed lead intake, the invoice tab and the
lost-lead loop. `AGENTS.md` §8.1 requires the flow to be updated **in the same session** as the change, so this
was a real breach, not a formatting omission.

**Corrected in v1.15:** lead intake now names email as the primary channel; stages **19a-i** (email intake,
source ≠ channel), **19a-ii** (Auto Trader API + email, one lead), **19b** (returning lost customer = new lead)
and **25a** (after-sales) were appended; the provisional invoice tab is explicitly **not** stage 24c; WIP is
recorded as an open decision with its effect on stages 13–14. No stage was renumbered.

**Why it matters more than it looks.** The flow is the document the client and the delivery team both read. A
decision recorded in an `ADR` and a module but missing from the flow is half-recorded: the next person reads the
picture, not the footnotes. The fix is cheap; the habit is the point.

## 11. Mailbox answered; the third-party API becomes scope

The client answered the mailbox questions and opened a new one: partners want to **push leads over a REST API**.

**Mailbox.** Microsoft 365, read through **Graph**, **fetch-only** — `sales@cargem.co.uk` is used to fetch and
never to send. A new enquiry creates the customer and the lead and stores the **initial message**; once assigned,
the rest of the conversation is sent from the salesperson's address (`ADR-085`). A known customer gains the new
inventory interest; an enquiry about a vehicle they already have an open lead for creates **no new lead**.
`INT-R-38…42` record this. `Q-065` (message formats) is deferred to parser development, so the **connector** is
buildable now and the **parsers** are not — the distinction matters.

**Roles and reporting.** `Q-006`: Sales Controller is a role equivalent to Sales Manager with a subset of its
permissions; the exact grants come later. `Q-012`: the first report is a **filterable table with PDF export**;
the individual report definitions follow. Both were open questions that gated the matrix and the report screen;
neither gates the pipeline.

**New scope.** `M-LEAD-INTAKE-API` and `ADR-092`: `POST /api/v1/integration/leads`, hashed API keys with scopes,
rotation and revocation, idempotency on `externalRef` plus `Idempotency-Key`, customer matching on verified
phone/email, a sandbox selected by the key prefix, rate and payload limits, and `application/problem+json`
errors. The document is written so it can be handed to a partner unchanged.

**Two things I flagged rather than decided.**
- The client said a duplicate enquiry is "discarded". `INT-R-20` says an inbound email is never discarded.
  I recorded the safe default — **no new lead, message archived on the existing lead** — and asked `Q-069`
  whether they really mean delete.
- The API needs a **stateless chain with CSRF disabled for that path**. `AGENTS.md` §6.7 forbids CSRF
  exclusions. The exception is justified (no cookie, no CSRF surface) but recorded in `ADR-092` for sign-off,
  not slipped into `SecurityConfig`.

**Not built, deliberately.** No code, migration or endpoint. An external authentication path is an
approval-gated security change (`AGENTS.md` §11.2); `Q-070` selects API keys or OAuth2. The build slice is
defined: `V18`, the key filter, the intake service, the sandbox flag and their tests.

## 12. Both decisions answered — first slice built

`Q-070` — **API keys**. `Q-069` — **do nothing** for a duplicate (same customer, same vehicle, open lead): no
lead, no customer, no message; a different vehicle is a new lead.

**Built:** `V18` (three tables plus `leads.vehicle_vrm` and `leads.sandbox`), `ApiKeyService`,
`ApiKeyAuthenticationFilter` on a separate stateless chain, `LeadIntakeService`, `LeadIntakeController` and
`LeadIntakeRulesTest`.

**Two implementation judgements worth naming.**

1. **`leads.vehicle_vrm` is temporary.** The inventory module has no Java mapping, so `lead_vehicles` cannot be
   read or written yet. The VRM is stored on the lead as the duplicate key. When inventory lands, the link
   moves to `lead_vehicles` and this column is retired — a recorded migration, not a silent second source.
2. **The sandbox is a flag, not a deployment.** `leads.sandbox` keeps test rows off the board, out of ageing
   and out of duplicate checks against live data. The board and ageing queries now filter `sandbox = false`;
   that filter must be applied to every future query, which is why it is a rule, not a convention.

**Verification.** `gradlew test` passes and `spotlessApply` is clean. **The integration suite did not run —
Docker was unavailable**, so `V18` has not yet been applied to PostgreSQL. That is the first thing to check
next session, before any key is issued.

**Still missing:** admin key issuance, sandbox reset, rate limiting, integration tests. The API is code-complete
for the happy path but not ready for a partner.
