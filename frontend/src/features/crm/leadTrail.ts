import { sortCards } from "@/features/crm/boardSort";
import type { LeadBoard, LeadDetail } from "@/features/crm/types";

/**
 * The list a lead was opened from (ADR-158): the leads in the order they were shown, and the page to
 * go back to with its filters. It travels in the browser's navigation state, so it survives a reload
 * and is never stored; only lead ids, no names.
 */
export type LeadTrail = { ids: string[]; back: string };

/** The navigation state for a link that opens one lead of a list. */
export function trailState(
  leads: readonly { publicId: string }[],
  back: string,
): { trail: LeadTrail } {
  return { trail: { ids: leads.map((l) => l.publicId), back } };
}

/** The list in a page's navigation state, if this lead is in it. */
export function trailOf(state: unknown, publicId: string): LeadTrail | null {
  const trail = (state as { trail?: Partial<LeadTrail> } | null)?.trail;
  if (!trail || !Array.isArray(trail.ids) || typeof trail.back !== "string")
    return null;
  return trail.ids.includes(publicId) ? (trail as LeadTrail) : null;
}

/**
 * For a lead opened from anywhere else (My day, a notification, a link): the open leads of the same
 * salesperson in the same stage, longest in the stage first, as the board shows them. A lead that is
 * alone in its stage gets all their open leads, stage by stage.
 */
export function ownLeads(
  board: Pick<LeadBoard, "columns"> | undefined,
  lead: Pick<LeadDetail, "publicId" | "stageCode" | "assignedUserId">,
): { ids: string[]; inStage: boolean } {
  const columns = board?.columns ?? [];
  const idsIn = (column: LeadBoard["columns"][number]) =>
    sortCards(
      column.leads.filter(
        (c) =>
          c.publicId === lead.publicId ||
          (c.open &&
            (c.assignedUserId ?? null) === (lead.assignedUserId ?? null)),
      ),
      "stage",
    ).map((c) => c.publicId);
  const stage = columns.filter((c) => c.code === lead.stageCode).flatMap(idsIn);
  const inStage = stage.length > 1;
  const ids = inStage ? stage : columns.flatMap(idsIn);
  return ids.includes(lead.publicId)
    ? { ids, inStage }
    : { ids: [], inStage: false };
}

/** Where a lead stands in a list and what is on either side; null when there is nothing to go to. */
export function neighboursIn(
  ids: readonly string[],
  publicId: string,
): {
  position: number;
  total: number;
  previous?: string | undefined;
  next?: string | undefined;
} | null {
  const at = ids.indexOf(publicId);
  if (at < 0 || ids.length < 2) return null;
  return {
    position: at + 1,
    total: ids.length,
    previous: ids[at - 1],
    next: ids[at + 1],
  };
}
