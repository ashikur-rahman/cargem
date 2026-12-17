import { useEffect, useRef } from "react";
import type { Point, Strokes } from "./customerDocuments";

/** The signature box, in points; the server checks every point against it (ADR-123). */
export const PAD_WIDTH = 600;
export const PAD_HEIGHT = 200;

/**
 * A box the customer signs in with a finger, pen or mouse. It records pen strokes, not an image,
 * so the same signature is redrawn exactly on the lead, the profile and the printed copy.
 */
export function SignaturePad({
  strokes,
  onChange,
  labelledBy,
}: {
  strokes: Strokes;
  onChange: (next: Strokes) => void;
  labelledBy: string;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const drawing = useRef(false);
  const current = useRef<Strokes>(strokes);
  current.current = strokes;

  useEffect(() => {
    const c = canvas.current;
    const ctx = c?.getContext("2d");
    if (!c || !ctx) return;
    ctx.clearRect(0, 0, PAD_WIDTH, PAD_HEIGHT);
    ctx.lineWidth = 2.5;
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    ctx.strokeStyle = getComputedStyle(c).color;
    for (const stroke of strokes) {
      ctx.beginPath();
      stroke.forEach(([x, y], i) =>
        i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y),
      );
      const only = stroke.length === 1 ? stroke[0] : undefined;
      if (only) ctx.lineTo(only[0] + 0.5, only[1]);
      ctx.stroke();
    }
  }, [strokes]);

  function point(e: React.PointerEvent<HTMLCanvasElement>): Point {
    const box = e.currentTarget.getBoundingClientRect();
    const x = ((e.clientX - box.left) / box.width) * PAD_WIDTH;
    const y = ((e.clientY - box.top) / box.height) * PAD_HEIGHT;
    return [
      Math.round(Math.min(PAD_WIDTH, Math.max(0, x))),
      Math.round(Math.min(PAD_HEIGHT, Math.max(0, y))),
    ];
  }

  return (
    <canvas
      ref={canvas}
      className="cd-sign-pad"
      width={PAD_WIDTH}
      height={PAD_HEIGHT}
      role="img"
      aria-labelledby={labelledBy}
      onPointerDown={(e) => {
        e.preventDefault();
        e.currentTarget.setPointerCapture(e.pointerId);
        drawing.current = true;
        onChange([...current.current, [point(e)]]);
      }}
      onPointerMove={(e) => {
        if (!drawing.current) return;
        const all = current.current;
        const last = all[all.length - 1];
        if (!last) return;
        const p = point(e);
        const prev = last[last.length - 1];
        if (prev && prev[0] === p[0] && prev[1] === p[1]) return;
        onChange([...all.slice(0, -1), [...last, p]]);
      }}
      onPointerUp={() => (drawing.current = false)}
      onPointerCancel={() => (drawing.current = false)}
    />
  );
}

/** A stored signature redrawn from its strokes; plain SVG elements, never injected markup. */
export function SignatureImage({
  strokes,
  name,
}: {
  strokes: Strokes;
  name?: string | undefined;
}) {
  return (
    <svg
      className="cd-sign-image"
      viewBox={`0 0 ${PAD_WIDTH} ${PAD_HEIGHT}`}
      role="img"
      aria-label={name ? `Signature of ${name}` : "Signature"}
    >
      {strokes.map((stroke, i) => (
        <polyline
          key={i}
          points={(stroke.length === 1 ? [...stroke, ...stroke] : stroke)
            .map(([x, y]) => `${x},${y}`)
            .join(" ")}
        />
      ))}
    </svg>
  );
}
