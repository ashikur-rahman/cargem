import type { components } from "@/generated/openapi";
import { api } from "@/lib/api-client";

type Schemas = components["schemas"];
type Has<T, K extends keyof T> = Omit<T, K> & Required<Pick<T, K>>;

export type WhatsAppMessage = Has<
  Omit<Schemas["WhatsAppMessage"], "status" | "direction" | "file">,
  "id" | "type" | "text" | "at"
> & {
  direction: "INBOUND" | "OUTBOUND";
  status: MessageStatus;
  file?: WhatsAppFile;
};

/** A customer's photo, voice note, video or document; only a SAVED one can be opened. */
export type WhatsAppFile = Omit<Schemas["WhatsAppFile"], "state"> & {
  state: "SAVED" | "WAITING" | "REFUSED" | "LOST";
};

/** What became of a message; the server's words. */
export type MessageStatus =
  | "RECEIVED"
  | "LOGGED"
  | "QUEUED"
  | "ACCEPTED"
  | "SENT"
  | "DELIVERED"
  | "READ"
  | "UNCONFIRMED"
  | "FAILED";

/**
 * EP-WA-004: the chat with a lead's customer. No `textUntil`: only a template may be sent.
 * `otherLead`: new messages arrive on that lead of theirs.
 */
export type WhatsAppChat = Omit<
  Has<Schemas["WhatsAppChat"], "connected" | "leadClosed" | "canMove" | "earlier">,
  "messages" | "otherLead"
> & {
  messages: WhatsAppMessage[];
  otherLead?: Has<Schemas["WhatsAppOtherLead"], "leadPublicId">;
};

export type WhatsAppUnread = Has<
  Omit<Schemas["WhatsAppUnread"], "latest" | "notDelivered">,
  "connected" | "chats" | "waiting"
> & {
  latest: Required<Schemas["WhatsAppUnreadChat"]>[];
  notDelivered: Required<Schemas["WhatsAppNotDelivered"]>[];
};

export type IntakeState = "NEW" | "JUNK" | "BLOCKED";

/** A chat in WhatsApp Intake (ADR-170); no `reason` for a number no customer has. */
export type WhatsAppIntakeItem = Omit<
  Has<Schemas["WhatsAppIntakeItem"], "conversationId" | "lastAt">,
  "state"
> & { state: IntakeState };

export type WhatsAppIntakeList = Required<Omit<Schemas["WhatsAppIntakeList"], "items">> & {
  items: WhatsAppIntakeItem[];
};

/** `stranger`: no customer has the number, so it may be put in junk, blocked or deleted. */
export type WhatsAppIntakeChat = Omit<
  Has<Schemas["WhatsAppIntakeChat"], "stranger" | "earlier">,
  "chat" | "messages" | "candidates"
> & {
  chat: WhatsAppIntakeItem;
  messages: WhatsAppMessage[];
  candidates: Required<Schemas["WhatsAppCandidate"]>[];
};

export type WhatsAppTemplate = Has<
  Schemas["WhatsAppTemplate"],
  "name" | "language" | "body" | "placeholders"
>;

export type WhatsAppContent =
  | { text: string }
  | { templateName: string; templateLanguage: string; values: string[] };

export type WhatsAppSend = WhatsAppContent & { clientRef: string };

export type WhatsAppMatch =
  | { leadPublicId: string }
  | { customerPublicId: string }
  | (Pick<
      Schemas["WhatsAppMatch"],
      "firstName" | "lastName" | "email" | "vehicleRegistration" | "assignTo" | "sharesNumber"
    > & { newCustomer: true });

type Placed = { leadPublicId: string };

/** EP-WA-012: the server checks who asks and notes that it was opened. */
export const waFileUrl = (messageId: number) => `/api/v1/crm/whatsapp/messages/${messageId}/file`;

/** WhatsApp chats on leads (EP-WA-004 to EP-WA-019, ADR-161, ADR-170). */
export const waApi = {
  chat: (lead: string, before?: number) =>
    api.get<WhatsAppChat>(
      `/crm/leads/${lead}/whatsapp${before ? `?before=${before}` : ""}`,
    ),
  send: (lead: string, body: WhatsAppSend) =>
    api.post<WhatsAppMessage>(`/crm/leads/${lead}/whatsapp`, body),
  read: (lead: string) => api.post<void>(`/crm/leads/${lead}/whatsapp/read`, {}),
  newLead: (lead: string) =>
    api.post<Placed>(`/crm/leads/${lead}/whatsapp/new-lead`, {}),
  unread: () => api.get<WhatsAppUnread>("/crm/whatsapp/unread"),
  intake: (state: IntakeState, q: string, page: number) =>
    api.get<WhatsAppIntakeList>(
      `/crm/whatsapp/intake?${new URLSearchParams({ state, q, page: String(page) })}`,
    ),
  intakeChat: (chat: string) => api.get<WhatsAppIntakeChat>(`/crm/whatsapp/intake/${chat}`),
  decide: (chat: string, state: IntakeState) =>
    api.post<{ state: IntakeState; note?: string }>(`/crm/whatsapp/intake/${chat}/state`, {
      state,
    }),
  /** As `match`, but only while the chat is in intake: of two people at once, one does it. */
  place: (chat: string, body: WhatsAppMatch) =>
    api.post<Placed>(`/crm/whatsapp/intake/${chat}/match`, body),
  erase: (chat: string) => api.del<void>(`/crm/whatsapp/intake/${chat}`),
  match: (chat: string, body: WhatsAppMatch) =>
    api.post<Placed>(`/crm/whatsapp/chats/${chat}/match`, body),
  templates: () => api.get<WhatsAppTemplate[]>("/crm/whatsapp/templates"),
};
