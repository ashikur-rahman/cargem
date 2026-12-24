import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import { assignedToMeApi, seenKey } from "@/features/crm/assignedToMe";
import { formatShort } from "@/lib/format";
import { useCan, useSession, P } from "@/lib/permissions";
import CopyButton from "@/components/ui/CopyButton";

/** How often the app asks for new hand-offs; also asked again whenever the window regains focus. */
const POLL_MS = 15_000;

/**
 * "A lead was assigned to you" (client 18 Dec): when a manager or controller hands a lead to this
 * person, a notice appears on every page within seconds, and the tab title shows the count, until
 * they open the lead or press Got it. It reads EP-LBC-024; leads the person created or took
 * themselves are not news and never appear.
 */
export default function AssignmentNotice() {
  const session = useSession();
  const canView = useCan(P.crmViewLead);
  const queryClient = useQueryClient();
  const key = seenKey(session.user.id);
  const [seen, setSeen] = useState<string | null>(() => readSeen(key));

  const news = useQuery({
    queryKey: ["crm", "assigned-to-me", seen],
    queryFn: () => assignedToMeApi.since(seen),
    enabled: canView,
    refetchInterval: POLL_MS,
    refetchIntervalInBackground: true,
    refetchOnWindowFocus: true,
  });
  const items = news.data ?? [];

  // New arrivals refresh the board and lists, so the lead is there when they look.
  const lastCount = useRef(0);
  useEffect(() => {
    if (items.length > lastCount.current) {
      void queryClient.invalidateQueries({ queryKey: ["crm", "board"] });
      void queryClient.invalidateQueries({ queryKey: ["crm", "leads"] });
    }
    lastCount.current = items.length;
  }, [items.length, queryClient]);

  // The tab title carries the count, so a notice is seen even from another tab.
  useEffect(() => {
    const base = document.title.replace(/^\(\d+\) /, "");
    document.title = items.length ? `(${items.length}) ${base}` : base;
    return () => {
      document.title = document.title.replace(/^\(\d+\) /, "");
    };
  }, [items.length]);

  if (!canView || items.length === 0) return null;

  function acknowledge() {
    const newest = items.reduce((m, i) => (i.assignedAt > m ? i.assignedAt : m), items[0]!.assignedAt);
    try {
      localStorage.setItem(key, newest);
    } catch {
      // Storage unavailable (private mode): the notice still clears for this page view.
    }
    setSeen(newest);
  }

  const shown = items.slice(0, 3);
  return (
    <div className="assigned-notice" role="alert">
      <span className="assigned-notice-icon" aria-hidden="true">
        <Icon name="user-plus" size={18} />
      </span>
      <div className="assigned-notice-body">
        <strong>
          {items.length === 1
            ? "A lead was assigned to you"
            : `${items.length} leads were assigned to you`}
        </strong>
        <ul>
          {shown.map((i) => (
            <li key={i.assignmentId}>
              <Link to={`/crm/leads/${i.leadPublicId}`} onClick={acknowledge}>
                {i.leadName}
              </Link>
              {i.vehicleRegistration && (
                <span className="reg-plate-wrap">
                  <span className="reg-plate inbox-plate">{i.vehicleRegistration}</span>
                  <CopyButton text={i.vehicleRegistration} />
                </span>
              )}
              <span className="text-muted">
                {i.actorName ? `by ${i.actorName}, ` : ""}
                {formatShort(i.assignedAt)}
              </span>
            </li>
          ))}
        </ul>
        {items.length > shown.length && (
          <p className="text-muted">
            And {items.length - shown.length} more in <Link to="/crm/my-day">My day</Link>.
          </p>
        )}
      </div>
      <button type="button" className="button-secondary" onClick={acknowledge}>
        Got it
      </button>
    </div>
  );
}

/** The remembered moment, or null where storage is unavailable (server render, private mode). */
function readSeen(key: string): string | null {
  try {
    return typeof localStorage === "undefined" ? null : localStorage.getItem(key);
  } catch {
    return null;
  }
}
