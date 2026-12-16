import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/** EP-LBC-011 (ADR-103), from the generated client; absent fields are omitted by the server. */
export type AssignmentStatus = Required<
  Omit<Schemas["AssignmentStatus"], "mode" | "waitingReason" | "staff" | "lastRunAt" | "lastRunAssigned">
> & {
  mode: "MANUAL" | "AUTO";
  lastRunAt?: string;
  lastRunAssigned?: number;
  waitingReason?: "NOBODY_ELIGIBLE" | "ALL_FULL";
  staff: Required<Schemas["AssignmentStaff"]>[];
};

export const assignmentApi = {
  status: () => api.get<AssignmentStatus>("/crm/assignment"),
  update: (mode: "MANUAL" | "AUTO", maxOpenLeads: number, version: number) =>
    api.put<AssignmentStatus>("/crm/assignment", { mode, maxOpenLeads, version }),
  run: () => api.post<AssignmentStatus>("/crm/assignment/run", {}),
};
