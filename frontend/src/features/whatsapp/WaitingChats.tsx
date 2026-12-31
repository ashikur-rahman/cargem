import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { P, useCan } from "@/lib/permissions";
import { formatShort } from "@/lib/format";
import MatchDialog from "./MatchDialog";
import { type WhatsAppWaiting, waApi } from "./api";
import { whyWaiting } from "./chat";
import { useWhatsAppChanged, useWhatsAppUnread } from "./useWhatsApp";

/** The newest message, and who of ours wrote it: staff may write from the phone (ADR-165). */
function latest({ messages }: WhatsAppWaiting): string | undefined {
  const last = messages[messages.length - 1];
  return last?.actorName ? `${last.actorName}: ${last.text}` : last?.text;
}

/**
 * WhatsApp messages whose customer Cargem is not certain of (EP-WA-008), above the Inbox, for those
 * who may assign leads. Nothing shows when none waits.
 */
export default function WaitingChats() {
  const canPlace = useCan(P.crmAssignLead);
  const count = useWhatsAppUnread().data?.waiting ?? 0;
  const navigate = useNavigate();
  const changed = useWhatsAppChanged();
  const [open, setOpen] = useState<WhatsAppWaiting | null>(null);
  const waiting = useQuery({
    queryKey: ["whatsapp", "waiting", count],
    queryFn: () => waApi.waiting(),
    enabled: canPlace && count > 0,
    refetchInterval: 15_000,
  });
  const rows = waiting.data ?? [];
  if (!canPlace || count === 0 || rows.length === 0) return null;
  return (
    <details className="card wa-waiting">
      <summary>
        {count === 1
          ? "1 WhatsApp chat needs a customer"
          : `${count} WhatsApp chats need a customer`}
      </summary>
      <ul>
        {rows.map((w) => (
          <li key={w.conversationId}>
            <div>
              <p>
                <strong>{w.person ?? "Unknown"}</strong>{" "}
                <span className="text-subtle">
                  {[w.phone, formatShort(w.lastAt)].filter(Boolean).join(" · ")}
                </span>
              </p>
              <p className="wa-waiting-text">{latest(w)}</p>
              <p className="text-subtle">{whyWaiting(w.reason)}</p>
            </div>
            <button type="button" className="button-secondary" onClick={() => setOpen(w)}>
              Choose customer
            </button>
          </li>
        ))}
      </ul>
      {open && (
        <MatchDialog
          title={`Chat from ${open.person ?? open.phone ?? "an unknown person"}`}
          conversationId={open.conversationId}
          note={whyWaiting(open.reason)}
          candidates={open.candidates}
          onClose={() => setOpen(null)}
          onPlaced={(lead) => {
            setOpen(null);
            changed();
            navigate(`/crm/inbox?channel=WHATSAPP&lead=${lead}`);
          }}
        />
      )}
    </details>
  );
}
