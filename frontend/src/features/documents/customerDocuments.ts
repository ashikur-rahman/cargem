import { api } from "@/lib/api-client";
import type { Block, TemplateField } from "./api";

/**
 * Issued customer documents, the IDD, the finance tracker and template messages
 * (M-CUSTOMER-DOCUMENTS §3, §5; EP-DOC-013…021, 027).
 */
export type DocumentStatus =
  | "PENDING"
  | "SENT"
  | "VIEWED"
  | "ACKNOWLEDGED"
  | "SIGNED"
  | "EXPIRED"
  | "CANCELLED";

export type IddStatus =
  | "NOT_SENT"
  | "SENT"
  | "VIEWED"
  | "ACKNOWLEDGED"
  | "SIGNED"
  | "EXPIRED"
  | "CANCELLED";

/** A drawn signature: pen strokes of [x, y] points in a 600 × 200 box (ADR-123). */
export type Point = [number, number];
export type Strokes = Point[][];

export type FinanceStatus =
  "NOT_STARTED" | "IN_PROGRESS" | "APPROVED" | "DECLINED" | "WITHDRAWN";

export type Evidence = {
  kind: "ACKNOWLEDGEMENT" | "SIGNATURE";
  at: string;
  ipAddress?: string;
  userAgent?: string;
  templateVersionNo: number;
  bodySha256: string;
  consentText: string;
  signerName?: string;
  signature?: Strokes;
};

export type Delivery = {
  channel: "EMAIL" | "LINK_COPIED" | "WHATSAPP_CLICK";
  templateCode: string;
  recipient?: string;
  subject?: string;
  status: "QUEUED" | "SENT" | "FAILED" | "SHARED" | "LOGGED";
  failure?: string;
  sentAt: string;
  sentByName: string;
};

export type IssuedDocument = {
  publicId: string;
  reference: string;
  templateCode: string;
  title: string;
  status: DocumentStatus;
  templateVersionNo: number;
  acknowledgementRequired: boolean;
  signatureRequired: boolean;
  createdAt: string;
  sentAt?: string;
  firstViewedAt?: string;
  completedAt?: string;
  expiresAt?: string;
  cancelledAt?: string;
  cancelReason?: string;
  issuedByName: string;
  evidence?: Evidence;
  deliveries: Delivery[];
};

export type Idd = {
  status: IddStatus;
  documentPublicId?: string;
  acknowledgedAt?: string;
  validUntil?: string;
};

export type FinanceHistory = {
  fromStatus?: FinanceStatus;
  toStatus: FinanceStatus;
  note?: string;
  actorName?: string;
  changedAt: string;
};

export type Finance = {
  publicId?: string;
  status: FinanceStatus;
  version: number;
  canStart: boolean;
  next: FinanceStatus[];
  history: FinanceHistory[];
};

export type MessageOption = {
  code: string;
  name: string;
  subject?: string;
  fields: TemplateField[];
};

export type LeadDocuments = {
  customerPublicId?: string;
  customerName: string;
  hasEmail: boolean;
  hasMobile: boolean;
  doNotContact: boolean;
  idd: Idd;
  documents: IssuedDocument[];
  messages: Delivery[];
  finance?: Finance;
  messageOptions: MessageOption[];
};

export type Issued = {
  document: IssuedDocument;
  link?: string;
  whatsappText?: string;
};

export type CustomerDocuments = {
  customerPublicId: string;
  idd: Idd;
  documents: IssuedDocument[];
  messages: Delivery[];
  financeApplications: Finance[];
};

export type PublicDocument = {
  dealershipName: string;
  reference: string;
  title: string;
  blocks: Block[];
  status: "OPEN" | "ACKNOWLEDGED" | "SIGNED";
  acknowledgementRequired: boolean;
  signatureRequired: boolean;
  consentText?: string;
  expiresAt?: string;
  receipt?: {
    at: string;
    reference: string;
    templateVersionNo: number;
    bodySha256: string;
    signerName?: string;
    signature?: Strokes;
  };
};

export type SignRequest = {
  consent: boolean;
  electronicSignature: boolean;
  signerName: string;
  strokes: Strokes;
};

export const customerDocumentsApi = {
  leadCard: (lead: string) =>
    api.get<LeadDocuments>(`/crm/leads/${lead}/documents`),
  sendIdd: (lead: string, channel: "EMAIL" | "LINK" | "WHATSAPP") =>
    api.post<Issued>(`/crm/leads/${lead}/idd`, { channel }),
  sendMessage: (
    lead: string,
    templateCode: string,
    values: Record<string, string>,
  ) =>
    api.post<Delivery>(`/crm/leads/${lead}/template-messages`, {
      templateCode,
      values,
    }),
  cancel: (document: string, reason: string) =>
    api.post<IssuedDocument>(`/generated-documents/${document}/cancel`, {
      reason,
    }),
  changeFinance: (
    lead: string,
    status: FinanceStatus,
    version: number,
    note: string,
  ) =>
    api.post<Finance>(`/crm/leads/${lead}/finance-application/status`, {
      status,
      version,
      note: note || null,
    }),
  customer: (customer: string) =>
    api.get<CustomerDocuments>(`/crm/customers/${customer}/documents`),
  publicView: (token: string) =>
    api.get<PublicDocument>(`/public/documents/${encodeURIComponent(token)}`),
  publicAcknowledge: (token: string) =>
    api.post<PublicDocument>(
      `/public/documents/${encodeURIComponent(token)}/acknowledge`,
      { consent: true },
    ),
  publicSign: (token: string, body: SignRequest) =>
    api.post<PublicDocument>(
      `/public/documents/${encodeURIComponent(token)}/sign`,
      body,
    ),
};

export const IDD_STATUS: Record<IddStatus, { label: string; tone: string }> = {
  NOT_SENT: { label: "Not sent", tone: "badge-muted" },
  SENT: { label: "Sent, not opened", tone: "badge-warning" },
  VIEWED: { label: "Opened, not completed", tone: "badge-warning" },
  ACKNOWLEDGED: { label: "Acknowledged", tone: "badge-success" },
  SIGNED: { label: "Signed", tone: "badge-success" },
  EXPIRED: { label: "Expired", tone: "badge-danger" },
  CANCELLED: { label: "Cancelled", tone: "badge-muted" },
};

export const DOCUMENT_STATUS: Record<DocumentStatus, string> = {
  PENDING: "Not sent",
  SENT: "Sent",
  VIEWED: "Viewed",
  ACKNOWLEDGED: "Acknowledged",
  SIGNED: "Signed",
  EXPIRED: "Expired",
  CANCELLED: "Cancelled",
};

export const FINANCE_STATUS: Record<
  FinanceStatus,
  { label: string; tone: string }
> = {
  NOT_STARTED: { label: "Not started", tone: "badge-muted" },
  IN_PROGRESS: { label: "In progress", tone: "badge-warning" },
  APPROVED: { label: "Approved by the lender", tone: "badge-success" },
  DECLINED: { label: "Declined by the lender", tone: "badge-danger" },
  WITHDRAWN: { label: "Withdrawn", tone: "badge-muted" },
};

/** What the button that moves an application to a status says. */
export const FINANCE_ACTION: Record<FinanceStatus, string> = {
  NOT_STARTED: "Reset",
  IN_PROGRESS: "Start application",
  APPROVED: "Lender approved",
  DECLINED: "Lender declined",
  WITHDRAWN: "Withdraw",
};

export const CHANNEL_LABEL: Record<Delivery["channel"], string> = {
  EMAIL: "Email",
  LINK_COPIED: "Link copied",
  WHATSAPP_CLICK: "WhatsApp (opened on your device)",
};

/** A UK number as WhatsApp's click-to-chat wants it: digits only, country code, no leading 0. */
export function whatsappNumber(
  phone: string | null | undefined,
): string | null {
  if (!phone) return null;
  let digits = phone.replace(/[^\d+]/g, "");
  if (digits.startsWith("+")) digits = digits.slice(1);
  else if (digits.startsWith("00")) digits = digits.slice(2);
  else if (digits.startsWith("0")) digits = "44" + digits.slice(1);
  return /^\d{8,15}$/.test(digits) ? digits : null;
}
