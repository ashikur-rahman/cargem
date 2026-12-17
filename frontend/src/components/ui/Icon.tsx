// Icon path data copied from Lucide (lucide-static 1.94.0), https://lucide.dev — ISC License, Copyright (c) Lucide Contributors.

type Shape =
  | { el: "path"; d: string }
  | { el: "circle"; cx: number; cy: number; r: number }
  | { el: "rect"; x: number; y: number; width: number; height: number; rx: number }
  | { el: "line"; x1: number; y1: number; x2: number; y2: number };

const p = (d: string): Shape => ({ el: "path", d });

const ICONS = {
  "layout-dashboard": [
    { el: "rect", x: 3, y: 3, width: 7, height: 9, rx: 1 },
    { el: "rect", x: 14, y: 3, width: 7, height: 5, rx: 1 },
    { el: "rect", x: 14, y: 12, width: 7, height: 9, rx: 1 },
    { el: "rect", x: 3, y: 16, width: 7, height: 5, rx: 1 },
  ],
  sun: [
    { el: "circle", cx: 12, cy: 12, r: 4 },
    p("M12 2v2"),
    p("M12 20v2"),
    p("m4.93 4.93 1.41 1.41"),
    p("m17.66 17.66 1.41 1.41"),
    p("M2 12h2"),
    p("M20 12h2"),
    p("m6.34 17.66-1.41 1.41"),
    p("m19.07 4.93-1.41 1.41"),
  ],
  workflow: [
    { el: "rect", x: 3, y: 3, width: 8, height: 8, rx: 2 },
    p("M7 11v4a2 2 0 0 0 2 2h4"),
    { el: "rect", x: 13, y: 13, width: 8, height: 8, rx: 2 },
  ],
  "chart-no-axes-combined": [
    p("M12 16v5"),
    p("M16 14.639V21"),
    p("M20 10.656V21"),
    p("m22 3-8.646 8.646a.5.5 0 0 1-.708 0L9.354 8.354a.5.5 0 0 0-.707 0L2 15"),
    p("M4 18.463V21"),
    p("M8 14.656V21"),
  ],
  shuffle: [
    p("m18 14 4 4-4 4"),
    p("m18 2 4 4-4 4"),
    p("M2 18h1.973a4 4 0 0 0 3.3-1.7l5.454-8.6a4 4 0 0 1 3.3-1.7H22"),
    p("M2 6h1.972a4 4 0 0 1 3.6 2.2"),
    p("M22 18h-6.041a4 4 0 0 1-3.3-1.8l-.359-.45"),
  ],
  "user-plus": [
    p("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"),
    { el: "circle", cx: 9, cy: 7, r: 4 },
    { el: "line", x1: 19, x2: 19, y1: 8, y2: 14 },
    { el: "line", x1: 22, x2: 16, y1: 11, y2: 11 },
  ],
  "users-round": [
    p("M18 21a8 8 0 0 0-16 0"),
    { el: "circle", cx: 10, cy: 8, r: 5 },
    p("M22 20c0-3.37-2-6.5-4-8a5 5 0 0 0-.45-8.3"),
  ],
  "calendar-x": [
    p("M8 2v3"),
    p("M16 2v3"),
    { el: "rect", x: 3, y: 3, width: 18, height: 18, rx: 2 },
    p("M3 9h18"),
    p("m14 13-4 4"),
    p("m10 13 4 4"),
  ],
  mail: [
    p("m22 7-8.991 5.727a2 2 0 0 1-2.009 0L2 7"),
    { el: "rect", x: 2, y: 4, width: 20, height: 16, rx: 2 },
  ],
  users: [
    p("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"),
    p("M16 3.128a4 4 0 0 1 0 7.744"),
    p("M22 21v-2a4 4 0 0 0-3-3.87"),
    { el: "circle", cx: 9, cy: 7, r: 4 },
  ],
  shield: [
    p(
      "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
    ),
  ],
  settings: [
    p(
      "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
    ),
    { el: "circle", cx: 12, cy: 12, r: 3 },
  ],
  "panel-left-close": [
    { el: "rect", x: 3, y: 3, width: 18, height: 18, rx: 2 },
    p("M9 3v18"),
    p("m16 15-3-3 3-3"),
  ],
  "panel-left-open": [
    { el: "rect", x: 3, y: 3, width: 18, height: 18, rx: 2 },
    p("M9 3v18"),
    p("m14 9 3 3-3 3"),
  ],
  "log-out": [p("m16 17 5-5-5-5"), p("M21 12H9"), p("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4")],
  "calendar-check": [
    p("M8 2v3"),
    p("M16 2v3"),
    { el: "rect", x: 3, y: 3, width: 18, height: 18, rx: 2 },
    p("M3 9h18"),
    p("m9 15 2 2 4-4"),
  ],
  clock: [{ el: "circle", cx: 12, cy: 12, r: 10 }, p("M12 6v6l4 2")],
  "alarm-clock": [
    { el: "circle", cx: 12, cy: 13, r: 8 },
    p("M12 9v4l2 2"),
    p("M5 3 2 6"),
    p("m22 6-3-3"),
    p("M6.38 18.7 4 21"),
    p("M17.64 18.67 20 21"),
  ],
  user: [p("M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"), { el: "circle", cx: 12, cy: 7, r: 4 }],
} satisfies Record<string, Shape[]>;

export type IconName = keyof typeof ICONS;

interface IconProps {
  name: IconName;
  /** Rendered width and height in px. The skill's default is 18 (14 inside chips). */
  size?: number;
  className?: string;
}

/**
 * A Lucide line icon as inline SVG: 24 viewBox, 1.75 stroke, currentColor. Always decorative — the
 * control it sits in carries the accessible name.
 */
export default function Icon({ name, size = 18, className }: IconProps) {
  const shapes: Shape[] = ICONS[name];
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.75}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      className={className ? `icon ${className}` : "icon"}
    >
      {shapes.map((s, i) => {
        switch (s.el) {
          case "path":
            return <path key={i} d={s.d} />;
          case "circle":
            return <circle key={i} cx={s.cx} cy={s.cy} r={s.r} />;
          case "rect":
            return <rect key={i} x={s.x} y={s.y} width={s.width} height={s.height} rx={s.rx} />;
          case "line":
            return <line key={i} x1={s.x1} y1={s.y1} x2={s.x2} y2={s.y2} />;
        }
      })}
    </svg>
  );
}
