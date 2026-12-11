# 2026-12-11 — CRM module planning package

## Goal

Incorporate the client's expanded CRM brief into the existing specification without rebuilding anything:
audit what exists, classify the gaps, propose only the genuinely new stories, and record every blocker.

## Method

Read `AGENTS.md`, `HANDOFF.md`, the eight CRM module specifications, the requirement and story registers,
`DECISIONS.md`, migrations `V16–V18`, the `com.cargem.crm` package, the permission catalogue and the RBAC
tables. Verified the baseline (`docs/rebaseline`, `0b6c8c1`, clean) before writing anything.

## What the audit found

Most of the brief is **already specified**. Pipeline, stages, Lost as an outcome, reservation queue, invoice
gate, lost-lead retention, email sender, templates and SLA each have an owner. The brief was mapped to those
requirements rather than duplicated.

Genuinely new or changed:

1. **Receptionist role** and the walk-in flow — no role, no surface.
2. **Controller cross-team performance** — needs a capability that grants *aggregates*, never customer rows.
3. **Viewing interval** — `ADR-052` allows many viewings but defines no gap.
4. **Lead → deal conversion trigger** — the Deal module exists in specification, but conversion is undefined.
5. **`full_name` fallback** — the customer model has only first/last.
6. **Vehicle-level reporting** — specified in outline, not defined.

## Defect found

`FR-CRM-056` cites `crm.view_lead_all` and `FR-CRM-057` cites `crm.customer.manage`. The catalogue has only
five CRM codes. The requirements name permissions that do not exist. Recorded in D1 and D5; not fixed silently,
because adding a permission is a security change and the requirement must be corrected first.

## What was produced

`docs/engineering/CRM_MODULE_PLAN_2026-12-11.md` — D1 audit, D2 gap analysis, D3 proposed requirements,
D4 ten proposed stories with acceptance criteria, D5 RBAC matrix, D6 ten diagrams, D7 data-model impact,
D8 integrations, D9 reporting definitions, D10 decisions, D11 dependencies, D12 readiness.

Seven new questions, `Q-071…Q-077`; `Q-037/038/039` untouched. Requirements `FR-CRM-061…070` and stories
`US-CRM-037…046` are allocated with criteria, tests (`TST-CRM-037…046`) and traceability rows.

## What was deliberately not done

- No application code, migration, endpoint, role or permission seed.
- No existing story ID renumbered or rewritten.
- The new stories are documented and traceable; **no behaviour is built**, and the rules they depend on
  (`Q-071…Q-077`) remain unapproved.
- No diagram added to `END_TO_END_FLOW.md`: the viewing interval and deal conversion are unapproved, so the
  flow document stays at v1.16 rather than presenting a proposal as a stage.

## Next step

`WP-1` — the CRM board and lead screen against the six built endpoints — remains the build task. The new work
waits on `Q-071…Q-077`; `Q-073` and `Q-074` also need the Deal and Booking modules, which are `MS-R3`.
