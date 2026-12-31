import type { DepositMethod, MoveDetails } from "@/features/crm/stageDetails";
import { api } from "@/lib/api-client";

/** EP-LBC-033 (ADR-146): what a typed deposit should have said, why, and the version corrected. */
export type CorrectDepositBody = {
  amount: string;
  method: DepositMethod;
  reason: string;
  version: number;
};

/** EP-LBC-037 (ADR-162): why a deposit is taken off the lead, and the version removed. */
export type RemoveDepositBody = Pick<CorrectDepositBody, "reason" | "version">;

/** EP-CUST-006: one change to a customer's profile. */
export type CustomerChange = { at: string; by: string; what: string };

/** EP-LBC-020: the details that give a lead with no phone or email its customer. */
export type AddLeadCustomerBody = Partial<
  Record<
    | "firstName"
    | "lastName"
    | "mobile"
    | "email"
    | "addressLine1"
    | "addressLine2"
    | "city"
    | "county"
    | "postcode",
    string
  >
>;
import type {
  CreateLeadBody,
  CustomerDetail,
  DirectoryPage,
  LeadBoard,
  LeadDetail,
  LostLeads,
  LeadOptions,
  MessageItem,
  NewMessageBody,
  PreviousEnquiry,
  Temperature,
  UpdateCustomerBody,
  CrmPreferences,
  LeadView,
  StageSetting,
} from "./types";

export const crmApi = {
  board: (includeHidden = false) =>
    api.get<LeadBoard>(
      includeHidden ? "/crm/board?includeHidden=true" : "/crm/board",
    ),
  /** EP-LBC-025: lost leads, which the board leaves out (client 21 Dec). */
  lost: () => api.get<LostLeads>("/crm/leads/lost"),
  /** EP-LBC-034 (ADR-149): a person's own mark; no temperature hands it back to the system. */
  markTemperature: (
    publicId: string,
    body: { temperature?: Temperature; reason?: string },
  ) => api.put<LeadDetail>(`/crm/leads/${publicId}/temperature`, body),
  setBoardVisibility: (publicId: string, hidden: boolean) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/board-visibility`, { hidden }),
  /** EP-LBC-030 (ADR-142): several leads at once. */
  setBoardVisibilityOf: (leads: string[], hidden: boolean) =>
    api.post<{ changed: number }>("/crm/leads/board-visibility", {
      leads,
      hidden,
    }),
  /** EP-LBC-031 (ADR-143): the lead stages' titles and targets in clock hours. */
  stages: () => api.get<StageSetting[]>("/crm/stages"),
  /** EP-LBC-032 (ADR-143): change titles and targets, all or nothing. */
  saveStages: (
    stages: {
      code: string;
      label: string;
      targetHours: number | null;
      warningHours: number;
      version: number;
    }[],
    order?: string[],
  ) => api.put<StageSetting[]>("/crm/stages", order ? { stages, order } : { stages }),
  /** EP-LBC-029 (ADR-142): open a lead again that was won or lost by mistake. */
  reopen: (publicId: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/reopen`, {}),
  /** EP-LBC-033 (ADR-146): put right a deposit typed in by hand, with a reason. */
  correctDeposit: (
    publicId: string,
    depositId: number,
    body: CorrectDepositBody,
  ) =>
    api.patch<LeadDetail>(
      `/crm/leads/${publicId}/deposits/${depositId}`,
      body,
    ),
  /** EP-LBC-037 (ADR-162): take a deposit off the lead, with a reason. */
  removeDeposit: (
    publicId: string,
    depositId: number,
    body: RemoveDepositBody,
  ) =>
    api.post<LeadDetail>(
      `/crm/leads/${publicId}/deposits/${depositId}/remove`,
      body,
    ),
  messages: (publicId: string) =>
    api.get<MessageItem[]>(`/crm/leads/${publicId}/messages`),
  addMessage: (publicId: string, body: NewMessageBody) =>
    api.post<MessageItem>(`/crm/leads/${publicId}/messages`, body),
  options: () => api.get<LeadOptions>("/crm/lead-options"),
  lead: (publicId: string) => api.get<LeadDetail>(`/crm/leads/${publicId}`),
  createLead: (body: CreateLeadBody) =>
    api.post<LeadDetail>("/crm/leads", body),
  /** EP-LBC-004: with what the stage it lands in asks for (ADR-145). */
  moveStage: (publicId: string, stageCode: string, details: MoveDetails = {}) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/stage`, {
      stageCode,
      ...details,
    }),
  /** EP-LBC-026 (ADR-134). */
  addRegistration: (publicId: string, vrm: string, primary: boolean) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/registrations`, {
      vrm,
      primary,
    }),
  /** EP-LBC-027 (ADR-134): the primary registration; the source is never chosen (ADR-135). */
  choosePrimary: (publicId: string, registration: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/primary`, { registration }),
  /** EP-LBC-028 (ADR-135): the customer's earlier enquiries, readable from this lead. */
  previousEnquiries: (publicId: string) =>
    api.get<PreviousEnquiry[]>(`/crm/leads/${publicId}/previous`),
  markLost: (publicId: string, reasonCode: string, note?: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/lost`, { reasonCode, note }),
  /** EP-LBC-020: give a lead that arrived without a phone or email its customer. */
  addLeadCustomer: (publicId: string, body: AddLeadCustomerBody) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/customer`, body),
  assign: (publicId: string, userId: number | null, reason?: string) =>
    api.post<LeadDetail>(`/crm/leads/${publicId}/assign`, { userId, reason }),
  preferences: () => api.get<CrmPreferences>("/crm/preferences"),
  setLeadView: (leadView: LeadView) =>
    api.put<CrmPreferences>("/crm/preferences", { leadView }),
  /** EP-CUST-008 (ADR-128): the Customers list; the query string comes from the page's URL. */
  customers: (query: URLSearchParams) =>
    api.get<DirectoryPage>(`/crm/customers${query.size ? `?${query}` : ""}`),
  /** EP-CUST-009: the sources the Customers list can be filtered by. */
  customerSources: () => api.get<string[]>("/crm/customers/sources"),
  customer: (publicId: string) =>
    api.get<CustomerDetail>(`/crm/customers/${publicId}`),
  /** EP-CUST-006: who changed the profile, when and what (no values). */
  customerChanges: (publicId: string) =>
    api.get<CustomerChange[]>(`/crm/customers/${publicId}/changes`),
  updateCustomer: (publicId: string, body: UpdateCustomerBody) =>
    api.patch<CustomerDetail>(`/crm/customers/${publicId}`, body),
  addContact: (publicId: string, kind: string, value: string, label: string) =>
    api.post<CustomerDetail>(`/crm/customers/${publicId}/contacts`, {
      kind,
      value,
      label,
    }),
  removeContact: (publicId: string, contactId: number) =>
    api.del<CustomerDetail>(`/crm/customers/${publicId}/contacts/${contactId}`),
};
