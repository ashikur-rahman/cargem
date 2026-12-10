# Module: CRM Automation, Templates and Stage Ageing

> **Owner:** Product & Engineering
> **Canonical artefacts:** stage-entry automations, activity templates and placeholders, stage SLA ageing,
> breach notifications
> **Status:** Draft for client review — requirements given 2026-12-09/10
> **Decisions:** `ADR-083` (automations), `ADR-084` (ageing), `ADR-082` (Lost is terminal)
> **Related:** [M-CRM](./M-CRM.md) · [M-CRM-CONFIG](./M-CRM-CONFIG.md) ·
> [M-CRM-ACTIVITIES](./M-CRM-ACTIVITIES.md) · [M-LEAD-LIFECYCLE](./M-LEAD-LIFECYCLE.md)

---

## 1. Why this module exists

A salesperson should not have to remember to send the viewing invitation, or to chase a lead that has sat in
`Qualified` for a week. Two things happen **without anyone asking**:

1. **On entering a stage**, a pre-defined message goes to the customer — SMS or email — with the customer's
   name and the car already filled in.
2. **While a lead sits in a stage**, the clock runs against the stage's maximum days; when it is close to
   breaching, the manager is told which salesperson, which car and which stage.

Both are configuration, not code: a sales manager writes the wording and sets the numbers.

---

## 2. Stage-entry automations

### 2.1 Trigger

An automation fires when a lead **enters** a stage, after the stage change has been committed. It does not fire
on edit, on save, or when a lead is merely viewed.

The trigger belongs to the **lead board**. Deal-board automations are out of scope for this phase.

### 2.2 What can be sent

| Channel | Use | Provider |
|---|---|---|
| **SMS** | Short nudge, viewing reminder | Twilio or equivalent — provider not yet selected (`Q-019`) |
| **Email** | Viewing invitation, follow-up | Outbound from the salesperson's own address (`ADR-085`) |

WhatsApp is a channel of the conversation store (`M-CRM`), not an automation channel in this phase: it has no
approved provider for automated sends.

### 2.3 Templates and placeholders

A template is editable configuration. It contains **placeholders in square brackets**, which are replaced at
send time from the lead, the customer, the vehicle and the sender.

| Placeholder | Resolved from | Example |
|---|---|---|
| `[customer_name]` | customer or lead contact | `Hi [customer_name],` → `Hi Mary Monroe,` |
| `[salesperson_name]` | the assigned member | `James Greene` |
| `[vehicle_make]`, `[vehicle_model]` | the vehicle of interest | `Ford`, `Focus` |
| `[vehicle_vrm]` | the vehicle | `AB12 CDE` |
| `[vehicle_vin]` | the vehicle | used in manager alerts, not customer messages |
| `[stage_name]` | the stage entered | `Booking / Viewing` |
| `[dealership_name]` | configuration | `Cargem` |

**Rule: the whitelist is closed.** An unknown placeholder is a **validation error at save**, not a silent
empty string. A template that renders `Hi ,` is worse than a template that refuses to save — it reaches a
customer.

**One list, two surfaces.** The email composer on the lead screen offers the **same** placeholders through an
"insert field" picker (`M-CRM` `CRM-R-114`). A second list would let a template render in the composer and fail
as an automation, so the picker and the validator share one constant.

A placeholder with no value at send time (for example no vehicle attached to the lead) is a **failure**: the
automation is recorded as failed with the reason, and the message is not sent half-rendered.

### 2.4 Failure behaviour

The stage change **always commits**. The send is attempted, retried a bounded number of times, and then left
failed and visible.

| ID | Rule |
|---|---|
| AUTO-R-1 | An automation fires on entering a stage, never on edit or view. |
| AUTO-R-2 | The stage change commits before the automation is attempted. A send failure never rolls back the stage. |
| AUTO-R-3 | Templates are configuration; the placeholder list is a closed whitelist and an unknown placeholder is rejected on save. |
| AUTO-R-4 | Rendering with a missing value is a failure, not a partial message. |
| AUTO-R-5 | A failed send is recorded on the lead's activity timeline with a sanitised reason, and is retryable. |
| AUTO-R-6 | **One automation per (lead, stage, template).** Re-entering a stage does not send the same message twice. |
| AUTO-R-7 | An automation can be disabled per stage without deleting it. |
| AUTO-R-8 | Editing a template never changes a message already sent. |
| AUTO-R-9 | The audit trail records that a message was sent or failed, the channel, and the template — **never the message body or the customer's content**. |
| AUTO-R-10 | The customer's opt-out is checked in the conversation store before any send; a lead marked "do not contact" is never messaged automatically. |

### 2.5 Who configures it

`crm.configure` — the sales manager or an administrator. Sending is gated separately (provisionally
`crm.manage_activity`; the final capability is `Q-023`).

A template must be **previewable** and **sendable to the manager's own address as a test** before it is
enabled. A test send uses a clearly marked subject prefix so it cannot be mistaken for a real customer message.

---

## 3. Stage ageing and breach notification

### 3.1 The clock

Each stage carries a **maximum days**. When a lead enters a stage, the **entered-at** timestamp is recorded in
the stage history. Days in stage is `now − entered_at`, and the remaining allowance is `max_days − days in
stage`.

| ID | Rule |
|---|---|
| AGE-R-1 | Each stage carries a configurable maximum days, editable without a release. |
| AGE-R-2 | Every stage entry records entered-at; days in stage is derived, never stored as a mutable counter. |
| AGE-R-3 | The board shows days in stage for every card, and the value is computed server-side. |
| AGE-R-4 | A lead is **at risk** when the remaining allowance is at or below the configured warning threshold (default 2 days). |
| AGE-R-5 | A lead is **breached** when the allowance is exhausted; it stays on the board and is flagged, never auto-moved. |
| AGE-R-6 | The warning notifies the sales manager, controller and administrator — not the salesperson's peers. |
| AGE-R-7 | A stage with ageing disabled (terminal stages) never warns. |
| AGE-R-8 | Ageing is per stage, not per lead: the same lead starts a fresh clock on entering the next stage. |

### 3.2 The notification

The client's wording: *"that particular [sales person] [lead — we will put the car VIN number] are stuck on
that [particular stage] for that [certain number of] days."*

It is itself a template with the same whitelist, so the manager can reword it. Default:

> **[salesperson_name] — [vehicle_vrm] ([vehicle_vin]) has been in [stage_name] for [days_in_stage] days.**
> Stage limit is [stage_max_days] days. Lead: [customer_name].

Channel: in-app notification in this phase; email digest is `Q-021`.

### 3.3 Reporting on stuck leads

Because entered-at is stored per stage, the "stuck" report is a query, not a separate feature: leads grouped by
stage where days in stage exceeds the stage maximum, ordered by the longest wait, filterable by salesperson and
stage.

---

## 4. What this module deliberately does not do

- It does not **auto-move** a lead. Ageing flags and notifies; a human decides.
- It does not send WhatsApp automatically.
- It does not retry indefinitely, nor block the stage change.
- It does not let a placeholder reach a customer unresolved.
- It does not store the body of an automated message in the audit trail.

---

## 5. Open questions

| ID | Question |
|---|---|
| `Q-019` | Which SMS provider, and is it the same account used for the due-in flow? |
| `Q-020` | Confirm the final placeholder list — is anything in the seven above missing? |
| `Q-021` | Breach notification by in-app only, or also an email digest, and how often? |
| `Q-022` | May anyone other than `crm.configure` edit templates — for example a controller? |
| `Q-023` | Which capability governs **sending** a message to a customer: reuse `crm.manage_activity`, or add `crm.send_message`? |
