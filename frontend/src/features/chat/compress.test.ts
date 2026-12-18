import { describe, expect, it } from "vitest";
import {
  accepted,
  formatBytes,
  targetSize,
  withExtension,
} from "@/features/chat/compress";

describe("attachment compression helpers", () => {
  it("scales the long side to 2,000 pixels and never enlarges", () => {
    expect(targetSize(4000, 3000)).toEqual({ width: 2000, height: 1500 });
    expect(targetSize(1200, 5000)).toEqual({ width: 480, height: 2000 });
    expect(targetSize(800, 600)).toEqual({ width: 800, height: 600 });
  });

  it("accepts photos and PDFs only", () => {
    expect(accepted(new File(["x"], "a.jpg", { type: "image/jpeg" }))).toBe(
      true,
    );
    expect(
      accepted(new File(["x"], "a.pdf", { type: "application/pdf" })),
    ).toBe(true);
    expect(
      accepted(new File(["x"], "a.docx", { type: "application/msword" })),
    ).toBe(false);
  });

  it("writes sizes and renames a converted photo", () => {
    expect(formatBytes(900)).toBe("900 B");
    expect(formatBytes(380 * 1024)).toBe("380 KB");
    expect(formatBytes(4.2 * 1024 * 1024)).toBe("4.2 MB");
    expect(withExtension("car.photo.png", "jpg")).toBe("car.photo.jpg");
  });
});
