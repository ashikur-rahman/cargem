# Module: Internal Chat — Private Messages, Groups, Daily History and Monitoring

> **Owner:** Product & Engineering
> **Status:** Specified 2026-12-18 from the client brief "CARGEM – Internal Chat & Group Messaging System"
> (18 Dec, 09:04). Delivery status is recorded in the session journal `docs/journal/2026-12-18-internal-chat.md`
> and in `HANDOFF.md`, not here.
> **Decisions:** `ADR-125` (a `chat` module and three capabilities) · `ADR-126` (near-real-time by polling) ·
> `ADR-127` (immutable messages; the daily archive is an index; monitoring is read-only and audited)
> **Requirements:** `FR-CHAT-001…013` · **Stories:** `US-CHAT-001…006` · **Endpoints:** `EP-CHAT-001…014`,
> `EP-CHAT-020…025` · **Tables:** [ERD §6d](../../architecture/ERD.md)

---

## 1. What the client asked for

Staff talk to each other today on personal WhatsApp and by phone, so nothing is kept and nothing can be checked
later. The client wants an internal chat inside CARGEM: one-to-one messages between any two colleagues, group
conversations created by managers, a **permanent** history organised by day that nobody can delete or alter, and a
read-only monitoring panel for the System Admin in which every look at a private conversation is audited.

### 1.1 What already exists (the §1a inspection, 2026-12-18)

| Area | Finding | Classification |
|---|---|---|
| Internal messaging between staff | No table, endpoint or screen. `lead_messages` is email/SMS/WhatsApp **to customers** (`ADR-085`), a different thing | **Absent** |
| In-app notifications | `notifications` is specified in ERD §7.3 but was never migrated; there is no bell or badge infrastructure | **Specified, not built** — chat keeps its own unread counts (§6), it does not build the general notifications module |
| Real-time transport | No WebSocket, SSE or broker. The frontend refreshes with TanStack Query; My day and the board already refetch on an interval | **Absent** — `ADR-126` |
| Colleague list | `IdentityPort.staffWithPermission` lists active members of the dealership holding a permission | **Implemented, reused** |
| Names of former staff | `IdentityPort.displayNames` names only current members | **Implemented**; history needs names of people who have left, so the port gains `historicalNames` (additive) |
| Groups of people | `teams` / `team_members` (`ADR-110`) are sales teams for lead credit | **Implemented** — not reused: a chat group is not a sales team, and reusing it would tie lead credit to who is in a conversation |
| Audit | `audit_logs` via `AuditPort`, append-only, same transaction | **Implemented, reused** for group changes and every monitoring access — no separate access-log table (`ADR-127`) |
| Append-only enforcement | Triggers raising on `UPDATE`/`DELETE` (`V22_26`) | **Implemented, reused** as the pattern for messages |
| Nightly jobs | `@Scheduled` with `zone = "Europe/London"`, dealership by dealership (`DocumentExpiryJob`) | **Implemented, reused** for the daily archive |

## 2. Vocabulary

- **Conversation** — a private conversation (exactly two people, one per pair) or a group.
- **Participant** — a person in a conversation. A participant who was removed or left is a **former** participant.
- **Group manager** — the group's creator, or a participant a manager made manager. Managing also needs
  `chat.create_group`, so a participant without it can never be made manager.
- **Day** — a calendar day in `Europe/London`. Every message records the UTC instant and its London day.
- **Daily archive** — a nightly index row per conversation per finished day (how many messages, first and last).
  It moves and deletes nothing.

## 3. Rules

| Rule | Statement |
|---|---|
| CHAT-R-1 | Everyone holding `chat.use` in a dealership can message any other active colleague there who holds `chat.use`. Nobody can message or see anyone in another dealership. |
| CHAT-R-2 | A pair has one private conversation; starting it again opens the same one. |
| CHAT-R-3 | Only `chat.create_group` holders create groups. Being in a group grants nothing beyond that group. |
| CHAT-R-4 | Only a group manager adds or removes members, renames the group, edits its description or makes another eligible participant a manager. Any participant may leave. A group keeps at least one manager. |
| CHAT-R-5 | A removed or leaving member sends nothing more, receives nothing more and no longer counts unread; what was sent while they were in it stays readable to them. A member added later sees the group's earlier messages (`OD-CHAT-2`). |
| CHAT-R-6 | A message is never edited or deleted, by its author, a manager, a controller or an administrator. There is no endpoint for either, and the database refuses both. |
| CHAT-R-7 | Messages are kept permanently. A user who leaves or is deactivated keeps their name on what they wrote. |
| CHAT-R-8 | Every message has a UTC timestamp and a London day; a conversation can be read day by day. |
| CHAT-R-9 | The daily archive indexes finished days and never removes or hides a message. |
| CHAT-R-10 | Monitoring is `chat.monitor` only, read-only, separate from the user's own chat, and every opening of a private conversation, every keyword search and every reading of a conversation's messages is audited with ids only, never content. |
| CHAT-R-11 | A message body is 1–4000 characters of plain text, shown escaped. A repeated send with the same client id is stored once. |
| CHAT-R-12 | Unread counts cover messages from others after the participant's read position; reading moves the position forward only. |

## 4. Permissions (`ADR-125`)

| Role | `chat.use` | `chat.create_group` | `chat.monitor` |
|---|---|---|---|
| `SYSTEM_ADMIN` | yes | yes | yes |
| `SALES_MANAGER` | yes | yes | — |
| `SALES_CONTROLLER` | yes | yes | — |
| `SALES_EXECUTIVE` | yes | — | — |
| `DIRECTOR`, `INVENTORY_MANAGER`, `STOCK_CONTROLLER`, `FINANCE_OFFICER`, `HR_MANAGER`, `EMPLOYEE`, `RECEPTIONIST` | yes | — | — |

The client's table names System Admin, Sales Manager, Controller and Sales Executive, and "other authorised users"
for everyone else. Group management is a group-level role on top of `chat.create_group` (CHAT-R-4), not a fourth
capability.

## 5. Screens

- **Chat** `/chat` — tabs All, Private, Groups, Unread; conversation list (initials, name, latest message, time,
  unread count); a New conversation button (colleague search) and, for `chat.create_group`, New group; the open
  conversation with date separators, sender, time, read status, a Show earlier button, a Go to date picker, the
  message box and Send. A group shows its description, members, history and, for its managers, Manage.
  A fixed line says messages are kept permanently and may be reviewed by a system administrator (`OD-CHAT-5`).
- **Message box** (client 2026-12-18 10:10: "nicer and professional, with a basic text editor") — the lead email
  editor of `ADR-100` in a compact form: Bold, Italic, Underline, bulleted and numbered lists, Link and Clear
  formatting; Enter sends, Shift+Enter starts a new line, Enter inside a list adds an item. Messages are stored as
  the same `ADR-100` markup (4,000 characters including marks) and rendered as React elements, never HTML; previews
  show the words without marks. No new library.
- **Attachments** (`ADR-131`, client 2026-12-18 15:41) — a paperclip beside the toolbar adds up to five JPEG, PNG or
  PDF files to a message, in private and group conversations. Photos are compressed in the browser before upload
  (at most 2,000 pixels, JPEG) and the box shows each file's size before and after. Sent images show as thumbnails
  in the message; a PDF shows as a card with its name and size. Opening a file is audited. Files are kept with
  the message and can't be removed.
- **Sidebar** — Chat with the unread total; a short notice when new messages arrive while elsewhere.
- **Chat monitoring** `/admin/chat-monitor` — `chat.monitor` only: filter by type, person, group and day; keyword
  search; daily archive list; open a conversation read-only with participants and membership history.

## 6. Notifications

Unread counts are computed from the participant's read position (CHAT-R-12) and polled (`ADR-126`): the open
conversation every 4 seconds, the list and the sidebar badge every 15 seconds. A toast appears once per new unread
message while the user is not on the chat page. No email, SMS or push notification is sent (`OD-CHAT-4`).

The unread count is a **teal bubble** (client 2026-12-18 09:58: teal, not red): beside Chat in the sidebar with the person's total,
and beside each conversation in the list with that conversation's count. It clears as the messages are read.

## 7. Open decisions

| ID | Question | Default until decided |
|---|---|---|
| OD-CHAT-1 | Is "permanent" literal, or is there a retention period (for example after a member of staff leaves, or for a data-protection erasure request)? | Kept forever; nothing deleted automatically |
| OD-CHAT-2 | Should a member added later see messages sent before they joined, and should a removed member keep reading what was sent while they were in? | Yes to both |
| OD-CHAT-3 | Should a manager be able to close a group (read-only, kept)? Not in the brief's list | Not built |
| OD-CHAT-4 | Message corrections (with the original kept), email or push notifications. Attachments were decided 2026-12-18 (`ADR-131`) | Not built; each needs its own approval |
| OD-CHAT-5 | Wording of the notice that messages are kept and may be reviewed by an administrator | "Messages are kept permanently and may be reviewed by a system administrator." |
