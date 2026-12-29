import { type ReactNode, useEffect, useId, useRef, useState } from "react";
import Icon from "@/components/ui/Icon";

/** Moves a panel left when it would stick out of the window, as beside the edge of a tablet. */
function keepInside(panel: HTMLDivElement | null) {
  if (!panel) return;
  const out = panel.getBoundingClientRect().right - document.documentElement.clientWidth;
  if (out > 0) panel.style.marginLeft = `${-out - 8}px`;
}

/**
 * A pill that says a value and opens a small panel to change it (ADR-158), such as a lead's stage or
 * salesperson. Escape, or a press outside, closes the panel.
 * On a phone the panel is a sheet at the foot of the screen (phone.css). {@code children} receives a
 * function that closes it.
 */
export default function PillMenu({
  title,
  className = "",
  pill,
  children,
}: {
  /** What the panel is for, read out with it and shown on the phone's sheet. */
  title: string;
  className?: string;
  /** What the pill says; it is the button's name. */
  pill: ReactNode;
  children: (close: () => void) => ReactNode;
}) {
  const [open, setOpen] = useState(false);
  const panelId = useId();
  const box = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  // The button that was pressed goes away with the panel, so focus goes back to the pill; a dialog
  // that opens next gives it back to the pill too.
  const close = () => {
    setOpen(false);
    button.current?.focus();
  };

  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (!box.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      setOpen(false);
      button.current?.focus();
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  return (
    <div className="pill-menu" ref={box}>
      <button
        ref={button}
        type="button"
        className={`pill ${className}`.trim()}
        aria-expanded={open}
        aria-controls={open ? panelId : undefined}
        onClick={() => setOpen((o) => !o)}
      >
        {pill}
        <Icon name="chevron-down" size={14} className="pill-chevron" />
      </button>
      {open && (
        <>
          {/* Seen on a phone only; a press on it closes the sheet, as the X of a dialog would. */}
          <div className="pill-backdrop" aria-hidden="true" onMouseDown={() => setOpen(false)} />
          <div
            id={panelId}
            ref={keepInside}
            className="pill-panel"
            role="group"
            aria-label={title}
          >
            <p className="pill-panel-title">{title}</p>
            {children(close)}
          </div>
        </>
      )}
    </div>
  );
}
