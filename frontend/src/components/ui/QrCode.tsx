import qrcode from "qrcode-generator";
import { useMemo } from "react";

/**
 * A QR code drawn as SVG squares from the text it encodes (here the authenticator's otpauth URI),
 * entirely in the browser: the secret is never sent to an image service. Error correction M, size
 * chosen by the library. No innerHTML, no data URL.
 */
export default function QrCode({ value, label }: { value: string; label: string }) {
  const { size, path } = useMemo(() => {
    const qr = qrcode(0, "M");
    qr.addData(value);
    qr.make();
    const count = qr.getModuleCount();
    let d = "";
    for (let row = 0; row < count; row++) {
      for (let col = 0; col < count; col++) {
        if (qr.isDark(row, col)) d += `M${col + 4} ${row + 4}h1v1h-1z`;
      }
    }
    // Four modules of quiet zone on every side, as the standard requires.
    return { size: count + 8, path: d };
  }, [value]);

  return (
    <svg
      className="qr-code"
      role="img"
      aria-label={label}
      viewBox={`0 0 ${size} ${size}`}
      shapeRendering="crispEdges"
    >
      <rect width={size} height={size} fill="var(--qr-light)" />
      <path d={path} fill="var(--qr-dark)" />
    </svg>
  );
}
