import { describe, expect, it } from "vitest";
import {
  correctionLines,
  correctionProblem,
  typedDeposits,
  withCorrections,
} from "./deposits";
import type { DepositCorrection, DepositItem, StatusChange } from "./types";

const deposit = (over: Partial<DepositItem> = {}): DepositItem => ({
  id: 1,
  amount: "990.00",
  method: "CASH",
  reservedAt: "2026-12-28T14:41:00Z",
  version: 0,
  corrections: [],
  ...over,
});

const correction = (
  at: string,
  over: Partial<DepositCorrection> = {},
): DepositCorrection => ({
  at,
  byName: "Jo Lee",
  reason: "One nought too many",
  oldAmount: "990.00",
  oldMethod: "CASH",
  newAmount: "99.00",
  newMethod: "CARD_MACHINE",
  ...over,
});

describe("which deposits can be corrected (ADR-146)", () => {
  it("is those a person typed in, never a reservation email's", () => {
    const { method: _none, ...emailed } = deposit({ id: 2 });
    expect(typedDeposits([deposit(), emailed]).map((d) => d.id)).toEqual([1]);
    expect(typedDeposits(undefined)).toEqual([]);
  });
});

describe("what a correction still needs", () => {
  const problem = (
    typed: string,
    method: Parameters<typeof correctionProblem>[2],
    reason: string,
  ) => correctionProblem(deposit(), typed, method, reason);

  it("is an amount above £0 and how it was paid", () => {
    expect(problem("", "CASH", "Typed wrongly")).toContain("more than £0");
    expect(problem("0", "CASH", "Typed wrongly")).toContain("more than £0");
    expect(problem("99", null, "Typed wrongly")).toContain("how the deposit was paid");
  });

  it("is something that changes, however the same amount is written", () => {
    for (const same of ["990", "990.00", "£990", " 990.0 "])
      expect(problem(same, "CASH", "Typed wrongly")).toBe(
        "Change the amount or how it was paid.",
      );
  });

  it("is a reason, and then nothing more", () => {
    expect(problem("99", "CASH", "   ")).toBe("Give a reason for the correction.");
    expect(problem("99", "CASH", "Typed wrongly")).toBeNull();
    expect(problem("990", "BANK_TRANSFER", "It was a transfer")).toBeNull();
  });
});

describe("corrections in a lead's history", () => {
  it("say what the deposit said and says, who and why, latest first", () => {
    const lines = correctionLines([
      deposit({ corrections: [correction("2026-12-28T15:00:00Z")] }),
      deposit({
        id: 2,
        corrections: [
          correction("2026-12-28T17:00:00Z", {
            oldAmount: "1250.50",
            oldMethod: "STRIPE_LINK",
            newAmount: "1250.50",
            newMethod: "BANK_TRANSFER",
            reason: "It was a transfer",
          }),
        ],
      }),
    ]);
    expect(lines).toEqual([
      {
        at: "2026-12-28T17:00:00Z",
        from: "£1,250.50 by Stripe link",
        to: "£1,250.50 by bank transfer",
        by: "Jo Lee",
        reason: "It was a transfer",
      },
      {
        at: "2026-12-28T15:00:00Z",
        from: "£990 by cash",
        to: "£99 by card machine",
        by: "Jo Lee",
        reason: "One nought too many",
      },
    ]);
    expect(correctionLines(undefined)).toEqual([]);
  });

  it("go among an earlier enquiry's changes without moving any of them", () => {
    // As the server sends them: latest first, and how it was lost at the end.
    const changes: StatusChange[] = [
      { at: "2026-12-28T14:41:00Z", toStageLabel: "Reserved / Deposit" },
      { at: "2026-12-28T14:00:00Z", toStageLabel: "New Lead" },
      { at: "2026-12-28T18:00:00Z", toStageLabel: "Lost: Too dear" },
    ];
    const order = (at: string) =>
      withCorrections(changes, [deposit({ corrections: [correction(at)] })]).map(
        (s) => s.change?.toStageLabel ?? "corrected",
      );
    expect(order("2026-12-28T15:00:00Z")).toEqual([
      "corrected",
      "Reserved / Deposit",
      "New Lead",
      "Lost: Too dear",
    ]);
    expect(order("2026-12-28T14:20:00Z")).toEqual([
      "Reserved / Deposit",
      "corrected",
      "New Lead",
      "Lost: Too dear",
    ]);
    expect(withCorrections(changes, undefined)).toHaveLength(3);
  });
});
