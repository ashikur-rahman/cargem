import { api } from "@/lib/api-client";
import type { CreateLeadBody, CustomerDetail, LeadBoard, LeadDetail, LeadOptions } from "./types";

export const crmApi = {
  board: () => api.get<LeadBoard>("/crm/board"),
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
