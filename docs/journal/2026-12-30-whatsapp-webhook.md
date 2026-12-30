# Session 2026-12-30 — WhatsApp, phase 2: the connection to Meta

> **Goal:** Meta can reach Cargem, only Meta is believed, and nothing it sends is lost.
> **Status:** tested on the branch `feature-whatsapp` (from `909b998`). Pushed to `CRM` and `main` at the user's yes
> (16:24), live on the server, its address checked by Meta (16:44).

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

- **On the server.** `5c9b65b` on both branches of both repositories; GitHub's three checks passed at 16:31. Meta's address check and the
  subscription to *messages* are proven by the user's picture of 16:44. That a signed call from Meta is accepted is not: the *Test* in Meta
  is not confirmed.
- **The number** `+447481604200` is in use in the WhatsApp Business app and keeps its chats (user, 16:53). Meta's documentation was read the same
  evening: using it in both places is open only to an app that is a Tech Provider. Choices in
  [WHATSAPP_SETUP](../engineering/WHATSAPP_SETUP.md), section 0; `OD-WA-1`.
- Saved calls are not handled yet, so nothing appears on a lead.
- `vehicle-identity-29dec` holds `V22_50` to `V22_60`: renumber from `V22_71` when it is merged.

## 6. Next step

The user chooses the number, then the *Test*, then their yes to phase 3. Everything else of the day: `2026-12-30-end-of-day.md`.
