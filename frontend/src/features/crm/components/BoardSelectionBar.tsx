import type { BoardSelection } from "@/features/crm/boardSelection";

const count = (n: number) => `${n} ${n === 1 ? "lead" : "leads"}`;

/** What to do with the chosen leads, always in view while choosing (ADR-142). */
export default function BoardSelectionBar({
  selection,
  canShow = false,
}: {
  selection: BoardSelection;
  /** Hidden leads are listed here, so they can be put back. */
  canShow?: boolean;
}) {
  const { chosen, last, change } = selection;
  const leads = [...chosen];
  return (
    <div className="selection-bar" role="region" aria-label="Chosen leads">
      <p role="status">
        {last
          ? `${count(last.leads.length)} ${last.hidden ? "hidden from" : "back on"} the board.`
          : leads.length === 0
            ? "Choose the leads to hide from the board."
            : `${count(leads.length)} chosen`}
      </p>
      {change.isError && (
        <p className="form-error" role="alert">
          {change.error instanceof Error ? change.error.message : "Not changed."}
        </p>
      )}
      <div className="selection-bar-actions">
        {last && (
          <button
            type="button"
            className="button-secondary"
            disabled={change.isPending}
            onClick={() =>
              change.mutate({ leads: last.leads, hidden: !last.hidden })
            }
          >
            Undo
          </button>
        )}
        {canShow && (
          <button
            type="button"
            className="button-secondary"
            disabled={leads.length === 0 || change.isPending}
            onClick={() => change.mutate({ leads, hidden: false })}
          >
            Show on board
          </button>
        )}
        <button
          type="button"
          className="button-primary"
          disabled={leads.length === 0 || change.isPending}
          onClick={() => change.mutate({ leads, hidden: true })}
        >
          Hide from board
        </button>
        <button
          type="button"
          className="button-ghost"
          onClick={selection.stop}
        >
          Done
        </button>
      </div>
    </div>
  );
}
