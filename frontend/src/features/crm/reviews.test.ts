import { describe, expect, it } from "vitest";
import { handOffContext, stageStepBy } from "@/features/crm/reviews";

describe("who did a step of the history (ADR-151)", () => {
  it("names the person, the role and the site", () => {
    expect(
      stageStepBy({ actorUserId: 1, actorName: "Jo Sample", actorRole: "SALES_MANAGER", siteName: "Rainham" }),
    ).toBe("by Jo Sample (Sales Manager) · at Rainham");
    expect(stageStepBy({ actorUserId: 1, actorName: "Jo Sample" })).toBe("by Jo Sample");
  });

  it("says what the system did by itself, and from what", () => {
    expect(stageStepBy({ reason: "email", siteName: "Rainham" })).toBe(
      "by System, from an enquiry email · at Rainham",
    );
    expect(stageStepBy({ reason: "Reservation email" })).toBe("by System, from a reservation email");
    expect(handOffContext({ assignmentType: "ROUND_ROBIN", assignedAt: "2026-12-29T10:00:00Z" })).toBe(
      "by System, automatic assignment",
    );
  });

  it("does not guess a name", () => {
    expect(stageStepBy({ actorUserId: 9 })).toBe("by a former user");
    expect(stageStepBy({ reason: "£99 by cash" })).toBe("by whom was not recorded");
  });
});
