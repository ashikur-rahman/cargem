import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { CreateLeadBody, LeadDetail } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";

/**
 * Staff capture of an enquiry (EP-LBC-003), shared by the New enquiry dialog and the
 * `/crm/leads/new` page. Every field is optional, but at least one of phone, email, first name or
 * registration is needed. The server decides whether it is a new lead or a repeat of an open one,
 * and whether it belongs to a known customer.
 */
export default function NewEnquiryForm({
  onSaved,
  onCancel,
}: {
  onSaved: (lead: LeadDetail) => void;
  onCancel?: () => void;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<Record<keyof CreateLeadBody, string>>({
    firstName: "",
    lastName: "",
    email: "",
    phone: "",
    vehicleRegistration: "",
    sourceCode: "",
  });
  const [localError, setLocalError] = useState<string | null>(null);

  const create = useMutation({
    mutationFn: () => {
      const body: CreateLeadBody = {};
      for (const [key, value] of Object.entries(form)) {
        if (value.trim()) body[key as keyof CreateLeadBody] = value.trim();
      }
      return crmApi.createLead(body);
    },
    onSuccess: (lead) => {
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onSaved(lead);
    },
  });

  function field(key: keyof CreateLeadBody) {
    return {
      id: `enquiry-${key}`,
      value: form[key],
      onChange: (e: { target: { value: string } }) =>
        setForm({ ...form, [key]: e.target.value }),
    };
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLocalError(null);
    if (
      !form.phone.trim() &&
      !form.email.trim() &&
      !form.firstName.trim() &&
      !form.vehicleRegistration.trim()
    ) {
      setLocalError(
        "Enter at least a phone number, an email, a first name or a registration.",
      );
      return;
    }
    create.mutate();
  }

  const apiError = create.error instanceof ApiError ? create.error : null;

  return (
    <form onSubmit={onSubmit} noValidate>
      <p className="text-subtle">
        A known customer is matched by email or phone. An enquiry with neither
        is kept without a customer.
      </p>
      <div className="form-grid">
        <div className="field">
          <label htmlFor="enquiry-firstName">First name</label>
          <input autoComplete="off" {...field("firstName")} />
        </div>
        <div className="field">
          <label htmlFor="enquiry-lastName">Last name</label>
          <input autoComplete="off" {...field("lastName")} />
        </div>
        <div className="field">
          <label htmlFor="enquiry-email">Email</label>
          <input
            type="email"
            autoCapitalize="none"
            autoComplete="off"
            {...field("email")}
          />
        </div>
        <div className="field">
          <label htmlFor="enquiry-phone">Phone</label>
          <input type="tel" autoComplete="off" {...field("phone")} />
        </div>
        <div className="field">
          <label htmlFor="enquiry-vehicleRegistration">
            Vehicle registration
          </label>
          <input
            autoCapitalize="characters"
            autoComplete="off"
            {...field("vehicleRegistration")}
          />
          <p className="field-hint">
            Kept as captured. It is linked to stock only on an exact match.
          </p>
        </div>
        <div className="field">
          <label htmlFor="enquiry-sourceCode">Source code</label>
          <input
            autoCapitalize="characters"
            aria-describedby="enquiry-source-hint"
            {...field("sourceCode")}
          />
          <p id="enquiry-source-hint" className="field-hint">
            For example AUTOTRADER, WEBSITE or PHONE. Left empty, the source is
            OTHER.
          </p>
        </div>
      </div>

      {(localError || apiError) && (
        <div className="form-error" role="alert">
          <p>{localError ?? apiError?.message}</p>
          {apiError?.fieldErrors.map((f) => (
            <p key={f.field}>
              {f.field}: {f.message}
            </p>
          ))}
        </div>
      )}

      <div className="detail-actions">
        <button
          type="submit"
          className="button-primary"
          disabled={create.isPending}
        >
          {create.isPending ? "Saving…" : "Save enquiry"}
        </button>
        {onCancel && (
          <button type="button" className="button-secondary" onClick={onCancel}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}
