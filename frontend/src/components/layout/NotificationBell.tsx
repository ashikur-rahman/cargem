import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import BellMenu from "@/components/ui/BellMenu";
import { useReadMarks } from "@/lib/readMarks";
import Icon from "@/components/ui/Icon";
import { activitiesApi, bookingLink } from "@/features/crm/activities";
import { useQuietLeads } from "@/features/crm/quietLeads";
import { notices } from "@/features/whatsapp/chat";
import { useWhatsAppUnread } from "@/features/whatsapp/useWhatsApp";
import { quietText } from "@/features/crm/temperature";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * The reminders bell beside the user's name (client 22 Dec), in place of the banners above every
 * page (ACT-R-4, ADR-106). It checks every minute for the caller's open follow-ups whose reminder
 * time has come; the badge counts the unread ones. Opening it lists them, newest due first, each
 * linking to its lead or customer. Leads gone quiet are one line above them (ADR-150): unread again
 * at each lead's next nudge, and gone only once something is recorded. Read marks are kept in this browser; a follow-up stays on My day
 * until it is done.
 */
export default function NotificationBell() {
  const canAct = useCan(P.crmManageActivity);
  const [now, setNow] = useState(() => Date.now());
  const { read, mark } = useReadMarks("cargem.reminders.read");
  const due = useQuery({
    queryKey: ["crm", "reminders"],
    queryFn: () =>
      activitiesApi.openBefore(
        new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString(),
      ),
    enabled: canAct,
    refetchInterval: 60_000,
  });
  const canMove = useCan(P.crmMoveLead);
  const quiet = useQuietLeads(canAct && canMove).data ?? [];
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  const whatsApp = notices(useWhatsAppUnread().data);
  if (!canAct) return null;
  const ringing = (due.data ?? [])
    .filter((a) => new Date(a.remindAt).getTime() <= now)
    .sort((a, b) => b.dueAt.localeCompare(a.dueAt));
  const nudges = quiet.map((l) => `quiet:${l.publicId}:${l.nudges}`);
  const freshNudges = nudges.filter((id) => !read.includes(id));
  const live = [
    ...ringing.map((a) => String(a.id)),
    ...nudges,
    ...whatsApp.map((w) => w.id),
  ];
  // The quiet leads are one line, so they count as one.
  const unread =
    ringing.filter((a) => !read.includes(String(a.id))).length +
    whatsApp.filter((w) => !read.includes(w.id)).length +
    (freshNudges.length > 0 ? 1 : 0);

  return (
    <BellMenu
      id="notify-panel"
      title="Notifications"
      unread={unread}
      actions={
        unread > 0 && (
          <button
            type="button"
            className="button-ghost notify-all"
            onClick={() => mark(live, live)}
          >
            Mark all as read
          </button>
        )
      }
    >
      {(close) => (
        <>
          {whatsApp.length > 0 && (
            <ul className="notify-list notify-list-last">
              {whatsApp.map((w) => {
                const isRead = read.includes(w.id);
                return (
                  <li key={w.id} className={`notify-item${isRead ? " is-read" : ""}`}>
                    <span className="notify-icon" aria-hidden="true">
                      <Icon name="message-circle" size={16} />
                    </span>
                    <span className="notify-body">
                      <span className="notify-title">
                        <strong>{w.title}</strong> · {w.text}
                      </span>
                      <span className="notify-meta">
                        <Link
                          to={w.to}
                          onClick={() => {
                            mark([w.id], live);
                            close();
                          }}
                        >
                          {w.link}
                        </Link>{" "}
                        · {formatDate(w.at)}
                      </span>
                    </span>
                    {!isRead && (
                      <button
                        type="button"
                        className="notify-dot"
                        aria-label={`Mark as read: ${w.title}, ${w.link}`}
                        title="Mark as read"
                        onClick={() => mark([w.id], live)}
                      />
                    )}
                  </li>
                );
              })}
            </ul>
          )}
          {quiet.length > 0 && (
            <ul className="notify-list notify-list-last">
              <li
                className={`notify-item${freshNudges.length === 0 ? " is-read" : ""}`}
              >
                <span className="notify-icon" aria-hidden="true">
                  <Icon name="clock" size={16} />
                </span>
                <span className="notify-body">
                  <span className="notify-title">
                    <strong>
                      {quiet.length === 1
                        ? "1 lead has gone quiet"
                        : `${quiet.length} leads have gone quiet`}
                    </strong>
                  </span>
                  <span className="notify-meta">
                    Longest: {quietText(quiet[0]!.hoursQuiet)}.{" "}
                    <Link
                      to="/crm/my-day#quiet-title"
                      onClick={() => {
                        mark(nudges, live);
                        close();
                      }}
                    >
                      See them on My day
                    </Link>
                  </span>
                </span>
                {freshNudges.length > 0 && (
                  <button
                    type="button"
                    className="notify-dot"
                    aria-label="Mark as read: leads gone quiet"
                    title="Mark as read"
                    onClick={() => mark(nudges, live)}
                  />
                )}
              </li>
            </ul>
          )}
          {ringing.length === 0 && quiet.length + whatsApp.length > 0 ? null : ringing.length === 0 ? (
            <p className="notify-empty">Nothing due. You are up to date.</p>
          ) : (
            <ul className="notify-list">
              {ringing.map((a) => {
                const id = String(a.id);
                const isRead = read.includes(id);
                const to = bookingLink(a);
                return (
                  <li
                    key={a.id}
                    className={`notify-item${isRead ? " is-read" : ""}${a.overdue ? " is-overdue" : ""}`}
                  >
                    <span className="notify-icon" aria-hidden="true">
                      <Icon
                        name={a.overdue ? "clock" : "calendar-check"}
                        size={16}
                      />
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
                              mark([id], live);
                              close();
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
                        onClick={() => mark([id], live)}
                      />
                    )}
                  </li>
                );
              })}
            </ul>
          )}
          <Link to="/crm/my-day" className="notify-foot" onClick={close}>
            Open My day
          </Link>
        </>
      )}
    </BellMenu>
  );
}
