import { api } from "@/lib/api-client";
import type { IngestionItem, IngestionList } from "./types";

export const emailIntakeApi = {
  items: (state?: string) =>
    api.get<IngestionList>(`/integrations/email/items${state ? `?state=${encodeURIComponent(state)}` : ""}`),
  uploadMock: (fileName: string, contentBase64: string) =>
    api.post<IngestionItem>("/integrations/email/mock", { fileName, contentBase64 }),
};
