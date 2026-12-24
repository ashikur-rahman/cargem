import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import Icon from "@/components/ui/Icon";
import MessagesSwitch from "@/components/layout/MessagesSwitch";
import {
  chatApi,
  plainPreview,
  initials,
  type ConversationFilter,
  type ConversationSummary,
} from "@/features/chat/api";
import ChatThread from "@/features/chat/components/ChatThread";
import {
  NewConversationDialog,
  NewGroupDialog,
} from "@/features/chat/components/NewChatDialogs";
import { ApiError } from "@/lib/api-client";
import { formatDayHeading, formatTime, londonDay } from "@/lib/format";
import { P, useCan } from "@/lib/permissions";

/** How often the conversation list refreshes (ADR-126). */
const LIST_POLL_MS = 15_000;

const FILTERS: { code: ConversationFilter; label: string }[] = [
  { code: "ALL", label: "All" },
  { code: "PRIVATE", label: "Private" },
  { code: "GROUP", label: "Groups" },
  { code: "UNREAD", label: "Unread" },
];

/**
 * Chat (ROUTE-31, M-CHAT §5): the person's conversations on the left, newest activity first, the
 * chosen one on the right. The filter and the open conversation are in the URL. New group shows only
 * for chat.create_group; the API refuses it to anyone else.
 */
export default function ChatPage() {
  const [params, setParams] = useSearchParams();
  const filter = (params.get("filter") as ConversationFilter | null) ?? "ALL";
  const open = Number(params.get("c") ?? 0);
  const [q, setQ] = useState("");
  const [newChat, setNewChat] = useState(false);
  const [newGroup, setNewGroup] = useState(false);
  const canCreateGroup = useCan(P.chatCreateGroup);

  function set(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: key !== "c" });
  }

  const list = useQuery({
    queryKey: ["chat", "conversations", filter],
    queryFn: () => chatApi.conversations(filter),
    refetchInterval: LIST_POLL_MS,
  });
  const needle = q.trim().toLowerCase();
  const rows = (list.data?.conversations ?? []).filter(
    (c) => !needle || c.name.toLowerCase().includes(needle),
  );

  return (
    <main className={`page page-wide messages${open ? " has-open" : ""}`}>
      <header className="page-header">
        <div>
          <h1>Chat</h1>
          <p className="page-subtitle">
            Message colleagues privately or in groups.
          </p>
        </div>
        <div className="chat-header-actions">
          <button
            type="button"
            className="button-secondary"
            onClick={() => setNewChat(true)}
          >
            New conversation
          </button>
          {canCreateGroup && (
            <button
              type="button"
              className="button-primary"
              onClick={() => setNewGroup(true)}
            >
              New group
            </button>
          )}
        </div>
      </header>
      <MessagesSwitch />

      <div className="inbox chat">
        <section className="card inbox-list" aria-labelledby="chat-list-title">
          <h2 id="chat-list-title" className="visually-hidden">
            Conversations
          </h2>
          <nav className="view-switch inbox-channels" aria-label="Show">
            {FILTERS.map((f) => (
              <button
                key={f.code}
                type="button"
                className={`view-switch-item${filter === f.code ? " active" : ""}`}
                aria-pressed={filter === f.code}
                onClick={() => set("filter", f.code === "ALL" ? "" : f.code)}
              >
                {f.label}
              </button>
            ))}
          </nav>
          <label htmlFor="chat-q" className="visually-hidden">
            Search conversations
          </label>
          <span className="board-search-box inbox-search">
            <Icon name="search" size={16} />
            <input
              id="chat-q"
              type="search"
              placeholder="Name or group"
              value={q}
              onChange={(e) => setQ(e.target.value)}
            />
          </span>
          {list.isLoading && (
            <p className="text-subtle">Loading conversations…</p>
          )}
          {list.isError && (
            <ErrorState
              message="Could not load your conversations."
              requestId={
                list.error instanceof ApiError
                  ? list.error.problem.requestId
                  : undefined
              }
              onRetry={() => void list.refetch()}
            />
          )}
          {list.data && rows.length === 0 && (
            <p className="text-subtle inbox-empty">
              {q || filter !== "ALL"
                ? "No conversations match."
                : "No conversations yet. Start one with New conversation."}
            </p>
          )}
          {rows.length > 0 && (
            <ul className="inbox-rows">
              {rows.map((c) => (
                <ChatRow
                  key={c.id}
                  row={c}
                  active={c.id === open}
                  onOpen={() => set("c", String(c.id))}
                />
              ))}
            </ul>
          )}
        </section>

        <div className="inbox-pane">
          {/* On a phone the list and the conversation take turns (ADR-141). */}
          {open > 0 && (
            <button
              type="button"
              className="button-ghost phone-back"
              onClick={() => set("c", "")}
            >
              <Icon name="chevron-left" size={22} /> Messages
            </button>
          )}
          {!open ? (
            <EmptyState
              title="Choose a conversation"
              description="Pick one on the left, or start a new conversation."
            />
          ) : (
            <ChatThread key={open} id={open} />
          )}
        </div>
      </div>

      <NewConversationDialog
        open={newChat}
        onClose={() => setNewChat(false)}
        onOpened={(c) => {
          setNewChat(false);
          set("c", String(c.id));
        }}
      />
      {canCreateGroup && (
        <NewGroupDialog
          open={newGroup}
          onClose={() => setNewGroup(false)}
          onCreated={(c) => {
            setNewGroup(false);
            set("c", String(c.id));
          }}
        />
      )}
    </main>
  );
}

function ChatRow({
  row,
  active,
  onOpen,
}: {
  row: ConversationSummary;
  active: boolean;
  onOpen: () => void;
}) {
  const when = row.lastMessageAt
    ? londonDay(row.lastMessageAt) === londonDay(new Date())
      ? formatTime(row.lastMessageAt)
      : formatDayHeading(londonDay(row.lastMessageAt))
    : "";
  return (
    <li>
      <button
        type="button"
        className={`inbox-row chat-row${active ? " is-active" : ""}${row.unread > 0 ? " has-unread" : ""}`}
        aria-current={active ? "true" : undefined}
        onClick={onOpen}
      >
        <span
          className={`chat-avatar${row.kind === "GROUP" ? " is-group" : ""}`}
          aria-hidden="true"
        >
          {initials(row.name)}
        </span>
        <span className="chat-row-text">
          <span className="inbox-row-top">
            <span className="inbox-row-name">{row.name}</span>
            <span className="inbox-row-time">{when}</span>
          </span>
          <span className="chat-row-bottom">
            <span className="inbox-row-snippet">
              {row.left
                ? "You left this group"
                : row.lastMessageAt && !row.lastMessage
                  ? `${row.lastSender ? `${row.lastSender}: ` : ""}Sent a file`
                  : row.lastMessage
                    ? `${row.lastSender ? `${row.lastSender}: ` : ""}${plainPreview(row.lastMessage)}`
                    : row.kind === "GROUP"
                      ? "Group created"
                      : "No messages yet"}
            </span>
            {row.unread > 0 && (
              <span className="chat-unread" aria-label={`${row.unread} unread`}>
                {row.unread}
              </span>
            )}
          </span>
        </span>
      </button>
    </li>
  );
}
