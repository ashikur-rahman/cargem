import type { IconName } from "@/components/ui/Icon";
import { type ActivityItem, ownTitle } from "@/features/crm/activities";
import { bookingIcon } from "@/features/crm/bookingIcons";
import { HISTORY_LOOK, type HistoryEvent } from "@/features/crm/history";
import type { LeadDetail, MessageItem } from "@/features/crm/types";

/** One line of the timeline: what happened, who did it and what was noted with it. */
export type TimelineLine = {
  icon: IconName;
  what: string;
  note?: string | undefined;
  by?: string | undefined;
  /** The car it was about, where the record says which one. */
  registration?: string | undefined;
};

/** A line, or a message drawn as a card. */
export type TimelineEntry = { key: string; at: string } & (
  | { line: TimelineLine; message?: undefined }
  | { message: MessageItem; line?: undefined }
);

type TimelineLead = Pick<
  LeadDetail,
  | "createdAt"
  | "sourceTouches"
  | "registrations"
  | "lostAt"
  | "lostReasonCode"
  | "notes"
>;

/** How an enquiry reached Cargem. */
const ARRIVED: Record<string, string> = {
  EMAIL: "by email",
  API: "through the lead API",
  STAFF: "entered by staff",
};

/** The registrations a new lead starts with are stored moments after the lead itself. */
const WITH_THE_LEAD_MS = 60_000;

/** A lead and its first salesperson are stored together, either one a fraction of a second ahead. */
const SAME_MOMENT_MS = 2_000;
const CREATED = "created";

/**
 * Everything on a lead in one order, oldest first (ADR-158): its history, every message, calls and
 * bookings that were done, arrivals, further enquiries, registrations added later, and the loss.
 * Only what the server records is here. A booking cancelled or still to come carries no time it
 * happened at, so it stays on the Appointments tab.
 */
export function timelineOf({
  lead,
  history,
  messages,
  bookings,
  lostLabel,
}: {
  lead: TimelineLead;
  /** As historyOf returns it, newest first. */
  history: HistoryEvent[];
  messages: MessageItem[];
  bookings: ActivityItem[];
  lostLabel: (code?: string) => string | undefined;
}): TimelineEntry[] {
  const entries: TimelineEntry[] = [
    ...[...history].reverse().map((e, i) => ({
      key: e.kind === "start" ? CREATED : `history-${i}`,
      at: e.at,
      line: {
        icon:
          e.kind === "assign" && e.what === "Unassigned"
            ? ("user-minus" as const)
            : HISTORY_LOOK[e.kind].icon,
        what: e.kind === "start" ? `Lead created in ${e.to}` : e.what,
        note: e.note ?? undefined,
        by: e.by,
      },
    })),
    // The first touch is the enquiry that made the lead; the others are further enquiries.
    ...[...lead.sourceTouches]
      .sort((a, b) => Date.parse(a.touchedAt) - Date.parse(b.touchedAt))
      .slice(1)
      .map((t, i) => ({
        key: `source-${i}`,
        at: t.touchedAt,
        line: {
          icon: "inbox" as const,
          what: `Enquired again from ${t.sourceCode}`,
          by: ARRIVED[t.channel],
        },
      })),
    ...(lead.registrations ?? [])
      .filter(
        (r) =>
          Date.parse(r.addedAt) - Date.parse(lead.createdAt) > WITH_THE_LEAD_MS,
      )
      .map((r) => ({
        key: `registration-${r.vrm}`,
        at: r.addedAt,
        line: {
          icon: "car" as const,
          what: "Registration added",
          registration: r.vrm,
          by: r.addedByName ? `by ${r.addedByName}` : undefined,
        },
      })),
    ...bookings.flatMap((b) => {
      const about = {
        icon: bookingIcon(b.typeCode),
        // A call or a task is not about seeing a car.
        registration:
          b.typeCode === "CALL" || b.typeCode === "TASK"
            ? undefined
            : b.vehicleRegistration,
      };
      const title = ownTitle(b);
      return [
        ...(b.arrivedAt
          ? [
              {
                key: `arrived-${b.id}`,
                at: b.arrivedAt,
                line: {
                  ...about,
                  what: `Customer arrived: ${b.typeLabel}`,
                  by: b.arrivedByName ? `noted by ${b.arrivedByName}` : undefined,
                },
              },
            ]
          : []),
        ...(b.status === "COMPLETED" && b.completedAt
          ? [
              {
                key: `done-${b.id}`,
                at: b.completedAt,
                line: {
                  ...about,
                  // One logged from the lead's page has no title of its own.
                  what:
                    b.typeCode === "CALL" && !title
                      ? "Call logged"
                      : `${b.typeLabel} done${title ? `: ${title}` : ""}`,
                  note: b.outcome,
                  by: `with ${b.responsibleName}`,
                },
              },
            ]
          : []),
      ];
    }),
    ...(lead.lostAt
      ? [
          {
            key: "lost",
            at: lead.lostAt,
            line: {
              icon: "x-circle" as const,
              what: `Marked lost: ${lostLabel(lead.lostReasonCode) ?? "no reason recorded"}`,
              note: lead.notes,
            },
          },
        ]
      : []),
    ...messages.map((m) => ({
      key: `message-${m.id}`,
      at: m.occurredAt,
      message: m,
    })),
  ];
  // By the instant, not the text: one time has milliseconds and another none. Events at the same
  // moment keep the order above, and a lead is created before anything else happens to it.
  const moment = (e: TimelineEntry) =>
    Date.parse(e.at) - (e.key === CREATED ? SAME_MOMENT_MS : 0);
  return entries.sort((a, b) => moment(a) - moment(b));
}
