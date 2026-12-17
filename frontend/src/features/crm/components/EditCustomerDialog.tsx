import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { CustomerDetail, UpdateCustomerBody } from "@/features/crm/types";
import Dialog from "@/components/ui/Dialog";
import PostcodeLookup from "./PostcodeLookup";

type Field = Exclude<keyof UpdateCustomerBody, "version" | "country">;

const FIELDS: { key: Field; label: string; type?: string; autoComplete?: string }[] = [
  { key: "title", label: "Title", autoComplete: "honorific-prefix" },
  { key: "firstName", label: "First name", autoComplete: "given-name" },
  { key: "middleName", label: "Middle name", autoComplete: "additional-name" },
  { key: "lastName", label: "Last name", autoComplete: "family-name" },
  { key: "companyName", label: "Company", autoComplete: "organization" },
  { key: "email", label: "Email", type: "email", autoComplete: "email" },
  { key: "mobile", label: "Mobile", type: "tel", autoComplete: "tel" },
  { key: "telephone", label: "Telephone", type: "tel" },
  { key: "addressLine1", label: "Address line 1", autoComplete: "address-line1" },
  { key: "addressLine2", label: "Address line 2", autoComplete: "address-line2" },
  { key: "city", label: "Town or city", autoComplete: "address-level2" },
  { key: "county", label: "County", autoComplete: "address-level1" },
  { key: "postcode", label: "Postcode", autoComplete: "postal-code" },
];

/**
 * Fill in or correct a customer's details (EP-CUST-003, ADR-104). Shown only with
 * customers.edit_details; the server refuses everyone else whatever this shows.
 */
export default function EditCustomerDialog({
  customer,
  open,
  onClose,
}: {
  customer: CustomerDetail;
  open: boolean;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<Record<Field, string>>(() => {
    const out = {} as Record<Field, string>;
    for (const f of FIELDS) out[f.key] = (customer[f.key as keyof CustomerDetail] as string | undefined) ?? "";
    return out;
  });

  const save = useMutation({
    mutationFn: () => {
      const body: UpdateCustomerBody = { version: customer.version };
      if (customer.country) body.country = customer.country;
      for (const f of FIELDS) {
        const value = form[f.key].trim();
        if (value) body[f.key] = value;
      }
      return crmApi.updateCustomer(customer.publicId, body);
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(["crm", "customer", customer.publicId], updated);
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    save.mutate();
  }

  return (
    <Dialog open={open} title="Edit customer details" onClose={onClose}>
      <form onSubmit={onSubmit} noValidate>
        <PostcodeLookup
          initial={form.postcode}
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
        <div className="form-grid">
          {FIELDS.map((f) => (
            <div className="field" key={f.key}>
              <label htmlFor={`edit-${f.key}`}>{f.label}</label>
              <input
                id={`edit-${f.key}`}
                type={f.type ?? "text"}
                autoComplete={f.autoComplete}
                value={form[f.key]}
                onChange={(e) => setForm({ ...form, [f.key]: e.target.value })}
              />
            </div>
          ))}
        </div>
        {save.isError && (
          <p className="form-error" role="alert">
            {save.error instanceof Error ? save.error.message : "Could not save."}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-primary" disabled={save.isPending}>
            {save.isPending ? "Saving…" : "Save details"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
