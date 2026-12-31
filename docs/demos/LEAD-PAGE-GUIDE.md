# Guide: the new lead page (`ADR-158`)

> **Status:** Cargem's lead page since 2026-12-30 (user, 13:24). The automatic run of these steps is `frontend/e2e/lead-workspace.spec.ts`,
> with the older specs of each function. What is on the page and where: [UI_UX_SPECIFICATION](../architecture/UI_UX_SPECIFICATION.md) section 11.2.

The page follows the user's picture of 29 December: a bar on top, the customer on the left, tabs on the right, and the ways to write
to the customer at the foot. Everything the old page did is still here.

## 1. Where things went

| On the old page | Now |
|---|---|
| Back to leads | The arrow, or **Leads**, before the name; it goes back to the same filters |
| Name, registrations, sources | Left: the name; **Enquiries** for the cars; the sources beside the location |
| Stage and "assigned to" under the name | The first and third pill of the bar |
| **Mark lost** | In the stage pill; on a phone also in the bar at the foot |
| Hot, warm, cold | The second pill |
| £99, **Reserved elsewhere**, **Also open** | Under the primary car, a line each: **Deposit** (press it for **Quotes & deals**), **Reserved elsewhere**, **Other leads on this car** (press it for the list) |
| **Correct deposit**, **Remove deposit** (since 31 December) | **Quotes & deals**, above the deposits |
| Days in the stage | In the stage pill |
| Phone, email, address with copy | Left, under the name |
| **Schedule** | The bar, and **Appointments** |
| **Registrations** | The pencil beside the primary car |
| **Edit customer details**, **Add missing details** | The pencil beside the name |
| **Add customer details** | Left, beside the name |
| **Open customer** | Press the customer's name, on the left |
| Name as received, registration as received, how the customer was matched, created | Left, **Lead details** |
| In stock or not | Beside the car, under its registration |
| History icon and dialog | **Timeline**, button **History** |
| Overview bar: messages, documents, finance, schedule, sources, history | The numbers on the tabs and in the Timeline; finance is a line under the primary car (press it for **Documents**); sources in **Lead details** |
| **Move stage** | The stage pill; on a phone also the bar at the foot |
| **Assign** | The salesperson pill |
| **Hide from board**, **Show on board**, **Reopen lead** | The stage pill |
| Communication: messages | **Timeline**; *Messages* shows only them |
| Add a comment | **Notes**, on the left |
| **Send email**, **Send SMS**, **Send WhatsApp message** | The foot of the page |
| Schedule card with Done, Cancel, Edit | **Appointments** |
| Sources on this lead | Left, **Lead details** |
| Previous enquiries | Left, **Other enquiries** |
| Customer documents and finance | **Documents** |

New on the page: previous and next lead, **Log a call** (its pop-up also dials the number), **Reply** on an email, the WhatsApp tab, one
timeline for everything, **New enquiry** with the customer's details filled in, and the site.

## 2. Before you start

- On the PC, open `http://localhost:8089` and sign in as usual. It is live data. A lead with a few messages shows the most.
- A Sales Manager sees everything. A Sales Executive has no **Assign**, **Hide from board**, **Reopen lead**, **Correct deposit** or **Remove deposit**, as
  before.

## 3. Try it

1. **Leads**, filter the list (for example by source), open the second lead. Expected: the bar says *Next lead 2 of N*. Press it a
   few times, then the arrow beside the name: the list is back with the same filter. The same works from a column of the board.
2. **Stage pill.** Choose the next stage. Expected: the stage's own pop-up, as on the board; after saving, the pill and the timeline
   show the new stage. **Cancel** leaves the lead where it was.
3. **Salesperson pill** (Sales Manager): choose a colleague, **Assign**. Expected: the pill shows the name, the timeline has a line.
4. **Notes.** Type a note, open **Documents** without saving, come back. Expected: the text is still there. **Save note**: it is on top
   of the notes and on the timeline.
5. **Log a call**, under the tabs. The number in the pop-up dials with the phone app of the device. Choose *Spoke to the customer* or *No
   answer*, write what was said, **Save call**. Expected: a line *Call logged* on the timeline; under **Appointments** it is in *Done
   and cancelled*.
6. **View email** and **Reply** on an email. Expected: the whole email; the reply starts with *Re:* and its subject. Close without
   sending and open **Send an email**: the form is empty.
7. **Send a WhatsApp message.** Expected: a line that it is recorded, **not sent**. **Open in WhatsApp** also opens WhatsApp with the
   text, for you to send there.
8. **Ask AI** is marked *off*. Expected: it explains that no assistant is connected and that nothing is sent anywhere.
9. **Quotes & deals.** Expected: the deposits, what is still needed before Won, and a line that Cargem does not make quotes yet.
10. **Finance**, on a test customer. Under **Documents** get a link to the disclosure and acknowledge it in another window. Back on the
    lead, without a reload: **Start application**, then **Lender approved** with a note, then **Email it to the customer**. Expected on
    the **Timeline**, in this order: the link that was copied, the customer opening and acknowledging it, the application started, the
    approval with your note, and the email with *Finance Approved* beside its title. If an email was not sent, its card says why.
11. A lead marked **do not contact**: no **Log a call** and no sending; the foot says why.
12. On a phone: the large Call, WhatsApp, Email and Schedule buttons, the tabs with **Details** first, and **Mark lost** and **Move
    stage** at the foot. Nothing scrolls sideways.

## 4. In the picture, not in Cargem

An AI assistant, quotes, tags, voice notes, changing or deleting a note, and a car's photo, make, year and mileage. Cargem has no
data or service for them, so the page does not pretend. WhatsApp and SMS are recorded, not sent, as before.
