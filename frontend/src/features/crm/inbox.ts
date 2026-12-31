import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/** EP-LBC-023: one row per lead with a conversation, its latest message. */
export type InboxItem = Required<
  Pick<
    Schemas["InboxItem"],
    | "leadPublicId"
    | "leadName"
    | "channel"
    | "direction"
    | "snippet"
    | "sendStatus"
    | "occurredAt"
    | "messageCount"
    | "unread"
  >
> &
  Pick<
    Schemas["InboxItem"],
    "vehicleRegistration" | "assignedUserName" | "subject" | "actorName"
  >;

export const INBOX_CHANNELS = [
  { code: "", label: "All" },
  { code: "EMAIL", label: "Email" },
  { code: "WHATSAPP", label: "WhatsApp" },
  { code: "SMS", label: "SMS" },
  { code: "NOTE", label: "Comments" },
] as const;

export const CHANNEL_NAMES: Record<string, string> = {
  EMAIL: "Email",
  WHATSAPP: "WhatsApp",
  SMS: "SMS",
  NOTE: "Comment",
  PHONE_NOTE: "Phone note",
  PORTAL: "Marketplace",
};

export const inboxApi = {
  /** `search`, from two characters on, looks in every message, not only the latest. */
  list: (channel: string, search: string) => {
    const query = new URLSearchParams();
    if (channel) query.set("channel", channel);
    if (search) query.set("q", search);
    return api.get<InboxItem[]>(`/crm/inbox${query.size > 0 ? `?${query}` : ""}`);
  },
};

/** An SMS, or a WhatsApp message written down by hand: recorded for the team, never delivered. */
export function isRecordedOnly(row: Pick<InboxItem, "channel" | "sendStatus">): boolean {
  return (
    (row.channel === "SMS" || row.channel === "WHATSAPP") &&
    row.sendStatus === "LOGGED"
  );
}
