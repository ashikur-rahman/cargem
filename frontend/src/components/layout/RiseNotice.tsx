import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";

/**
 * A short notice when an unread total rises while the person is elsewhere (FR-CHAT-012, ADR-161). It
 * shows once per rise, never for what is already read, and hides by itself.
 */
export default function RiseNotice({
  total,
  quiet,
  text,
  to,
  action,
}: {
  /** Undefined until it is known, so what was unread before the page opened shows no notice. */
  total: number | undefined;
  /** On the page that shows it anyway. */
  quiet: boolean;
  text: (total: number) => string;
  to: string;
  action: string;
}) {
  const previous = useRef<number | null>(null);
  const [shown, setShown] = useState(0);

  useEffect(() => {
    if (total === undefined) return;
    const before = previous.current;
    previous.current = total;
    if (before !== null && total > before && !quiet) {
      setShown(total);
      const t = window.setTimeout(() => setShown(0), 8_000);
      return () => window.clearTimeout(t);
    }
    if (total === 0) setShown(0);
    return undefined;
  }, [total, quiet]);

  if (!shown) return null;
  return (
    <div className="chat-toast" role="status">
      <span>{text(shown)}</span>
      <Link to={to} className="button-secondary" onClick={() => setShown(0)}>
        {action}
      </Link>
      <button
        type="button"
        className="button-ghost"
        aria-label="Dismiss"
        onClick={() => setShown(0)}
      >
        ×
      </button>
    </div>
  );
}
