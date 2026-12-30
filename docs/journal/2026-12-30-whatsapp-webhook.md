# Session 2026-12-30 — WhatsApp, phase 2: the connection to Meta

> **Goal:** Meta can reach Cargem, only Meta is believed, and nothing it sends is lost.
> **Status:** tested on the branch `feature-whatsapp` (from `909b998`). Not pushed, not deployed, not yet connected to Meta.

## 1. Requested

The user, 16:02: *"Yes i agree with all the 12 questions"*, to the plan of the same day. The plan and the branch came first at the user's
word; each phase ends with something to try, and the next one starts after their yes.

## 2. Inspected first (`AGENTS.md` §1a)

`SecurityConfig` (one chain, CSRF everywhere), the lead API gateway (`ADR-132`: connector principal, settings from the environment,
status page), `integration_connectors`, and Meta's documentation on verification, signatures and retries.

## 3. Changed

- `V22_70`: `whatsapp_webhook_events`. Additive.
- `platform/config/SecurityConfig`: a chain of its own for `/api/v1/webhooks/whatsapp` (`ADR-160`). The ordinary chain is untouched.
- `integration`: `WhatsAppSettings`, `WhatsAppSignature`, `WhatsAppWebhookService`, two controllers, one entity and repository, `WhatsAppDtos`.
- Settings in `application.yml`, `docker/compose.yml`, `.env.example`, `server.env.template`. Off by default.
- Front end: **WhatsApp** under Administration, `WhatsAppPage`, client regenerated.
- Docs: `ADR-160`, `OD-INT-7`, `AGENTS` §6.1 and §6.7, `SECURITY_DESIGN`, `API_SPECIFICATION` (281 to 284), `ERD`, `UI_UX_SPECIFICATION`,
  `M-INTEGRATION`, [WHATSAPP_SETUP](../engineering/WHATSAPP_SETUP.md).

## 4. Tested

- `gradle spotlessCheck test integrationTest securityTest`: all 540 passed, ten of them new.
- `vitest` 205 in 27 files (five new), `eslint`, `tsc`, `vite build`, `doc-lint`.
- Browser: `lead-gateway`, `lead-workspace`, `phone` (8 tests). Axe finds nothing on the new page itself, desk and phone.
- By hand on a throwaway database: the address check, a signed call, the same call again (one row), a forged one (403).

## 5. To know

- Not tried with Meta itself: that needs the code on the server, so the user's word to push.
- Saved calls are not handled yet, so nothing appears on a lead.
- `vehicle-identity-29dec` holds `V22_50` to `V22_60`: renumber above `V22_70` if WhatsApp goes live first.

## 6. Next step

The user's word to push, then [WHATSAPP_SETUP](../engineering/WHATSAPP_SETUP.md). Phase 3 (messages on customers and leads) after their yes.
