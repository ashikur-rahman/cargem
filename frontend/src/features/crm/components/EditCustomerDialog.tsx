import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { CustomerDetail, UpdateCustomerBody } from "@/features/crm/types";
import Dialog from "@/components/ui/Dialog";
import type { FoundAddress } from "@/features/crm/address";
import PostcodeLookup from "./PostcodeLookup";

type Field = Exclude<keyof UpdateCustomerBody, "version" | "country">;

const FIELDS: {
  key: Field;
  label: string;
  type?: string;
  autoComplete?: string;
}[] = [
  { key: "title", label: "Title", autoComplete: "honorific-prefix" },
  { key: "firstName", label: "First name", autoComplete: "given-name" },
  { key: "middleName", label: "Middle name", autoComplete: "additional-name" },
  { key: "lastName", label: "Last name", autoComplete: "family-name" },
  { key: "companyName", label: "Company", autoComplete: "organization" },
  { key: "email", label: "Email", type: "email", autoComplete: "email" },
  { key: "mobile", label: "Mobile", type: "tel", autoComplete: "tel" },
  { key: "telephone", label: "Telephone", type: "tel" },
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
 * Fill in or correct a customer's details (EP-CUST-003, ADR-104). With customers.edit_details every
 * field is open. With `fillOnly` (customers.manage alone, a Sales Executive: ADR-115) only the blank
 * fields can be typed in; the recorded ones are shown locked. The server enforces both.
 */
export default function EditCustomerDialog({
  customer,
  open,
  onClose,
  fillOnly = false,
}: {
  customer: CustomerDetail;
  open: boolean;
  onClose: () => void;
  fillOnly?: boolean;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<Record<Field, string>>(() => {
    const out = {} as Record<Field, string>;
    for (const f of FIELDS)
      out[f.key] =
        (customer[f.key as keyof CustomerDetail] as string | undefined) ?? "";
    return out;
  });

  // Fields that already hold a value when the dialog opens; locked in fill-only mode.
  const [recorded] = useState<Set<Field>>(
    () =>
      new Set(
        FIELDS.filter((f) => form[f.key].trim() !== "").map((f) => f.key),
      ),
  );
  const locked = (key: Field) => fillOnly && recorded.has(key);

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
      // The documents card decides from the customer's email and mobile whether it can send.
      void queryClient.invalidateQueries({ queryKey: ["documents"] });
      onClose();
    },
  });

  function pick(a: FoundAddress) {
    const picked: Partial<Record<Field, string>> = {
      addressLine1: a.addressLine1 ?? "",
      addressLine2: a.addressLine2 ?? "",
      city: a.town ?? "",
      county: a.county ?? "",
      postcode: a.postcode ?? form.postcode,
    };
    const next = { ...form };
    for (const [k, v] of Object.entries(picked) as [Field, string][]) {
      if (!locked(k)) next[k] = v;
    }
    setForm(next);
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    save.mutate();
  }

  return (
    <Dialog
      open={open}
      title={
        fillOnly ? "Add missing customer details" : "Edit customer details"
      }
      onClose={onClose}
    >
      <form onSubmit={onSubmit} noValidate>
        {fillOnly && (
          <p className="text-subtle">
            Fill in what the enquiry did not give. Details already recorded can
            only be corrected by a sales manager.
          </p>
        )}
        <div className="form-grid">
          {FIELDS.map((f) =>
            f.key === "postcode" ? (
              <PostcodeLookup
                key={f.key}
                id={`edit-${f.key}`}
                value={form.postcode}
                readOnly={locked("postcode")}
                onChange={(v) => setForm({ ...form, postcode: v })}
                onPick={pick}
              />
            ) : (
              <div className="field" key={f.key}>
                <label htmlFor={`edit-${f.key}`}>{f.label}</label>
                <input
                  id={`edit-${f.key}`}
                  type={f.type ?? "text"}
                  autoComplete={f.autoComplete}
                  value={form[f.key]}
                  readOnly={locked(f.key)}
                  aria-readonly={locked(f.key) || undefined}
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
            disabled={save.isPending}
          >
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
