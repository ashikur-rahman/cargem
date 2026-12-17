import { useState } from "react";
import { useNavigate } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import NewEnquiryForm from "./NewEnquiryForm";

/** The New enquiry button on Leads (list and board): the form opens in a dialog, not a new page. */
export default function NewEnquiryButton() {
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();
  return (
    <>
      <button
        type="button"
        className="button-primary page-action-button"
        onClick={() => setOpen(true)}
      >
        New enquiry
      </button>
      {open && (
        <Dialog open title="New enquiry" onClose={() => setOpen(false)}>
          <NewEnquiryForm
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
