# Demo guide: reservation emails and the green "£99" marker (`ADR-136`)

> **Status:** Demonstrated (automated) 2026-12-21 on branch `crm-lead-flow`: `frontend/e2e/reservation.spec.ts`, run
> against the local Docker app with manual email upload switched on. Not yet shown to the client. Decision: `ADR-136`
> in [DECISIONS](../engineering/DECISIONS.md); rules `LEAD-R-35`, `INT-R-49`.

What this shows: when ClickDealer emails *"A customer made a reservation!"*, the customer's lead moves to
**Reserved / Deposit** by itself and shows a green **£99** beside IDD; any other open lead about the same car shows
**Reserved elsewhere** and a notice. No stock vehicle is reserved.

## Before you start

- The local app: `http://localhost:8089` (Docker, running branch `crm-lead-flow`).
- To upload an email by hand, the server needs `MAIL_MOCK_ENABLED=true` (local only). Otherwise wait for a real
  reservation email from the mailbox.
- Logins: an administrator for the upload (**Administration**, **Email intake**); the local test users in
  [DOCUMENTS-PHASE-3-4-GUIDE](DOCUMENTS-PHASE-3-4-GUIDE.md) "Before you start" for the Sales Executive view.
- A reservation email to upload: the ClickDealer layout in
  `backend/src/test/resources/lead-emails/clickdealer-reservation.eml`, with the customer's email, the
  registration and the `Message-ID` changed to made-up values.

## 1. Two customers interested in the same car

1. **New enquiry**: Sam, a made-up email, registration `RZ123456`, source **Autotrader**. Save.
2. **New enquiry**: Robin, another made-up email, the same registration, source **CarGurus**. Save.
3. Expected: two leads in **New Lead**, no markers.

## 2. Robin reserves online

1. **Administration**, **Email intake**, **Upload emails by hand**: the reservation email with Robin's email and
   `RZ123456`.
2. Expected: the upload says *Added to an open lead*.
3. Open Robin's lead. Expected: *Reserved / Deposit* under the name, and below it a green **£99**; hovering it
   says *Reserved: £99 on RZ123456*, with the date and time from the email. **History**: *Moved from New Lead to
   Reserved / Deposit*, note *Reservation email*.

## 3. Sam's salesperson is told

1. Open Sam's lead. Expected: a notice **Reserved on another lead**: *RZ123456 has a £99 reservation from …, on a lead
   held by …*, with **Open that lead** for someone who may open it. Robin's name is not shown.
2. **Leads**, **Board**: Robin's card in **Reserved / Deposit** with a green **£99** under the plate; Sam's card in
   **New Lead** with **Reserved by** and the first four letters of Robin's salesperson, shown even while the card is
   collapsed.
3. As a Sales Executive who holds Sam's lead but not Robin's: the same notice, without **Open that lead**.

## 3a. Several reservations on one car (user 15:29)

1. Enquire for a third customer, Kim, on the same registration, then upload a reservation email for Sam as well.
   Expected: Sam's lead also moves to **Reserved / Deposit**; nothing refuses the second reservation.
2. Board: Kim's card shows two markers, **Reserved by …** for each salesperson; Robin's and Sam's cards each show the
   other's.
3. Robin's lead: beside the green **£99**, a small **Also open:** chip with the other open leads on the car, by the
   first four letters of their salesperson, Sam's marked **(reserved)**; each a link for someone who may open it.

## 4. What does not happen

- A lead already in **Handover** stays there; the system never moves a lead backwards.
- A won or lost lead is never moved; after a loss the reservation opens a new lead (`ADR-135`), and that one moves.
- Moving Robin's lead back to **Qualified** (the customer cancelled) or marking it lost removes both markers.
- No vehicle is reserved in stock and no deposit is recorded as a payment.
- Reservation emails received **before** this change were applied once on 21 Dec (approved by the user 14:07) by
  starting the backend with `RESERVATION_BACKFILL_ENABLED=true`, then without it: 37 recorded, 34 open leads moved to
  **Reserved / Deposit**, 3 lost leads left lost. On a server, do the same once after this release.
