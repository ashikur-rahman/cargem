import { Link } from "react-router-dom";
import BellMenu from "@/components/ui/BellMenu";
import Icon from "@/components/ui/Icon";
import type {
  OpenOnRegistration,
  ReservationItem,
  ReservedElsewhere,
} from "@/features/crm/types";
import { paidBy } from "@/features/crm/stageDetails";
import { formatDate, formatMoney } from "@/lib/format";

/** What the "£99 reserved" marker says on hover, focus and to a screen reader. */
function reservedDetail(r: ReservationItem): string {
  const paid =
    r.payments > 1
      ? `Deposit: ${formatMoney(r.total)} in ${r.payments} payments, the latest ${formatMoney(r.amount)}`
      : `Reserved: ${formatMoney(r.amount)}`;
  return `${paid}${r.method ? ` by ${paidBy(r.method)}` : ""}${r.registration ? ` on ${r.registration}` : ""}, ${formatDate(r.reservedAt)}`;
}

/** What the "Reserved by" marker says: the car, amount, date and holder, never the other customer. */
function elsewhereDetail(r: ReservedElsewhere): string {
  return `${r.registration} is reserved on another lead${r.heldBy ? ` held by ${r.heldBy}` : ", not assigned yet"}: ${formatMoney(r.amount)}, ${formatDate(r.reservedAt)}`;
}

/**
 * "£99" (ADR-136, client 21 Dec): the customer paid a reservation, as a reservation email reported or
 * as whoever took it typed in (ADR-145); the amount only, green, with a pound icon (user 14:02).
 * Several payments show as their total, £99 and £401 as "£500" (ADR-159, user 30 Dec 09:34). Hover,
 * focus and screen readers get how it was paid, the registration and the date.
 */
export function ReservedMarker({ r }: { r: ReservationItem }) {
  const detail = reservedDetail(r);
  return (
    <span
      className="doc-marker reserved-marker"
      title={detail}
      role="img"
      aria-label={detail}
    >
      <Icon name="badge-pound-sterling" size={12} />
      <span aria-hidden="true">{formatMoney(r.total)}</span>
    </span>
  );
}

/**
 * "Reserved by Ashi" (ADR-136, user 21 Dec 15:29): another lead holds a reservation for this lead's
 * car; the first four letters of its salesperson. One marker per reservation.
 */
export function ReservedElsewhereMarker({ r }: { r: ReservedElsewhere }) {
  const detail = elsewhereDetail(r);
  return (
    <span
      className="doc-marker reserved-elsewhere-marker"
      title={detail}
      role="img"
      aria-label={detail}
    >
      <Icon name="badge-pound-sterling" size={12} />
      <span aria-hidden="true">
        {r.heldBy ? `Reserved by ${r.heldBy}` : "Reserved · unassigned"}
      </span>
    </span>
  );
}

/** A board card's reservation markers, if it has any. */
export function ReservationMarkers({
  reservation,
  elsewhere,
}: {
  reservation?: ReservationItem | undefined;
  elsewhere?: ReservedElsewhere[] | undefined;
}) {
  if (!reservation && !elsewhere?.length) return null;
  return (
    <span className="doc-markers">
      {reservation && <ReservedMarker r={reservation} />}
      {elsewhere?.map((r, i) => (
        <ReservedElsewhereMarker key={`${r.reservedAt}-${i}`} r={r} />
      ))}
    </span>
  );
}

/**
 * Beside "£99" on a reserved lead (user 21 Dec 15:29): the other open leads on the same car, by the
 * first four letters of their salesperson; a name links to its lead for a caller who may open it.
 */
export function OpenElsewhereMarker({ open }: { open: OpenOnRegistration[] }) {
  if (open.length === 0) return null;
  const registration = open[0]?.registration ?? "";
  const label = `${open.length} other open ${open.length === 1 ? "lead" : "leads"} on ${registration}`;
  // A button with the count beside £99 that always shows (no "read"); a click drops the list down,
  // one lead per line (client 22 Dec).
  return (
    <BellMenu
      id="also-open-panel"
      title={`Also open on ${registration}`}
      unread={open.length}
      countLabel={label}
      icon="users"
      align="left"
    >
      {(close) => (
        <ul className="notify-list notify-list-last also-open-list" aria-label={label}>
          {open.map((o, i) => {
            const name = o.heldBy ?? "Unassigned";
            return (
              <li key={o.leadPublicId ?? `${name}-${i}`} className="notify-item is-read">
                <span className="notify-icon" aria-hidden="true">
                  <Icon name={o.reserved ? "badge-pound-sterling" : "user"} size={16} />
                </span>
                <span className="notify-body">
                  <span className="notify-title">
                    {o.leadPublicId ? (
                      <Link to={`/crm/leads/${o.leadPublicId}`} onClick={close}>
                        {name}
                      </Link>
                    ) : (
                      name
                    )}
                  </span>
                  {o.reserved && <span className="notify-meta">Reserved</span>}
                </span>
              </li>
            );
          })}
        </ul>
      )}
    </BellMenu>
  );
}
