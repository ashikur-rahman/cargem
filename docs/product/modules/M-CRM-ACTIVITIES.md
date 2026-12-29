# Module: CRM Activities, Reminders and Pipeline

> **Owner:** Product & Engineering
> **Canonical artefacts:** activity types, reminder scheduling, the lead and deal boards, stage transitions
> **Status:** Draft for client review — decisions given 2026-12-06
> **Related:** [M-CRM](./M-CRM.md) · [M-MOBILE](./M-MOBILE.md) · [ADR-066](../../engineering/DECISIONS.md)
> **Follow-up nudges** — the automatic reminder when a lead goes quiet — are specified in
> [M-CRM-ENGAGEMENT](./M-CRM-ENGAGEMENT.md) §4. An activity reminder (`ACT-R-3`) is about work somebody
> scheduled; a nudge exists because nobody scheduled anything.

---

## 1. What the client decided

Two decisions:

> *"Initially, the client wants internal CRM reminders. Do not make Outlook or Gmail integration a
> prerequisite."*
>
> *"Bumping means users can drag and drop both pipeline deals and leads."*

Both are **internal first**. External calendar sync is an extension point, not a dependency.

## 2. Activities and reminders

| ID | Rule |
|---|---|
| ACT-R-1 | A CRM activity is a scheduled piece of work: a call, an email follow-up, a meeting or a task. |
| ACT-R-2 | An activity has a **date and time**, a **responsible user**, and belongs to a lead, a deal, or both. |
| ACT-R-3 | Each activity carries a **reminder lead time** — for example 10 minutes before — which is configuration, per activity and defaulted from the type. |
| ACT-R-4 | The reminder fires **internally**, in-app, at the calculated time. No external calendar account is required. |
| ACT-R-5 | An activity that passes its time without completion is **overdue** and shown as such. |
| ACT-R-6 | Completed activities remain in history, attributed and timestamped. |
| ACT-R-7 | An activity is never deleted; it is completed or cancelled, with a reason. |
| ACT-R-8 | External calendar synchronisation is **not** implemented in this phase, but the activity model must not preclude it. |

**The example, made a rule.** *"A salesperson schedules a customer call for 10:00 with a 10-minute reminder."*
Cargem raises the reminder at **09:50** (`ACT-R-3`). That is the whole feature, and it is deliberately small:
a time, a person, a nudge.

**Judgement — `ACT-R-8` is a constraint on the model, not a task.** If activities store "the Outlook event id"
as their identity, the feature is unusable without an external account. Storing the activity as its own fact,
with an optional later link to an external event, keeps both options open at no cost today.

### 2.1 Stage ageing and the "stuck lead" alert

A lead that sits in one stage produces nothing. Ageing makes that visible before it becomes a lost deal.
Full rationale in [M-CRM-AUTOMATION](./M-CRM-AUTOMATION.md) §3; the rules live here because they are about
activity over time.

| ID | Rule |
|---|---|
| AGE-R-1 | Each stage carries a configurable **maximum days** (`M-CRM-CONFIG` §3.0a). |
| AGE-R-2 | Entering a stage records `entered_at` in the stage history; days in stage is derived, never a mutable counter. |
| AGE-R-3 | The board shows days in stage on every card, computed server-side, so the card and the report cannot disagree. |
| AGE-R-4 | At or below the configured **warning threshold** (default 2 days remaining) the lead is **at risk** and the manager is notified. |
| AGE-R-5 | Past the maximum the lead is **breached**: still on the board, flagged, and **never auto-moved**. A human decides. |
| AGE-R-6 | The warning goes to the sales manager, controller and administrator — not to the salesperson's peers. |
| AGE-R-7 | A terminal stage (`WON`) has ageing disabled. `Lost` is not a stage (`ADR-082`). |
| AGE-R-8 | Re-entering a stage starts a fresh clock; the previous segment stays in history. |
| AGE-R-9 | The alert names the salesperson, the vehicle (VRM and VIN), the stage and the days spent, as the client specified. |
| AGE-R-10 | The alert body is itself a template with the same placeholder whitelist, so it is rewordable. |

The client's wording, kept verbatim as the requirement:

> *"that particular [sales person] [leads here we will put the car VIN number] are stacked on that [particular
> stages] for that [certain numbers of] days."*

Because `entered_at` is stored per stage, the **stuck-lead report is a query, not a feature**: leads where
`now − entered_at > max_days`, ordered by the longest wait, filterable by salesperson and stage.

### 2.1a Schedule and the shared diary (`ADR-137`, 2026-12-21)

The user's request (16:25): *"Schedule … Meeting, Test drive, follow up call, Vehicle Handover, Notes or Tasks. on each tab
interface will be different … this will create diary that will be shared"*. Schedule is these activities with more
detail, not a second booking store.

| ID | Rule |
|---|---|
| ACT-R-9 | The booking types are Meeting, Test drive (titled **Test Drive / Viewing** since 2026-12-28, `ADR-145`), Follow-up call, Vehicle handover and Task (plus Email from `ADR-106`); a Note is a comment on the lead's communication, not a booking. |
| ACT-R-10 | One **Schedule** dialog, with a tab per type, books from the lead page, the customer profile and the diary; each tab asks only for what its type needs (title, start and end, or a single time; the vehicle where a car is involved). |
| ACT-R-11 | A booking belongs to a lead or, when the customer has no open lead, to the customer. A booking on a customer with an open lead goes onto that lead. |
| ACT-R-12 | The vehicle of a booking defaults to the lead's primary registration; a test drive and a handover require one, except when moving a lead makes the booking (`ACT-R-24`). |
| ACT-R-13 | A booking with an end keeps its length when it is moved. |
| ACT-R-14 | The **Diary** shows every booking of the dealership by day or week, filtered by type, to holders of `diary.use` (reception and managers); a salesperson sees their own on My day and the lead. |
| ACT-R-15 | A `diary.use` holder may book for any colleague who works follow-ups; booking does not let them open the lead. |
| ACT-R-16 | For an open meeting, test drive or handover, reception marks the **customer arrived** once; it is attributed, timestamped and audited. |
| ACT-R-17 | The person the booking is with and the lead's salesperson are alerted on every page until they acknowledge the arrival (12 hours at most). |
| ACT-R-18 | The same car booked for an overlapping meeting, test drive or handover is a **warning**, never a refusal, and the warning never names the other customer. |

Answered by the user 2026-12-21 16:55 (`ADR-138`, closing `OD-ACT-4…6`):

| ID | Rule |
|---|---|
| ACT-R-19 | **Logistics** and **Workshop** use the diary (`diary.use`): they see, book, are booked and mark arrivals, but do not open the customer profile or the lead. A booking can be with anyone who works follow-ups or uses the diary. |
| ACT-R-20 | An arrival is also shown to every holder of `diary.arrival_alerts` (System Admin, Sales Controller). Each person acknowledges it for themselves. No chat message. Amends `ACT-R-17`. **2026-12-28 (`MD-23`), not built:** the arrival moves from the banner into the bell. |
| ACT-R-21 | A **Note** from the Schedule dialog is a task in the diary (title "Note" unless given, the note as its description, a date and a time), not a comment on the lead. Amends `ACT-R-9`. |
| ACT-R-22 | Reception books for walk-ins: when the customer is not found, the dialog adds them (a name and a mobile or email, duplicates refused) and books on them. Confirms `ACT-R-15`. |
| ACT-R-23 | Only holders of `diary.book_for_others` (Receptionist, Sales Manager, Sales Controller, System Admin) see the booking form's **With** choice and may book for someone else. Everyone else, Logistics and Workshop included, books as themselves (`ADR-140`, 2026-12-24). Amends `ACT-R-19`. |
| ACT-R-24 | Moving a lead into Viewing books a **Test Drive / Viewing** of 30 minutes, and into Handover a **Vehicle handover** of 60 minutes, for the lead's primary registration if it has one (`ADR-145`, user 2026-12-28). It is with the lead's salesperson, or with whoever moves the lead when it has none who can be booked. In the diary it is like any other booking. |
| ACT-R-25 | **Log a call** on a lead saves a **Follow-up call** for now and marks it done (`EP-ACT-002`, then `EP-ACT-004`), with what was said (at most 244 characters) and whether nobody answered. It counts for the lead's temperature and last contact like any other call, and no reminder is set. When only the second command fails, trying again finishes the same call. Cargem places no calls: the number dials with the phone or program of the device (`ADR-158`, 2026-12-29). |

### 2.2 What is deliberately not built

| Not in this phase | Why |
|---|---|
| Outlook / Gmail OAuth | The client explicitly excluded it as a prerequisite |
| Two-way calendar sync | Depends on the above |
| Meeting invitations to external attendees | Depends on the above |
| Push notifications to a phone | The mobile app (MS-R5) carries its own; reminders work in-app first |

## 3. The two boards

Two separate boards over two separate entities:

| Board | Items | Stage field |
|---|---|---|
| **Lead board** | Leads | Lead pipeline stage |
| **Deal board** | Deals | Sales pipeline stage |

| ID | Rule |
|---|---|
| PIPE-R-1 | The lead board and the deal board are **independent**; dragging a lead never creates a deal. |
| PIPE-R-2 | Lead stages are configurable, ordered reference data; deal stages are separate configurable reference data. |
| PIPE-R-3 | Only stages the user's capabilities permit are valid drop targets. |
| PIPE-R-4 | Every stage change is persisted through the API, written to the database, and audited with actor and timestamp. |
| PIPE-R-5 | A stage change is a **transition**, not a field edit: invalid destinations are refused, not silently ignored. |
| PIPE-R-6 | The board reflects the **server's** state after a change; a failed request restores the previous position and tells the user. |
| PIPE-R-7 | Full stage-change history is retained and viewable per item. |

**`PIPE-R-1` is the rule the client asked for explicitly** — *"Dragging a lead must not accidentally create a
deal or delete the lead."* It matters because a lead becoming a deal is a **real business event** with a
customer, a vehicle and a price, not a side effect of a mouse gesture.

### 3.1 Drag-and-drop is not a visual trick

```
drag → drop on a stage
   → optimistic move in the UI
   → PUT /leads/{id}/stage  or  /deals/{id}/stage
      → server validates: stage exists, belongs to this board, transition permitted
      → server checks the capability
      → persists, appends history, emits audit
   → 200: board reconciles to the server's state
   → 4xx/5xx: board reverts, message shown, no partial state
```

| ID | Rule |
|---|---|
| PIPE-R-8 | The client never persists a stage itself; it sends the intended stage and adopts the server's answer. |
| PIPE-R-9 | A reverted move leaves **no** record behind — the audit entry exists only for a persisted change. |
| PIPE-R-10 | A stage change made by another user appears on refresh or via the existing query invalidation; the board never shows a stale stage as if it were current. |
| PIPE-R-11 | Dragging is never the only way to change a stage; a keyboard-accessible control exists for every transition (`AGENTS.md` §7, accessibility). |

**`PIPE-R-11` is not optional.** A board that can only be operated with a mouse excludes keyboard and screen
reader users from the sales pipeline — and the accessibility skill's rule is explicit that drag-only
interaction is a failure, not a preference.

### 3.2 Lead temperature is not a stage

| ID | Rule |
|---|---|
| PIPE-R-12 | **Temperature** — cold, warm, hot — is separate from the pipeline **stage**, and moving a card never changes it. |
| PIPE-R-13 | Temperature is worked out from the lead's activity or marked by a person (`CRM-R-41`, `ADR-149`), and is never derived from the stage or the AI score. |
| PIPE-R-14 | Hot leads are highlighted to sales managers without affecting board order or stage. |

**This distinction was already recorded for the reservation queue, and it applies here too.** A stage says
*where the enquiry is*; temperature says *how promising it is*. Conflating them would make "hot" mean "far
along", which is not what a sales manager uses it for.

## 4. Permissions

`crm.move_lead` · `sales.move_deal` · `crm.manage_activity` · `crm.activity.reminder.configure`

| ID | Rule |
|---|---|
| PIPE-R-15 | Moving a lead and moving a deal are **separate capabilities**; a receptionist who triages leads need not touch the deal board. |
| PIPE-R-16 | Some deal stages are restricted — for example moving to `Sold` requires the selling capability, not merely board access. |
| PIPE-R-17 | A restricted destination is refused by the API even though the card is visible. |

## 5. Data

| Entity | Kind | Notes |
|---|---|---|
| `crm_activities` | **NEW** | Type, subject, due at, reminder lead minutes, responsible user, lead, deal, status, completed at/by, outcome |
| `pipeline_stages` | **NEW** | Board (`LEAD`\|`DEAL`), code, label, position, capability required, active |
| `stage_history` | **NEW** | Item type, item id, from stage, to stage, actor, timestamp, reason |
| `leads` | amendment | `stage_code` |
| `sales` | amendment | `stage_code` |

**No new board concept.** Stages are reference data rows; the board is a query grouped by stage. Two boards,
one mechanism.

## 6. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-ACT-1 | Which activity types does Cargem actually use today — call, email, meeting, task, other? | The picker must match practice |
| OD-ACT-2 | What reminder lead time is typical — 10 minutes, or longer for calls? | Defaults |
| OD-ACT-3 | Should an overdue activity escalate to a manager, or only show red? | Escalation design |
| OD-ACT-4 | Should Logistics and Workshop roles be created now, with the diary and customer viewing? (`ADR-137`; proposed: yes) **Closed 2026-12-21:** yes, `ADR-138`, `ACT-R-19` (diary, no customer viewing) | Who shares the diary |
| OD-ACT-5 | Should reception book appointments, or only see them and mark arrivals? (`ADR-137`; built: book for any salesperson) **Closed 2026-12-21:** reception books, for walk-ins too, `ADR-138`, `ACT-R-22` | `ACT-R-15` |
| OD-ACT-6 | Should "customer arrived" also send a chat message, and to whom beyond the booking's person and the lead's salesperson? (`ADR-137`; built: the banner only) **Closed 2026-12-21:** no chat message; the banner also reaches the Sales Controller and System Admin, `ADR-138`, `ACT-R-20` | `ACT-R-17` |
| OD-PIPE-1 | What are the actual lead stages and deal stages today? | The boards cannot be built from invented stages |
| OD-PIPE-2 | Which deal stages require approval rather than a simple move? | `PIPE-R-16` |
| OD-PIPE-3 | Are stage changes expected to trigger documents or messages, e.g. a sold stage sending a confirmation? | Coupling to `M-DOCUMENTS` |
