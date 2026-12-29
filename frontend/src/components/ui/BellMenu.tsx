import { type ReactNode, useEffect, useRef, useState } from "react";
import Icon, { type IconName } from "@/components/ui/Icon";

/** In a column that scrolls, as on a lead, the panel can open below what is in sight. */
function reveal(panel: HTMLDivElement | null) {
  panel?.scrollIntoView({ block: "nearest" });
}

/**
 * A bell with an unread count that opens a panel underneath (client 22 Dec): used for reminders
 * beside the user's name and for warnings beside My day. Escape or a click outside closes the
 * panel and gives focus back to the bell. {@code children} receives a function that closes it.
 */
export default function BellMenu({
  id,
  title,
  unread,
  align = "right",
  actions,
  icon = "bell",
  countLabel,
  children,
}: {
  id: string;
  title: string;
  unread: number;
  /** Which edge of the bell the panel lines up with. */
  align?: "left" | "right";
  /** Buttons beside the panel title, such as Mark all as read. */
  actions?: ReactNode;
  /** The button's icon; a bell unless given. */
  icon?: IconName;
  /** How the count is read out, when it is not an unread count (e.g. "11 other open leads"). */
  countLabel?: string;
  children: (close: () => void) => ReactNode;
}) {
  const [open, setOpen] = useState(false);
  const box = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (box.current && !box.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
        button.current?.focus();
      }
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  return (
    <div className="notify" ref={box}>
      <button
        ref={button}
        type="button"
        className="button-ghost notify-bell"
        aria-expanded={open}
        aria-controls={id}
        aria-label={
          unread > 0 ? `${title}, ${countLabel ?? `${unread} unread`}` : title
        }
        onClick={() => setOpen((o) => !o)}
      >
        <Icon name={icon} size={18} />
        {unread > 0 && (
          <span className="notify-count" aria-hidden="true">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>
      {open && (
        <div
          id={id}
          ref={reveal}
          className={`notify-panel is-${align}`}
          role="region"
          aria-label={title}
        >
          <div className="notify-head">
            <h2>{title}</h2>
            {actions}
          </div>
          {children(() => setOpen(false))}
        </div>
      )}
    </div>
  );
}
