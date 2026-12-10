# Workflow Review 2026-12-10 — client business operation assessed against the platform

> **Status: PROPOSAL.** This is a planning report, not an approved specification. It records analysis and
> recommended changes for review. It does **not** amend a requirement, an `ADR`, a milestone, a module
> boundary or any source code. Where it disagrees with an owning document, the owning document wins until the
> change is approved and recorded (`AGENTS.md` §8, §11).
>
> **Owner:** Product · **Session:** 2026-12-10 · **Baseline:** `docs/rebaseline` at `d0917c7`

> **Amendment 2026-12-10b — email-first acquisition (`ADR-091`).** After this report was written, the client
> confirmed the channel position: **only Auto Trader exposes an API**; CarGurus, AA, Carwow, Cazoo, eBay Motors
> Group and ClickDealer deliver leads by **email** to `sales@cargem.co.uk`, and Auto Trader also emails. Email is
> therefore the **primary** acquisition channel, not a fallback. What changes here: D2 rows 14–18 need **message
> samples** rather than API documentation for six of the seven sources; the email connector moves into the CRM
> slice (`MS-R4`) while the API adapters stay `MS-R6`; and the new questions are `Q-063…Q-068`. Nothing else in
> this report changes. `Q-065` — one real message per source — is what unblocks the parsers.

---

## 0. Input gap — read this first

**The meeting transcript itself was not available when this report was written.** The analysis below is against
the **requirement enumeration supplied in the planning brief** (§4 of that brief), not against a transcript.
That enumeration is a good list, but it is a summary: it records *what was asked for*, not the client's exact
words, examples, exceptions or sequencing.

Consequences, stated plainly:

- Every row in D2 is traceable to the brief's enumeration, not to a transcript line. Where the brief and a
  specification disagree, the disagreement is recorded and left open — it is not resolved by guessing.
- Any requirement not named in that enumeration is **not** analysed here. If the transcript contains more,
  this report is incomplete and D2 must be re-run against it before anything is built.
- The most valuable input now is the transcript file itself. Several questions in D7 would answer themselves
  from it.

No requirement was invented. A new requirement carries an open question, never an assumed answer.

### 0.1 Question IDs

This report used provisional labels while it was a draft. On entry to the register the questions were
**allocated sequentially** as `Q-045…Q-062`. The four blocking questions keep their draft labels
(`Q-045`, `Q-046`, `Q-055`, `Q-059`); the deferrable ones moved to fill the sequence. The mapping is in D7.

---

## D1 — Executive summary

The client did not ask for a different product. They described **how the product will actually be operated**,
and in doing so exposed four classes of gap.

1. **CRM is close to the agreed scope and can finish.** Business as well as personal customers, multiple
   contacts, a unified timeline, internal notes, Hot/Warm/Cold, lost reasons and ownership history are all
   extensions of `M-CRM`, `M-CRM-ENGAGEMENT` and `M-LEAD-ACQUISITION`. Two things are genuinely new:
   **business/company customer profiles** and a **Hot/Warm/Cold** classification that must not be confused
   with the provider's buying-signal score. The immediate CRM delivery is unaffected.
2. **The back half of the chain is specified further than the client realises.** Due-In, New In, workshop
   tasks, parts states, supplier credits, the parts-arrival gate and cost posting all carry rule IDs
   (`DUE-R-*`, `NEWIN-R-*`). What the meeting adds is mostly **front-of-chain**: auction-invoice upload, OCR,
   automatic vehicle lookup, payload preservation, and the funding/HPI decision. None of it is built.
3. **WIP is a genuine new requirement and it collides with the landed-cost rule.** The client wants ordered,
   allocated, consumed, returned and wasted money visible at any moment. `vehicle_costs` records only
   **incurred** cost (`ERD` §5.4, `VAT-8`); landed cost is the sum of live rows. A WIP valuation over that
   ledger alone cannot show committed spend. This needs a decision, not a workaround.
4. **Reporting, funding deadlines and the AI assistant are future-module work.** None belongs in the CRM
   milestone. The AI assistant also needs a hosting decision (`OD-009`) and its own `ADR`.

**Business impact.** Nothing approved is invalidated. The delivery risk is different: "CRM comes first" must
not be read as permission to renumber milestones. `MS-R4` is still CRM and `MS-R2` is still inventory; CRM is
the current slice because `ADR-087` narrowed scope to **Admin + CRM**. That is the existing decision.

---

## D2 — Requirement reconciliation matrix

Classification uses the brief's vocabulary strictly. `EXISTING_IMPLEMENTED` is used only where code exists and
was verified. "Specified" never means "built" (`AGENTS.md` §9.1).

### D2.1 CRM and customer management

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Personal **and business** customer profiles | `ENG-R-9…12`, ERD `customers` (person) | Person only, specified | No organisation/company party | Optional **organisation** record linked to people, own contacts and timeline, `customer_type` | CRM, ERD, RBAC | High | CRM | **Q-059** |
| 2 | Multiple phones and emails, labelled | `ENG-R-9` | Specified, not built | Contact tables absent | Versioned contact rows with label + source | CRM | High | CRM (A) | — |
| 3 | Address and company information | `ENG-R-10`, `customers.address*` | Partially specified | Company fields absent | Follows #1; address already modelled | CRM | Medium | CRM | `Q-059` |
| 4 | Unified conversation timeline | `CRM-R-112/113`, `ENG-R-33` | Specified, not built | No interaction store | One chronological feed with channel discriminator; channel payload kept intact | CRM, Documents | High | CRM (A) | — |
| 5 | Internal notes inside a conversation | `CRM-R-101…116`, `M-CRM-ACTIVITIES` | Specified | Not built | Note is an activity flagged internal, excluded from customer-facing output | CRM | High | CRM (A) | — |
| 6 | WhatsApp and email communication | `EmailPort`/`SmsPort` logging adapters | Port skeleton only | No provider; no WhatsApp decision | Keep adapters; channel enablement is configuration | Integrations | High | CRM (A/B) | **Q-050** |
| 7 | Attachments and expanded composer | `CRM-R-114…116` | Specified | Not built | Shared placeholder whitelist, user-owned signature, existing attachments | Documents | Medium | CRM (A) | — |
| 8 | Calls, meetings, documents, history | `M-CRM-ACTIVITIES` (`ACT-R-*`) | Specified | Not built | Activity types with owner, due time, outcome | CRM | High | CRM (A) | — |
| 9 | **Hot / Warm / Cold** | `ADR-088`, CARGEM scoring | **Absent** | A third score would contradict `ADR-088` | One **CARGEM-owned**, manually set, audited temperature; provider intent stays separate | CRM | Medium | CRM (B) | **Q-055** |
| 10 | Lost reasons and ownership history | `CRM-R-111`, `LEAD-R-20…25`, `ENG-R-14` | Specified | Not built | Reason required, comment optional, owner history on the lead | CRM | High | CRM (A) | — |
| 11 | IP telephony and recordings | `FR-CRM-058/059`, `ENG-R-48…50` | Specified | Provider and lawful basis unknown | Connector only after `Q-035…037` | Integrations, Legal | Medium | CRM (C) | `Q-035…037` |
| 12 | SMS **excluded** at launch | `M-CRM-AUTOMATION`, `Q-019` | Specified including SMS | Possible contradiction | Keep `SmsPort`; ship the channel **disabled**; templates remain | CRM | Low | CRM (A) | **Q-049** |
| 13 | Duplicate detection on phone/email | `ENG-R-1…6`, `Q-034` answered | Specified; unique profile confirmed | Not built | Matching + review queue; merge is correction-only | CRM | High | CRM (A) | — |

### D2.2 Vehicle acquisition and Due-In

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 14 | Auction invoice upload | `DUE-R-*`, `purchase_files`, `§6.4 Files` | Specified | Not built | Upload via `FileStorage`, magic-byte validation, audited download | Documents | High | MS-R2/R5 | — |
| 15 | OCR of VRM and purchase price | `M-DUE_IN` OCR section; `MS-R5` schedules OCR | Specified, not built | No extraction or confidence model | Extract into a **candidate** record with confidence; never auto-commit | Integration, AI | High | MS-R5 | **Q-048** |
| 16 | Automatic vehicle lookup API | Absent | **Absent** | No provider decision | Lookup suggests make/model/VRM; never overwrites confirmed values | Integrations | Medium | MS-R6 | **Q-051** |
| 17 | Manual correction and confirmation | Absent | Absent | No confirmation gate | Every extracted field editable pre-confirmation, with actor and timestamp | Due-In | High | MS-R5 | `Q-048` |
| 18 | Preserve original API payload | `integration` outbox; no inbound archive | **Absent** | Payload lost after parsing | Append-only inbound payload keyed by provider + external id, retained per `ADR-076` | Integration, Audit | High | MS-R5 | — |
| 19 | Seller and bank information | `seller_bank_details` (ERD) | Specified | Not built | Bank details separate from the payable amount; masked, capability-gated | Finance, RBAC | High | MS-R2 | — |
| 20 | Auction funding vs direct purchase | `vehicle_purchases`, payment rules | Partially specified | No funding-type discriminator | `funding_type` drives payment and settlement path | Finance | High | MS-R2 | **Q-046** |
| 21 | HPI and finance settlement | `OD-DUE-5` outstanding-finance gate | **Open decision** | Guard and settlement not reconciled | Settlement as a cost line + clearance evidence; the guard reads the evidence | Finance, Legal | High | MS-R2 | **Q-046** |

### D2.3 Transportation and New In

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 22 | Vendor location, expected delivery | `M-TRANSPORT` (`LOG-R-*`) | Specified | Not built | Location + ETA on the movement record | Logistics | High | MS-R5 | — |
| 23 | In-transit tracking | `M-TRANSPORT` | Specified, no provider | No tracking source | Manual status now; adapter later | Integrations | Low | MS-R5/6 | **Q-052** |
| 24 | Actual arrival, destination, paperwork | `M-TRANSPORT` | Specified | Not built | Arrival record with actor, time, site, documents | Logistics, Documents | High | MS-R5 | — |
| 25 | Overdue delivery identification | Derived | **Absent** | No overdue rule | Derived from expected arrival + tolerance; never a stored flag | Logistics | Medium | MS-R5 | **Q-053** |
| 26 | Vehicle documents and inspection | `M-DUE_IN`, `§6.4` | Specified | Not built | Document set with required/optional status per stage | Documents | High | MS-R5 | — |

### D2.4 Workshop, preparation and WIP

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 27 | MPI and health checks | `M-NEW_IN` §8b, `MS-R2` MOT/MPI | Specified | Not built | Inspection record with findings, inspector, timestamp | Workshop | High | MS-R2/R5 | — |
| 28 | Fault notes vs tasks | `NEWIN-R-62…66a` | Specified in detail | Not built | Note = finding (service man); task = decision (workshop manager); task may reference the note | Workshop | High | MS-R5 | — |
| 29 | Parts ordering and allocation | `NEWIN-R-69…71` | Specified, states defined | No `ALLOCATED` state | Add it **only if** approved; otherwise allocation = task reference | Workshop, Parts | High | MS-R5 | **Q-054** |
| 30 | Workshop repairs | `M-WORKSHOP` | Specified | Not built | Task execution with labour time and status | Workshop | High | MS-R5 | — |
| 31 | Third-party body repairs | Absent | **Absent** | No external repair path | Subcontract model: supplier, out/in dates, invoice, cost line; vehicle keeps one record | Workshop, Procurement | Medium | MS-R5 | **Q-057** |
| 32 | Alloy refurbishment | Absent | **Absent** | Same as #31 | Same subcontract model | Workshop | Low | MS-R5 | `Q-057` |
| 33 | Valeting | Preparation task | Partially specified | No dedicated category | Preparation task type + cost category | Workshop | Medium | MS-R5 | — |
| 34 | Vehicle photography | Absent | **Absent** | No photo set | Photo set with primary image; files via `FileStorage` | Documents | Medium | MS-R2 | — |
| 35 | Pricing and marketing | Publication + pricing, `MS-R2` | Specified | Authority unclear | Price is a permissioned act; publication gated by `OD-004` | Sales, RBAC | High | MS-R2 | **Q-056** |
| 36 | Advertisement publication | `M-PRICING`/publication, `MS-R2` | Specified | Not built | Publish/unpublish with guard and audit | Integrations | High | MS-R2 | `OD-004` |
| 37 | Group tasks by vehicle | `NEWIN-R-73/74` | Specified | Not built | Vehicle → tasks → parts roll-up | Workshop | Medium | MS-R5 | — |
| 38 | Labour time and costs | `NEWIN-R-71a`, `vehicle_costs` | Partially specified | Labour posting path undocumented | Labour as a task cost line, hours × configured rate | Workshop, Finance | High | MS-R5 | **Q-054** |
| 39 | Parts ordered / allocated / consumed / returned | `NEWIN-R-71`, `NEWIN-R-71a…f` | Specified | No WIP view | Report the states separately; credits reduce the line, never delete it | Reporting | High | MS-R5 | **Q-045** |
| 40 | Completed vs incomplete tasks | Task status | Specified | Not built | Derived completion; no stored counter | Workshop | Medium | MS-R5 | — |
| 41 | WIP valuation | Absent | **Absent** | No committed-cost basis | Read-only WIP view over order lines; **no rows added to `vehicle_costs` until incurred** | Reporting, Finance | High | MS-R5 | **Q-045** |
| 42 | Cost posting and supplier credits | `NEWIN-R-71b/c/d` | Specified | Not built | Post on completion, idempotent by `(source_type, source_id)`; credit on the same line | Finance | High | MS-R5 | — |

### D2.5 Reservations, sales and payment

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 43 | Viewing vs reservation | `WORKFLOWS` §4 | Reservation is a status | Viewing has no record | Viewing is a **lead activity**, not a vehicle status; do not add an 18th status | CRM, Inventory | Medium | CRM/MS-R2 | **Q-058** |
| 44 | £99 → `RESERVED`, 2-day hold | `ADR-081` | Decided, not built | — | Implement exactly | Sales | High | MS-R2 | — |
| 45 | £401 + signed form → `DEPOSIT` | `ADR-081` | Decided, not built | — | Implement exactly | Sales, Documents | High | MS-R2 | — |
| 46 | Preparation priority for reservations | Absent | **Absent** | No ordering rule | Priority derived from reservation age; no second queue table | Workshop | Medium | MS-R5 | **Q-060** |
| 47 | MOT requirement | Publication gate, `MS-R2` MOT | Ambiguous | No rule says when MOT must be valid | MOT validity as a reservation guard, configured per site | Inventory, Legal | High | MS-R2 | **Q-047** |
| 48 | Workshop scheduling | `M-JOBS` (MS-R5) | Specified | Not built | Booking → job; no scheduling engine now | Workshop | Low | MS-R5 | — |
| 49 | Deal Builder and quotations | `ADR-079` | Decided, document-based | Not built | Printable quotation document, not a stage | Sales | High | MS-R3 | — |
| 50 | Payment, invoice, gate pass, delivery | `ADR-077`, `ADR-060`, `Q-003` | Decided; payment module absent | `invoice.create` missing from the catalogue | Add the capability **with** the invoice build | Finance, RBAC | High | MS-R3 | `OD-002` |

### D2.6 Reporting and AI

| # | Requirement | Existing reference | Current state | Gap | Proposed change | Deps | Pri | Phase | Clarify |
|---|---|---|---|---|---|---|---|---|---|
| 51 | Acquisition and preparation timelines | Timestamps exist | Absent as a report | No duration model | Derive durations from status history + task timestamps | Reporting | Medium | MS-R5 | — |
| 52 | Advertisement publication metrics | `FR-CRM-060` | Specified, provider-gated | Provider data unconfirmed | Own metrics from publication events now; provider metrics later | Reporting, Integrations | Medium | MS-R2/R6 | `Q-031` |
| 53 | Workshop WIP reports | Absent | Absent | Depends on #41 | Report over the WIP view; no new ledger | Reporting | High | MS-R5 | `Q-045` |
| 54 | Funded stock settlement deadlines | Funding data only | **Absent** | No deadline model | `settlement_due_on` + derived overdue; alert to finance | Finance, Notification | High | MS-R2 | **Q-061** |
| 55 | Lead-source performance | `FR-CRM-060`, `ADR-080` | Specified | Not built | First-vs-latest attribution preserved (`FR-INT-018`) | Reporting | Medium | CRM (B) | — |
| 56 | AI chatbot, RAG, out-of-hours, escalation | `ai` module; no-auto-commit rule | **Absent** | No corpus, guard or hosting decision | Read-only assistant over approved inventory + FAQ; cites sources; escalates; **new `ADR`** | AI, Integrations | Low | MS-R6+ | **Q-062** |

---

## D3 — Updated end-to-end process proposal

Stage numbering is **appended, never renumbered** (`AGENTS.md` §8.1). ✅ specified · ⚠ contradicted · ○ absent.

| # | Stage | Owner module | Status | Cross-module dependency |
|---|---|---|---|---|
| 1 | Vehicle sourcing and acquisition | procurement / due-in | ✅ | Seller + bank data; auction vs direct funding |
| 2 | Invoice capture and OCR | documents + due-in | ✅ | Payload archive (#18), confirmation gate (#17) |
| 3 | Vehicle identification (VRM lookup) | inventory + integration | ○ | `Q-051`; must not overwrite a confirmed VRM |
| 4 | Purchase and finance settlement | procurement + finance | ⚠ | `OD-DUE-5` guard vs settlement (#21) |
| 5 | Transportation and arrival | logistics | ✅ | ETA, overdue (#25), documents (#24) |
| 6 | Due-In administration | due-in | ✅ | Site, fees, totals; atomic promotion (`DUE-R-7`) |
| 7 | Vehicle inspections (MPI/health) | workshop | ✅ | Feeds fault notes → tasks |
| 8 | Workshop and parts | workshop | ✅ | Sign-off → order → arrival gate (`NEWIN-R-67…77`) |
| 9 | WIP and cost recognition | finance + reporting | ⚠ | **New basis needed** (#41); must not restate landed cost |
| 10 | Valeting and preparation | workshop | ✅ | Prep tasks + subcontractors (#31/32/33) |
| 11 | Photography and marketing | documents + pricing | ○ | Photo set (#34), advert assets |
| 12 | Pricing and advertisement | pricing + integrations | ✅ | `OD-004` gate; price authority `Q-056` |
| 13 | CRM lead acquisition | crm + integration | ✅ | Provider capability sheets |
| 14 | Customer communication | crm | ✅ | Unified timeline; SMS disabled (`Q-049`) |
| 15 | Viewing and reservations | crm + sales | ⚠ | Viewing is an activity, not a status (`Q-058`) |
| 16 | Deal and part-exchange | sales | ✅ | MS-R3; part-exchange valuation |
| 17 | Payment and invoicing | finance | ✅ | `ADR-060`, `ADR-077`; `invoice.create` gap |
| 18 | Gate pass and handover | sales + documents | ✅ | Barcode mechanics `Q-017` (still open) |
| 19 | After-sales | crm | ✅ | Nudges; re-engagement is a **new lead** (`Q-040`) |
| 20 | Financial settlement and reporting | reporting | ✅ | WIP, funding deadlines, lead source |

**Two overlaps matter.** Stages 8→9 and 17→18 are where two modules can each believe they own the same number.
Rule for both: **one writer**. Stage 8 produces the work and its cost lines; stage 9 only *reports*. Stage 17
computes the balance; stage 18 only verifies it and releases the vehicle.

---

## D4 — Module impact assessment

| Module | Existing | New requirement | Required extension | Data | API | FE | Perms | Tests | Open |
|---|---|---|---|---|---|---|---|---|---|
| **CRM** | `V16/V17`, 6 endpoints, 88 backend tests | Business profiles, timeline, temperature, notes, reports | Contacts, interactions, activities, settings | 3 tables (V18–V20) | Settings, messages, activities, reports | Board, lead, settings | `crm.*` mostly exist | Isolation + matrix | `Q-049/050/055/059` |
| **Lead acquisition** | Spec only | Body ingest, both phone fields, payload archive | Adapters per capability sheet | `inbound_payload` | Connector | Inbox | integration caps | Contract tests | `Q-027…033` |
| **Customer management** | Person model | Company profile | Organisation party | 1–2 tables | Search, merge | Profile panel | `customer.merge` | Duplicate + merge | `Q-059` |
| **Due-In** | Spec | OCR, upload, confirmation, funding | Extraction + review | documents + confidence | Upload, confirm | Review screen | `duein.ocr.review` | OCR fixtures | `Q-048/051` |
| **New In** | Spec, detailed | Subcontract repairs, alloys, photos | Subcontract + media | subcontract table | Task extension | Task panel | workshop caps | Parts gate | `Q-057` |
| **Procurement** | Spec | Funding type, HPI settlement | Settlement path | funding columns | Purchase commands | Purchase screen | finance caps | Guard tests | `Q-046` |
| **Workshop** | Spec | Labour cost, WIP states | Labour posting; `ALLOCATED` | labour fields | Time entry | Task board | `workshop.*` | Cost posting | `Q-045/054` |
| **Parts/inventory** | Spec | Allocated vs consumed | State machine extension | order lines | Receipt/return | Parts panel | store caps | Credit math | `Q-054` |
| **Logistics** | Spec | Tracking, overdue, destination | ETA + tolerance | ETA + arrival | Movement | Logistics board | `logistics.*` | Overdue | `Q-052/053` |
| **Reservations** | `ADR-081` | Prep priority, MOT guard | Priority + guard | none new | Guards | Reservation screen | sales caps | Guard + concurrency | `Q-047/060` |
| **Sales/Deal** | Spec | Quotation document | Template render | documents | Quote PDF | Deal builder | sales caps | Snapshot | — |
| **Payment/finance** | `ADR-060` | Gate-pass verification | Statutory invoice | none new | Invoice, gate pass | Invoice tab | **`invoice.create` missing** | Zero-balance | `Q-017`, `OD-002` |
| **Documents** | `FileStorage` | Photos, quotes, invoices, OCR inputs | Templates + photo sets | `vehicle_media` | Upload/download | Gallery | file caps | Magic-byte + EXIF | — |
| **Marketing/integrations** | Gateway spec | Advert metrics, lookup API | Provider adapters | payload archive | Adapter | — | integration caps | Capability sheet | `Q-031/051` |
| **Reporting** | `v_*` views | WIP, timelines, funding, lead source | 4 new views | read-only | Report endpoints | Dashboard | report caps | View parity | `Q-045/061` |
| **AI** | Module reserved | Chatbot/RAG/escalation | Corpus + guard | **no vector store without `ADR`** | Q&A endpoint | Chat widget | ai caps | Grounding + refusal | `Q-062`, `OD-009` |

**No new module is proposed.** Every item lands in an existing module. The two that tempt one — "WIP" and "AI
assistant" — are a view and a capability, not bounded contexts.

---

## D5 — CRM scope assessment

### A. Required for the first CRM delivery (finish the agreed scope)

1. `/crm/pipeline` board against `GET /crm/board`.
2. `/crm/leads/:publicId` — identity, vehicle interest, stage, activity, communication, Lost dialog.
3. Contact records: multiple phones/emails (`ENG-R-9…12`).
4. Unified timeline with tabs (`CRM-R-112/113`).
5. Internal note as an activity (`CRM-R-101…116`).
6. Lost reason (required) + comment + ownership history (`CRM-R-111`, `ENG-R-14`).
7. Settings: stages, reasons, templates, notification config (`M-CRM-CONFIG`).
8. Duplicate detection + review queue (`ENG-R-1…6`).
9. Composer with user signature (`CRM-R-114…116`).
10. Permission-matrix coverage for the CRM endpoints.

**Not in A:** Hot/Warm/Cold, business profiles, CRM reports, WhatsApp provider, SMS sending, telephony.

### B. CRM extensions after the first walkthrough

- Hot/Warm/Cold once `Q-055` is answered (`S`).
- Business/company profiles once `Q-059` is answered (`M`).
- Lead-source and stuck-lead reports (`M`).
- Nudge escalation tuning (`ENG-R-24`) (`S`).
- Review-queue ergonomics and merge evidence (`S`).

### C. Future integrations

- IP telephony + caller ID (`Q-035`), recordings (`Q-036/037`) — no build before provider and lawful basis.
- WhatsApp provider (`Q-050`).
- Provider lead ingestion — adapter only after each capability sheet is complete.

**Sequencing that keeps CRM moving:** A1–A2 start immediately; A3–A6 need `V18–V20`; A7–A10 run in parallel
with the UI. B items are queued behind the first walkthrough and are **not** added to the current milestone.

---

## D6 — Data and architecture assessment

### D6.1 WIP — the separation the client asked for

| Requested concept | Exists today | Where | Gap |
|---|---|---|---|
| Ordered parts | `ORDERED` | `NEWIN-R-71` | Reportable, not costed as a commitment |
| Allocated parts | **Absent** | — | State or task-reference only (`Q-054`) |
| Received parts | `RECEIVED` | `NEWIN-R-71` | Held vs consumed distinction |
| Consumed parts | `CONSUMED` | `NEWIN-R-71` | Feeds `vehicle_costs` |
| Returned parts | `RETURNED` | `NEWIN-R-71` | Credit on the same line (`NEWIN-R-71b`) |
| Completed labour | task completion | `M-WORKSHOP` | Labour posting path undocumented |
| Incomplete work | task state | `M-WORKSHOP` | Fine |
| Posted vehicle costs | `vehicle_costs` | `ERD` §5.4 | **Incurred only** |

**Assessment.** The states exist; the **view** does not, and neither does a **basis for committed cost**.
`vehicle_costs` must not gain rows for money not yet incurred — that would corrupt landed cost (`VAT-8`) and
every margin figure. Recommended shape: a read-only `v_workshop_wip` over order lines and task costs summing
`committed`, `received`, `consumed`, `credited`, `unrecovered`. No writes, no new ledger.

### D6.2 OCR

Needs a document record per source file, an extraction run with `confidence`, `confirmed_by/at`, and a
`raw_payload_id`. Hard rule: an extracted value is a **candidate** until a human confirms it. The original
payload is append-only (#18) and retained per `ADR-076`.

### D6.3 Communication timeline

One table with a discriminator (`channel`, `direction`, `actor`, `occurred_at`, `external_id`, `payload_ref`)
and channel-specific payload kept intact. Do **not** flatten WhatsApp/email/call into one text column; the
channel must survive the timeline, or a reply becomes unanswerable.

### D6.4 Other architecture notes

- **No new datastore, queue, cache or vector store.** A RAG assistant needs an `ADR` before any index exists.
- **New background processes** (all `@Scheduled` inside existing modules, no new scheduler): overdue-delivery
  scan, nudge dispatcher, funding-deadline alert, WIP snapshot.
- **New reporting views:** `v_workshop_wip`, `v_stage_duration`, `v_funding_deadline`, `v_lead_source`.
- **New permissions (proposed):** `invoice.create`, `duein.ocr.review`, `workshop.cost.post`,
  `workshop.subcontract.manage`, `reporting.wip`, `integration.payload.read`. `invoice.create` is a
  **confirmed** gap; the rest need a catalogue check.

---

## D7 — Clarification register (new questions only)

`Q-001…Q-044` remain as recorded; `Q-028…044` are answered. These 18 are new and allocated sequentially
`Q-045…Q-062`.

**Draft-label mapping for the deferrable set** (draft numbers, not repository IDs): OCR 050 → `Q-048`; SMS 056
→ `Q-049`; WhatsApp 061 → `Q-050`; lookup 062 → `Q-051`; tracking 063 → `Q-052`; overdue 064 → `Q-053`;
allocated 065 → `Q-054`; subcontract 066 → `Q-057`; pricing 067 → `Q-056`; viewing 068 → `Q-058`; prep
priority 069 → `Q-060`; funding deadline 070 → `Q-061`; AI 071 → `Q-062`. The four blocking questions kept
their draft numbers as repository IDs.

### Blocking (answer before the affected build)

| ID | Question | Why it blocks | Recommended default |
|---|---|---|---|
| **Q-045** | Is WIP valued at **committed** cost, **incurred** cost, or both? | Decides whether a new ledger is needed; the wrong answer corrupts landed cost | Both, side by side, read-only — committed informational, incurred financial |
| **Q-046** | With outstanding finance, is settlement a **cost line on the vehicle**, a **separate payment**, or both? | `OD-DUE-5` cannot be written against an unknown settlement model | Estimate as a cost line + clearance evidence; guard reads the evidence |
| **Q-055** | Is Hot/Warm/Cold set **manually**, derived from activity, or imported? | Must not duplicate or contradict `ADR-088` | Manual, audited, CARGEM-owned; provider score separate |
| **Q-059** | Is a business customer a **company record** with its own history, or a person with a company-name field? | Changes the identity model; retrofitting later is expensive | Company record linked to people |

### Deferrable to the relevant milestone

| ID | Question | Milestone |
|---|---|---|
| `Q-047` | Must MOT be valid **before reservation**, before **deposit**, or only before handover? | MS-R2 |
| `Q-048` | What confidence threshold, and must **every** OCR field be confirmed by a human? | MS-R5 |
| `Q-049` | Confirm SMS is **disabled at launch** while templates remain configured | CRM |
| `Q-050` | WhatsApp: Cloud API, Business app, or click-to-chat only? | CRM (B) |
| `Q-051` | Which vehicle-lookup API (DVLA VES, HPI, CAP) and at what cost? | MS-R6 |
| `Q-052` | Is in-transit tracking **manual**, provider-fed, or out of scope? | MS-R5 |
| `Q-053` | What tolerance makes a delivery overdue? | MS-R5 |
| `Q-054` | Does "allocated" mean a distinct parts state, or assignment to a task? | MS-R5 |
| `Q-056` | Who may set or change a selling price, and is a second approver required? | MS-R2 |
| `Q-057` | Are body repairs and alloy refurb **subcontracted** or internal labour? | MS-R5 |
| `Q-058` | Is a **viewing** an activity only, or its own record and report? | CRM |
| `Q-060` | How is preparation priority ordered when two reservations compete? | MS-R5 |
| `Q-061` | What is the funding settlement deadline rule — days from purchase, or per funder? | MS-R2 |
| `Q-062` | AI assistant: corpus, out-of-hours behaviour, escalation route, may it quote a price? | MS-R6 |

**Deliberately not asked**, because an `ADR` already answers them: invoicing conditions and gate pass
(`ADR-077`), hold amounts (`ADR-081`), quotation form (`ADR-079`), reporting scope (`ADR-080`), retention
(`ADR-076`), lost-lead matching (`ADR-089`), match override (`Q-041`), leaver transfer (`Q-042`), escalation
recipients (`Q-043`).

---

## D8 — Dependency-aware implementation roadmap

No dates. Complexity: **S** ≤ 2 days, **M** ≤ 1 week, **L** ≤ 2 weeks, **XL** > 2 weeks of focused work — a
shape, not a promise.

| WP | Objective | Requirements | Depends on | BE | FE | DB | Integration | Perms | Tests | Complexity |
|---|---|---|---|---|---|---|---|---|---|---|
| **WP-1** | CRM board + lead screen | D5 A1–A2 | — | none | Board, lead, Lost dialog | none | — | existing | RTL + axe | **L** |
| **WP-2** | CRM engagement schema, contacts, timeline | D5 A3–A6 | WP-1 | services | timeline tabs | **V18–V20** | — | `crm.*` | isolation | **L** |
| **WP-3** | CRM settings, templates, notifications | D5 A7 | WP-2 | settings API | settings screens | seed | — | `crm.settings` | matrix | **M** |
| **WP-4** | Duplicate detection + review queue | D5 A8–A10 | WP-2 | matcher | queue | indexes | — | `customer.merge` | fixtures | **M** |
| **WP-5** | CRM reports | #55 | WP-2 | views | report pages | `v_*` | — | `reporting.*` | parity | **M** |
| **WP-6** | Business customer party | `Q-059` | WP-2 | party | profile UI | 1–2 tables | — | customer caps | duplicate | **M** |
| **WP-7** | Temperature classification | `Q-055` | WP-2 | enum + audit | badge | enum | — | `crm.*` | audit | **S** |
| **WP-8** | Provider ingestion adapters | `Q-027…033` | capability sheet | adapters | inbox | `inbound_payload` | **provider** | integration | contract | **XL** |
| **WP-9** | Due-In upload + OCR + confirmation | `Q-048/051` | MS-R5 | pipeline | review UI | documents + confidence | OCR provider | `duein.ocr.review` | fixtures | **XL** |
| **WP-10** | HPI / finance settlement | `Q-046`, `OD-DUE-5` | — | settlement | purchase UI | funding cols | HPI provider | finance | guard | **M** |
| **WP-11** | Transport, overdue, documents | `Q-052/053` | MS-R5 | tracking | board | ETA cols | — | `logistics.*` | overdue | **M** |
| **WP-12** | Workshop WIP view + reports | `Q-045/054` | parts states | view only | WIP screen | `v_workshop_wip` | — | `reporting.wip` | credit math | **L** |
| **WP-13** | Subcontract, alloys, valeting, photos | `Q-057` | MS-R5 | subcontract | task panel | subcontract + media | — | workshop caps | photos | **M** |
| **WP-14** | Reservation prep priority + MOT guard | `Q-047/060` | `ADR-081` | guards | flags | none | — | sales caps | concurrency | **M** |
| **WP-15** | Statutory invoice + gate pass | `OD-002`, `Q-017` | payment module | invoice | invoice tab | none | — | **`invoice.create`** | zero-balance | **L** |
| **WP-16** | Funding deadlines + alerts | `Q-061` | funder data | deadline | finance board | `settlement_due_on` | — | finance | alert | **M** |
| **WP-17** | AI assistant (read-only, cited, escalating) | `Q-062`, `OD-009` | new `ADR` | Q&A | widget | ADR-gated | LLM | ai caps | refusal | **XL** |

**Execution order:** `WP-1 → WP-2 → {WP-3, WP-4, WP-6, WP-7} → WP-5`, then the MS-R2 frontier
(`WP-10, WP-14, WP-15, WP-16`) and MS-R5 (`WP-9, WP-11, WP-12, WP-13`). `WP-8` starts only on a completed
capability sheet; `WP-17` last and only after an `ADR`.

**Acceptance pattern (every WP):** a testable behavioural sentence; a permission-matrix row; an isolation test
for tenant-scoped endpoints; loading/empty/error/403 states; `doc-lint` passing; owning document updated before
the code.

---

## D9 — Risk register

| ID | Risk | Type | Likelihood | Impact | Mitigation |
|---|---|---|---|---|---|
| R-1 | WIP is built into `vehicle_costs`, inflating landed cost and every margin | **Accounting** | Medium | Critical | `Q-045`; WIP is a read-only view; no writes until incurred |
| R-2 | Committed parts are treated as spent, overstating cost | Accounting | Medium | High | Separate committed vs incurred; label every report |
| R-3 | OCR is trusted without confirmation | Operational | Medium | High | Mandatory human confirmation, confidence shown |
| R-4 | Provider payload is lost, making a disputed lead unauditable | Data protection / audit | Medium | High | Append-only inbound payload, retained per `ADR-076` |
| R-5 | HPI guard blocks every part-exchange, halting sales | Operational | High | High | `Q-046`; guard reads clearance evidence, not absence of finance |
| R-6 | "CRM first" is read as a milestone renumber | Programme | Medium | High | Milestones unchanged; CRM is the slice under `ADR-087` |
| R-7 | Business customer model retrofitted after CRM ships | Architecture | Medium | High | `Q-059` answered before WP-2 schema is frozen |
| R-8 | A third score contradicts provider intelligence | Product | High | Medium | `ADR-088`; one CARGEM-owned field, provider score separate |
| R-9 | SMS is built despite being excluded at launch | Scope | Low | Medium | Channel disabled by config (`Q-049`); templates remain |
| R-10 | Telephony or recordings built without a lawful basis | **Legal / data protection** | Medium | Critical | No connector before `Q-035…037`; retention and consent recorded |
| R-11 | AI quotes a price or promises availability | Commercial | Medium | High | Read-only, cited, no price commitment, escalate to a human |
| R-12 | `invoice.create` assumed to exist because the UI shows an invoice | Security | High | High | Catalogue gap recorded; capability ships with WP-15 |
| R-13 | OCR or tracking providers add unapproved cost | Commercial | Medium | Medium | `Q-051/052` include cost; no dependency without `ADR` |
| R-14 | Reporting views diverge from the ledger | Accounting | Medium | High | Views read the ledger; parity test recomputes totals |
| R-15 | Transcript gap causes a missed requirement | Programme | **High** | High | Supply the transcript; re-run D2 before approval |

---

## D10 — Handoff proposal

Add one section to `HANDOFF.md` immediately after §0.1 — **not** a rewrite of the handoff:

> **Workflow review 2026-12-10 — proposal, not approved.** `WORKFLOW_REVIEW_2026-12-10.md` reconciles the
> client's full operation against the specification. Four questions block work: `Q-045` (WIP basis), `Q-046`
> (HPI settlement), `Q-055` (temperature), `Q-059` (business customers). **The CRM slice is unaffected and
> continues.** Milestones are unchanged: `MS-R2` inventory, `MS-R4` CRM.
> **Next session:** answer the four blocking questions, then continue `WP-1` — do not start Due-In, workshop,
> WIP or AI work.

**Next session's first three actions**

1. `node scripts/session-start.mjs`, then read this report and the register.
2. Obtain answers to `Q-045`, `Q-046`, `Q-055`, `Q-059` — and the transcript, for R-15.
3. Continue `WP-1`: the CRM board and lead screen against the six built endpoints.

---

## Assumptions (explicit)

1. The transcript was not supplied; the analysis is against the brief's enumeration (R-15).
2. "CRM comes first" is sequencing, not renumbering (`ADR-061`, `ADR-087`).
3. "SMS excluded" means **channel disabled**, not templates deleted.
4. WIP is not built now; it is an MS-R5 reporting concern, and no schema is proposed for it.
5. No requirement IDs were allocated by this report; implementation allocates them under the owning document.
6. "Automatic vehicle lookup API" is assumed to be a DVLA/HPI-class service — unconfirmed (`Q-051`).
7. No new module, datastore, queue, cache or vector store is proposed.

## Validation performed

| Check | Result |
|---|---|
| Transcript reviewed in full | **No — not supplied.** Enumeration used; recorded as R-15 |
| Latest handoff recovered | Yes — `HANDOFF.md` §0/§0.1 at `d0917c7` |
| `AGENTS.md` applied | Yes — boundaries (§5), transitions (§6.2), statuses (§9.1), approval (§11) |
| Milestone consistency | Yes — `MS-R0…R8` unchanged |
| `ADR` consistency | Yes — `ADR-061/076/077/079/080/081/087/088/089` applied; one new `ADR` proposed only for AI |
| Module boundaries | Yes — every item in an existing module; no cycle proposed |
| CRM scope unchanged | Yes — D5 A/B/C; B and C are not added to the milestone |
| Assumptions listed | 7 |
| Unresolved questions | 4 blocking + 14 deferrable |

## Approval status

| Item | State |
|---|---|
| The report as a planning baseline | **Approved 2026-12-10** — this document |
| `Q-045`, `Q-046`, `Q-055`, `Q-059` | **Open** — answers needed |
| Roadmap ordering with milestones untouched | Approved with the plan |
| CRM continues; D5 B/C excluded from the milestone | Approved with the plan |
| Transcript supplied for a full re-run | **Outstanding** |
