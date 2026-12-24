import { describe, expect, it } from "vitest";
import { whatsAppNumber } from "./phone";

describe("whatsAppNumber", () => {
  it.each([
    ["+44 7700 900114", "447700900114"],
    ["07700 900114", "447700900114"],
    ["0044 7700 900114", "447700900114"],
    ["+353 85 012 3456", "353850123456"],
  ])("%s becomes %s", (phone, digits) => {
    expect(whatsAppNumber(phone)).toBe(digits);
  });
});
