import Icon from "@/components/ui/Icon";
import { PALETTES, setTheme, useTheme } from "@/lib/theme";

/**
 * Colour scheme and dark mode (ADR-147): four swatches and a switch. It sits in the top bar on a
 * computer and on the More page on a phone. The change is immediate and kept in this browser.
 */
export default function ThemeControl() {
  const { palette, mode } = useTheme();
  const dark = mode === "dark";
  return (
    <div className="theme-control">
      <fieldset className="theme-swatches">
        <legend className="visually-hidden">Colour scheme</legend>
        <span className="theme-label" aria-hidden="true">
          Theme
        </span>
        {PALETTES.map((p) => (
          <label key={p.id} className={`theme-swatch is-${p.id}`} title={p.label}>
            <input
              type="radio"
              name="palette"
              value={p.id}
              checked={palette === p.id}
              onChange={() => setTheme({ palette: p.id })}
            />
            <span className="visually-hidden">{p.label}</span>
          </label>
        ))}
      </fieldset>
      <button
        type="button"
        role="switch"
        className="theme-mode"
        aria-checked={dark}
        aria-label="Dark mode"
        title={dark ? "Switch to light" : "Switch to dark"}
        onClick={() => setTheme({ mode: dark ? "light" : "dark" })}
      >
        <span className="theme-mode-knob">
          <Icon name={dark ? "moon" : "sun"} size={16} />
        </span>
      </button>
    </div>
  );
}
