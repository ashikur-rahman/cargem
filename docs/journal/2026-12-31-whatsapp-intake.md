# Session 2026-12-31 — WhatsApp Intake: a person decides about numbers no customer has

> **Goal:** a WhatsApp message from an unknown number becomes a lead only when the sales team says so.
> **Status:** built and tested, a trial copy on the PC since 16:34, on `main` at the user's yes (16:39: *"Yes, put it live"*).

## 1. Requested

- 15:01: a "WhatsApp Lead Intake" feature with four classes, *"First audit the existing WhatsApp integration"* and a plan before any code.
- 15:27: the first plan was turned down. 15:33: *"when a whatsAP message lands that is not associated with any number or customer of the site [...] there
  will be three functionality we want 1. To mark it as a lead 2. if it looks like a bad message we need to block the user 3. Or send the message to junk or
  delete that"*. The button names **Lead**, **Block User** and **Send to Junk** are the user's, typed into the sketch.
- 15:36, on the new plan: *"Yes, with permanent delete"*. The plan is a private document and not in the repository; the decision is `ADR-170`.

## 2. What was there already

Receiving, chats, files, matching a chat to a customer and the bell (`ADR-161`, `ADR-165`). Missing were: waiting instead of a new lead, a page for it, the three
actions, blocking at Meta, and erasing. So the feature is a state on the chat, not a second store of messages.

## 3. Changed

- **`crm`:** `WhatsAppInboxService` (an unknown number waits), `WhatsAppIntakeService` (new: the list, one chat, deciding, deleting),
  `WhatsAppChatService.match` (the filled-in form, the check for a known customer), the port `WhatsAppKeptCalls`.
- **`integration`:** `WhatsAppCloudApi.block`, `WhatsAppErrors.aboutBlocking`, `WhatsAppKeptCallsStore`, a run every five minutes for whoever is blocked in Cargem only.
- **`platform`:** `FileStorage.erase`, for this one purpose.
- **Page:** `WhatsAppIntakePage`, `LeadForm`, the menu, the bell, the phone's Messages tab; the folded list above the Inbox is gone.
- `V22_76`: five columns on `whatsapp_conversations`. Chats that waited before are under New.

## 4. Decided while building, for the user to correct

- A registration or email from the messages is a button beside its field, not typed in by itself: a postcode or somebody else's email can look like one.
- Nobody stays stuck in Blocked. If Meta refuses to unblock, Cargem unblocks all the same and says that WhatsApp may still block them.
- When WhatsApp gave the number to somebody else, the empty chat stays after deleting, or the next message would go to the number's earlier customer.
- A salesperson who opens a lead with a blocked number reads that a manager can unblock it.
- Opening a chat in intake gives the person no blue ticks.

## 5. Tested

| Check | Result |
|---|---|
| Server: `test`, `integrationTest`, `securityTest`, `spotlessCheck` | 159 + 267 + 188 = 614 tests, all passed |
| Page: `npm test`, `npm run lint`, `npm run build` | 246 tests passed, no warnings |
| Browser: all 34 files, each group on a fresh database | 55 tests passed, two of them new (in `intake.spec.ts`) |
| Lead, a customer who is known already, Junk, Block, Unblock and Delete, clicked through with made-up messages at computer and phone size | Works, no accessibility faults |
| Four of the safeguards taken out in a scratch copy | The four tests for them failed, as they should |

- Two browser tests need something of their server: `reservation` needs `MAIL_MOCK_ENABLED=true` (and `intake` needs `reservation` before it), `leads-open` needs a
  lead on the board. Otherwise the first two are skipped and look green, and the third fails.
- **Not tested:** anything against Meta itself. Only the live server receives real messages, so blocking is tried there with a spare phone.

## 6. Open

- Whether Meta's blocking works for a number that is in WhatsApp Business on a phone too. Its page does not say; a spare phone will show it.
- Backups keep deleted messages for 30 days.
- The bell counts again when the newest waiting chat is decided and older ones are left.

## 7. Next step

Once the server has it, the live number is tried with a spare phone
([WHATSAPP_SETUP](../engineering/WHATSAPP_SETUP.md), section 4).
