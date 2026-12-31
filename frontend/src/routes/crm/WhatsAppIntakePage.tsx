import { keepPreviousData, useMutation, useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import MessagesSwitch from "@/components/layout/MessagesSwitch";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import LeadForm from "@/features/whatsapp/LeadForm";
import MatchDialog from "@/features/whatsapp/MatchDialog";
import { Bubble } from "@/features/whatsapp/WhatsAppPanel";
import {
  type IntakeState,
  type WhatsAppIntakeChat,
  type WhatsAppIntakeItem,
  waApi,
} from "@/features/whatsapp/api";
import { byDay, since, whyWaiting } from "@/features/whatsapp/chat";
import { useWhatsAppChanged } from "@/features/whatsapp/useWhatsApp";
import { ApiError } from "@/lib/api-client";
import { formatDayHeading, formatShort } from "@/lib/format";

const TABS = [
  { code: "NEW", label: "New", count: "fresh" },
  { code: "JUNK", label: "Junk", count: "junk" },
  { code: "BLOCKED", label: "Blocked", count: "blocked" },
] as const;

const EMPTY: Record<IntakeState, string> = {
  NEW: "Nobody is waiting. Messages from numbers no customer has show up here.",
  JUNK: "No junk.",
  BLOCKED: "Nobody is blocked.",
};

/**
 * WhatsApp Intake (ADR-170, user 31 Dec 2026): chats from numbers no customer has wait here until
 * someone who may assign leads makes a lead of them, blocks the person or puts them in junk. The tab,
 * the search and the chosen chat are in the URL.
 */
export default function WhatsAppIntakePage() {
  const [params, setParams] = useSearchParams();
  const tab = TABS.find((t) => t.code === params.get("tab"))?.code ?? "NEW";
  const chosen = params.get("chat") ?? "";
  const q = params.get("q") ?? "";
  const changed = useWhatsAppChanged();
  const [page, setPage] = useState(0);
  const [note, setNote] = useState("");
  const [term, setTerm] = useState(q.trim());
  useEffect(() => {
    const timer = window.setTimeout(() => {
      setTerm(q.trim());
      setPage(0);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [q]);

  const list = useQuery({
    queryKey: ["whatsapp", "intake", tab, term, page],
    queryFn: () => waApi.intake(tab, term, page),
    placeholderData: keepPreviousData,
    refetchInterval: 15_000,
  });
  // Not under "whatsapp", and not kept: a chat that was decided is not asked for again.
  const chat = useQuery({
    queryKey: ["whatsapp-intake-chat", chosen],
    queryFn: () => waApi.intakeChat(chosen),
    enabled: !!chosen,
    refetchInterval: 15_000,
    retry: false,
    gcTime: 0,
  });

  function open(next: { tab?: IntakeState; chat?: string; q?: string }) {
    setNote("");
    const to = new URLSearchParams(params);
    for (const [key, value] of Object.entries(next)) {
      if (value) to.set(key, value);
      else to.delete(key);
    }
    setParams(to, { replace: next.q !== undefined });
  }

  // An answer may come when the person has opened the next chat already: that one stays open.
  const latest = useRef({ chosen, open });
  useEffect(() => {
    latest.current = { chosen, open };
  });
  function decided(id: string, said = "") {
    changed();
    if (latest.current.chosen === id) latest.current.open({ chat: "" });
    setNote(said);
  }

  const shown = list.data;
  // While another tab loads, the counts stay and the rows of the tab before it go.
  const rows = shown?.items.filter((r) => r.state === tab) ?? [];
  const loading = list.isLoading || (list.isPlaceholderData && rows.length === 0);
  const gone = chat.error instanceof ApiError && chat.error.status === 404;
  return (
    <main className={`page page-wide messages${chosen ? " has-open" : ""}`}>
      <header className="page-header">
        <div>
          <h1>WhatsApp Intake</h1>
          <p className="page-subtitle">
            Messages from numbers that belong to no customer. Decide what happens with each.
          </p>
        </div>
      </header>
      <MessagesSwitch />
      <div role="status">{note && <p className="notice">{note}</p>}</div>

      <div className="inbox">
        <section className="card inbox-list" aria-labelledby="wa-intake-title">
          <h2 id="wa-intake-title" className="visually-hidden">
            Chats
          </h2>
          <nav className="view-switch inbox-channels" aria-label="Which chats">
            {TABS.map((t) => (
              <button
                key={t.code}
                type="button"
                className={`view-switch-item${tab === t.code ? " active" : ""}`}
                aria-pressed={tab === t.code}
                onClick={() => {
                  setPage(0);
                  open({ tab: t.code, chat: "" });
                }}
              >
                {t.label}
                {shown && shown[t.count] > 0 && ` (${shown[t.count]})`}
              </button>
            ))}
          </nav>
          <label htmlFor="wa-intake-q" className="visually-hidden">
            Search these chats
          </label>
          <span className="board-search-box inbox-search">
            <Icon name="search" size={16} />
            <input
              id="wa-intake-q"
              type="search"
              maxLength={100}
              placeholder="Name, number or words"
              value={q}
              onChange={(e) => open({ q: e.target.value })}
            />
          </span>
          {loading && <p className="text-subtle">Loading chats…</p>}
          {list.isError && (
            <ErrorState
              message="Could not load WhatsApp Intake."
              requestId={
                list.error instanceof ApiError ? list.error.problem.requestId : undefined
              }
              onRetry={() => void list.refetch()}
            />
          )}
          {shown && !loading && rows.length === 0 && (
            <p className="text-subtle inbox-empty">
              {term ? "No chats match." : EMPTY[tab]}
            </p>
          )}
          {rows.length > 0 && (
            <ul className="inbox-rows">
              {rows.map((r) => (
                <IntakeRow
                  key={r.conversationId}
                  row={r}
                  active={r.conversationId === chosen}
                  onOpen={() => open({ chat: r.conversationId })}
                />
              ))}
            </ul>
          )}
          {shown && (page > 0 || shown.more) && (
            <div className="wa-pages">
              <button
                type="button"
                className="button-secondary"
                disabled={page === 0}
                onClick={() => setPage(page - 1)}
              >
                Newer
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={!shown.more}
                onClick={() => setPage(page + 1)}
              >
                Older
              </button>
            </div>
          )}
        </section>

        <div className="inbox-pane">
          {/* On a phone the list and the chat take turns (ADR-141). */}
          {chosen && (
            <button
              type="button"
              className="button-ghost phone-back"
              onClick={() => open({ chat: "" })}
            >
              <Icon name="chevron-left" size={22} /> Intake
            </button>
          )}
          {!chosen && (
            <EmptyState
              title="Choose a chat"
              description="Pick one on the left to read it and decide."
            />
          )}
          {chosen && chat.isLoading && <div className="card skeleton-block inbox-skeleton" />}
          {chosen && gone && (
            <EmptyState
              title="This chat is not in intake any more"
              description="Someone may have made it a lead or deleted it."
            />
          )}
          {chosen && chat.isError && !chat.data && !gone && (
            <ErrorState
              message="Could not open this chat."
              requestId={
                chat.error instanceof ApiError ? chat.error.problem.requestId : undefined
              }
              onRetry={() => void chat.refetch()}
            />
          )}
          {chosen && chat.data && !gone && (
            <IntakeChat
              key={chosen}
              chat={chat.data}
              onDecided={(said) => decided(chosen, said)}
              onStale={() => {
                changed();
                void chat.refetch();
              }}
            />
          )}
        </div>
      </div>
    </main>
  );
}

export function IntakeRow({
  row: r,
  active,
  onOpen,
}: {
  row: WhatsAppIntakeItem;
  active: boolean;
  onOpen: () => void;
}) {
  return (
    <li>
      <button
        type="button"
        className={`inbox-row${active ? " is-active" : ""}`}
        aria-current={active ? "true" : undefined}
        onClick={onOpen}
      >
        <span className="inbox-row-top">
          <span className="inbox-row-name">{r.person ?? r.phone ?? "Unknown"}</span>
          <time className="inbox-row-time" dateTime={r.lastAt}>
            {formatShort(r.lastAt)}
          </time>
        </span>
        {r.reason === "AMBIGUOUS" && (
          <span className="inbox-row-meta">
            <span className="chip">Shared number</span>
          </span>
        )}
        <span className="inbox-row-snippet">{r.snippet ?? "Messages deleted"}</span>
        <span className="inbox-row-foot">
          {[r.state === "NEW" && r.person && r.phone, standing(r)].filter(Boolean).join(" · ")}
        </span>
      </button>
    </li>
  );
}

/** How long somebody has waited, or who decided and when. */
function standing(r: WhatsAppIntakeItem): string {
  if (r.state === "NEW") return r.since ? `waiting ${since(r.since, Date.now())}` : "";
  const by = r.reviewedBy ? ` by ${r.reviewedBy}` : "";
  const at = r.reviewedAt ? `, ${formatShort(r.reviewedAt)}` : "";
  return `${r.state === "JUNK" ? "Put in junk" : "Blocked"}${by}${at}`;
}

type Ask = "lead" | "customer" | "block" | "delete" | null;

/** One chat, with the actions its tab allows. */
export function IntakeChat({
  chat: c,
  onDecided,
  onStale,
}: {
  chat: WhatsAppIntakeChat;
  /** With what WhatsApp did not do, in the server's words. */
  onDecided: (note?: string) => void;
  /** Refused: somebody else decided meanwhile, or the number became a customer's. */
  onStale: () => void;
}) {
  const { conversationId: id, state, reason } = c.chat;
  const navigate = useNavigate();
  const changed = useWhatsAppChanged();
  const [ask, setAsk] = useState<Ask>(null);
  const [find, setFind] = useState("");
  const who = c.chat.person ?? c.chat.phone ?? "This person";
  const decide = useMutation({
    mutationFn: (to: IntakeState) => waApi.decide(id, to),
    onSuccess: ({ note }) => onDecided(note && `${who}: ${note}`),
    onError: onStale,
  });
  const erase = useMutation({
    mutationFn: () => waApi.erase(id),
    onSuccess: () => onDecided(),
    onError: onStale,
  });
  const busy = decide.isPending || erase.isPending;
  const put: typeof waApi.place = (chat, body) =>
    waApi.place(chat, body).catch((refused: unknown) => {
      onStale();
      throw refused;
    });
  const placed = (lead: string) => {
    changed();
    navigate(`/crm/leads/${lead}?tab=whatsapp`);
  };
  function close() {
    decide.reset();
    erase.reset();
    setAsk(null);
  }

  return (
    <section className="card inbox-whatsapp wa" aria-label="WhatsApp chat">
      <div className="wa-head">
        <div className="wa-who">
          <h2>{who}</h2>
          <p className="text-subtle">
            {[c.chat.phone ?? "Number hidden by WhatsApp", standing(c.chat)]
              .filter(Boolean)
              .join(" · ")}
          </p>
        </div>
      </div>
      <div className="wa-decide">
        {state !== "BLOCKED" && c.stranger && (
          <button
            type="button"
            className="button-primary"
            disabled={busy}
            onClick={() => setAsk("lead")}
          >
            Lead
          </button>
        )}
        {state !== "BLOCKED" && (reason || !c.stranger) && (
          <button
            type="button"
            className={c.stranger ? "button-secondary" : "button-primary"}
            disabled={busy}
            onClick={() => {
              setFind("");
              setAsk("customer");
            }}
          >
            Choose customer
          </button>
        )}
        {state !== "BLOCKED" && c.stranger && (
          <button
            type="button"
            className="button-secondary"
            disabled={busy}
            onClick={() => setAsk("block")}
          >
            Block User
          </button>
        )}
        {state === "NEW" && c.stranger && (
          <button
            type="button"
            className="button-secondary"
            disabled={busy}
            onClick={() => decide.mutate("JUNK")}
          >
            Send to Junk
          </button>
        )}
        {state !== "NEW" && (
          <button
            type="button"
            className="button-secondary"
            disabled={busy}
            onClick={() => decide.mutate("NEW")}
          >
            {state === "JUNK" ? "Not junk" : "Unblock"}
          </button>
        )}
        {state !== "NEW" && c.stranger && c.messages.length > 0 && (
          <button
            type="button"
            className="button-danger"
            disabled={busy}
            onClick={() => setAsk("delete")}
          >
            Delete
          </button>
        )}
      </div>
      {decide.error && ask === null && (
        <p className="form-error" role="alert">
          {decide.error.message}
        </p>
      )}
      {(reason || !c.stranger) && (
        <p className="notice" role="note">
          {reason ? whyWaiting(reason) : "A customer has this number now."}
        </p>
      )}
      {state === "BLOCKED" && !c.chat.atMeta && (
        <p className="notice" role="note">
          Blocked in Cargem only. What they write comes here without a notice, and Cargem then asks
          WhatsApp to block them.
        </p>
      )}

      {/* It scrolls by itself, so the keyboard can reach it (WCAG 2.1.1). */}
      <div
        className="wa-scroll"
        // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex
        tabIndex={0}
        role="region"
        aria-label="Messages"
      >
        {c.earlier && (
          <p className="text-subtle chat-earlier">Only the newest messages are shown.</p>
        )}
        {c.messages.length === 0 && (
          <p className="text-subtle chat-empty">The messages were deleted.</p>
        )}
        {byDay(c.messages).map((group) => (
          <div key={group.day}>
            <p className="chat-day-label">
              <span>{formatDayHeading(group.day)}</span>
            </p>
            <ol className="chat-day-messages">
              {group.messages.map((m) => (
                <Bubble key={m.id} message={m} />
              ))}
            </ol>
          </div>
        ))}
      </div>

      {ask === "lead" && (
        <LeadForm
          chat={c}
          put={put}
          onClose={close}
          onKnown={(by) => {
            setFind(by);
            setAsk("customer");
          }}
          onPlaced={placed}
        />
      )}
      {ask === "customer" && (
        <MatchDialog
          title={`Chat from ${who}`}
          conversationId={id}
          note={
            reason
              ? whyWaiting(reason)
              : c.stranger
                ? "Find the customer. The chat goes on their lead."
                : "A customer has this number now."
          }
          candidates={c.candidates}
          find={find}
          put={put}
          onClose={close}
          onPlaced={placed}
        />
      )}
      {ask === "block" && (
        <Confirm
          title={`Block ${who}?`}
          text="They can no longer write to Cargem on WhatsApp, and Cargem can't write to them. You can unblock them on the Blocked tab."
          action="Block User"
          busy={busy}
          error={decide.error?.message}
          onClose={close}
          onYes={() => decide.mutate("BLOCKED")}
        />
      )}
      {ask === "delete" && (
        <Confirm
          title="Delete this chat for good?"
          text={
            state === "BLOCKED"
              ? "Its messages and files are erased from Cargem and can't be brought back. The number stays blocked."
              : "Its messages and files are erased from Cargem and can't be brought back. If they write again, the chat starts in New."
          }
          action="Delete for good"
          busy={busy}
          error={erase.error?.message}
          onClose={close}
          onYes={() => erase.mutate()}
        />
      )}
    </section>
  );
}

function Confirm({
  title,
  text,
  action,
  busy,
  error,
  onClose,
  onYes,
}: {
  title: string;
  text: string;
  action: string;
  busy: boolean;
  error: string | undefined;
  onClose: () => void;
  onYes: () => void;
}) {
  return (
    <Dialog open title={title} onClose={onClose}>
      <p>{text}</p>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="detail-actions">
        <button type="button" className="button-danger" disabled={busy} onClick={onYes}>
          {busy ? "One moment…" : action}
        </button>
        <button type="button" className="button-secondary" onClick={onClose}>
          Cancel
        </button>
      </div>
    </Dialog>
  );
}
