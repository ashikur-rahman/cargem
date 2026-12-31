# Module: CRM, Leads and Lead Routing

> **Owner:** Product & Engineering
> **Canonical artefacts:** lead sources and weighting, routing rules, customer profile creation, conversation store, AI assist, the vehicle-record tabs
> **Status:** Draft for client review — walkthrough (2026-12-05)
> **Related:** [M-BOOKING](./M-BOOKING.md) · [M-NEW_IN](./M-NEW_IN.md) · [M-DUE_IN](./M-DUE_IN.md) · [PRODUCT_REQUIREMENTS §6.18](../PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)
> **Lead content and customer intelligence:** [M-LEAD-ACQUISITION](./M-LEAD-ACQUISITION.md) (provider fields,
> message body, buying signals) · [M-CRM-ENGAGEMENT](./M-CRM-ENGAGEMENT.md) (identity, nudges, lost leads,
> caller identification). This module owns the lead record and the screens; those own what fills them.

---

## 1. Where CRM sits in the flow

CRM begins when a car reaches **In Stock** — after MPI, health check and any repairs are done in the
**New In** state. Up to that point a vehicle has cost money and produced none; from that point it must
produce leads.

```
New In (prepared) → IN STOCK → CRM: lead → customer profile → booking → viewing → sale
```

The vehicle record is the anchor. Every lead, booking, note, movement and document attaches to **that car**,
and the CRM module is what fills the sales-facing tabs.

## 2. The sales structure, and why routing is not simple round-robin

> *"one manager and two controllers, and under two controllers there are 5 sales representatives. Any leads
> received from any source must go to the sales manager, and he will forward it to controllers, and
> representatives will get leads from their controllers."*

```
Lead received (any source)
      ↓
Sales Manager          sees all, distributes
      ↓
Controller A / B       each holds a team
      ↓
Sales representative   works the lead
```

**And the part that changes the design:**

> *"All leads are not same. Suppose leads from Autotrader are high value and 5 out of 10 can generate a
> sale, but on eBay 1 out of 10 works. So when we integrate leads through API or list them they will be
> weighted on remarks, so round robin will be working on each source."*

| Source | Observed conversion | Consequence |
|---|---|---|
| AutoTrader | ~5 in 10 | High value — routes first, and to the strongest reps |
| eBay | ~1 in 10 | Low value — routes last |

| ID | Rule |
|---|---|
| CRM-R-1 | Every lead carries the **source** it arrived from, as reference data. |
| CRM-R-2 | Every source carries a **weight** (1–5) reflecting observed conversion, editable without a release. |
| CRM-R-3 | Routing is **round-robin within a source's weight band**, not one global round-robin. A high-value AutoTrader lead is not queued behind an eBay lead. |
| CRM-R-4 | The manager may redistribute any lead manually; the redistribution is recorded with a reason. |
| CRM-R-5 | A Sales Controller sees, assigns and reassigns leads across the **whole dealership** (`MD-02`; corrected 2026-12-28, the earlier wording limited them to their own team). |
| CRM-R-6 | A representative sees only leads assigned to them. |
| CRM-R-7 | Routing rules are configuration: a new source, a new team, or a new weight is data. |

**As built 2026-12-16 (`ADR-103`, `EP-LBC-011…013`).** `CRM-R-2/3` are implemented as the client answered `Q-077` and
`Q-081`: weight orders the leads (highest first), equal weights share a round-robin, only salespeople (`crm.move_lead`
without `crm.assign_lead`) below the open-lead limit (15) receive leads, every 10 minutes while a manager has switched
it on (**Lead assignment** page). The Sales Manager → Controller → representative chain (`CRM-R-5`) is not automated:
automatic leads go straight to representatives; teams are not modelled yet.

**Judgement — this is the most commercially important rule in the module.** A single global round-robin
treats a 50%-conversion AutoTrader lead the same as a 10% eBay lead, which wastes the expensive channel and
over-rewards the cheap one. Weighting by source is the difference between spending marketing budget and
measuring it. `CRM-R-3` is what the client actually described, and it is the right design.

**On "weighted on remarks":** the client's phrase suggests the weight is attached to the *lead's remarks*
rather than to the source. I have modelled the weight on the **source**, because the source is measurable and
a remark is free text. Where a manual lead has no source, `OD-CRM-2` asks how it should be weighted.

## 3. Lead intake — every channel into one pipeline

| Channel | How it arrives |
|---|---|
| **AutoTrader / CarGuru API** | Pull or webhook via the integration gateway; poll for new enquiries |
| **Website** | Form post or webhook |
| **Email (mailbox)** | Parsed from a lead mailbox into structured fields |
| **WhatsApp** | Inbound message via the provider; conversation stored |
| **Phone / walk-in** | Entered manually by the representative |
| **Third-party marketplaces** (eBay, Gumtree, motors.co.uk …) | Adapter per channel |

| ID | Rule |
|---|---|
| CRM-R-8 | Every channel converges on one `leads` record; the source names the channel. |
| CRM-R-9 | Intake is **idempotent** — the same external enquiry received twice creates one lead, keyed by the provider's reference. |
| CRM-R-10 | A lead received before the vehicle exists is held as **unmatched**, and matched when the VRM or stock reference appears. It is not discarded. |
| CRM-R-11 | The raw provider payload is stored, so a mapping error can be corrected without asking the provider again. |
| CRM-R-12 | An adapter failure is visible: each channel has a last-successful-fetch time and an error count. |

`CRM-R-12` matters more than it looks: when AutoTrader integration silently stops, the business loses its
best channel and nobody notices until the month-end figures are low.

## 4. Customer profile created from the lead

> *"we need to capture the customer details automatically and create a customer profile on our system from
> that leads, and we need to see the associated cars the customer is interested."*

| ID | Rule |
|---|---|
| CRM-R-13 | A lead carries enough customer detail to create or match a customer profile automatically. |
| CRM-R-14 | Matching is by phone **and** email, then by name and postcode — never by name alone, because names collide. |
| CRM-R-15 | A new lead from an existing customer **links to the existing profile**; it does not create a duplicate. While that customer has an **open lead**, a new vehicle or source **joins it**; a new lead opens only when every earlier one is won or lost (`ADR-135`; confirmed 2026-12-28). |
| CRM-R-16 | A customer may be interested in **several cars**, and a car may be booked for viewing by **several customers**. Both are many-to-many. |
| CRM-R-17 | The customer profile shows every vehicle they have enquired about, viewed, booked or bought. |
| CRM-R-18 | A customer may buy multiple cars over time; purchase history is on the profile, not on the lead. |

### 4.1 The conflict with the booking model — resolved

`M-BOOKING` `BOOK-R-1/3` says a booking **reserves the vehicle** and reuses the single-active-reservation
guard. The client now says **a car can be booked for viewing by multiple customers.** Both cannot be true
for the same state.

**Resolution, recorded rather than silently chosen:**

| Booking kind | Holds the car? | Why |
|---|---|---|
| **Viewing / test drive** (no money, or a small fee) | **No** | Several customers may view the same car; it is still for sale |
| **Deposit / reserve** (£99 or more, with an agreed price) | **Yes** — one active holder | Money has changed hands against this car specifically |

| ID | Rule |
|---|---|
| CRM-R-19 | A **viewing appointment** never reserves the vehicle and never blocks another viewing. |
| CRM-R-20 | A **deposit or reservation** holds the vehicle, and only one may hold it at a time (`BOOK-R-1/3` still apply). |
| CRM-R-21 | `M-BOOKING` `BOOK-R-1` is therefore **amended**: the £99 hold applies to a *reservation booking*, not to every viewing. |
| CRM-R-22 | The same car may carry many viewing appointments and many reservations — but only the **first in the queue** holds the car. |

**The judgement:** yesterday's model assumed the £99 was the normal booking path. The client's clarification
splits booking into two kinds. This is a correction to `M-BOOKING`, not a contradiction — and it is recorded
in `ADR-052` and in the booking module's own open-decisions table so the earlier document does not silently
disagree.

### 4.1a The reservation queue — first come, first served (2026-12-06)

> *"A car can be reserved by multiple potential customer for viewing. In CRM, it will be handled and dated
> first come first serve basis. If the first customer is not interested, CRM will show to sales manager the
> list of customer reserved the booking and system will initiate refund the booking money of 99 GBP by Stripe
> API. And other customers will be sent message to as sales person will contact soon."*

**This replaces the PRIMARY/SECONDARY framing with something more useful.** The earlier model said "one
primary holds, others wait" but never said what happens next. The client has now described the actual
mechanism: **an ordered, dated queue that advances automatically.**

```
Vehicle In Stock
  ├── Customer A reserves  (queue 1)  ── holds the car, £99 taken
  ├── Customer B reserves  (queue 2)  ── £99 taken, waiting
  └── Customer C reserves  (queue 3)  ── £99 taken, waiting

Customer A views → not interested
  → A leaves the queue, refund initiated via Stripe
  → B is promoted to queue 1 and now holds the car
  → C is told "a salesperson will contact you soon"
```

| ID | Rule |
|---|---|
| CRM-R-27 | A vehicle carries an **ordered queue** of reservations, ordered by reservation date and time — first come, first served. |
| CRM-R-28 | Each reservation has a **queue position**, assigned on creation and recomputed when the queue changes. |
| CRM-R-29 | Only **queue position 1** holds the vehicle. Positions 2 and beyond are waiting and do not block a sale to position 1. |
| CRM-R-30 | When position 1 is released — declined, cancelled, expired — the queue **advances**: position 2 becomes position 1 and the vehicle transfers to them. |
| CRM-R-31 | Advancing the queue is **one transaction**: release the holder, promote the next, recompute positions, set the vehicle's holder, emit audit. |
| CRM-R-32 | A reservation that is released **initiates a refund** of its £99 through the payment provider. |
| CRM-R-33 | Every remaining customer in the queue is **notified automatically** that a salesperson will contact them soon. |
| CRM-R-34 | The sales manager is shown the **full queue** for a released vehicle — who is waiting, in what order, with contact details — before or as the refund is initiated. |

**Judgement — the queue is the model, and it is better than what I had.** My `PRIMARY`/`SECONDARY` split
allowed several deposits but left the second customer in limbo: the system knew they were waiting but had no
rule for what happened when the first declined. The client's version answers that — the queue advances, the
refund is automatic, and the next customer is promoted without anyone remembering to do it. That is the
difference between storing a wait-list and running one.

### 4.1a-i Queue rules confirmed by the business (2026-12-06)

Ten decisions were supplied. They are recorded here as rules, and in `ADR-064` where they change something.

| ID | Rule |
|---|---|
| CRM-R-60 | **Promotion grants a fresh 2-day decision window**, counted from the moment the formal offer notification is sent. |
| CRM-R-61 | The promoted customer's **original queue timestamp is preserved** for history and audit; only the decision deadline is new. |
| CRM-R-62 | An offer that receives **no response by its deadline expires**, and the next eligible customer is promoted. |
| CRM-R-63 | A sales manager may **extend a decision deadline**, and a reason must be recorded. |
| CRM-R-64 | A declined-after-viewing customer receives a **full £99 refund** subject to the agreed booking terms; no administrative deduction applies unless a separate cancellation policy permits it. |
| CRM-R-65 | A refund is **idempotent** — retrying cannot pay twice — and the payment is marked refunded **only after Stripe confirms**. |
| CRM-R-66 | A declined customer **may rejoin, but only at the back**: a new booking, a new £99 payment, a new timestamp. Previous priority is never restored. |
| CRM-R-67 | The previous booking **remains in the historical record** after a refund; it is never deleted. |
| CRM-R-68 | **Stripe is used for online £99 refunds only.** Bank transfer and other methods are recorded as payments and refunded out-of-band with staff authorisation. |
| CRM-R-69 | A **non-Stripe payment is never refunded through Stripe**; attempting it is refused. |
| CRM-R-70 | Notifications use **both SMS and email**, routed by purpose: SMS for urgent viewing updates, changes, availability and time-sensitive offers; email for confirmations, payment and refund confirmations, and detail. |
| CRM-R-71 | Notifications respect the customer's **contact preference and communication permissions**, and every attempt records delivery status and failure. |
| CRM-R-72 | The **responsible salesperson is alerted internally** in addition to any customer notification. |
| CRM-R-73 | FIFO ordering uses the **original successful booking timestamp**, never a later edit. |
| CRM-R-74 | If **every eligible customer declines or their offer expires**, the vehicle returns to `In Stock`. |
| CRM-R-75 | When a vehicle is sold, **each outstanding booking and payment is reviewed individually**; no automatic refund is issued without checking its terms and payment status. |
| CRM-R-76 | Full booking, payment, refund, notification and status-change **history is preserved** for audit. |
| CRM-R-77 | A customer who **proceeds** is moved into the sales negotiation and deal process. |
| CRM-R-78 | **Hot leads are highlighted to sales managers but never silently alter queue priority.** |

### 4.1b Appointment dates can be moved, order cannot — except by a manager

> *"if any buyer is very eager to buy the car, sales person can change the viewing for him to some before
> dates. Or dates of the customers preferences. the main target is to sell the car."*
>
> *"Need to have the ability to manually changing the reservation que by the sales manager. Important."*

| ID | Rule |
|---|---|
| CRM-R-36 | A salesperson may move any customer's **appointment date and time**, including earlier, to fit the business's goal of selling the car. |
| CRM-R-79 | Changing an appointment date **does not change queue position**. |
| CRM-R-80 | **A sales manager may manually change queue order**, because the business requires it. The change records the actor, the previous order, the new order, the timestamp and a reason. |
| CRM-R-81 | A manual reorder **requires the `sales.reorder_queue` capability**, which is not granted to representatives by default. |
| CRM-R-82 | A reorder produces a **queue history entry** visible to the manager and the affected customers' records, so a displaced customer's position change is explainable. |
| CRM-R-83 | The system **does not hide a reorder**: the affected customers' new positions are recomputed and their notifications reflect reality. |
| CRM-R-84 | Moving a date earlier is surfaced in the diary, because it may collide with another appointment. |

**I recommended that reps never reorder, and that has been overruled — correctly.** The business wants the
sales manager to be able to prioritise, and the person accountable for selling the car should be able to do
so. What I have kept is the **evidence** (`CRM-R-80`, `CRM-R-82`): a reorder is recorded with a reason and the
displaced customer's position change is explainable. `CRM-R-35` (never editable by hand) is **withdrawn**.

**The distinction that survives:** a *salesperson* moves dates; a *manager* may move order. That keeps the
flexibility the client asked for while keeping the ability to reorder where accountability sits.

### 4.1c Lead temperature — cold, warm, hot

> *"we can add status of those lead from cold, warm, to hot."*

| ID | Rule |
|---|---|
| CRM-R-40 | A lead or booking carries a **temperature**: `COLD`, `WARM`, `HOT`. |
| CRM-R-41 | Temperature is worked out from the lead's own activity, and a person can set it by hand for 7 days, with the actor and timestamp recorded (`MD-18`; thresholds approved and built 2026-12-29, `ADR-149`). It is never inferred from the AI score. |
| CRM-R-98 | Temperature is shown in the diary and the lead list, as text with colour — never colour alone. |
| CRM-R-99 | Temperature change is audited, and a change from hot to cold requires a reason. |
| CRM-R-85 | **Hot leads are highlighted to sales managers**, as a review signal, without changing queue priority. |

**Why `CRM-R-41` matters:** the AI conversion likelihood already exists (`CRM-R-44`/`ADR-054`). If temperature
were derived from it, the two would be confused and the human judgement — which is the more reliable one —
would disappear. Temperature follows recorded activity and a person's assessment; the AI score is a hint beside it.

**`CRM-R-85` is the line between a signal and a rule.** Highlighting a hot lead is useful management
information. Letting it reorder the queue would make a subjective assessment silently override a customer's
place, which is exactly what `CRM-R-78` forbids.

### 4.2 Invoice integration

| ID | Rule |
|---|---|
| CRM-R-23 | Raising an invoice selects an **existing customer profile**, or creates one, without re-typing details the lead already captured. |
| CRM-R-24 | The invoice records which lead or leads it originated from, so a sale is attributable to a channel. |
| CRM-R-25 | Part-exchange details already recorded on the booking or PX record are **deducted from the final price** at their agreed value, not re-entered. **Confirmed 2026-12-05** (`M-PAYMENT` `PAY-R-7`). |
| CRM-R-26 | A customer profile created from a lead is the same record used by sales, invoicing and after-sales — there is one customer table. |
| CRM-R-26a | Any discount applied to a deal is **deducted from the final price** and shown as its own line (`PAY-R-8`). |
| CRM-R-26b | Both **cash and bank transfer** are accepted payment methods; a deal may use several payments of different methods (`PAY-R-12/13`). |

## 5. Conversations, AI assist and summarisation

> *"Client asked to store all the conversation and integrate AI so we can easily identify if that conversation
> can lead to a confirmed sale, also summarize the conversation."*

| ID | Rule |
|---|---|
| CRM-R-96 | Every inbound and outbound message on a lead is stored — channel, direction, actor, timestamp, body, attachments. |
| CRM-R-97 | SMS and WhatsApp conversations attach to the lead and the customer, and are visible in one timeline. |
| CRM-R-122 | **Added 2026-12-31 (`ADR-161`).** A WhatsApp message never goes to a customer Cargem is not certain of: with two customers on one number, a hidden number or a number given to somebody else, the chat waits for a person, in WhatsApp Intake (`CRM-R-127`). |
| CRM-R-123 | A WhatsApp chat follows its lead: whoever has the lead reads all of it and answers; Sales Managers, Sales Controllers and System Admin see every chat. |
| CRM-R-124 | WhatsApp after won or lost stays on that lead for 30 days; **New lead from this chat** starts another. *Until 2026-12-31, 15:36, an unknown number made a customer and a lead by itself; now `CRM-R-127`.* |
| CRM-R-126 | **Added 2026-12-31 (`ADR-165`).** What staff write in WhatsApp Business on the phone that shares Cargem's number is on the customer's lead too, as *From the phone*. It opens no lead and brings none back; to somebody Cargem does not know, it shows once they answer. |
| CRM-R-125 | Messages and the files customers send are kept permanently. The one exception is `CRM-R-129`. |
| CRM-R-127 | **Added 2026-12-31 (`ADR-170`, user 15:33 and 15:36).** WhatsApp from a number no customer has makes nothing by itself. It waits in WhatsApp Intake until a Sales Manager, Sales Controller or System Admin makes it a **lead**, **blocks** the person or sends it to **junk**. A lead made there gets the whole chat; if a customer has the number or email by then, they are named first. |
| CRM-R-128 | What somebody in junk or blocked writes later joins their chat there, without a notice. Both can be taken back. A customer's chat is never put in junk or blocked. |
| CRM-R-129 | Only a chat in junk or blocked can be deleted, by hand, for good and after a question: messages, files and Meta's saved calls. The audit log keeps who, when and how many. |
| CRM-R-44 | AI produces a **conversation summary** and a **conversion likelihood** as suggestions, never as facts. |
| CRM-R-45 | An AI suggestion is **advisory only** and never changes lead status, routing or price (`ADR-034`). |
| CRM-R-46 | The AI view is permission-gated separately, because conversations contain personal data. |
| CRM-R-47 | A stored conversation is retained per policy and is subject to a data-subject request; raw content is never used to train a model without a recorded decision. |

**Judgement — `CRM-R-44/45` is the line that must hold.** "Will this conversation convert?" is a genuinely
useful signal for a sales manager, and it is also the kind of score that quietly becomes a target if it is
allowed to drive assignment or pricing. Keeping it advisory, visible as a suggestion with its reasoning,
preserves the value and avoids turning a heuristic into an invisible rule.

## 6. The vehicle record tabs (confirmed from the captures)

The screens confirm the tabbed vehicle record and fill in the tabs that were previously unspecified:

| Tab | Content |
|---|---|
| **Info** | Identity, compliance, mechanical, keeper, service history, dimensions, transport actions, tasks |
| **Invoice** | Pricing, deductions, payments, customer, invoice-to-company, admin fee, warranty, finance, part-exchange, print and status actions |
| **DB** (Deal Builder) | Cash price, add-on products, PX/deposit, amount to finance, APR, 36/48/60-month payments, notes, finance partner logos, reset |
| **Veh Data** | Specification and MOT history from the due-in lookup |
| **Spec/MPI** | Equipment matrix, MPI status, retail rating, price position, Autotrader quota |
| **Leads** | Per-vehicle leads with category, date, time, name, assigned, status; tasks panel; PPC flag; labour time |
| **Notes** | Attributed, timestamped notes |
| **T/K Log** | Transport log (moves) and key log (in/out) |
| **Docs Log** | The purchase document pack captured at New In |
| **Marketing** | Price history with deltas, retail rating, price position, gross profit, days metrics, Autotrader quota, PPC, per-vehicle leads and tasks |
| **Admin** | Tax point, vehicle, sundries, USL funding, profit/loss, WIP list, and the action bar |

### 6.1 The tabs the client explicitly described

| ID | Rule |
|---|---|
| CRM-R-53 | Every tab carries a **notes section**, attributed and timestamped. |
| CRM-R-92 | **T/K Log** shows vehicle movements and key in/out movements, each attributed. |
| CRM-R-93 | **Docs Log** preserves the documents captured while the car was New In, read-only after handover. |
| CRM-R-94 | **Marketing** provides a price-change history and lets the marketing team adjust the price, with each change attributed and dated. |
| CRM-R-95 | **Admin** exposes the financial and operational controls, permission-gated. |

### 6.2 Marketing: the price-change history

The capture shows a price ledger — £10,948 (02/09), £10,900 (15/09, −£48), £10,863 (29/09, −£37),
£10,778 (15/10, −£85), £10,590 (26/10, −£188), £10,652 (10/11, +£62) — each with a signed delta and a
`Last Modified By` stamp, a running total (+/− £296), and the current Autotrader quota.

| ID | Rule |
|---|---|
| CRM-R-54 | A price change records old value, new value, signed delta, actor and timestamp. |
| CRM-R-55 | The delta and the running total are derived, never entered. |
| CRM-R-56 | The marketing team may adjust price without touching other pricing fields, subject to its own capability. |
| CRM-R-57 | A price reduction beyond a configured threshold requires approval, reusing the existing discount-approval path. |

**Judgement — `CRM-R-57` matters.** Letting marketing cut price freely is how margin evaporates quietly. A
threshold with approval keeps the flexibility the client wants while keeping the director in control of the
expensive decisions.

### 6.3 Marketing statistics

The captures show a Stats panel: date of purchase, vehicle on site, pictures taken, live on AutoTrader, then
days-to-site, onsite-to-images, onsite-to-live, and purchase-to-live.

| ID | Rule |
|---|---|
| CRM-R-58 | The four milestone dates are recorded as events, and the derived intervals are computed. |
| CRM-R-59 | These intervals are reportable per vehicle and as an average, because they measure how fast a car reaches the market. |

## 7. Funded stock returning to the Due-In list — a new priority rule

> *"If some cars are on finance and they are in stock for less than 120 days, and they are sold, those cars
> will fall in the Due-In list with the highest priority as the finance company needs to be paid. Also if those
> cars are not sold and it is close to 120 days they also fall in due in."*

This closes `OD-DUE-12` and turns the 120-day funding rule into an operational queue.

| Trigger | Appears in | Priority |
|---|---|---|
| Funded car **sold** before 120 days | Due-In list, as a settlement action | **Highest** — the funder must be paid |
| Funded car **unsold** and approaching 120 days | Due-In list, as a warning | High |
| Funded car past 120 days | Due-In list, overdue | Highest, flagged |
| Own-cash car (`Cargem`, `Wallet`) | Never | — |

| ID | Rule |
|---|---|
| CRM-R-86 | A funded vehicle appears in the Due-In worklist when it is sold, so the funder settlement is actioned. |
| CRM-R-87 | A funded vehicle appears as a warning in the same list at a configured threshold before the funding deadline. |
| CRM-R-88 | The list sorts funded settlements above every other due-in row. |
| CRM-R-89 | The item is a **settlement task**, not a new purchase — it does not create a vehicle or a purchase record. |
| CRM-R-90 | Settlement records the amount paid to the funder, the date and the actor. |
| CRM-R-91 | A funded car past its deadline is flagged overdue and reported, because exceeding it has a cost. |

**Judgement — `CRM-R-89` is the one that keeps the data clean.** The funded car already exists as a stock
vehicle with a purchase. Pushing it into "Due-In" must not create a second vehicle or a second purchase; it is
a **tasks list that includes settlement work**, surfaced where the buying team already looks.

## 8. Data model (draft)

| Entity | Purpose |
|---|---|
| `lead_sources` | Source catalogue with weight, active flag, adapter reference |
| `leads` | One enquiry: source, external reference, vehicle, customer, raw payload, status, owner |
| `lead_assignments` | Assignment history: lead, from, to, actor, reason, timestamp |
| `lead_messages` | Conversation store: channel, direction, actor, body, attachments |
| `lead_ai_insights` | Summary and conversion likelihood, model, version, confidence |
| `customers` | **Existing entity** — extended, not duplicated |
| `customer_vehicles` | Interest link: customer ↔ vehicle, with the lead that created it |
| `bookings` | Existing booking entity, split by kind (viewing vs reservation) |
| `price_history` | Already specified; gains actor and approval |

**Reused, not duplicated:** `customers`, `bookings`, `vehicles`, `tasks`, `notes`, `stored_files`,
`vehicle_movements`. The CRM module adds leads and conversations; it does not add a second customer.

## 8.1 The lead detail page

A salesperson opens a lead from the board (`FROM BOARD → LEAD`) and works it from one screen. The client's
description, and what each part means:

| Panel | Contents | Rules |
|---|---|---|
| **Customer** | Name, phone, email, the vehicle(s) of interest, lead source, temperature | Contact details are the customer's, not a copy; editing here edits the customer |
| **Vehicle** | Make, model, variant, VRM, VIN, price, status, location — read-only from inventory | The CRM depends on inventory for **display only** this phase (`ADR-087`) |
| **Communication** | Tabs for **Send email**, **WhatsApp**, **Log note**, **Activities**; a chronological timeline below | Every outbound message is recorded with channel, direction, actor and timestamp |
| **Activity** | Scheduled calls, emails, meetings, tasks with due time and owner | `ACT-R-*`; overdue is visible |
| **Outcome** | Advance stage, or **Mark lost** with a reason | `LEAD-R-20…25`; Lost leaves the board |
| **Invoices** | The vehicle VRM and the customer details, with editable **vehicle price**, **total deposit** and **total due**, a **Generate PDF** action, and the mandatory-field check before generation | `CRM-R-117…121`; a provisional document, not the statutory invoice (`ADR-090`) |

| ID | Rule |
|---|---|
**As built 2026-12-15 (`ADR-099`).** The Communication panel is one timeline with a comment box and three send
buttons, not tabs; email follows `CRM-R-102/103`; SMS and WhatsApp are recorded only until `OD-INT-7`; the
Activity panel (scheduled activities) and the Vehicle, Invoices panels are not built yet.

**As built 2026-12-29 (`ADR-158`).** The lead screen is a workspace: customer, cars, other enquiries and notes on the left; tabs for
Timeline, WhatsApp, Documents, Appointments and Quotes & deals on the right (`UI_UX_SPECIFICATION` section 11.2). The Timeline meets
`CRM-R-105` and `CRM-R-108` in one list. The Vehicle and Invoices panels are still not built.

| CRM-R-101 | The lead screen shows customer contact details, the vehicle of interest and the full communication history without leaving the page. |
| CRM-R-102 | Email is sent **from the salesperson's own address** (`ADR-085`); the sender address comes from their profile, never from a free-text field. |
| CRM-R-103 | A salesperson without a sender address configured **cannot send email**; the screen says why rather than failing at send. |
| CRM-R-104 | A reply received outside the system is **logged by the salesperson** with direction `INBOUND`, the channel, the body and the timestamp. |
| CRM-R-105 | Every outbound message and every logged reply appears in one chronological timeline, newest last, with actor and time. **2026-12-29 (`ADR-158`):** on a tablet and a phone, where the page itself scrolls, the lead's Timeline is newest first. |
| CRM-R-106 | A note is attributed and timestamped; notes are never editable by anyone other than their author, and never deleted. |
| CRM-R-107 | Marking a lead lost requires a reason and removes it from the board immediately, without deleting history. |
| CRM-R-108 | The activity panel is the audit view for the lead: stage changes, messages, notes, assignments and outcomes all appear, in order. **2026-12-30 (`ADR-158`):** also the finance steps, and documents shared by a link or cancelled. |
| CRM-R-109 | The screen states the stage's maximum days and days remaining, so the salesperson sees the same clock the manager is alerted on. |
| CRM-R-110 | A lead flagged **do not contact** hides the send actions and states the reason. |
| CRM-R-111 | **Mark as Lost** is a dialog, not a status change: the reason is a dropdown from the configured list and is **required**, the comment is optional, and the dialog links to the lost-reasons settings page for anyone holding `crm.configure`. A reason may never be free text alone. |
| CRM-R-112 | The lead's history is **one feed with filtered tabs** — All, Activities, Notes, Emails, Files, Documents, Invoices, Changelog — not eight separate stores. Every event names its actor and time. |
| CRM-R-113 | The **Changelog** tab shows field, previous value, new value, actor and time. It reads the `change_log` engine (`ADR-040`), which is **not yet built**; until it is, the tab is absent rather than empty. |
| CRM-R-114 | The email compose panel has **From** (the rep's profile address, read-only), **To** (prefilled from the lead), Subject, a template picker, an **insert-field picker limited to the automation whitelist**, a body, and the rep's signature. |
| CRM-R-115 | A **signature belongs to the user profile**, not to a template: two reps sending the same template sign differently. |
| CRM-R-116 | Attachments in the compose panel come from the lead's **existing files and documents**. The composer does not create a second document store. |
| CRM-R-117 | The **Invoices** tab shows the vehicle **VRM** and the customer's details, taken from the lead — never re-typed. |
| CRM-R-118 | For this phase it carries **three editable amounts**: vehicle price, total deposit and total due. They are typed, stored against the lead and shown with their last edit time and actor, because nothing yet computes them (`ADR-090`). |
| CRM-R-119 | **Generate PDF** renders those four facts — customer, VRM, price, deposit, due — into a document from a template, so the wording and layout are configuration, not code (`FR-DOC-001`). |
| CRM-R-120 | This document is **provisional and clearly labelled as such**. It is **not** the statutory invoice: that still requires a zero balance and the payment module (`ADR-077`, `ADR-060`). The tab must never present itself as a tax invoice. |
| CRM-R-121 | Generation requires the **mandatory fields**: customer name, address, phone, vehicle price and due date. Until they are complete the tab is editable and shows what is missing; once generated, the amounts become **read-only**, and a later change is a **new version** rather than an edit (confirmed 2026-12-10). |

**The screenshots changed three things and confirmed four.** Confirmed: lost reasons are managed in company
settings, a reason is required and a comment is optional, labels are name-plus-palette-colour, and history is
tabbed. Changed: the lost dialog now has an explicit contract (`CRM-R-111`), the history tabs are named and
`Changelog` is recorded as blocked on `change_log` (`CRM-R-113`), and the composer's "insert field" is defined
as the *same* placeholder whitelist used by automations — one list, two surfaces (`CRM-R-114`).

**Do not build a second placeholder engine for the composer.** If the composer and the automation templates
accepted different fields, a template would render in one and fail in the other, and nobody would know which
sent the message.

**Why the sender address is not a form field.** If a rep could type any address, the dealership would be sending
mail from addresses it does not control, and a reply would go somewhere nobody reads. It is profile data, set
once by the administrator.

**Unofficial replies are still evidence.** `CRM-R-104` exists because the phase is **outbound only**: the rep
pastes the customer's reply so the next person can see it. It is manual, and honest about being manual.

## 9. Permissions

The implemented catalog (55 codes at `V22_71`; it was 44 until 2026-12-17) is listed in [SECURITY_DESIGN §4.2](../../architecture/SECURITY_DESIGN.md).
CRM uses `crm.view_lead`, `crm.assign_lead`, `crm.move_lead`, `crm.manage_activity`, `crm.configure` and, for customers' WhatsApp chats, `whatsapp.use`.

**Earlier drafts of this section named ten capabilities that do not exist** (`crm.lead.view`, `crm.lead.assign`,
`crm.lead.create`, `crm.lead.distribute`, `crm.lead.view_all`, `crm.customer.view`, `crm.customer.manage`,
`crm.conversation.view`, `crm.ai.insight.view`, `marketing.price.change`). They are recorded here as withdrawn,
not as a parallel catalog: a capability that is not in the catalog denies everyone, and two naming schemes for
the same decision is how a permission model rots. Sending a message is `Q-023`.

## 10. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-CRM-1 | Which lead sources are live today, and what are the real conversion rates per source? | The weights seed from real data, not guesses |
| OD-CRM-2 | How is a **manual** lead weighted when there is no source? | Round-robin fairness |
| OD-CRM-3 | Are the two controllers equal, or does each own a specific set of sources? | Routing model |
| OD-CRM-4 | **Answered 2026-12-05:** *"All reservation will take 99."* A **reservation** takes the £99; a **viewing** takes nothing. `BOOK-R-1` stands for the reservation kind only. | **Closed** |
| OD-CRM-5 | **Answered 2026-12-05:** through a provider — **Twilio or Meta Cloud API**. Both sit behind one `WHATSAPP` adapter, so the provider is configuration, not a code change. | **Closed** |
| OD-CRM-6 | Which mailbox(es) produce leads, and is parsing reliable enough to automate? | Email intake design |
| OD-CRM-7 | **Answered 2026-12-05:** store **only the actual conversation the client had** — no inferred or synthetic history — and **AI reviews the conversation only**. The retention *period* still needs a number (`OD-RSV-9`). | **Closed in part** |
| OD-CRM-8 | Should the AI conversion score be visible to representatives, or only to managers? | It becomes a target if reps can see it |
| OD-CRM-9 | What threshold triggers a price-reduction approval? | `CRM-R-41` |
| OD-CRM-10 | At how many days before the funding deadline should the warning appear? | `CRM-R-45` |
