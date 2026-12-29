import { describe, expect, it } from "vitest";
import { neighboursIn, ownLeads, trailOf, trailState } from "@/features/crm/leadTrail";
import type { LeadBoard, LeadCard } from "@/features/crm/types";

const card = (publicId: string, assignedUserId: number | undefined, hoursInStage: number, open = true) =>
  ({ publicId, assignedUserId, hoursInStage, open, createdAt: "2026-12-01T09:00:00Z" }) as LeadCard;

const board = {
  columns: [
    { code: "NEW_LEAD", label: "New Lead", count: 1, leads: [card("n", 1, 5)] },
    {
      code: "QUALIFIED",
      label: "Commu. Started",
      count: 5,
      leads: [card("a", 1, 10), card("b", 2, 90), card("c", 1, 70), card("d", undefined, 80), card("e", 1, 99, false)],
    },
  ],
} as LeadBoard;

describe("next and previous lead (ADR-158)", () => {
  it("follows the list the lead was opened from", () => {
    const state = trailState([{ publicId: "x" }, { publicId: "y" }, { publicId: "z" }], "/crm/leads?stage=NEW_LEAD");
    const trail = trailOf(state, "y")!;
    expect(trail.back).toBe("/crm/leads?stage=NEW_LEAD");
    expect(neighboursIn(trail.ids, "y")).toEqual({ position: 2, total: 3, previous: "x", next: "z" });
    expect(neighboursIn(trail.ids, "z")).toEqual({ position: 3, total: 3, previous: "y", next: undefined });
  });

  it("ignores a state that is not a list, or a list without this lead", () => {
    expect(trailOf(null, "y")).toBeNull();
    expect(trailOf({ chosen: true }, "y")).toBeNull();
    expect(trailOf({ trail: { ids: "y", back: "/crm/leads" } }, "y")).toBeNull();
    expect(trailOf(trailState([{ publicId: "x" }], "/crm/leads"), "y")).toBeNull();
  });

  it("otherwise takes the salesperson's open leads in the same stage, longest first", () => {
    expect(ownLeads(board, { publicId: "a", stageCode: "QUALIFIED", assignedUserId: 1 })).toEqual({
      ids: ["c", "a"],
      inStage: true,
    });
  });

  it("takes all the salesperson's open leads for one that is alone in its stage", () => {
    expect(ownLeads(board, { publicId: "n", stageCode: "NEW_LEAD", assignedUserId: 1 })).toEqual({
      ids: ["n", "c", "a"],
      inStage: false,
    });
  });

  it("offers nothing for a lead that is not on the board, or is the only one", () => {
    const none = { ids: [], inStage: false };
    expect(ownLeads(board, { publicId: "hidden", stageCode: "QUALIFIED", assignedUserId: 1 })).toEqual(none);
    expect(ownLeads(undefined, { publicId: "a", stageCode: "QUALIFIED" })).toEqual(none);
    expect(ownLeads(board, { publicId: "d", stageCode: "QUALIFIED" }).ids).toEqual(["d"]);
    expect(neighboursIn(["d"], "d")).toBeNull();
    expect(neighboursIn([], "d")).toBeNull();
  });
});
