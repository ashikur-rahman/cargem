# Module: CRM, Leads and Lead Routing

> **Owner:** Product & Engineering
> **Canonical artefacts:** lead sources and weighting, routing rules, customer profile creation, conversation store, AI assist, the vehicle-record tabs
> **Status:** Draft for client review — walkthrough (2026-12-05)
> **Related:** [M-BOOKING](./M-BOOKING.md) · [M-NEW_IN](./M-NEW_IN.md) · [M-DUE_IN](./M-DUE_IN.md) · [PRODUCT_REQUIREMENTS §6.18](../PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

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
| CRM-R-5 | A controller can only see and reassign leads within their own team. |
| CRM-R-6 | A representative sees only leads assigned to them. |
| CRM-R-7 | Routing rules are configuration: a new source, a new team, or a new weight is data. |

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
| CRM-R-15 | A new lead from an existing customer **links to the existing profile**; it does not create a duplicate. |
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
| CRM-R-35 | Queue order is **never editable by hand**; an eager buyer is helped by moving the *appointment date*, not by jumping the queue (CRM-R-37). |

**Judgement — the queue is the model, and it is better than what I had.** My `PRIMARY`/`SECONDARY` split
allowed several deposits but left the second customer in limbo: the system knew they were waiting but had no
rule for what happened when the first declined. The client's version answers that — the queue advances, the
refund is automatic, and the next customer is promoted without anyone remembering to do it. That is the
difference between storing a wait-list and running one.

### 4.1b Appointment dates can be moved, order cannot

> *"if any buyer is very eager to buy the car, sales person can change the viewing for him to some before
> dates. Or dates of the customers preferences. the main target is to sell the car."*

| ID | Rule |
|---|---|
| CRM-R-36 | A salesperson may move any customer's **appointment date and time**, including earlier, to fit the business's goal of selling the car. |
| CRM-R-37 | Changing an appointment date **does not change queue position**. A customer who books first stays first even if someone else views sooner. |
| CRM-R-38 | A date change is recorded with actor, previous value, new value and a reason. |
| CRM-R-39 | Moving a date earlier is surfaced in the diary, because it may collide with another appointment. |

**Judgement — separating *when they view* from *where they stand* is the rule that keeps this fair and
workable.** The client's goal is to sell the car, so dates must be flexible. But if rescheduling also
reordered the queue, a rep could quietly move a preferred customer to the front by booking them an earlier
slot — and the customer who has waited longest would lose their place without knowing. `CRM-R-37` allows the
necessary flexibility while keeping the promise the queue makes.

### 4.1c Lead temperature — cold, warm, hot

> *"we can add status of those lead from cold, warm, to hot."*

| ID | Rule |
|---|---|
| CRM-R-40 | A lead or booking carries a **temperature**: `COLD`, `WARM`, `HOT`. |
| CRM-R-41 | Temperature is set by a person, with the actor and timestamp recorded; it is never inferred from the AI score. |
| CRM-R-42 | Temperature is shown in the diary and the lead list, as text with colour — never colour alone. |
| CRM-R-43 | Temperature change is audited, and a change from hot to cold requires a reason. |

**Why `CRM-R-41` matters:** the AI conversion likelihood already exists (`CRM-R-29`/`ADR-054`). If temperature
were derived from it, the two would be confused and the human judgement — which is the more reliable one —
would disappear. Temperature is a person's assessment; the AI score is a hint beside it.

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
| CRM-R-27 | Every inbound and outbound message on a lead is stored — channel, direction, actor, timestamp, body, attachments. |
| CRM-R-28 | SMS and WhatsApp conversations attach to the lead and the customer, and are visible in one timeline. |
| CRM-R-29 | AI produces a **conversation summary** and a **conversion likelihood** as suggestions, never as facts. |
| CRM-R-30 | An AI suggestion is **advisory only** and never changes lead status, routing or price (`ADR-034`). |
| CRM-R-31 | The AI view is permission-gated separately, because conversations contain personal data. |
| CRM-R-32 | A stored conversation is retained per policy and is subject to a data-subject request; raw content is never used to train a model without a recorded decision. |

**Judgement — `CRM-R-29/30` is the line that must hold.** "Will this conversation convert?" is a genuinely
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
| CRM-R-33 | Every tab carries a **notes section**, attributed and timestamped. |
| CRM-R-34 | **T/K Log** shows vehicle movements and key in/out movements, each attributed. |
| CRM-R-35 | **Docs Log** preserves the documents captured while the car was New In, read-only after handover. |
| CRM-R-36 | **Marketing** provides a price-change history and lets the marketing team adjust the price, with each change attributed and dated. |
| CRM-R-37 | **Admin** exposes the financial and operational controls, permission-gated. |

### 6.2 Marketing: the price-change history

The capture shows a price ledger — £10,948 (02/09), £10,900 (15/09, −£48), £10,863 (29/09, −£37),
£10,778 (15/10, −£85), £10,590 (26/10, −£188), £10,652 (10/11, +£62) — each with a signed delta and a
`Last Modified By` stamp, a running total (+/− £296), and the current Autotrader quota.

| ID | Rule |
|---|---|
| CRM-R-38 | A price change records old value, new value, signed delta, actor and timestamp. |
| CRM-R-39 | The delta and the running total are derived, never entered. |
| CRM-R-40 | The marketing team may adjust price without touching other pricing fields, subject to its own capability. |
| CRM-R-41 | A price reduction beyond a configured threshold requires approval, reusing the existing discount-approval path. |

**Judgement — `CRM-R-41` matters.** Letting marketing cut price freely is how margin evaporates quietly. A
threshold with approval keeps the flexibility the client wants while keeping the director in control of the
expensive decisions.

### 6.3 Marketing statistics

The captures show a Stats panel: date of purchase, vehicle on site, pictures taken, live on AutoTrader, then
days-to-site, onsite-to-images, onsite-to-live, and purchase-to-live.

| ID | Rule |
|---|---|
| CRM-R-42 | The four milestone dates are recorded as events, and the derived intervals are computed. |
| CRM-R-43 | These intervals are reportable per vehicle and as an average, because they measure how fast a car reaches the market. |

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
| CRM-R-44 | A funded vehicle appears in the Due-In worklist when it is sold, so the funder settlement is actioned. |
| CRM-R-45 | A funded vehicle appears as a warning in the same list at a configured threshold before the funding deadline. |
| CRM-R-46 | The list sorts funded settlements above every other due-in row. |
| CRM-R-47 | The item is a **settlement task**, not a new purchase — it does not create a vehicle or a purchase record. |
| CRM-R-48 | Settlement records the amount paid to the funder, the date and the actor. |
| CRM-R-49 | A funded car past its deadline is flagged overdue and reported, because exceeding it has a cost. |

**Judgement — `CRM-R-47` is the one that keeps the data clean.** The funded car already exists as a stock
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

## 9. Permissions (draft)

`crm.lead.view` · `crm.lead.create` · `crm.lead.assign` · `crm.lead.distribute` · `crm.lead.view_all` ·
`crm.customer.view` · `crm.customer.manage` · `crm.conversation.view` · `crm.ai.insight.view` ·
`marketing.price.change` · `marketing.price.change_above_threshold`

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
