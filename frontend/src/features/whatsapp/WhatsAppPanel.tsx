import { useMutation } from "@tanstack/react-query";
import { type KeyboardEvent, useCallback, useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import type { LeadDetail } from "@/features/crm/types";
import { formatDayHeading, formatTime } from "@/lib/format";
import { useSession } from "@/lib/permissions";
import MatchDialog from "./MatchDialog";
import ReceivedFile from "./ReceivedFile";
import TemplateDialog from "./TemplateDialog";
import { type WhatsAppChat, type WhatsAppContent, type WhatsAppMessage, waApi } from "./api";
import { byDay, knownParts, merge, notHere, TICKS, timeLeft, words } from "./chat";
import { useWhatsAppChanged } from "./useWhatsApp";

/**
 * A lead's WhatsApp chat (ADR-161): the customer's messages on the left, ours on the right with what
 * became of them. Within 24 hours of the customer's last message there is a text box; otherwise only
 * a template Meta approved can be sent, and the panel says so.
 */
export default function WhatsAppPanel({ lead: about, chat }: { lead: LeadDetail; chat: WhatsAppChat }) {
  const lead = about.publicId;
  const { user } = useSession();
  const navigate = useNavigate();
  const changed = useWhatsAppChanged();
  const [older, setOlder] = useState<WhatsAppMessage[]>([]);
  const [noMore, setNoMore] = useState(false);
  const [text, setText] = useState("");
  const [dialog, setDialog] = useState<"template" | "move" | null>(null);
  const [now, setNow] = useState(() => Date.now());
  const scroll = useRef<HTMLDivElement>(null);
  const atEnd = useRef(true);
  const attempt = useRef({ what: "", clientRef: "" });
  const messages = merge(older, chat.messages);
  const newest = chat.messages[chat.messages.length - 1]?.id ?? 0;
  const shown = !!chat.conversationId || !!chat.otherLead;

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  // Read once per new message, and only while the person can see it.
  const seen = useRef(0);
  useEffect(() => {
    function read() {
      if (document.hidden || !shown || seen.current >= newest) return;
      seen.current = newest;
      waApi.read(lead).then(
        () => changed(lead),
        () => (seen.current = 0),
      );
    }
    read();
    document.addEventListener("visibilitychange", read);
    return () => document.removeEventListener("visibilitychange", read);
  }, [newest, shown, lead, changed]);

  // The chat opens at its end and stays there when something new arrives, unless the person has
  // scrolled up to read.
  const stayAtEnd = useCallback(() => {
    const box = scroll.current;
    if (box && atEnd.current) box.scrollTop = box.scrollHeight;
  }, []);
  useEffect(stayAtEnd, [newest, stayAtEnd]);

  const send = useMutation({
    mutationFn: (what: WhatsAppContent) => {
      // One reference for one message until it went through: pressing Send again after a broken
      // connection never sends it twice, and a message changed in between is a new one.
      const same = JSON.stringify(what);
      if (attempt.current.what !== same)
        attempt.current = { what: same, clientRef: crypto.randomUUID() };
      atEnd.current = true;
      return waApi.send(lead, { clientRef: attempt.current.clientRef, ...what });
    },
    onSuccess: () => {
      attempt.current = { what: "", clientRef: "" };
      setText("");
      setDialog(null);
      changed(lead);
    },
  });
  const earlier = useMutation({
    mutationFn: () => waApi.chat(lead, Math.min(...messages.map((m) => m.id))),
    onSuccess: (page) => {
      setOlder((o) => merge(o, page.messages));
      setNoMore(!page.earlier);
    },
  });
  const newLead = useMutation({
    mutationFn: () => waApi.newLead(lead),
    onSuccess: (placed) => {
      changed();
      navigate(`/crm/leads/${placed.leadPublicId}?tab=whatsapp`);
    },
  });

  const left = chat.textUntil ? timeLeft(chat.textUntil, now) : null;
  function submit() {
    if (text.trim() && !send.isPending) send.mutate({ text });
  }
  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      submit();
    }
  }

  return (
    <div className="wa">
      <div className="wa-head">
        <div className="wa-who">
          <h2>WhatsApp</h2>
          {(chat.person || chat.phone) && (
            <p className="text-subtle">{[chat.person, chat.phone].filter(Boolean).join(" · ")}</p>
          )}
        </div>
        {chat.leadClosed && chat.conversationId && (
          <button
            type="button"
            className="button-secondary"
            disabled={newLead.isPending}
            onClick={() => newLead.mutate()}
          >
            <Icon name="plus" size={16} /> New lead from this chat
          </button>
        )}
        {chat.canMove && (
          <button type="button" className="button-ghost" onClick={() => setDialog("move")}>
            Move chat
          </button>
        )}
      </div>
      {newLead.error && (
        <p className="form-error" role="alert">
          {newLead.error.message}
        </p>
      )}
      {chat.otherLead && <OnOtherLead lead={chat.otherLead} canWrite={!chat.blocked} />}

      {/* It scrolls by itself, so the keyboard can reach it (WCAG 2.1.1). */}
      <div
        className="wa-scroll"
        ref={scroll}
        // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex
        tabIndex={0}
        role="region"
        aria-label="Chat"
        onScroll={(e) => {
          const box = e.currentTarget;
          atEnd.current = box.scrollHeight - box.scrollTop - box.clientHeight < 40;
        }}
      >
        {chat.earlier && !noMore && (
          <p className="chat-earlier">
            <button
              type="button"
              className="button-ghost"
              disabled={earlier.isPending}
              onClick={() => earlier.mutate()}
            >
              Show earlier messages
            </button>
          </p>
        )}
        {messages.length === 0 && (
          <p className="text-subtle chat-empty">No WhatsApp messages with this customer yet.</p>
        )}
        {byDay(messages).map((group) => (
          <div key={group.day}>
            <p className="chat-day-label">
              <span>{formatDayHeading(group.day)}</span>
            </p>
            <ol className="chat-day-messages">
              {group.messages.map((m) => (
                <Bubble
                  key={m.id}
                  message={m}
                  onAgain={left && !chat.blocked && !text ? () => setText(m.text) : undefined}
                  onLoad={stayAtEnd}
                />
              ))}
            </ol>
          </div>
        ))}
      </div>

      {chat.blocked ? (
        <p className="notice" role="note">
          {chat.blocked}
        </p>
      ) : (
        <div className="wa-write">
          {left ? (
            <>
              <label htmlFor="wa-text" className="sr-only">
                Message on WhatsApp
              </label>
              <textarea
                id="wa-text"
                rows={2}
                maxLength={4096}
                placeholder="Write a message"
                value={text}
                onChange={(e) => setText(e.target.value)}
                onKeyDown={onKeyDown}
              />
              <div className="wa-actions">
                <p className="text-subtle">You can write freely for another {left}.</p>
                <button
                  type="button"
                  className="button-ghost"
                  onClick={() => setDialog("template")}
                >
                  Use a template
                </button>
                <button
                  type="button"
                  className="button-primary"
                  disabled={!text.trim() || send.isPending}
                  onClick={submit}
                >
                  <Icon name="send" size={16} /> {send.isPending ? "Sending…" : "Send"}
                </button>
              </div>
            </>
          ) : (
            <div className="wa-actions">
              <p className="text-subtle">
                WhatsApp allows free text for 24 hours after the customer writes. Until they do, send
                a template.
              </p>
              <button
                type="button"
                className="button-primary"
                onClick={() => setDialog("template")}
              >
                Choose a template
              </button>
            </div>
          )}
          {send.error && !dialog && (
            <p className="form-error" role="alert">
              {send.error.message}
            </p>
          )}
        </div>
      )}

      {dialog === "template" && (
        <TemplateDialog
          known={knownParts(about, user.firstName, now)}
          sending={send.isPending}
          error={send.error?.message}
          onClose={() => {
            send.reset();
            setDialog(null);
          }}
          onSend={(t, values) =>
            send.mutate({ templateName: t.name, templateLanguage: t.language, values })
          }
        />
      )}
      {dialog === "move" && chat.conversationId && (
        <MatchDialog
          title="Move this chat"
          conversationId={chat.conversationId}
          note="Its messages go along to the customer you choose."
          candidates={[]}
          onClose={() => setDialog(null)}
          onPlaced={(to) => {
            changed(lead);
            setDialog(null);
            navigate(`/crm/leads/${to}?tab=whatsapp`);
          }}
        />
      )}
    </div>
  );
}

/** The customer has one chat, which may be on another of their leads: all of it shows here too. */
export function OnOtherLead({
  lead,
  canWrite,
}: {
  lead: NonNullable<WhatsAppChat["otherLead"]>;
  canWrite: boolean;
}) {
  return (
    <p className="notice" role="note">
      New messages arrive on{" "}
      <Link to={`/crm/leads/${lead.leadPublicId}?tab=whatsapp`}>
        this customer's other lead{lead.vehicle ? `, ${lead.vehicle}` : ""}
      </Link>
      .{canWrite && " Write here, and the chat comes to this lead."}
    </p>
  );
}

export function Bubble({
  message: m,
  onAgain,
  onLoad,
}: {
  message: WhatsAppMessage;
  /** Puts a message that was not sent back in the box; absent when nothing can be written. */
  onAgain?: (() => void) | undefined;
  /** A photo finished loading and made the message taller. */
  onLoad?: (() => void) | undefined;
}) {
  const ours = m.direction === "OUTBOUND";
  const tick = TICKS[m.status];
  const said = words(m);
  return (
    <li className={`chat-message${ours ? " is-mine" : ""}${m.status === "FAILED" ? " is-failed" : ""}`}>
      <div className="chat-message-meta">
        {ours && <span className="chat-message-sender">{m.actorName ?? "Staff"}</span>}
        {m.templateName && <span>Template</span>}
        <time dateTime={m.at}>{formatTime(m.at)}</time>
      </div>
      {m.file?.state === "SAVED" && <ReceivedFile message={m} onLoad={onLoad} />}
      {said && <p className="chat-message-body">{said}</p>}
      {m.file && m.file.state !== "SAVED" && (
        <p className="wa-file-note">{notHere(m.file.state, ours)}</p>
      )}
      {ours && (
        <span className={`wa-tick wa-tick-${m.status.toLowerCase()}`}>
          {tick.mark && <span aria-hidden="true">{tick.mark} </span>}
          {tick.label}
          {m.failureReason ? `: ${m.failureReason}` : ""}
          {m.status === "UNCONFIRMED" &&
            ". The connection broke, so the customer may or may not have it."}
        </span>
      )}
      {m.status === "FAILED" && !m.templateName && onAgain && (
        <button type="button" className="button-ghost wa-again" onClick={onAgain}>
          Write it again
        </button>
      )}
    </li>
  );
}
