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

/** A document staff can issue from a lead (EP-DOC-017). */
export type DocumentOption = {
  code: string;
  name: string;
  fields: TemplateField[];
  acknowledgementRequired: boolean;
  signatureRequired: boolean;
  unavailableReason?: string;
};

export type Channel = "EMAIL" | "LINK" | "WHATSAPP";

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
  documentOptions: DocumentOption[];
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

/** EP-DOC-028: the staff copy of an issued document, with its evidence. */
export type DocumentCopy = {
  document: IssuedDocument;
  dealershipName: string;
  blocks: Block[];
  consentText?: string;
  leadPublicId?: string;
};

// ---------------------------------------------------------------- uploads (ADR-124)

export type ItemStatus =
  | "REQUESTED"
  | "UPLOADED"
  | "UNDER_REVIEW"
  | "ACCEPTED"
  | "REJECTED"
  | "CANCELLED";

export type FileStatus = "UPLOADED" | "UNDER_REVIEW" | "ACCEPTED" | "REJECTED";

export type RejectReason =
  | "UNREADABLE"
  | "EXPIRED"
  | "WRONG_DOCUMENT"
  | "NAME_MISMATCH"
  | "ADDRESS_MISMATCH"
  | "OTHER";

export type RequestType = { code: string; label: string };

export type DocumentRequest = {
  publicId: string;
  status: "OPEN" | "COMPLETED" | "CANCELLED";
  message?: string;
  createdAt: string;
  createdByName: string;
  linkExpiresAt?: string;
  items: {
    publicId: string;
    typeCode: string;
    label: string;
    status: ItemStatus;
    filesReceived: number;
  }[];
};

export type CustomerFile = {
  publicId: string;
  fileId: string;
  typeCode: string;
  typeLabel: string;
  status: FileStatus;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  uploadedVia: "CUSTOMER_LINK" | "STAFF";
  uploadedAt: string;
  reviewedByName?: string;
  reviewedAt?: string;
  rejectReason?: RejectReason;
  rejectNote?: string;
  version: number;
};

export type Uploads = {
  customerPublicId: string;
  requests: DocumentRequest[];
  /** Absent without permission to see uploaded files; filesRestricted says so. */
  files?: CustomerFile[];
  filesRestricted: boolean;
  canVerify: boolean;
  types: RequestType[];
};

export type RequestIssued = {
  request: DocumentRequest;
  link?: string;
  whatsappText?: string;
};

export type PublicRequest = {
  dealershipName: string;
  customerFirstName?: string;
  message?: string;
  open: boolean;
  expiresAt?: string;
  filesRemaining: number;
  items: {
    publicId: string;
    label: string;
    status: "NEEDED" | "RECEIVED" | "ACCEPTED" | "SEND_AGAIN";
    filesReceived: number;
    rejectReason?: string;
  }[];
};

export type ReviewRequest = {
  action: "ACCEPT" | "REJECT" | "RECLASSIFY";
  reason?: RejectReason;
  note?: string;
  typeCode?: string;
  version: number;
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
  issue: (
    lead: string,
    body: {
      templateCode?: string;
      values?: Record<string, string>;
      channel: Channel;
      documentPublicId?: string;
    },
  ) => api.post<Issued>(`/crm/leads/${lead}/documents`, body),
  copy: (document: string) =>
    api.get<DocumentCopy>(`/generated-documents/${document}`),
  uploads: (customer: string) =>
    api.get<Uploads>(`/crm/customers/${customer}/uploads`),
  requestDocuments: (
    customer: string,
    body: {
      leadPublicId: string;
      types: string[];
      message?: string;
      channel: Channel;
    },
  ) =>
    api.post<RequestIssued>(
      `/crm/customers/${customer}/document-requests`,
      body,
    ),
  cancelRequest: (request: string, reason: string) =>
    api.post<DocumentRequest>(`/document-requests/${request}/cancel`, {
      reason,
    }),
  review: (file: string, body: ReviewRequest) =>
    api.post<CustomerFile>(`/customer-files/${file}/review`, body),
  publicRequest: (token: string) =>
    api.get<PublicRequest>(
      `/public/document-requests/${encodeURIComponent(token)}`,
    ),
  publicUpload: (token: string, item: string, file: File) => {
    const form = new FormData();
    form.append("item", item);
    form.append("file", file);
    return api.upload<PublicRequest>(
      `/public/document-requests/${encodeURIComponent(token)}/files`,
      form,
    );
  },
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

/** `short` is for beside the car, where there is little room. */
export const FINANCE_STATUS: Record<
  FinanceStatus,
  { label: string; short: string; tone: string }
> = {
  NOT_STARTED: { label: "Not started", short: "not started", tone: "badge-muted" },
  IN_PROGRESS: { label: "In progress", short: "in progress", tone: "badge-warning" },
  APPROVED: { label: "Approved by the lender", short: "approved", tone: "badge-success" },
  DECLINED: { label: "Declined by the lender", short: "declined", tone: "badge-danger" },
  WITHDRAWN: { label: "Withdrawn", short: "withdrawn", tone: "badge-muted" },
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

/** Something sent to the customer, under the name staff know it by. */
export type SentItem = Delivery & { what: string };

/** A request for documents is sent by itself, so its template is not among the messages staff choose. */
const DOCUMENT_REQUEST = "DOCUMENT_REQUEST";

export function documentName(d: Pick<IssuedDocument, "title" | "reference">) {
  return `${d.title} (${d.reference})`;
}

/**
 * Everything sent to the customer, newest first: a document with its reference, and a message by the name
 * of its template, or by its subject where that template is not on offer.
 */
export function sentItems({
  documents,
  messages,
  messageOptions,
}: Pick<LeadDocuments, "documents" | "messages"> & {
  messageOptions?: MessageOption[] | undefined;
}): SentItem[] {
  return [
    ...documents.flatMap((d) =>
      d.deliveries.map((x) => ({ ...x, what: documentName(d) })),
    ),
    ...messages.map((x) => ({
      ...x,
      what:
        messageOptions?.find((o) => o.code === x.templateCode)?.name ??
        x.subject ??
        (x.templateCode === DOCUMENT_REQUEST
          ? "Request for documents"
          : x.templateCode),
    })),
  ].sort((a, b) => b.sentAt.localeCompare(a.sentAt));
}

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

/** How staff read an uploaded file's status (UPL-R-5). */
export const FILE_STATUS: Record<FileStatus, { label: string; tone: string }> =
  {
    UPLOADED: { label: "Waiting to be checked", tone: "badge-warning" },
    UNDER_REVIEW: { label: "Being checked", tone: "badge-info" },
    ACCEPTED: { label: "Accepted", tone: "badge-success" },
    REJECTED: { label: "Rejected", tone: "badge-danger" },
  };

export const ITEM_STATUS: Record<ItemStatus, { label: string; tone: string }> =
  {
    REQUESTED: { label: "Waiting for the customer", tone: "badge-muted" },
    UPLOADED: { label: "Received", tone: "badge-warning" },
    UNDER_REVIEW: { label: "Being checked", tone: "badge-info" },
    ACCEPTED: { label: "Accepted", tone: "badge-success" },
    REJECTED: { label: "Rejected", tone: "badge-danger" },
    CANCELLED: { label: "Cancelled", tone: "badge-muted" },
  };

export const REJECT_REASON: Record<RejectReason, string> = {
  UNREADABLE: "Could not be read",
  EXPIRED: "Expired",
  WRONG_DOCUMENT: "Not the document asked for",
  NAME_MISMATCH: "Name does not match",
  ADDRESS_MISMATCH: "Address does not match",
  OTHER: "Other (add a note)",
};

/** Opens WhatsApp on this device with the message ready; the member presses send. */
export function openWhatsApp(phone: string | null, text: string) {
  const target = phone ? `https://wa.me/${phone}` : "https://wa.me/";
  window.open(
    `${target}?text=${encodeURIComponent(text)}`,
    "_blank",
    "noopener,noreferrer",
  );
}
