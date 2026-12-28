import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type DragEvent, type ReactNode, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import LeadCounts from "@/features/crm/components/LeadCounts";
import ReceivedFilter from "@/features/crm/components/ReceivedFilter";
import LeadViewSwitch from "@/features/crm/components/LeadViewSwitch";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import MarkLostDialog from "@/features/crm/components/MarkLostDialog";
import MoveStageDialog from "@/features/crm/components/MoveStageDialog";
import StageTargetsDialog from "@/features/crm/components/StageTargetsDialog";
import PhoneFilters from "@/components/ui/PhoneFilters";
import BoardSelectionBar from "@/features/crm/components/BoardSelectionBar";
import { useBoardSelection } from "@/features/crm/boardSelection";
import { useNarrow } from "@/lib/useNarrow";
import type { BoardColumn, LeadCard } from "@/features/crm/types";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { useStepLimit } from "@/lib/useStepLimit";
import { useCan, P } from "@/lib/permissions";
import Icon from "@/components/ui/Icon";
import { stageIcon } from "@/features/crm/stageIcons";
import {
  formatShort,
  londonDay,
  receivedRange,
  relativeDays,
} from "@/lib/format";
import { DocMarkers } from "@/features/documents/BoardDocMarkers";
import { ReservationMarkers } from "@/features/crm/components/ReservationMarkers";
import {
  useBoardMarkers,
  type BoardMarker,
} from "@/features/documents/useBoardMarkers";
import "@/styles/documents.css";
import CopyButton from "@/components/ui/CopyButton";
import { confirmMove } from "@/features/crm/confirmMove";

/**
 * Board sort orders. Longest in stage is the default (client 24 Dec, 10:47): the leads that have
 * waited longest come first. The board API returns newest first.
 */
const SORTS = {
  stage: "Longest in stage",
  newest: "Newest first",
  oldest: "Oldest first",
  followup: "Next follow-up",
  name: "Name A to Z",
} as const;
type SortKey = keyof typeof SORTS;

function isSortKey(v: string | null): v is SortKey {
  return v != null && v in SORTS;
}

/** Cards a column draws at first and adds each time its end scrolls into view (client 24 Dec). */
const CARDS_PER_STEP = 30;

function sortCards(
  cards: LeadCard[],
  sort: SortKey,
  placed?: string[],
): LeadCard[] {
  return placeCards(sortedBy(cards, sort), placed);
}

/** Cards the user dropped by hand keep that order; any others follow in the sort's order. */
function placeCards(cards: LeadCard[], placed?: string[]): LeadCard[] {
  if (!placed?.length) return cards;
  const rank = new Map(placed.map((id, i) => [id, i]));
  return [...cards].sort(
    (a, b) =>
      (rank.get(a.publicId) ?? Infinity) - (rank.get(b.publicId) ?? Infinity),
  );
}

function sortedBy(cards: LeadCard[], sort: SortKey): LeadCard[] {
  const by = [...cards];
  if (sort === "oldest") by.reverse();
  if (sort === "stage")
    by.sort(
      (a, b) =>
        b.daysInStage - a.daysInStage || a.createdAt.localeCompare(b.createdAt),
    );
  if (sort === "name")
    by.sort((a, b) =>
      a.customerName.localeCompare(b.customerName, "en-GB", {
        sensitivity: "base",
      }),
    );
  if (sort === "followup")
    by.sort((a, b) => {
      const x = a.nextFollowUpAt ? Date.parse(a.nextFollowUpAt) : Infinity;
      const y = b.nextFollowUpAt ? Date.parse(b.nextFollowUpAt) : Infinity;
      return x - y;
    });
  return by;
}

/** Name, phone or registration, ignoring case and spaces. */
function matches(card: LeadCard, q: string): boolean {
  if (!q) return true;
  const needle = q.toLowerCase().replace(/\s+/g, "");
  return [card.customerName, card.customerPhone, card.vehicleRegistration]
    .filter(Boolean)
    .some((v) => v!.toLowerCase().replace(/\s+/g, "").includes(needle));
}

/**
 * The lead board (EP-LBC-001, UI_UX §11.1 `/crm/leads/board`): leads in stage columns, newest
 * first and without a limit; won leads stay in the Won column until they are hidden (EP-LBC-008), one
 * at a time from the lead or several with "Select leads" (ADR-142). Clicking anywhere
 * on a card opens the lead. An open card moves by its "Move to" list or by dragging it to another
 * column; both call the same stage command (EP-LBC-004), and the server decides.
 */
export default function LeadBoardPage() {
  const queryClient = useQueryClient();
  const canCreate = useCan(P.crmViewLead);
  const canMove = useCan(P.crmMoveLead);
  const canAssign = useCan(P.crmAssignLead);
  const canConfigure = useCan(P.crmConfigure);
  const [editingTargets, setEditingTargets] = useState(false);
  const [dragging, setDragging] = useState<string | null>(null);
  const [dropTarget, setDropTarget] = useState<string | null>(null);
  const [losing, setLosing] = useState<LeadCard | null>(null);
  const [movingLead, setMovingLead] = useState<LeadCard | null>(null);
  const narrow = useNarrow();
  const selection = useBoardSelection();
  // Search, filters and sort live in the URL (AGENTS.md §7), and only narrow what the board shows.
  const [params, setParams] = useSearchParams();
  const q = params.get("q") ?? "";
  const source = params.get("source") ?? "";
  const owner = params.get("owner") ?? "";
  const sortParam = params.get("sort");
  // When the lead arrived: a quick choice, one date or a range (client 21 Dec).
  const received = params.get("received") ?? "";
  const fromDay = params.get("from") ?? "";
  const toDay = params.get("to") ?? "";
  const [firstDay, lastDay] = receivedRange(received, fromDay, toDay);
  const sort: SortKey = isSortKey(sortParam) ? sortParam : "stage";
  // Where the user dropped cards, per stage (client 24 Dec, 10:47): a dragged card stays where it
  // was put, in this view only; the next load sorts again.
  const [placed, setPlaced] = useState<Record<string, string[]>>({});
  const [dropAt, setDropAt] = useState<{ code: string; index: number } | null>(
    null,
  );
  // A stage's own sort, when chosen in its column (client 24 Dec); otherwise the board's.
  const sortOf = (code: string): SortKey => {
    const own = params.get(`sort.${code}`);
    return isSortKey(own) ? own : sort;
  };
  function setParam(key: string, value: string) {
    // A new sort replaces the hand-placed order of the stages it covers.
    if (key === "sort") setPlaced({});
    else if (key.startsWith("sort."))
      setPlaced(({ [key.slice(5)]: _gone, ...rest }) => rest);
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  const board = useQuery({
    // The same key as Leads and the dashboard, so moving between them reuses one load (client 24 Dec).
    queryKey: ["crm", "board", false],
    queryFn: () => crmApi.board(),
  });
  // IDD and finance markers for every card, in one request (EP-DOC-031).
  const markers = useBoardMarkers(
    useMemo(
      () =>
        (board.data?.columns ?? []).flatMap((c) =>
          c.leads.map((l) => l.publicId),
        ),
      [board.data],
    ),
  );
  const move = useMutation({
    mutationFn: ({ lead, stage }: { lead: string; stage: string }) =>
      crmApi.moveStage(lead, stage),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  const columns = useMemo(() => board.data?.columns ?? [], [board.data]);
  const allCards = useMemo(() => columns.flatMap((c) => c.leads), [columns]);
  const sources = useMemo(
    () => [...new Set(allCards.map((c) => c.sourceCode))].sort(),
    [allCards],
  );
  const owners = useMemo(
    () =>
      [
        ...new Set(
          allCards
            .map((c) => c.assignedUserName)
            .filter((n): n is string => !!n),
        ),
      ].sort(),
    [allCards],
  );
  const filtering = !!(q || source || owner || firstDay || lastDay);
  const inDays = (l: LeadCard, [a, z]: [string | null, string | null]) => {
    const day = londonDay(l.createdAt);
    return (!a || day >= a) && (!z || day <= z);
  };
  const countFor = (choice: string) =>
    allCards.filter((l) => inDays(l, receivedRange(choice, fromDay, toDay)))
      .length;
  const shown = useMemo(
    () =>
      columns.map((c) => ({
        ...c,
        leads: sortCards(
          c.leads.filter(
            (l) =>
              matches(l, q) &&
              inDays(l, [firstDay, lastDay]) &&
              (!source || l.sourceCode === source) &&
              (!owner ||
                (owner === "-"
                  ? !l.assignedUserName
                  : l.assignedUserName === owner)),
          ),
          sortOf(c.code),
          placed[c.code],
        ),
      })),
    // sortOf reads params, which every sort choice changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [columns, q, source, owner, sort, firstDay, lastDay, params, placed],
  );

  // A phone shows one stage at a time, chosen above the cards (ADR-141).
  const stageParam = params.get("stage");
  const phoneStage =
    shown.find((c) => c.code === stageParam)?.code ?? shown[0]?.code;
  const visible = narrow ? shown.filter((c) => c.code === phoneStage) : shown;

  function onDrop(e: DragEvent, column: BoardColumn) {
    if (!canMove) return;
    e.preventDefault();
    const lead = e.dataTransfer.getData("text/plain");
    const at = dropAt?.code === column.code ? dropAt.index : null;
    setDropTarget(null);
    setDragging(null);
    setDropAt(null);
    const from = columns.find((c) => c.leads.some((l) => l.publicId === lead));
    if (!lead || !from) return;
    const card = from.leads.find((l) => l.publicId === lead);
    if (
      card &&
      from.code !== column.code &&
      !confirmMove(
        card,
        column.code,
        columns.map((c) => c.code),
      )
    )
      return;
    // The card goes where it was dropped, in this stage, until the next load (client 24 Dec).
    const ids = column.leads.map((l) => l.publicId);
    const was = ids.indexOf(lead);
    const rest = ids.filter((id) => id !== lead);
    let index = at ?? rest.length;
    if (was >= 0 && at != null && was < at) index -= 1;
    rest.splice(Math.max(0, Math.min(index, rest.length)), 0, lead);
    setPlaced((p) => ({ ...p, [column.code]: rest }));
    if (from.code !== column.code) move.mutate({ lead, stage: column.code });
  }

  return (
    <main className="page page-wide">
      <header className="page-header">
        <div>
          <h1>Leads</h1>
          {board.data ? (
            <LeadCounts
              totalOpen={board.data.totalOpen}
              columns={board.data.columns}
              suffix=", by stage"
            />
          ) : (
            <p className="page-subtitle">Open enquiries by stage</p>
          )}
        </div>
        <div className="page-actions">
          <LeadViewSwitch />
          {canAssign && !selection.on && (
            <button
              type="button"
              className="button-secondary"
              onClick={selection.start}
            >
              Select leads
            </button>
          )}
          {canConfigure && (
            <button
              type="button"
              className="button-secondary"
              onClick={() => setEditingTargets(true)}
            >
              <Icon name="clock" size={16} /> Stage targets
            </button>
          )}
          {canCreate && <NewEnquiryButton />}
        </div>
      </header>
      {editingTargets && <StageTargetsDialog onClose={() => setEditingTargets(false)} />}

      {move.isError && (
        <p className="form-error" role="alert">
          {move.error instanceof Error
            ? move.error.message
            : "The lead could not be moved."}
        </p>
      )}

      {board.isLoading && (
        <div className="board" aria-busy="true">
          {[0, 1, 2, 3].map((i) => (
            <div key={i} className="board-column skeleton-block" />
          ))}
        </div>
      )}
      {board.isError && (
        <ErrorState
          message="Could not load the board."
          requestId={
            board.error instanceof ApiError
              ? board.error.problem.requestId
              : undefined
          }
          onRetry={() => void board.refetch()}
        />
      )}
      {board.data && board.data.totalOpen === 0 && (
        <EmptyState
          title="No open leads"
          description="Capture an enquiry to create the first lead."
        />
      )}
      {board.data && board.data.totalOpen > 0 && (
        <div
          className="toolbar board-toolbar"
          role="search"
          aria-label="Find leads on the board"
        >
          <div className="toolbar-field board-search">
            <label htmlFor="board-q">Search</label>
            <span className="board-search-box">
              <Icon name="search" size={16} />
              <input
                id="board-q"
                type="search"
                placeholder="Name, phone or registration"
                value={q}
                onChange={(e) => setParam("q", e.target.value)}
              />
            </span>
          </div>
          <PhoneFilters
            active={
              [source, owner, firstDay || lastDay].filter(Boolean).length
            }
          >
          <ReceivedFilter
            idPrefix="board"
            received={received}
            fromDay={fromDay}
            toDay={toDay}
            countFor={countFor}
            onChange={setParam}
          />
          <div className="toolbar-field">
            <label htmlFor="board-source">Source</label>
            <select
              id="board-source"
              value={source}
              onChange={(e) => setParam("source", e.target.value)}
            >
              <option value="">All sources</option>
              {sources.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>
          {owners.length > 1 && (
            <div className="toolbar-field">
              <label htmlFor="board-owner">Assigned to</label>
              <select
                id="board-owner"
                value={owner}
                onChange={(e) => setParam("owner", e.target.value)}
              >
                <option value="">Everyone</option>
                <option value="-">Unassigned</option>
                {owners.map((o) => (
                  <option key={o} value={o}>
                    {o}
                  </option>
                ))}
              </select>
            </div>
          )}
          <div className="toolbar-field">
            <label htmlFor="board-sort">Sort</label>
            <select
              id="board-sort"
              value={sort}
              onChange={(e) =>
                setParam(
                  "sort",
                  e.target.value === "stage" ? "" : e.target.value,
                )
              }
            >
              {Object.entries(SORTS).map(([k, label]) => (
                <option key={k} value={k}>
                  {label}
                </option>
              ))}
            </select>
          </div>
          </PhoneFilters>
          {filtering && (
            <button
              type="button"
              className="button-ghost"
              onClick={() => {
                const next = new URLSearchParams(params);
                ["q", "source", "owner", "received", "from", "to"].forEach(
                  (k) => next.delete(k),
                );
                setParams(next, { replace: true });
              }}
            >
              Clear filters
            </button>
          )}
        </div>
      )}
      {board.data && board.data.totalOpen > 0 && (
        <>
        {narrow && (
          <div className="stage-pills" role="group" aria-label="Stage">
            {shown.map((c) => (
              <button
                key={c.code}
                type="button"
                className="stage-pill"
                aria-pressed={c.code === phoneStage}
                onClick={() => setParam("stage", c.code)}
              >
                {c.label} <span>{filtering ? c.leads.length : c.count}</span>
              </button>
            ))}
          </div>
        )}
        <div className="board">
          {visible.map((column) => (
            <section
              key={column.code}
              className={`board-column${dropTarget === column.code ? " is-drop-target" : ""}`}
              aria-labelledby={`col-${column.code}`}
              onDragOver={(e) => {
                if (!canMove || !dragging) return;
                e.preventDefault();
                setDropTarget(column.code);
              }}
              onDragLeave={() =>
                setDropTarget((t) => (t === column.code ? null : t))
              }
              onDrop={(e) => onDrop(e, column)}
            >
              <header className="board-column-header">
                <span className="board-stage-icon" aria-hidden="true">
                  <Icon name={stageIcon(column.code)} size={16} />
                </span>
                {/* The title opens the Leads list for this stage (user 28 Dec 12:36). */}
                <h2 id={`col-${column.code}`}>
                  <Link
                    to={`/crm/leads?stage=${column.code}`}
                    className="board-stage-link"
                    title={`See ${column.label} as a list`}
                  >
                    {column.label}
                  </Link>
                </h2>
                <span
                  className="board-count"
                  aria-label={
                    filtering
                      ? `${column.leads.length} of ${column.count} leads`
                      : `${column.count} leads`
                  }
                >
                  {filtering ? column.leads.length : column.count}
                </span>
                {selection.on && column.leads.length > 0 && (
                  <label className="board-select-all">
                    <input
                      type="checkbox"
                      aria-label={`Choose all ${column.leads.length} in ${column.label}`}
                      checked={column.leads.every((l) =>
                        selection.chosen.has(l.publicId),
                      )}
                      onChange={() =>
                        selection.toggle(column.leads.map((l) => l.publicId))
                      }
                    />
                    All
                  </label>
                )}
              </header>
              <div className="board-column-tools">
                <p className="board-column-hint">
                  {column.targetHours != null
                    ? `Target: ${column.targetHours} hours`
                    : column.maxDays != null
                      ? `Target: ${column.maxDays} days`
                      : "\u00a0"}
                </p>
                {/* Sort this stage on its own (client 24 Dec); the cards are already loaded, so
                    it costs nothing. */}
                <select
                  className="board-column-sort"
                  aria-label={`Sort ${column.label}`}
                  title={`Sort ${column.label}`}
                  value={sortOf(column.code)}
                  onChange={(e) =>
                    setParam(
                      `sort.${column.code}`,
                      e.target.value === sort ? "" : e.target.value,
                    )
                  }
                >
                  {Object.entries(SORTS).map(([k, label]) => (
                    <option key={k} value={k}>
                      {label}
                    </option>
                  ))}
                </select>
              </div>
              <ColumnCards
                key={`${column.code}-${sortOf(column.code)}-${q}-${source}-${owner}-${firstDay}-${lastDay}`}
                total={column.leads.length}
                empty={filtering ? "No matching leads" : "No leads"}
              >
                {(limit) =>
                  column.leads.slice(0, limit).map((lead, i) => (
                    <BoardCard
                      key={lead.publicId}
                      lead={lead}
                      dropMark={
                        dragging && dropAt?.code === column.code
                          ? dropAt.index === i
                            ? "before"
                            : dropAt.index === i + 1 &&
                                i === Math.min(limit, column.leads.length) - 1
                              ? "after"
                              : null
                          : null
                      }
                      onDragOverCard={(e) => {
                        if (!canMove || !dragging) return;
                        const box = e.currentTarget.getBoundingClientRect();
                        const after = e.clientY > box.top + box.height / 2;
                        const index = i + (after ? 1 : 0);
                        setDropAt((d) =>
                          d?.code === column.code && d.index === index
                            ? d
                            : { code: column.code, index },
                        );
                      }}
                      marker={markers.get(lead.publicId)}
                      columns={columns}
                      canMove={canMove && lead.open && !selection.on}
                      chosen={
                        selection.on
                          ? selection.chosen.has(lead.publicId)
                          : undefined
                      }
                      onChoose={() => selection.toggle([lead.publicId])}
                      // New Lead cards start collapsed (client 21 Dec, on trial); on a phone all do.
                      startCollapsed={
                        narrow || lead.stageCode === columns[0]?.code
                      }
                      narrow={narrow}
                      onChooseStage={() => setMovingLead(lead)}
                      flagged={
                        lead.open &&
                        (canAssign
                          ? !lead.assignedUserName
                          : lead.stageCode === columns[0]?.code)
                      }
                      moving={
                        move.isPending && move.variables?.lead === lead.publicId
                      }
                      onMove={(stage) => {
                        if (
                          confirmMove(
                            lead,
                            stage,
                            columns.map((c) => c.code),
                          )
                        )
                          move.mutate({ lead: lead.publicId, stage });
                      }}
                      onLost={() => setLosing(lead)}
                      onDragStart={() => setDragging(lead.publicId)}
                      onDragEnd={() => {
                        setDragging(null);
                        setDropTarget(null);
                        setDropAt(null);
                      }}
                    />
                  ))
                }
              </ColumnCards>
            </section>
          ))}
        </div>
        </>
      )}
      {movingLead && (
        <MoveStageDialog
          lead={movingLead}
          stages={columns}
          onClose={() => setMovingLead(null)}
        />
      )}
      {losing && (
        <MarkLostDialog lead={losing} onClose={() => setLosing(null)} />
      )}
      {selection.on && <BoardSelectionBar selection={selection} />}
    </main>
  );
}

/**
 * A column's cards, drawn a step at a time (client 24 Dec): the first {@link CARDS_PER_STEP}, then
 * more whenever the end of the list scrolls into view, or on "Show more" from the keyboard. Every
 * card is already loaded, so search, filters, counts and sorting still cover the whole stage.
 */
function ColumnCards({
  total,
  empty,
  children,
}: {
  total: number;
  empty: string;
  children: (limit: number) => ReactNode;
}) {
  const { limit, more, endRef, showMore, left } = useStepLimit<HTMLLIElement>(
    total,
    CARDS_PER_STEP,
  );
  return (
    <ul className="board-cards">
      {children(limit)}
      {total === 0 && <li className="board-empty">{empty}</li>}
      {more && (
        <li ref={endRef} className="board-more">
          <button type="button" className="button-ghost" onClick={showMore}>
            Show {Math.min(CARDS_PER_STEP, left)} more of {left}
          </button>
        </li>
      )}
    </ul>
  );
}

function BoardCard({
  lead,
  marker,
  columns,
  canMove,
  startCollapsed,
  narrow,
  onChooseStage,
  flagged,
  moving,
  onMove,
  onLost,
  onDragStart,
  onDragEnd,
  dropMark = null,
  onDragOverCard,
  chosen,
  onChoose,
}: {
  /** Whether the card is chosen; absent when leads are not being chosen. */
  chosen: boolean | undefined;
  onChoose: () => void;
  dropMark?: "before" | "after" | null;
  onDragOverCard?: (e: DragEvent<HTMLLIElement>) => void;
  lead: LeadCard;
  marker: BoardMarker | undefined;
  columns: BoardColumn[];
  canMove: boolean;
  startCollapsed: boolean;
  /** On a phone the moves are one Move stage button, and a closed card sums itself up. */
  narrow: boolean;
  onChooseStage: () => void;
  flagged: boolean;
  moving: boolean;
  onMove: (stage: string) => void;
  onLost: () => void;
  onDragStart: () => void;
  onDragEnd: () => void;
}) {
  // The stage before and after this one; a won lead has neither (client 18 Dec).
  const at = columns.findIndex((c) => c.code === lead.stageCode);
  const prev = at > 0 ? columns[at - 1] : undefined;
  const next = at >= 0 && at < columns.length - 1 ? columns[at + 1] : undefined;
  // Show or hide everything below the name and tags; this browser view only (client 21 Dec).
  const [collapsed, setCollapsed] = useState(startCollapsed);
  return (
    <li
      className={`board-card is-clickable${flagged ? " is-flagged" : ""}${collapsed ? " is-collapsed" : ""}${chosen ? " is-chosen" : ""}${dropMark ? ` is-drop-${dropMark}` : ""}`}
      draggable={canMove && !narrow}
      onDragOver={onDragOverCard}
      onDragStart={(e) => {
        e.dataTransfer.setData("text/plain", lead.publicId);
        e.dataTransfer.effectAllowed = "move";
        onDragStart();
      }}
      onDragEnd={onDragEnd}
    >
      {/* The title link stretches over the whole card (crm.css), so a click anywhere opens the
          lead and the keyboard reaches it as one link; the arrows sit above it. */}
      <button
        type="button"
        className="board-card-toggle"
        draggable={false}
        aria-expanded={!collapsed}
        aria-label={`${collapsed ? "Show" : "Hide"} details for ${lead.customerName}`}
        title={collapsed ? "Show details" : "Hide details"}
        onClick={(e) => {
          e.stopPropagation();
          setCollapsed((c) => !c);
        }}
      >
        <Icon name={collapsed ? "chevron-down" : "chevron-up"} size={14} />
      </button>
      {chosen === undefined ? (
        <Link
          className="board-card-title"
          to={`/crm/leads/${lead.publicId}`}
          draggable={false}
        >
          {lead.customerName}
        </Link>
      ) : (
        // While choosing, a click anywhere on the card chooses it instead of opening the lead.
        <label className="board-card-title">
          <input type="checkbox" checked={chosen} onChange={onChoose} />{" "}
          {lead.customerName}
        </label>
      )}
      {/* Plate and copy on the left; source and site on the right (client 18 Dec, ADR-141). */}
      <div className="board-card-tags">
        {lead.vehicleRegistration ? (
          <span className="board-card-plate-wrap">
            <span className="reg-plate">{lead.vehicleRegistration}</span>
            <CopyButton text={lead.vehicleRegistration} className="board-copy" />
          </span>
        ) : (
          <span className="board-card-origin">No registration</span>
        )}
        <span
          className="board-card-origin"
          title={[lead.sourceCode, lead.siteName].filter(Boolean).join(", ")}
        >
          <span aria-hidden="true">
            {[
              shortSource(lead.sourceCode),
              lead.siteName && shortSite(lead.siteName),
            ]
              .filter(Boolean)
              .join(" · ")}
          </span>
          <span className="visually-hidden">
            {[lead.sourceCode, lead.siteName].filter(Boolean).join(", ")}
          </span>
        </span>
      </div>
      {/* IDD and finance, then the reservation markers beside them (ADR-136, client 21 Dec). A
          collapsed card keeps the reservation markers: they warn about the car itself. */}
      {((!collapsed && marker) ||
        lead.reservation ||
        (lead.reservedElsewhere?.length ?? 0) > 0) && (
        <div className="board-card-docs">
          {!collapsed && <DocMarkers m={marker} />}
          <ReservationMarkers
            reservation={lead.reservation}
            elsewhere={lead.reservedElsewhere}
          />
        </div>
      )}
      <div className="board-card-meta">
        {lead.open ? (
          <InStage lead={lead} />
        ) : (
          <span className="badge badge-success">Won</span>
        )}
        {lead.open && <FollowUp at={lead.nextFollowUpAt} />}
      </div>
      <div className="board-card-foot">
        <p
          className={`board-card-owner${lead.assignedUserName ? "" : " is-unassigned"}`}
        >
          {lead.assignedUserName ?? "Unassigned"}
        </p>
        {/* Back and forward one stage; the server decides (EP-LBC-004). Won leads have no moves. */}
        {canMove && (
          <div className="board-card-actions">
            <button
              type="button"
              className="board-card-lost"
              disabled={moving}
              onClick={onLost}
            >
              Mark lost
            </button>
            {narrow ? (
              <button
                type="button"
                className="button-secondary board-card-stage"
                disabled={moving}
                onClick={onChooseStage}
              >
                Move stage
              </button>
            ) : (
              <>
                {prev ? (
                  <button
                    type="button"
                    className="board-arrow"
                    disabled={moving}
                    aria-label={`Move back to ${prev.label}`}
                    title={`Back to ${prev.label}`}
                    onClick={() => onMove(prev.code)}
                  >
                    <Icon name="arrow-left" size={16} />
                  </button>
                ) : (
                  <span className="board-arrow-spacer" />
                )}
                {next ? (
                  <button
                    type="button"
                    className="board-arrow"
                    disabled={moving}
                    aria-label={`Move on to ${next.label}`}
                    title={`On to ${next.label}`}
                    onClick={() => onMove(next.code)}
                  >
                    <Icon name="arrow-right" size={16} />
                  </button>
                ) : (
                  <span className="board-arrow-spacer" />
                )}
              </>
            )}
          </div>
        )}
      </div>
    </li>
  );
}

/**
 * ADR-143: time in the stage in clock hours under two days, where the targets sit, and in days
 * after that.
 */
function timeInStage(lead: LeadCard): string {
  const h = lead.hoursInStage;
  if (h != null && h < 48) return `${h} ${h === 1 ? "hour" : "hours"}`;
  return `${lead.daysInStage} ${lead.daysInStage === 1 ? "day" : "days"}`;
}

/** Days in this stage; a lead near or past the stage's limit is named, not only coloured. */
function InStage({ lead }: { lead: LeadCard }) {
  return (
    <p className={`board-card-fact is-${lead.ageing.toLowerCase()}`}>
      <span className="board-card-fact-label">
        {lead.ageing === "BREACHED"
          ? "Stage overdue"
          : lead.ageing === "AT_RISK"
            ? "Stage due soon"
            : "In stage"}
      </span>
      <strong>{timeInStage(lead)}</strong>
    </p>
  );
}

/** The next open follow-up on a card; overdue ones are marked, not only coloured. */
function FollowUp({ at }: { at?: string | null | undefined }) {
  if (!at) {
    return (
      <p className="board-card-fact">
        <span className="board-card-fact-label">Follow-up</span>
        <span className="text-subtle">None</span>
      </p>
    );
  }
  const overdue = Date.parse(at) < Date.now();
  return (
    <p className={`board-card-fact${overdue ? " is-overdue" : ""}`}>
      <span className="board-card-fact-label">
        {overdue ? "Overdue" : "Follow-up"}
      </span>
      {/* Days from today, not the date (client 24 Dec); the date and time on hover. */}
      <time dateTime={at} title={formatShort(at)}>
        {relativeDays(at)}
      </time>
    </p>
  );
}

/** A site's first three letters, e.g. Rainham → Rai; the full name stays in the title and for screen readers. */
/** Board cards only (client 18 Dec): AUTOTRADER shows as AUTOTR; the stored code and every other screen are unchanged. */
function shortSource(code: string): string {
  // Shorter names on the card only (client 18 and 21 Dec).
  const SHORT: Record<string, string> = {
    AUTOTRADER: "AUTOTR",
    CARGURUS: "CARGUR",
  };
  return SHORT[code] ?? code;
}

function shortSite(name: string): string {
  return name.replace(/\s+/g, "").slice(0, 3);
}
