import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import Pager from "@/components/ui/Pager";
import {
  chatMonitorApi,
  historyText,
  type ConversationKind,
} from "@/features/chat/api";
import MessageList from "@/features/chat/components/MessageList";
import { ApiError } from "@/lib/api-client";
import { formatDate, formatDayHeading } from "@/lib/format";
import { renderMarkup } from "@/lib/rich-text";

const TABS = [
  { code: "", label: "Conversations" },
  { code: "search", label: "Search messages" },
  { code: "archive", label: "Daily archive" },
] as const;

/**
 * Chat monitoring (ROUTE-32, EP-CHAT-020…025, ADR-127): System Admin only, read-only, separate from the
 * admin's own chat. Every conversation opened and every search is written to the audit log; the page
 * says so. Filters, tab and the open conversation are in the URL.
 */
export default function ChatMonitorPage() {
  const [params, setParams] = useSearchParams();
  const tab = params.get("tab") ?? "";
  const open = Number(params.get("c") ?? 0);
  const get = (k: string) => params.get(k) ?? "";

  function set(values: Record<string, string>) {
    const next = new URLSearchParams(params);
    for (const [k, v] of Object.entries(values)) {
      if (v) next.set(k, v);
      else next.delete(k);
    }
    setParams(next);
  }

  return (
    <main className="page page-wide">
      <header className="page-header">
        <div>
          <h1>Chat monitoring</h1>
          <p className="page-subtitle">
            Read-only view of every conversation in the dealership.
          </p>
        </div>
      </header>
      <p className="notice notice-warning" role="note">
        <strong>
          Every conversation you open and every search is recorded in the audit
          log.
        </strong>{" "}
        Nothing here can change or delete a message.
      </p>

      <nav
        className="view-switch chat-monitor-tabs"
        aria-label="Monitoring views"
      >
        {TABS.map((t) => (
          <button
            key={t.code}
            type="button"
            className={`view-switch-item${tab === t.code ? " active" : ""}`}
            aria-pressed={tab === t.code}
            onClick={() => set({ tab: t.code, c: "", page: "" })}
          >
            {t.label}
          </button>
        ))}
      </nav>

      {open ? (
        <MonitoredConversation id={open} onBack={() => set({ c: "" })} />
      ) : tab === "search" ? (
        <SearchView
          q={get("q")}
          day={get("day")}
          page={Number(get("page") || 0)}
          set={set}
        />
      ) : tab === "archive" ? (
        <ArchiveView page={Number(get("page") || 0)} set={set} />
      ) : (
        <ConversationsView
          type={get("type")}
          person={get("person")}
          group={get("group")}
          day={get("day")}
          page={Number(get("page") || 0)}
          set={set}
        />
      )}
    </main>
  );
}

type Setter = (values: Record<string, string>) => void;

function ConversationsView(f: {
  type: string;
  person: string;
  group: string;
  day: string;
  page: number;
  set: Setter;
}) {
  const [group, setGroup] = useState(f.group);
  const people = useQuery({
    queryKey: ["chat", "monitor", "people"],
    queryFn: () => chatMonitorApi.people(),
  });
  const list = useQuery({
    queryKey: [
      "chat",
      "monitor",
      "list",
      f.type,
      f.person,
      f.group,
      f.day,
      f.page,
    ],
    queryFn: () =>
      chatMonitorApi.conversations({
        type: f.type,
        person: f.person,
        group: f.group,
        day: f.day,
        page: f.page,
      }),
  });
  return (
    <section className="card" aria-label="Conversations">
      <form
        className="toolbar"
        onSubmit={(e) => {
          e.preventDefault();
          f.set({ group, page: "" });
        }}
      >
        <div className="field toolbar-field">
          <label htmlFor="mon-type">Type</label>
          <select
            id="mon-type"
            value={f.type}
            onChange={(e) => f.set({ type: e.target.value, page: "" })}
          >
            <option value="">Private and groups</option>
            <option value="PRIVATE">Private</option>
            <option value="GROUP">Groups</option>
          </select>
        </div>
        <div className="field toolbar-field">
          <label htmlFor="mon-person">Person</label>
          <select
            id="mon-person"
            value={f.person}
            onChange={(e) => f.set({ person: e.target.value, page: "" })}
          >
            <option value="">Anyone</option>
            {(people.data?.people ?? []).map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field toolbar-field">
          <label htmlFor="mon-group">Group name</label>
          <input
            id="mon-group"
            type="search"
            value={group}
            onChange={(e) => setGroup(e.target.value)}
          />
        </div>
        <div className="field toolbar-field">
          <label htmlFor="mon-day">Day</label>
          <input
            id="mon-day"
            type="date"
            value={f.day}
            onChange={(e) => f.set({ day: e.target.value, page: "" })}
          />
        </div>
        <button type="submit" className="button-secondary">
          Find
        </button>
      </form>
      {list.isLoading && <p className="text-subtle">Loading…</p>}
      {list.isError && (
        <ErrorState
          message="Could not load conversations."
          requestId={
            list.error instanceof ApiError
              ? list.error.problem.requestId
              : undefined
          }
          onRetry={() => void list.refetch()}
        />
      )}
      {list.data && list.data.total === 0 && (
        <EmptyState
          title="No conversations"
          description="Nothing matches these filters."
        />
      )}
      {list.data && list.data.total > 0 && (
        <>
          <p className="text-subtle">{list.data.total} conversations</p>
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Conversation</th>
                <th scope="col">Type</th>
                <th scope="col">People</th>
                <th scope="col">Messages</th>
                <th scope="col">Last activity</th>
                <th scope="col">
                  <span className="visually-hidden">Open</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {list.data.conversations.map((c) => (
                <tr key={c.id}>
                  <td>{c.name}</td>
                  <td>{kindLabel(c.kind)}</td>
                  <td>{c.participants.length}</td>
                  <td>{c.messages}</td>
                  <td>
                    {c.lastMessageAt
                      ? formatDate(c.lastMessageAt)
                      : `Created ${formatDate(c.createdAt)}`}
                  </td>
                  <td>
                    <button
                      type="button"
                      className="button-ghost"
                      onClick={() => f.set({ c: String(c.id) })}
                    >
                      Open
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager
            page={list.data.page}
            totalPages={list.data.totalPages}
            total={list.data.total}
            noun="conversations"
            onPage={(p: number) => f.set({ page: p ? String(p) : "" })}
          />
        </>
      )}
    </section>
  );
}

function SearchView({
  q,
  day,
  page,
  set,
}: {
  q: string;
  day: string;
  page: number;
  set: Setter;
}) {
  const [words, setWords] = useState(q);
  const results = useQuery({
    queryKey: ["chat", "monitor", "search", q, day, page],
    queryFn: () => chatMonitorApi.search(q, day, page),
    enabled: q.trim().length >= 2,
  });
  return (
    <section className="card" aria-label="Search messages">
      <form
        className="toolbar"
        onSubmit={(e) => {
          e.preventDefault();
          set({ q: words.trim(), page: "" });
        }}
      >
        <div className="field toolbar-field">
          <label htmlFor="mon-q">Words</label>
          <input
            id="mon-q"
            type="search"
            minLength={2}
            maxLength={100}
            value={words}
            onChange={(e) => setWords(e.target.value)}
          />
        </div>
        <div className="field toolbar-field">
          <label htmlFor="mon-search-day">Day</label>
          <input
            id="mon-search-day"
            type="date"
            value={day}
            onChange={(e) => set({ day: e.target.value, page: "" })}
          />
        </div>
        <button
          type="submit"
          className="button-primary"
          disabled={words.trim().length < 2}
        >
          Search
        </button>
      </form>
      {results.isLoading && <p className="text-subtle">Searching…</p>}
      {results.isError && (
        <p className="form-error" role="alert">
          {results.error instanceof ApiError
            ? results.error.problem.detail
            : "The search failed."}
        </p>
      )}
      {results.data && results.data.total === 0 && (
        <p className="text-subtle">No messages contain those words.</p>
      )}
      {results.data && results.data.total > 0 && (
        <>
          <p className="text-subtle">{results.data.total} messages</p>
          <ul className="chat-hits">
            {results.data.hits.map((h) => (
              <li key={h.messageId} className="chat-hit">
                <div className="chat-message-meta">
                  <span className="chat-message-sender">{h.senderName}</span>
                  <span className="text-subtle">
                    in {h.conversationName} ({kindLabel(h.conversationKind)}) ·{" "}
                    {formatDate(h.sentAt)}
                  </span>
                </div>
                <div className="chat-message-body message-rich">{renderMarkup(h.body)}</div>
                <button
                  type="button"
                  className="button-ghost"
                  onClick={() => set({ c: String(h.conversationId) })}
                >
                  Open conversation
                </button>
              </li>
            ))}
          </ul>
          <Pager
            page={results.data.page}
            totalPages={results.data.totalPages}
            total={results.data.total}
            noun="messages"
            onPage={(p: number) => set({ page: p ? String(p) : "" })}
          />
        </>
      )}
    </section>
  );
}

function ArchiveView({ page, set }: { page: number; set: Setter }) {
  const archives = useQuery({
    queryKey: ["chat", "monitor", "archives", page],
    queryFn: () => chatMonitorApi.archives(page),
  });
  return (
    <section className="card" aria-label="Daily archive">
      <p className="text-subtle">
        Each finished day is indexed overnight. Archiving moves and deletes
        nothing; every message stays readable.
      </p>
      {archives.isLoading && <p className="text-subtle">Loading…</p>}
      {archives.data && archives.data.days.length === 0 && (
        <EmptyState
          title="Nothing archived yet"
          description="The first day is archived the night after it ends."
        />
      )}
      {archives.data && archives.data.days.length > 0 && (
        <>
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Day</th>
                <th scope="col">Conversations</th>
                <th scope="col">Messages</th>
                <th scope="col">
                  <span className="visually-hidden">Open</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {archives.data.days.map((d) => (
                <tr key={d.day}>
                  <td>{formatDayHeading(d.day)}</td>
                  <td>{d.conversations}</td>
                  <td>{d.messages}</td>
                  <td>
                    <button
                      type="button"
                      className="button-ghost"
                      onClick={() => set({ tab: "", day: d.day, page: "" })}
                    >
                      Show conversations
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager
            page={archives.data.page}
            totalPages={archives.data.totalPages}
            total={archives.data.total}
            noun="days"
            onPage={(p: number) => set({ page: p ? String(p) : "" })}
          />
        </>
      )}
    </section>
  );
}

function MonitoredConversation({
  id,
  onBack,
}: {
  id: number;
  onBack: () => void;
}) {
  const [day, setDay] = useState("");
  const detail = useQuery({
    queryKey: ["chat", "monitor", "conversation", id],
    queryFn: () => chatMonitorApi.conversation(id),
  });
  const messages = useQuery({
    queryKey: ["chat", "monitor", "messages", id, day],
    queryFn: () => chatMonitorApi.messages(id, day ? { day } : {}),
  });
  if (detail.isLoading)
    return <div className="card skeleton-block chat-skeleton" />;
  if (detail.isError || !detail.data) {
    return (
      <ErrorState
        message="Could not open this conversation."
        requestId={
          detail.error instanceof ApiError
            ? detail.error.problem.requestId
            : undefined
        }
        onRetry={() => void detail.refetch()}
      />
    );
  }
  const c = detail.data;
  return (
    <div className="chat-monitor-open">
      <p>
        <button type="button" className="button-ghost" onClick={onBack}>
          ← Back to the list
        </button>
      </p>
      <div className="inbox chat">
        <section className="card" aria-labelledby="mon-people-title">
          <h2 id="mon-people-title">{c.name}</h2>
          <p className="text-subtle">
            {kindLabel(c.kind)} · created by {c.createdByName} on{" "}
            {formatDate(c.createdAt)}
          </p>
          {c.description && <p>{c.description}</p>}
          <h3>People</h3>
          <ul className="chat-members">
            {c.participants.map((p) => (
              <li key={p.userId}>
                <span className="chat-member-name">{p.name}</span>
                {p.manager && <span className="chip">Manager</span>}
                <span className="text-subtle">
                  joined {formatDate(p.joinedAt)}
                  {p.leftAt ? `, left ${formatDate(p.leftAt)}` : ""}
                </span>
              </li>
            ))}
          </ul>
          {c.history.length > 0 && (
            <>
              <h3>Membership history</h3>
              <ol className="chat-history">
                {c.history.map((h, i) => (
                  <li key={i}>
                    {historyText(h)}{" "}
                    <time className="text-subtle">{formatDate(h.at)}</time>
                  </li>
                ))}
              </ol>
            </>
          )}
        </section>
        <section className="card chat-thread" aria-label="Messages">
          <div className="toolbar">
            <div className="field toolbar-field">
              <label htmlFor="mon-conv-day">Day</label>
              <input
                id="mon-conv-day"
                type="date"
                value={day}
                onChange={(e) => setDay(e.target.value)}
              />
            </div>
            {day && (
              <button
                type="button"
                className="button-ghost"
                onClick={() => setDay("")}
              >
                Latest
              </button>
            )}
          </div>
          <div className="chat-scroll">
            {messages.isLoading && (
              <p className="text-subtle">Loading messages…</p>
            )}
            {messages.data && messages.data.messages.length === 0 && (
              <p className="text-subtle">No messages.</p>
            )}
            {messages.data && (
              <MessageList
                messages={messages.data.messages}
                kind={c.kind as ConversationKind}
                readStatus={false}
                monitor
              />
            )}
          </div>
        </section>
      </div>
    </div>
  );
}

function kindLabel(kind: ConversationKind): string {
  return kind === "GROUP" ? "Group" : "Private";
}
