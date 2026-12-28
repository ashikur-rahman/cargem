import { describe, expect, it } from "vitest";
import { fillForm, undoFill } from "./customerFill";

const typed = { firstName: "Al", mobile: "07700900821", email: "", city: "" };
const record = { firstName: "Alex", mobile: "+447700900821", email: "alex@example.com", city: undefined };
const contacts = ["mobile", "email"] as const;

describe("filling a form from a customer already here", () => {
  it("fills from the record, keeps the number as typed and leaves unknown fields alone", () => {
    const { form } = fillForm(typed, record, contacts);
    expect(form).toEqual({ firstName: "Alex", mobile: "07700900821", email: "alex@example.com", city: "" });
  });

  it("takes the details out again, but not what was changed by hand since", () => {
    const { form, filled } = fillForm(typed, record, contacts);
    expect(undoFill(form, filled)).toEqual(typed);
    expect(undoFill({ ...form, firstName: "Alexa" }, filled).firstName).toBe("Alexa");
  });
});
