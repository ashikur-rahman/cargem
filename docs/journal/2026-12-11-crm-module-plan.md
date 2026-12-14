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

## Client answers, same day

Recorded in their owning documents, not only here:

- `BD-004` only the **£99** view/reservation fee is refundable; `BD-001` multiple deposits are allowed and the
  mode may differ; `BD-003` one car sells to one customer; `BD-008` auto-submit, with a manager/admin **Refund**
  button when several reservations compete.
- `OD-PAY-1` tax point is the **date of final payment**; `OD-MET-2` defines a wash as the procedure before
  handover; `OD-MIG-1` closed as not needed now.
- `Q-026` defines a **deal** as a completed lead that produced a purchase, stored separately and retaining its
  lead count. That narrows `Q-073` but does not settle the exact conversion event.
- `Q-028` adds the **email body** as a source of the initial message; the API remains a source where it exists.
- **`Q-029` is a supersession:** the earlier answer said telephone leads expose tracking number *and* caller
  details. The client corrected it to **only the telephone number**. `ACQ-R-6` states the supersession and the
  withdrawn answer rather than silently editing the old one.
- `Q-035/036/037` are deferred; telephony and recordings are not in this phase. `Q-031/032` answered.
- `OD-NEWIN-1` is **answered and closed**: keep the stages as described — New-In, Due-In, In Stock, Reserved,
  Purchase, Sold, Handover. They are the operational labels over the 17-value enum; the Purchase/Sold/Handover
  split is a display split of existing values, and no status or transition changes. `Archived` remains a system
  label outside the seven. `Q-078` is therefore answered, not deferred.

Register: 26 answered · 44 open · 2 blocked · 6 deferred = 78.

## Customer profile fields, same day

Built `V19__customer_profile.sql` and the create/read endpoints. Three decisions worth recording:

1. **A VRM is not a customer column.** One customer may be interested in several vehicles and the vehicle row
   belongs to inventory, so `customer_vehicle_interests` holds `(customer_id, vrm)`. When inventory lands it
   links by VRM instead of duplicating the vehicle.
2. **Source is a FK to `lead_sources`**, not free text, so the existing catalogue and reporting stay the single
   source of truth.
3. **The ERD already named several columns the migration lacked** (`type`, `address_line1/2`, `postcode`,
   `country`, `driving_licence_number`). V19 uses the ERD names rather than inventing a second vocabulary; the
   legacy `phone` is kept and backfilled into `mobile` so existing matching keeps working.

**Not claimed:** `V19` is compiled and unit-tested, not applied to PostgreSQL. Docker was unavailable, so the
migration has never run. `ck_customers_shape` is deliberately not applied yet because existing rows predate
`type`.

## Management decisions reconciled

The written answers arrived. They are recorded as `MD-01…MD-07` in `MANAGEMENT_DECISIONS.md`; the `MD-` prefix
avoids a collision between the brief's `BD-01` and the repository's existing `BD-001`.

**The tenancy answer, as clarified:** a dealership is a **separate business tenant**; one dealership has
**multiple sites**; a customer is visible across the sites of the same dealership and **never** across
dealerships; only a system administrator can grant a named user access to another dealership, and that grant is
explicit, time-boxed and audited. This closes the earlier "universal customer across branches" proposal for the
cross-dealership case, and it means RLS keys on `dealership_id`, not `site_id`.

**What that exposes:** the code has **no `tenant_id` at all**. The tenancy plan is staged `V20–V23` and must be
reviewed before it runs on a real database. Until then, CRM work stays single-tenant and is written so a scope
parameter can be added.

**Role decisions:** `CONTROLLER` and `RECEPTIONIST` are approved but not seeded; the proposed capability codes
(`users.manage_salespeople`, `crm.book_appointment`) are security changes. `Q-071`/`Q-072` are answered;
`Q-079` (48-hour review) is open and not built.

**Not done, deliberately:** no role seed, no tenancy migration, no permission code added, no GitHub issue. The
backlog is issue-ready in `docs/engineering/issues/BACKLOG_2026-12-11.md` because no `gh` credentials exist.
