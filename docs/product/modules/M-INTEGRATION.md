# Module: Integration Connectors and Lead Acquisition

> **Owner:** Product & Engineering
> **Canonical artefacts:** the connector framework, provider adapters, the ingestion engine, delivery guarantees
> **Status:** Draft for client review — brief supplied 2026-12-07
> **Related:** [M-CRM](./M-CRM.md) · [SYSTEM_ARCHITECTURE](../../architecture/SYSTEM_ARCHITECTURE.md) · [ADR-069](../../engineering/DECISIONS.md)
> **Provider lead detail:** [M-LEAD-ACQUISITION](./M-LEAD-ACQUISITION.md) — field lists, message-body
> availability, buying signals and advert metrics. This module owns the gateway and the ingestion service; that
> module owns what each provider's leads actually contain.
> **Gap analysis:** [CRM_GAP_ANALYSIS_2026-12-10](../../engineering/CRM_GAP_ANALYSIS_2026-12-10.md)

---

## 1. What already exists, and what does not

The brief says *"do not duplicate features that already exist."* Checked first:

| Area | State |
|---|---|
| `integration` module boundary | **EXISTING** — declared in `SYSTEM_ARCHITECTURE` §3 with `integration.api`, gateway, outbox, credential refs. **No adapter implemented** |
| Lead intake concept | **EXISTING** — `M-CRM` `CRM-R-8…12`: one record, idempotent, unmatched held not discarded, raw payload stored, adapter failure visible |
| `leads` table | **EXISTING** — with `source_id`, `external_ref`, `raw_payload`, `vrm_seen` |
| Lead → vehicle | **PARTIAL** — `leads.vehicle_id` is **single**; the brief requires several |
| Connector configuration, credentials, sync logs | **NEW** — nothing exists |
| Email ingestion | **NEW** |
| Integration requirements (`FR-INT-*`) | **NEW** — there were none |

So this module is mostly **additive around a boundary that was already designed**, which is why it is buildable
without disturbing CRM.

## 2. The connector framework

One gateway, one adapter per provider, no provider knowledge in CRM.

```
provider → adapter → normalise → validate → INGESTION SERVICE → lead
```

| ID | Rule |
|---|---|
| INT-R-1 | Every external source is an **adapter behind one gateway**. CRM never imports a provider SDK and never parses a provider payload. |
| INT-R-2 | An adapter has exactly four jobs: authenticate, fetch or receive, map to the normalised lead, submit. Everything else belongs to the ingestion service. |
| INT-R-3 | Adapters may exchange **JSON, XML, CSV or another agreed format**; the format is the adapter's problem. |
| INT-R-4 | One failing adapter never blocks another. Each has independent status, retry and disable. |
| INT-R-5 | **Do not assume provider parity.** Capability differs — some offer webhooks, some polling only, some neither — and the connector is configured to what the provider actually supports. |
| INT-R-6 | A provider's API, licensing and authentication must be **established before its adapter is built**; none is inferred from the brief. |

**`INT-R-5` is the rule that prevents a rewrite.** An adapter written on the assumption that all four
marketplaces behave like AutoTrader will be wrong three times. The framework must let an adapter be
polling-only, webhook-only, or manual-upload, without the core caring.

### 2.1 The seven initial sources

Confirmed by the client on 2026-12-10 (`ADR-091`): **only Auto Trader exposes an API**. The rest deliver to
the sales mailbox, and Auto Trader also sends an email copy.

| Source | Kind | Note |
|---|---|---|
| **Auto Trader** | **API + email** | The only API source; also emails a copy. One lead per enquiry, deduped across channels (`INT-R-35`). |
| **CarGurus** | **Email** | Delivered to `sales@cargem.co.uk`. |
| **AA Cars** | **Email** | Delivered to `sales@cargem.co.uk` from `noreply@theaacars.com`; parsed since 2026-12-21 (LEAD_EMAIL_FORMATS §2). The email's postcode fills in a customer the email itself created; a known customer is never changed. |
| **Carwow** | **Email** | Delivered to `sales@cargem.co.uk`. |
| **Cazoo** | **Email** | Delivered to `sales@cargem.co.uk`; confirm the programme is still active. |
| **eBay Motors Group** | **Email** | Delivered to `sales@cargem.co.uk`. |
| **ClickDealer** (Cargem website) | **Email**, optionally web form POST | The website provider. A form POST adapter is a configuration choice, not a second pipeline. |
| `sales@cargem.co.uk` | **Mailbox** | The transport that carries six sources; it is **not itself a source**. |

| ID | Rule |
|---|---|
| INT-R-7 | The website form is an adapter, not a special case — it converges on the same ingestion service and is visible in the same dashboard. |
| INT-R-8 | Adding a seventh provider is **configuration plus one adapter**, never a CRM change. |

## 3. Connector dashboard and configuration

| Dashboard column | Meaning |
|---|---|
| Provider, connector type | Which adapter |
| Connection status | `CONNECTED`, `DISCONNECTED`, `SYNCHRONISING`, `ERROR`, `DISABLED`, `REQUIRES_ATTENTION` |
| Active | Enabled or paused |
| Last successful / last attempted sync | Both, separately — a stuck connector still shows an attempt |
| Leads received, imported, duplicates, failed | Counters per connector |
| Awaiting review | Leads needing a human |
| Last error | The most recent failure, verbatim |

| ID | Rule |
|---|---|
| INT-R-9 | `last_attempted_at` and `last_successful_at` are **separate**. A connector failing for three days must look like one failing for three days, not like one that never ran. |
| INT-R-10 | Counters are per connector and per period, and **duplicates are counted separately** from failures — they mean different things. |
| INT-R-11 | Status is derived from evidence, not from a flag: `ERROR` requires a recorded failure, `CONNECTED` requires a successful call. |
| INT-R-12 | Only fields the selected provider uses are shown. A picker per connector type, not one giant form. |
| INT-R-13 | The configuration page has **Test connection**, which performs a real call and reports the real result. |

### 3.1 Credentials

| ID | Rule |
|---|---|
| INT-R-14 | Credentials live in environment or a secret store, referenced by the connector row; the value is **never returned in a response**, not even masked to the point of being useful. |
| INT-R-15 | A credential is displayed as a **boolean presence**, not a partially masked value — `"••••abcd"` leaks four characters for no benefit. |
| INT-R-16 | Rotating a credential is a recorded action with actor and timestamp, and the connector moves to `REQUIRES_ATTENTION` until a call succeeds. |
| INT-R-17 | Connector configuration changes are audited. |
| INT-R-18 | No credential appears in a log, an error message or an audit payload (`AGENTS.md` §6.7). |

## 4. Email ingestion

`sales@cargem.co.uk` is the **primary intake** for six of the seven named sources, and the second channel for
Auto Trader, which also exposes an API (`ADR-091`). **Confirmed 2026-12-10:** the mailbox is **Microsoft 365,
read through Graph**, and it is used **only to fetch leads** — not to send.

| Source | Channel | Evidence required before the adapter is enabled |
|---|---|---|
| **Auto Trader** | API + email | API documentation; one sample email |
| **CarGurus** | Email | one sample message |
| **AA** (AA Cars) | Email | one sample message — **received 2026-12-21** |
| **Carwow** | Email | one sample message |
| **Cazoo** | Email | one sample message; confirm the programme is still active |
| **eBay Motors Group** | Email | one sample message |
| **ClickDealer** (Cargem website) | Email | one sample per form — enquiry, finance, part-exchange |

| ID | Rule |
|---|---|
| INT-R-19 | The mailbox is **Microsoft 365**, read through **Graph** with an application permission scoped to `sales@cargem.co.uk` alone (Application Access Policy). No other mailbox is readable. |
| INT-R-20 | An inbound email is **never discarded for lacking information**. Incomplete emails go to a review queue. |
| INT-R-21 | The original message is preserved — sender, recipient, subject, received time, body, attachments — whether or not it becomes a lead. |
| INT-R-22 | A **non-sales email** is recognised and excluded from the lead flow without being deleted; "we could not classify it" and "it is not a sales enquiry" are different outcomes. |
| INT-R-23 | Extraction is **best-effort with confidence**, not all-or-nothing: whatever is confidently found is populated, and the rest is flagged for a human. |
| INT-R-24 | An email that produces a lead is recorded in that lead's communication timeline (`CRM-R-96`), so the customer's message is not separated from the context it created. |
| INT-R-25 | Processing is idempotent on the mailbox's own message identifier, so a re-poll or a retry cannot create a second lead. |
| INT-R-33 | The mailbox is **multi-source**. Source is resolved from the envelope and sender against a configured rule and stored on the intake item; it is never inferred from body text alone. |
| INT-R-34 | Parsing is **per source** and fixture-tested against a real message. A message that does not match its source's format becomes `NEEDS_REVIEW`; it is never force-parsed into a lead. |
| INT-R-35 | Where one source delivers the same enquiry by both API and email (Auto Trader), ingestion yields **one lead**; the second delivery is recorded as a duplicate of the first, not as a second enquiry (`INT-R-27`, `FR-INT-028`). |
| INT-R-36 | A customer profile is created only from a **verified identifier** extracted from the message. A message with no usable phone or email creates an unidentified lead, never a person record (`ENG-R-1…3`). |
| INT-R-37 | Inbound email is **untrusted input**: body and headers are stored and rendered as text, never executed, never interpolated into SQL or HTML, and never followed as a link. |
| INT-R-38 | The mailbox is **fetch-only**. `sales@cargem.co.uk` is never a sending identity; outbound email comes from the **assigned salesperson's** address (`ADR-085`). |
| INT-R-39 | An enquiry from an **existing customer** about a vehicle they already have an **open lead** for creates **no new lead**. The message is archived and attached to the existing lead; it is not deleted (`Q-069`). **`ADR-135`:** the same goes for a different vehicle. |
| INT-R-40 | A **new** lead stores the **initial message** in the conversation store at creation, with channel, direction and arrival time. |
| INT-R-41 | A new customer is created only when no profile matches on a **verified phone or email** (`ENG-R-1…3`). An existing profile gains the new vehicle interest instead. |
| INT-R-42 | Mailbox parsing is **additive**: a source whose format is unknown still produces an intake item in `NEEDS_REVIEW`. `Q-065` defers the formats, not the connector. |
| INT-R-44 | **User 2026-12-15 09:36.** A message with **no phone or email** (e.g. Auto Trader email) still creates a lead, carrying the **first name** as shown and the **vehicle registration**; no customer profile is created until a verified phone or email is known (`INT-R-36`). |
| INT-R-45 | **User 2026-12-15 09:36.** A message with a phone **or** an email creates or matches a customer profile on that identifier (normalised; phone to E.164) and links the lead to it (`INT-R-41`). |
| INT-R-46 | **User 2026-12-15 09:36.** Every enquiry's vehicle registration is matched to stock and linked to the lead (`lead_vehicles`, `LEAD-R-1`); an unmatched registration stays on the lead as text until stock exists. |
| INT-R-47 | **User 2026-12-15 09:36.** The same customer may arrive from several sources. Every arrival is recorded as a **source touch** (`lead_source_touches`: customer, lead, source, intake item, time), including one that `INT-R-39` attaches to an existing lead, so no source is lost. The lead keeps its first source (`INT-R-31`). |
| INT-R-48 | **`MD-14`, 2026-12-15.** A registration in a message is a **captured value, not proof** that the vehicle is in stock. Only a confirmed stock match creates a `lead_vehicles` link; source-touch rows are append-only and never changed by a lead update. |
| INT-R-49 | **`ADR-136`, user 2026-12-21.** A ClickDealer email (`noreply@clickdealer.co.uk`) whose subject begins *"A customer made a reservation"* is format `CLICKDEALER_RESERVATION`: the customer and registration by label, plus the **Reservation Amount** (required, above £0) and the **Reservation Date** (London time; the email's time when absent). It is captured like any email, then the reservation is recorded on its lead (`LEAD-R-35`), on automatic intake, **Try again** and **Add as lead** alike, once per email. A request to reserve with nothing paid is an ordinary enquiry. **Emails received earlier** are applied once by the start-up backfill (`RESERVATION_BACKFILL_ENABLED`, approved by the user 2026-12-21 14:07): the same path, each email once, and a lead a person moved after the email arrived keeps its stage. **Amended 2026-12-31 (`ADR-162`):** when that amount is on the lead already for the same car, the email is kept with that payment and adds nothing. |
| INT-R-50 | **User 2026-12-28.** The text a source puts around every enquiry is removed from the lead's message and from the email staff read on Email intake: Click Dealer's website block, legal notice and copyright; Autotrader's menu, headings, portal buttons, privacy links and service notice; CarGurus's address, package notice and copyright; AA Cars's adverts and notices after the vehicle; Cazoo's advert button, review and social links, notices, recipient and reference lines (user 2026-12-29 14:13; the reference is still read for the lead). Only **known wording of that source** is removed, whatever its spacing, year or links; anything else stays, so a changed layout shows too much rather than losing the customer's words. The stored original is never changed (`INT-R-21`). **Emails received earlier** (user 2026-12-28 11:13): the start-up clean-up (`LEAD_EMAIL_CLEANUP_ENABLED`, on for one start) works the cleaned text out from each stored original and replaces only a lead message that is exactly that email's earlier text; staff messages are never touched. |
| INT-R-51 | **User 2026-12-28 13:16.** Email intake has three tabs. **Review emails** holds every email in `NEEDS_REVIEW` (badge Review or Duplicate); **Lead emails** no longer shows them. Added as a lead, or deleted, an email leaves the Review tab. **Finance emails** keeps its own emails whatever their state (`ADR-113`): nearly all of them are in review, so moving them would empty that tab. |
| INT-R-52 | **`ADR-167`, 2026-12-31.** No email takes long to read, whoever wrote it: each step goes through its text once. One beyond the limits of real emails (256 KB of headers, 500,000 lines, 5,000 lines that begin a part) is `FAILED`, `UNREADABLE`, and its original is kept. |
| INT-R-53 | **`ADR-168`, 2026-12-31.** An email from the mailbox that cannot be fetched or stored **waits and is tried again at every check**, after the new ones, so that it neither gets lost nor holds up another. A try counts only when the same check stored another email. After three it is put aside for a person: `FAILED`, `COULD_NOT_PROCESS`. |

**`INT-R-20` is the rule the brief is most emphatic about, and it is right.** A dealer's sales inbox receives
enquiries that say "is the blue one still available?" with no name, no phone and no stock number. Discarding
those loses the lead entirely; holding them for review costs a minute.

> **Known defect, recorded 2026-12-15 (not yet fixed).** `INT-R-33` to `INT-R-42` are used **twice** in this file
> with different meanings: once in §4 (email ingestion: multi-source mailbox, per-source parsing, attach a repeat
> enquiry, new lead stores the message…) and again in §6, §7 and §8a (states, worklists, retries, logging, mock
> connector, shared path, email abstraction). IDs are never renumbered (AGENTS §10), so the fix needs a recorded
> decision giving the second set new IDs. Until then, a citation names its section: "`INT-R-40` (§8a, mock connector)"
> or "`INT-R-39` (§4, repeat enquiry)". The M1 phase 4 code and `EP-MAIL` cite them that way in context.

**As built 2026-12-15 (M1 phase 4, `EP-MAIL`).** Email ingestion first ran through a **mock mailbox** only: an
`integrations.manage` user uploads `.eml` files on **Settings → Email intake** where the deployment switches it on
(`MAIL_MOCK_ENABLED`, local only; **from 2026-12-15 also the manual upload kept beside the live reader**, `ADR-102`). Each message is stored whole in `integration_ingestion` (§4 `INT-R-21`),
recognised by its **sender address** (§4 `INT-R-33`), parsed by a per-sender, per-subject format (§4 `INT-R-34`;
nine formats: Auto Trader, CarGurus web and phone, Carwow web and call, Cazoo, eBay Motors Group, ClickDealer
ClickEngage and website form), and either handed to the same CRM capture as staff and partner leads (channel
`EMAIL`, §4 `INT-R-39/40`, `MD-14`) or left in `NEEDS_REVIEW` (unknown sender, forwarded copy, unexpected layout,
nothing to identify). Re-sending the same `Message-ID` changes nothing (`INT-R-25`). **Built 2026-12-15 (`ADR-102`):** the Microsoft
365 reader (`INT-R-19`): every 10 minutes it reads new messages from `sales@cargem.co.uk` only, through Graph,
into the same path, and the Email intake page shows its state with Check now (`EP-MAIL-005/006`). Not built yet: retry and resolve actions on the worklist (§6 `INT-R-34/35`),
`DUPLICATE` and `IGNORED` states, the connector dashboard (§3), and the Auto Trader API-plus-email de-duplication
(§4 `INT-R-35`). Carwow and Cazoo have no lead source of their own, so their leads use `EMAIL` (open question to the
client).

## 4b. Lead API gateway (`ADR-132`, built 2026-12-21: G1 core, G2 Autotrader polling)

Marketplace APIs, kept apart from §4 (own package `integration.internal.gateway`, own connectors, channel `API`, own
screen) but finishing in CRM's one capture rule, so a provider record and its email copy give one lead (`ADR-091` §4).

- **Adapter contract** (`LeadProvider`): `list()` what changed in the look-back window, `read()` one record (completed
  and normalised), `describeChange()` between two stored versions. The gateway (`LeadGateway`) owns everything else.
- **Archive and idempotency.** Every version of every record is kept as received in `integration_ingestion`
  (`channel = API`), keyed `provider-key@version` (Autotrader: `autotrader:deal:{dealId}@{lastUpdated}`). A version
  already held is skipped without calling the provider again.
- **Capture.** The first version goes through `LeadCapturePort.captureApi`: the partner API's rules (never held as a
  known customer, unlike the automatic email intake, `ADR-111`), channel `API`, the provider's lead source, the
  customer's messages and a summary kept as a **Marketplace** message on the lead. A record with no name, email, phone
  or registration is kept as `NEEDS_REVIEW` / `NO_CONTACT`.
- **Updates (D2).** A later version of a record already on a lead adds one comment naming what changed (deal status,
  reason, reservation, appointment, part exchange, finance, new customer messages) and is stored with outcome
  `UPDATED`. It never moves a stage, an owner or a status.
- **Sandbox.** The connector's environment decides: `AUTOTRADER_ENV=sandbox` calls `api-sandbox.autotrader.co.uk` and
  every lead it makes is `sandbox = true`, kept off the board, reports, routing and notifications.
- **Reliability.** Each record is its own transaction; provider calls are outside transactions. `429`, `5xx` and
  outages back off 5, 10, 20, 40 then 60 minutes with up to 30 s of jitter (scheduled fetches only; Poll now still
  runs). Token cached in memory for its lifetime less a minute; a `401` drops it and retries once.
- **Settings** (environment only): `AUTOTRADER_ENV`, `AUTOTRADER_API_KEY`, `AUTOTRADER_API_SECRET`,
  `AUTOTRADER_ADVERTISER_IDS` (comma-separated digits, each optionally `=SITECODE`), `AUTOTRADER_POLL_ENABLED`
  (default `false`), `AUTOTRADER_POLL_INTERVAL` (`PT5M`), `AUTOTRADER_LOOKBACK` (`P30D`),
  `AUTOTRADER_DEALERSHIP_CODE` (`CARGEM`). Connector `AUTOTRADER_DEALS`, `credential_ref` `env:AUTOTRADER_API_SECRET`.
- **Screen and endpoints.** `/settings/integrations/gateway` (`integrations.view`; Poll now with `integrations.manage`),
  `EP-GW-001…003`, audit `GATEWAY_CONNECTOR_POLLED` with counts only.
- **Not built yet:** CarGurus ADF push (G3), Autotrader deal webhooks (G4), partner key issuance screen (G5), writing
  back to Autotrader (G6).

### WhatsApp (Meta Cloud API, `ADR-160`, `ADR-161`, `ADR-165`, `ADR-170`), built 2026-12-30 and 31

- **Built:** the webhook (`EP-WA-002/003`) and the saved calls (`whatsapp_webhook_events`); handling them every two seconds, oldest first, each
  message on its own, tried eight times over about ten minutes; what staff write in WhatsApp Business on the phone; sending, templates and read
  receipts (`WhatsAppCloudApi`); customers' files; asking Meta every hour whether the number is still connected; blocking and unblocking at Meta, and
  every five minutes whoever Meta did not block before; taking deleted messages out of the saved calls (`WhatsAppKeptCallsStore`);
  the status screen (`/settings/integrations/whatsapp`, `EP-WA-001`). Whose chat it is and who may see it belongs to CRM
  ([M-CRM](./M-CRM.md) §5): this module calls `crm.api.WhatsAppInbox` and implements `crm.api.WhatsAppGateway` and `WhatsAppKeptCalls`.
- **Settings** (environment only): receiving `WHATSAPP_ENABLED` (default `false`), `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`,
  `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_DEALERSHIP_CODE` (`CARGEM`); sending `WHATSAPP_SEND_ENABLED` (default `false`),
  `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_BUSINESS_ACCOUNT_ID`, `WHATSAPP_GRAPH_VERSION` (`v27.0`), `WHATSAPP_ALLOWED_RECIPIENTS`.
  Steps: [WHATSAPP_SETUP](../../engineering/WHATSAPP_SETUP.md).
- **The number:** `+447414466073` (`OD-WA-1`), in Cargem and in WhatsApp Business on a phone at once (`ADR-165`); what it still needs at Meta is on the status screen (`EP-WA-013/014`). Calls kept as
  `UNKNOWN_NUMBER` are handled at the first start with their number in the settings.
- **Not built yet:** files sent by staff, templates with pictures, more than one number, the phone's older chats.

## 5. The ingestion engine

One service, every source.

```
normalise → validate → match customer → match vehicle(s) → create lead → route
```

| ID | Rule |
|---|---|
| INT-R-26 | **One ingestion service** for API, email and web form. No source gets its own path into CRM. |
| INT-R-27 | Ingestion is **idempotent** on `(tenant, source, external_ref)` — a duplicate delivery of the same enquiry yields one lead (`CRM-R-9`). |
| INT-R-28 | A duplicate import and a **legitimate repeat enquiry** are distinguished: the former is the same external reference; the latter is the same customer with a new reference, and it creates a new lead. **Amended 2026-12-16 (`ADR-111`):** for email, a repeat from an existing customer waits for review (`EXISTING_CUSTOMER`) instead. **Amended 2026-12-21 (`ADR-133`):** unless it names a registration or comes from a source that customer has not enquired with before, which opens a new lead on the same profile. **Amended again 2026-12-21 (`ADR-135`, supersedes the two amendments above):** on every channel a repeat from a customer with an **open lead** goes onto that lead (source touch, registration, message), and from a customer with **no open lead** it is a new lead on the same profile; only an email matching several customers waits for review (`SEVERAL_CUSTOMERS`). |
| INT-R-29 | The raw payload is stored before parsing, so a mapping fix can be replayed without re-asking the provider (`CRM-R-11`). |
| INT-R-30 | Source, channel, external reference, received time and import time are all recorded, and the **original source survives every later contact**. |
| INT-R-31 | A later phone call or SMS by a salesperson **never overwrites** the acquisition source. |
| INT-R-32 | Ingestion never loses an enquiry to a failure: a failed item is queued with its payload, retryable and visible (`CRM-R-12`, `INT-R-12`). |

**`INT-R-31` reads trivially and is the one most often got wrong.** A system that overwrites `source` with
"phone" once the rep rings the customer destroys channel attribution for ever, and the marketing spend becomes
unmeasurable exactly where it mattered.

## 6. Admin-facing states

| State | Meaning | What staff can do |
|---|---|---|
| `RECEIVED` | Arrived, not yet parsed | Wait, or inspect |
| `IMPORTED` | Lead created | — |
| `DUPLICATE` | Same external reference seen before | Open the original |
| `NEEDS_REVIEW` | Customer or vehicle uncertain | Resolve |
| `FAILED` | Parse or validation failure, or put aside after three tries (`INT-R-53`) | Inspect payload, retry, add it as a lead |
| `IGNORED` | Confirmed non-sales. **Built 2026-12-16 (`ADR-109`)** as *Delete* on the email review list | Close |

| ID | Rule |
|---|---|
| INT-R-33 | Every received item appears in one of these states; nothing is silently dropped. |
| INT-R-34 | `FAILED` and `NEEDS_REVIEW` are worklists, not logs — they have counts, owners and ageing. |
| INT-R-35 | A retry re-runs ingestion against the **stored payload**, not by asking the provider again. |
| INT-R-36 | The dashboard reports `NEEDS_REVIEW` count per connector, so an adapter that half-works is visible. |

## 7. Reliability

| Scenario | Behaviour |
|---|---|
| Duplicate webhook | Idempotent on external reference — one lead |
| Provider down | Polling resumes; gap reportable, nothing lost |
| Invalid payload | `FAILED` with the payload retained |
| Expired credential | Connector → `REQUIRES_ATTENTION`; a clear message, not a generic 401 in a log |
| Simultaneous matching of the same customer | Unique contact value and a transaction decide; the loser re-reads |
| Failed notification | Retried; the lead exists regardless |
| Partial bulk operation | Each item reports success or failure individually |

| ID | Rule |
|---|---|
| INT-R-37 | Ingestion is **eventually consistent by design** and never transactional with the provider. A lead either exists or is queued; it is never half-created. |
| INT-R-38 | An integration failure is **never silent**. The dashboard shows it, the count is non-zero, and `last_successful_at` ages. |
| INT-R-39 | Logs record identifiers and outcomes, never bodies, credentials or unnecessary personal data (`AGENTS.md` §6.7). |

## 8. What this module does not do

| Excluded | Why |
|---|---|
| Sending leads back to the provider | Not requested; listings push is a separate adapter concern |
| Provider-specific business rules in CRM | `INT-R-1` forbids it |
| Building adapters before the provider API is confirmed | `INT-R-6` |
| A second customer or lead model | Forbidden by the brief and by `ADR-056` |

## 8a. Build now versus blocked (confirmed 2026-12-07)

The client's instruction is to proceed with everything that does not depend on an unconfirmed external
provider, and to keep live integrations clearly marked as blocked.

| Safe to build now | Blocked on the provider |
|---|---|
| Generic connector framework and gateway | Any live AutoTrader adapter |
| Connector settings UI and credential storage | Any live CarGurus adapter |
| Mock and test connectors | Any live AA Cars adapter |
| Email ingestion abstraction and parsing against test data | Any live Cazoo adapter |
| Field mapping and normalisation | Live `sales@cargem.co.uk` mailbox connection |
| Import logging, retry, error states | Provider licensing and rate-limit behaviour |
| Lead normalisation, customer matching, vehicle matching | — |
| CRM distribution, board configuration, role access | — |

| ID | Rule |
|---|---|
| INT-R-40 | A **mock connector** is a first-class connector type: it exercises the whole pipeline with test data and appears in the dashboard exactly as a real one does. |
| INT-R-41 | A live provider connector stays **disabled** until its readiness checklist is complete; the UI states why it is disabled rather than simply greying out. |
| INT-R-42 | Mock and live connectors share the same ingestion path, so a pipeline proven with a mock is the pipeline that runs live. |
| INT-R-43 | The email connector is written against an **abstraction**, not against one provider's API, so choosing Microsoft 365 or Google Workspace later is a configuration and adapter change, not a CRM change. |

**`INT-R-40` is what makes the deferred providers cheap.** Without a mock connector, six weeks of framework work
would be unverifiable until a marketplace grant arrived, and every defect would surface on the day of the first
real lead. A mock connector lets the whole path — normalise, match, route, notify, log — be built and proven now.

**`INT-R-43` is the same idea for email.** The decision explicitly warns against assuming Microsoft 365. Writing
the parser and the attachment handling against an internal interface means the provider banner is a detail of
one adapter, not a dependency of lead ingestion.

## 8b. Provider readiness checklist

One per provider, all outstanding. **No adapter is enabled until every line is confirmed.**

### AutoTrader

| # | Item | Status |
|---|---|---|
| 1 | Official API documentation obtained | ☑ 2026-12-21 (developers.autotrader.co.uk; Deal Sync, Stock, Messages read) |
| 2 | Authentication method and credential type confirmed | ☑ 2026-12-21 (key and secret for a 15-minute bearer token; proven against the sandbox) |
| 3 | Lead/enquiry data availability confirmed | ☑ 2026-12-21 (deal: name, email, phone, reservation, price, appointment, buying signals; no postcode) |
| 4 | Licensing and commercial access agreed | ☐ |
| 5 | Sandbox or test environment available | ☑ 2026-12-21 (api-sandbox.autotrader.co.uk, credentials in `.env`) |
| 6 | Rate limits and polling/webhook model documented | ◐ polling built; webhook (HMAC) documented, not built; rate limits unstated, 429 backs off |
| 7 | Field mapping agreed and reviewed | ☐ |
| 8 | Adapter built and proven against a mock, then the sandbox | ◐ 2026-12-21: proven against a fake Autotrader (tests) and authenticated against the sandbox; no sandbox deal yet |
| 9 | Go-live approved and connector enabled | ☐ |

### CarGurus

Same nine items. ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐

### AA Cars

Same nine items. ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐

### Cazoo

Same nine items. ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐ ☐

### Cargem website

| # | Item | Status |
|---|---|---|
| 1 | The form exists today, and who owns it | ☐ |
| 2 | Submission contract agreed (fields, format, endpoint) | ☐ |
| 3 | Spam and abuse protection agreed | ☐ |
| 4 | Adapter built and proven against a mock | ☐ |

**This one is not blocked by a third party**, so it is the first genuinely live connector available — a useful
proof of the whole pipeline before any marketplace grant arrives.

### `sales@cargem.co.uk`

This mailbox is the intake for **seven named sources** (`ADR-091`), so its checklist now includes per-source
format proof, not only the mailbox connection.

| # | Item | Status |
|---|---|---|
| 1 | Mailbox provider identified | ☑ Microsoft 365 (`INT-R-19`, confirmed 2026-12-10) |
| 2 | Authentication method confirmed (OAuth application vs app password vs other) | ☑ 2026-12-15 15:46: the client created the app and supplied its values (`ADR-102`). Proposed earlier the same day: Entra app registration, client-credentials, `Mail.Read` scoped to `sales@cargem.co.uk` by Exchange RBAC for Applications (the successor to Application Access Policies), never granted tenant-wide |
| 3 | Permissions granted to read the mailbox | ◐ Granted by the client; the scope to `sales@cargem.co.uk` alone is to be confirmed with `Test-ServicePrincipalAuthorization` (`docs/engineering/M365_MAILBOX_SETUP.md` §3) |
| 4 | **Source-resolution rules agreed** — sender/envelope → source, for all seven sources | ☐ |
| 5 | **One real sample message per source** received and stored as a test fixture | ◐ 2026-12-15: six of seven sources received (AA missing); formats in `docs/legacy/reference/LEAD_EMAIL_FORMATS_2026-12-15.md`; anonymised fixtures still to make |
| 6 | Extraction rules agreed for structured and free-text enquiries | ☐ |
| 7 | Attachment handling and retention agreed | ☐ |
| 8 | Adapter built and proven against test messages | ☑ 2026-12-15: `GraphMailbox` and `MailboxReader`, tested against a fake Graph (`GraphMailboxTest`, `MailboxReaderTest`) |
| 9 | Live polling enabled and monitored | ◐ 2026-12-15: every 10 minutes where the four values are set; monitored on the Email intake page (`EP-MAIL-005`); see the journal for the first live check |

## 9. Open questions

| ID | Question | Blocks |
|---|---|---|
| `OD-INT-1` | **Answered 2026-12-07: not confirmed, and deliberately not assumed.** Build the generic framework and mock adapters; keep live marketplaces disabled until each provider's documentation, credentials and licensing are obtained. See the readiness checklists below. |
| `OD-INT-2` | **Answered 2026-12-07: provider unconfirmed.** Do not assume Microsoft 365. Build a configurable email connector supporting Microsoft 365, Google Workspace or another provider without changing the core ingestion architecture; enable live mailbox access only after the hosting provider and permissions are confirmed. |
| `OD-INT-3` | Does the website have a form today, and who owns it? | The web adapter |
| `OD-INT-4` | What is the retry policy — how many attempts, over what window? **Answered for the mailbox 2026-12-31 (`ADR-168`):** at every check, until three tries have counted; then a person. Open for marketplaces | `INT-R-32`, `INT-R-53` |
| `OD-INT-5` | Should a `NEEDS_REVIEW` lead notify anyone, or only appear in the worklist? | Routing |
| `OD-INT-6` | Is there a provider sandbox for testing, or only production credentials? | Test approach |
