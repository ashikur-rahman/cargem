/**
 * CRM wire types, derived from the generated OpenAPI client (M1-11, `npm run openapi:generate`).
 *
 * springdoc marks every field optional, so each type names the fields the server always sends
 * (API_SPECIFICATION §2.7c, §2.7d). A field renamed on the server breaks the build here, not the
 * screen at run time. Absent fields are omitted by the server, never null.
 */
import type { MessageStatus } from "@/features/whatsapp/api";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/** T with the listed fields present and non-null. */
type Present<T, K extends keyof T> = Omit<T, K> & {
  [P in K]-?: NonNullable<T[P]>;
};

/** ADR-149; absent on a closed lead. */
export type Temperature = "HOT" | "WARM" | "COLD";

export type CustomerMatch = "CREATED" | "MATCHED" | "NONE" | "AMBIGUOUS";

/**
 * A paid reservation or deposit (amount as a money string, "99.00"): a lead email reported it
 * (ADR-136), or a person took it and said how it was paid (ADR-145). It is the latest one; `total`
 * is everything paid on the lead, in `payments` payments (ADR-159).
 */
export type ReservationItem = Present<
  Schemas["ReservationItem"],
  "amount" | "reservedAt" | "total" | "payments"
>;

/** ADR-146: one correction of a typed deposit: who, when, why, and both figures. */
export type DepositCorrection = Present<
  Schemas["DepositCorrection"],
  "at" | "reason" | "oldAmount" | "oldMethod" | "newAmount" | "newMethod"
>;

/** ADR-162: who took a deposit off a lead, when and why. */
export type DepositRemoval = Present<
  Schemas["DepositRemoval"],
  "at" | "reason"
>;

/**
 * ADR-146: a payment on a lead as it stands now; without a method, a reservation email's.
 * `emailReports` are the emails that reported the same payment again, and `removed` is there once a
 * manager took it off the lead: it no longer counts (ADR-162).
 */
export type DepositItem = Omit<
  Present<
    Schemas["DepositItem"],
    "id" | "amount" | "reservedAt" | "version"
  >,
  "corrections" | "removed"
> & { corrections: DepositCorrection[]; removed?: DepositRemoval };

/** ADR-145: a viewing or handover already in the diary. */
export type BookedItem = Present<Schemas["BookedItem"], "dueAt">;

/** ADR-145: what an open lead already has of what the stages ask for. */
export type OnRecord = {
  deposit?: ReservationItem;
  viewing?: BookedItem;
  handover?: BookedItem;
  /** ADR-148: what must still be paid before Won, as a money string; absent when enough is. */
  neededForWon?: string;
};

/** ADR-136: a reservation on another lead for one of this lead's registrations. */
export type ReservedElsewhere = Present<
  Schemas["ReservedElsewhere"],
  "registration" | "amount" | "reservedAt"
>;

/** ADR-136 (user 21 Dec 15:29): another open lead on a reserved lead's car. */
export type OpenOnRegistration = Present<
  Schemas["OpenOnRegistration"],
  "registration" | "reserved"
>;

export type LeadCard = Omit<
  Present<
    Schemas["LeadCard"],
    | "publicId"
    | "customerName"
    | "sourceCode"
    | "stageCode"
    | "stageLabel"
    | "daysInStage"
    | "ageing"
    | "open"
    | "hidden"
    | "createdAt"
  >,
  "reservation" | "reservedElsewhere" | "temperature"
> & {
  temperature?: Temperature;
  reservation?: ReservationItem;
  reservedElsewhere?: ReservedElsewhere[];
  /** ADR-143: whole clock hours in the stage, and hours left before its target. */
  hoursInStage?: number;
  hoursRemaining?: number;
};

export type BoardColumn = Omit<
  Present<Schemas["BoardColumn"], "code" | "label" | "count">,
  "leads"
> & {
  leads: LeadCard[];
  /** ADR-143: the stage's target in clock hours; absent when it has none. */
  targetHours?: number;
};

/** ADR-143 (EP-LBC-031): one lead stage's title and target in clock hours. */
export type StageSetting = {
  code: string;
  label: string;
  position: number;
  targetHours?: number | null;
  warningHours: number;
  terminal: boolean;
  version: number;
};

export type LeadBoard = Omit<
  Present<Schemas["LeadBoard"], "totalOpen">,
  "columns"
> & {
  columns: BoardColumn[];
};

/** EP-LBC-025. */
export type LostLeads = Omit<
  Present<Schemas["LostLeads"], "total">,
  "leads"
> & {
  leads: LeadCard[];
};

export type SourceTouchItem = Present<
  Schemas["SourceTouchItem"],
  "sourceCode" | "channel" | "touchedAt"
>;

export type EnquiryItem = Present<
  Schemas["EnquiryItem"],
  "publicId" | "sourceCode" | "stageCode" | "open" | "createdAt" | "openable"
>;

/** EP-LBC-028 (ADR-135): a stage change of an earlier enquiry. */
export type StatusChange = Present<Schemas["StatusChange"], "at">;

/** EP-LBC-028 (ADR-135): an earlier enquiry of the same customer, read from a later lead. */
export type PreviousEnquiry = Omit<
  Present<
    Schemas["PreviousEnquiry"],
    | "publicId"
    | "createdAt"
    | "sourceCode"
    | "registrations"
    | "stageLabel"
    | "openable"
  >,
  "sourceTouches" | "statusChanges" | "assignments" | "messages" | "deposits"
> & {
  sourceTouches: SourceTouchItem[];
  statusChanges: StatusChange[];
  assignments: AssignmentItem[];
  messages: MessageItem[];
  /** ADR-146: its payments with their corrections. */
  deposits?: DepositItem[];
};

/** EP-CUST-008 (ADR-128): one row of the Customers list. */
export type DirectoryItem = Present<
  Schemas["DirectoryItem"],
  "publicId" | "name" | "vrms" | "sources" | "leads" | "openLeads"
>;
export type DirectoryPage = Omit<
  Present<Schemas["DirectoryPage"], "page" | "size" | "total">,
  "data"
> & {
  data: DirectoryItem[];
};

export type StageHistoryItem = Present<
  Schemas["StageHistoryItem"],
  "toStageCode" | "enteredAt"
>;

export type AssignmentItem = Present<
  Schemas["AssignmentItem"],
  "assignmentType" | "assignedAt"
>;

export type LeadDetail = Omit<
  Present<
    Schemas["LeadDetail"],
    | "publicId"
    | "customerName"
    | "sourceCode"
    | "stageCode"
    | "stageLabel"
    | "createdAt"
    | "stockVehicleLinked"
    | "doNotContact"
    | "boardHidden"
  >,
  | "sourceTouches"
  | "customerEnquiries"
  | "stageHistory"
  | "assignments"
  | "customerMatch"
  | "outcome"
  | "registrations"
  | "reservation"
  | "reservedElsewhere"
  | "openElsewhere"
  | "onRecord"
  | "deposits"
  | "temperature"
> & {
  temperature?: Temperature;
  registrations?: RegistrationItem[];
  reservation?: ReservationItem;
  reservedElsewhere?: ReservedElsewhere[];
  openElsewhere?: OpenOnRegistration[];
  onRecord?: OnRecord;
  /** ADR-146: every payment on the lead, whatever its stage, latest first. */
  deposits?: DepositItem[];
  customerMatch?: CustomerMatch;
  outcome?: "CREATED" | "ATTACHED" | "ATTACHED_ELSEWHERE";
  sourceTouches: SourceTouchItem[];
  customerEnquiries: EnquiryItem[];
  stageHistory: StageHistoryItem[];
  assignments: AssignmentItem[];
};

/** ADR-134: one registration on a lead. */
export type RegistrationItem = Present<
  Schemas["RegistrationItem"],
  "vrm" | "primary" | "origin" | "addedAt"
>;

export type SourceSummaryItem = Present<
  Schemas["SourceSummaryItem"],
  "sourceCode" | "touches" | "firstTouchedAt" | "lastTouchedAt"
>;

export type ContactItem = Omit<
  Present<Schemas["ContactItem"], "id" | "value">,
  "kind" | "label"
> & {
  kind: "PHONE" | "EMAIL";
  label: "MOBILE" | "HOME" | "WORK" | "OTHER";
};

/** EP-CUST-010: a customer who already has the email or phone typed. */
export type MatchedCustomer = Present<Schemas["MatchedCustomer"], "publicId">;

export type UpdateCustomerBody = Schemas["UpdateCustomerRequest"];

export type LeadView = "LIST" | "BOARD";
export type CrmPreferences = { leadView: LeadView; chosen: boolean };

export type CustomerDetail = Omit<
  Present<Schemas["CustomerDetail"], "publicId" | "version">,
  "vrms" | "enquiries" | "sources" | "contacts"
> & {
  vrms: string[];
  contacts: ContactItem[];
  enquiries?: EnquiryItem[];
  sources?: SourceSummaryItem[];
};

export type Option = Present<Schemas["Option"], "code" | "label">;
export type Assignee = Present<Schemas["Assignee"], "id" | "name">;

export interface LeadOptions {
  stages: Option[];
  lostReasons: Option[];
  /** Present only for a user who may assign (crm.assign_lead). */
  assignees?: Assignee[];
  /** The active lead sources (client 17 Dec). */
  sources?: Option[];
}

export type CreateLeadBody = Schemas["CreateLeadBody"];

export type { MessageStatus };
export type MessageChannel = "NOTE" | "EMAIL" | "SMS" | "WHATSAPP";

export type MessageItem = Omit<
  Present<
    Schemas["MessageItem"],
    "id" | "channel" | "direction" | "body" | "sendStatus" | "occurredAt"
  >,
  "channel" | "sendStatus"
> & {
  channel: MessageChannel | "PHONE_NOTE" | "PORTAL";
  sendStatus: MessageStatus;
};

export interface NewMessageBody {
  channel: MessageChannel;
  subject?: string | undefined;
  body: string;
}
