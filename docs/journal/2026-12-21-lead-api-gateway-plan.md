# 2026-12-21 — Lead API gateway: plan for approval (no code yet)

> **Status (§9.1):** **Specified as a proposal only.** Nothing is designed-and-accepted, implemented or tested.
> Waiting on the owner's approval of §8 before any code. Not committed or pushed.
> **Owner of this task:** this thread. **Not in scope:** the AA Cars email parser (separate thread).

---

## 1. Requested

The owner (21 Dec, 09:34) asked for an API gateway that:

1. **Pulls** Autotrader deals into the CRM as leads (Autotrader's emails lack customer details).
2. **Receives** leads pushed by CarGurus (their "Standard CRM Template", ADF XML).
3. Lets a **future provider** be added easily.
4. Gives providers a **sandbox** to test before going live.
5. Is designed with cyber security first, and is **kept separate from the existing email lead intake**.
6. Plus: report feasibility of fetching deals from Autotrader and what to request from Autotrader's
   Integration Management team.

## 2. Inspected (§1a) — what already exists

| Found | Classification | Where |
|---|---|---|
| Gateway principle: one gateway, one adapter per provider, one ingestion service | **Designed** (accepted) | `ADR-069` |
| Email-first; "Auto Trader API is an optimisation; API + email copy of the same enquiry = one lead" | **Designed** (accepted) | `ADR-091` §4 |
| Partner push API `POST /api/v1/integration/leads` (JSON, API keys `cgk_live_`/`cgk_test_`, sandbox flag, idempotency) | **Partially implemented**: tables `V18`, key filter, service, 3 endpoints, unit tests. **Not built:** key issuance UI, sandbox reset, rate limiting, PostgreSQL integration tests | `M-LEAD-INTAKE-API.md`, `crm/internal/{intake,service,web,config}` |
| Stateless security chain for `/api/v1/integration/**`, CSRF off for that chain only | **Implemented** (approved in `ADR-092`) | `IntegrationApiSecurityConfig` |
| `integration_connectors` (types `API`, `WEBHOOK`, `EMAIL`, `WEB_FORM`; `credential_ref`; `config` JSONB; status) and `integration_ingestion` (raw payload archive, state) | **Implemented**, used by email intake only | `V22_8`, `integration/internal/domain` |
| `LeadCapturePort` — how another module hands CRM an enquiry | **Implemented** for email only (`captureEmail`) | `crm/api/LeadCapturePort.java` |
| Capabilities `integrations.view`, `integrations.manage` | **Implemented** | `SECURITY_DESIGN`, `EmailIntakeController` |
| Autotrader adapter, CarGurus adapter, webhook receiver, HMAC verification, outbound token client | **Absent** | — |

**Conclusion:** extend, do not duplicate. The gateway is a new **package** in the existing `integration`
module, reusing the connector and ingestion tables, the API-client/key tables, the sandbox flag and the CRM
capture rules. No new module, no new framework.

## 3. Feasibility: fetching Autotrader deals — **yes, feasible**

Read from developers.autotrader.co.uk on 21 Dec (pages render only in a browser):

- **Auth:** `POST /authenticate` (form `key`, `secret`) → `access_token`, 15-minute life; `Authorization: Bearer`.
  Sandbox `https://api-sandbox.autotrader.co.uk`, production `https://api.autotrader.co.uk`.
- **List deals:** `GET /deals?advertiserId=&from=&to=&page=&pageSize=&dealStatus=&sort=submittedDateDesc…`
- **Get deal:** `GET /deals/{dealId}?advertiserId=`
- **Deal notifications (webhook):** HTTP `PUT` to our HTTPS URL, types `DEAL_CREATE`, `DEAL_UPDATE`,
  `DEAL_DELETE`; signed with HMAC SHA-256 in header `autotrader-signature` (`t`, `v1`) over `{t}.{raw body}`
  with a 40-character shared secret. We must answer within 5 s (200/202/400/401/422) or they retry.
- **Messages:** `GET /messages/{messagesId}` (the deal carries `messages.id`); also create/update messages.
- **Part exchange, finance application, calls, delivery:** separate `GET` endpoints by the ids in the deal.
- **Update deal:** `PATCH /deals/{dealId}` (complete / cancel with reason, reserve).

**What a deal gives us** that the email does not reliably: consumer first/last name, **email, phone**, consumer
type (private / sole trader / trading name), deal status (consumer and advertiser), reservation and fee,
price, appointment request (in person / video, preferred time), buying signals (intent score, preferences),
and links to part-exchange, finance and the message thread.

**What a deal does not give us:** customer **postcode/address** (not in the consumer object), and the vehicle
only as Autotrader's `stockId` — the registration, make and model need `GET /stock/{stockId}` (the Stock Sync
capability, which Autotrader has assigned us).

## 4. Proposed design

### 4.1 Shape

```
                     ┌──────────── integration module ─────────────┐
 Autotrader ◄─poll── │ AutotraderDealAdapter   (PULL + NOTIFY)      │
 Autotrader ─PUT───► │   /api/v1/gateway/autotrader/notifications   │
 CarGurus   ─POST──► │ CarGurusAdfAdapter      (PUSH, ADF XML)      │──► integration_ingestion (raw, always first)
 any partner ─POST─► │ existing JSON API /api/v1/integration/leads  │──► normalised enquiry
                     │ Gateway core: auth, limits, replay, audit,   │──► CRM LeadCapturePort.captureApi(…)
                     │ sandbox, connector status, retries           │       (same capture + duplicate rules)
                     └──────────────────────────────────────────────┘
 Email intake (sales@) — untouched; its own package, screen and parsers.
```

**Adapter contract** (`integration.internal.gateway`): every adapter declares its `code`, its mode (`PULL`,
`PUSH`, `NOTIFY`), how it **authenticates** a request (or obtains a token), and how it **maps** a provider
payload to one `NormalisedEnquiry` (customer, vehicle, message, provider extras, `externalRef`). It does
nothing else. The core owns idempotency, matching, sandbox, audit, rate limits and failure handling once
(`ADR-069`). A new provider = one adapter class + one connector row + its secrets in `.env`.

### 4.2 "Separate from email intake" — how I read it

Separate **code, connectors, screen and source channel** (`API`), and no change to the email parsers. But both
still finish in the **same CRM capture rules**, because `ADR-091` §4 requires that an Autotrader deal and the
Autotrader email about the same enquiry give **one lead**, not two. (Decision D1 below.)

### 4.3 Autotrader adapter

1. **Token client:** cache the 15-minute token; renew on expiry or a `401`; never log it.
2. **Phase A — polling (works today, no public URL needed):** every 5 minutes `GET /deals?advertiserId&from=`
   (paged, `sort=submittedDateDesc`), for each new `dealId` fetch the deal, the stock item (registration,
   make, model, price) and the first messages, and capture. `dealId` is the idempotency key, so a re-poll never
   duplicates. Back off with jitter on `429`/`5xx` as Autotrader asks.
3. **Phase B — webhook (needs the server on a public HTTPS address):** `PUT /api/v1/gateway/autotrader/notifications`
   verifies the HMAC on the raw bytes, rejects a timestamp older than 5 minutes, stores the raw notification and
   answers `200` at once; processing runs after commit. Polling stays on as a nightly reconciliation.
4. **Deal updates** (`DEAL_UPDATE`): recorded on the lead's history (e.g. "customer cancelled — Not
   Interested", "reserved, £99 held"); **never** moves a stage on its own (D2).
5. **Site mapping:** each Autotrader `advertiserId` maps to one Cargem site in the connector's config (sites
   are data, `ADR-046`). An unknown `advertiserId` is refused (`422`), never guessed.
6. **Not in this phase:** writing back to Autotrader (send messages, mark deals complete/cancelled, response
   metrics). Autotrader may require these for go-live (see §6); they become Phase E once we have the checks.

### 4.4 CarGurus adapter

- `POST /api/v1/gateway/cargurus/leads`, body ADF XML (accept `text/xml`, `application/xml` and their literal
  `txt/xml`). Reply `200` with `<error>0</error><message>success</message>`; failures reply non-200 with
  `<error>1</error>` and a short reason, never internals.
- Map: `leadprovider/id` → externalRef (unique, so a resend never duplicates); `customer/*` → name, email,
  phone, street, city, postcode, comment; `vehicle/vid` (VIN or VRM), year, make, model, trim, stock number;
  `dealer/crmdealerid` → Cargem site (we give CarGurus one id per site).
- **XML hardened:** DTDs and external entities off (XXE), entity expansion off, 64 KB cap, strict well-formed.
  Their PDF sample has typographic quotes and a broken `<.id>` tag, so the real format is confirmed from their
  **test leads**, not the PDF.
- **Their auth is weak** (a static username and password in headers `Username`/`Password`, or `authtoken`).
  Compensations: a long random credential we generate, stored only as a hash, constant-time compare, TLS only,
  **IP allow-list of CarGurus' addresses**, rate limit, and audit. We ask CarGurus whether they can sign
  requests (HMAC) or use standard Basic auth instead.
- CarGurus recommends keeping their email leads on during testing; the duplicate rule then folds the email copy
  into the API lead (D3).

### 4.5 Sandbox

- **Inbound (for providers):** separate sandbox credentials and URLs (`/api/v1/gateway/sandbox/cargurus/leads`;
  JSON partners keep `cgk_test_` keys). The **credential decides** the environment; a sandbox credential on the
  live URL, or the reverse, is refused. Sandbox leads carry `sandbox = true` (column exists): never on the board,
  reports, routing, notifications or outbound email (`LI-R-23/24`).
- **Sandbox console** (admin page): per provider, the last test requests with the parse result and field
  mapping, "send a sample", and **reset** (built from the spec'd `LI-R-25`). This is what we point CarGurus at.
- **Outbound (us testing Autotrader):** the connector's `environment` (`sandbox`/`production`) selects
  Autotrader's base URL; sandbox deals land as sandbox leads. Going live is a connector setting changed by an
  administrator, audited.

### 4.6 Security

| Concern | Control |
|---|---|
| Authentication per provider | Autotrader: HMAC SHA-256 on the raw body + 5-minute timestamp window. CarGurus: hashed static credential + IP allow-list. JSON partners: existing hashed API keys, plus optional HMAC signing with the same scheme as Autotrader (recommended for any new partner). |
| Secrets server-side | Autotrader key/secret, webhook secret and CarGurus credentials live only in `.env` (env vars, `AGENTS` §6.7), referenced by `credential_ref`; never in the database, logs, audit, responses, chat or git. `.env` is already git-ignored. |
| Replay | Timestamp window; each notification `(id, time)` stored once and an older `time` for a deal is ignored (Autotrader's ordering rule); `externalRef` unique per connector; existing `Idempotency-Key`. |
| Rate limits | Per connector and per IP, `429` + `Retry-After`; repeated `401`s from one IP throttled and audited (`LI-R-17…21`, not built yet — built here). Outbound: obey Autotrader's `429` with backoff. |
| Input safety | Body caps (64 KB XML, 256 KB JSON), content-type allow-list, hardened XML, strict JSON, field length limits, phone/email normalised. |
| Isolation | Stateless chain for `/api/v1/gateway/**` (no cookies, CSRF n/a — same reasoning as `ADR-092`); dealership from the connector, never the request; isolation test per endpoint. |
| IP allow-listing | Per connector, enforced in the app and optionally in Caddy. CarGurus: their IPs. Autotrader publishes no IP list ("allow autotrader.co.uk") — HMAC is the control; we ask them for ranges. |
| Audit | Every authentication attempt and outcome, connector changes, environment switches, sandbox resets; ids only, no names/phones/emails, no secrets, no bodies. Raw payloads only in `integration_ingestion`, retention per `Q-067`. |
| Outbound | TLS verified, connect/read timeouts, token cached, connector marked failing after repeated errors and shown to admins. |
| Default off | Each connector ships `DISABLED`; one switch per provider; a kill switch stops traffic at once. |
| Access | Gateway screens use the existing `integrations.view` / `integrations.manage`; no new capability. |

### 4.7 Data changes (all additive)

- One migration: `api_clients` gains `connector_id` and `auth_scheme` (`API_KEY`, `HEADER_CREDENTIALS`, `HMAC`)
  so CarGurus' credential reuses the hashed-key tables; a unique index on `integration_ingestion
  (connector_id, external_ref)` for replay; connector rows for `AUTOTRADER_DEALS` and `CARGURUS_ADF`.
- `LeadCapturePort` gains `captureApi(ApiEnquiry)` beside `captureEmail` — same capture rules, plus the extra
  fields (consumer type, appointment request, reservation, part-exchange/finance flags) shown on the lead.
- Poll cursor and advertiser→site map live in `integration_connectors.config`.

## 5. Delivery phases

| Phase | Scope | Can start | Demo |
|---|---|---|---|
| G1 | Gateway core: adapter contract, connectors, secrets from `.env`, limiter, audit, sandbox flag, admin page (status, errors, sandbox console, reset) | On approval | Admin page in browser |
| G2 | Autotrader polling against **their sandbox**: deals → leads with phone, email, vehicle | When the sandbox key/secret are in `.env` | Sandbox deal appears as a sandbox lead |
| G3 | CarGurus ADF endpoint + our sandbox; send CarGurus the sandbox URL and credential | On approval; live test needs a public HTTPS address | Sample ADF → sandbox lead |
| G4 | Autotrader webhook (HMAC) | Needs public HTTPS address + Autotrader registering our URL | Signed test notification |
| G5 | Finish JSON partner API: key issuance screen, integration tests | Any time | Key issued, push works |
| G6 | Autotrader write-back (messages, deal outcome, response metrics) if their Go Live checks require it | After we have the checks | — |

**Infrastructure blocker for G3/G4:** providers must reach us on a public HTTPS address. Polling (G2) does not
need one. This depends on the Windows server deployment / `OD-009`.

## 6. What to request from Autotrader Integration Management (integration.management@autotrader.co.uk)

1. **Sandbox API key and secret** — they arrive in an encrypted email (check spam). Your message had the Key,
   Secret and Advertiser ID fields blank.
2. **Our sandbox `advertiserId`** (a test dealer) and, for production, the **`advertiserId` of each Cargem
   site** on Autotrader; production also needs Hiltop Motors to **authorise** the integration for those
   advertisers.
3. **The Go Live checks** for Deal Sync, Message Updates, Response Metrics and Stock Sync (linked at the end of
   each capability introduction in their welcome email). We need them to know whether replying to messages,
   marking deals complete/cancelled and response metrics are **mandatory** for go-live.
4. **Deal notification subscription:** registering our webhook URL (sandbox, later production), the 40-character
   **notification shared secret**, and the notification rate.
5. **Numeric rate limits** for Deals, Stock and Messages, and their egress **IP ranges** for allow-listing, if
   they publish any.
6. **Whether we may use `POST /deals` in sandbox** to create our own test deals.
7. **Their policy on using AI in development** (sent in the Partner Team approval email) — we build with AI, so
   this must be checked before asking them for support.
8. **Stock Sync scope:** confirm we may use it read-only (to read the vehicle on a deal) and are not committing
   to publishing adverts through it.
9. Notify them of the **"Development Start"** milestone once you approve this plan (they lapse inactive projects).

**Credentials — please do not paste them in chat.** Put them in `C:\cargem-platform\.env` yourself:

```
AUTOTRADER_ENV=sandbox
AUTOTRADER_API_KEY=
AUTOTRADER_API_SECRET=
AUTOTRADER_ADVERTISER_IDS=
AUTOTRADER_WEBHOOK_SECRET=        # later, from the notification onboarding
```

## 7. To ask CarGurus

Their sending IP addresses; whether they can sign requests (HMAC) or use standard Basic auth; a real sample
ADF payload; how they send `dealer/crmdealerid` (we give one per site); and confirm they keep email leads on
during testing.

## 8. Decisions for the owner (approval needed before code)

| ID | Question | Recommendation |
|---|---|---|
| D1 | Separate code, screen and connectors from email intake, but the **same** lead-creation and duplicate rules, so an Autotrader deal and its email copy give one lead? | Yes (`ADR-091` §4) |
| D2 | Autotrader deal updates: note them on the lead only, or also move the lead's stage (e.g. consumer cancelled → Lost)? | Note only; staff decide |
| D3 | Keep CarGurus email leads on during testing? | Yes |
| D4 | Approve the security-policy items: a second stateless path `/api/v1/gateway/**`, HMAC and header-credential authentication, IP allow-lists (`AGENTS` §11.2) | Approve; recorded as the next ADR |
| D5 | Start with G1 + G2 (Autotrader polling in their sandbox) while the Autotrader items in §6 are requested | Yes |

## 9. Next step

On approval: write the ADR and the `M-LEAD-INTAKE-API` / `M-INTEGRATION` / `END_TO_END_FLOW` updates, then
build G1 and G2. Show the result in the browser; nothing is pushed without the owner's word.
