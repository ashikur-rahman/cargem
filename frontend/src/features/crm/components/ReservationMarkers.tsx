import Icon from "@/components/ui/Icon";
import type { ReservationItem, ReservedElsewhere } from "@/features/crm/types";
import { formatDate, formatMoney } from "@/lib/format";

/** What the "£99 reserved" marker says on hover, focus and to a screen reader. */
function reservedDetail(r: ReservationItem): string {
  return `Reserved: ${formatMoney(r.amount)}${r.registration ? ` on ${r.registration}` : ""}, ${formatDate(r.reservedAt)}`;
}

/** What the "Reserved elsewhere" marker says: the car, amount and date, never the other customer. */
function elsewhereDetail(r: ReservedElsewhere): string {
  return `${r.registration} is reserved on another lead: ${formatMoney(r.amount)}, ${formatDate(r.reservedAt)}`;
}

/**
 * "£99" (ADR-136, client 21 Dec): the customer paid a reservation, as a reservation email reported;
 * the amount only, green, with a pound icon (user 14:02). Hover, focus and screen readers get the
 * registration and date.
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
      <span aria-hidden="true">{formatMoney(r.amount)}</span>
    </span>
  );
}

/** "Reserved elsewhere" (ADR-136): another lead holds a reservation for this lead's car. */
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
      <span aria-hidden="true">Reserved elsewhere</span>
    </span>
  );
}

/** A board card's reservation markers, if it has any. */
export function ReservationMarkers({
  reservation,
  elsewhere,
}: {
  reservation?: ReservationItem | undefined;
  elsewhere?: ReservedElsewhere | undefined;
}) {
  if (!reservation && !elsewhere) return null;
  return (
    <span className="doc-markers">
      {reservation && <ReservedMarker r={reservation} />}
      {elsewhere && <ReservedElsewhereMarker r={elsewhere} />}
    </span>
  );
}
