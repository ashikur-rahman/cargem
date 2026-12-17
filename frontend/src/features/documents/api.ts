import { api } from "@/lib/api-client";

/** Document and message templates (ADR-121, EP-DOC-001…005, M-CUSTOMER-DOCUMENTS §4). */
export type FieldType =
  "TEXT" | "MULTILINE" | "MONEY" | "INTEGER" | "PERCENT" | "DATE" | "CHOICE";

export type TemplateField = {
  key: string;
  label: string;
  type: FieldType;
  required: boolean;
  help?: string | null;
  choices?: string[] | null;
  min?: number | null;
  max?: number | null;
};

export type SystemField = { key: string; label: string; sample: string };

export type TemplateContent = {
  subject: string | null;
  body: string;
  fields: TemplateField[];
  acknowledgementRequired: boolean;
  signatureRequired: boolean;
  consentText: string | null;
  linkValidDays: number | null;
  mandatory: boolean;
  changeNote: string | null;
};

export type TemplateVersion = TemplateContent & {
  versionNo: number;
  createdAt: string;
  createdBy: string;
};

export type TemplateSummary = {
  id: number;
  code: string;
  name: string;
  description: string | null;
  category: string;
  kind: "DOCUMENT" | "MESSAGE";
  triggerCode: string;
  active: boolean;
  unavailableReason: string | null;
  versionNo: number;
  updatedAt: string;
};

export type TemplateDetail = Omit<
  TemplateSummary,
  "versionNo" | "updatedAt"
> & {
  version: number;
  deliveryTemplateCode: string | null;
  current: TemplateVersion;
  systemFields: SystemField[];
};

export type Span = { text: string; bold: boolean; missing: boolean };
export type Block = {
  kind: "HEADING" | "PARAGRAPH" | "BULLETS";
  items: Span[][];
};
export type Problem = { field: string | null; message: string };
export type Preview = {
  subject: string | null;
  html: string;
  text: string;
  blocks: Block[];
  complete: boolean;
  problems: Problem[];
};

export const templatesApi = {
  list: () => api.get<{ templates: TemplateSummary[] }>("/document-templates"),
  get: (id: number) => api.get<TemplateDetail>(`/document-templates/${id}`),
  versions: (id: number) =>
    api.get<{ versions: TemplateVersion[] }>(
      `/document-templates/${id}/versions`,
    ),
  update: (
    id: number,
    body: {
      version: number;
      name?: string;
      description?: string;
      active?: boolean;
      content?: TemplateContent;
    },
  ) => api.patch<TemplateDetail>(`/document-templates/${id}`, body),
  preview: (
    id: number,
    content: TemplateContent | null,
    values: Record<string, string>,
  ) =>
    api.post<Preview>(`/document-templates/${id}/preview`, { content, values }),
};

export const FIELD_TYPE_LABEL: Record<FieldType, string> = {
  TEXT: "Text",
  MULTILINE: "Several lines",
  MONEY: "Money (£)",
  INTEGER: "Whole number",
  PERCENT: "Percentage",
  DATE: "Date",
  CHOICE: "Choice",
};

/** How a trigger code reads to staff (M-CUSTOMER-DOCUMENTS §4.5). */
export const TRIGGER_LABEL: Record<string, string> = {
  MANUAL: "Salesperson sends it",
  FINANCE_REQUESTED: "Salesperson requests finance",
  VEHICLE_RESERVED: "Vehicle reserved",
  DEPOSIT_RECEIVED: "Deposit received",
  FINANCE_STATUS_CHANGED: "Finance status changes",
  FINANCE_APPROVED: "Finance approved",
  FINANCE_DECLINED: "Finance declined",
  INVOICE_GENERATED: "Invoice generated",
  COLLECTION_ARRANGED: "Vehicle collection arranged",
  DOCUMENTS_REQUIRED: "Customer documents required",
  DOCUMENT_ISSUED: "A document is sent to the customer",
};

export function contentOf(v: TemplateVersion): TemplateContent {
  return {
    subject: v.subject,
    body: v.body,
    fields: v.fields,
    acknowledgementRequired: v.acknowledgementRequired,
    signatureRequired: v.signatureRequired,
    consentText: v.consentText,
    linkValidDays: v.linkValidDays,
    mandatory: v.mandatory,
    changeNote: null,
  };
}
