import { describe, expect, it, vi } from "vitest";
import {
  formatDate,
  formatDateOnly,
  formatMoney,
  formatShort,
  formatTime,
  londonDay,
  relativeDays,
} from "./format";

describe("formatDateOnly", () => {
  it("is the London date, also just after midnight there", () => {
    expect(formatDateOnly("2026-12-08T10:00:00Z")).toBe("08 Dec 2026");
    expect(formatDateOnly("2026-06-30T23:30:00Z")).toBe("01 Jul 2026");
  });
});

describe("formatMoney", () => {
  it("drops the pence of whole pounds, as on the reservation marker (ADR-136)", () => {
    expect(formatMoney("99.00")).toBe("£99");
    expect(formatMoney("1250.00")).toBe("£1,250");
    expect(formatMoney("15995.00")).toBe("£15,995");
  });

  it("keeps pence when there are any, without rounding through a float", () => {
    expect(formatMoney("99.50")).toBe("£99.50");
    expect(formatMoney("0.10")).toBe("£0.10");
    expect(formatMoney("1234567.89")).toBe("£1,234,567.89");
  });

  it("shows a negative amount with its sign", () => {
    expect(formatMoney("-20.00")).toBe("-£20");
  });
});

describe("relativeDays", () => {
  const now = new Date("2026-12-24T09:30:00Z");
  it("counts London calendar days from today", () => {
    expect(relativeDays("2026-12-24T18:00:00Z", now)).toBe("today");
    expect(relativeDays("2026-12-25T08:00:00Z", now)).toBe("tomorrow");
    expect(relativeDays("2026-12-26T10:00:00Z", now)).toBe("in 2 days");
    expect(relativeDays("2026-12-23T10:00:00Z", now)).toBe("1 day");
    expect(relativeDays("2026-12-19T19:30:00Z", now)).toBe("5 days");
  });
});

describe("speed on a long list", () => {
  it("builds no formatter while formatting: the lead board formats a date for every card", () => {
    const built = vi.spyOn(Intl, "DateTimeFormat");
    const iso = "2026-07-01T23:30:00Z";
    expect(londonDay(iso)).toBe("2026-07-02");
    [formatDate, formatDateOnly, formatShort, formatTime, relativeDays].forEach((format) => format(iso));
    expect(built).not.toHaveBeenCalled();
    built.mockRestore();
  });
});
