import { useState } from "react";
import { Link } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { RegPlate } from "@/features/crm/components/LeadTags";
import LeadVehiclesDialog from "@/features/crm/components/LeadVehiclesDialog";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import {
  OpenElsewhereMarker,
  ReservedMarker,
} from "@/features/crm/components/ReservationMarkers";
import OtherEnquiries from "@/features/crm/components/lead/OtherEnquiries";
import type { LeadDetail, ReservedElsewhere } from "@/features/crm/types";
import { FINANCE_STATUS, type Finance } from "@/features/documents/customerDocuments";
import { formatDate, formatMoney } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * The cars of a lead in its left panel (ADR-158): the primary one with its reservation and who else
 * holds a lead or a reservation on it, the others the customer asked about, then their other enquiries.
 */
export default function LeadEnquiries({
  lead: l,
  plates,
  isOpen,
  finance,
  onFinance,
}: {
  lead: LeadDetail;
  /** The primary registration first, then the lead's others, then the customer's other cars. */
  plates: string[];
  isOpen: boolean;
  finance?: Finance | undefined;
  /** Opens the Documents tab, where finance is handled. */
  onFinance: () => void;
}) {
  const canMove = useCan(P.crmMoveLead);
  const canCreate = useCan(P.crmViewLead);
  const [choosing, setChoosing] = useState(false);
  const [showReserved, setShowReserved] = useState(false);
  const reservedElsewhere = isOpen
    ? onePerReservation(l.reservedElsewhere ?? [])
    : [];
  const main = l.vehicleRegistration ? plates[0] : undefined;
  const others = main ? plates.slice(1) : plates;

  return (
    <section className="lw-block" aria-labelledby="enquiries-title">
      <div className="lw-block-head">
        <h2 id="enquiries-title">Enquiries</h2>
        {canCreate && (
          <NewEnquiryButton className="button-secondary lw-small" from={l} />
        )}
      </div>

      <div className="lw-car">
        <span className="lw-thumb" aria-hidden="true">
          <Icon name="car" size={26} />
        </span>
        <div className="lw-car-text">
          {main ? (
            <RegPlate vrm={main} primary />
          ) : (
            <strong>No registration</strong>
          )}
          <div className="lw-car-facts">
            <span>
              {l.stockVehicleLinked ? "Linked to a stock vehicle" : "No stock match"}
            </span>
            {/* ADR-136: the customer paid a reservation; green, the amount only (user 14:02). */}
            {l.reservation && <ReservedMarker r={l.reservation} />}
            {/* Seen without opening a tab once there is an application (client 18 Dec). */}
            {finance && finance.status !== "NOT_STARTED" && (
              <button
                type="button"
                className={`badge ${FINANCE_STATUS[finance.status].tone} lw-fact`}
                title={`Finance application: ${FINANCE_STATUS[finance.status].label}`}
                onClick={onFinance}
              >
                Finance: {FINANCE_STATUS[finance.status].short}
              </button>
            )}
            {/* The other open leads on this car (user 21 Dec 15:29), on every open lead (22 Dec). */}
            {isOpen && <OpenElsewhereMarker open={l.openElsewhere ?? []} />}
            {reservedElsewhere.length > 0 && (
              <button
                type="button"
                className="badge badge-warning lw-fact"
                onClick={() => setShowReserved(true)}
              >
                <Icon name="badge-pound-sterling" size={14} />
                Reserved elsewhere
                <span>{reservedElsewhere.length}</span>
              </button>
            )}
          </div>
        </div>
        {canMove && isOpen && (
          <button
            type="button"
            className="icon-button"
            aria-label="Registrations"
            title="Add a registration or choose the primary one"
            onClick={() => setChoosing(true)}
          >
            <Icon name="pencil" size={17} />
          </button>
        )}
      </div>

      {others.length > 0 && (
        <div className="lw-others">
          <h3 id="other-cars-title">Other cars</h3>
          <ul className="lead-tags lw-plates" aria-labelledby="other-cars-title">
            {others.map((v) => (
              <li key={v}>
                <RegPlate vrm={v} />
              </li>
            ))}
          </ul>
        </div>
      )}

      <OtherEnquiries lead={l} />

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
    </section>
  );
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
