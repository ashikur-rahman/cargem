import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { CustomerDetail } from "@/features/crm/types";

const LABELS: Record<string, string> = { MOBILE: "Mobile", HOME: "Home", WORK: "Work", OTHER: "Other" };

/**
 * The customer's other phones and emails (EP-CUST-004/005, ADR-104). Everyone who may see the
 * customer sees them; adding and removing needs customers.edit_details.
 */
/** `canAdd` (customers.manage, ADR-115) adds a phone or email; removing one needs `canEdit`. */
export default function CustomerContacts({
  customer,
  canEdit,
  canAdd = canEdit,
}: {
  customer: CustomerDetail;
  canEdit: boolean;
  canAdd?: boolean;
}) {
  const queryClient = useQueryClient();
  const [kind, setKind] = useState("PHONE");
  const [label, setLabel] = useState("MOBILE");
  const [value, setValue] = useState("");
  const done = (updated: CustomerDetail) => {
    queryClient.setQueryData(["crm", "customer", customer.publicId], updated);
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
  };
  const add = useMutation({
    mutationFn: () => crmApi.addContact(customer.publicId, kind, value.trim(), label),
    onSuccess: (updated) => {
      setValue("");
      done(updated);
    },
  });
  const remove = useMutation({
    mutationFn: (id: number) => crmApi.removeContact(customer.publicId, id),
    onSuccess: done,
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (value.trim()) add.mutate();
  }

  return (
    <section className="card" aria-labelledby="contacts-title">
      <h2 id="contacts-title">Other phones and emails</h2>
      {customer.contacts.length === 0 ? (
        <p className="text-muted">None besides the main contact details.</p>
      ) : (
        <ul className="permission-list-plain" aria-label="Other phones and emails">
          {customer.contacts.map((c) => (
            <li key={c.id}>
              <span className="chip">{c.kind === "EMAIL" ? "Email" : "Phone"}</span>{" "}
              <span className="chip">{LABELS[c.label] ?? c.label}</span> {c.value}{" "}
              {canEdit && (
                <button
                  type="button"
                  className="button-ghost"
                  disabled={remove.isPending}
                  onClick={() => remove.mutate(c.id)}
                  aria-label={`Remove ${c.value}`}
                >
                  Remove
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      {canAdd && (
        <form className="toolbar" onSubmit={onSubmit} noValidate>
          <div className="toolbar-field">
            <label htmlFor="contact-kind">Type</label>
            <select id="contact-kind" value={kind} onChange={(e) => setKind(e.target.value)}>
              <option value="PHONE">Phone</option>
              <option value="EMAIL">Email</option>
            </select>
          </div>
          <div className="toolbar-field">
            <label htmlFor="contact-label">Label</label>
            <select id="contact-label" value={label} onChange={(e) => setLabel(e.target.value)}>
              {Object.entries(LABELS).map(([code, text]) => (
                <option key={code} value={code}>
                  {text}
                </option>
              ))}
            </select>
          </div>
          <div className="toolbar-field">
            <label htmlFor="contact-value">{kind === "EMAIL" ? "Email address" : "Phone number"}</label>
            <input
              id="contact-value"
              type={kind === "EMAIL" ? "email" : "tel"}
              value={value}
              onChange={(e) => setValue(e.target.value)}
            />
          </div>
          <button type="submit" className="button-secondary" disabled={add.isPending || !value.trim()}>
            Add
          </button>
        </form>
      )}
      {(add.isError || remove.isError) && (
        <p className="form-error" role="alert">
          {(add.error ?? remove.error) instanceof Error ? (add.error ?? remove.error)!.message : "That did not work."}
        </p>
      )}
    </section>
  );
}
