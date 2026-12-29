import { Link } from "react-router-dom";
import BellMenu from "@/components/ui/BellMenu";
import { useReadMarks } from "@/lib/readMarks";
import Icon from "@/components/ui/Icon";
import { useMissedNudges } from "@/features/crm/quietLeads";
import { useReviewDue } from "@/features/crm/reviews";
import { sinceText, useQuietSources } from "@/features/crm/sources";
import { useCan, P } from "@/lib/permissions";

/**
 * The lead warnings beside the My day and dashboard titles, as a bell (client 22 Dec) instead of boxes:
 * lead sources gone quiet (ADR-107) and leads past 48 hours without a reservation or deposit
 * (ADR-118), and leads whose nudges were missed (ADR-150). For those who assign leads; nothing here reassigns a lead. A warning counts as unread
 * again when it changes (another source goes quiet, the number of leads changes). Read marks are
 * shared by both pages.
 */
export default function LeadAlertsBell({ title }: { title: string }) {
  const canSee = useCan(P.crmAssignLead);
  const quiet = useQuietSources();
  const review = useReviewDue(canSee);
  const missed = useMissedNudges(canSee);
  const { read, mark } = useReadMarks("cargem.myday.read");
  if (!canSee) return null;

  const reviewCount = review.data?.length ?? 0;
  const missedCount = missed.data?.length ?? 0;
  const items = [
    ...(quiet.length > 0
      ? [
          {
            id: `quiet:${quiet.map((s) => s.code).sort().join(",")}`,
            icon: "plug" as const,
            title:
              quiet.length === 1
                ? "A lead source has gone quiet"
                : `${quiet.length} lead sources have gone quiet`,
            text: `${quiet
              .map((s) => `${s.label}, last automatic lead ${sinceText(s.lastAutomaticLeadAt)}`)
              .join("; ")}. Check the advert or the mailbox.`,
            to: "/crm/assignment#sources-title",
            link: "Lead sources",
          },
        ]
      : []),
    ...(reviewCount > 0
      ? [
          {
            id: `review:${reviewCount}`,
            icon: "clock" as const,
            title: `${reviewCount === 1 ? "1 lead has" : `${reviewCount} leads have`} passed 48 hours without a reservation or deposit`,
            text: "Nothing is reassigned automatically.",
            to: "#review-title",
            link: "Review them",
          },
        ]
      : []),
    ...(missedCount > 0
      ? [
          {
            id: `missed:${missedCount}`,
            icon: "clock" as const,
            title: `${missedCount === 1 ? "1 lead has" : `${missedCount} leads have`} had two nudges with nothing recorded`,
            text: "Their salesperson has not acted on them.",
            to: "/crm/my-day#missed-title",
            link: "See them",
          },
        ]
      : []),
  ];
  const live = items.map((i) => i.id);
  const unread = live.filter((id) => !read.includes(id)).length;

  return (
    <BellMenu
      id="lead-alerts-panel"
      title={title}
      unread={unread}
      align="left"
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
      {(close) =>
        items.length === 0 ? (
          <p className="notify-empty">No warnings. Every source is sending leads.</p>
        ) : (
          <ul className="notify-list notify-list-last">
            {items.map((i) => {
              const isRead = read.includes(i.id);
              const onOpen = () => {
                mark([i.id], live);
                close();
              };
              return (
                <li key={i.id} className={`notify-item${isRead ? " is-read" : ""}`}>
                  <span className="notify-icon" aria-hidden="true">
                    <Icon name={i.icon} size={16} />
                  </span>
                  <span className="notify-body">
                    <span className="notify-title">
                      <strong>{i.title}</strong>
                    </span>
                    <span className="notify-meta">
                      {i.text}{" "}
                      {i.to.startsWith("#") ? (
                        <a href={i.to} onClick={onOpen}>
                          {i.link}
                        </a>
                      ) : (
                        <Link to={i.to} onClick={onOpen}>
                          {i.link}
                        </Link>
                      )}
                    </span>
                  </span>
                  {!isRead && (
                    <button
                      type="button"
                      className="notify-dot"
                      aria-label={`Mark as read: ${i.title}`}
                      title="Mark as read"
                      onClick={() => mark([i.id], live)}
                    />
                  )}
                </li>
              );
            })}
          </ul>
        )
      }
    </BellMenu>
  );
}
