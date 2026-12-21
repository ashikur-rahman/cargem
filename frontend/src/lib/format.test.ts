import { describe, expect, it } from "vitest";
import { formatMoney } from "./format";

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
