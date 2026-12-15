import { api } from "@/lib/api-client";
import type { IngestionDetail, IngestionItem, IngestionList } from "./types";

export const emailIntakeApi = {
  items: (state?: string) =>
    api.get<IngestionList>(`/integrations/email/items${state ? `?state=${encodeURIComponent(state)}` : ""}`),
  item: (id: number) => api.get<IngestionDetail>(`/integrations/email/items/${id}`),
  retry: (id: number) => api.post<IngestionItem>(`/integrations/email/items/${id}/retry`, {}),
  uploadMock: (fileName: string, contentBase64: string) =>
    api.post<IngestionItem>("/integrations/email/mock", { fileName, contentBase64 }),
};
