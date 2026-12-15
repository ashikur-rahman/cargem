/** Email intake wire types (API_SPECIFICATION §2.7e). Absent fields are omitted by the server. */

export type IngestionState = "IMPORTED" | "NEEDS_REVIEW" | "FAILED";

export interface IngestionItem {
  id: number;
  state: IngestionState;
  reason?: string;
  parserSource?: string;
  formatKey?: string;
  leadSourceCode?: string;
  leadPublicId?: string;
  leadOutcome?: "CREATED" | "ATTACHED";
  customerMatch?: "CREATED" | "MATCHED" | "NONE" | "AMBIGUOUS";
  receivedAt: string;
  replayed: boolean;
}

export interface IngestionDetail {
  item: IngestionItem;
  fileName?: string;
  sender?: string;
  subject?: string;
  sentAt?: string;
  forwarded: boolean;
  originalSender?: string;
  extracted?: {
    firstName?: string;
    lastName?: string;
    email?: string;
    phone?: string;
    vehicleRegistration?: string;
    reference?: string;
  };
  text?: string;
  attempts: number;
}

export interface IngestionList {
  mockEnabled: boolean;
  items: IngestionItem[];
}
