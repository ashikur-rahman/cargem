# Demo guide: the client's lead flow (`ADR-135`)

> **Status:** Demonstrated (automated) 2026-12-21 on branch `crm-lead-flow`: `frontend/e2e/lead-flow.spec.ts` and
> `frontend/e2e/lead-registrations.spec.ts`. Not yet shown to the client. Decision: `ADR-135` in
> [DECISIONS](../engineering/DECISIONS.md); rules `LEAD-R-11`, `LEAD-R-33`, `LEAD-R-34`.

What this shows: one open lead per customer. A known customer's enquiry joins their open lead with its source,
registration and message; after a win or a loss the next enquiry opens a new lead on the same profile, which shows the
earlier enquiries.

## Before you start

- The local app: `http://localhost:8089` (Docker, running branch `crm-lead-flow`) or `http://localhost:5173`.
- Logins: the local test users in [DOCUMENTS-PHASE-3-4-GUIDE](DOCUMENTS-PHASE-3-4-GUIDE.md) "Before you start"
  (Sales Manager `e2e.sales`, Sales Executive `e2e.exec`), or your own administrator login.
- Use a made-up email for a new customer, for example `robin.<number>@example.com`.

## 1. A new customer: a new profile and a new lead (rule 1)

1. **Leads**, **New enquiry**: first name, last name, the made-up email, registration `FX22CGW`, source **CarGurus**.
   Save.
2. Expected: the lead opens with *New lead created.*; **Customer**: *New customer created from this enquiry*.

## 2. The same customer again: no new profile, no new lead (rules 2, 2a, 2b)

1. **New enquiry** again with the same email, registration `LY19GZN`, source **Autotrader**. Save.
2. Expected: the **same lead** opens with *This customer already has this open lead, so the enquiry was added to it
   instead of opening a second one…*. Under the name: `FX22CGW` (primary), `LY19GZN`, **CARGURUS** outlined (the
   primary source) and **AUTOTRADER**. **Sources** shows 2.
3. **Registrations**: choose `LY19GZN`, **Save primary**. Expected: `LY19GZN` is the primary plate; the source stays
   CarGurus; the dialog has no source choice.
4. An email or an Autotrader deal from the same customer joins this lead the same way, and its text appears under
   **Communication**.

## 3. Lost (or won), then a new enquiry: a new lead with the history (rule 3)

1. On the lead, **Mark lost** with any reason.
2. **New enquiry** with the same email, any registration, source **Autotrader**. Save.
3. Expected: *New lead created.*, with **AUTOTRADER** as its source. **Previous enquiries** lists the lost lead: date,
   plate, CarGurus, *Lost: reason*, and who had it. Open it: registrations, sources, status changes ending
   *… to Lost: reason*, who had it, and the messages.
4. As a Sales Executive who did not have the earlier lead: the same section shows it, without **Open this lead**.
5. A won lead behaves the same way: the next enquiry is a new lead on the same profile.

## 4. A colleague's open lead

As the Sales Executive, **New enquiry** with the email of a customer whose open lead another salesperson holds.
Expected: the form stays open and says *This customer already has an open lead, held by …*; the enquiry is on that lead.

## 5. An email whose phone or email belongs to two customers

**Administration**, **Email intake**: the email waits with *Held: this phone or email belongs to more than one customer, so
a person chooses*; **Add as lead** or **Delete**.
