# Module: CRM Configuration — Custom Fields, Stages, Reasons and Filters

> **Owner:** Product & Engineering
> **Canonical artefacts:** the configurable surface, the non-destructive rule, custom fields, stage settings
> **Status:** Draft for client review — reference screens supplied 2026-12-06
> **Related:** [M-CRM](./M-CRM.md) · [M-CRM-ACTIVITIES](./M-CRM-ACTIVITIES.md) · [M-SETTINGS](./M-SETTINGS.md) · [ADR-068](../../engineering/DECISIONS.md)

---

## 1. What the client asked for

> *"Deal board is flexible customizable steps and lots of settings. It can be a privilege for a sales manager
> who can set it for the sales team. This will be pre-set and any new thing they want to add can add, but
> **cannot delete pre-set**."*

That sentence is the governing rule for this whole module, and it is a good rule: **configuration is
additive and deactivatable, never destructive.**

| ID | Rule |
|---|---|
| CFG-R-1 | Configuration is **owned by a sales manager** (`crm.configure`), not by every user. A user configures their own view; a manager configures the team's. |
| CFG-R-2 | A **pre-set** item — a shipped stage, activity type, lost reason or field — **cannot be deleted**. It can be **deactivated** or renamed, and it can be reordered. |
| CFG-R-3 | New items may be **added freely**. Nothing in the pre-set constrains growth. |
| CFG-R-4 | Deactivating an item **does not remove history**: records that used it keep it, and reports still show it. |
| CFG-R-5 | A deleted-looking action is never a delete — it is a deactivation, and the UI says so. |
| CFG-R-6 | Every configuration change is audited with actor, before, after and timestamp, and configuration is versioned so a bad change can be traced. |

**Judgement — `CFG-R-2` is the rule that stops a CRM becoming unreportable.** If a manager can delete the
`Proposal Made` stage, every historical deal that passed through it becomes untraceable and last quarter's
conversion funnel silently changes. Deactivation gives the same day-to-day result — the stage disappears from
the picker — while the history stays true. This is the same principle as `CFG-R-4` on fields: **retire, never
erase.**

## 2. Custom fields for leads and deals

The reference shows a field builder: name, group, description, type, who may edit it, where it appears, and
whether it is required or important.

| Field | Purpose |
|---|---|
| **Name** | Label, e.g. `Deal Source` |
| **Group** | Which section of the form it sits in (`Ungrouped` or a named group) |
| **Description** | Help text shown beneath the field |
| **Type** | The data type — see §2.1 |
| **Who may edit** | All users, or a role, or the owner only |
| **Places shown** | Add form, detail view, specific pipelines |
| **Required** | The record cannot be saved without it |
| **Important** | Highlighted, but not blocking |

| ID | Rule |
|---|---|
| CFG-R-7 | A custom field is defined once and applied to **leads, deals, or both** — not duplicated per pipeline. |
| CFG-R-8 | A custom field has a **group**, so the form is organised into sections rather than one long list. |
| CFG-R-9 | `required` and `important` are **different**: required blocks the save; important draws the eye and never blocks. |
| CFG-R-10 | A field's **type cannot be changed** once data exists; a new field is created instead. Silently reinterpreting stored values is how data is lost. |
| CFG-R-11 | A field is **deactivated, never deleted**; values already captured remain readable and reportable. |
| CFG-R-12 | Editing rights on a field are **per field**, so a manager can make a field read-only for representatives. |
| CFG-R-13 | A custom field is **shown where configured** — the picker must not be a global dump of every field ever created. |
| CFG-R-14 | Custom field values are subject to the same **audit and change-history** rules as built-in fields (`ADR-040`). |

### 2.1 Field types

| Type | Use |
|---|---|
| Text, long text | Names, notes |
| Number, money, percentage | Values and rates |
| Date, date and time | Deadlines |
| Single select, multi-select | Controlled vocabularies |
| Yes/No | Flags |
| User | A responsible person |
| Phone, email | Contact data with validation |

**Judgement — `CFG-R-10` is the one that saves a rebuild.** Allowing a `text` field to become a `number` field
means silently deciding what to do with `"approx 12k"`. The reference product almost certainly does not allow
it either. Creating a new field and deprecating the old one is honest and costs one field.

## 3. Pipeline stages

The reference exposes per-stage settings and a reorder control, with an explicit warning about statistics.

| Setting | Purpose |
|---|---|
| **Name** | Stage label. The tutorial's advice — *"name your stages in the past tense"* — is good: `Proposal Made`, not `Make Proposal`, because a deal *has* reached that point |
| **Probability** | Percentage, used for weighted pipeline value |
| **Rotting in days** | Days before a deal in this stage is flagged stale |
| **Order** | Drag to reorder |
| **Add stage** | New stages alongside the pre-set ones |

| ID | Rule |
|---|---|
| CFG-R-15 | A stage carries a **probability**, and weighted pipeline value is `value × probability` — never a hand-typed total. |
| CFG-R-16 | A stage carries **rotting days**; a deal past it in that stage is flagged stale on the board. |
| CFG-R-17 | Stages are **ordered reference data**; reordering is permitted and audited. |
| CFG-R-18 | **Reordering stages changes historical reporting**, because a deal's stage history is interpreted against the order in force. The UI must warn before a reorder, and the history keeps the order that applied at the time. |
| CFG-R-19 | A pre-set stage may be **renamed, deactivated and reordered, never deleted** (`CFG-R-2`). |
| CFG-R-20 | Deactivating a stage with open deals is **refused** until those deals are moved — a deal must never be orphaned in an invisible stage. |

**`CFG-R-18` is the warning the reference product shows, and it is right.** *"Reordering stages might have
unwanted effects — if you rely on statistics you might not see entirely correct numbers looking back on your
data."* The fix is not to forbid reordering, which managers legitimately need; it is to **keep the order that
applied when each change happened**, so a historical funnel is read against the configuration of its time.

**`CFG-R-20` is the rule the warning implies but does not state.** A stage cannot vanish while deals sit in
it; that would produce the exact "wrong numbers looking back" the warning warns about.

### 3.0 Provisional stage seed (decided 2026-12-09)

`CFG-R-2` needs a starting set. The client supplied one at the 2026-12-09 meeting. It is recorded here as
**PROVISIONAL**: the codes and order are stable, so the configuration and its history can be built against
them, but the labels may still be renamed through the configuration screen — which is exactly what
`CFG-R-19` permits.

**Lead board** and **deal board** share the same five default **working** stages. A board may add further
stages (`CFG-R-2`); it may not delete these. `Lost` is **not** a stage — it is a terminal outcome recorded from
the lead (`ADR-082`).

| # | Code | Label | Probability (seed) | Max days (seed) | Meaning |
|---|---|---|---|---|---|
| 1 | `NEW_LEAD` | New Lead | 10% | 3 | Enquiry received and owned, not yet contacted |
| 2 | `QUALIFIED` | Commu. Started (retitled 2026-12-28, `ADR-143`) | 25% | 7 | Contact made and the need understood; a two-way conversation is live |
| 4 | `BOOKING_VIEWING` | Booking / Viewing | 50% | 14 | A viewing, test drive or booking is arranged. **Not** a quotation — that is a Deal Builder document (`Q-007`, `ADR-079`) |
| 3 | `RESERVED_DEPOSIT` | Reserved / Deposit | 80% | 21 | The customer has committed money — the £99 reservation or the £500 total deposit |
| 5 | `HANDOVER` | Handover | 90% | 7 | **Added 2026-12-17 (`ADR-112`).** Deposit paid; the customer is coming to site to collect. The workshop washes the car and does the final inspection |
| 6 | `WON` | Won / Sold | 100% | — | The sale is agreed. Terminal success. (Position 5 until 2026-12-17) |

**Order changed 2026-12-28 (`ADR-144`, user 13:04):** Reserved / Deposit (3) now comes before Booking / Viewing (4); the rows above keep their codes. Targets are in clock hours since `ADR-143`.

**`Lost` is terminal and off-board** (`ADR-082`). A lost lead leaves the board, keeps its last stage in history
and records a mandatory reason (`CFG-R-24`), so "which stage did we lose them from" stays answerable.

### 3.0a Stage settings beyond the reference product

The client added four settings the reference product does not expose. They belong to the stage, not to the
board.

| Setting | Purpose | Rule |
|---|---|---|
| **Max days** | The SLA: how long a lead may sit in this stage before it is breached | `AGE-R-1`; reused from the `Rotting in days` column above — one number, one meaning |
| **Warning threshold** | Days remaining at which the manager is alerted; default **2** | `AGE-R-4` |
| **Notifications enabled** | Whether breach/warning alerts fire for this stage | `AGE-R-7`; terminal stages default off |
| **Visible to role / team** | Which roles see this stage on the board | Stored per stage; no team limit on stages |

`Max days` drives three things and they must agree: the board's days-in-stage chip, the "stuck lead" report, and
the breach notification. One value, computed server-side (`AGE-R-3`).

**Teams exist** (`ADR-110`, 2026-12-16; corrected 2026-12-28): managers create them and add sales executives. Routing and
visibility are still decided by role, and a stage is not limited to a team.

**Why the names are past tense.** `CFG-R-*` §3 records the naming advice — a deal *has reached* `Qualified`,
it is not *doing* "Qualify". The labels above follow that rule, which is why the client's conversational
phrasing ("lead in", "qualification") is recorded as the stage *meaning* rather than used as the label.

**Boundaries this seed must not break.**

- `PIPE-R-1` still holds: the lead board and the deal board are independent, and **dragging a lead never
  creates a deal**. `WON` on the lead board is not a sale; conversion is `EP-LEAD-006`.
- `CFG-R-23…27` still hold: a lost lead requires a reason from the configured list, with an optional comment.
  The reason is recorded by the **Lost action**, not by a board column (`ADR-082`).
- `CFG-R-19` still holds: these five are pre-set, so they may be renamed, reordered or deactivated but never
  deleted.
- **A quotation is not a stage.** Decided 2026-12-09 (`Q-007`, `ADR-079`): the printable, versioned
  quotation is the Deal Builder artefact (`FR-NEWIN-010/011`), produced and sent to the customer while a
  salesperson is in communication. The stage records that a view/booking happened; the document records what
  was offered. This is why stage 3 is `BOOKING_VIEWING` and not `BOOKING_QUOTE`.
- The probabilities and rotting days are **seed values only**. `OD-CFG-2` still decides whether probability
  is used at all, and `OD-CFG-3` decides the real rotting thresholds; until they are answered the numbers
  are visible and editable, not authoritative.

### 3.1 Probability and weighted value

| ID | Rule |
|---|---|
| CFG-R-21 | The board shows both the **raw total** and the **weighted total** for a column, and the two are labelled so they cannot be confused. |
| CFG-R-22 | Probability is a **property of the stage**, not of the deal, unless a deal overrides it with a reason. |

**Judgement — `CFG-R-22`.** Letting every deal carry its own probability makes the pipeline forecast
unreviewable, because each rep's optimism becomes a data point. Stage-level probability with a justified
override keeps the number honest and the override visible.

## 4. Lost reasons

The reference has a company-settings list of predefined reasons, a per-deal "mark as lost" dialog with a
dropdown and free-text comment, and a toggle to allow free-form reasons.

| ID | Rule |
|---|---|
| CFG-R-23 | Lost reasons are **configuration**, seeded with a pre-set list, extendable, and never deletable. |
| CFG-R-24 | Marking a deal lost **requires a reason**; the predefined list is offered first. |
| CFG-R-25 | A free-text comment is **optional and additional**, not a replacement for the reason. |
| CFG-R-26 | Free-form reasons may be **allowed or disallowed** by configuration; when disallowed, the picker is the only route. |
| CFG-R-27 | Lost reason, comment, actor and timestamp are recorded together, and the reason is reportable as a trend. |

**Judgement — `CFG-R-27` makes the feature worth having.** A lost-reason field is only useful if the reasons
are stable enough to count. Free text everywhere means twelve spellings of *"went elsewhere"* and no trend. The
predefined list with an optional comment gives both a countable reason and the human detail.

## 5. Activity types

The reference lists configurable types — Call, Introductory Call, Demo Call, Meeting, Task, Deadline, Email,
Lunch — each with an active toggle.

| ID | Rule |
|---|---|
| CFG-R-28 | Activity types are configuration with an **active toggle**, seeded with a pre-set list. |
| CFG-R-29 | A **deactivated** type disappears from the picker but **remains attached to existing activities and appears in reports** — the reference product states this explicitly, and it is right. |
| CFG-R-30 | Activity types may be **added and reordered**, never deleted. |
| CFG-R-31 | A type may carry a default reminder lead time, which a user can override per activity (`ACT-R-3`). |

## 6. Labels

The reference shows a label builder: a name and a colour from a fixed palette.

| ID | Rule |
|---|---|
| CFG-R-32 | A label has a **name and a colour chosen from the design-system palette** — not an arbitrary hex, which would break contrast and theming. |
| CFG-R-33 | Labels are **multi-select** on a lead or deal, and a record may carry several. |
| CFG-R-34 | A label is **not a stage and not a temperature**: it is a free classification that never drives workflow or ordering. |
| CFG-R-35 | Labels are pre-set and extendable, never deletable. |

**`CFG-R-34` prevents a familiar decay.** Labels start as a convenience and end up as a shadow pipeline, at
which point the board is being driven by two competing classifications. Keeping labels explicitly
non-workflow is what stops that.

## 7. Custom filters and saved views

The reference offers a filter builder: `WHERE` conditions, `AND`/`ANY` grouping, a filter name, a visibility
setting, and saving the selected columns with it.

| ID | Rule |
|---|---|
| CFG-R-36 | A filter is a named set of conditions over a board, with `ALL` and `ANY` groups, saved and reusable. |
| CFG-R-37 | A filter has **visibility**: private to the user, or shared with the team. |
| CFG-R-38 | A filter may save its **column selection**, so a view returns to the same shape. |
| CFG-R-39 | Filters are executed **server-side**; the client never downloads everything and filters locally. |
| CFG-R-40 | Filter fields come from a **whitelist**, and values bound as parameters — never string-concatenated into a query (`AGENTS.md` §6.3). |

## 8. The record history panel

The reference shows a History panel with tabs — `All · Activities · Notes · Emails · Files · Documents ·
Invoices · Changelog` — and entries such as `Status: Lost → Open`, `Lost reason: … → empty`,
`Stage: Discovery Call Booked → Proposal Made`, each attributed and timestamped.

| ID | Rule |
|---|---|
| CFG-R-41 | A record's history is one timeline, **filterable by type**, not eight separate screens. |
| CFG-R-42 | Every entry states the **field, the previous value, the new value**, the actor and the timestamp. |
| CFG-R-43 | A **grouped change** — several fields changed at once — is shown as a group with a count, expandable. |
| CFG-R-44 | History is built from the existing field-level `change_log` and activity records; **no second history store** is created. |
| CFG-R-45 | History is read-only and cannot be filtered away by permission alone — hiding an audit trail from the auditor is not a configuration option. |

**`CFG-R-44` matters for consistency.** We already have `change_log` (`ADR-040`), activities and messages.
The history panel is a **projection** of those, which is why it can never disagree with them. A separate
history table would be a second source of truth within a month.

## 9. Email and call handling — and what is still excluded

The reference shows an in-app email composer linked to a deal, templates, and a call panel.

| ID | Rule |
|---|---|
| CFG-R-46 | An email may be **composed in-app and logged against a lead or deal**, with the body stored as a conversation entry (`CRM-R-42`). |
| CFG-R-47 | Email **templates** are configuration, pre-set and extendable, with insertable fields. |
| CFG-R-48 | A call is **logged** with type, outcome, duration and notes — the logging is in scope. |
| CFG-R-49 | **Telephony integration is not in scope**: initiating a call from the browser or transferring it to a phone requires a provider the client has not chosen. |
| CFG-R-50 | **Calendar sync remains excluded** (`ACT-R-8`); in-app email is not the same thing as an external mailbox connection. |

**The distinction `CFG-R-49/50` protects.** The client excluded Outlook/Gmail *integration* as a prerequisite.
That is not the same as "no email". **Logging and composing** an email inside Cargem is useful with no external
account; **connecting to the user's mailbox** is the part that needs OAuth and a provider decision. The
reference product offers both, and only the first is in scope.

## 10. What the reference product does that we should not copy

The screenshots are **evidence of capability, not a template**. Recording it explicitly so a future build does
not clone the vendor:

| Reference behaviour | Our approach |
|---|---|
| Dense multi-tier navigation with a dozen product areas | Cargem's own shell and route table (`UI_UX_SPECIFICATION` §3, §4) |
| "Rotting" as colour-only emphasis | Stale flag carries **text and an icon**, never colour alone |
| Free-form labels with arbitrary colours | Palette-constrained (`CFG-R-32`) |
| A separate Sales Inbox product | In-app logging only (`CFG-R-46`), no inbox product |
| Sequences and bulk email automation | **Out of scope** — not requested, and it is a marketing engine |

**Judgement — this is the difference between learning from a reference and copying one.** The capability list is
genuinely useful: configurable fields, stages with probability, lost reasons, activity types, labels, filters, a
unified history. The *appearance* — the sidebar, the three-pane layout, the vendor's vocabulary — belongs to the
vendor. We take the first and design the second, per the project's own design rules.

## 11. Permissions

| Capability | Meaning |
|---|---|
| `crm.configure` | Add and deactivate stages, fields, lost reasons, activity types, labels |
| `crm.filter.share` | Create a team-visible filter |

| ID | Rule |
|---|---|
| CFG-R-51 | `crm.configure` is a **sales-manager capability**, not granted to representatives by default. |
| CFG-R-52 | Configuring the team's board and configuring one's own filter are **different** permissions. |
| CFG-R-53 | A deactivation that would orphan records is refused, and the refusal names the records (`CFG-R-20`). |

## 12. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-CFG-1 | What is the real pre-set stage list for Cargem's sales process? | **Partially answered 2026-12-09** — provisional six-stage seed recorded in §3.0 (`NEW_LEAD`, `QUALIFIED`, `BOOKING_QUOTE`, `RESERVED_DEPOSIT`, `WON`, `LOST`). Still needs confirmation that no stage is missing before the seed becomes final |
| OD-CFG-2 | Should stages carry probability at all, or is Cargem's funnel purely categorical? | `CFG-R-15` drives weighted forecasting |
| OD-CFG-3 | Which stages count as `rotten`, and after how many days? | `CFG-R-16` |
| OD-CFG-4 | What are the pre-set lost reasons for a car dealership? | The reference list is a SaaS company's, not a dealer's |
| OD-CFG-5 | Should free-form lost reasons be allowed initially? | `CFG-R-26` |
| OD-CFG-6 | Are custom fields permitted on leads and deals, or is the field set fixed for launch? | Scope of the field builder |
| OD-CFG-7 | Which activity types does Cargem actually use? | `OD-ACT-1` asks the same; the reference list is a starting point only |
