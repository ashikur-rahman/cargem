# WhatsApp: connecting Cargem to Meta

> **Owner:** Technical Lead
> **Canonical artefacts:** the steps to connect the server to Meta's WhatsApp Cloud API
> **Last updated:** 2026-12-30
> **Related:** [DECISIONS.md](./DECISIONS.md) (`ADR-160`) · [M-INTEGRATION.md](../product/modules/M-INTEGRATION.md)

Never put the app secret, the verify token or an access token in Git, a document, an email or a chat.

## 1. The server's settings

In the VM: `sudo nano /opt/cargem/app/.env`, add these lines at the end, save, then `sudo cargemctl apply`.

```
WHATSAPP_ENABLED=false
WHATSAPP_APP_SECRET=
WHATSAPP_VERIFY_TOKEN=
WHATSAPP_PHONE_NUMBER_ID=
```

| Setting | Where it comes from |
|---|---|
| `WHATSAPP_APP_SECRET` | Meta, the app `dms_crm_customer`, App settings, Basic, App secret, Show |
| `WHATSAPP_VERIFY_TOKEN` | Made up by us: run `openssl rand -hex 32` in the VM and copy the result |
| `WHATSAPP_PHONE_NUMBER_ID` | Meta, the WhatsApp use case, the number's *Phone number ID* (not the telephone number) |
| `WHATSAPP_ENABLED` | `true` to receive. While `false`, Meta keeps messages and tries again for up to seven days |

## 2. The address in Meta

1. In Cargem, Administration, **WhatsApp**: the badge says *Waiting for Meta*. Copy the callback address.
2. In Meta, the WhatsApp use case, the webhook form: paste the address, type the same verify token, press **Verify and save**.
3. Subscribe to the field **messages**.
4. Set `WHATSAPP_ENABLED=true`, run `sudo cargemctl apply`. The badge says *Receiving*.

## 3. Try it

| Do | Expect on the page |
|---|---|
| Press **Test** beside *messages* in Meta | *Received in all* goes up by one. The page says it was for another WhatsApp number: Meta's test uses a made-up one |
| Type a wrong verify token in Meta | Meta refuses to save the address |
| Run `curl -i -X POST -d '{}' <callback address>` | `403`, and *Refused* goes up by one |

Until the app is published, Meta sends only its own dashboard tests, no real messages.

## 4. When it does not work

| The page says | Meaning |
|---|---|
| *Not connected*, with names | Those lines are missing or empty in `.env`, or `cargemctl apply` was not run |
| Everything was refused | The app secret belongs to another app, or was reset in Meta |
| Received for another WhatsApp number | `WHATSAPP_PHONE_NUMBER_ID` is not the number customers write to |

**To switch it off:** `WHATSAPP_ENABLED=false`, then `sudo cargemctl apply`. Nothing else in Cargem depends on it.
