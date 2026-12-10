# CRM Gap Analysis — 2026-12-10

> **Owner:** Product & Engineering
> **Purpose:** the traceable bridge between the client meeting of 2026-12-10 and the existing CARGEM
> requirement chain. Every client requirement is classified, mapped and given an action.
> **Related:** [M-LEAD-ACQUISITION](../product/modules/M-LEAD-ACQUISITION.md) ·
> [M-CRM-ENGAGEMENT](../product/modules/M-CRM-ENGAGEMENT.md) ·
> [CLARIFICATION_REGISTER](./CLARIFICATION_REGISTER.md) · [HANDOFF](./HANDOFF.md)
> **Status:** analysis complete. Nothing in this document is implemented unless §5 says so.

---

## 1. Baseline discrepancy — reported, not reconciled by force

The historical baseline supplied with this task predates several sessions of specification work. Current
figures are measured by `node scripts/doc-lint.mjs` and by counting the registers.

| Artefact | Historical | Measured 2026-12-10 | Difference | Explanation |
|---|---:|---:|---:|---|
| ADRs | 60 | **89** | +29 | ADR-061…089 added across CRM, VAT, identity, design, retention and today's acquisition work |
| Requirements (`FR-`) | 252 | **427** | +175 | Nine modules were walked through after the baseline |
| Stories (`US-`) | 136 | **233** | +97 | Same |
| Tests (`TST-`) | 221 | **324** | +103 | Same |
| Parity rows (`PAR-`) | 140 | **206** | +66 | CRM, logistics, booking and integration blocks added |
| Business decisions (`BD-`) | 10 awaiting | **19 sections**; body status: 7 approved, 6 open, 4 recommended, 1 deferred, 1 partially approved | — | Nine new decisions added; the summary table is stale (`DD-23`) |
| Open decisions (`OD-` §5) | 127 total / 9 closed | **64 rows** in §5, none marked closed there | — | Closures are recorded in the ADR bodies and module docs, not in §5 |

**No identifier was changed and no register was edited to make these numbers match.** The historical figures are
superseded; this table is the record of the difference.

---

## 2. Requirement-by-requirement reconciliation

Class: **E** = already exists · **X** = exists, needs extension · **N** = genuinely new · **C** = conflicting ·
**?** = cannot be specified until a question is answered.

| Client requirement | Existing requirement / story | Coverage | Class | Action |
|---|---|---|---|---|
| Pull real enquiries from Auto Trader | `FR-CRM-001`, `FR-INT-015/016`, `US-CRM-001`, `US-INT-001` | Ingest one lead per enquiry, idempotent | **X** | `FR-CRM-052`; provider field sheet in `M-LEAD-ACQUISITION` §9 |
| … including the customer's **message body** | `FR-CRM-011` (timeline), `lead_messages` | Body field exists; provider availability unconfirmed | **N** | `FR-CRM-052` + `ACQ-R-4`; `Q-028` |
| … and the full field set (VIN/VRM, make, model, advert ref, dates) | `FR-LEAD-003`, `FR-CRM-003` | Vehicle match by stock id/VRM; no advert reference | **X** | Add advert reference to the match keys in `M-LEAD-ACQUISITION` §3.2 |
| … enquiry channels (online, WhatsApp, telephone, finance, reservation) | `lead_messages.channel`, `FR-CRM-011` | Five normalised channels | **X** | `ACQ-R-9` stores the provider value verbatim alongside |
| … telephone leads via tracking numbers | `FR-CRM-001` | No telephone-lead rule | **N** | `ACQ-R-6/7`; `Q-029` |
| CarGurus with postcode | `FR-CRM-001` names "CarGuru" | No provider-specific fields | **X** | `ACQ-R-18/19`; separate capability sheet |
| Central customer profile from every lead | `FR-CRM-008/009`, `FR-LEAD-007`, `US-CRM-005` | Match by phone+email, then name+postcode, never name alone | **E** | — |
| Recognise the same customer across channels | `FR-LEAD-007/008`, `US-LEAD-003` | Match + review queue | **E** | Confirm the second-channel scenario in `TST-CRM-033` |
| Multiple phone numbers and emails | `customers.phone` single column | **Gap** | **N** | `FR-CRM-057`; new `customer_contacts` table (`§4`) |
| Do not auto-merge; controlled review | `FR-LEAD-008` | Exists | **E** | — |
| Manager/controller distribute; salesperson sees own | `FR-CRM-006/007`, `US-CRM-004` | Exists | **E** | — |
| Customer's existing owner gets new enquiries | `ASSIGN-R-*` (module doc) | Assignment model exists; default-to-owner rule absent | **X** | `ENG-R-15`; `FR-CRM-057` |
| Incoming central calls first-come-first-served | none | **Gap** | **N** | `FR-CRM-058`, `ENG-R-17` |
| Pipeline with statuses | `M-CRM-CONFIG` §3.0 (five stages), `ADR-082` | Exists | **E** | Map the client's status words onto the five stages + Lost (`§6`) |
| Activity history, next action, overdue | `ACT-R-1…8`, `AGE-R-1…10` | Exists | **E** | — |
| Automatic follow-up after ~1 week | `ACT-R-3` reminds a *scheduled* activity | **Gap**: nobody schedules anything when a lead goes quiet | **N** | `FR-CRM-054`, `ENG-R-19…27`; `Q-038` |
| Lost leads retained for future opportunity | `LEAD-R-20…25`, `ADR-082` | Lost is terminal and retained | **X** | Add preferences + window: `FR-CRM-055`, `ADR-089` |
| New stock matched to retained preferences | none | **Gap** | **N** | `FR-CRM-056`, `ENG-R-36…42`; `Q-039` |
| Notify salesperson, never the customer | none | **Gap** | **N** | `ADR-089`, `ENG-R-33` |
| Buying signals and intent score | `CRM-R-44` (CARGEM AI score), `ADR-054` | Different measurement | **C** | `FR-CRM-053`, `ADR-088` separates them; `Q-030` |
| Customer journey ~6 weeks, cross-platform | `FR-CRM-010`, `FR-CRM-011` | Interests + timeline; no journey view | **X** | `ENG-R-51…57` |
| CTI caller-identification popup | none | **Gap** | **N** | `FR-CRM-058`; `Q-035` |
| Call recordings linked to customer | none | **Gap** | **N** | `FR-CRM-059`; `Q-036`, `Q-037` |
| Centralised communication history | `FR-CRM-011`, `US-CRM-007` | Exists | **E** | Extend to calls and recordings (`ENG-R-51…53`) |
| Advert performance per vehicle | none | **Gap** | **N** | `FR-CRM-060`; `Q-031` |
| VRM/VRN terminology and linkage | `FR-LEAD-003` | VRM used; VRN not noted | **X** | Terminology note in `M-LEAD-ACQUISITION` §3.2 |
| Source attribution across platforms | `FR-INT-018`, `lead_sources` | Original source survives | **X** | `ACQ-R-20/21` distinguishes first/lead/latest/interaction source |

**Count:** 6 exist, 10 extend, 9 new, 1 conflicting, plus 12 provider-dependent items blocked on `Q-027…Q-032`.

---

## 3. API integration assessment (fact vs unknown)

No provider API documentation has been supplied. Everything below is therefore a **requirement**, not a
capability.

| Capability | Auto Trader | CarGurus | Evidence |
|---|---|---|---|
| Lead list + detail | **Unknown** | **Unknown** | Client demonstrated the Sales Hub UI, not the API |
| Customer name/email/phone | **Unknown** | **Unknown** | Same |
| Postcode | **Unknown** | Client named it | Client statement only |
| Vehicle / advert reference | **Unknown** | **Unknown** | — |
| **Message body** | **Unknown** — four possible mechanisms (`ACQ-R-4`) | **Unknown** | — |
| Telephone lead customer details | **Likely no** (tracking numbers) | n/a | Provider practice; must be confirmed |
| Buying signals / score | **Demonstrated in UI** | **Unknown** | UI only |
| Advert metrics | **Demonstrated in UI** | **Unknown** | UI only |
| Webhooks + signature | **Unknown** | **Unknown** | Neither exists in our specification either (`ACQ-R-22`) |
| Historical window | **Unknown** | **Unknown** | — |
| Rate limits | **Unknown** | **Unknown** | Checklist item only |
| Sandbox | **Unknown** | **Unknown** | `OD-INT-6` |

**The one firm conclusion:** every provider connector remains **disabled** until its capability sheet is
complete (`FR-INT-022`). A connector enabled on assumptions will produce wrong leads, and a wrong lead is worse
than no lead because somebody acts on it.

---

## 4. Data model impact

### 4.1 Reuse unchanged
`customers`, `leads`, `lead_vehicles`, `pipeline_stages`, `lead_stage_history`, `lead_assignments`,
`lead_sources`, `lost_reasons`, `lead_messages`, `crm_activities`, `activity_templates`, `stage_automations`,
`user_profiles.sender_email` — all created in `V16`/`V17`.

### 4.2 Extend (additive migrations, never editing an applied file)

| Table | Change | Why | Risk |
|---|---|---|---|
| `leads` | `provider_score`, `provider_classification`, `provider_captured_at`, `message_availability` | Provider intelligence kept distinct (`ADR-088`, `FR-CRM-052/053`) | Low — nullable columns |
| `leads` | `matching_window_ends_at`, `matching_reactivated_at` | Lost-lead matching window (`ADR-089`) | Low |
| `leads` | `first_source_id` (or resolved via the earliest lead) | First-known vs latest attribution (`ACQ-R-20`) | Low |
| `lead_messages` | `provider_message_id`, `body_state` | Body availability and dedupe (`FR-CRM-052`) | Low |
| `pipeline_stages` | `follow_up_interval_days`, `nudge_escalation_days` | Follow-up nudges are configuration (`FR-CRM-054`) | Low |
| `vehicles` | advert reference column(s) | Match a provider advert to stock (`FR-LEAD-003`) | Low; co-ordinate with Inventory |

### 4.3 New entities genuinely required

| Entity | Purpose | Key attributes | Constraints / indexes |
|---|---|---|---|
| `customer_contacts` | Multiple phones and emails per customer (`FR-CRM-057`) | customer_id, type, value, normalised_value, label, source, verified_at | unique `(customer_id, type, normalised_value)`; index on `normalised_value` for matching |
| `lost_lead_preferences` | Retained vehicle preferences per lost lead (`FR-CRM-055`) | lead_id, make, model, body, fuel, transmission, year_from/to, mileage_max, budget_max, notes | 1:1 with a lost lead; only expressed values stored |
| `stock_match_candidates` | What the matcher considered and why (`ENG-R-37/38`) | lead_id, vehicle_id, score, matched_at, notified_at, suppressed_reason | unique `(lead_id, vehicle_id)`; idempotent notification |
| `call_logs` | Calls, including recording reference (`FR-CRM-059`) | direction, started_at, duration_s, from_number, to_number, agent_user_id, customer_id, lead_id, recording_ref | index on `from_number`, `started_at` |
| `advert_metrics` | Provider advert performance per period (`FR-CRM-060`) | vehicle_id, provider, period_start/end, views, search_appearances, leads, captured_at | unique `(vehicle_id, provider, period_start, period_end)` |
| `provider_signals` | Raw provider signals per lead (`FR-CRM-053`) | lead_id, code, value, captured_at | unique `(lead_id, code, captured_at)` |

### 4.4 Not proposed
No second customer table, no second message store, no duplicate vehicle record, no provider-specific lead
table. All provider data attaches to the existing `leads` and `lead_messages` (`INT-R-2`, `FR-LEAD-006`).

### 4.5 Migration order
`V18` = additive columns; `V19` = `customer_contacts` plus backfill from `customers.phone/email`; `V20` =
engagement tables (`lost_lead_preferences`, `stock_match_candidates`, `call_logs`, `advert_metrics`,
`provider_signals`). Each is backward compatible with the previous application version (`ADR-026`).

---

## 5. Story and requirement changes

**Requirements added:** `FR-CRM-052…060` (9).
**Stories added:** `US-CRM-028…036` (9), with 27 acceptance criteria.
**Tests added:** `TST-CRM-028…036` (9).
**Existing stories extended:** none needed a rewrite — the new behaviour is genuinely additive. `US-CRM-001`
(provider ingestion) and `US-CRM-007` (conversation) are **referenced** by the new stories rather than
duplicated, so one behaviour keeps one home.

**Why new stories were necessary rather than extending existing ones:** every one of the nine is a capability
that did not exist even as a sentence — message-body availability, provider-vs-platform scoring, automatic
nudges, lost-lead preferences, stock matching, multi-contact identity, caller lookup, recording references,
advert metrics. Extending `US-CRM-001` to cover nine unrelated capabilities would have made one story
untestable.

---

## 6. Priority mapping to the approved roadmap

The client's priority list is a **proposal**; `ADR-061` keeps milestone identifiers permanent and treats
priority as a build order.

| Client priority | Contents | Milestone | Readiness |
|---|---|---|---|
| **1 — Core CRM and lead acquisition** | Board, lead detail, assignment, `FR-CRM-001…011`, `FR-CRM-052`, mock connector | **MS-R4** (CRM), provider adapters **MS-R6** | Board + detail **built**; provider adapters **blocked** (`Q-027…032`) |
| **2 — Sales operations** | Activities, nudges `FR-CRM-054`, lost retention `FR-CRM-055`, stages | **MS-R4** | Specified; `Q-038`, `Q-039` |
| **3 — Customer intelligence** | `FR-CRM-053`, `FR-CRM-056`, preferences, saved vehicles | **MS-R4** | Specified; `Q-030`, `Q-039` |
| **4 — Communication integration** | Timeline, `FR-CRM-058`, `FR-CRM-059` | **MS-R4** | Specified; telephony **blocked** (`Q-035…037`) |
| **5 — Analytics** | `FR-CRM-060`, advert metrics, per-vehicle reporting | **MS-R6** | Specified; `Q-031` |

**No existing approved requirement was removed or deferred by this proposal.** Priority 5 stays in `MS-R6`; it
does not become a reason to drop it.

---

## 7. Implementation readiness

| Work | Ready? | Blocked on |
|---|---|---|
| Lead board and detail (built) | **Ready** | — |
| Customer contacts (`FR-CRM-057`) | **Ready** | `Q-034` for the merge UI, not for the table |
| Follow-up nudges (`FR-CRM-054`) | **Ready** | `Q-038` for the interval; a seeded default unblocks the build |
| Lost retention (`FR-CRM-055`) | **Ready** | — |
| Stock matching (`FR-CRM-056`) | **Partially** | `Q-039` for weights; matching can be built behind configuration |
| Message body (`FR-CRM-052`) | **No** | `Q-028` — mechanism unknown |
| Provider fields (`FR-CRM-052`) | **No** | `Q-027`, `Q-032` |
| Buying signals (`FR-CRM-053`) | **No** | `Q-030` |
| Caller lookup (`FR-CRM-058`) | **Partially** | Lookup surface buildable now; telephony blocked (`Q-035`) |
| Recording reference (`FR-CRM-059`) | **No** | `Q-036`, `Q-037` |
| Advert metrics (`FR-CRM-060`) | **No** | `Q-031` |

**The honest split:** everything that depends only on our own data is buildable now. Everything that depends on
a provider is blocked on documentation we do not have — and that is the client's action, not ours.

---

## 8. What must not be claimed

- That Auto Trader or CarGurus expose any specific field.
- That the message body is retrievable.
- That the telephone system can do caller identification.
- That recordings may lawfully be linked.
- That the intent score means what it appears to mean.

Each is a **question with an owner**, recorded in the [clarification register](./CLARIFICATION_REGISTER.md).

*Version 1.0 · 2026-12-10*
