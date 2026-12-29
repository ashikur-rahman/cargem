# Module: CRM Engagement — Identity, Follow-up, Lost Leads and Contact

> **Owner:** Product & Engineering
> **Status:** Requirements captured 2026-12-10. Business rules are firm; external telephony capability is
> unconfirmed.
> **Decisions:** `ADR-082` (Lost is terminal), `ADR-084` (stage ageing), `ADR-089` (lost-lead retention and
> matching), `ADR-088` (provider intelligence distinct)
> **Related:** [M-CRM](./M-CRM.md) · [M-CRM-ACTIVITIES](./M-CRM-ACTIVITIES.md) ·
> [M-LEAD-LIFECYCLE](./M-LEAD-LIFECYCLE.md) · [M-LEAD-ACQUISITION](./M-LEAD-ACQUISITION.md) ·
> [M-CRM-AUTOMATION](./M-CRM-AUTOMATION.md)

---

## 1. Why one module

Five capabilities that arrive from different places share one question: **what do we already know about this
person, and who is looking after them?** Customer identity, follow-up, lost-lead retention, caller
identification and the unified timeline are the same subject viewed five ways. Splitting them would produce
five answers to "who is this customer".

---

## 2. Customer identity and duplicate prevention

### 2.1 The scenario the client described

> A customer sends a WhatsApp enquiry. A salesperson records it. Later, another salesperson answers a telephone
> call from the same person.

The second salesperson must **not** create a second customer. They must see the existing profile, previous
enquiries, the assigned salesperson and the interaction history — and be able to associate the new contact and
hand it to the owner.

### 2.2 Matching

| ID | Rule |
|---|---|
| ENG-R-1 | A customer profile is **unique**. Matching runs on **either a normalised phone number or a normalised email address** as sufficient evidence (confirmed 2026-12-10), then an external customer identifier, then name + postcode. **Never name alone** (`FR-CRM-008`). |
| ENG-R-2 | A person may hold **several phone numbers and several email addresses**, each attributed and dated; a match on any of them is a match on the person. |
| ENG-R-3 | A match on a verified identifier **reuses the profile** and records the new **vehicle interest** against it — it does not open a second profile, and it creates a new lead for the new enquiry (`Q-040`). A match never overwrites a human-entered value (`FR-LEAD-009`). |
| ENG-R-4 | An **ambiguous** match — two candidates, or one weak signal — routes to a **controlled review queue**. People are never auto-merged (`FR-LEAD-008`). |
| ENG-R-5 | A merge remains available for **legacy duplicates** created before this rule, as an explicit, audited action. It records both source ids, the actor, the timestamp and the reason, and it **never deletes** either record's history. It is a correction path, not a routine one. |
| ENG-R-6 | Un-merging is not offered; a wrong merge is corrected by a recorded note and, if necessary, a split action that preserves both histories. |
| ENG-R-7 | The lead screen always shows **who else owns or has touched** the customer, before the new enquiry is saved. |
| ENG-R-8 | A new enquiry for a customer who already has an owner **notifies the owner**; the acting salesperson must consciously reassign or attach, never silently take over (`ENG-R-11`). |

**Why "never name alone".** Two "J Smith"s in one town are common. A false match puts one customer's history,
credit discussion and part-exchange in front of the wrong person. That is a data-protection incident, not a
usability bug.

### 2.3 Contact data

| ID | Rule |
|---|---|
| ENG-R-9 | The profile holds multiple phones and emails, each with a label (mobile, home, work) and a source. |
| ENG-R-10 | Address and postcode are stored where supplied; postcode supports duplicate detection and journey analysis, never automatic marketing. |
| ENG-R-11 | Contact preferences and "do not contact" are **customer-level**, and they override any salesperson's intention to message. |
| ENG-R-12 | Every change to contact data is attributed and audited; a change of phone number notifies the owner because it affects matching. |

---

## 3. Lead ownership and distribution

| ID | Rule |
|---|---|
| ENG-R-13 | The manager/controller distributes; a salesperson sees their own leads only (capability-derived, `ADR-078`). |
| ENG-R-14 | Reassignment records previous owner, new owner, actor, timestamp and reason (`ASSIGN-R-4`). |
| ENG-R-15 | Where the customer already has an owner, a new enquiry **defaults to that owner** and the acting salesperson is told, rather than the lead entering the general pool. |
| ENG-R-16 | Ownership transfer is a recorded decision, never a side effect of opening a screen. |
| ENG-R-17 | Incoming central telephone calls are handled **first-come-first-served** among available salespeople; claiming a call is recorded, and the claim is what creates ownership. |
| ENG-R-18 | When a salesperson leaves, their open leads are **transferable by configuration**: the administrator or sales manager assigns a new salesperson to those leads from the settings area, and the previous owner stays in history. Leads are never orphaned (`Q-042`). |

---

## 4. Follow-up nudges

### 4.1 The client's requirement

> A customer enquires, the salesperson contacts them, and there is no further response. After about a week the
> CRM reminds the salesperson to try again.

One week is an **example**, not a constant.

| ID | Rule |
|---|---|
| ENG-R-19 | A **nudge** is raised when an open lead has had no outbound contact or activity for a configured interval. |
| ENG-R-20 | The interval is a setting, not a literal: **48 clock hours** (user 2026-12-29, `ADR-150`; it seeded at 7 days before). One interval for every stage; per stage is not built. |
| ENG-R-21 | The nudge is **in-app**, addressed to the assigned owner; a manager sees overdue nudges for their scope. |
| ENG-R-22 | A nudge is satisfiable by a **recorded interaction** (call, email, WhatsApp, note, activity), not by dismissing it. |
| ENG-R-23 | A nudge may be **snoozed** with a reason and a new date; snoozing is recorded and visible to the manager. Not built. |
| ENG-R-24 | Nudges **repeat** while the lead stays silent, up to a configured maximum, then escalate to the **sales manager, sales controller and administrator** — all three, for every escalation (confirmed 2026-12-10). Built 2026-12-29 (`ADR-150`): after **two** missed nudges, to the holders of `crm.assign_lead`, in-app. |
| ENG-R-25 | The nudge is derived from the last interaction timestamp — never a stored "days since" counter — so the board, the report and the alert agree (`AGE-R-2` discipline). |
| ENG-R-26 | A closed lead (won or lost) raises no nudge. |
| ENG-R-27 | A customer marked "do not contact" suppresses customer-facing follow-up but **not** the internal reminder: the owner still has to decide what to do. |

**This is not the same as an activity reminder.** `ACT-R-3` reminds you about a task you scheduled. A nudge
exists because **nobody scheduled anything** — that is the failure it catches.

---

## 5. Lost leads, retained preferences and new-stock matching

### 5.1 Why this is a business capability, not a status

The client's example:

> The customer wanted Vehicle A; it was sold. The lead is marked lost. The customer still wants a similar car.
> Their preferences are kept. When a similar car arrives, the responsible salesperson is told.

A lost lead is therefore **an opportunity in hibernation**, not a dead record.

| ID | Rule |
|---|---|
| ENG-R-28 | A lost lead is **never deleted or auto-archived** (`LEAD-R-23`). It leaves the board, not the database. |
| ENG-R-29 | At loss, the lead records the reason, the date, the vehicle(s) enquired about and the **retained vehicle preferences**. |
| ENG-R-30 | Retained preferences are: make, model, body type, fuel, transmission, year range, mileage range, budget range, plus free-text requirements. Each is optional; a preference that was never expressed is **absent**, not guessed. |
| ENG-R-31 | A lost lead carries a **matching window** — configurable, seeded at 30 days — during which new stock is matched against its preferences. |
| ENG-R-32 | After the window closes, automatic matching stops. When the customer **re-engages**, a **new lead** is created against the same customer (`Q-040`); the lost lead is not reopened, and its details remain visible on the customer's **activity timeline** so the new salesperson can see what was wanted before. |
| ENG-R-33 | A match notifies the **responsible salesperson** (or the manager if there is none). It **never contacts the customer** automatically (`ADR-089`). |
| ENG-R-34 | A customer's contact preference, "do not contact", and any data-protection restriction apply to any follow-up exactly as they do to any other contact. |
| ENG-R-35 | One notification per (lost lead, vehicle) — a re-run of the matcher does not re-notify (`ENG-R-38`). |

### 5.2 Matching rules

| ID | Rule |
|---|---|
| ENG-R-36 | **Mandatory** criteria, when recorded, must all match: make (or make family) and budget ceiling. Optional criteria contribute to a score. |
| ENG-R-37 | A candidate below the configured score threshold is **not** notified; it is recorded as considered, so the matcher's behaviour is explainable. |
| ENG-R-38 | Matching is idempotent per (lead, vehicle); re-running it produces no duplicate notification. |
| ENG-R-39 | The matcher runs when a vehicle becomes **available for sale** — not on creation and not on every edit. |
| ENG-R-40 | A **manager or administrator** may **override** a suppression (window closed, low score) with a recorded reason, and the override is audited (confirmed 2026-12-10). A salesperson may not. |
| ENG-R-41 | Sold vehicles are never offered as matches; a vehicle that sells before the notification is handled does not produce a second match (`FR-LEAD-005` keeps the history). |
| ENG-R-42 | The score weights are **configuration**, and the client must approve the seed (`Q-039`). No weighting is invented as business policy. |

**Why mandatory-versus-optional matters.** If everything were mandatory, almost nothing would match — a customer
who said "any automatic, around £15k" would never be notified. If nothing were mandatory, a £40k estate would be
offered to someone who asked for a £12k hatchback, and the salesperson would stop trusting the feature.

---

## 6. Caller identification and recordings

### 6.1 The requirement

One central inbound number. When a customer calls, the salesperson should see **who it is** before answering:
profile, existing owner, previous interactions — and the call should be routable to the owner.

### 6.2 What is and is not known

| Question | State |
|---|---|
| Which telephony system the dealership runs | **Unknown** (`Q-035`) |
| Whether it exposes caller identity by API, SIP header or CTI integration | **Unknown** |
| Whether recordings are retrievable by API or only through the provider's portal | **Unknown** (`Q-036`) |
| Whether recordings may lawfully be linked to a customer profile | **Needs confirmation** (`Q-037`) |

**ENG-R-43.** The feature is specified as a **lookup surface** first: given a number, show the matching
customer, owner and recent interactions. This is useful even if the telephony integration never lands, and it
is what a salesperson reads after the call.

**ENG-R-44.** A caller-identification popup is a **thin client** over that lookup. It must never be the only
place the information exists.

**ENG-R-45.** An unknown number creates **no customer automatically**. It offers "search", "create" and
"attach to existing", and the salesperson chooses.

**ENG-R-46.** A call log records: direction, start time, duration, calling number, receiving number, the agent,
and — if the provider supplies it — a recording reference.

**ENG-R-47.** A recording is **referenced, not copied**, wherever the provider keeps it. The platform stores the
reference, the metadata and the permission to open it.

**ENG-R-48.** Recording access is **capability-gated and audited on every open**. A recording is among the most
sensitive artefacts the system holds.

**ENG-R-49.** Recordings are **not** sent in notifications, exports or reports, and the audit trail records that
a recording was opened — never its contents or URL in a log.

**ENG-R-50.** If a recording cannot be linked lawfully, the call is still logged; only the recording reference is
omitted (`Q-037`).

---

## 7. The unified interaction timeline

The customer profile consolidates every channel into one chronological record.

| ID | Rule |
|---|---|
| ENG-R-51 | Every interaction carries: channel, direction, occurred-at, customer, lead, vehicle (where applicable), actor, content or activity detail, external reference and source platform. |
| ENG-R-52 | The timeline is **one feed with filtered tabs** (`CRM-R-112`), never separate stores per channel. |
| ENG-R-53 | An interaction is never deleted; a correction is a new entry that references the original. |
| ENG-R-54 | An interaction that came from a provider retains the provider's identifier, so a duplicate delivery is recognised (`INT-R-27`). |
| ENG-R-55 | Timeline reads are permission-gated; a salesperson sees their own scope; a Sales Manager and Sales Controller see the whole dealership (`FR-CRM-007`). |
| ENG-R-56 | The timeline distinguishes **recorded** from **inferred**: a logged call is a fact; an AI summary is labelled as generated (`CRM-R-45`). |
| ENG-R-57 | The customer's journey view answers: first known source, all enquiries, all vehicles, all owners, and the current owner — without recomputing any of them differently from the lead screens. |

---

## 8. What this module deliberately does not do

- It does not auto-merge customers, auto-create a customer from an unknown number, or auto-contact a customer
  from a stock match.
- It does not invent telephony capability, recording availability or provider scores.
- It does not replace the reserved queue, the deal board or invoicing; those are separate modules.
- It does not define the matching weights; those are seeded and approved (`Q-039`).

---

## 9. Open questions

| ID | Question |
|---|---|
| `Q-034` | How are duplicate customers reviewed — who merges, and what evidence is shown? |
| `Q-035` | Which telephony system, and which integration path does it support? |
| `Q-036` | Can recordings be retrieved by API, and with what identifiers? |
| `Q-037` | What is the lawful basis and retention for recordings linked to a customer? |
| `Q-038` | **Answered 2026-12-29:** 48 hours for every stage; the managers after two missed nudges (`ADR-150`). |
| `Q-039` | What weights and threshold should stock matching seed with? |
| `Q-040` | What happens to a lost lead's matching window when the customer reacts — new lead or reactivation? |
| `Q-041` | Who may override a suppressed match, and is it a manager-only action? |
| `Q-042` | When a salesperson leaves, do their leads go to the manager, the team or the customer's original owner? |
| `Q-043` | Which line manager receives an escalated nudge, and is it in-app only? |
