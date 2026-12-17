# Module: Booking, Diary and Part Exchange

> **Owner:** Product & Engineering
> **Canonical artefacts:** Booking specification, diary filter presets, PX valuation model, `BOOK-R-*` rules, `OD-BOOK-*` questions
> **Status:** Draft for client review — walkthrough (2026-12-04)
> **Related:** [M-NEW_IN](./M-NEW_IN.md) · [WORKFLOWS](../WORKFLOWS.md) · [PRODUCT_REQUIREMENTS §6.17](../PRODUCT_REQUIREMENTS.md) · [PARITY_MATRIX](../../engineering/PARITY_MATRIX.md)

---

## 1. Booking and Diary are one feature, two views

> *"Booking module, and diary are associated, you can think this as the same feature."*

| View | What it is |
|---|---|
| **Booking form** | The record: who, which car, when, why, for how much |
| **Diary** | A **filtered list of the same records** by date and category |

> *"they can see the list as a diary, and the top headings are some filters not separate things"*

**This corrects an earlier misreading of mine.** I recorded the diary's fifteen tabs as separate screens.
They are **filters over one list**: `Today's Summary`, `Tomorrow's Summary`, `Leads`, `Follow Up`,
`Viewing`, `Delivery/Handover`, `Recalls`, `Williams/GardX`, `+14 Days`, `−14 Days`, `Workshop`,
`Interviews`, `Wanted`, `All Future`, `All Past`.

**Why it matters for build:** fifteen screens would be fifteen sets of loading, empty, error and permission
states. One list with a filter bar is a fraction of the work and behaves consistently.

## 2. The booking flow

> *"if any customer want to book for viewing or test drive the car, he talk with dealer agent and book for
> a date and time to review the car for £99 and they put the car in reserve for 2 days"*

```
Car is In Stock
   → customer talks to a sales rep
   → BOOKING: date, time, category (viewing / test drive)
   → £99 taken
   → vehicle RESERVED for 2 days
   → customer attends → viewing, test drive, PX, deposit, sale … or no-show
```

### 2.1 The £99 and the two-day hold

This is the first place in the programme where **money and a state change happen together**.

> **Amended 2026-12-05 (ADR-052, `OD-CRM-4`).** A booking is now one of **two kinds**, and only one of them
> holds the car. The client has confirmed that **a car may be booked for viewing by several customers**, so
> a viewing appointment must not reserve it. `BOOK-R-1` and `BOOK-R-3` below therefore apply to a
> **reservation booking** (deposit taken), not to a viewing. See `M-CRM` `CRM-R-19…22`.

| ID | Rule |
|---|---|
| BOOK-R-1 | A **reservation booking** takes a £99 payment and reserves the vehicle for two days, in **one transaction**. A **viewing booking** takes no hold and never blocks another customer's viewing. |
| BOOK-R-2 | The amount and the hold duration are **configuration**, not literals. |
| BOOK-R-3 | A reservation booking holds the vehicle through the **existing reservation mechanism**, so `RESERVED`, the expiry job and the release path are reused, not duplicated. |
| BOOK-R-4 | If the booking is cancelled or the customer does not attend, the reservation is released and the £99 follows `OD-BOOK-1`. |
| BOOK-R-5 | If the booking converts to a sale, the £99 is **deducted from the final price** — not merely recorded. **Confirmed 2026-12-05** (`M-PAYMENT` `PAY-R-9`). |

**Judgement — reuse the reservation, do not invent a "booked" status.** The vehicle already has `RESERVED`
with expiry, a release path and a concurrency guard (`ux_reservation_active_vehicle`). A booking is a
*reservation with a short expiry and a payment attached*. A second "booked" state would mean two ways for a
car to be held, and eventually a car held twice.

**The conflict to resolve:** `OD-003` records a **7-day** default reservation expiry; a booking holds for
**2 days**. Both must be settings, and the shorter one belongs to the booking path (`OD-BOOK-2`).

### 2.2 The booking record (from the capture)

| Area | Fields |
|---|---|
| Appointment | **Category**, **Date**, **Time**, **Advert Source**, **Status** |
| Ownership | **Created By** + timestamp, **Assigned To** |
| Confirmation | **Booking Confirmed** yes/no, with confirming actor and timestamp |
| Attendance | **Customer On Site** yes/no |
| Customer | Title, First, Surname, Mobile, Email, Home Tel, Work Tel |
| Actions | **Copy Customer to Invoice**, **Email IDD** |
| SMS | Ten named templates with per-message send state |
| Outcome | **Sale Conversion** yes/no |
| Notes | Free text |
| PX | **Add PX Vehicle for valuation** with VRM lookup, plus "PX's Related to this vehicle" |
| Vehicle rail | VRM, make/model/variant, colour, mileage, date registered, fuel, transmission, type, stock no, photo |

| ID | Rule |
|---|---|
| BOOK-R-6 | A booking records category, date, time, advert source, status, creator and assignee. |
| BOOK-R-7 | **Booking Confirmed** and **Customer On Site** are separate booleans, each attributed — confirmation is not attendance. |
| BOOK-R-8 | Each of the ten SMS templates records whether and when it was sent, so "did we remind them?" is answerable. |
| BOOK-R-9 | Sale Conversion is recorded on the booking, so the enquiry-to-sale funnel is measurable. |
| BOOK-R-10 | A booking belongs to one vehicle and one customer; a customer may hold bookings on several vehicles. |

**Judgement on `BOOK-R-7`:** collapsing confirmation and attendance into one status loses the most useful
operational fact — *how many confirmed customers actually turned up*. That is the number a sales manager
needs to judge the diary.

### 2.2a What the individual booking screen shows (confirmed 2026-12-06)

Clicking a car in the diary opens that booking. The capture confirms five regions:

| Region | Contents |
|---|---|
| **Vehicle rail** (left) | VRM plate, VRM Lookup, make, model, variant, colour, mileage, date registered, fuel, transmission, type, stock no., and **Vehicle Info** |
| **Appointment** (centre top) | Category, Date, Time, Advert Source, Status, **Created By** with timestamp, **Assigned To**, **Booking Confirmed** (Yes/No with actor and timestamp), **Customer On Site** (Yes/No), **Copy Customer to Invoice** |
| **Customer** (centre) | Title, First Name, Surname, Mobile, Email, Home Tel, Work Tel |
| **SMS Options** | Ten named templates, each with a send-state indicator |
| **Sale Conversion** | Yes/No |
| **Notes** | Free text, **with author and timestamp on every entry** |
| **PX** (right) | **Add PX Vehicle for valuation** with VRM and a **+** action, and **PX's Related to this vehicle** — the list of PXs attached |

| ID | Rule |
|---|---|
| BOOK-R-51 | Opening a diary row opens the booking for that vehicle, showing appointment, customer, SMS state, notes, sale conversion and the attached part exchanges on one screen. |
| BOOK-R-52 | **Booking Confirmed** and **Customer On Site** each record the specific flag, the actor and the timestamp — not just a boolean. |
| BOOK-R-53 | Every **note** is attributed to its author with a timestamp and shown in chronological order; a note is never anonymous. |
| BOOK-R-54 | **PX is associated *and* independent.** A booking may carry **several** PXs, listed under "PX's related to this vehicle"; and a PX can exist without a booking (`BOOK-R-36`). |
| BOOK-R-55 | **Copy Customer to Invoice** carries the customer details to the invoice document without re-entry. |
| BOOK-R-56 | The ten SMS templates are reference data with per-template send state; `Aftersales Confirmation` and `Prep Centre Address` are dealer-operational messages, not customer sales messages, and are distinguished as such. |

**`BOOK-R-54` is the sentence the client emphasised** — *"Part Exchange or PX is an associated as well as an
independent feature"*. Both halves matter: a customer may part-exchange against a *different* car later, and a
PX taken on spec (a walk-in valuation) is not tied to any booking. Modelling PX as a child of booking alone
would make the walk-in case unrecordable; modelling it as fully independent would lose the attachment the
screen shows.

**`BOOK-R-56` is a small but real distinction.** `Aftersales Confirmation` and `Prep Centre Address` are sent
to the *dealer* or about operations, not to the customer about their viewing. Mixing them with customer
messages would make "did we confirm the viewing?" unanswerable.

### 2.3 Categories (confirmed vocabulary, 2026-12-06)

> **Corrected from the capture.** An earlier draft of this section grouped categories from assumption. The
> dropdown groups are now read directly from the live screen, and several entries I had invented
> (`N T U`, `Cancelled`, `Wanted`) are **not visible in it**. The visible list ends at `Sold`, and the
> dropdown has a scrollbar, so more may exist below — recorded as `OD-BOOK-11` rather than guessed.

| Group (separator in the picker) | Categories |
|---|---|
| **Enquiry** | Lead, Follow Up, Viewing, Delivery, Customer Called, Call Customer |
| **Appointment** | Appointment, Interview |
| **Recall** | Recall Dropoff, Recall Pickup |
| **Workshop** | Job To Do, Warranty, Extended Warranty, Non Warranty Work, Service, MOT |
| **Outcome** | Deposit, Sold |

| ID | Rule |
|---|---|
| BOOK-R-11 | Category is reference data with a **group**, so the picker is organised and reporting rolls up. |
| BOOK-R-12 | Categories are workspace-wide, so a group owner can compare across sites. |
| BOOK-R-11a | The picker renders **group separators**, exactly as the live system does — the grouping is part of the vocabulary, not decoration. |
| BOOK-R-11b | The category list is **ordered**, not alphabetical; the order is the business's scanning order and is reference data. |

**The five groups are the real insight here.** They are not cosmetic: they map to the five different things
this one record type is used for. An **enquiry** is a phone call or a lead. An **appointment** is a slot in
the day. A **recall** is a two-part workshop visit. **Workshop** categories are bookings of the car, not of a
customer. **Outcome** is how the enquiry ended. That is why `BOOK-R-11a` matters — flattening the list loses
the distinction that makes the diary filterable at all (see §3.2).

**Judgement on the outcome overlap:** `Deposit` and `Sold` are outcomes, so "how many viewings this week"
must filter by category rather than assume every row is an appointment (`OD-BOOK-5` still asks whether
outcomes should move to their own field).

### 2.4 Advert sources (confirmed vocabulary)

`External Finance`, `Facebook`, `Google Search`, `Gumtree`, `Instagram`, `Local`, `Midland Credit`,
`motors.co.uk`, `RAC Cars`, `Social Media`, `TikTok`, `Trade Off`, `Zuto`, `Recommendation`,
`Return Customer`, `Walk In`, `Direct Web`, `Other`.

| ID | Rule |
|---|---|
| BOOK-R-13 | Advert source is reference data, editable — channels change faster than releases. |
| BOOK-R-14 | Every booking records its advert source, so cost-per-sale by channel is reportable. |

**Commercial point:** this list is the marketing measurement system. Without it, spend on AutoTrader or
TikTok cannot be judged. P1 for that reason, not cosmetic.

## 3. The Diary

### 3.1 What the list shows

Grouped by category heading with a count (`Viewing (3)`, `Warranty (19)`, `Follow Up (1)`):

| Column | Example | Note from the capture |
|---|---|---|
| ● | Green / red dot | A leading indicator dot, left of the photo |
| Vehicle | Photo, make/model/variant, **status pill** | Pills seen: `In Stock` (green), `Reserved` (lilac), `Sold` (pink), `Deposit` (amber) |
| VRM | `SK73BZB` | |
| Assigned To | `Ashikur`, `Annyi`, `Danaal`, `Nadeem`, `Marcelo`, `Nadir`, `Kishmala`, `Direh`, `Nikki`, `Ryan`, `Thusan` | The rep, not necessarily the creator |
| Time / Date | `12:30` / `03/12/2026` | Time often blank — a date-only entry is normal |
| Customer | Name, mobile, email | All three often blank on a car-side entry |
| **Location** | `Carfixers`, `Beckton`, `Thames`, `Sold`, `Onsite`, `Wheel Repair` | **Red when off-site**; `Onsite` is large grey text spanning the row |
| Status | `Open` / `Closed` | Closed rows are greyed out |
| Key No. | `392`, `608`, `18`, `744` | Key tag number |
| Flags | Printer icon, document icon | Something to print or a document attached |
| Actions | Open, remove (✕) | |

| ID | Rule |
|---|---|
| BOOK-R-15 | The diary is one list, filtered by the fifteen headings; the heading set is configuration. |
| BOOK-R-16 | Filters cover date range and category together. |
| BOOK-R-17 | The list groups by category with a count per group. |
| BOOK-R-18 | An **off-site location** is rendered distinctly — a customer travelling to `Wheel Repair` is not arriving at the showroom. |
| BOOK-R-19 | "On site" is shown prominently so the desk sees arrivals without opening each record. |
| BOOK-R-20 | A user can filter the diary to their own appointments. |
| BOOK-R-21 | Diary reads join booking and vehicle state, so a row shows the car's current status without a second client query. |
| BOOK-R-21a | **Status is a two-value field, `Open` or `Closed`**, and a closed entry stays in the list, greyed — it is not removed. |
| BOOK-R-21b | The vehicle's **stock status is shown as a pill on the row**, so a rep sees `Sold` or `Deposit` without opening the car. |
| BOOK-R-21c | `Onsite` is a **location value**, not a separate flag; a customer who has arrived has their location set to the site. |
| BOOK-R-21d | Time is **optional**; a date-only entry is valid and sorts to the start of its day. |
| BOOK-R-21e | A row may be **car-side rather than customer-side** — a workshop or warranty entry has a vehicle and no customer name. |

**`BOOK-R-21c` reconciles something I had wrong.** The spec had "customer on site" as a boolean
(`BOOK-R-7`) *and* the capture shows `Onsite` in the Location column. They are the same fact expressed once:
when the customer arrives, location becomes the site. `BOOK-R-7`'s boolean is retained for *confirmation*
vs *attendance*, but the **display** comes from location, so there are not two competing representations.

**`BOOK-R-21e` is the operational reality.** Roughly half the rows in the captures carry no customer name —
a `Warranty` or `MOT` entry is about the car. A model that insists on a customer for every diary row would
refuse to record exactly the work the workshop needs in the diary.

### 3.1a The reverse colour signal

The captures show a **red dot** on some rows (`BMW 4 SERIES`, `CUPRU LEON`) where the rest are green.

| ID | Rule |
|---|---|
| BOOK-R-21f | The row dot distinguishes a **normal** entry from one needing attention; the meaning is configuration, and the rule is recorded rather than inferred from colour alone. |

I have deliberately not guessed what red means — it could be an overdue follow-up, an unconfirmed booking or
an unmet deposit. Recorded as `OD-BOOK-12`. Colour alone must never be the only carrier of the meaning
(`AGENTS.md` §7, and the accessibility skill's colour rule), so the UI pairs the dot with text.

### 3.2 The fifteen headings are filter presets

| Heading | Filter |
|---|---|
| Today's / Tomorrow's Summary | Date = today / tomorrow |
| Leads | Category group = enquiry, lead |
| Follow Up | `Follow Up` category |
| Viewing | `Viewing` category |
| Delivery / Handover | `Delivery` category |
| Recalls | Recall dropoff / pickup |
| Williams / GardX | Product-related |
| +14 Days / −14 Days | Date window |
| Workshop | Workshop group |
| Interviews | `Interview` |
| Wanted | `Wanted` |
| All Future / All Past | No date bound |

**Judgement:** saved filter presets, not routes. One query with a filter object; presets are configuration
so the client can add one without a release.

**Confirmed from the captures — the preset is a *tab*, and the grouping survives it.** `Leads` shows one
group; `+14 Days` shows `Viewing (1)`, `Follow Up (1)` and `Warranty (19)` stacked in one scroll. So a preset
narrows the **set**, and the category grouping is still applied **within** it. That is a two-level filter and
it should be built as one query with two grouping levels, not as fifteen separate screens.

### 3.3 The filter-by-username control

Both diary captures carry a **Filter By Username** dropdown in the header.

| ID | Rule |
|---|---|
| BOOK-R-22 | The diary can be filtered to a **named user**, independently of the category preset and date window. |
| BOOK-R-23 | The user filter defaults to the viewer's own diary where their permissions allow it, and to all where they do not. |

**This is the answer to `OD-BOOK-9` in part.** A dealer with four sites and eleven reps needs "show me Danaal's
diary" far more often than "show me Beckton's", so the user filter is primary. Site filtering is still open.

## 4. Part Exchange Query

> *"if you put the VRM in that box and click on that icon it will fetch the vehicle details, and after
> reviewing the details and fill up the form … this car is added and will be evaluated finally after
> physical check of the car"*

### 4.1 The flow

```
Customer wants to trade in
   → enter PX VRM → lookup fetches the vehicle
   → review fetched details (make, model, VIN, engine, colour, MOT history, spec)
   → complete the condition form
   → PX attached to the booking
   → PROVISIONAL value (STC) offered
   → physical inspection on the day
   → FINAL value → deducted from the car price
```

### 4.1a The evaluation screen (confirmed 2026-12-06)

Reached by entering a VRM on the booking and pressing **+**. If the vehicle is not already known, the system
**fetches it by API** and opens a new evaluation page that asks the customer questions.

```
Booking → PX box → enter VRM → press +
   → API lookup (or existing record)
   → EVALUATION PAGE: vehicle facts on the left, questions in the middle,
                      MOT history and full specification on the right
   → STC value offered → saved against the booking
```

| ID | Rule |
|---|---|
| BOOK-R-41 | Entering a VRM and pressing **+** fetches the vehicle by API when it is not already known, and opens the evaluation page directly. |
| BOOK-R-42 | The evaluation page shows, without further lookup: vehicle facts (make, model, variant, VIN, engine no., colour, engine cc, date registered) and the **related stock vehicle** being bought. |
| BOOK-R-43 | The questions are: Title, First Name, Last Name, Mobile, Email, **Condition** (graded), **Warning Lights**, **Service History**, **Logbook**, **Spare Key**, **On Finance**, Settlement, Date, Mileage, STC £, AutoTrader, WBAC, Notes, **HPI**, **Test Driven**. |
| BOOK-R-44 | MOT history is fetched and listed newest first with per-record mileage, expiry, test date, result, advisory and failure text; the record count and the mileage-anomaly and odometer-change flags are shown at the top. |
| BOOK-R-45 | The full DVLA-style specification is shown: Euro status, previous keeper count, C/O acquired, previous VRM, V5 issued, imported, tax band, 12-month and 6-month tax, CO2, NOx, driven axle, aspiration, fuel, transmission, gears, doors, body style, seats, model series. |
| BOOK-R-46 | The four destinations are present on the evaluation page: **Add to Stock**, **Add to PX**, **Purchase**, **SOR**. |

**Condition is graded `1`–`5`** — the capture shows `2 (Good)`. The grade is the single most important input
to the valuation, so it must be a controlled scale, not free text.

**Service History and Logbook are separate questions.** `Full` service history and `Yes` logbook are
independent facts; a car can have full history and no V5C. Conflating them would lose the one that stops a
sale.

### 4.1b The modification log — who changed what, when

The capture shows a **Modification Log** listing every field change on the PX record:
`Mileage 65000 → 29/10/2026 18:29:50 by rajut`, `Condition 2 (Good) → …`, `Warning Lights No → …`,
`Service History Full → …`, `Logbook Yes → …`, `Spare Key No → …`, `Finance No → …`, each with the actor and
a timestamp down to the second.

| ID | Rule |
|---|---|
| BOOK-R-47 | Every field change on a PX record is written to the field-level change log with old value, new value, actor and timestamp. |
| BOOK-R-48 | The log is visible from the evaluation page as a **Modification Log**, in reverse chronological order. |
| BOOK-R-49 | A PX record shows **Created By** and **Last Modified By** with timestamps at the foot of the page. |
| BOOK-R-50 | The log is read-only; it is evidence, not an editable history. |

**This is the field-level `change_log` already specified in `ADR-040`, applied to a screen the client cares
about.** The capture proves the requirement is real: three different people (`rajut`, `Jaspual`, `Ashikur`)
touched this one PX record within days, and the business wants to know who changed the condition grade and
the mileage — the two fields that move the valuation. No new mechanism is needed; it is the existing log,
surfaced.

### 4.2 The PX record (from the capture)

| Area | Fields |
|---|---|
| PX vehicle | VRM with lookup, make, model, variant, VIN, engine no., colour, engine cc, date registered |
| Customer | Title, First, Last, Mobile, Email |
| **Condition** | Condition grade (`3 (Average)`), Warning Lights, Service History (`Partial`), Logbook (`Yes`), Spare Key (`No`), On Finance (`No`), Settlement |
| Valuation | Date, Mileage, **STC £** (`4000`), **Autorader**, **WBAC** |
| Notes | Free text |
| Checks | **HPI** yes/no, **Test Driven** yes/no |
| MOT history | Record count, mileage anomaly, odometer change, mileage, expiry, test date, result, advisory, failure |
| Specification | Euro status, previous keeper, C/O acquired, previous VRM, V5 issued, imported, tax band, 12m/6m, NOx, driven axle, aspiration |
| Related | **Related Stock Vehicle** — the car being bought, with its price |
| Attribution | Created By, Last Modified By + timestamps |

### 4.3 The valuation — STC, AutoTrader and WBAC

| Field | Meaning |
|---|---|
| **STC £** | The value offered **subject to contract** — provisional until the physical check |
| **Autorader** | AutoTrader's indicative valuation, used as a market reference |
| **WBAC** | We Buy Any Car's indicative valuation, the benchmark the customer will quote back |

| ID | Rule |
|---|---|
| BOOK-R-22 | A PX has a **provisional** value (STC) and a **final** value after inspection; both stored, neither overwrites the other. |
| BOOK-R-23 | The customer is offered the STC figure; the final value may differ, and the difference is visible. |
| BOOK-R-24 | AutoTrader and WBAC figures are **recorded reference points**, never the price paid. |
| BOOK-R-25 | The final PX value flows into the deal as a deduction, as one cost line, not free text. |
| BOOK-R-26 | HPI result and test-driven status are recorded and shown before the final value is agreed. |
| BOOK-R-27 | MOT mileage-anomaly and odometer-change flags are surfaced prominently, because they change the valuation. |

**Judgement — the STC concept is the heart of this module.** A dealer cannot commit before seeing the car;
a customer will not commit without a number. "Subject to contract" is the honest compromise, and it must be
**visible in the data**: a provisional figure and a final figure, with the reason for any change. A single
"PX value" field could never answer *"what did we originally offer, and what did we actually pay?"* — which
is exactly the number that shows whether the desk is over-promising.

**Why three columns and not one:** the AutoTrader and WBAC figures are what the customer has already seen on
their phone. Recording them lets the desk answer *"why is your offer lower than We Buy Any Car?"* with
evidence rather than opinion.

### 4.5 The PX Query List (new screen, 2026-12-06)

A standalone list of part-exchange queries, grouped by **month with a count** (`December 2026 (2)`,
`November 2026 (47)`).

| Column | Example |
|---|---|
| Date (+ time where present) | `04/12/2026`, `03/12/2026 17:02` |
| VRM badge | `AS11FFR` with a `GB` plate marker |
| Make · Model · Variant | `PORSCHE · 911 · 3.7 911 T S SEMI-AUTO` |
| Colour | `BLACK` |
| Customer | `Mr Test Rr` — often blank |
| Mobile | `07353215427` |
| **Outcome** | `In Stock`, `Sold`, `Deposit`, `Reserved` |

| ID | Rule |
|---|---|
| BOOK-R-34 | PX queries are listed independently of the booking that created them, grouped by month, newest first. |
| BOOK-R-35 | The list shows the PX vehicle's **outcome**, which is the state of the *traded-in* car, not of the sale. |
| BOOK-R-36 | A PX query survives its booking: cancelling or completing the booking does not delete the PX record. |
| BOOK-R-37 | The PX list records the date the query was taken, and the time where one exists. |
| BOOK-R-38 | Customer name and mobile are optional on the row — a PX can be taken without a name, which is why they are often blank in the capture. |
| BOOK-R-39 | The PX Query List is filterable by month, outcome and VRM, and paged — two months already hold ~50 rows. |
| BOOK-R-40 | A PX query linked to a PX vehicle that has since entered stock shows the **same outcome** as the vehicle record; it is derived, never a second stored status. |

**This screen changes the model, and the change is important.** §4.4 said a PX may become stock; this list
shows that it does, and that the *same* list carries `In Stock`, `Sold`, `Deposit` and `Reserved` outcomes
against the traded-in car. So a PX query is not a field on a booking — it is a **long-lived record that
outlives the appointment**, and its outcome tracks the vehicle's own journey.

Roughly 50 queries in two months is four to five a day. That is a report people actually use, not an
afterthought, which is why it is specified as its own list rather than a tab.

### 4.6 What happens to the PX vehicle

Four destinations in the capture: **Add to Stock**, **Add to PX**, **Purchase**, **SOR**.

| ID | Rule |
|---|---|
| BOOK-R-28 | A PX vehicle is a **vehicle record**, not a set of fields on the deal, because it can become stock. |
| BOOK-R-29 | Taking a PX into stock creates a cost row at the agreed value, so its margin is measured like any other car. |
| BOOK-R-30 | An SOR PX has a contract and a payout obligation; it is not owned stock. |
| BOOK-R-31 | A PX attached to a booking but not yet accepted creates no vehicle record and no cost. |

**Judgement — the most consequential rule here.** In the legacy system, part-exchange details are fields on
the vehicle record. Here a PX is a car that may become stock, so it must be a vehicle. That decision is what
makes "what did we make on the car we took in part exchange" answerable at all — and `BOOK-R-29` is why: a
PX taken into stock without a cost row would show as pure profit.

## 5. Money and state — the interactions that need care

| Interaction | Rule |
|---|---|
| Booking ↔ reservation | One transaction: payment plus hold (`BOOK-R-1`, `BOOK-R-3`) |
| Booking ↔ sale | £99 carried onto the deal (`BOOK-R-5`) |
| PX ↔ sale | Final PX value is a deduction line (`BOOK-R-25`) |
| PX ↔ stock | Accepted PX becomes a vehicle with a cost (`BOOK-R-29`) |
| Booking ↔ PX | A booking may carry several PX vehicles |

| ID | Rule |
|---|---|
| BOOK-R-32 | Two simultaneous bookings for one vehicle produce exactly one success and one `409 VEHICLE_ALREADY_RESERVED` naming the existing booking. |
| BOOK-R-33 | Booking and PX operations are audited with actor, target and values; the £99 is audited as a **payment**, not a field change. |

## 6. Permissions (draft)

`booking.view` · `booking.create` · `booking.edit` · `booking.cancel` · `booking.confirm` ·
`booking.take_payment` · `booking.px.create` · `booking.px.value` · `booking.px.approve` ·
`diary.view_all` · `diary.view_own`

## 7. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-BOOK-1 | **Answered 2026-12-05:** the £99 is a **deductible deposit**, not a fee — *"the 99 gbp for reservation if have will also be deducted from the final price."* Deducted once, and only if one was actually taken (`PAY-R-9`). Refundability on cancellation remains `BD-004`. | **Closed** |
| OD-BOOK-2 | The hold is **2 days** but `OD-003` records a **7-day** default. Two hold types, or is 2 days the new default? | Two settings or one; affects the expiry job |
| OD-BOOK-3 | Is a booking required before any viewing, or can staff record a walk-in without taking £99? | Whether the £99 is universal |
| OD-BOOK-4 | Who may take the £99 and who may approve a PX final value? | Permissions and financial control |
| OD-BOOK-5 | `Deposit`, `Sold`, `N T U` are outcomes, not appointments. Separate field, or keep as categories? | Funnel reporting accuracy |
| OD-BOOK-6 | Is the STC value binding, or can it change on inspection without documented reason? | Customer dispute risk |
| OD-BOOK-7 | Are AutoTrader and WBAC figures entered by hand from the customer's phone, or fetched from an API? | Manual entry is error-prone; API adds cost |
| OD-BOOK-8 | Does `Email IDD` send an ID document request, and what is retained? | Identity verification and retention — **answered 2026-12-17:** IDD is the Initial Document Disclosure, the customer's consent to a credit check; replaced by *Send Initial Document Disclosure* in [M-CUSTOMER-DOCUMENTS](./M-CUSTOMER-DOCUMENTS.md) §3 (`ADR-122`). ID documents are requested separately (§7) |
| OD-BOOK-9 | Multi-site: is a diary per site, per user, or both? (`OD-007` is still open) | Filter model and permissions |
| OD-BOOK-10 | Does a no-show release the hold automatically, and is the £99 retained? | Ties `BOOK-R-4` to the expiry job |
| OD-BOOK-11 | The category dropdown scrolls; the list ends at `Sold`. **Are there categories below it** — `Wanted`, `Cancelled`, `N T U`, others? | The vocabulary must be complete or the picker is wrong |
| OD-BOOK-12 | What does the **red row dot** mean in the diary — overdue follow-up, unconfirmed booking, unmet deposit? | It is an attention signal; the meaning must be a rule, not a colour |
| OD-BOOK-13 | Does the PX Query List include queries that never became a booking, or only booked ones? | Whether PX is creatable standalone |
| OD-BOOK-14 | On the PX list, is `Deposit` the state of the **traded-in** car or of the deal that took it? | `BOOK-R-35` assumes the car, and the capture is ambiguous |
| OD-BOOK-15 | Are `Williams/GardX` diary entries product registration, warranty claims, or both? | That heading is the only one still unexplained |

## 8. Where this fits the flow

- **Stage 20, viewing and quotes** — gains the £99 booking and the reserve.
- **Stage 21, reserved** — reached *by* a booking more often than directly.
- The flow gains a **part-exchange** branch that feeds both the deal and stock.
