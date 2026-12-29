import { describe, expect, it } from "vitest";
import { sortCards } from "./boardSort";
import type { LeadCard } from "./types";

const card = (publicId: string, hoursInStage: number, createdAt: string) =>
  ({ publicId, hoursInStage, daysInStage: Math.floor(hoursInStage / 24), createdAt }) as LeadCard;

const ids = (cards: LeadCard[]) => cards.map((c) => c.publicId);

describe("the board's Longest in stage", () => {
  const cards = [
    card("3 hours", 3, "2026-01-01T09:00:00Z"),
    card("20 hours", 20, "2026-01-05T09:00:00Z"),
    card("3 days", 72, "2026-01-04T09:00:00Z"),
    card("30 hours", 30, "2026-01-06T09:00:00Z"),
  ];

  it("goes by the hours the card shows, also within one day", () => {
    expect(ids(sortCards(cards, "stage"))).toEqual(["3 days", "30 hours", "20 hours", "3 hours"]);
  });

  it("puts the older enquiry first when two arrived in the same hour", () => {
    const newer = card("newer", 3, "2026-01-02T09:00:00Z");
    expect(ids(sortCards([newer, cards[0]!], "stage"))).toEqual(["3 hours", "newer"]);
  });

  it("puts hot, warm or cold leads on top and keeps the rest below, longest in stage first", () => {
    const as = (c: LeadCard, temperature: LeadCard["temperature"]) => ({ ...c, temperature }) as LeadCard;
    const mixed = [as(cards[0]!, "HOT"), as(cards[1]!, "COLD"), as(cards[2]!, "WARM"), as(cards[3]!, "HOT")];
    expect(ids(sortCards(mixed, "hot"))).toEqual(["30 hours", "3 hours", "3 days", "20 hours"]);
    expect(ids(sortCards(mixed, "warm"))).toEqual(["3 days", "30 hours", "3 hours", "20 hours"]);
    expect(ids(sortCards(mixed, "cold"))).toEqual(["20 hours", "3 days", "30 hours", "3 hours"]);
  });

  it("keeps cards dropped by hand where they were put", () => {
    expect(ids(sortCards(cards, "stage", ["3 hours", "3 days"]))).toEqual(["3 hours", "3 days", "30 hours", "20 hours"]);
  });
});
