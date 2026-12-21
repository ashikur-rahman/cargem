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
  list: (channel: string) =>
    api.get<InboxItem[]>(
      channel
        ? `/crm/inbox?channel=${encodeURIComponent(channel)}`
        : "/crm/inbox",
    ),
};

/** SMS and WhatsApp have no provider (OD-INT-7): such messages are recorded, never delivered. */
export function isRecordedOnly(channel: string): boolean {
  return channel === "SMS" || channel === "WHATSAPP";
}
