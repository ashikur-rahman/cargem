import { api } from "@/lib/api-client";
import type {
  AddLeadBody,
  IngestionDetail,
  IngestionItem,
  IngestionList,
  MailboxStatus,
} from "./types";

export const emailIntakeApi = {
  /** EP-MAIL-001: one page of 30 (ADR-109); without a state, deleted emails are left out. */
  items: (
    state: string | undefined,
    page: number,
    finance = false,
    today = false,
  ) => {
    const q = new URLSearchParams();
    if (state) q.set("state", state);
    // Only what arrived since midnight, London time.
    if (today) q.set("received", "today");
    // ADR-113: the Finance emails tab.
    if (finance) q.set("category", "FINANCE");
    if (page > 0) q.set("page", String(page));
    const s = q.toString();
    return api.get<IngestionList>(
      `/integrations/email/items${s ? `?${s}` : ""}`,
    );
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
