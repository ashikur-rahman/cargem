import { api } from "@/lib/api-client";
import type {
  CreateLeadBody,
  CustomerDetail,
  LeadBoard,
  LeadDetail,
  LeadOptions,
  MessageItem,
  NewMessageBody,
} from "./types";

export const crmApi = {
  board: (includeHidden = false) =>
    api.get<LeadBoard>(includeHidden ? "/crm/board?includeHidden=true" : "/crm/board"),
  setBoardVisibility: (publicId: string, hidden: boolean) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/board-visibility`, { hidden }),
  messages: (publicId: string) => api.get<MessageItem[]>(`/crm/leads/${publicId}/messages`),
  addMessage: (publicId: string, body: NewMessageBody) =>
    api.post<MessageItem>(`/crm/leads/${publicId}/messages`, body),
  options: () => api.get<LeadOptions>("/crm/lead-options"),
  lead: (publicId: string) => api.get<LeadDetail>(`/crm/leads/${publicId}`),
  createLead: (body: CreateLeadBody) => api.post<LeadDetail>("/crm/leads", body),
  moveStage: (publicId: string, stageCode: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/stage`, { stageCode }),
  markLost: (publicId: string, reasonCode: string, note?: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/lost`, { reasonCode, note }),
  assign: (publicId: string, userId: number | null, reason?: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/assign`, { userId, reason }),
  customer: (publicId: string) => api.get<CustomerDetail>(`/crm/customers/${publicId}`),
};
