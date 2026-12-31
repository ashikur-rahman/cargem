# WhatsApp: connecting Cargem to Meta

> **Owner:** Technical Lead
> **Canonical artefacts:** the steps to connect the server to Meta's WhatsApp Cloud API
> **Last updated:** 2026-12-31
> **Related:** [DECISIONS.md](./DECISIONS.md) (`ADR-160`, `ADR-161`, `ADR-165`, `ADR-170`) · [M-INTEGRATION.md](../product/modules/M-INTEGRATION.md)

Never put the app secret, the verify token or an access token in Git, a document, an email or a chat.

## 0. The telephone numbers

| Number | For Cargem |
|---|---|
| `+447414466073`, the new sales number (user, 31 December, 10:27) | **Cargem's WhatsApp number.** At Meta it says *Registered* and *Payment added* since 31 December, 10:40 (user's pictures). Phone number ID `1526802750519671`, WhatsApp account *Sales*, ID `4653839268218435`; neither is a secret. **It is also in WhatsApp Business on a phone** (user, 14:48; below) |
| `+447481604200`, the published number | **Stays on its phone as it is** (user, 30 December, 16:53: *"do not delete any chat history"*; 31 December, 10:07). Never press *Register* for it, never migrate it, never delete its WhatsApp account: each of these ends its chats. Customers who write to it are answered on that phone, not in Cargem |

**A number can be in Cargem in two ways.**

1. **On a phone and in Cargem at once,** as `+447414466073` is; Meta calls it "coexistence". It was found out on 31 December, 14:19: Meta refused to
   register the number again (*"Register endpoint is not available for SMB businesses"*), so Meta's own page had linked it that way in the morning.
2. **Only in Cargem.** The number must not be in WhatsApp or WhatsApp Business on any phone. Nothing below applies then.

**What a number that is on a phone too needs** (`ADR-165`):

- **Keep WhatsApp Business on that phone and open it at least every 13 days.** After about two weeks without it Meta cuts the number off from Cargem.
  Cargem asks Meta every hour and tells administrators in the bell.
- **Never delete the WhatsApp account on that phone,** and leave *Settings, Account, Business Platform, Disconnect Account* alone: each cuts the
  number off.
- **What staff write on the phone shows in Cargem** as *From the phone*, once `smb_message_echoes` is switched on (section 2). What was written there
  before is not in Cargem. To somebody without a lead it shows as soon as they answer.
- **Not passed on by Meta:** groups, disappearing and view-once messages, and what is typed in WhatsApp for **Windows**. On a computer use
  [WhatsApp Web](https://web.whatsapp.com), or Cargem.
- **The name and picture** customers see are changed on the phone (section 6).

Meta's documentation describes this only for apps of Tech Providers and partners. Its own page linked Cargem's number without either.

Sources, read on 31 December: Meta's pages
[Business phone numbers](https://developers.facebook.com/documentation/business-messaging/whatsapp/business-phone-numbers/phone-numbers),
[Onboarding WhatsApp Business app users](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-business-app-users/),
[Messages from the phone](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/smb_message_echoes); for the 13 days
[360dialog](https://docs.360dialog.com/partner/waba-management/whatsapp-coexistence).

## 1. The server's settings

In the VM: `sudo nano /opt/cargem/app/.env`, add or change these lines, save, then `sudo cargemctl apply`.

```
WHATSAPP_ENABLED=false
WHATSAPP_APP_SECRET=
WHATSAPP_VERIFY_TOKEN=
WHATSAPP_PHONE_NUMBER_ID=
WHATSAPP_SEND_ENABLED=false
WHATSAPP_ACCESS_TOKEN=
WHATSAPP_BUSINESS_ACCOUNT_ID=
WHATSAPP_ALLOWED_RECIPIENTS=
```

**All eight lines stay in the file, always.** A line that is missing counts as empty: without the first three Cargem stops receiving at the next
`apply`. This shows the lines without the secrets:

```
sudo grep -n WHATSAPP /opt/cargem/app/.env | sed -E 's/(TOKEN|SECRET)[ =]+.+/\1=(hidden)/'
```

If one was lost and `apply` has not run since, the running program still has it. This copies the first three back without showing them (it was needed on
31 December):

```
sudo sh -c '(echo; docker exec cargem-backend printenv | grep -E "^WHATSAPP_(ENABLED|APP_SECRET|VERIFY_TOKEN)=.") >> /opt/cargem/app/.env'
```

| Setting | Where it comes from |
|---|---|
| `WHATSAPP_APP_SECRET` | Meta, the app `dms_crm_customer`, App settings, Basic, App secret, Show |
| `WHATSAPP_VERIFY_TOKEN` | Made up by us: run `openssl rand -hex 32` in the VM and copy the result |
| `WHATSAPP_PHONE_NUMBER_ID` | Meta, the app, Use cases, *Customize*, **Step 2. Production setup**, *Register your WhatsApp phone number*: *Phone Number ID* (not the telephone number) |
| `WHATSAPP_ENABLED` | `true` to receive. While `false`, Meta keeps messages and tries again for up to seven days |
| `WHATSAPP_ACCESS_TOKEN` | Section 3. Without it nothing can be sent, and customers' photos and files cannot be fetched |
| `WHATSAPP_BUSINESS_ACCOUNT_ID` | The same place: *Messaging Account ID*, above the number |
| `WHATSAPP_SEND_ENABLED` | `true` to let staff answer |
| `WHATSAPP_ALLOWED_RECIPIENTS` | Only while testing: the phones Cargem may write to, with country code, separated by commas. Empty means every customer |

## 2. The address in Meta

1. In Cargem, Administration, **WhatsApp**: the badge says *Waiting for Meta*. Copy the callback address.
2. In Meta, the WhatsApp use case, the webhook form: paste the address, type the same verify token, press **Verify and save**.
3. Subscribe to the field **messages**, and for a number that is on a phone too also to **smb_message_echoes**. Later: the app, Use cases,
   *Customize*, *Configuration*, the list of webhook fields, **Subscribe** beside it. Cargem's WhatsApp page says when it is missing. Done for Cargem's app
   on 31 December, 14:48 (user's picture).
4. Set `WHATSAPP_ENABLED=true`, run `sudo cargemctl apply`. The badge says *Receiving*.

## 3. The permanent access token

**The short way:** Meta, the app, Use cases, *Customize*, **Step 2. Production setup**, *Send message*, **Generate token**. Meta's page says that it is
permanent. Copy it straight into `WHATSAPP_ACCESS_TOKEN` in the server's `.env`, then `sudo cargemctl apply`.

**If Cargem's page says that Meta refuses it,** make one of a **system user**, a user for programs
([Meta's page](https://developers.facebook.com/documentation/business-messaging/whatsapp/access-tokens)):

1. In [Meta Business Suite](https://business.facebook.com/), choose the business, then **Settings** (the gear) and **System users**.
2. **+ Add**. Name it `cargem-server`, role **Employee**.
3. Open it, **Assign assets**: the app `dms_crm_customer` with **Manage app**, and the WhatsApp account *Sales* with full access (under
   **Accounts**, *WhatsApp accounts* or *Messaging accounts*, tab **People**). It can take a few minutes until it shows.
4. **Generate token**: choose the app, choose that it **never** ends, and tick `whatsapp_business_messaging` and
   `whatsapp_business_management`. Cargem needs no other permission.

Meta shows a token once. If it is lost or was seen by somebody, make a new one the same way and withdraw the old one.

## 4. Try it

| Do | Expect |
|---|---|
| Press **Test** beside *messages* in Meta | On the WhatsApp page, *Received in all* goes up by one, and it says that it was for another WhatsApp number: Meta's test uses a made-up one |
| Open Administration, **WhatsApp** in Cargem | *The number at Meta* says `+44 7414 466073` and *Ready*. If not, it says what is missing |
| Write from the phone of a customer | Within seconds the message is on their open lead |
| Write from a phone no customer has | Within seconds the chat is in **WhatsApp Intake**, New, and the bell tells System Admin, Sales Managers and Sales Controllers |
| **Send to Junk**, and write again from that phone | The new message is under Junk, and the bell stays quiet. **Not junk** brings the chat back to New |
| **Block User**, and write again from that phone | Nothing arrives, neither in Cargem nor on Cargem's own phone. If Cargem says *Blocked in Cargem only*, the reason follows, and what they write still comes in, but only under Blocked and without a notice. **Unblock**, and write again: the message arrives |
| **Lead** | A customer and a lead with the source WhatsApp, with everything written so far |
| Answer on the lead's WhatsApp tab | The message on the phone; the ticks go from *Sent* to *Delivered* and *Read* |
| Send a photo, a voice note and a PDF from the phone | They show in the chat; the photo opens, the voice note plays |
| Write to the same person in WhatsApp Business on Cargem's phone | The message on the lead's WhatsApp tab, *From the phone* |
| Type a wrong verify token in Meta | Meta refuses to save the address |
| Run `curl -i -X POST -d '{}' <callback address>` | `403`, and *Refused* goes up by one |

**The app must be published**; `dms_crm_customer` is, since 31 December, 12:06. (Meta, the app, **Publish** in the left menu, the button at the lower
right; no review by Meta, because Cargem writes only for its own business.) Until then Meta sends its own tests from the dashboard and
[may hold back](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/overview) what customers write. **A lead made
from a test is a real one on the live server;** close it as lost afterwards. A test chat that is no lead goes to Junk and can be deleted there.

**Blocking is new and was tried only with made-up messages.** Meta's page does not say whether it works for a number that is in WhatsApp Business on a phone
too, so try it with a spare phone after the update ([Block users](https://developers.facebook.com/documentation/business-messaging/whatsapp/block-users/)).

**Messages from before the settings were right are not lost.** What Meta sent for a number Cargem did not know yet is kept, and handled at the first
start with that number in `WHATSAPP_PHONE_NUMBER_ID`.

## 5. When it does not work

| Cargem says | Meaning |
|---|---|
| *Not connected*, with names | Those lines are missing or empty in `.env`, or `cargemctl apply` was not run |
| *Your role does not open WhatsApp chats*, on a lead | The person was signed in while Cargem got the new permission: sign out and in once. Otherwise their role lacks `whatsapp.use` |
| Everything was refused | The app secret belongs to another app, or was reset in Meta |
| Received for another WhatsApp number | `WHATSAPP_PHONE_NUMBER_ID` is not the number customers write to |
| Meta has refused the access token | It was withdrawn, or the system user lost the app or the account. Make a new one (section 3) |
| Customers' files are still to be fetched | `WHATSAPP_ACCESS_TOKEN` is missing or refused. Meta keeps files for 7 days |
| *WhatsApp stopped*: Meta has cut the number off | Open WhatsApp Business on Cargem's phone. If *Check again* still says *Not connected*, link the number again at Meta: Use cases, *Customize*, Step 2. Production setup |
| Meta does not pass on yet what staff write there | `smb_message_echoes` is not switched on (section 2, step 3) |
| *Blocked in Cargem only*, in WhatsApp Intake | Meta blocks only somebody who wrote in the last 24 hours, or it refused for the reason shown. Cargem asks again when they write; until then their messages stand under Blocked |

| Under a message | Meaning |
|---|---|
| *Not sent*, with a reason | Meta refused it, or could not deliver it. The reason is Meta's, in plain words |
| *Not confirmed* | The connection broke while sending. The customer may or may not have it; Cargem never sends it again by itself |

**To stop answering:** `WHATSAPP_SEND_ENABLED=false`. **To switch all of it off:** `WHATSAPP_ENABLED=false` as well. Then
`sudo cargemctl apply`. Nothing else in Cargem depends on it, and saved chats stay readable.

## 6. Another number, later

Meta allows two numbers for a business it has not verified, more afterwards. Cargem works with **one**: the one in the settings.

1. **A number in WhatsApp on a phone.** On 31 December Meta's page linked `+447414466073` and left it on its phone. Whether it does that for every
   number in WhatsApp **Business**, and what it asks for, was not written down: **find out before anything is done with `07481 604200`, whose chats
   must stay.** A number in the ordinary WhatsApp must leave it first: Settings, tap the name and read the number there twice, then Settings,
   Account, *Delete my account*. Its chats are gone for good. Wait three minutes.
2. **In Meta,** Step 2. Production setup: *Register your WhatsApp phone number*, **Add new number**, and the code that arrives by text or call.
3. **The payment method** of its account, on the same page. Without one Meta delivers nothing, not even an answer: the first 1,000 answers in a
   month are free, the rest and all templates are charged.
4. **On the server,** both IDs (section 1), a token that may use the account (section 3), then `sudo cargemctl apply`.
5. **In Cargem,** Administration, WhatsApp, *The number at Meta*. If it is not *Ready*, type a PIN of six digits and press **Connect to Cargem**: it
   registers the number and asks Meta to send its messages here. Keep the PIN with the other passwords. Meta allows ten tries in three days.

Meta's pages, read on 31 December:
[using a number that is in WhatsApp](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/migrate-existing-whatsapp-number-to-a-business-account),
[registering it](https://developers.facebook.com/documentation/business-messaging/whatsapp/business-phone-numbers/registration),
[what is charged, and the payment method](https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing/non-template-messages).

**The name customers see** is still *Sales*; the user wants *Cargem* (31 December, 13:24).

- **A number that is on a phone too, as Cargem's is:** on that phone, WhatsApp Business, **Tools**, **Profile**, tap the name, type it, **Save**
  ([how it looks](https://www.spurnow.com/en/blogs/whatsapp-business-name)). In WhatsApp Manager the buttons are grey, and Cargem does not offer
  **connect the number again** for it: Meta refuses that.
- **A number that is only in Cargem:**
  1. [WhatsApp Manager](https://business.facebook.com/wa/manage/phone-numbers/), *Account tools*, *Phone numbers*, the number, *Profile*, *Display
     name*, **Edit**. At most ten times in 30 days. The name must belong to the business and be seen on its website. Meta shows it once it has approved
     it ([Display names](https://developers.facebook.com/documentation/business-messaging/whatsapp/display-names)).
  2. After Meta's yes, within **14 days**: Administration, WhatsApp, *The number at Meta*, **connect the number again**, with a PIN of six digits.
     Before Meta's yes this changes nothing, and Meta allows ten tries in three days.

Until a name is approved, Cargem may write first to 250 different customers in 24 hours; answers do not count
([Messaging limits](https://developers.facebook.com/documentation/business-messaging/whatsapp/messaging-limits)).

## 7. Templates

Needed to write first, or when the customer's last message is more than 24 hours old. Made in Meta's
[WhatsApp Manager](https://business.facebook.com/wa/manage/message-templates/), **Create template**; Meta checks each one, which can take up to 24
hours. Cargem shows a new one within five minutes of Meta's yes; there is nothing to set.

For all three: category **Utility**, language **English (UK)**, type of variable **Name**, no header, no footer, no buttons. A text that invites or
promotes is charged as marketing, about three times as much
([Meta's rule](https://developers.facebook.com/documentation/business-messaging/whatsapp/templates/template-categorization)). The user makes them, which is
the yes to the wording; "welcome to Cargem" is the user's wish (31 December, 12:20). Meta may count a greeting as marketing; WhatsApp Manager shows the
category it chose. The texts are kept at Meta, not in Cargem, and Meta's own test message (*3p direct integration test template*) is not for customers.

| Name | Text |
|---|---|
| `enquiry_reply` | Hello {{first_name}}, welcome to Cargem. My name is {{salesperson}}. Thank you for your enquiry about our car {{vehicle}}. How can I help you with it? Please reply to this message. |
| `viewing_reminder` | Hello {{first_name}}, this is a reminder of your viewing of our car {{vehicle}} at Cargem on {{day}} at {{time}}. If you need to change it, please reply to this message. |
| `tried_to_reach_you` | Hello {{first_name}}, this is {{salesperson}} from Cargem. I tried to reach you about your enquiry for our car {{vehicle}}. When is a good time to call you? You can also reply here. |

Cargem fills in `first_name`, `salesperson` (whoever is sending), `vehicle` (the registration), `day` and `time` (of the next viewing) by itself, and
they can be changed before sending. Any other part is typed in. A template with a picture, a file or a part in its header is not offered.
