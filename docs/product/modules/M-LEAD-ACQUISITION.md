# Module: Lead Acquisition — Email and Provider APIs

> **Owner:** Product & Engineering
> **Status:** Requirements captured 2026-12-10. **The channel position is now known** (`ADR-091`): only Auto
> Trader exposes an API; the other six sources deliver by email. No Auto Trader API documentation has been
> supplied, so every API-level statement below is marked *to confirm*.
> **Decisions:** `ADR-069` (adapters behind one gateway), `ADR-088` (provider intelligence kept distinct),
> `ADR-091` (email-first acquisition)
> **Related:** [M-INTEGRATION](./M-INTEGRATION.md) · [M-CRM](./M-CRM.md) ·
> [M-CRM-ENGAGEMENT](./M-CRM-ENGAGEMENT.md) · [M-LEAD-LIFECYCLE](./M-LEAD-LIFECYCLE.md) ·
> [CRM gap analysis](../../engineering/CRM_GAP_ANALYSIS_2026-12-10.md)

---

## 1. What the client asked for

CARGEM must pull **real customer enquiries** from the advertising platforms — not generic "you have a deal"
notifications. The distinction matters: a notification tells a salesperson to go and look somewhere else; an
enquiry carries the customer, the car and the question.

> *"We want the actual inquiry details and customer information, rather than only generic deal notifications."*

**Channel position, confirmed 2026-12-10.** Only **Auto Trader** provides an API. **CarGurus, AA, Carwow, Cazoo,
eBay Motors Group and ClickDealer** (the Cargem website provider) send leads by **email** to
`sales@cargem.co.uk`; Auto Trader also sends an email copy. Email is therefore the **primary** acquisition
channel for this phase (`ADR-091`), and the connector detail lives in [M-INTEGRATION §4](./M-INTEGRATION.md).

| ID | Rule |
|---|---|
| ACQ-R-24 | **Source and channel are recorded separately.** One mailbox carries several sources, so "email" is a channel, not a source. |
| ACQ-R-25 | Auto Trader is **dual-channel**. One enquiry delivered by both API and email yields one lead; the second delivery is a recorded duplicate (`INT-R-35`). |
| ACQ-R-26 | For the six email-only sources, the evidence required before a parser is built is **a real message sample**, not API documentation (`Q-065`). |

---

## 2. Fact versus assumption — read this before designing

| The client demonstrated | What it proves | What it does **not** prove |
|---|---|---|
| Enquiry rows in the Auto Trader Sales Hub | Enquiries exist as records with customers and vehicles | That the **API** exposes them, or the same fields |
| A message body in the Sales Hub | The body is stored by the provider | That the API returns it, or that a message id can be exchanged for it |
| Buying-signal badges and an intent score | The provider computes intelligence | That the score is exposed, or how it is calculated |
| Advert view and search-appearance metrics | The provider measures adverts | That the metrics share the lead endpoint |
| A central tracking number | Calls route through the provider | That caller identity is returned to us |

**Rule ACQ-R-1.** A field the client saw in a provider's web interface is recorded as *desired*, not as
*available*. The adapter is written against confirmed documentation only (`INT-R-6`, `FR-INT-004`).

This is why the module is specified in two columns throughout: **wanted** and **confirmed**.

---

## 3. Auto Trader

### 3.1 "Deal" is not "lead" — do not conflate them

The Sales Hub talks about **deals**. CARGEM models **leads**, and a deal is a later, different object
(`ADR-071`; a lead converts to a deal through an explicit command). A provider "deal" may carry a status, a
salesperson and a history that CARGEM does not own.

| Provider concept | CARGEM concept | Handling |
|---|---|---|
| Enquiry / lead | `leads` row | One per enquiry, keyed on the provider reference |
| Deal (Sales Hub) | **Not** `sales` | Stored as provider metadata only until converted; never auto-creates a deal |
| Advert / vehicle listing | Vehicle + advert reference | Matched to inventory by VRM/reference; never creates a vehicle |

**ACQ-R-2.** A provider "deal" is never mapped onto CARGEM's `sales` entity. The words overlap; the objects do
not.

### 3.2 Desired lead fields

Grouped by what they are for. Every row is *wanted*; confirmation is per provider (`Q-027`).

| Group | Field | Why |
|---|---|---|
| Identity | External lead/deal ID | Idempotency key |
| | External customer ID | Cross-lead customer linking |
| | Customer name | Profile |
| | Customer email | Matching, communication |
| | Customer phone | Matching, call identification |
| | Customer postcode | Matching, journey analysis (CarGurus explicitly) |
| Vehicle | VRM (VRN) | Inventory match |
| | Make, model | Match when VRM is absent |
| | Vehicle reference / advert reference | Match when VRM is absent |
| Enquiry | Inquiry type | e.g. enquiry, finance, reservation, part-exchange |
| | Inquiry source / channel | Online message, WhatsApp, telephone, finance, reservation |
| | Message body | **The actual question** — see §3.3 |
| | Message ID | Dedupe, retrieval |
| | Creation date, last updated | Ordering, SLA |
| Commercial | Reservation information | Deposit and hold state |
| | Finance inquiry details | Finance journey |
| | Part-exchange information | Deal stack |
| Intelligence | Buying signals, intent score | See §4 |
| | Customer search preferences | Matching and re-engagement |

**ACQ-R-3.** A field that is absent from the provider response is **stored as absent** and shown as unknown. It
is never filled with a guess, a default or a value from another lead.

### 3.3 The message body — API or email

A message ID is not a message. The client asked for the customer's words. Confirmed 2026-12-10 that an API
**can** supply the body, and refined 2026-12-11 (`Q-028`): where the **email** carries the message, the email
body supplies it, and it is scraped into the **initial conversation** field so it also appears in the activity
list. The two sources are complementary, not alternatives to choose between.

| Possibility | Consequence for the build |
|---|---|
| The list endpoint returns the body | Simplest: store on ingest |
| A body endpoint exists per message | One extra adapter call per lead; cache the body |
| The API returns a truncated preview | Store the preview **and** say it is truncated |
| Bodies are permissioned or subscription-gated | Record the limitation; a human opens the Sales Hub |

**ACQ-R-4.** The body is **ingested, not referenced**, from the API where one exists and from the **email body**
otherwise. The adapter records how it was obtained, and the ingestion record distinguishes `FULL` and
`TRUNCATED`; `UNAVAILABLE` is an **error condition to investigate**, not an expected state.

**ACQ-R-5.** If a particular message still returns no body — a permission gap, a provider fault, a deleted
conversation — the lead is still created with the other confirmed fields and the message marked `UNAVAILABLE`.
A lead is never discarded because one field is missing (`FR-INT-011`), and a salesperson must never be shown an
empty message without being told it is missing rather than empty.

### 3.4 Telephone enquiries and tracking numbers

The provider may present calls on dynamically allocated **tracking numbers**. A tracking number identifies the
advert, not necessarily the caller.

**ACQ-R-6.** A telephone lead exposes **only the telephone number** (answered 2026-12-11, `Q-029`, superseding
the earlier "retrieve both" answer). The number is the identifier from which the customer profile is created; the
tracking number identifies the advert, not the caller. Caller details are not invented from the number.

**ACQ-R-7.** Where only a number is known, the lead is still created and flagged **unidentified**. A salesperson
completes the customer by searching CARGEM or by asking the caller — the manual path is first-class, not an
error state.

**ACQ-R-8.** The telephone integration for **incoming calls to the dealership** is a separate capability with a
separate provider dependency (`M-CRM-ENGAGEMENT` §5); a tracking number does not solve it.

### 3.5 Channels to capture

Online message · WhatsApp · telephone · finance enquiry · reservation request · other provider types.

**ACQ-R-9.** The provider's channel value is stored **verbatim** alongside a normalised CARGEM channel
(`lead_messages.channel`). A provider renaming a channel must not break reporting.

**ACQ-R-10.** WhatsApp contact from a provider is *not* the same as CARGEM's own WhatsApp channel: the first is
a message relayed by the marketplace, the second is our own messaging adapter (`OD-CRM-5`). They share a
normalised enum, not a provider account.

---

## 4. Buying signals and intent

The client demonstrated badges and a score (an example of **85**). The purpose is to help a salesperson judge
where a customer is in their journey.

| Signal | Meaning (client's description) |
|---|---|
| High intent | Provider's own classification |
| Local or distant | Distance from the dealership |
| Vehicle saved / favourited | Active interest in a specific car |
| Retailer page visited | Interest in the dealership, not just one car |
| Multiple advert views | Researching |
| Specific make/model search | Narrowing a preference |
| Multiple type searches | Comparing body types |
| Search preferences | Stored criteria |
| Re-engagement | Returning after a gap |

**ACQ-R-11.** The provider's score, classification, retrieval timestamp and the lead it belongs to are stored
**as provider data**. They are never presented as CARGEM's own assessment.

**ACQ-R-12.** Provider intelligence and CARGEM's advisory AI score (`CRM-R-44`, `ADR-054`) are **separate
fields with separate labels**. They must never be averaged, merged or used to overwrite one another
(`ADR-088`).

**ACQ-R-13.** No threshold is invented. The client's "85" is an example of a provider value, not a CARGEM rule
for what counts as hot.

**ACQ-R-14.** Only signals the API confirms are ingested; the rest are recorded as unsupported in the provider
capability sheet.

---

## 5. Advert performance (secondary)

The client showed search appearance, advert views, performance versus expected, and lead counts by channel.

**ACQ-R-15.** Advert performance is a **separate read** from lead ingestion, attached to the vehicle. It is
priority 5 (`CRM_GAP_ANALYSIS` §7) and must not delay lead acquisition.

**ACQ-R-16.** Metrics are stored with the period they describe and the timestamp they were retrieved. A metric
without a period is meaningless.

**ACQ-R-17.** Where a metric is unavailable through the API, the screen says so; it does not show zero.

The business use case worth keeping: *a car with above-average views and few enquiries has a poorly converting
advert* — that is a report over stored metrics, not a new integration.

---

## 6. CarGurus — a separate provider, not a copy

The client named: name, email, phone, **postcode**, vehicle, enquiry details, source and lead date.

**ACQ-R-18.** CarGurus has its own adapter and its own capability sheet. Nothing is assumed common with Auto
Trader — not the authentication, not the field names, not the polling model (`INT-R-5`, `FR-INT-004`).

**ACQ-R-19.** Postcode, where supplied, is stored as contact data. It may support cross-platform journey
analysis **only** where lawful and within the customer's expectations (`ENG-R-20`).

---

## 7. Attribution across platforms

A customer may visit several marketplaces before buying.

| Concept | Rule |
|---|---|
| **First known source** | Set once, on the earliest lead for the customer; never overwritten (`FR-INT-018`) |
| **Lead source** | The source of this enquiry |
| **Latest enquiry source** | The most recent lead's source |
| **Interaction source** | Per message or call |

**ACQ-R-20.** The customer's whole journey is **never** attributed to the latest enquiry. Reporting must be
able to answer "where did we first hear about them" and "what brought them back" separately.

**ACQ-R-21.** Source attribution is data, not logic: adding a marketplace is a `lead_sources` row and an
adapter, not a code change in reporting.

---

## 8. Ingestion contract (inherits M-INTEGRATION)

| Concern | Rule |
|---|---|
| Idempotency | Unique `(tenant, connector, external_ref)` (`INT-R-27`) |
| Duplicate vs repeat enquiry | Same external reference = duplicate; same customer, new reference = new lead (`INT-R-28`) |
| Raw payload | Stored before parsing, so a mapping fix is replayable (`INT-R-29`) |
| Retry | Failed items queued with payload, retryable, visible (`INT-R-32`); attempt count and backoff are `OD-INT-4` |
| States | `RECEIVED`, `IMPORTED`, `DUPLICATE`, `NEEDS_REVIEW`, `FAILED`, `IGNORED` (`FR-INT-020`) |
| Polling vs webhook | Provider-specific; a webhook-only provider needs an inbound endpoint and signature verification, **neither of which exists yet** (`ACQ-R-22`) |
| Credentials | Reference only, never returned, presence-only display (`INT-R-14…18`) |

**ACQ-R-22.** Inbound webhooks are **unspecified**. If a provider offers only webhooks, an authenticated,
replay-protected receiver must be designed and approved before that adapter is built. This is a gap, not a
detail.

---

## 9. Provider capability sheet (the thing to fill in first)

One sheet per provider, completed **before** the adapter is written. Until it is complete, the connector stays
disabled (`FR-INT-022`).

| Item | Auto Trader (API) | Email-only sources |
|---|---|---|
| API documentation obtained | ☐ | n/a |
| **Real message sample(s) obtained** | ☐ (email copy) | ☐ — one per source (`Q-065`) |
| **Source-resolution rule agreed** (sender/envelope → source) | ☐ | ☐ |
| **Parser fixture captured** from the sample | ☐ | ☐ |
| Authentication method and scope | ☐ | n/a |
| Lead list endpoint / payload | ☐ | n/a |
| **Message body availability** | ✅ confirmed 2026-12-10 (`Q-028`) — mechanism per docs | ✅ the body is the message |
| Enquiry channel values | ☐ | ☐ |
| Telephone: tracking number **and** caller details | ✅ direction confirmed (`Q-029`) — fields per docs | ☐ |
| Finance, reservation, part-exchange data | ☐ | ☐ |
| Buying signals exposed | ☐ | n/a — provider email carries none |
| Advert metrics endpoints | ☐ | n/a |
| Historical access window | ☐ | n/a — forward-only from the mailbox |
| Rate limits and polling/webhook model | ☐ | n/a — governed by mailbox polling |
| Licensing and commercial terms | ☐ | ☐ |
| Sandbox availability | ☐ | n/a |
| Field mapping agreed | ☐ | ☐ |
| Adapter proven against mock, then sandbox | ☐ | ☐ — proven against the stored fixtures |

**ACQ-R-23.** The sheet is evidence. An unchecked line means "unknown", and unknown means **not built**.

---

## 10. Open questions

Each is tracked with category and owner in the [clarification register](../../engineering/CLARIFICATION_REGISTER.md).

| ID | Question |
|---|---|
| `Q-026` | Is an Auto Trader "deal" the same object as a CARGEM lead? |
| `Q-027` | Which of the desired fields does each provider actually return? |
| `Q-028` | Can the message body be retrieved, and by which mechanism? |
| `Q-029` | Do telephone enquiries expose customer details, or only a tracking number? |
| `Q-030` | Which endpoints expose buying signals, and is the score available? |
| `Q-031` | Are advert metrics on a separate endpoint, and what period do they cover? |
| `Q-032` | How much history is available on first connection? |
| `Q-033` | Does either provider support webhooks, and with what signature scheme? |
| `Q-063` | Which mailbox provider and authentication serves `sales@cargem.co.uk`? |
| `Q-064` | Do we read the live shared inbox, or a dedicated address fed by forwarding? |
| `Q-065` | Can the client supply one real message per source, including attachments? |
| `Q-066` | For Auto Trader, API only, email only, or both with dedupe? |
| `Q-067` | How long are raw sales emails retained, and on what lawful basis? |
| `Q-068` | Who triages the `NEEDS_REVIEW` queue, and within what time? |
