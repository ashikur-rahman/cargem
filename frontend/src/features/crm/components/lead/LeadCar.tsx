import { type ReactNode, useState } from "react";
import { Link } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { RegPlate } from "@/features/crm/components/LeadTags";
import LeadVehiclesDialog from "@/features/crm/components/LeadVehiclesDialog";
import { ReservedMarker } from "@/features/crm/components/ReservationMarkers";
import { countedDeposits } from "@/features/crm/deposits";
import type {
  LeadDetail,
  OpenOnRegistration,
  ReservedElsewhere,
} from "@/features/crm/types";
import { FINANCE_STATUS, type Finance } from "@/features/documents/customerDocuments";
import { formatDate, formatMoney } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * The lead's car and what is known about it, one fact to a line and always in this order (user 30 Dec
 * 12:15): what the customer paid, their finance, a reservation on another lead and the other open leads
 * on the car. A line is there only when there is something to say, and opens what is behind it.
 */
export default function LeadCar({
  lead: l,
  registration,
  isOpen,
  finance,
  onDeals,
  onFinance,
}: {
  lead: LeadDetail;
  registration?: string | undefined;
  isOpen: boolean;
  finance?: Finance | undefined;
  /** Opens the Quotes & deals tab, which lists what was paid. */
  onDeals: () => void;
  /** Opens the Documents tab, where finance is handled. */
  onFinance: () => void;
}) {
  const canMove = useCan(P.crmMoveLead);
  const [choosing, setChoosing] = useState(false);
  const [showReserved, setShowReserved] = useState(false);
  const [showOpen, setShowOpen] = useState(false);
  const reservedElsewhere = isOpen
    ? onePerReservation(l.reservedElsewhere ?? [])
    : [];
  // The other open leads on this car (user 21 Dec 15:29), on every open lead (22 Dec).
  const openElsewhere = isOpen ? (l.openElsewhere ?? []) : [];
  const openOn = openElsewhere[0]?.registration;
  // After the primary registration changed, a deposit and those leads are still about the car reserved.
  const other = (vrm?: string) =>
    vrm && plain(vrm) !== plain(registration ?? "") ? vrm : undefined;
  // Seen without opening a tab once there is an application (client 18 Dec).
  const financed =
    finance && finance.status !== "NOT_STARTED"
      ? FINANCE_STATUS[finance.status]
      : undefined;

  return (
    <div className="lw-car">
      <div className="lw-car-head">
        <span className="lw-thumb" aria-hidden="true">
          <Icon name="car" size={24} />
        </span>
        <div className="lw-car-text">
          {registration ? (
            <RegPlate vrm={registration} primary />
          ) : (
            <strong>No registration</strong>
          )}
          <p>
            {l.stockVehicleLinked ? "Linked to a stock vehicle" : "No stock match"}
          </p>
        </div>
        {canMove && isOpen && (
          <button
            type="button"
            className="icon-button"
            aria-label="Registrations"
            title="Add a registration or choose the primary one"
            onClick={() => setChoosing(true)}
          >
            <Icon name="pencil" size={16} />
          </button>
        )}
      </div>

      {l.reservation && (
        <Fact
          label={`Deposit${paidOn(l, registration)}`}
          value={<ReservedMarker r={l.reservation} />}
          onClick={onDeals}
        />
      )}
      {financed && (
        <Fact
          label="Finance"
          value={financed.short}
          tone={financed.tone}
          title={financed.label}
          onClick={onFinance}
        />
      )}
      {reservedElsewhere.length > 0 && (
        <Fact
          label="Reserved elsewhere"
          value={
            reservedElsewhere.length === 1
              ? "1 lead"
              : `${reservedElsewhere.length} leads`
          }
          tone="badge-warning"
          onClick={() => setShowReserved(true)}
        />
      )}
      {openElsewhere.length > 0 && (
        <Fact
          label={`Other leads on ${other(openOn) ?? "this car"}`}
          value={`${openElsewhere.length} open`}
          expanded={showOpen}
          controls="also-open"
          onClick={() => setShowOpen((s) => !s)}
        />
      )}
      {showOpen && openElsewhere.length > 0 && (
        <ul
          id="also-open"
          className="lw-open-leads"
          aria-label={`Also open on ${openOn ?? "this car"}`}
        >
          {openElsewhere.map((o, i) => (
            <OpenLead key={o.leadPublicId ?? i} lead={o} />
          ))}
        </ul>
      )}

      {choosing && (
        <LeadVehiclesDialog lead={l} onClose={() => setChoosing(false)} />
      )}
      {/* ADR-136: another lead holds a reservation for this lead's car; its customer is not named. */}
      <Dialog
        open={showReserved}
        title="Reserved on another lead"
        onClose={() => setShowReserved(false)}
      >
        <ul className="reserved-list">
          {reservedElsewhere.map((r, i) => (
            <li
              key={`${r.leadPublicId ?? ""}-${r.registration}-${r.reservedAt}-${i}`}
            >
              {r.registration} has a {formatMoney(r.amount)} reservation from{" "}
              {formatDate(r.reservedAt)}, on a lead{" "}
              {r.assignedUserName
                ? `held by ${r.assignedUserName}`
                : "not assigned yet"}
              .
              {r.leadPublicId && (
                <>
                  {" "}
                  <Link to={`/crm/leads/${r.leadPublicId}`}>Open that lead</Link>
                </>
              )}
            </li>
          ))}
        </ul>
      </Dialog>
    </div>
  );
}

/** One line: what it is, what it says, and an arrow to what it opens, below it or elsewhere. */
function Fact({
  label,
  value,
  tone,
  title,
  expanded,
  controls,
  onClick,
}: {
  label: string;
  value: ReactNode;
  /** The badge whose colour the value takes, when it says good or bad. */
  tone?: string;
  title?: string;
  /** Only for a line that opens below itself. */
  expanded?: boolean;
  controls?: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      className="lw-fact"
      title={title}
      aria-expanded={expanded}
      aria-controls={controls}
      onClick={onClick}
    >
      <span className="lw-fact-label">{label}</span>
      <span className={tone}>{value}</span>
      <Icon
        name={
          expanded === undefined
            ? "chevron-right"
            : expanded
              ? "chevron-up"
              : "chevron-down"
        }
        size={16}
      />
    </button>
  );
}

/**
 * Another open lead on the car: the first four letters of its salesperson, never its customer, linked
 * for a caller who may open it.
 */
function OpenLead({ lead: o }: { lead: OpenOnRegistration }) {
  const name = o.heldBy ?? "Unassigned";
  return (
    <li>
      <Icon name={o.reserved ? "badge-pound-sterling" : "user"} size={15} />
      {o.leadPublicId ? (
        <Link to={`/crm/leads/${o.leadPublicId}`}>{name}</Link>
      ) : (
        name
      )}
      {o.reserved && <span className="text-muted">Reserved</span>}
    </li>
  );
}

const plain = (vrm: string) => vrm.replace(/\s/g, "");

/**
 * The car a deposit is for, when that is not the one in the tile. The amount is everything paid on the
 * lead (ADR-159), so payments for several cars name none of them; Quotes & deals lists each.
 */
function paidOn(l: LeadDetail, registration = ""): string {
  const counted = countedDeposits(l.deposits);
  const paid = counted.length ? counted : [l.reservation];
  const cars = [...new Set(paid.map((p) => plain(p?.registration ?? "")))].filter(Boolean);
  if (cars.length > 1) return ` on ${cars.length} cars`;
  return cars[0] && cars[0] !== plain(registration) ? ` on ${cars[0]}` : "";
}

/** One line per other lead and reservation: the same one could be listed twice (client 22 Dec). */
function onePerReservation(all: ReservedElsewhere[]): ReservedElsewhere[] {
  return all.filter(
    (r, i) =>
      all.findIndex(
        (o) =>
          o.leadPublicId === r.leadPublicId &&
          o.registration === r.registration &&
          o.reservedAt === r.reservedAt,
      ) === i,
  );
}
