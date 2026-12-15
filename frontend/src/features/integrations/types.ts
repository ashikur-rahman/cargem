/**
 * Email intake wire types (API_SPECIFICATION §2.7e), derived from the generated OpenAPI client
 * (M1-11). Absent fields are omitted by the server.
 */
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

export type IngestionState = "IMPORTED" | "NEEDS_REVIEW" | "FAILED";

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

export interface IngestionList {
  mockEnabled: boolean;
  items: IngestionItem[];
}
