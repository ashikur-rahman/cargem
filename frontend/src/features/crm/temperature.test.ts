import { describe, expect, it } from "vitest";
import {
  needsReason,
  quietText,
  temperatureOf,
  temperatureWhy,
} from "./temperature";

describe("hot, warm and cold", () => {
  it("each has its own word and icon, so it never rests on colour alone", () => {
    expect(temperatureOf("HOT")).toMatchObject({ label: "Hot", icon: "flame" });
    expect(temperatureOf("WARM").icon).toBe("sun");
    expect(temperatureOf("COLD").icon).toBe("snowflake");
  });

  it("asks for a reason only when a hot lead is marked cold", () => {
    expect(needsReason("HOT", "COLD")).toBe(true);
    expect(needsReason("HOT", "WARM")).toBe(false);
    expect(needsReason("WARM", "COLD")).toBe(false);
  });

  it("says why, and for a mark made by hand who, when, the reason and until when", () => {
    expect(temperatureWhy({ why: "Finance approved", marked: false })).toEqual([
      "Finance approved",
    ]);
    expect(
      temperatureWhy({
        why: "Marked by Jo Lee",
        marked: true,
        markedAt: "2026-12-29T10:00:00Z",
        until: "2027-01-05T10:00:00Z",
        reason: "Wants it this week",
      }),
    ).toEqual([
      "Marked by Jo Lee, 29 Dec 2026, 10:00",
      "“Wants it this week”",
      "Stays until 05 Jan 2027, 10:00, then works itself out again.",
    ]);
  });

  it("counts quiet time in hours, then days", () => {
    expect(quietText(49)).toBe("49 hours");
    expect(quietText(145)).toBe("6 days");
  });
});
