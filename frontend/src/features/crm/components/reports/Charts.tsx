import { axisTicks } from "@/features/crm/print";

export type BarRow = { key: string; label: string; value: number; colour?: string | undefined };

/**
 * A horizontal bar chart drawn in HTML, so it prints sharply and every bar is a real button: the
 * value is written beside each bar and the bar opens the leads behind it.
 */
export function BarChart({
  rows,
  axisLabel,
  unit,
  onSelect,
}: {
  rows: BarRow[];
  axisLabel: string;
  unit: string;
  onSelect?: ((row: BarRow) => void) | undefined;
}) {
  const ticks = axisTicks(Math.max(0, ...rows.map((r) => r.value)));
  const top = ticks[ticks.length - 1] ?? 1;
  return (
    <figure className="bar-chart">
      <ul className="bar-rows">
        {rows.map((r) => {
          const tip = `${r.label}: ${r.value} ${unit}`;
          const fill = (
            <span
              className="bar-fill"
              style={{ width: `${(r.value / top) * 100}%`, background: r.colour ?? "var(--c2)" }}
            />
          );
          return (
            <li key={r.key} className="bar-row">
              <span className="bar-label">{r.label}</span>
              {onSelect ? (
                <button type="button" className="bar-track" title={tip} aria-label={`${tip}. Show the leads`} onClick={() => onSelect(r)}>
                  {fill}
                </button>
              ) : (
                <span className="bar-track" title={tip}>
                  {fill}
                </span>
              )}
              <span className="bar-value">{r.value}</span>
            </li>
          );
        })}
      </ul>
      <div className="bar-axis" aria-hidden="true">
        <span />
        <span className="bar-ticks">
          {ticks.map((t) => (
            <span key={t} style={{ left: `${(t / top) * 100}%` }}>
              {t}
            </span>
          ))}
        </span>
        <span />
      </div>
      <figcaption className="chart-axis-label">{axisLabel}</figcaption>
    </figure>
  );
}

export type Slice = { key: string; label: string; value: number; percent?: string | undefined; colour: string };

/**
 * A donut with its legend. The legend is the accessible part: each entry is a button with the
 * count and the share, and the ring repeats the same figures in its tooltips.
 */
export function Donut({
  slices,
  total,
  centreLabel,
  ariaLabel,
  onSelect,
}: {
  slices: Slice[];
  total: number;
  centreLabel: string;
  ariaLabel: string;
  onSelect?: ((slice: Slice) => void) | undefined;
}) {
  let offset = 0;
  return (
    <div className="donut">
      <svg viewBox="0 0 200 200" className="donut-svg" role="img" aria-label={ariaLabel}>
        <circle cx="100" cy="100" r="70" className="donut-track" />
        {total > 0 &&
          slices
            .filter((s) => s.value > 0)
            .map((s) => {
              const share = (s.value / total) * 100;
              const circle = (
                <circle
                  key={s.key}
                  cx="100"
                  cy="100"
                  r="70"
                  pathLength={100}
                  className={onSelect ? "donut-slice donut-slice-link" : "donut-slice"}
                  style={{ stroke: s.colour }}
                  strokeDasharray={`${share} ${100 - share}`}
                  strokeDashoffset={-offset}
                  transform="rotate(-90 100 100)"
                  onClick={onSelect ? () => onSelect(s) : undefined}
                >
                  <title>{`${s.label}: ${s.value} (${s.percent ?? "0"}%)`}</title>
                </circle>
              );
              offset += share;
              return circle;
            })}
        <text x="100" y="98" textAnchor="middle" className="donut-total">
          {total}
        </text>
        <text x="100" y="122" textAnchor="middle" className="donut-caption">
          {centreLabel}
        </text>
      </svg>
      <ul className="chart-legend">
        {slices.map((s) => {
          const content = (
            <>
              <span className="legend-swatch" style={{ background: s.colour }} aria-hidden="true" />
              <span className="legend-label">{s.label}</span>
              <strong className="legend-count">{s.value}</strong>
              <span className="legend-percent">{s.percent !== undefined ? `${s.percent}%` : "–"}</span>
            </>
          );
          return (
            <li key={s.key}>
              {onSelect ? (
                <button type="button" className="legend-item" onClick={() => onSelect(s)} aria-label={`${s.label}: ${s.value}. Show the leads`}>
                  {content}
                </button>
              ) : (
                <span className="legend-item">{content}</span>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}
