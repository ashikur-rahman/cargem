# Session 2026-12-31 — WhatsApp, phase 3: chats on customers and leads

> **Goal:** a customer's WhatsApp message is on their lead within seconds, and only there; the salesperson answers from Cargem.
> **Status:** built and tested on the branch `feature-whatsapp` (from `5c9b65b`). On `CRM` and `main` since 11:04 (`45739b3`), at the user's yes
> of 11:01, together with the faster Leads page.

## 1. Requested

- 09:15: *"we will finish setup WhatsApp today"*. The twelve decisions of 30 December stand (`ADR-160`).
- 10:07: *"its important to keep this number as it is already published and added in various pages"* (`+447481604200`).
- 10:27: *"we are using new sales number 07414466073"*. 10:29, on the question whether it is already in WhatsApp: *"Yes, but nothing in it
  matters"*. Read as: Cargem gets the new number, the published one stays on its phone.
- 10:38 to 10:40, with three pictures of Meta's page: *"I did able to test the number, it working now finish the feature"*. The number is
  registered there and has a payment method.

## 2. Inspected first (`AGENTS.md` §1a)

`LeadCaptureService` (how a lead and a customer are found or made), `LeadConversationService` and the Inbox, `FileStorage` (`ADR-124`), the
internal chat's bubbles and attachments, the bell, and Meta's pages on messages, media, templates, error codes, phone numbers and prices.

## 3. Changed

- **CRM:** `WhatsAppInboxService` (whose message, which lead), `WhatsAppChatService` and `WhatsAppSender` (reading, answering, matching),
  `WhatsAppMediaService` (customers' files), `WhatsAppChatController`. Two ports in `crm.api`: `WhatsAppInbox`, `WhatsAppGateway`.
- **Integration:** `WhatsAppEventReader` and `WhatsAppEventProcessor` (saved calls every two seconds), `WhatsAppCloudApi` (Meta's Graph API on
  the JDK's own client), `WhatsAppErrors` (Meta's codes in plain words), `WhatsAppNumberService` (the number at Meta).
- **Database:** `V22_71`, `V22_72`. Additive.
- **Front end:** `features/whatsapp`, the lead's WhatsApp tab, the Inbox with search on the server, the bell, the WhatsApp page.
- **Settings:** `WHATSAPP_SEND_ENABLED`, `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_BUSINESS_ACCOUNT_ID`, `WHATSAPP_ALLOWED_RECIPIENTS`,
  `WHATSAPP_GRAPH_VERSION`. Off by default.

## 4. Tested

- **Server:** all 566 tests pass. New: `WhatsAppChatTest` (whose message, repeats, closed leads, hidden and reused numbers, files, sending, ticks,
  who may see what, the number at Meta, nothing private in the log) and the search in `InboxTest`.
- **The plan's test list, afterwards:** three tests added, all pass without a change to the code. Each of the 13 roles against each of the 12
  addresses; two people answering in one chat at once, under their own names; a restart while a message is being sent (never sent twice, nothing
  lost).
- **Page:** all 216 tests, types, code style and the build.
- **Browser:** all 33 files of `frontend/e2e` on three fresh databases, with WhatsApp off as on a server without settings.
- **By eye,** at 1280 and 390 pixels against a stand-in for Meta: the lead's tab, the Inbox, waiting chats, templates, files, the bell, the WhatsApp
  page.
- **Not tested: Meta itself.** The access token is only on the server, so the first real message is the user's test there.

## 5. To know

- **At the first start on the server, calls saved since 30 December are handled.** The app is not published at Meta, so there should be only
  Meta's own tests, which are for a made-up number and make nothing.
- From then on a test phone that writes to the test number makes a real lead (source WhatsApp) on the live server.
- **The app must be published at Meta** before it sends everything a phone writes.
- **Meta's page can do more than its documentation says:** *Step 2. Production setup* registers a number, takes the payment method and makes a
  permanent token. Cargem's own button stays for the parts it leaves open.
- What customers write before the server has the right number is kept and handled later, so the order of the last steps does not matter.
- The way for a number that stays on a phone (Meta's "coexistence") was compared and not built. **It turned out later that Cargem's number is
  connected that way:** section 9.
- `vehicle-identity-29dec` must be renumbered when it is merged; the next free number is in the handoff.

## 6. Next step

Section 9: the switch and the name at Meta and on the phone, then the templates ([WHATSAPP_SETUP](../engineering/WHATSAPP_SETUP.md), sections 2, 6 and 7).

## 7. Setting up the server, with the user (11:49 to 13:11)

- The Meta app was published at 12:06. Publishing deletes no chats.
- The server had the new version, but its page still showed the old settings: the changed `.env` had not been applied.
- The changed `.env` had lost three older lines (`WHATSAPP_ENABLED`, `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`), because the list the user worked
  from named only the five new ones. They were copied back from the running program before `apply`. WHATSAPP_SETUP, section 1, now says that all
  eight must stay, and how to look at them without showing the secrets.
- At 12:20 *Send a template* on a lead showed Meta's own test message, so the token and both IDs are right. The user asked for "welcome to
  Cargem": it is in `enquiry_reply` now.
- At 13:11 the WhatsApp page said *Connected*, *Ready*, 19 calls received and none refused. Meta's one remark: the display name is not approved.
  The number is called *Sales*. Meta wants a number registered again before customers see a new name, and Cargem's button did that only for a number
  that was not connected. **Added** (`EP-WA-013`, `EP-WA-014`): how a new name stands at Meta, and **connect the number again**. The PIN typed there
  replaces the number's old one, because Meta's own page registered the number and nobody was told a PIN. Not tried against Meta itself.

## 8. The first real messages, and "I saw some message missed" (12:20 to 14:00)

- **Both directions work** (user, 13:43): a template and texts from the lead, answers from two phones on the lead's WhatsApp tab.
- **None of the messages Meta sent was lost.** Every call Meta made since 12:20 was compared with the messages in Cargem (a list made on the server, without any text or
  full number): 6 of 6 customer messages were there about two seconds later, and all 7 messages sent from Cargem were delivered and read. Two
  things looked like gaps. The second phone was a customer of its own, so its messages were on a lead of its own; and one message, delivered at
  13:18, was not sent from Cargem: Meta passes on the ticks of such a message, never its text. **The user was told that nothing was lost; that was wrong,**
  as section 9 shows.
- **Paying works:** the first template went to somebody who had never written, and Meta delivered it.
- **Changed, because the look found a real gap:** a customer with two leads saw on the second one only the part of the chat that was written there,
  which looks like missing messages. The WhatsApp tab now shows the whole chat on each of the customer's leads and links to the lead new messages
  arrive on (`ADR-161` point 4, `EP-WA-004`, `EP-WA-006`). Blue ticks follow the lead the chat is on. A colleague who may open only one of the leads
  still sees only that lead's part. Also: a kind of message Meta calls "ephemeral" was left out silently and now shows as one Cargem cannot show.

## 9. The number is on a phone too (14:19 to 15:00)

- **The name.** *Cargem* was asked for through Meta's API at 13:43. At 13:50 Meta refused to register the number again, and at 14:19 the reason showed:
  *"Register endpoint is not available for SMB businesses."* Meta calls a number in WhatsApp Business on a phone that. With the grey buttons in WhatsApp
  Manager and the message of 13:18 it was clear: the number is in WhatsApp Business on a phone and at Meta's Cloud API at once.
- **So messages were missing after all:** what staff write on that phone reaches the customer, and Meta passes it on only in calls of their own, which
  nobody had switched on. The user was told at once, with what to do at Meta and on the phone. **14:48, the user:** the number is still in WhatsApp
  Business there, the app will be opened within every 13 days, and `smb_message_echoes` is switched on (picture).
- **Built** (`ADR-165`): these messages stand in the chat as *From the phone*; changed and deleted messages; the WhatsApp page for such a number; a warning
  in the bell when Meta cuts the number off. The version before saves such calls and passes them over, so `V22_74` has them looked through again:
  nothing is lost between the switch at Meta and the update.
- **Checked:** the tests of this section send Meta's calls as its documentation shows them; one real message from the phone is still to be seen. By eye at
  1280 and 390 pixels against a stand-in for Meta.
- **Not known:** how Meta's page linked the number in the morning, and whether it would do the same for the published number with its chats
  (`WHATSAPP_SETUP`, section 6).
