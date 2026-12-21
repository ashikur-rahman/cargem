# Lead email formats, from real samples (2026-12-15)

> **Supplied by:** the user, 2026-12-15 09:22 — nine real lead emails, forwarded from `sales@cargem.co.uk` to a
> staff mailbox. In production they arrive at `sales@cargem.co.uk` directly. **Answers part of `Q-065`.**
>
> **Privacy.** The raw `.eml` files contain real customers' names, phone numbers and emails. They are kept
> **outside Git** in `.legacy-assets/lead-emails-2026-12-15/` (ignored). This document records **formats only**.
> Parser test fixtures must be **anonymised copies**, never the originals (`AGENTS` §10).

## 1. Coverage

| Source (`ADR-091`) | Samples | Lead kind | Status |
|---|---|---|---|
| Auto Trader | 1 | Online lead (reservation request) | Format known; **no customer contact in the email** (see §3) |
| CarGurus | 2 | Web enquiry; phone-call lead | Format known |
| Carwow | 2 | Web enquiry; inbound call | Format known |
| Cazoo | 1 | Web enquiry | Format known |
| eBay Motors Group | 1 | Web enquiry (dated 2023) | Format known; **no phone in the email** |
| ClickDealer | 2 (+ 37 live reservation emails, 14–21 Dec) | ClickEngage enquiry; ClickEngage reservation; website "New Enquiry" form | Format known; the reservation (amount and date) is read from 2026-12-21 (`ADR-136`) |
| AA Cars | 3 (client sample 21 Dec + 2 live, 15–21 Dec) | Customer enquiry (often an offer) | Format known (added 2026-12-21); direct and forwarded copies parsed |

## 2. Per-source format

Source is resolved from the **original sender address** (`INT-R-33`), never from body text.

| Source | Original sender | Subject pattern | Body shape and fields | Natural dedup key |
|---|---|---|---|---|
| Auto Trader | `no-reply@autotrader.co.uk` | `You have a new online lead via Autotrader` | Prose + labelled blocks. "*{First} {masked surname}* has submitted an online lead for your *{model}*, registration *{VRM}*." Lead type (e.g. "Reservation request"), extras ("Finance"), Description, VRM, Mileage, Price. Part-exchange image block may appear | None in the email; match the API record (`INT-R-35`) |
| CarGurus (web) | `dealer-leads@messages.cargurus.com` | `Lead submission from CarGurus` | `Label: value` lines. Name, Email, Phone number, Postcode, Customer comments; Listing: Reg, Reg. date, Vehicle, Stock number, Listing price, IMV | `Transaction ID` |
| CarGurus (phone) | `dealer-leads@messages.cargurus.com` | `Phone Lead from CarGurus` | Plain text sections. Call details: Received (UTC), Duration; Caller: Phone only; Listing: Vehicle, Stock number, Registration, Listed price | Message-ID (no business id) |
| Carwow (web) | `dealers@t.carwow.co.uk` | `You have a new enquiry from carwow for Cargem` | `Label - value` lines. Name, User ID, Offer ID, Telephone number, Email address, Communication preference, Description, Derivative ID, Colour, RRP, Vehicle Registration, Cash offer price, Enquiry Type, Source, Message | `Offer ID` |
| Carwow (call) | `dealers@t.carwow.co.uk` | `You have a new inbound call enquiry from carwow for Cargem` | Telephone number, Enquiry Type ("Unknown state vehicle"), Message. **No vehicle, no name** | Message-ID |
| Cazoo | `dealerleads@info.cazoo.co.uk` | `Enquiry - {Make Model} {VRM} - {First name}` | Model, VRM, "Listed at £…", Enquiry type, Customer message; phone and email **only inside** `tel:`/`mailto:` links | `CorrelationID` |
| eBay Motors Group | `dealerleads@info.ebaymotorsgroup.co.uk` | `You have a sales lead from eBay Motors Group for [{VRM}]` | Yes/No purpose grid (test drive, reserve, finance…), Customer, Email, Customer comments, vehicle block (VRM, price, spec, mileage) | `CorrelationID` |
| ClickDealer (ClickEngage) | `noreply@clickdealer.co.uk` | `A customer made an enquiry!` | `Label: value` table. Vehicle Title, Registration; Customer Name, Email, Telephone | Message-ID |
| ClickDealer (ClickEngage reservation) | `noreply@clickdealer.co.uk` | `A customer made a reservation!` | The same `Label: value` table (Vehicle Title, Registration; Customer Name, Email; Telephone often absent), plus **Reservation Amount** (`£99` in every live email) and **Reservation Date** (`dd/mm/yyyy hh:mm am`, London time; the hour is often already 24-hour, as in `17:22 pm`). Format key `CLICKDEALER_RESERVATION` (`INT-R-49`, `ADR-136`): the customer paid a reservation online | Message-ID |
| ClickDealer (website) | `enquiries@clickdealer.co.uk` | `New Enquiry` | `Key = value` lines. Subject (e.g. "Application to reserve vehicle: {VRM} {date} {make model}"), Vehicle id, Enquiry url, Enquiry form, Name, Telephone, Email, Question, Active status | Message-ID; `Vehicle id` is the website stock id |
| AA Cars | `noreply@theaacars.com` (display name "AA Cars Used Car Enquiry", sent via Mandrill; `Reply-To` is the customer) | `{Dealer name}, you've got a new lead` | `Label: value` lines: First name, Last name, Phone number, Email, Postcode; `Message:` then the customer's text; then the advert: title (plain text `== … ==`, may wrap over two lines), price (`*£…*`), year, mileage ("50,374 miles"), fuel (AA truncates, e.g. "Petrol Plug-in Hybri"), gearbox, `Reg: {VRM}`. Promotional footer (breakdown cover, referral offer) follows | Message-ID (no business id) |

## 3. What the samples change or confirm

1. **Auto Trader's email carries no phone or email, and masks the surname.** The email alone can only create an
   *unidentified* lead (`INT-R-36`). Contact details come from the Auto Trader API (`ADR-091`); the email is a
   duplicate signal to be matched to the API record (`INT-R-35`).
2. **Phone-only leads are normal** (CarGurus phone, Carwow call): a lead with a phone number and no name.
3. **eBay Motors Group gives no phone** — email only.
4. **ClickDealer has two different formats** from two senders; each needs its own rule. **Added 2026-12-21:** the
   ClickEngage sender also sends *"A customer made a reservation!"* when a customer pays a reservation online. It is
   the only email seen that means money was paid; Auto Trader's "Reservation request", the website's "Application to
   reserve" and eBay's reserve box are requests, read as ordinary enquiries (`ADR-136`).
5. **Encodings vary**: quoted-printable and base64; `utf-8`, `iso-8859-1`, `windows-1252`, `windows-1256`. `£` arrives
   as `=A3`. The parser must decode MIME properly and prefer the `text/plain` part, falling back to HTML text.
6. **Phone formats vary**: `447…`, `07… …`, `+447…`. Normalise to E.164 (`+44…`) before matching customers.
7. **Every vehicle is identified by VRM** except the Carwow call. Link to stock by VRM (`lead_vehicles`, `Q-073`).
8. **Tracking links** (Mandrill, CarGurus, Autotrader, Carwow) are present throughout and must never be followed
   (`INT-R-37`).
9. **Forwarded copies** (these samples) wrap the original in `From:/Sent:/To:/Subject:` blocks. Production mail does
   not; the parser targets the original and treats a forwarded copy as `NEEDS_REVIEW` unless re-enabled for testing.
