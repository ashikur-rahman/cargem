import { api } from "@/lib/api-client";
import type {
  AddLeadBody,
  IngestionDetail,
  IngestionItem,
  IngestionList,
  MailboxStatus,
  GatewayConnector,
  GatewayItemList,
  WhatsAppNumber,
  WhatsAppStatus,
} from "./types";

/** The tabs of Email intake; the server decides which emails each one holds. */
export type EmailTab = "lead" | "review" | "finance";

export const emailIntakeApi = {
  /** EP-MAIL-001: one page of 30 (ADR-109); without a state, deleted emails are left out. */
  items: (
    state: string | undefined,
    page: number,
    tab: EmailTab = "lead",
    today = false,
  ) => {
    const q = new URLSearchParams();
    if (state) q.set("state", state);
    // Only what arrived since midnight, London time.
    if (today) q.set("received", "today");
    // Lead, Review (INT-R-51) or Finance emails (ADR-113).
    q.set("category", tab.toUpperCase());
    if (page > 0) q.set("page", String(page));
    return api.get<IngestionList>(`/integrations/email/items?${q.toString()}`);
  },
  item: (id: number) =>
    api.get<IngestionDetail>(`/integrations/email/items/${id}`),
  retry: (id: number) =>
    api.post<IngestionItem>(`/integrations/email/items/${id}/retry`, {}),
  /** EP-MAIL-007: delete after review (kept as IGNORED, out of the list). */
  dismiss: (id: number) =>
    api.post<IngestionItem>(`/integrations/email/items/${id}/dismiss`, {}),
  /** EP-MAIL-008: make a lead from this email. */
  addLead: (id: number, body: AddLeadBody) =>
    api.post<IngestionItem>(`/integrations/email/items/${id}/lead`, body),
  mailbox: () => api.get<MailboxStatus>("/integrations/email/mailbox"),
  checkMailbox: () =>
    api.post<MailboxStatus>("/integrations/email/mailbox/check", {}),
  uploadMock: (fileName: string, contentBase64: string) =>
    api.post<IngestionItem>("/integrations/email/mock", {
      fileName,
      contentBase64,
    }),
};

/** The lead API gateway (EP-GW, ADR-132): providers, Poll now and the records received. */
export const gatewayApi = {
  connectors: () =>
    api.get<GatewayConnector[]>("/integrations/gateway/connectors"),
  poll: (code: string) =>
    api.post<GatewayConnector>(
      `/integrations/gateway/connectors/${encodeURIComponent(code)}/poll`,
      {},
    ),
  items: (connector: string, page = 0) =>
    api.get<GatewayItemList>(
      `/integrations/gateway/items?connector=${encodeURIComponent(connector)}&page=${page}`,
    ),
};

/** The WhatsApp connection (EP-WA, ADR-160). */
export const whatsappApi = {
  status: () => api.get<WhatsAppStatus>("/integrations/whatsapp/status"),
  number: () => api.get<WhatsAppNumber>("/integrations/whatsapp/number"),
  connect: (pin: string, again: boolean) =>
    api.post<WhatsAppNumber>("/integrations/whatsapp/number/connect", { pin, again }),
};
