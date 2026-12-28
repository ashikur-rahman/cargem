import { afterEach, describe, expect, it, vi } from "vitest";
import { confirmMove } from "./confirmMove";

const order = ["NEW_LEAD", "RESERVED_DEPOSIT", "HANDOVER", "WON"];

function answer(yes: boolean) {
  const confirm = vi.fn((_text: string) => yes);
  vi.stubGlobal("window", { confirm });
  return confirm;
}

describe("confirmMove", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("asks before Won, by name, and stops when the user says no", () => {
    const ask = answer(false);
    expect(confirmMove({ customerName: "Sam Fixture" }, "WON", order)).toBe(false);
    expect(ask.mock.calls[0]?.[0]).toContain("Mark Sam Fixture as Won?");
    answer(true);
    expect(confirmMove({}, "WON", order)).toBe(true);
  });

  it("does not ask for another forward move, and still asks before a reserved lead goes back", () => {
    const ask = answer(false);
    expect(confirmMove({}, "HANDOVER", order)).toBe(true);
    expect(ask).not.toHaveBeenCalled();
    expect(confirmMove({ reservation: { amount: "99.00" } }, "NEW_LEAD", order)).toBe(false);
  });
});
