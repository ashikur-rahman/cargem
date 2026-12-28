import { matchName } from "@/features/crm/customerFill";
import type { MatchedCustomer } from "@/features/crm/types";

/** Says that the form was filled from a customer who is already here (EP-CUST-010, ADR-142). */
export default function CustomerMatchNotice({
  match,
  several,
}: {
  match: MatchedCustomer | undefined;
  several: boolean;
}) {
  if (!match && !several) return null;
  return (
    <div className={several ? "notice notice-warning" : "notice"} role="status">
      {match ? (
        <>
          <strong>{matchName(match)}</strong> is already a customer. Their saved
          details are filled in, and no second customer is made.
        </>
      ) : (
        "This phone and email belong to different customers. Check which one is right."
      )}
    </div>
  );
}
