# Session 2026-12-10 — CRM specification completed; CRM core built

> **Goal:** finish the CRM documentation from the stakeholder story and screenshots, then start the build
> under the client's new scope.
> **Status:** specification complete for the lead flow; database and a read/write lead API built and compiling,
> with tests. UI and the automation dispatcher are next.

## 1. Scope the client fixed

> *"client do not want to implement the full inventory functionality, for now we will focus on only Admin panel,
> from where we can control the user access, API connectors, and the fully functional CRM module."*

Recorded as `ADR-087`: Admin + CRM first. This is a **build order**, not a relabel — `MS-R2` and `MS-R4` keep
their identifiers (`ADR-061`), and inventory remains limited to the reference data a lead needs to display.

## 2. Four decisions taken before writing

| Question | Answer |
|---|---|
| Teams as an entity? | **Teams later** — table now, no UI, routing stays role-derived (`ADR-086`) |
| Per-user email? | **Send-only from the rep's address; replies logged manually** (`ADR-085`) — this removed the inbox-provider blocker and is why the CRM is buildable now |
| Automation failure | **Move the stage, log the failure, retry** (`ADR-083`) |
| Lost | **Terminal outcome, off the board** (`ADR-082`) |

## 3. Documentation

**New:** `M-CRM-AUTOMATION.md` — stage-entry triggers, SMS/email channels, the closed placeholder whitelist
(`[customer_name]`, `[salesperson_name]`, vehicle fields, `[stage_name]`, `[dealership_name]`), failure and
retry behaviour, and the stage-ageing clock with the manager alert.

**Updated:**
- `M-CRM-CONFIG` — five working stages, `Lost` removed from the seed, and a new §3.0a for the four settings the
  client added: max days, warning threshold, notifications toggle, stage visibility.
- `M-CRM-ACTIVITIES` — new §2.1, the `AGE-R-1…10` ageing rules and the client's alert wording verbatim.
- `M-LEAD-LIFECYCLE` — new §5.2, `LEAD-R-20…25`, Lost as an outcome that keeps its last stage.
- `M-CRM` — new §8.1, the lead detail page (`CRM-R-101…110`), and the old "permissions (draft)" section
  corrected: it named ten capabilities that do not exist.
- `ADR-082…087`; `Q-019…Q-023`; `SR-C-12…18`.

## 4. Build

**Schema** — `V16__crm_core.sql` and `V17__crm_activity_and_messaging.sql`:
`customers`, `lead_sources`, `lost_reasons`, `pipeline_stages`, `leads`, `lead_vehicles`, `lead_stage_history`,
`lead_assignments`, `teams`, `team_members`, `activity_types`, `activity_templates`, `stage_automations`,
`crm_activities`, `lead_messages`, plus `user_profiles.sender_email`.

Seeded: 10 sources weighted 2–5, 7 lost reasons, **five** lead stages with their SLAs, 4 activity types,
2 starter templates, and one `BOOKING_VIEWING` automation.

**Backend** — `com.cargem.crm`: domain (`Customer`, `Lead`, `PipelineStage`, `LeadSource`, `LostReason`,
`LeadStageHistory`, `LeadAssignment`), repositories, `StageAgeing` (pure), `LeadService`, `CrmController`.

Endpoints: `GET /crm/board`, `GET /crm/leads/{publicId}`, `POST /crm/leads`,
`POST /crm/leads/{publicId}/stage`, `.../lost`, `.../assign`.

**Scope is decided by capability, not by role name.** `crm.assign_lead` is the "sees the board" signal;
everyone else sees only their own leads, and an out-of-scope lead returns **404, not 403**, so existence is not
disclosed. This keeps `AGENTS.md` §6.1's "never hard-code an access decision from a role name".

## 5. Deliberate choices worth naming

- **No `tenant_id`.** The applied schema has none (the tenancy migration has not landed; `V10` omits it too).
  Adding it to two tables only would half-introduce RLS, so the migration says so and defers to the one
  tenancy change that must touch every business table.
- **`Lost` has no row in `pipeline_stages`.** A database probe asserts the count is zero — a stage named
  `Lost` would destroy the "which stage did we lose them from" answer.
- **The SLA is one number.** `max_days` drives the board chip, the stuck-lead query and the alert, so they
  cannot disagree.
- **A stage automation cannot block a stage move.** The stage commits first; the send is logged and retryable.

## 6. Verification

```
./gradlew test      88 tests, 0 failed (7 new for stage ageing)
./gradlew build     BUILD SUCCESSFUL
```

Migrations verified on a throwaway `postgres:16-alpine`, all 17 applied, then probed:

| Probe | Result |
|---|---|
| Lead stage count / `LOST` rows | **5 / 0** |
| `won_at` and `lost_at` together | rejected by `ck_leads_won_lost` |
| `lost_at` without a reason | rejected by `ck_leads_lost_reason` |
| EMAIL template without a subject | rejected by `ck_activity_templates_subject` |
| Malformed `sender_email` | rejected by `ck_user_profiles_sender_email` |
| Duplicate stage automation | rejected by `uq_stage_automations_stage_template` |

Container removed afterwards.

## 7. What is not built yet

- **UI**: the board, lead screen and CRM settings do not exist. This is the next slice and the first thing a
  salesperson will actually see.
- **Automation dispatcher**: templates and stage automations are seeded and specified; nothing renders
  placeholders or sends yet. Needs `Q-019` (SMS provider) and `Q-023` (capability).
- **Activities, messages and reports**: tables exist; services and endpoints do not.
- **Assignment routing**: manual assignment works; weighted round-robin does not.

## 8. Next step

Build the board and lead screen against the API that now exists, then the automation dispatcher behind
`EmailPort`/`SmsPort` logging adapters. Ask `Q-019`, `Q-020`, `Q-023` before wiring a real provider.
