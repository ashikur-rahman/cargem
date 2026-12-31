# Microsoft 365 lead mailbox: setup and operation

> **Owner of the decision:** `ADR-102`. **Rules:** `M-INTEGRATION` §4 (`INT-R-19…25`), §8 readiness checklist.
> **Endpoints:** `EP-MAIL-005/006`. **Last updated:** 2026-12-15.

The application reads new lead emails from **one** Microsoft 365 mailbox (`sales@cargem.co.uk`) every 10 minutes and
puts each one through the same steps as an email uploaded by hand on **Settings → Email intake**. It only reads:
it never marks as read, moves or deletes mail. Since `ADR-129` the same app can also *send* staff email as
the person's own mailbox (§6b).

## 1. What the application needs

| Variable | Required | Meaning |
|---|---|---|
| `M365_EMAIL` | yes | The one mailbox to read, e.g. `sales@cargem.co.uk` |
| `M365_TENANT_ID` | yes | Directory (tenant) ID of the Microsoft 365 organisation |
| `M365_CLIENT_ID` | yes | Application (client) ID of the app registration |
| `M365_CLIENT_SECRET` | yes | A client secret **value** of that app (not its ID) |
| `M365_ENABLED` | no (`true`) | `false` switches the reader off without removing the values |
| `M365_FOLDER` | no (`inbox`) | Folder to read; `inbox` means the Inbox only, not its sub-folders |
| `M365_POLL_INTERVAL` | no (`PT10M`) | Time between checks, ISO-8601 duration (`PT5M`, `PT15M`) |
| `M365_BACKFILL` | no (`P1D`) | How far back the **very first** check reads (`P7D` = a week) |
| `M365_DEALERSHIP_CODE` | no (`CARGEM`) | The dealership whose leads these are |
| `M365_MAX_PER_CHECK` | no (`200`) | Most messages read in one check; the rest follow at the next |
| `MAIL_MOCK_ENABLED` | no (`false`) | `true` keeps **Upload emails by hand** on the Email intake page |

The values live **only** in the server's `.env` (git-ignored), never in the repository, a document, a ticket or
chat. `docker/compose.yml` passes them to the backend; the application never logs, stores, audits or returns the
secret. After changing `.env`: `docker compose --env-file .env -f docker/compose.yml up -d backend`.

## 2. Microsoft side: the app registration (done by the client, 2026-12-15)

In the Microsoft Entra admin centre, **App registrations → New registration** (single tenant). Then:

1. **Certificates & secrets → New client secret.** Copy the *Value* into `M365_CLIENT_SECRET`. Note the expiry date:
   when it passes, checks fail with "Microsoft sign-in failed (invalid_client)" until a new secret is set.
2. **Overview:** copy *Application (client) ID* and *Directory (tenant) ID*.
3. **Do not** add `Mail.Read` under *API permissions* as an application permission with admin consent. That grant is
   tenant-wide: it would let the app read **every** mailbox, and it bypasses the scope in §3. Remove it if present.

## 3. Restrict the app to `sales@cargem.co.uk` only (`INT-R-19`)

Microsoft's current way is **RBAC for Applications in Exchange Online** (it replaces Application Access Policies).
In Exchange Online PowerShell, as an Exchange administrator (placeholders in angle brackets):

```powershell
Connect-ExchangeOnline
# 1. Point Exchange at the app's service principal (Enterprise applications -> the app -> Object ID).
New-ServicePrincipal -AppId <client id> -ObjectId <enterprise app object id> -DisplayName "Cargem lead reader"
# 2. A scope that matches only the sales mailbox.
New-ManagementScope -Name "Cargem sales mailbox" -RecipientRestrictionFilter "PrimarySmtpAddress -eq 'sales@cargem.co.uk'"
# 3. Grant read access to mail, within that scope only.
New-ManagementRoleAssignment -App <client id> -Role "Application Mail.Read" -CustomResourceScope "Cargem sales mailbox"
# 4. Prove it: allowed for the sales mailbox, refused for any other.
Test-ServicePrincipalAuthorization -Identity <client id> -Resource sales@cargem.co.uk
Test-ServicePrincipalAuthorization -Identity <client id> -Resource <another mailbox>
```

Changes can take up to an hour to apply. Record the result of step 4 in the journal; until it shows the other
mailbox refused, Microsoft would let this app read other mailboxes (this application itself never asks for one).
References: Microsoft Learn, "Role Based Access Control for Applications in Exchange Online"
(`learn.microsoft.com/exchange/permissions-exo/application-rbac`).

## 4. How it works

1. A minute after the backend starts, and then every `M365_POLL_INTERVAL`, the reader signs in to Microsoft with the
   client secret (a token is reused until shortly before it expires).
2. It lists messages in the folder received since its **cursor** (stored on the connector `M365_SALES`); the first
   check starts `M365_BACKFILL` ago.
3. For each message it checks the Message-ID: if the dealership already has it (read before, or uploaded by hand),
   it is skipped without downloading. Otherwise it downloads the original and hands it to email ingestion: known
   lead source → a lead (new or added to an open one); anything else → **Needs review**. Over 15 MB → **Failed,
   too large** (left in the mailbox).
4. The cursor moves past each message handled. One that cannot be fetched or stored waits on a list beside the cursor and
   is tried again at every check, after the new ones. After three tries (a try counts only when the same check stored
   another message) it is put aside as **Failed**, for a person to add as a lead. Three failures in a row, or a refusal of
   the app by Microsoft, end the check; the next one goes on from there. Nothing is lost and no email holds up another
   (`ADR-168`).
5. The connector records when it last ran, last succeeded, what it found, how many messages wait and the last error. **Settings → Email
   intake** shows this, with **Check now** for users with `integrations.manage`.

Code: `backend/src/main/java/com/cargem/integration/internal/mailbox/` (`GraphMailbox`, `MailboxReader`,
`MailboxStatusService`, `M365Settings`, `MailboxSource`). Tests: `GraphMailboxTest`, `MailboxReaderTest` (both use a
fake Microsoft server on localhost; no test talks to Microsoft).

## 5. Operating it

| Task | How |
|---|---|
| See whether it works | Settings → Email intake → *Microsoft 365 mailbox* card |
| Read now | *Check now* on that card |
| Pause it | `M365_ENABLED=false` in `.env`, restart the backend |
| Read further back once | Raise `M365_BACKFILL` **before the first check** (later the cursor rules; to re-read, an engineer clears `config` on connector `M365_SALES`, and Message-ID checks prevent duplicates) |
| Turn off manual upload (planned once the reader has proved itself) | `MAIL_MOCK_ENABLED=false` in `.env`, restart; uploaded history stays |
| Rotate the secret | New secret in Entra → `.env` → restart → *Check now* |

## 6. Troubleshooting (the card shows these messages)

| Message | Meaning and fix |
|---|---|
| Microsoft sign-in failed (invalid_client, AADSTS7000215 or AADSTS7000222) | `M365_CLIENT_SECRET` is the secret's *ID* instead of its *Value*, is mistyped, or has expired |
| Microsoft sign-in failed (invalid_request, AADSTS90002) | `M365_TENANT_ID` is not the Directory (tenant) ID |
| Microsoft sign-in failed (unauthorized_client, AADSTS700016) | `M365_CLIENT_ID` is not the Application (client) ID of an app in that tenant |
| The app may not read … (403) | The Mail.Read assignment in §3 is missing, not yet applied (wait up to an hour), or scoped to another mailbox |
| … no mailbox or folder by that name (404) | `M365_EMAIL` or `M365_FOLDER` is wrong |
| … asked us to slow down (429) | Microsoft throttling; the next check continues |
| The server is missing M365_… | One of the four required variables is empty in `.env` |

## 6a. Debugging where it stops (added 2026-12-16)

Two tools for engineers; neither prints a secret, token, sender, subject or message content.

**Outside the application:** `node scripts/m365-check.mjs` (or `… path/to/.env`) runs each step on its own and
stops at the first failure: 1. the four `.env` values have the right shape; 2. Microsoft sign-in (HTTP status,
`AADSTS` code, and the application roles in the token); 3. listing the folder (HTTP status and Graph error code,
e.g. `ErrorAccessDenied`) and a count of messages from the last 24 hours. It needs only Node, not the stack.

**Inside the application:** set `M365_LOG_LEVEL=DEBUG` in `.env` and recreate the backend
(`docker compose --env-file .env -f docker/compose.yml up -d --force-recreate backend`), then follow the reader:

```bash
docker logs -f cargem-backend 2>&1 | grep -i "mailbox\|graph"
```

Each check logs `Graph: signed in; application roles…`, `Graph: listing folder…`, `Graph: page of N message(s)` or
`Graph: HTTP 403 (ErrorAccessDenied)`, then the summary line `Mailbox reader: N listed, N added…; stopped: …`. The
first check runs a minute after start; *Check now* on the card runs one at once. Set it back to `INFO` afterwards.
The card and the summary line also carry the Graph error code, e.g. `(403, ErrorAccessDenied)`.

**Reading the result.** Roles of only `["User.Read.All"]` plus `403 ErrorAccessDenied` (as on 2026-12-16 11:57) means
sign-in is right and the mail permission is not in force: finish §3 and run `Test-ServicePrincipalAuthorization`, or
wait up to an hour after it. A grant made with Exchange RBAC for Applications never appears in the token roles; only
the 403 turning into 200 proves it.

## 6b. Sending staff email as their own mailbox (`ADR-129`, added 2026-12-18)

Emails staff send from a lead (the IDD, documents, template messages) go out **as the signed-in person's own
Microsoft 365 mailbox**, the address on their profile: the customer sees it from them, replies reach their inbox, and
a copy is kept in their Sent Items. A person whose profile address is not on the dealership's domain (for example a
Gmail address) is sent as the shared mailbox (`M365_EMAIL`, `sales@cargem.co.uk`) with replies going to them.
Until this is switched on, staff email goes to Mailpit (`http://localhost:8025`) locally, and nobody receives it.

| Variable | Default | Meaning |
|---|---|---|
| `M365_SEND_ENABLED` | `false` | `true` sends through Microsoft 365 instead of SMTP or Mailpit |
| `M365_SEND_DOMAINS` | domain of `M365_EMAIL` | Comma-separated domains whose mailboxes may be sent as |
| `M365_SEND_FALLBACK` | `M365_EMAIL` | Shared mailbox for staff without such an address |

**Microsoft side.** Give the **same app** permission to send, limited to the staff who send to customers. Do not
add `Mail.Send` under *API permissions* with admin consent: like `Mail.Read`, that is tenant-wide.

```powershell
Connect-ExchangeOnline
# 1. A mail-enabled security group holding every salesperson's mailbox, plus sales@cargem.co.uk.
New-DistributionGroup -Name "Cargem senders" -Type Security -PrimarySmtpAddress cargem-senders@cargem.co.uk
Add-DistributionGroupMember -Identity "Cargem senders" -Member sales@cargem.co.uk
Add-DistributionGroupMember -Identity "Cargem senders" -Member <salesperson>@cargem.co.uk
# 2. A scope that matches only that group's members.
$dn = (Get-DistributionGroup "Cargem senders").DistinguishedName
New-ManagementScope -Name "Cargem senders" -RecipientRestrictionFilter "MemberOfGroup -eq '$dn'"
# 3. Grant sending, within that scope only.
New-ManagementRoleAssignment -App <client id> -Role "Application Mail.Send" -CustomResourceScope "Cargem senders"
# 4. Prove it: allowed for a salesperson, refused for a mailbox outside the group.
Test-ServicePrincipalAuthorization -Identity <client id> -Resource <salesperson>@cargem.co.uk
Test-ServicePrincipalAuthorization -Identity <client id> -Resource <another mailbox>
```

Then set `M365_SEND_ENABLED=true` in `.env` and restart the backend. A new salesperson is added to the group
(step 1), and their profile email set to that mailbox. A refused send shows on the lead as *Failed* with the reason,
for example "the app needs Mail.Send for it" (403) — wait up to an hour after a change, as in §6a.

**Links.** The email's link opens the customer page at `APP_BASE_URL`. Locally that is this computer, which a
customer's phone cannot open: real customers can sign only once the server has a public address (`OD-009`).

## 7. Future work (not built)

- Ignore rules for known non-lead senders, so newsletters do not fill *Needs review* (`INT-R-22`).
- Change notifications (webhooks) instead of polling, once the server has a public HTTPS address.
- A lock if more than one backend instance ever runs.
- Reading sub-folders, if mailbox rules move leads out of the Inbox.
