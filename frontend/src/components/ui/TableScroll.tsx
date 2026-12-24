import type { ReactNode } from "react";

/**
 * A wide table that scrolls inside its card on a small screen. It takes keyboard focus, so someone
 * without a touch screen or mouse can scroll it even when no cell holds a link or button.
 */
export default function TableScroll({ label, children }: { label: string; children: ReactNode }) {
  return (
    // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex -- a scrolling area must be focusable (WCAG 2.1.1)
    <div className="table-wrap" role="group" aria-label={label} tabIndex={0}>
      {children}
    </div>
  );
}
