import { describe, expect, it } from "vitest";
import { addAmounts, covers, depositAmount, paidBy, stageAsks } from "./stageDetails";

describe("what a stage asks for", () => {
  it("goes by the stage, and the first stage asks for nothing", () => {
    expect(stageAsks("QUALIFIED")).toBe("contact");
    expect(stageAsks("RESERVED_DEPOSIT")).toBe("deposit");
    expect(stageAsks("BOOKING_VIEWING")).toBe("viewing");
    expect(stageAsks("HANDOVER")).toBe("handover");
    expect(stageAsks("NEW_LEAD")).toBeUndefined();
    expect(stageAsks("WON")).toBe("won");
  });

  it("compares what is paid with what Won still needs to the penny", () => {
    expect(covers("401.00", "401.00")).toBe(true);
    expect(covers("400.99", "401.00")).toBe(false);
    expect(covers("1250.50", "401.00")).toBe(true);
  });
});

describe("the total of a lead's payments", () => {
  it("adds to the penny", () => {
    expect(addAmounts("99.00", "401.00")).toBe("500.00");
    expect(addAmounts("0.01", "0.02")).toBe("0.03");
    expect(addAmounts("1250.55", "0.45")).toBe("1251.00");
  });
});

describe("a deposit as typed", () => {
  it("takes any amount above £0", () => {
    expect(depositAmount("99")).toBe("99.00");
    expect(depositAmount(" £1,250.5 ")).toBe("1250.50");
    expect(depositAmount("0.01")).toBe("0.01");
    expect(depositAmount("0099")).toBe("99.00");
    // Not through a float: 1.005 would round, and a large amount would lose its pence.
    expect(depositAmount("4567890.15")).toBe("4567890.15");
  });

  it("refuses nothing, zero, a minus, words and part pennies", () => {
    for (const typed of ["", "0", "0.00", "-5", "ten", "1.005", "1,25", "."])
      expect(depositAmount(typed), typed).toBeNull();
  });

  it("says how it was paid; without a way it came from an email", () => {
    expect(paidBy("CASH")).toBe("cash");
    expect(paidBy("CARD_MACHINE")).toBe("card machine");
    expect(paidBy("BANK_TRANSFER")).toBe("bank transfer");
    expect(paidBy("STRIPE_LINK")).toBe("Stripe link");
    expect(paidBy(undefined)).toBe("reservation email");
  });
});
