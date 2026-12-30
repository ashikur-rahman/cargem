import { Link, useLocation } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import type { neighboursIn } from "@/features/crm/leadTrail";

/**
 * The lead before and after this one, and where this one stands (ADR-158). The list travels along, so
 * someone can work through a filtered list or a column of the board without going back to it.
 */
export default function LeadNextNav({
  at,
  hint,
  query,
}: {
  at: NonNullable<ReturnType<typeof neighboursIn>>;
  /** Which list this is, on hover. */
  hint: string;
  /** Keeps the open tab, such as "?tab=documents". */
  query: string;
}) {
  const { state } = useLocation();
  const next = (
    <>
      <span className="lw-next-word">Next lead</span>
      <span className="text-muted">
        {at.position} of {at.total}
      </span>
      <Icon name="chevron-right" size={16} />
    </>
  );
  return (
    <nav className="lw-next" aria-label="Leads in this list" title={hint}>
      {at.previous ? (
        <Link
          className="icon-button"
          aria-label="Previous lead"
          to={`/crm/leads/${at.previous}${query}`}
          state={state}
        >
          <Icon name="chevron-left" size={18} />
        </Link>
      ) : (
        <span className="icon-button is-off" aria-hidden="true">
          <Icon name="chevron-left" size={18} />
        </span>
      )}
      {at.next ? (
        <Link
          className="button-secondary"
          to={`/crm/leads/${at.next}${query}`}
          state={state}
        >
          {next}
        </Link>
      ) : (
        // The last one of the list: the same words, greyed, and not a link.
        <span className="button-secondary is-off">{next}</span>
      )}
    </nav>
  );
}
