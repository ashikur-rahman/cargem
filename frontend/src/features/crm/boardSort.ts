import type { LeadCard } from "@/features/crm/types";

/**
 * Board sort orders. Longest in stage is the default (client 24 Dec, 10:47): the leads that have
 * waited longest come first. The board API returns newest first.
 */
export const SORTS = {
  stage: "Longest in stage",
  newest: "Newest first",
  oldest: "Oldest first",
  followup: "Next follow-up",
  name: "Name A to Z",
} as const;
export type SortKey = keyof typeof SORTS;

export function isSortKey(v: string | null): v is SortKey {
  return v != null && v in SORTS;
}

export function sortCards(
  cards: LeadCard[],
  sort: SortKey,
  placed?: string[],
): LeadCard[] {
  return placeCards(sortedBy(cards, sort), placed);
}

/** Cards the user dropped by hand keep that order; any others follow in the sort's order. */
function placeCards(cards: LeadCard[], placed?: string[]): LeadCard[] {
  if (!placed?.length) return cards;
  const rank = new Map(placed.map((id, i) => [id, i]));
  return [...cards].sort(
    (a, b) =>
      (rank.get(a.publicId) ?? Infinity) - (rank.get(b.publicId) ?? Infinity),
  );
}

/** Clock hours in the stage, as the card shows them (ADR-143). */
const hoursInStage = (card: LeadCard) =>
  card.hoursInStage ?? card.daysInStage * 24;

function sortedBy(cards: LeadCard[], sort: SortKey): LeadCard[] {
  const by = [...cards];
  if (sort === "oldest") by.reverse();
  if (sort === "stage")
    by.sort(
      (a, b) =>
        hoursInStage(b) - hoursInStage(a) ||
        a.createdAt.localeCompare(b.createdAt),
    );
  if (sort === "name")
    by.sort((a, b) =>
      a.customerName.localeCompare(b.customerName, "en-GB", {
        sensitivity: "base",
      }),
    );
  if (sort === "followup")
    by.sort((a, b) => {
      const x = a.nextFollowUpAt ? Date.parse(a.nextFollowUpAt) : Infinity;
      const y = b.nextFollowUpAt ? Date.parse(b.nextFollowUpAt) : Infinity;
      return x - y;
    });
  return by;
}
