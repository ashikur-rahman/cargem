import { describe, expect, it } from "vitest";
import { addDays, addMonths, monthWeeks, weekday } from "./calendar";

describe("calendar days", () => {
  it("starts the week on Monday", () => {
    expect(weekday("2026-12-28")).toBe(0);
    expect(weekday("2027-01-03")).toBe(6);
  });

  it("neither skips nor repeats a day when the clocks change", () => {
    // Clocks go back on 25 Oct 2026 and forward on 28 Mar 2027.
    expect(addDays("2026-10-24", 1)).toBe("2026-10-25");
    expect(addDays("2026-10-25", 1)).toBe("2026-10-26");
    expect(addDays("2027-03-27", 1)).toBe("2027-03-28");
    expect(addDays("2027-03-28", 1)).toBe("2027-03-29");
  });

  it("crosses the year, and stops at the last day of a shorter month", () => {
    expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
    expect(addMonths("2026-12-28", 1)).toBe("2027-01-28");
    expect(addMonths("2027-01-31", 1)).toBe("2027-02-28");
    expect(addMonths("2028-01-31", 1)).toBe("2028-02-29");
    expect(addMonths("2027-03-31", -1)).toBe("2027-02-28");
  });

  it("lays a month out in whole weeks, each day once", () => {
    const january = monthWeeks("2027-01-15");
    expect(january[0]).toEqual([
      null,
      null,
      null,
      null,
      "2027-01-01",
      "2027-01-02",
      "2027-01-03",
    ]);
    expect(january.every((w) => w.length === 7)).toBe(true);
    expect(january.flat().filter(Boolean)).toHaveLength(31);
    // February 2027 starts on a Monday and is exactly four weeks.
    expect(monthWeeks("2027-02-01")).toHaveLength(4);
  });
});
