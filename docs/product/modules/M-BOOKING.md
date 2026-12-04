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

### 2.3 Categories (confirmed vocabulary)

| Group | Categories |
|---|---|
| Contact | Customer Called, Call Customer |
| Appointment | Appointment, Interview |
| Recall | Recall Dropoff, Recall Pickup |
| Work | Job To Do, Warranty, Extended Warranty, Non Warranty Work, Service, MOT |
| Commercial | Deposit, Sold, N T U *(not taken up)* |
| Other | Wanted, Cancelled |

| ID | Rule |
|---|---|
| BOOK-R-11 | Category is reference data with a **group**, so the picker is organised and reporting rolls up. |
| BOOK-R-12 | Categories are workspace-wide, so a group owner can compare across sites. |

**Judgement:** the list does more than one job. `Viewing` and `Interview` are appointments; `Service` and
`MOT` are workshop bookings; `Deposit`, `Sold`, `N T U` are **outcomes**. Recording them all as categories
is how the legacy system works and is convenient, but "how many viewings this week" must filter by category
rather than assume every row is an appointment. `BOOK-R-11` keeps the vocabulary; `OD-BOOK-5` asks whether
outcomes become a separate field.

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

Grouped by category heading with a count (`Viewing (3)`):

| Column | Example |
|---|---|
| Vehicle | Photo, make/model/variant, status pill (`Reserved`, `In Stock`) |
| VRM | `FN21WTD` |
| Assigned To | `Danaal`, `Ashikur` |
| Time / Date | `12:00` / `04/12/2026` |
| Customer | Name, mobile, email |
| **Location** | `Wheel Repair`, `Carfixers`, `Prep Centre` — **red when off-site** |
| Status | `Open` |
| Key No. | `530` |
| Actions | Open, remove |

A greyed row with a large **`Onsite`** marker shows a customer currently on site.

| ID | Rule |
|---|---|
| BOOK-R-15 | The diary is one list, filtered by the fifteen headings; the heading set is configuration. |
| BOOK-R-16 | Filters cover date range and category together. |
| BOOK-R-17 | The list groups by category with a count per group. |
| BOOK-R-18 | An **off-site location** is rendered distinctly — a customer travelling to `Wheel Repair` is not arriving at the showroom. |
| BOOK-R-19 | "On site" is shown prominently so the desk sees arrivals without opening each record. |
| BOOK-R-20 | A user can filter the diary to their own appointments. |
| BOOK-R-21 | Diary reads join booking and vehicle state, so a row shows the car's current status without a second client query. |

### 3.2 The fifteen headings are filter presets

| Heading | Filter |
|---|---|
| Today's / Tomorrow's Summary | Date = today / tomorrow |
| Leads | Category group = contact |
| Follow Up | Call Customer / Customer Called |
| Viewing | Viewing or appointment |
| Delivery / Handover | Handover or sold |
| Recalls | Recall dropoff / pickup |
| Williams / GardX | Product-related |
| +14 Days / −14 Days | Date window |
| Workshop | Workshop work |
| Interviews | Interview |
| Wanted | Wanted |
| All Future / All Past | No date bound |

**Judgement:** saved filter presets, not routes. One query with a filter object; presets are configuration
so the client can add one without a release.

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

### 4.4 What happens to the PX vehicle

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
| OD-BOOK-8 | Does `Email IDD` send an ID document request, and what is retained? | Identity verification and retention |
| OD-BOOK-9 | Multi-site: is a diary per site, per user, or both? (`OD-007` is still open) | Filter model and permissions |
| OD-BOOK-10 | Does a no-show release the hold automatically, and is the £99 retained? | Ties `BOOK-R-4` to the expiry job |

## 8. Where this fits the flow

- **Stage 20, viewing and quotes** — gains the £99 booking and the reserve.
- **Stage 21, reserved** — reached *by* a booking more often than directly.
- The flow gains a **part-exchange** branch that feeds both the deal and stock.
