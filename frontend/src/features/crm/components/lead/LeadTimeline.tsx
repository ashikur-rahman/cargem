import { useEffect, useLayoutEffect, useRef } from "react";
import Icon from "@/components/ui/Icon";
import TimelineList from "@/features/crm/components/lead/TimelineList";
import type { TimelineEntry } from "@/features/crm/leadTimeline";
import type { MessageItem } from "@/features/crm/types";

/** This close to the end counts as reading the newest. */
const NEAR_END_PX = 60;

/**
 * The Timeline tab (ADR-158): everything on the lead in one order. On a desk it reads like a chat,
 * oldest on top and opened at the newest; on a phone or a tablet, where the page itself scrolls, the
 * newest comes first. "Messages" leaves only what was written, as the Communication card did.
 */
export default function LeadTimeline({
  entries,
  messageCount,
  historyCount,
  onlyMessages,
  onOnlyMessages,
  newestFirst,
  active,
  loading,
  gaps,
  onHistory,
  onReply,
}: {
  /** Oldest first. */
  entries: TimelineEntry[];
  messageCount: number;
  historyCount: number;
  onlyMessages: boolean;
  onOnlyMessages: (only: boolean) => void;
  newestFirst: boolean;
  /** Whether the tab is open. */
  active: boolean;
  loading: boolean;
  /** What could not be read. It is said, because a gap would look as if nothing had happened. */
  gaps: { what: string; retry: () => void }[];
  onHistory: () => void;
  onReply?: ((message: MessageItem) => void) | undefined;
}) {
  const top = useRef<HTMLDivElement>(null);
  const place = useRef({ atEnd: true, top: 0 });
  const shown = onlyMessages ? entries.filter((e) => e.message) : entries;
  const ordered = newestFirst ? [...shown].reverse() : shown;

  // The panel around it is what scrolls.
  const scroller = () => top.current?.closest<HTMLElement>("[role=tabpanel]");

  useEffect(() => {
    const el = scroller();
    if (!el || newestFirst) return;
    const onScroll = () => {
      // Hiding the panel resets it; that is not someone scrolling.
      if (el.clientHeight === 0) return;
      place.current = {
        atEnd: el.scrollHeight - el.scrollTop - el.clientHeight < NEAR_END_PX,
        top: el.scrollTop,
      };
    };
    el.addEventListener("scroll", onScroll, { passive: true });
    return () => el.removeEventListener("scroll", onScroll);
  }, [newestFirst]);

  // At the newest when it opens and when something is added, unless someone is reading further up.
  useLayoutEffect(() => {
    const el = scroller();
    if (!el || newestFirst || !active) return;
    el.scrollTop = place.current.atEnd ? el.scrollHeight : place.current.top;
  }, [active, newestFirst, ordered.length, onlyMessages]);

  const filter = (only: boolean, label: string, count: number) => (
    <button
      type="button"
      className={`view-switch-item${onlyMessages === only ? " active" : ""}`}
      aria-pressed={onlyMessages === only}
      onClick={() => {
        place.current = { atEnd: true, top: 0 };
        onOnlyMessages(only);
      }}
    >
      {label} <span className="ltl-count">{count}</span>
    </button>
  );

  return (
    <>
      <div className="ltl-tools" ref={top}>
        <div className="view-switch" role="group" aria-label="Show on the timeline">
          {filter(false, "Everything", entries.length)}
          {filter(true, "Messages", messageCount)}
        </div>
        <button
          type="button"
          className="button-ghost ltl-history"
          title="Stage moves, assignments, finance and corrections, day by day"
          onClick={onHistory}
        >
          <Icon name="history" size={16} />
          <span className="ltl-history-word">
            <span className="visually-hidden">Show </span>History
          </span>
          <span className="ltl-count">{historyCount}</span>
        </button>
      </div>
      {gaps.map((g) => (
        <p key={g.what} className="form-error" role="alert">
          Could not load {g.what}.{" "}
          <button type="button" className="button-ghost" onClick={g.retry}>
            Try again
          </button>
        </p>
      ))}
      {loading ? (
        <p className="text-subtle ltl-empty">Loading the timeline…</p>
      ) : ordered.length === 0 ? (
        <p className="text-subtle ltl-empty">
          {onlyMessages ? "No messages yet." : "Nothing has happened on this lead yet."}
        </p>
      ) : (
        <TimelineList
          entries={ordered}
          label={`Timeline, ${newestFirst ? "newest" : "oldest"} first`}
          onReply={onReply}
        />
      )}
    </>
  );
}
