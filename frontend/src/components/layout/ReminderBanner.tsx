import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { activitiesApi, bookingLink } from "@/features/crm/activities";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

const DISMISSED = "cargem.reminders.dismissed";

/**
 * The in-app reminder (ACT-R-4, ADR-106): checks every minute and shows the caller's open follow-ups
 * whose reminder time has come. Dismissing hides it for this browser session; it stays on My day.
 */
export default function ReminderBanner() {
  const canAct = useCan(P.crmManageActivity);
  const [now, setNow] = useState(() => Date.now());
  const [dismissed, setDismissed] = useState<number[]>(() => {
    try {
      return JSON.parse(sessionStorage.getItem(DISMISSED) ?? "[]") as number[];
    } catch {
      return [];
    }
  });
  const due = useQuery({
    queryKey: ["crm", "reminders"],
    queryFn: () => activitiesApi.openBefore(new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString()),
    enabled: canAct,
    refetchInterval: 60_000,
  });
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  if (!canAct || !due.data) return null;
  const ringing = due.data.filter((a) => new Date(a.remindAt).getTime() <= now && !dismissed.includes(a.id));
  if (ringing.length === 0) return null;

  function dismiss(id: number) {
    const next = [...dismissed, id];
    setDismissed(next);
    sessionStorage.setItem(DISMISSED, JSON.stringify(next));
  }

  return (
    <div className="reminder-stack" role="status" aria-live="polite">
      {ringing.slice(0, 3).map((a) => (
        <div key={a.id} className="reminder-banner">
          <strong>{a.overdue ? "Overdue" : "Reminder"}:</strong>
          <span>
            {a.typeLabel} · {a.subject} · {formatDate(a.dueAt)}
          </span>
          {bookingLink(a) ? <Link to={bookingLink(a)!}>{a.leadName}</Link> : <span>{a.leadName}</span>}
          <button type="button" className="button-ghost" onClick={() => dismiss(a.id)} aria-label={`Hide reminder: ${a.subject}`}>
            Hide
          </button>
        </div>
      ))}
      {ringing.length > 3 && (
        <p className="text-muted">
          And {ringing.length - 3} more on <Link to="/crm/my-day">My day</Link>.
        </p>
      )}
    </div>
  );
}
