# 2026-12-21 — Lead API gateway: G1 core and G2 Autotrader sandbox polling

**Owner:** Claude (thread "Plan and build lead API gateway") · **Branch:** `feat/m1-phase4` · **Approval:** owner 09:50,
*"I approve decisions D1–D5 in section 8 so you can start on the gateway core and Autotrader sandbox polling"* of
[the plan](2026-12-21-lead-api-gateway-plan.md). Recorded as `ADR-132`.

## Goal

Build the gateway core (G1) and pull Autotrader deals from the sandbox as leads (G2), separate from the email intake
but through the same capture and duplicate rules.

## Inspected first (§1a)

`integration_connectors` / `integration_ingestion` (`V22_8`) and their entities; `MailboxReader` (scheduling, connector
principal, cursor in `config`), `GraphMailbox` (JDK HTTP client), `MailboxStatusService` and `EmailIntakeController`
(status, check now, permissions); `LeadCapturePort` / `EmailLeadCapture` / `LeadCaptureService`; `LeadIntakeService`
(partner API: never holds a known customer); sandbox exclusion already in `LeadRepository`, `ActivityService`,
`LeadConversationService`; `ck_lead_messages_channel`, `ck_integration_ingestion_outcome`. Autotrader developer portal:
authenticate, List deals (returns full deals; `from` is a submitted date), Get messages, List stock (no get-by-id; filter
`stockId`).

**Classification:** the connector and ingestion tables, capture rule, sandbox flag on leads and the `integrations.*`
capabilities **existed and were reused**; a provider adapter, polling, the API channel on ingestion and the gateway
screen were **absent** and are now built.

## Decisions

- `ADR-132` records D1–D5. Autotrader deal capture uses the **partner API rule** (never held as a known customer), not
  the automatic email rule of `ADR-111`; recorded in M-INTEGRATION §4b.
- Every version of a deal is archived (`key@lastUpdated`), so idempotency needs no mutable cursor and updates are seen
  within the look-back window (30 days by default; `from` filters on submitted date, so older deals' changes are missed
  until webhooks, G4).
- Scheduled fetching ships **off** (`AUTOTRADER_POLL_ENABLED=false`); Poll now works whenever configured.
- Customer messages and a deal summary are kept as a new message channel `PORTAL`, labelled **Marketplace**.
- `V22_34` was applied to the local database before the `UPDATED` outcome was needed; rather than edit it, the
  constraint change is `V22_35` (§6.6).

## Files changed

- Backend: `integration/internal/gateway/{LeadProvider, NormalisedEnquiry, LeadGateway, GatewayStatusService}.java`,
  `gateway/autotrader/{AutotraderSettings, AutotraderClient, AutotraderDealsProvider}.java`,
  `integration/api/GatewayDtos.java`, `integration/internal/web/GatewayController.java`; `IngestionItem` (channel,
  sandbox, `fromProvider`, `getExternalRef`), `IngestionItemRepository`, `EmailIngestionService` (email list and detail
  limited to channel EMAIL); `crm/api/LeadCapturePort` (`ApiEnquiry`, `captureApi`, `noteProviderUpdate`),
  `crm/internal/service/EmailLeadCapture`; `audit/api/AuditAction` (`GATEWAY_CONNECTOR_POLLED`);
  `V22_34__lead_gateway.sql`, `V22_35__gateway_update_outcome.sql`; `application.yml`.
- Tests: `AutotraderDealMappingTest` (unit), `LeadGatewayTest` + `FakeAutotrader` (integration),
  `src/test/resources/autotrader/*.json` (Autotrader's documented examples, names anonymised).
- Frontend: `routes/integrations/LeadGatewayPage.tsx`, `features/integrations/{api,types}.ts`, `app/App.tsx`,
  `components/layout/AppShell.tsx` (+ test), `components/ui/Icon.tsx` (plug), `features/crm/{types,inbox}.ts`,
  `LeadConversation.tsx` (Marketplace label), `styles/crm.css`, `generated/openapi.ts`, `e2e/lead-gateway.spec.ts`.
- Config: `docker/compose.yml`, `.env.example` (`AUTOTRADER_*`).
- Docs: `DECISIONS.md` (`ADR-132`), `API_SPECIFICATION.md` (`EP-GW-001…003`, +3; total 262 with `EP-LBC-025` committed alongside), `SECURITY_DESIGN.md` (audit
  catalogue), `ERD.md`, `UI_UX_SPECIFICATION.md`, `M-INTEGRATION.md` (§4b, Autotrader readiness), `END_TO_END_FLOW.md`
  (stage 19a-iv, v1.29), this entry, `SESSION_JOURNAL.md`, `CHANGELOG.md`, `HANDOFF.md`.

## Tested

- `./gradlew test --tests '*AutotraderDealMappingTest'`: 4/4. `./gradlew integrationTest --tests '*LeadGatewayTest'`:
  5/5 (deal → one sandbox lead with registration, Marketplace message and API touch; repeat fetch adds nothing; update
  noted, stage untouched; 429 backs off and recovers; no-contact deal held for review; EP-GW permissions, audit, no key
  or token in responses, not in the email list, another dealership sees nothing and cannot poll).
- Full backend run `./gradlew spotlessCheck test integrationTest securityTest`: unit 128/128, integration 167/167,
  security 104/104, all passing. After it, the controller methods were renamed (so the email intake keeps its
  OpenAPI operation id) and the gateway logs only exception class names; `LeadGatewayTest` re-run 5/5 after both.
- Frontend: `tsc --noEmit` clean, eslint clean on the changed files, vitest 37/37.
- Browser (automated, `E2E_GATEWAY_POLL=1 playwright test e2e/lead-gateway.spec.ts`): the menu item, the page, Poll now
  and axe (WCAG 2 A/AA) pass. **Against the real Autotrader sandbox** Poll now authenticated and listed deals for the
  advertiser: 0 deals in the last 30 days, no error (backend log, counts only). A second fetch with a 1,200-day
  look-back (local restart with `AUTOTRADER_LOOKBACK=P1200D`, then restored) also listed 0: the sandbox advertiser has
  no deals at all.
- The local backend had been started without `.env` this morning (by this thread's AA Cars rebuild), which blanked the
  Microsoft 365 settings; restarted with `--env-file .env` and checked by variable length only.

## Open questions and next step

- The sandbox advertiser has no deals yet, so mapping is proven against Autotrader's documented example only. **Ask
  Autotrader's Integration Management team** how to create test deals in the sandbox (or for a sandbox advertiser that
  has some), then Poll now and check the lead.
- Next phases, not started: G3 CarGurus ADF push, G4 Autotrader deal webhooks (`AUTOTRADER_WEBHOOK_SECRET` is already in
  `.env`), G5 partner key issuance screen, G6 write-back. Turning scheduled fetching on locally is one line in `.env`
  (`AUTOTRADER_POLL_ENABLED=true`).
- Nothing pushed (no instruction to push).

## Completion report (§9.2)

1. **Requested:** gateway core and Autotrader sandbox polling (approved D1–D5).
2. **Inspected:** listed above.
3. **Changed:** listed above; one local commit on `feat/m1-phase4`.
4. **Tested:** backend 128/167/104 passing, re-run with `--rerun-tasks` on the branch as committed (on top of the
   leads-by-date commit `4336211`, whose `LostLeadsTest` is included); `LeadGatewayTest` 5/5 after the last two edits; frontend tsc, eslint
   (`--max-warnings 0`), vitest 37/37; Playwright `lead-gateway.spec.ts` with a real sandbox Poll now; doc-lint passing.
5. **Incomplete:** no sandbox deal has been fetched (none exist); G3–G6 not started.
6. **Risks:** deal updates older than the look-back window are missed until webhooks (G4); Autotrader states no rate
   limits, so the 5-minute interval is a guess backed by exponential back-off.
7. **Approval:** going live (`AUTOTRADER_ENV=production`) and each later phase need the owner's go-ahead; nothing pushed.
8. **Status:** **Tested** (automated) and **Demonstrated** against a fake Autotrader and the sandbox sign-in; not
   demonstrated with a real sandbox deal.
