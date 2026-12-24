import { type ReactNode, useId, useState } from "react";
import Icon from "@/components/ui/Icon";
import { useNarrow } from "@/lib/useNarrow";

/**
 * Filters that a computer shows in full and a phone keeps behind one Filters button (ADR-141), so
 * the list itself starts near the top of the screen. The button says how many are in use.
 */
export default function PhoneFilters({
  active,
  children,
}: {
  /** How many filters are in use now. */
  active: number;
  children: ReactNode;
}) {
  const narrow = useNarrow();
  const [open, setOpen] = useState(false);
  const id = useId();
  if (!narrow) return <>{children}</>;
  return (
    <>
      <button
        type="button"
        className="button-secondary filters-toggle"
        aria-expanded={open}
        aria-controls={id}
        onClick={() => setOpen((o) => !o)}
      >
        <Icon name="sliders" size={18} />
        {active > 0 ? `Filters (${active})` : "Filters"}
      </button>
      {open && (
        <div id={id} className="filters-panel">
          {children}
        </div>
      )}
    </>
  );
}
