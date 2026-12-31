import type { MessageItem } from "@/features/crm/types";

const STATUS_LABEL: Record<MessageItem["sendStatus"], string> = {
  SENT: "Sent",
  FAILED: "Not sent",
  LOGGED: "Recorded",
  QUEUED: "Sending",
  ACCEPTED: "Sending",
  DELIVERED: "Delivered",
  READ: "Read",
  RECEIVED: "Received",
  UNCONFIRMED: "Not confirmed",
};

const STATUS_TONE: Partial<Record<MessageItem["sendStatus"], string>> = {
  SENT: "badge-success",
  DELIVERED: "badge-success",
  READ: "badge-success",
  FAILED: "badge-danger",
};

/** What became of a message staff wrote, with the reason when it was not sent. */
export default function SendStatusBadge({
  message: m,
}: {
  message: Pick<MessageItem, "sendStatus" | "failureReason">;
}) {
  return (
    <span
      className={`badge badge-wrap ${STATUS_TONE[m.sendStatus] ?? "badge-muted"}`}
    >
      {STATUS_LABEL[m.sendStatus]}
      {m.failureReason ? `: ${m.failureReason}` : ""}
    </span>
  );
}
