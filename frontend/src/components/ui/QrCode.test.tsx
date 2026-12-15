import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import QrCode from "./QrCode";

describe("QrCode", () => {
  const uri = "otpauth://totp/Cargem:admin?secret=JBSWY3DPEHPK3PXP&issuer=Cargem";

  it("draws an accessible SVG with modules and a quiet zone", () => {
    const html = renderToStaticMarkup(<QrCode value={uri} label="QR code" />);
    expect(html).toContain('role="img"');
    expect(html).toContain('aria-label="QR code"');
    const size = Number(/viewBox="0 0 (\d+) \1"/.exec(html)?.[1]);
    // Version 4 or more for a URI this long, plus 8 modules of quiet zone.
    expect(size).toBeGreaterThanOrEqual(33 + 8);
    expect(html).toMatch(/<path d="M\d+ \d+h1v1h-1z/);
  });

  it("is deterministic for the same value", () => {
    expect(renderToStaticMarkup(<QrCode value={uri} label="x" />)).toBe(
      renderToStaticMarkup(<QrCode value={uri} label="x" />),
    );
  });
});
