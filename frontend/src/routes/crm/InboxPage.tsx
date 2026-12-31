import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import Icon from "@/components/ui/Icon";
import MessagesSwitch from "@/components/layout/MessagesSwitch";
import { crmApi } from "@/features/crm/api";
import LeadConversation from "@/features/crm/components/LeadConversation";
import {
  CHANNEL_NAMES,
  INBOX_CHANNELS,
  type InboxItem,
  inboxApi,
  isRecordedOnly,
} from "@/features/crm/inbox";
import WaitingChats from "@/features/whatsapp/WaitingChats";
import WhatsAppPanel from "@/features/whatsapp/WhatsAppPanel";
import {
  useWhatsAppChat,
  useWhatsAppUnread,
} from "@/features/whatsapp/useWhatsApp";
import { ApiError } from "@/lib/api-client";
import { formatShort } from "@/lib/format";

/**
 * The inbox (EP-LBC-023, client 17 Dec, after the "Messages" reference): leads with a conversation on
 * the left, newest first; the chosen lead's conversation on the right, the same panel as on the lead
 * page. Channel and the chosen lead are in the URL. Under WhatsApp the pane is the chat itself once it
 * is connected (ADR-161). SMS is recorded, not delivered (OD-INT-7), and the page says so.
 */
export default function InboxPage() {
  const [params, setParams] = useSearchParams();
  const channel = params.get("channel") ?? "";
  const chosen = params.get("lead") ?? "";
  const q = params.get("q") ?? "";

  function set(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: key !== "lead" });
  }

  // The server searches, in every message and not only the latest, once the person stops typing.
  const [term, setTerm] = useState(q.trim());
  useEffect(() => {
    const timer = window.setTimeout(() => setTerm(q.trim()), 250);
    return () => window.clearTimeout(timer);
  }, [q]);
  const inbox = useQuery({
    queryKey: ["crm", "inbox", channel, term],
    queryFn: () => inboxApi.list(channel, term),
    placeholderData: (shown, before) => (before?.queryKey[2] === channel ? shown : undefined),
    refetchInterval: 15_000,
  });
  const rows = inbox.data ?? [];

  const connected = useWhatsAppUnread().data?.connected ?? false;
  const whatsApp = useWhatsAppChat(chosen, !!chosen && channel === "WHATSAPP");
  const lead = useQuery({
    queryKey: ["crm", "lead", chosen],
    queryFn: () => crmApi.lead(chosen),
    enabled: !!chosen,
  });

  return (
    <main className={`page page-wide messages${chosen ? " has-open" : ""}`}>
      <header className="page-header">
        <div>
          <h1>Inbox</h1>
          <p className="page-subtitle">
            Every lead's latest message, newest first.
          </p>
        </div>
      </header>
      <MessagesSwitch />

      <p className="notice inbox-notice" role="note">
        <strong>
          {connected
            ? "SMS is not connected."
            : "WhatsApp and SMS are not connected."}
        </strong>{" "}
        {connected
          ? "Texts are recorded here for the team, not delivered to the customer."
          : "Messages on those channels are recorded here for the team, not delivered to the customer. Email is sent from your own address."}
      </p>
      <WaitingChats />

      <div className="inbox">
        <section className="card inbox-list" aria-labelledby="inbox-list-title">
          <h2 id="inbox-list-title" className="visually-hidden">
            Conversations
          </h2>
          <nav className="view-switch inbox-channels" aria-label="Channels">
            {INBOX_CHANNELS.map((c) => (
              <button
                key={c.code}
                type="button"
                className={`view-switch-item${channel === c.code ? " active" : ""}`}
                aria-pressed={channel === c.code}
                onClick={() => set("channel", c.code)}
              >
                {c.label}
              </button>
            ))}
          </nav>
          <label htmlFor="inbox-q" className="visually-hidden">
            Search conversations
          </label>
          <span className="board-search-box inbox-search">
            <Icon name="search" size={16} />
            <input
              id="inbox-q"
              type="search"
              maxLength={100}
              placeholder="Name, number, reg or words"
              value={q}
              onChange={(e) => set("q", e.target.value)}
            />
          </span>

          {inbox.isLoading && (
            <p className="text-subtle">Loading conversations…</p>
          )}
          {inbox.isError && (
            <ErrorState
              message="Could not load the inbox."
              requestId={
                inbox.error instanceof ApiError
                  ? inbox.error.problem.requestId
                  : undefined
              }
              onRetry={() => void inbox.refetch()}
            />
          )}
          {inbox.data && rows.length === 0 && (
            <p className="text-subtle inbox-empty">
              {q || channel
                ? "No conversations match."
                : "No conversations yet."}
            </p>
          )}
          {rows.length > 0 && (
            <ul className="inbox-rows">
              {rows.map((r) => (
                <InboxRow
                  key={r.leadPublicId}
                  row={r}
                  active={r.leadPublicId === chosen}
                  onOpen={() => set("lead", r.leadPublicId)}
                />
              ))}
            </ul>
          )}
        </section>

        <div className="inbox-pane">
          {/* On a phone the list and the conversation take turns (ADR-141). */}
          {chosen && (
            <button
              type="button"
              className="button-ghost phone-back"
              onClick={() => set("lead", "")}
            >
              <Icon name="chevron-left" size={22} /> Messages
            </button>
          )}
          {!chosen && (
            <EmptyState
              title="Choose a conversation"
              description="Pick a lead on the left to read and reply to its messages."
            />
          )}
          {chosen && lead.isLoading && (
            <div className="card skeleton-block inbox-skeleton" />
          )}
          {chosen && lead.isError && (
            <ErrorState
              message="Could not open this lead."
              requestId={
                lead.error instanceof ApiError
                  ? lead.error.problem.requestId
                  : undefined
              }
              onRetry={() => void lead.refetch()}
            />
          )}
          {lead.data && chosen && (
            <>
              <div className="card inbox-pane-header">
                <div>
                  <h2 className="inbox-lead-name">{lead.data.customerName}</h2>
                  <p className="text-subtle">
                    {[
                      lead.data.stageLabel,
                      lead.data.assignedUserName ?? "Unassigned",
                    ].join(" · ")}
                  </p>
                </div>
                <Link className="button-secondary" to={`/crm/leads/${chosen}`}>
                  Open lead
                </Link>
              </div>
              {channel === "WHATSAPP" &&
              whatsApp.data &&
              (whatsApp.data.connected || whatsApp.data.conversationId) ? (
                <section
                  key={chosen}
                  ref={bringIntoView}
                  className="card inbox-whatsapp"
                  aria-label="WhatsApp chat"
                >
                  <WhatsAppPanel lead={lead.data} chat={whatsApp.data} />
                </section>
              ) : (
                <LeadConversation
                  key={chosen}
                  lead={lead.data}
                  onWhatsApp={
                    connected ? () => set("channel", "WHATSAPP") : undefined
                  }
                />
              )}
            </>
          )}
        </div>
      </div>
    </main>
  );
}

/** The text box is at the end of the chat, so an opened chat is brought into view as a whole. */
function bringIntoView(chat: HTMLElement | null) {
  chat?.scrollIntoView({ block: "nearest" });
}

function InboxRow({
  row,
  active,
  onOpen,
}: {
  row: InboxItem;
  active: boolean;
  onOpen: () => void;
}) {
  const recorded = isRecordedOnly(row);
  return (
    <li>
      <button
        type="button"
        className={`inbox-row${active ? " is-active" : ""}${row.unread > 0 ? " has-unread" : ""}`}
        aria-current={active ? "true" : undefined}
        onClick={onOpen}
      >
        <span className="inbox-row-top">
          <span className="inbox-row-name">{row.leadName}</span>
          {row.unread > 0 && (
            <span className="chat-unread">
              {row.unread}
              <span className="sr-only"> unread</span>
            </span>
          )}
          <time className="inbox-row-time" dateTime={row.occurredAt}>
            {formatShort(row.occurredAt)}
          </time>
        </span>
        <span className="inbox-row-meta">
          <span className="chip">
            {CHANNEL_NAMES[row.channel] ?? row.channel}
          </span>
          {recorded && (
            <span className="chip chip-muted">Recorded, not sent</span>
          )}
          {row.sendStatus === "FAILED" && (
            <span className="badge badge-danger">Not sent</span>
          )}
          {row.vehicleRegistration && (
            <span className="reg-plate">
              {row.vehicleRegistration}
            </span>
          )}
        </span>
        <span className="inbox-row-snippet">
          {row.direction === "INBOUND"
            ? ""
            : row.actorName
              ? `${row.actorName}: `
              : ""}
          {row.subject ? `${row.subject} — ` : ""}
          {row.snippet}
        </span>
        <span className="inbox-row-foot">
          {row.messageCount} {row.messageCount === 1 ? "message" : "messages"}
          {row.assignedUserName
            ? ` · ${row.assignedUserName}`
            : " · Unassigned"}
        </span>
      </button>
    </li>
  );
}
