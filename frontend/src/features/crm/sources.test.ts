import { describe, expect, it } from "vitest";
import { sinceText } from "./sources";

describe("sinceText", () => {
  const now = Date.parse("2026-12-16T12:00:00Z");
  it("says never when a source has had no automatic lead", () => {
    expect(sinceText(undefined, now)).toBe("never");
  });
  it("counts hours under two days and days after", () => {
    expect(sinceText("2026-12-16T11:00:00Z", now)).toBe("1 hour ago");
    expect(sinceText("2026-12-15T12:00:00Z", now)).toBe("24 hours ago");
    expect(sinceText("2026-12-13T12:00:00Z", now)).toBe("3 days ago");
  });
});
