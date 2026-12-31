# Demo guide: Schedule, the Diary and "Customer arrived" (`ADR-137`)

> **Status:** Demonstrated (automated) 2026-12-21 on branch `schedule`: `frontend/e2e/schedule.spec.ts`, run against
> this branch's own backend (port 8091, a throwaway database) and dev server (port 5174). Not yet on the shared local
> stack (`localhost:8089`) and not yet shown to the client. Decision: `ADR-137` in [DECISIONS](../engineering/DECISIONS.md);
> rules `ACT-R-9…18` in [M-CRM-ACTIVITIES](../product/modules/M-CRM-ACTIVITIES.md). **2026-12-28 (`ADR-145`):** the test drive tab is
> titled **Test Drive / Viewing**, and moving a lead into Viewing or Handover on the board makes the same bookings (§5).

What this shows: a salesperson books a test drive from the lead in the **Schedule** dialog (a tab per kind of booking,
the customer and car filled in); reception sees it in the **Diary**, marks the customer **arrived**, opens the customer's
profile to fill in what is missing, and books a meeting for the salesperson; the salesperson sees **Customer arrived**
until they press **Seen**.

## Before you start

- The app running this branch. Local test accounts (password and authenticator secret in
  `frontend/e2e/support/seed-e2e-reception.mjs`): **e2e.exec** (Sales Executive), **e2e.reception** (Receptionist),
  **e2e.sales** (Sales Manager), **e2e.logistics** (Logistics). Create them with `node e2e/support/seed-e2e-reception.mjs` from `frontend/`.

## 1. Book a test drive from the lead (e2e.exec)

1. **New enquiry**: John, a made-up surname and email, a registration such as `SD123456`. Save.
2. On the lead, press **Schedule** (top right, or on the **Schedule** card).
3. Expected: the dialog opens on **Meeting** with Event title, Date, Time start, Time end, Description, Lead and Vehicle.
4. Choose **Test Drive / Viewing**. Expected: no title; the vehicle is filled in with the registration and is required; a hint
   to bring the driving licence.
   With two or more cars on the lead, Vehicle is a list of all of them, the primary one chosen; **Another registration…**
   opens a box to type a car that is not on the lead.
5. Tomorrow, start 10:00. Expected: the end becomes 10:30. Press **Book test drive / viewing**.
6. Expected: the Schedule card lists the test drive with the times and the registration.
7. Open **Schedule** again and choose **Task**: a required Task title and a single Time; **Note** is saved as a task in the diary (`ADR-138`).

## 2. The diary (e2e.reception)

1. Sign in as reception. Expected: **Diary** in the sidebar; no Leads.
2. Open Diary, move to tomorrow. Expected: the test drive at 10:00–10:30 with John, the registration and "With E2E
   Executive". Filters for Meetings, Test Drives / Viewings, Handovers, Follow-up calls and Tasks; Day and Week.
3. Press **Customer arrived**. Expected: a green "Arrived hh:mm · E2E Reception".
4. Click John's name. Expected: the customer profile with **Edit details** (or **Add missing details**) and a Schedule
   card; the lead itself is not open to reception.
5. Back in the Diary, **New booking**: search John's surname, pick him, **Meeting**, title "Finance chat", tomorrow
   14:00, **With** E2E Executive, **Create event**. Expected: the meeting at 14:00–15:00.

## 3. The alert (e2e.exec)

1. Sign in as the salesperson. Expected: a green banner "Customer arrived: John … is here for the test drive at 10:00".
2. Press **Seen**. Expected: the banner goes.

## 4. Walk-ins, notes and Logistics (`ADR-138`)

1. As reception, **New booking**, search a name that is not a customer. Expected: "No customer found." and **New
   walk-in customer**; the name is filled in. Add a mobile, **Add customer**.
2. Choose **Note**, a date and time, write the note, **With** yourself, **Save note**. Expected: a Task "Note" in the
   diary for the walk-in.
3. Sign in as a Sales Controller after reception marks an arrival. Expected: the same green banner, naming who the
   booking is with; their **Seen** hides it for them only.
4. Sign in as **e2e.logistics**. Expected: Diary, Dashboard and Chat only; the bookings are there, the customer's name
   is not a link.

## 5. Bookings made on the lead board (`ADR-145`)

1. As **e2e.exec**, on **Leads**, Board, press the arrow on a New Lead card. Expected: **Move … to Commu. Started** with Email,
   SMS, WhatsApp, Call and an optional note. Pressing **Move to Commu. Started** with nothing ticked says what is missing; tick
   one and press it again: the card moves.
2. The arrow again. Expected: the deposit amount and Card machine, Bank transfer, Stripe link, Cash. £0 is refused. Save
   £250 by card machine: the card shows a green £250.
3. Drag the card into **Viewing** and press **Cancel**. Expected: the card stays in Reserved / Deposit. Drag it again, choose
   tomorrow and 10:30, save.
4. The arrow on to **Handover**: choose a day next week and 15:00, save.
5. On the lead, **History** lists the contact with its note, the deposit and both bookings.
6. As **e2e.reception**, Diary. Expected: **Test Drive / Viewing** tomorrow at 10:30–11:00 and **Vehicle handover** at
   15:00–16:00 on the chosen day, with the customer, the car and the salesperson, and **Customer arrived** on both.

## Not in this demo

A chat message on arrival (the user chose the banner only), and editing a booking's description after it is made.
