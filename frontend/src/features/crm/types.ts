/** CRM wire types (API_SPECIFICATION §2.7c, §2.7d). Absent fields are omitted by the server. */

export type CustomerMatch = "CREATED" | "MATCHED" | "NONE" | "AMBIGUOUS";

export interface LeadCard {
  publicId: string;
  customerName: string;
  customerPhone?: string;
  sourceCode: string;
  stageCode: string;
  stageLabel: string;
  daysInStage: number;
  ageing: string;
}

export interface BoardColumn {
  code: string;
  label: string;
  count: number;
  leads: LeadCard[];
}

export interface LeadBoard {
  columns: BoardColumn[];
  totalOpen: number;
}

export interface SourceTouchItem {
  sourceCode: string;
  channel: "STAFF" | "API" | "EMAIL" | "MIGRATED";
  touchedAt: string;
}

export interface EnquiryItem {
  publicId: string;
  vehicleRegistration?: string;
  sourceCode: string;
  stageCode: string;
  open: boolean;
  createdAt: string;
}

export interface LeadDetail {
  publicId: string;
  customerName: string;
  customerEmail?: string;
  customerPhone?: string;
  customerPublicId?: string;
  customerMatch?: CustomerMatch;
  intakeFirstName?: string;
  intakeLastName?: string;
  vehicleRegistration?: string;
  stockVehicleLinked: boolean;
  sourceCode: string;
  stageCode: string;
  stageLabel: string;
  createdAt: string;
  sourceTouches: SourceTouchItem[];
  customerEnquiries: EnquiryItem[];
  outcome?: "CREATED" | "ATTACHED";
}

export interface SourceSummaryItem {
  sourceCode: string;
  touches: number;
  firstTouchedAt: string;
  lastTouchedAt: string;
}

export interface CustomerDetail {
  publicId: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  mobile?: string;
  telephone?: string;
  vrms: string[];
  enquiries?: EnquiryItem[];
  sources?: SourceSummaryItem[];
}

export interface CreateLeadBody {
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
  sourceCode?: string;
  vehicleRegistration?: string;
}
