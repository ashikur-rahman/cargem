import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import { activitiesApi, bookingLink } from "@/features/crm/activities";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

const READ = "cargem.reminders.read";

function readIds(): number[] {
  try {
    return JSON.parse(localStorage.getItem(READ) ?? "[]") as number[];
  } catch {
    return [];
  }
}

/**
 * The reminders bell beside the user's name (client 22 Dec), in place of the banners above every
 * page (ACT-R-4, ADR-106). It checks every minute for the caller's open follow-ups whose reminder
 * time has come; the badge counts the unread ones. Opening it lists them, newest due first, each
 * linking to its lead or customer. Read marks are kept in this browser; a follow-up stays on My day
 * until it is done.
 */
export default function NotificationBell() {
  const canAct = useCan(P.crmManageActivity);
  const [open, setOpen] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  const [read, setRead] = useState<number[]>(readIds);
  const box = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  const due = useQuery({
    queryKey: ["crm", "reminders"],
    queryFn: () =>
      activitiesApi.openBefore(
        new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString(),
      ),
    enabled: canAct,
    refetchInterval: 60_000,
  });
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);
  // Close on a click outside or on Escape, and give focus back to the bell.
  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (box.current && !box.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
        button.current?.focus();
      }
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  if (!canAct) return null;
  const ringing = (due.data ?? [])
    .filter((a) => new Date(a.remindAt).getTime() <= now)
    .sort((a, b) => b.dueAt.localeCompare(a.dueAt));
  const unread = ringing.filter((a) => !read.includes(a.id)).length;

  function markRead(ids: number[]) {
    // Keep only ids still ringing, so the stored list does not grow for ever.
    const live = new Set(ringing.map((a) => a.id));
    const next = [...new Set([...read, ...ids])].filter((id) => live.has(id));
    setRead(next);
    try {
      localStorage.setItem(READ, JSON.stringify(next));
    } catch {
      /* private mode: the marks last for this page only */
    }
  }

  return (
    <div className="notify" ref={box}>
      <button
        ref={button}
        type="button"
        className="button-ghost notify-bell"
        aria-expanded={open}
        aria-controls="notify-panel"
        aria-label={
          unread > 0 ? `Notifications, ${unread} unread` : "Notifications"
        }
        onClick={() => setOpen((o) => !o)}
      >
        <Icon name="bell" size={18} />
        {unread > 0 && (
          <span className="notify-count" aria-hidden="true">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>
      {open && (
        <div
          id="notify-panel"
          className="notify-panel"
          role="region"
          aria-label="Notifications"
        >
          <div className="notify-head">
            <h2>Notifications</h2>
            {unread > 0 && (
              <button
                type="button"
                className="button-ghost notify-all"
                onClick={() => markRead(ringing.map((a) => a.id))}
              >
                Mark all as read
              </button>
            )}
          </div>
          {ringing.length === 0 ? (
            <p className="notify-empty">Nothing due. You are up to date.</p>
          ) : (
            <ul className="notify-list">
              {ringing.map((a) => {
                const isRead = read.includes(a.id);
                const to = bookingLink(a);
                return (
                  <li
                    key={a.id}
                    className={`notify-item${isRead ? " is-read" : ""}${a.overdue ? " is-overdue" : ""}`}
                  >
                    <span className="notify-icon" aria-hidden="true">
                      <Icon name={a.overdue ? "clock" : "calendar-check"} size={16} />
                    </span>
                    <span className="notify-body">
                      <span className="notify-title">
                        <strong>{a.overdue ? "Overdue" : "Reminder"}</strong> ·{" "}
                        {a.typeLabel} · {a.subject}
                      </span>
                      <span className="notify-meta">
                        {to ? (
                          <Link
                            to={to}
                            onClick={() => {
                              markRead([a.id]);
                              setOpen(false);
                            }}
                          >
                            {a.leadName}
                          </Link>
                        ) : (
                          a.leadName
                        )}{" "}
                        · {formatDate(a.dueAt)}
                      </span>
                    </span>
                    {!isRead && (
                      <button
                        type="button"
                        className="notify-dot"
                        aria-label={`Mark as read: ${a.subject}`}
                        title="Mark as read"
                        onClick={() => markRead([a.id])}
                      />
                    )}
                  </li>
                );
              })}
            </ul>
          )}
          <Link
            to="/crm/my-day"
            className="notify-foot"
            onClick={() => setOpen(false)}
          >
            Open My day
          </Link>
        </div>
      )}
    </div>
  );
}
