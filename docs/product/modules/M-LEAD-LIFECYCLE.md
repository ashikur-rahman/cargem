# Module: Lead Associations, Distribution and Deal Conversion

> **Owner:** Product & Engineering
> **Canonical artefacts:** lead↔vehicle, lead↔customer, assignment, stage ownership, conversion rules
> **Status:** Draft for client review — brief supplied 2026-12-07
> **Related:** [M-CRM](./M-CRM.md) · [M-CRM-CONFIG](./M-CRM-CONFIG.md) · [M-INTEGRATION](./M-INTEGRATION.md) · [ADR-070](../../engineering/DECISIONS.md) · [ADR-071](../../engineering/DECISIONS.md)

---

## 1. Two structural conflicts with the delivered design

Checked before writing anything, because the brief says to preserve what exists:

| # | Existing | Brief requires | Verdict |
|---|---|---|---|
| 1 | `leads.vehicle_id` is **one** vehicle | A lead may carry **several** vehicles | **Schema change** — join table, not a second column |
| 2 | `sales.vehicle_id` is **one** vehicle, with `ux_sales_live_vehicle` unique | A deal may contain **one or more** vehicles | **Schema change** — sale↔vehicle join, and the guard must move |

Both are real. Neither is a wording difference, and neither can be papered over in the UI: a multi-vehicle deal
whose header carries one `vehicle_id` would report the wrong car in every report that joins on it.

## 2. Lead ↔ vehicle

| ID | Rule |
|---|---|
| LEAD-R-1 | A lead is associated with **zero, one or many** vehicles through a join, never a single column. |
| LEAD-R-2 | A lead with no identifiable vehicle is **retained** and flagged, never discarded (`CRM-R-10`). |
| LEAD-R-3 | A vehicle is matched by **stock ID first, then registration**, then make/model with further validation. |
| LEAD-R-4 | An **uncertain** vehicle match is flagged for review; no vehicle is associated on a guess, and no inventory record is created. |
| LEAD-R-5 | Several vehicles may arrive in one enquiry and all are associated — a customer comparing two cars is one lead, not two. |
| LEAD-R-6 | A vehicle may appear in **many historical leads**, because many customers enquire about the same car. |
| LEAD-R-7 | Lead↔vehicle association survives the vehicle being sold; the enquiry history is not erased by a sale. |
| LEAD-R-8 | CRM **never** creates or edits a vehicle record. Inventory is the sole authority (`AGENTS.md` §5). |

**`LEAD-R-5` is the rule that prevents a common mis-modelling.** If each vehicle in one enquiry became its own
lead, the customer would be contacted twice about the same conversation, and the conversion metric would count
one enquiry as two.

## 3. Lead ↔ customer

| ID | Rule |
|---|---|
| LEAD-R-9 | Every lead belongs to **exactly one** customer. A customer may have many leads (`CRM-R-16`). |
| LEAD-R-10 | Matching uses **normalised email and phone**, then customer ID; name alone never matches (`ADR-056`). |
| LEAD-R-11 | A match **reuses** the customer and creates a **new lead** — it never blocks a legitimate new enquiry. **Amended 2026-12-16 (`ADR-111`):** for automatic email intake a match creates no lead; the email waits for review (Duplicate), where a person adds it as a lead or deletes it. **Amended 2026-12-21 (`ADR-135`, the client's lead flow), every channel:** a match whose customer has an **open lead** creates no lead and no profile; the enquiry goes onto that lead (its source as a touch, its registration as an extra, its message). A match whose customer has **no open lead** (all won or lost, with no waiting period) creates a new lead on the same profile, its own source and registration primary. Only a match to several customers waits for review in email intake (`LEAD-R-12`). |
| LEAD-R-12 | An **ambiguous** match does not merge people and does not guess: the lead goes to a review queue for an authorised decision, which is recorded. |
| LEAD-R-13 | Missing customer information filled in on a later lead **updates the profile** where the field is empty, and never overwrites a value a human set. |
| LEAD-R-14 | All previous enquiry and communication history is preserved when a customer is reused. |
| LEAD-R-26 | **User 2026-12-15 09:36 (amends `LEAD-R-9`).** A lead from a message with no phone or email has **no customer yet**: it carries the first name and vehicle registration from the message, and is linked to a customer when a verified phone or email is recorded. Every other lead belongs to exactly one customer. |
| LEAD-R-27 | **User 2026-12-15 09:36.** A customer may enquire about **several vehicles**, through one or more leads. The salesperson working any of that customer's leads sees **all** of the customer's vehicles of interest and open leads, with their sources, in one view. |
| LEAD-R-28 | **User 2026-12-15 09:36.** The lead's **source** is kept through assignment and conversion, so an administrator can report which source produced each completed deal (`Q-073`); other sources that touched the same customer are reported from `lead_source_touches` (`INT-R-47`). |
| LEAD-R-29 | **`MD-14`, 2026-12-15.** A lead stays an **independent enquiry** when linked to an existing customer: linking never merges, closes or rewrites another lead. An enquiry from a customer with an open lead joins that lead instead of opening one (`LEAD-R-11`, `ADR-135`). An uncertain match is never merged automatically (`LEAD-R-12`). |
| LEAD-R-30 | **`MD-14`.** The intake first name and registration captured on a lead are **preserved as received**: later edits to the lead or its customer never overwrite them, so the original enquiry is available for audit and troubleshooting (`INT-R-21`). |
| LEAD-R-31 | **Client 2026-12-17 09:18 (`ADR-115`, implements `LEAD-R-26`).** The salesperson working a lead with no customer gives it one from the lead page (`EP-LBC-020`, `customers.manage`): a phone or email already on one customer links that customer; on several, a manager decides (`LEAD-R-12`); otherwise a customer is created. Once only. The capture-time match stays as recorded; the lead reads "added after the enquiry arrived". |
| LEAD-R-32 | **`ADR-115`.** A salesperson (`customers.manage` without `customers.edit_details`) may **fill in blank** customer details and add an extra phone or email, never change or clear a recorded one (`ADR-104` keeps correction with System Admin, Sales Manager, Sales Controller and Receptionist). |
| LEAD-R-33 | **`ADR-134`.** An open lead may carry several registrations; anyone with `crm.move_lead` adds one and chooses the primary registration and the primary source. With no choice, the incoming one is primary. The lead is won with its primary registration, and the sales reports credit its primary source; the other sources stay on the record. A closed lead's primary cannot change. **Amended 2026-12-21 (`ADR-135`):** the source is not chosen: the one the lead came in on is its primary source and gets the credit; only the primary registration is chosen. |
| LEAD-R-34 | **`ADR-135`, client 2026-12-21.** From a lead, whoever may open it (its Sales Executive, a Sales Manager, an administrator) sees the same customer's **earlier enquiries**: each one's messages, status changes, sources, registrations, who had it and how it ended (`EP-LBC-028`). Reading them opens no earlier lead: one that was a colleague's stays closed to a Sales Executive. |
| LEAD-R-35 | **`ADR-136`, user 2026-12-21.** A reservation email (`INT-R-49`) is recorded on the lead it lands on; an open lead in an earlier stage moves forward to **Reserved / Deposit** (stage history reason *"Reservation email"*, no actor; audited). Never backwards, never a won or lost lead, no stock reservation. A lead with a recorded reservation that is not lost and stands at Reserved / Deposit or later shows **"£99 reserved"** (its amount) beside IDD on its card and in its header; while the reserving lead is open and reserved, every other open lead with that registration shows **"Reserved elsewhere"** and a notice naming who holds the reserving lead, never its customer. **Amended 2026-12-21 (user 14:02):** the marker shows the amount only (**"£99"**, no word), green, with the pound icon; on the lead page it sits under the customer's name and status line, not among the header buttons. **Amended 2026-12-21 (user 15:29):** several leads may reserve the same car; a card shows **"Reserved by"** and the first four letters of the salesperson for each other reserving lead (one marker each, up to five), and a reserved lead's page shows **"Also open: …"** beside its £99: the other open leads on that car by the first four letters of their salesperson, marked "(reserved)" when reserved too; never their customers. |
| LEAD-R-36 | **`ADR-142`, client 2026-12-28.** The board shows every open and won lead, with no limit. A lead leaves it only when a System Admin, Sales Manager or Sales Controller hides it, one or several at a time. It comes back by itself when its customer gets in touch (`LEAD-R-46`). |
| LEAD-R-37 | **`ADR-142`.** A Sales Manager or System Admin reopens a lead won or lost by mistake (`EP-LBC-029`), unless its customer has another open lead. Moving to Won asks first. |
| LEAD-R-38 | **`ADR-142`.** Open follow-ups move to the new salesperson when a lead is reassigned, and close when it is lost; reopening opens again those the loss closed. |
| LEAD-R-39 | **`ADR-142`.** One customer per email and phone, however the number is written; a form that is given one already here fills from the record. A field's label is never a name. |
| LEAD-R-40 | **`ADR-145`, user 2026-12-28.** Moving a lead into **Commu. Started** records how the customer was contacted (one or more of email, SMS, WhatsApp and call) and an optional note; into **Reserved / Deposit**, an amount above £0 and how it was paid (card machine, bank transfer, Stripe link or cash); into **Viewing** or **Handover**, a day and a time, which goes in the diary. The questions belong to the stage, whatever its title or place in the order. The move and its details are saved together or not at all, and all of it shows in the lead's history. |
| LEAD-R-41 | **`ADR-145`.** A payment already on the lead, or a viewing or handover already booked from today on, is shown and not asked for again; the person may add another. A reservation email moves its lead without asking (`LEAD-R-35`). |
| LEAD-R-42 | **`ADR-146`, user 2026-12-28.** A deposit typed in by hand is corrected by a Sales Manager or System Admin (`EP-LBC-033`): the amount, how it was paid, or both, always with a reason, on an open, won or lost lead. Every screen then shows the corrected figure. What was typed first stays in the lead's history, and each correction is a step of its own there: who, when, why, and both figures. A payment a reservation email reported is not corrected. |
| LEAD-R-43 | **`ADR-148`, user 2026-12-29.** A lead is Won only when the payments recorded on it come to £401 or more besides the £99 reservation. Cash counts and is entered only by a Sales Manager or System Admin. |
| LEAD-R-44 | **`ADR-159`, user 2026-12-30.** Moving a lead into **Handover** may also record a payment: the amount and how it was received, both or neither, kept with the booking. The deposit marker of a lead shows the total of its payments. |
| LEAD-R-45 | **`ADR-162`, user 2026-12-31.** A payment counts once. A reservation email about an amount that is on the lead already for the same car, typed in or from another email, adds nothing. A Sales Manager or System Admin takes a deposit off an open, won or lost lead (`EP-LBC-037`), always with a reason: it counts nowhere any more, stays in the lead's history, and the lead stays in its stage. When what is on a lead could not be read, no payment or booking is recorded. |
| LEAD-R-46 | **`ADR-163`, user 2026-12-31.** An open lead that was hidden is back on the board as soon as anything new arrives from its customer: an enquiry, a reservation email, a WhatsApp message, news of their deal from a provider, a document signed, a file sent. Its salesperson gets a task in the bell, due within the hour. A won or lost lead stays hidden. |

## 4. Distribution: manager → controller → team → salesperson

The client's hierarchy, and the brief says to keep it **flexible rather than hardcoded**.

| ID | Rule |
|---|---|
| ASSIGN-R-1 | A lead has an assigned **manager**, **controller**, **team** and **salesperson**, each optional but ordered by the workflow. |
| ASSIGN-R-2 | The hierarchy is expressed through **existing user, role and team structures**, not a hard-coded ladder. |
| ASSIGN-R-3 | Bulk assignment is **one operation with per-item results**; a partial failure names exactly which leads succeeded and which did not. |
| ASSIGN-R-4 | Every assignment and reassignment appends history: previous owner, new owner, actor, timestamp, type and optional reason. |
| ASSIGN-R-5 | Reassignment **never deletes** earlier assignment history. |
| ASSIGN-R-6 | A salesperson sees **only their assigned leads** unless explicitly granted wider visibility. |
| ASSIGN-R-7 | A Sales Controller sees every lead of the dealership (`MD-02`; corrected 2026-12-28). |
| ASSIGN-R-8 | Assignment notifies the new owner internally; a failed notification does not undo the assignment. |
| ASSIGN-R-9 | Bulk assignment is **recoverable**: the previous state is recorded so a mistaken bulk action can be reversed deliberately. |

**`ASSIGN-R-3` is the rule that makes bulk assignment usable.** A bulk action that reports "some leads failed"
is worse than a per-item list, because the manager cannot tell which customers are now unworked.

## 5. Stage ownership — confirmed 2026-12-07

> *"A salesperson can add stages within the scope of the board they are authorised to access."*

| ID | Rule |
|---|---|
| STAGE-R-1 | Creating, editing, reordering and **deleting** stages is a **manager or administrator** capability. |
| STAGE-R-2 | A salesperson **may add a stage** within the scope of a board they are authorised to access. |
| STAGE-R-3 | A **personal** stage is visible only to its author; a **shared team** stage is visible to everyone with access to that board; **company-wide** stages remain under management control. |
| STAGE-R-4 | A salesperson **cannot delete** any stage, and cannot modify a board outside their authorised scope. |
| STAGE-R-5 | Deleting a **populated** stage requires migration of its leads to another stage first. |
| STAGE-R-6 | A failed migration retains the original stage and every lead on it; deletion never cascade-deletes leads. |
| STAGE-R-7 | Stage creation, editing, reordering and deletion are **all** audited, with actor, before, after and timestamp. |
| STAGE-R-8 | Personal stage creation requires **no manager approval**; if shared-board creation needs tighter control, it is done through a configurable permission rather than a hard-coded approval step. |
| STAGE-R-9 | A deleted stage is **retired, not erased**, so historical reporting still resolves it (`ADR-070`). |

**`STAGE-R-3` is the answer `OD-STAGE-1` was waiting for, and the fix is a scope on the stage rather than a
different approval flow.** A stage now carries a `scope` of `PERSONAL`, `TEAM` or `COMPANY` plus an owner or
team reference. A personal stage is filtered out for everyone else; a team stage appears for that board's
audience; a company stage belongs to management. **One column explains all three behaviours**, which is much
cheaper than three separate mechanisms.

**`STAGE-R-8` is the deliberate non-decision.** The client said not to require approval for every personal
stage unless the permission model demands it. So approval is **not** in the workflow; if a dealership later
wants shared-board stages reviewed, that is a permission they can switch on, not a code change.

**Why `STAGE-R-1` and `STAGE-R-4` are separate from `STAGE-R-2`.** A salesperson can add a rung to their own
ladder but cannot take one out of anybody's — the two capabilities are genuinely different, and one without the
other is what produces boards that silently lose their history.

## 5.1 Stage scope model

| Scope | Visible to | Created by | Deletable by |
|---|---|---|---|
| `PERSONAL` | Its author | The salesperson | Manager on request |
| `TEAM` | Everyone with access to that board | Manager, or a salesperson with the team-board permission | Manager |
| `COMPANY` | Everyone | Manager or administrator | Manager or administrator |

## 5.2 Lost is a terminal outcome, not a stage

**Decided 2026-12-10 (`ADR-082`).** The client was explicit: *"Lost Stage will not be shown in the pipeline but
the leads which sales member could not grab a deal will marked as lost deals."*

| ID | Rule |
|---|---|
| LEAD-R-20 | `LOST` is **not a stage row and not a board column**; the board shows the five working stages only. |
| LEAD-R-21 | A lead is marked lost by an explicit **Lost action**, which requires a reason from the configured list and records actor and timestamp. **2026-12-17:** offered on each board card (`ADR-112`) and on the lead page to anyone with `crm.move_lead`, sales executives included (`ADR-115`). **2026-12-28 (`ADR-145`):** on the lead page only, no longer on the card. |
| LEAD-R-22 | A lost lead **leaves the board** but keeps its full stage history, so the stage it was lost *from* is answerable. |
| LEAD-R-23 | A lost lead is **never deleted**; it is counted in reporting as lost, by stage at loss, salesperson and reason. |
| LEAD-R-24 | Re-opening a lost lead creates a **new stage-history segment**; it does not rewrite the loss. |
| LEAD-R-25 | A lead marked "do not contact" can still be lost; the opt-out blocks messaging, not the outcome. |

**Why the distinction matters.** If `LOST` were a column, "where did we lose them" would be answered by a stage
named `Lost`, which tells you nothing. Recording the *last working stage* plus a reason is the difference
between a number and a diagnosis.

**A lost lead is retained, not closed off.** Its vehicle preferences survive for a configurable matching window
and new stock is matched against them — specified in [M-CRM-ENGAGEMENT](./M-CRM-ENGAGEMENT.md) §5
(`ADR-089`). Lost is terminal for the *pipeline*, never for the *customer*.

## 6. Lead → deal conversion

| ID | Rule |
|---|---|
| CONV-R-1 | A lead converts into a deal **without losing** customer, vehicle, activity or communication history. |
| CONV-R-2 | The deal links to the **customer** and to the **originating lead**; the lead remains accessible after conversion. |
| CONV-R-3 | The salesperson **explicitly selects** which vehicles the deal contains. Vehicles are **never** all transferred automatically. |
| CONV-R-4 | A deal may contain **one or many** vehicles (`ADR-071`). |
| CONV-R-5 | Vehicle selection draws from **Inventory**, showing current price, status and location, and offers only vehicles eligible for sale. |
| CONV-R-6 | A **sold, reserved or unavailable** vehicle cannot enter a new deal without an authorised exception, recorded with the actor and reason. |
| CONV-R-7 | Conversion validates customer and vehicle relationships **server-side**; a crafted request cannot convert into an ineligible vehicle. |
| CONV-R-8 | A vehicle not selected for the deal **remains in the lead's enquiry history** and is not detached. |
| CONV-R-9 | Converting twice from the same lead is **refused** or explicitly linked to the existing deal — never a second deal by accident. |

**`CONV-R-3` is the brief's own emphasis and it is the right call.** The example given — a customer enquiring
about two cars and buying one — is exactly the case that a naive "convert everything" would get wrong, and the
wrong car would appear on a finance agreement.

## 7. Deal ↔ vehicle, and what it does to the existing guard

Currently `sales.vehicle_id` is single and `ux_sales_live_vehicle` makes a second live sale per vehicle
impossible. With multiple vehicles:

```
sale_vehicles (sale_id, vehicle_id, line_price_snapshot, landed_cost_snapshot)
```

| ID | Rule |
|---|---|
| DEAL-R-1 | A deal's vehicles are rows in a join, not a column, so one deal can carry several. |
| DEAL-R-2 | Each vehicle line keeps its **own** price and landed-cost snapshot, because two cars in one deal have two margins. |
| DEAL-R-3 | The single-live-sale guard moves to the join: **a vehicle may appear in at most one live deal**. |
| DEAL-R-4 | The deal header keeps customer, totals and stage; it does **not** carry a `vehicle_id`. |
| DEAL-R-5 | Deal totals are derived from the vehicle lines plus charges and deductions (`PAY-R-1`), never typed. |
| DEAL-R-6 | Deal stage history and drag-and-drop follow `PIPE-R-*` unchanged. |

**`DEAL-R-3` is the migration risk.** The existing unique partial index is on `sales.vehicle_id`. It must be
replaced by a unique index on `sale_vehicles.vehicle_id` restricted to live sales, in the same migration that
moves the data — otherwise there is a window in which a car can be sold twice.

**`DEAL-R-4` is the discipline.** A header `vehicle_id` kept "for convenience" would become the field every
report joins on, and multi-vehicle deals would silently report only their first car.

## 8. Navigation the brief asks for

| From | To | Rule |
|---|---|---|
| Lead | Customer profile | Direct link, reusing the existing route |
| Lead | Each associated vehicle | Direct link to **Inventory vehicle details** |
| Lead | Original enquiry and communications | Timeline |
| Deal | Customer, each vehicle, originating lead | All four |
| Vehicle | Its historical leads | So a car's enquiry history is readable from the car |

| ID | Rule |
|---|---|
| NAV-R-1 | CRM links **into** the existing customer and inventory pages; it does not reimplement them. |
| NAV-R-2 | A vehicle shows the leads that enquired about it, so "who wanted this car" is answerable from the car. |
| NAV-R-3 | Every link is permission-checked on arrival, not merely hidden when the target is unauthorised. |

`NAV-R-2` is the one that is easy to miss: the brief lists navigation *from* the lead, which is natural, but the
reverse direction is what a sales manager uses when a car has sat unsold and they want the people who asked.

## 9. Open questions

| ID | Question | Blocks |
|---|---|---|
| `OD-CONV-1` | **Accounting only — blocked on the accountant.** The CRM shape is confirmed: one deal, one or many vehicles, separate vehicle-level prices. Unresolved: whether each vehicle needs its own invoice, whether VAT and tax point are per vehicle, whether several vehicles can sit in one accounting sale, and whether a finance agreement needs its own transaction record. `ADR-071` is **provisional** until answered |
| `OD-CONV-2` | Can a lead convert into a deal for a vehicle it never enquired about? | `CONV-R-5` |
| `OD-CONV-3` | What is the authorised-exception path for selling a reserved car? | `CONV-R-6` |
| `OD-STAGE-2` | How is a deposit typed wrongly on a lead corrected, and by whom? (`ADR-145`; proposed: a Sales Manager changes or removes it with a reason, and every change is kept, as for a handover, `ADR-139`) **Closed 2026-12-28:** a Sales Manager or System Admin corrects it with a reason, `ADR-146`, `LEAD-R-42`; removing one was not asked | `LEAD-R-40` |
| `OD-ASSIGN-1` | Is the team structure a Cargem concept today, or does it need creating? | `ASSIGN-R-2` |
