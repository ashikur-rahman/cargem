# 2026-12-18 — Internal chat and group messaging (M-CHAT)

**Owner:** the chat thread (Claude). **Requested by:** the owner, 09:04: "Today you will create a Group chat
feature", with the brief *CARGEM – Internal Chat & Group Messaging System*.

## Goal

Private one-to-one messages and group conversations for staff. Messages are permanent and can't be edited or deleted.
History is organised by day and archived daily, and a read-only monitoring panel for the System Administrator is
audited. Dealerships are isolated and updates arrive in near real time.

## Inspected first (AGENTS §1a)

- There was no internal messaging or notification module. `lead_messages` is the **customer-facing** conversation
  on a lead and is not reused; teams (`crm_teams`) are not chat groups.
- Reused:
  - `audit_logs` for monitoring access (no second access-log table);
  - `IdentityPort` for people and names;
  - the `dealership_memberships` composite foreign keys for isolation;
  - the append-only trigger pattern from V22_26;
  - the Inbox two-pane layout and its CSS.
- Classification: **absent**, so it was built new as a module of its own (`ADR-125`).

## Decisions

- **`ADR-125`: a `chat` module with three capabilities.**
  - `chat.use` goes to every role.
  - `chat.create_group` goes to System Admin, Sales Manager and Controller.
  - `chat.monitor` goes to System Admin only.
  - The owner's brief is the approval: its permission table names exactly these grants.
  - The catalog grows from 47 to 50 codes.
- **`ADR-126`: polling instead of WebSockets.** No new dependency is needed. The open conversation polls every 4 s and
  the list and the unread badge every 15 s.
- **`ADR-127`: messages are immutable.**
  - There is no edit or delete endpoint or UI.
  - Database triggers refuse UPDATE and DELETE on messages, membership history and daily archives.
  - The daily archive is an index and moves nothing.
  - Monitoring writes `CHAT_CONVERSATION_MONITORED` or `CHAT_MESSAGES_SEARCHED` to `audit_logs`, with no message
    content.
- **Group management:** a group is managed by its current managers who also hold `chat.create_group`. Anyone can
  leave. The last manager can't be removed.
- **Former members:** a removed member keeps read access to messages up to the time they left and can't post. A
  re-added member sees everything (`OD-CHAT-2` default).
- **Deactivated colleagues:** they disappear from the people list and can't receive new private messages. Their name
  stays on what they wrote (`IdentityPort.historicalNames`).

## Files changed

- **Docs:**
  - `docs/product/modules/M-CHAT.md` (new);
  - `DECISIONS.md` (`ADR-125…127`);
  - `PRODUCT_REQUIREMENTS.md` §6e (`FR-CHAT-001…013`);
  - `USER_STORIES.md` (`US-CHAT-001…006`);
  - `TESTING_STRATEGY.md` (`TST-CHAT-001…006`);
  - `TRACEABILITY_MATRIX.md`;
  - `SECURITY_DESIGN.md` (catalog 50, grants, audit row);
  - `API_SPECIFICATION.md` §2.7g (`EP-CHAT`, 20 endpoints, total 250, three error codes);
  - `ERD.md` §6d;
  - `UI_UX_SPECIFICATION.md` (`ROUTE-31`, `ROUTE-32`);
  - `scripts/doc-lint.mjs` (module `chat`).
- **Migration:** `V22_30__internal_chat.sql`.
  - Five tables: conversations, participants, messages, membership history and daily archives.
  - The triggers and the three permissions with their grants.
- **Backend:**
  - `com.cargem.chat` (api DTOs; `ChatAccess`, `ChatService`, `ChatGroupService`, `ChatMonitorService`,
    `ChatArchiveJob`; `ChatController`, `ChatMonitorController`);
  - `ErrorCode`, `Permissions`, `AuditAction`;
  - `IdentityPort` / `IdentityPortAdapter` / `MembershipRepository` (`historicalNames`).
- **Tests:**
  - `ChatTest` (8), `ChatSecurityTest` (7);
  - `PermissionsCatalogTest` and `PermissionMatrixTest` updated for the approved grants.
- **Frontend:**
  - `features/chat/` (api, unread hook, MessageList, PeoplePicker, NewChatDialogs, GroupInfoDialog, ChatThread,
    ChatNotice, `api.test.ts`);
  - `routes/chat/ChatPage.tsx`, `routes/admin/ChatMonitorPage.tsx`;
  - `App.tsx` routes;
  - `AppShell.tsx` (Chat link with unread badge, Chat monitoring, the new-message notice);
  - `lib/permissions.ts`, `styles/chat.css`, `main.tsx`;
  - `generated/openapi.ts` regenerated.
- **E2E:** `e2e/chat.spec.ts`, `e2e/chat-monitor.spec.ts`, `e2e/support/seed-e2e-admin.mjs` (a local-only test
  System Administrator; it assigns an existing role and creates none).

## Tested (automated)

- Backend chat and permission tests:
  - unit 10/10;
  - integration 8/8 (`ChatTest`);
  - security 21/21 (`ChatSecurityTest` and the permission matrix).
- Full backend suite with `--rerun-tasks`: test 117/117, integrationTest 153/153, securityTest 102/102, spotlessCheck clean.
- Frontend: tsc and eslint clean; vitest 33/33 (3 new).
- Playwright, run one at a time against the local stack, both axe-clean:
  - `chat.spec.ts` 1/1: a manager and an executive chat privately and in a group, and the unread badge, the reply
    and "Read by 1" arrive without a reload;
  - `chat-monitor.spec.ts` 1/1: the admin reads, searches, and finds no way to change anything.

## Later the same morning

- 09:49 the owner could not see Chat: their session predated `V22_30`; permissions are read at sign-in, so signing
  in again shows it. No change.
- 09:57 red unread bubbles, then 09:58 "no teal is ok": back to teal (`847ebf6`, `b008788`).
- 10:10 the message box: the `ADR-100` rich-text editor (extended with `compact`, `placeholder` and `onEnter`),
  messages rendered from the same markup, `plainPreview` for list previews, a `send` icon. No new dependency.

## Afternoon: attachments (client 15:41)

- Asked: *"In team/group chat add options to add attachment files while uploading use file compression methods."*
- Inspected: `FileStorage` (JPEG, PNG, PDF by magic bytes; images re-encoded without EXIF), its read path
  `EP-FILE-005` (gated by `documents.view_customer_files`, so unsuitable for chat), multipart limits (20/25 MB).
- Decided `ADR-131`: files go in the same request as the message; photos compressed in the browser (canvas, no
  library) and re-encoded on the server; chat has its own audited read paths; private and group chats alike.
- Files: `V22_33__chat_attachments.sql`; `ChatAttachmentService`, `ChatFileResponses`, `ChatService`,
  `ChatController`, `ChatMonitorController`, `ChatDtos`, `AuditAction`; `ChatAttachmentTest`, `HttpSession.multipart`;
  frontend `features/chat/compress.ts`, `pending.ts`, `AttachmentList`, `PendingFiles`, `ChatThread`, `MessageList`,
  `ChatPage`, `ChatMonitorPage`, `Icon` (paperclip, x), `chat.css`; `e2e/support/png.ts`, `chat.spec.ts`; docs.
- Local DB backed up to `C:\cargem-backups\cargem-before-chat-attachments-20261218.dump`, then at **V22.33**.
- Not done: Word or Excel files (`FileStorage` refuses them; needs its own decision); pasting an image into the box.

## Open decisions (owner)

- `OD-CHAT-1`: retention. The default is permanent; nothing is ever deleted.
- `OD-CHAT-2`: whether later members see earlier messages. The default is yes.
- `OD-CHAT-3`: closing a group. Not built.
- `OD-CHAT-4`: attachments, corrections and email or push notifications. Not built.
- `OD-CHAT-5`: the wording of the notice that tells staff messages are kept and may be reviewed. A draft is in use.

## Next step

The owner tries `/chat` with two staff accounts and `/admin/chat-monitor` as the administrator, then answers
`OD-CHAT-1…5`. Nothing is pushed until the owner says so.
