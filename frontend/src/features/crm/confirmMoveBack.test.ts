import { afterEach, describe, expect, it, vi } from "vitest";
import { confirmMoveBack } from "./confirmMoveBack";

const order = ["NEW_LEAD", "QUALIFIED", "BOOKING_VIEWING", "RESERVED_DEPOSIT", "HANDOVER", "WON"];
const reserved = { reservation: { amount: "99.00" } };

function answer(yes: boolean) {
  const confirm = vi.fn(() => yes);
  vi.stubGlobal("window", { confirm });
  return confirm;
}

describe("confirmMoveBack", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("asks before a reserved lead goes to a stage before Reserved / Deposit", () => {
    const ask = answer(false);
    expect(confirmMoveBack(reserved, "BOOKING_VIEWING", order)).toBe(false);
    expect(ask).toHaveBeenCalledWith("This lead has a £99 reservation. Move it back anyway?");
  });

  it("goes ahead when the user agrees", () => {
    answer(true);
    expect(confirmMoveBack(reserved, "NEW_LEAD", order)).toBe(true);
  });

  it("does not ask for a forward move, a move that stays reserved, or a lead with no reservation", () => {
    const ask = answer(false);
    expect(confirmMoveBack(reserved, "HANDOVER", order)).toBe(true);
    expect(confirmMoveBack(reserved, "RESERVED_DEPOSIT", order)).toBe(true);
    expect(confirmMoveBack({}, "NEW_LEAD", order)).toBe(true);
    expect(ask).not.toHaveBeenCalled();
  });
});
