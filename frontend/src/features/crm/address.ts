import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

/** EP-ADDR-001 (ADR-114): the addresses at a postcode, looked up by the server. */
export type FoundAddress = components["schemas"]["Address"];

export const addressApi = {
  lookup: (postcode: string) =>
    api.get<FoundAddress[]>(`/address-lookup?postcode=${encodeURIComponent(postcode.trim())}`),
};
