# Document 6 — UI/UX Specification

> **Companions:** [FSD](./02-FSD.md) · [Workflows](./05-WORKFLOWS.md) · [UI_UX_SPECIFICATION](../../architecture/UI_UX_SPECIFICATION.md)
> Conventions follow `AGENTS.md` §7: feature-first folders, server state only in TanStack Query, filters in
> the URL, RHF + Zod forms, every page implementing loading, empty, error and 403 states, permission checks
> via `<Can>`. No raw hex colours; formatting through `src/lib/format.ts`.

---

## 1. Customer profile

**Route** `/customers/:publicId` · **Permission** `crm.customer.view`

| Area | Content |
|---|---|
| Header | `CUS-000124`, full name, type badge (`INDIVIDUAL`/`TRADE`), ID-verified pill, `Do not contact` flag |
| Contacts | Primary phone, primary email, additional phones and emails, each with label and an **Add Another (+)** button |
| Related persons | Linked customers with relationship labels; each opens its own profile |
| Contact preference | Preferred method select; marketing consent toggle |
| Tabs | Leads · Vehicles of interest · Reservations · Deals · Payments · Refunds · Communications · Notes |
| Footer | Last modified by and timestamp (matching the live system's per-tab stamps) |

**Validation messages**

| Trigger | Message |
|---|---|
| Invalid email | "Enter a valid email address." |
| Phone with fewer than 7 digits | "A phone number needs at least 7 digits." |
| Duplicate value on the same customer | "This customer already has that number." |
| Value owned by another customer | "This number belongs to **CUS-000098 — Sarah Hall**. Open that customer?" |

---

## 2. Add / edit contact

A row editor, inline. Fields: type, value, label, primary toggle.

- **Add Another (+)** appends an empty row and focuses it; the form is never submitted to add a row.
- Setting *primary* clears the previous primary of that type on save, shown as "This will replace the
  current primary phone."
- Removing the last contact of a type is refused: "A customer needs at least one phone number."

---

## 3. Duplicate customer warning

A modal, non-blocking.

| Element | Behaviour |
|---|---|
| Title | "Possible existing customer" |
| Matched field | "Matched on **phone 07700 900123** — this is the primary mobile of CUS-000098" |
| Profile summary | Name, postcode, last interaction date |
| Activity | Up to five most recent leads and reservations, with vehicle and status |
| Buttons | **Open existing customer** · **Create lead for this customer** · **Create new anyway** |
| "Create new anyway" | Requires a reason from a picklist or free text, and is recorded |

**It never blocks.** A block would push staff to alter a digit, producing the duplicate it was meant to
prevent.

---

## 4. Lead creation

**Route** `/leads/new` · **Permission** `crm.lead.create`

| Section | Fields |
|---|---|
| Customer | Duplicate check first; then existing customer or new |
| Vehicle | Picker limited to `READY_FOR_SALE` and `PUBLISHED`; shows price read-only |
| Enquiry | Source (weighted), message, received at |
| Assignment | Manager or controller; representative shown read-only |

**Vehicle picker states**

| State | Display |
|---|---|
| Search returns nothing sellable | "No sellable vehicles match. New In vehicles are not available for sale." |
| Vehicle requested directly but not sellable | Toast: "DE71TYF is New In and cannot be reserved yet." |
| Repeat enquiry | Inline banner: "This customer already has an open lead for this vehicle — open it or create a second." |

---

## 5. Lead detail

Header: lead ID, customer (link), vehicle (link), source with weight, status, owner.
Timeline: messages across channels, each with channel, direction, actor, timestamp.
Panel: AI summary and conversion likelihood, labelled **Advisory** with model and version.
Actions: assign, reassign, convert to reservation, close as won or lost.

---

## 6. Vehicle selection

**Route** component reused by lead, reservation and deal.
Query is server-filtered to sellable statuses; the client never filters status itself.
Each row shows VRM, make, model, price, and a badge for reservation count when greater than zero.

---

## 7. Vehicle profile — the eleven tabs

`Info · Invoice · DB · Veh Data · Spec/MPI · Leads · Notes · T/K Log · Docs Log · Marketing · Admin`

Tab visibility is capability-driven, and a hidden tab's API is still refused (`AGENTS.md` §6.1).

**Reservations panel** appears on `Info` and `Invoice`:

| Column | Notes |
|---|---|
| Reservation ID | `RSV-000312` |
| Customer | The **original reserver**, with a relation badge if linked |
| Rank | `PRIMARY` badge or `Secondary` |
| Date | Reserved on |
| Deposit | Formatted GBP string, with status pill |
| Payment status | Pending / Paid / Refunded |
| Salesperson | |
| Deal | Linked sale, if any |
| Refund | Not required / Assessed / Approved / Submitted / Confirmed / Failed |
| Actions | Link, transfer, cancel — each capability-gated |

---

## 8. Reservation creation

A drawer over the current screen, so the four entry points share one component. Fields: kind (Reservation /
Viewing), customer, deposit payer (defaults to customer, changeable with explanation), lead, expiry, notes.

When a primary exists, a prominent panel appears:

> **DE71TYF is already reserved by CUS-000098 — Sarah Hall, until 12 Dec.**
> Creating a second reservation adds this customer as a **secondary** holder. The vehicle stays reserved
> for Sarah until her reservation ends.
> [ ] I understand this vehicle has another primary reservation.

The checkbox is required for the secondary path (`FR-RSV-039`).

---

## 9. Reservation detail

Sections: vehicle, customers (reserver / payer / purchaser, three distinct rows), deposit transactions with
references, shift history, refund state, audit trail.
Actions follow the same capability gates as the panel.

---

## 10. Reservation history

A list filtered by vehicle, customer, status, date range and salesperson; filters in the URL.
Columns mirror the vehicle panel plus `Purchaser`.

---

## 11. Reservation transfer

A modal with a warning:

> **Transferring changes who owns this reservation.**
> The deposit was paid by **Sarah Hall (CUS-000098)** and the refund will still go to her unless you also
> change the payer. This action is audited.
> Target customer · Reason (required) · Approver (required if `BD-002` says so)

The payer line is not editable here — changing the payer is a separate operation with its own permission.
This is deliberate: combining them is how a refund reaches the wrong person.

---

## 12. Deposit management

Panel on the reservation: amount, method, payer, transaction reference, provider reference, status,
occurred at. Append-only — no edit or delete control exists anywhere in the UI, for any role.

---

## 13. Refund management

**Route** `/finance/refunds` · **Permission** `finance.deposit.refund`

| State | Row appearance | Available actions |
|---|---|---|
| `ELIGIBLE` / `PENDING_ASSESSMENT` | Amber | Approve, mark not eligible |
| `APPROVED` | Blue | Submit |
| `SUBMITTED` | Grey, with "awaiting provider" | Reconcile |
| `CONFIRMED` | Green | — |
| `FAILED` | Red, error text shown | Retry, reconcile |

A **failed refund never disappears**. The reconciliation list is the only place staff look, so hiding
failures there would strand money.

---

## 14. Deal conversion

The `Invoice` and `DB` tabs. The base price is displayed **read-only** with a lock icon and the tooltip
"That price is controlled by Marketing." A salesperson has no control that edits it — and the API would
refuse even if they crafted the request.

Part-exchange figures pre-populate from the booking record, and the customer block pre-populates from the
lead that created the record (`M-CRM` `CRM-R-23…26`).

---

## 15. Permission feedback

| Situation | UI behaviour |
|---|---|
| Capability absent | Control not rendered |
| Direct API call refused | `403` page state with a plain explanation, never a blank screen |
| Field gated | Field absent from the response and the export column list |
| Action fails validation | Field-level message plus a summary at the top of the form |
