import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi, type AddLeadCustomerBody } from "@/features/crm/api";
import type { LeadDetail } from "@/features/crm/types";
import Dialog from "@/components/ui/Dialog";
import { useCustomerFill } from "@/features/crm/customerFill";
import CustomerMatchNotice from "./CustomerMatchNotice";
import PostcodeLookup from "./PostcodeLookup";

type Field = keyof AddLeadCustomerBody;

const FIELDS: {
  key: Field;
  label: string;
  type?: string;
  autoComplete?: string;
}[] = [
  { key: "firstName", label: "First name", autoComplete: "given-name" },
  { key: "lastName", label: "Last name", autoComplete: "family-name" },
  { key: "mobile", label: "Mobile", type: "tel", autoComplete: "tel" },
  { key: "email", label: "Email", type: "email", autoComplete: "email" },
  { key: "postcode", label: "Postcode", autoComplete: "postal-code" },
  {
    key: "addressLine1",
    label: "Address line 1",
    autoComplete: "address-line1",
  },
  {
    key: "addressLine2",
    label: "Address line 2",
    autoComplete: "address-line2",
  },
  { key: "city", label: "Town or city", autoComplete: "address-level2" },
  { key: "county", label: "County", autoComplete: "address-level1" },
];

/**
 * EP-LBC-020: a lead that arrived with no phone or email gets its customer. A phone or email that
 * already belongs to a customer links that customer instead of making a second one (the server
 * decides). Shown with customers.manage, which a Sales Executive holds.
 */
export default function AddLeadCustomerDialog({
  lead,
  open,
  onClose,
}: {
  lead: LeadDetail;
  open: boolean;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<Record<Field, string>>(() => {
    const out = {} as Record<Field, string>;
    for (const f of FIELDS) out[f.key] = "";
    out.firstName = lead.intakeFirstName ?? "";
    out.lastName = lead.intakeLastName ?? "";
    return out;
  });

  const known = useCustomerFill<Field>({
    form,
    setForm,
    keys: { email: "email", mobile: "mobile" },
    values: (c) => ({
      firstName: c.firstName,
      lastName: c.lastName,
      mobile: c.mobile,
      email: c.email,
      postcode: c.postcode,
      addressLine1: c.addressLine1,
      addressLine2: c.addressLine2,
      city: c.city,
      county: c.county,
    }),
  });

  const save = useMutation({
    mutationFn: () => {
      const body: AddLeadCustomerBody = {};
      for (const f of FIELDS) {
        const value = form[f.key].trim();
        if (value) body[f.key] = value;
      }
      return crmApi.addLeadCustomer(lead.publicId, body);
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(["crm", "lead", lead.publicId], updated);
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  const hasContact = form.mobile.trim() !== "" || form.email.trim() !== "";

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    save.mutate();
  }

  return (
    <Dialog open={open} title="Add customer details" onClose={onClose}>
      <form onSubmit={onSubmit} noValidate>
        <p className="text-subtle">
          The enquiry came without a phone or email. Add what you have learned;
          a phone or email that is already on a customer links that customer.
        </p>
        <CustomerMatchNotice {...known} />
        <div className="form-grid">
          {FIELDS.map((f) =>
            f.key === "postcode" ? (
              <PostcodeLookup
                key={f.key}
                id="add-customer-postcode"
                value={form.postcode}
                onChange={(v) => setForm({ ...form, postcode: v })}
                onPick={(a) =>
                  setForm({
                    ...form,
                    addressLine1: a.addressLine1 ?? "",
                    addressLine2: a.addressLine2 ?? "",
                    city: a.town ?? "",
                    county: a.county ?? "",
                    postcode: a.postcode ?? form.postcode,
                  })
                }
              />
            ) : (
              <div className="field" key={f.key}>
                <label htmlFor={`add-customer-${f.key}`}>{f.label}</label>
                <input
                  id={`add-customer-${f.key}`}
                  type={f.type ?? "text"}
                  autoComplete={f.autoComplete}
                  value={form[f.key]}
                  onChange={(e) =>
                    setForm({ ...form, [f.key]: e.target.value })
                  }
                />
              </div>
            ),
          )}
        </div>
        {save.isError && (
          <p className="form-error" role="alert">
            {save.error instanceof Error
              ? save.error.message
              : "Could not save."}
          </p>
        )}
        <div className="detail-actions">
          <button
            type="submit"
            className="button-primary"
            disabled={!hasContact || known.checking || save.isPending}
          >
            {save.isPending
              ? "Saving…"
              : known.checking
                ? "Checking…"
                : known.match
                  ? "Link this customer"
                  : "Add customer"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
