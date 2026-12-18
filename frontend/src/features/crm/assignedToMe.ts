import { api } from "@/lib/api-client";

/** EP-LBC-024: a lead someone else handed to the caller. */
export type AssignedToMe = {
  assignmentId: number;
  leadPublicId: string;
  leadName: string;
  vehicleRegistration?: string;
  assignmentType: string;
  assignedAt: string;
  actorName?: string;
};

export const assignedToMeApi = {
  since: (since: string | null) =>
    api.get<AssignedToMe[]>(
      since ? `/crm/assigned-to-me?since=${encodeURIComponent(since)}` : "/crm/assigned-to-me",
    ),
};

/** Where this browser remembers the newest hand-off the person has acknowledged, per user. */
export function seenKey(userId: number): string {
  return `cargem.assigned.seen.${userId}`;
}
