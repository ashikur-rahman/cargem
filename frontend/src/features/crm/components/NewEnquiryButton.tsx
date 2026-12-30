import { useState } from "react";
import { useNavigate } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import type { LeadDetail } from "@/features/crm/types";
import NewEnquiryForm from "./NewEnquiryForm";

/**
 * The New enquiry button on Leads (list and board): the form opens in a dialog, not a new page. On a
 * lead it is another enquiry from that lead's customer, whose details are filled in.
 */
export default function NewEnquiryButton({
  className = "button-primary page-action-button",
  from,
}: {
  className?: string;
  from?: Pick<LeadDetail, "customerPublicId" | "customerName" | "customerEmail" | "customerPhone">;
}) {
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();
  // Without a customer, or an email or phone to find them by, the form starts empty as on Leads.
  const customer =
    from?.customerPublicId && (from.customerEmail || from.customerPhone)
      ? from
      : undefined;
  return (
    <>
      <button
        type="button"
        className={className}
        onClick={() => setOpen(true)}
      >
        New enquiry
      </button>
      {open && (
        <Dialog
          open
          title={customer ? `New enquiry from ${customer.customerName}` : "New enquiry"}
          onClose={() => setOpen(false)}
        >
          <NewEnquiryForm
            email={customer?.customerEmail}
            phone={customer?.customerPhone}
            onCancel={() => setOpen(false)}
            onSaved={(lead) => {
              setOpen(false);
              navigate(
                `/crm/leads/${lead.publicId}?outcome=${lead.outcome ?? "CREATED"}`,
              );
            }}
          />
        </Dialog>
      )}
    </>
  );
}
