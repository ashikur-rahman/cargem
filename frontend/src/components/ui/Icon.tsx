// Icon path data copied from Lucide (lucide-static 1.94.0), https://lucide.dev — ISC License, Copyright (c) Lucide Contributors.

type Shape =
  | { el: "path"; d: string }
  | { el: "circle"; cx: number; cy: number; r: number }
  | {
      el: "rect";
      x: number;
      y: number;
      width: number;
      height: number;
      rx: number;
    }
  | { el: "line"; x1: number; y1: number; x2: number; y2: number };

const p = (d: string): Shape => ({ el: "path", d });

const ICONS = {
  pencil: [
    p("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z"),
    p("m15 5 4 4"),
  ],
  plug: [
    p("M12 22v-5"),
    p("M9 8V2"),
    p("M15 8V2"),
    p("M18 8v5a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V8Z"),
  ],
  "layout-dashboard": [
    { el: "rect", x: 3, y: 3, width: 7, height: 9, rx: 1 },
    { el: "rect", x: 14, y: 3, width: 7, height: 5, rx: 1 },
    { el: "rect", x: 14, y: 12, width: 7, height: 9, rx: 1 },
    { el: "rect", x: 3, y: 16, width: 7, height: 5, rx: 1 },
  ],
  flame: [
    p("M12 3q1 4 4 6.5t3 5.5a1 1 0 0 1-14 0 5 5 0 0 1 1-3 1 1 0 0 0 5 0c0-2-1.5-3-1.5-5q0-2 2.5-4"),
  ],
  snowflake: [
    p("m10 20-1.25-2.5L6 18"),
    p("M10 4 8.75 6.5 6 6"),
    p("m14 20 1.25-2.5L18 18"),
    p("m14 4 1.25 2.5L18 6"),
    p("m17 21-3-6h-4"),
    p("m17 3-3 6 1.5 3"),
    p("M2 12h6.5L10 9"),
    p("m20 10-1.5 2 1.5 2"),
    p("M22 12h-6.5L14 15"),
    p("m4 10 1.5 2L4 14"),
    p("m7 21 3-6-1.5-3"),
    p("m7 3 3 6h4"),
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
  moon: [
    p("M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401"),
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
  "log-out": [
    p("m16 17 5-5-5-5"),
    p("M21 12H9"),
    p("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"),
  ],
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
  "map-pin": [
    p(
      "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0",
    ),
    { el: "circle", cx: 12, cy: 10, r: 3 },
  ],
  inbox: [
    p("M22 12h-6l-2 3h-4l-2-3H2"),
    p(
      "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11",
    ),
  ],
  phone: [
    p(
      "M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",
    ),
  ],
  copy: [
    { el: "rect", x: 8, y: 8, width: 14, height: 14, rx: 2 },
    p("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"),
  ],
  check: [p("M20 6 9 17l-5-5")],
  car: [
    p("M19 17h2c.6 0 1-.4 1-1v-3c0-.9-.7-1.7-1.5-1.9C18.7 10.6 16 10 16 10s-1.3-1.4-2.2-2.3c-.5-.4-1.1-.7-1.8-.7H5c-.6 0-1.1.4-1.4.9l-1.4 2.9A3.7 3.7 0 0 0 2 12v4c0 .6.4 1 1 1h2"),
    { el: "circle", cx: 7, cy: 17, r: 2 },
    p("M9 17h6"),
    { el: "circle", cx: 17, cy: 17, r: 2 },
  ],
  bell: [p("M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"), p("M10.3 21a1.94 1.94 0 0 0 3.4 0")],
  "chevron-down": [p("m6 9 6 6 6-6")],
  "chevron-up": [p("m18 15-6-6-6 6")],
  "chevron-right": [p("m9 18 6-6-6-6")],
  "chevron-left": [p("m15 18-6-6 6-6")],
  ellipsis: [
    { el: "circle", cx: 12, cy: 12, r: 1 },
    { el: "circle", cx: 19, cy: 12, r: 1 },
    { el: "circle", cx: 5, cy: 12, r: 1 },
  ],
  sliders: [p("M4 7h10"), p("M18 7h2"), p("M4 17h2"), p("M10 17h10"), { el: "circle", cx: 16, cy: 7, r: 2 }, { el: "circle", cx: 8, cy: 17, r: 2 }],
  plus: [p("M5 12h14"), p("M12 5v14")],
  "x-circle": [{ el: "circle", cx: 12, cy: 12, r: 10 }, p("m15 9-6 6"), p("m9 9 6 6")],
  landmark: [
    p("M10 18v-7"),
    p("M11.119 2.205a2 2 0 0 1 1.762 0l7.84 3.846A.5.5 0 0 1 20.5 7h-17a.5.5 0 0 1-.22-.949z"),
    p("M14 18v-7"),
    p("M18 18v-7"),
    p("M3 22h18"),
    p("M6 18v-7"),
  ],
  "user-check": [
    p("m16 11 2 2 4-4"),
    p("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"),
    { el: "circle", cx: 9, cy: 7, r: 4 },
  ],
  globe: [
    { el: "circle", cx: 12, cy: 12, r: 10 },
    p("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"),
    p("M2 12h20"),
  ],
  history: [p("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"), p("M3 3v5h5"), p("M12 7v5l4 2")],
  "arrow-left": [p("m12 19-7-7 7-7"), p("M19 12H5")],
  "arrow-right": [p("M5 12h14"), p("m12 5 7 7-7 7")],
  search: [p("m21 21-4.34-4.34"), { el: "circle", cx: 11, cy: 11, r: 8 }],
  sprout: [
    p(
      "M14 9.536V7a4 4 0 0 1 4-4h1.5a.5.5 0 0 1 .5.5V5a4 4 0 0 1-4 4 4 4 0 0 0-4 4c0 2 1 3 1 5a5 5 0 0 1-1 3",
    ),
    p("M4 9a5 5 0 0 1 8 4 5 5 0 0 1-8-4"),
    p("M5 21h14"),
  ],
  "message-square-text": [
    p("M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z"),
    p("M7 11h10"),
    p("M7 15h6"),
    p("M7 7h8"),
  ],
  "credit-card": [
    { el: "rect", x: 2, y: 5, width: 20, height: 14, rx: 2 },
    { el: "line", x1: 2, y1: 10, x2: 22, y2: 10 },
    p("M6 14h2"),
  ],
  link: [
    p("m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13"),
    p("m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11"),
    p("m9 15 6-6"),
  ],
  banknote: [
    { el: "rect", x: 2, y: 6, width: 20, height: 12, rx: 2 },
    { el: "circle", cx: 12, cy: 12, r: 2 },
    p("M6 12h.01M18 12h.01"),
  ],
  "message-circle": [
    p(
      "M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719",
    ),
  ],
  "badge-pound-sterling": [
    p(
      "M3.85 8.62a4 4 0 0 1 4.78-4.77 4 4 0 0 1 6.74 0 4 4 0 0 1 4.78 4.78 4 4 0 0 1 0 6.74 4 4 0 0 1-4.77 4.78 4 4 0 0 1-6.75 0 4 4 0 0 1-4.78-4.77 4 4 0 0 1 0-6.76",
    ),
    p("M8 12h4"),
    p("M10 16V9.5a2.5 2.5 0 0 1 5 0"),
    p("M8 16h7"),
  ],
  "key-round": [
    p(
      "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z",
    ),
    { el: "circle", cx: 16.5, cy: 7.5, r: 0.5 },
  ],
  trophy: [
    p("M10 14.66V17a1 1 0 0 1-1 1 2 2 0 0 0-2 2v2"),
    p("M14 14.66V17a1 1 0 0 0 1 1 2 2 0 0 1 2 2v2"),
    p("M17.916 10H19.5A2.5 2.5 0 0 0 22 7.5V5a1 1 0 0 0-1-1h-3"),
    p("M4 22h16"),
    p("M6 9a6 6 0 0 0 12 0V3a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1z"),
    p("M6.084 10H4.5A2.5 2.5 0 0 1 2 7.5V5a1 1 0 0 1 1-1h3"),
  ],
  "circle-dot": [
    { el: "circle", cx: 12, cy: 12, r: 1 },
    { el: "circle", cx: 12, cy: 12, r: 10 },
  ],
  user: [
    p("M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"),
    { el: "circle", cx: 12, cy: 7, r: 4 },
  ],
  "file-text": [
    p(
      "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
    ),
    p("M14 2v5a1 1 0 0 0 1 1h5"),
    p("M10 9H8"),
    p("M16 13H8"),
    p("M16 17H8"),
  ],
  paperclip: [
    p(
      "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551",
    ),
  ],
  x: [p("M18 6 6 18"), p("m6 6 12 12")],
  "user-minus": [
    p("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"),
    { el: "circle", cx: 9, cy: 7, r: 4 },
    { el: "line", x1: 22, y1: 11, x2: 16, y2: 11 },
  ],
  sparkles: [
    p(
      "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z",
    ),
    p("M20 2v4"),
    p("M22 4h-4"),
    { el: "circle", cx: 4, cy: 20, r: 2 },
  ],
  send: [
    p(
      "M14.536 21.686a.5.5 0 0 0 .937-.024l6.5-19a.496.496 0 0 0-.635-.635l-19 6.5a.5.5 0 0 0-.024.937l7.93 3.18a2 2 0 0 1 1.112 1.11z",
    ),
    p("m21.854 2.147-10.94 10.939"),
  ],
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
            return (
              <rect
                key={i}
                x={s.x}
                y={s.y}
                width={s.width}
                height={s.height}
                rx={s.rx}
              />
            );
          case "line":
            return <line key={i} x1={s.x1} y1={s.y1} x2={s.x2} y2={s.y2} />;
        }
      })}
    </svg>
  );
}
