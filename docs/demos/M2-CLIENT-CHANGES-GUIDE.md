# M2 — client changes of 16 Dec 2026 (09:25): test guide

Start the system (`docker compose --env-file .env -f docker/compose.yml up -d --build`) and open
http://localhost:8089. Decisions: `ADR-104` (editing customers, extra phones and emails), `ADR-105` (default Leads view).

## 1. Fill in missing customer details, and several phones and emails

Sign in as a **Sales Manager, Sales Controller, Receptionist or System Admin**.

1. Open a lead that arrived without a name or email (for example one from CarGurus with only a phone).
   **Expected:** the Enquiry card shows **Address** and an **Edit customer details** button.
2. Click it, fill in first and last name, email, address and postcode, then **Save details**.
   **Expected:** the dialog closes; the lead's heading now shows the name; the address appears.
3. **Open customer**. Under **Other phones and emails**, choose Phone or Email, a label (Mobile, Home, Work, Other),
   type the value and **Add**. **Expected:** it is listed; **Remove** takes it away.
4. Create a new enquiry using that second phone or email. **Expected:** it is matched to the same customer.
5. Try to give a customer an email that another customer already has. **Expected:** refused, "Another customer
   already has this email".
6. Sign in as a **Sales Executive**. **Expected:** no edit button and no Add form; the details are read-only. The
   server refuses the change too (`403`).

The lead's "Name as received" and "Registration as received" never change: they show what the source sent.

## 2. Leads opens as list or board

1. Sign in as a **Sales Executive** and click **Leads**. **Expected:** the board opens.
2. Sign in as a **Sales Manager** and click **Leads**. **Expected:** the list opens.
3. Beside the List/Board switch, change **Opens as** to Board, then click **Leads** in the menu. **Expected:** the
   board opens. Set it back to List. Each person's choice is their own.
4. **List** on the switch always shows the list, whatever the default.

## 3. Registrations and sources highlighted

Open any lead. **Expected:** under the name, the registration as a yellow number-plate chip (the enquiry's own one
outlined, other vehicles the customer asked about after it), then each source as a soft-coloured tag. A source keeps
its colour everywhere, including the "Sources on this lead" table.

## Automated evidence

- `CustomerEditTest` (5), `CrmPreferenceTest` (4), the permission matrix and catalogue tests: passing.
- Full backend run: unit 100, integration 97, security 64, all passing.
- `frontend/e2e/crm.spec.ts` covers all three changes in the browser, with axe: passing.
