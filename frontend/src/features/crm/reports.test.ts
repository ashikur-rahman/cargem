import { describe, expect, it } from "vitest";
import { axisTicks } from "@/features/crm/print";
import { elapsedText, filtersText, periodText, queryString } from "@/features/crm/reports";

describe("sales report helpers", () => {
  it("writes a period as London dates", () => {
    expect(periodText({ from: "2026-12-01", to: "2026-12-31" })).toBe("1 Dec 2026 to 31 Dec 2026");
    expect(periodText({ from: "2026-12-16", to: "2026-12-16" })).toBe("16 Dec 2026");
  });

  it("says how long a lead has waited in days and hours", () => {
    const now = Date.parse("2026-12-16T12:00:00Z");
    expect(elapsedText("2026-12-16T11:30:00Z", now)).toBe("under an hour");
    expect(elapsedText("2026-12-16T07:00:00Z", now)).toBe("5 hours");
    expect(elapsedText("2026-12-15T12:00:00Z", now)).toBe("1 day");
    expect(elapsedText("2026-12-14T08:00:00Z", now)).toBe("2 days 4 hours");
  });

  it("draws a count axis in four whole steps that cover the largest value", () => {
    expect(axisTicks(0)).toEqual([0, 1, 2, 3, 4]);
    expect(axisTicks(7)).toEqual([0, 2, 4, 6, 8]);
    expect(axisTicks(40)).toEqual([0, 10, 20, 30, 40]);
  });

  it("puts the filters in words, naming what is chosen", () => {
    const options = {
      salespeople: [{ id: "7", label: "Anna Bell" }],
      teams: [],
      sources: [{ id: "EBAY", label: "eBay" }],
    };
    expect(filtersText({}, options)).toBe("All teams · All salespeople · All sources");
    expect(filtersText({ userId: "7", source: "EBAY" }, options)).toBe(
      "All teams · Salesperson: Anna Bell · Source: eBay",
    );
  });

  it("leaves empty filters out of the query", () => {
    expect(queryString({ a: "1", b: undefined, c: "" })).toBe("?a=1");
    expect(queryString({})).toBe("");
  });
});
