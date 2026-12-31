import { describe, expect, it } from "vitest";
import { phoneTail, telLink, whatsAppNumber } from "./phone";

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

describe("telLink", () => {
  it("dials the number as recorded, without the spaces and brackets", () => {
    expect(telLink("+44 (0)7700 900114")).toBe("tel:+4407700900114");
    expect(telLink("020 7946 0018")).toBe("tel:02079460018");
  });
});

describe("phoneTail", () => {
  it.each([
    ["07700 900114", "7700900114"],
    ["+447700900114", "7700900114"],
    ["0044 7700 900114", "7700900114"],
    ["+44 (0)7700 900114", "7700900114"],
    ["07700", "7700"],
    ["900114", "900114"],
  ])("%s looks for %s, however the number is kept", (typed, digits) => {
    expect(phoneTail(typed)).toBe(digits);
  });

  it.each(["", "07", "AB12 CDE", "Sam", "44"])(
    "%s is not a number to look for",
    (typed) => {
      expect(phoneTail(typed)).toBeNull();
    },
  );
});
