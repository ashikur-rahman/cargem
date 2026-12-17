import { Link, useNavigate } from "react-router-dom";
import NewEnquiryForm from "@/features/crm/components/NewEnquiryForm";

/**
 * Staff capture of an enquiry (EP-LBC-003) as a page, for a direct link. From Leads the same form
 * opens in a dialog (NewEnquiryButton).
 */
export default function NewLeadPage() {
  const navigate = useNavigate();
  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>New enquiry</h1>
        </div>
        <Link to="/crm/leads" className="button-ghost">
          Cancel
        </Link>
      </header>
      <section className="card">
        <NewEnquiryForm
          onSaved={(lead) =>
            navigate(
              `/crm/leads/${lead.publicId}?outcome=${lead.outcome ?? "CREATED"}`,
            )
          }
        />
      </section>
    </main>
  );
}
