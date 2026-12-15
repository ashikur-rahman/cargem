import { api } from "@/lib/api-client";
import type { CreateLeadBody, CustomerDetail, LeadBoard, LeadDetail } from "./types";

export const crmApi = {
  board: () => api.get<LeadBoard>("/crm/board"),
  lead: (publicId: string) => api.get<LeadDetail>(`/crm/leads/${publicId}`),
  createLead: (body: CreateLeadBody) => api.post<LeadDetail>("/crm/leads", body),
  customer: (publicId: string) => api.get<CustomerDetail>(`/crm/customers/${publicId}`),
};
