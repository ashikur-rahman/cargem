import { RegPlate } from "@/features/crm/components/LeadTags";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import LeadCar from "@/features/crm/components/lead/LeadCar";
import OtherEnquiries from "@/features/crm/components/lead/OtherEnquiries";
import type { LeadDetail } from "@/features/crm/types";
import type { Finance } from "@/features/documents/customerDocuments";
import { useCan, P } from "@/lib/permissions";

/**
 * What the customer asked about, in the lead's left panel (ADR-158): the car of this lead with what is
 * known about it, the other cars they asked about, then their other enquiries.
 */
export default function LeadEnquiries({
  lead: l,
  plates,
  isOpen,
  finance,
  onDeals,
  onFinance,
}: {
  lead: LeadDetail;
  /** The primary registration first, then the lead's others, then the customer's other cars. */
  plates: string[];
  isOpen: boolean;
  finance?: Finance | undefined;
  onDeals: () => void;
  onFinance: () => void;
}) {
  const canCreate = useCan(P.crmViewLead);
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

      <LeadCar
        lead={l}
        registration={main}
        isOpen={isOpen}
        finance={finance}
        onDeals={onDeals}
        onFinance={onFinance}
      />

      {others.length > 0 && (
        <div className="lw-others lw-line">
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
    </section>
  );
}
