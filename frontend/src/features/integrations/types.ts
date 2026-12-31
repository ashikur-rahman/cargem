/**
 * Email intake wire types (API_SPECIFICATION §2.7e), derived from the generated OpenAPI client
 * (M1-11). Absent fields are omitted by the server.
 */
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

export type IngestionState = "IMPORTED" | "NEEDS_REVIEW" | "FAILED" | "IGNORED";

export type IngestionItem = Omit<Schemas["IngestionItemView"], "id" | "state" | "receivedAt" | "replayed" | "leadOutcome" | "customerMatch"> & {
  id: number;
  state: IngestionState;
  receivedAt: string;
  replayed: boolean;
  leadOutcome?: "CREATED" | "ATTACHED";
  customerMatch?: "CREATED" | "MATCHED" | "NONE" | "AMBIGUOUS";
};

export type IngestionDetail = Omit<Schemas["IngestionDetail"], "item" | "forwarded" | "attempts"> & {
  item: IngestionItem;
  forwarded: boolean;
  attempts: number;
};

/** EP-MAIL-005 (ADR-102): the Microsoft 365 mailbox reader. */
export type MailboxStatus = Omit<
  Schemas["MailboxStatus"],
  "connected" | "enabled" | "missingSettings" | "checkEveryMinutes" | "manualUploadEnabled"
> & {
  connected: boolean;
  enabled: boolean;
  missingSettings: string[];
  checkEveryMinutes: number;
  manualUploadEnabled: boolean;
};

export interface IngestionList {
  mockEnabled: boolean;
  items: IngestionItem[];
  total: number;
  page: number;
  pageSize: number;
}

/** EP-MAIL-008 (ADR-109). */
export type AddLeadBody = Schemas["AddLeadRequest"];

type GwStatus = Schemas["GatewayConnectorStatus"];
type GwItem = Schemas["GatewayItemView"];

/** EP-GW-001 (ADR-132): one lead API gateway provider; null fields are omitted by the server. */
export type GatewayConnector = Omit<
  GwStatus,
  "code" | "provider" | "mode" | "configured" | "scheduled" | "received"
> &
  Required<
    Pick<GwStatus, "code" | "provider" | "mode" | "configured" | "scheduled" | "received">
  >;

/** EP-GW-003. */
export type GatewayItem = Omit<
  GwItem,
  "id" | "connector" | "externalRef" | "receivedAt" | "state" | "sandbox" | "attempts"
> &
  Required<
    Pick<
      GwItem,
      "id" | "connector" | "externalRef" | "receivedAt" | "state" | "sandbox" | "attempts"
    >
  >;

export interface GatewayItemList {
  items: GatewayItem[];
  total: number;
  page: number;
  pageSize: number;
}

type WaStatus = Schemas["WhatsAppStatus"];

/** EP-WA-001 (ADR-160): the WhatsApp connection; null fields are omitted by the server. */
export type WhatsAppStatus = Omit<
  WaStatus,
  "available" | "configured" | "receiving" | "missingSettings" | "received" | "unknownNumber" | "refused" | "sending" | "missingForSending" | "testPhonesOnly" | "unhandled" | "failed" | "filesWaiting"
> &
  Required<
    Pick<
      WaStatus,
      "available" | "configured" | "receiving" | "missingSettings" | "received" | "unknownNumber" | "refused" | "sending" | "missingForSending" | "testPhonesOnly" | "unhandled" | "failed" | "filesWaiting"
    >
  >;

type WaNumber = Schemas["WhatsAppNumber"];

/** EP-WA-013 (ADR-161): Cargem's number as Meta has it. */
export type WhatsAppNumber = Omit<WaNumber, "connected" | "delivering" | "remarks"> &
  Required<Pick<WaNumber, "connected" | "delivering" | "remarks">>;
