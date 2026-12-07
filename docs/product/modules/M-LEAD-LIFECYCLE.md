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
| LEAD-R-11 | A match **reuses** the customer and creates a **new lead** — it never blocks a legitimate new enquiry. |
| LEAD-R-12 | An **ambiguous** match does not merge people and does not guess: the lead goes to a review queue for an authorised decision, which is recorded. |
| LEAD-R-13 | Missing customer information filled in on a later lead **updates the profile** where the field is empty, and never overwrites a value a human set. |
| LEAD-R-14 | All previous enquiry and communication history is preserved when a customer is reused. |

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
| ASSIGN-R-7 | A controller sees their team's leads within their authorised scope. |
| ASSIGN-R-8 | Assignment notifies the new owner internally; a failed notification does not undo the assignment. |
| ASSIGN-R-9 | Bulk assignment is **recoverable**: the previous state is recorded so a mistaken bulk action can be reversed deliberately. |

**`ASSIGN-R-3` is the rule that makes bulk assignment usable.** A bulk action that reports "some leads failed"
is worse than a per-item list, because the manager cannot tell which customers are now unworked.

## 5. Stage ownership — the client's rule, and the question it leaves

> *"Sales team members cannot delete stages. Sales team members can add stages between existing stages."*

| ID | Rule |
|---|---|
| STAGE-R-1 | Creating, editing, reordering and deleting stages is a **manager** capability (`crm.configure`, `ADR-068`). |
| STAGE-R-2 | A salesperson **may add a stage between existing ones**, within a defined scope. |
| STAGE-R-3 | A salesperson **cannot delete or globally modify** a manager-controlled stage. |
| STAGE-R-4 | Stage deletion **never cascade-deletes leads**. Leads are migrated to a destination stage first. |
| STAGE-R-5 | Deleting a populated stage requires a **destination, a count, a confirmation and a migration**; the stage is retired only after the migration succeeds. |
| STAGE-R-6 | A failed migration **retains** the original stage and every lead on it. |
| STAGE-R-7 | Every stage change and every lead migration is recorded in stage history. |

**This partly contradicts `ADR-068`, and the client's new instruction wins.** `ADR-068` said pre-set items are
**never deleted** — deactivated only. The brief now requires a manager to be able to delete a stage *after
migrating its leads*.

**Resolution: both rules survive, because they are about different things.** Deletion is permitted **only for a
stage with no leads**, after migration, and the stage row is **retired rather than erased** so history still
reports it. The user-visible outcome the client asked for — the stage disappears — is delivered; the reporting
guarantee is preserved by keeping the retired row. Recorded as `ADR-070`, which amends `ADR-068` in this one
respect rather than replacing it.

### 5.1 What is still unresolved

| ID | Question |
|---|---|
| `OD-STAGE-1` | When a salesperson adds a stage, is it **personal, team-shared, or submitted for approval**? The brief asks this explicitly and the answer changes the data model. |

I have **not** chosen. `STAGE-R-2` says only that the capability exists; the scope is `OD-STAGE-1`.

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
| `OD-STAGE-1` | Scope of a salesperson-added stage — personal, team, or approval? | The stage model |
| `OD-CONV-1` | When a deal has several vehicles, is there **one** sale record or one per vehicle? | `ADR-071` assumes one deal with lines; the finance and VAT treatment may demand otherwise |
| `OD-CONV-2` | Can a lead convert into a deal for a vehicle it never enquired about? | `CONV-R-5` |
| `OD-CONV-3` | What is the authorised-exception path for selling a reserved car? | `CONV-R-6` |
| `OD-ASSIGN-1` | Is the team structure a Cargem concept today, or does it need creating? | `ASSIGN-R-2` |
