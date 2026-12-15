import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import type { CreateLeadBody } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";

/**
 * Staff capture of an enquiry (EP-LEAD-003). Every field is optional, but at least one of phone,
 * email, first name or registration is needed. The server decides whether the enquiry is a new lead
 * or a repeat of an open one, and whether it belongs to a known customer; this page only shows the
 * answer.
 */
export default function NewLeadPage() {
  const navigate = useNavigate();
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
      navigate(`/crm/leads/${lead.publicId}?outcome=${lead.outcome ?? "CREATED"}`);
    },
  });

  function field(key: keyof CreateLeadBody) {
    return {
      id: key,
      value: form[key],
      onChange: (e: { target: { value: string } }) => setForm({ ...form, [key]: e.target.value }),
    };
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLocalError(null);
    if (!form.phone.trim() && !form.email.trim() && !form.firstName.trim() && !form.vehicleRegistration.trim()) {
      setLocalError("Enter at least a phone number, an email, a first name or a registration.");
      return;
    }
    create.mutate();
  }

  const apiError = create.error instanceof ApiError ? create.error : null;

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>New enquiry</h1>
          <p className="page-subtitle">
            A known customer is matched by email or phone. An enquiry with neither is kept without a
            customer.
          </p>
        </div>
        <Link to="/crm/leads" className="button-ghost">
          Cancel
        </Link>
      </header>

      <form className="card" onSubmit={onSubmit} noValidate>
        <div className="field">
          <label htmlFor="firstName">First name</label>
          <input {...field("firstName")} />
        </div>
        <div className="field">
          <label htmlFor="lastName">Last name</label>
          <input {...field("lastName")} />
        </div>
        <div className="field">
          <label htmlFor="email">Email</label>
          <input type="email" autoCapitalize="none" {...field("email")} />
        </div>
        <div className="field">
          <label htmlFor="phone">Phone</label>
          <input type="tel" {...field("phone")} />
        </div>
        <div className="field">
          <label htmlFor="vehicleRegistration">Vehicle registration</label>
          <input autoCapitalize="characters" {...field("vehicleRegistration")} />
          <p className="field-hint">Kept as captured. It is linked to stock only on an exact match.</p>
        </div>
        <div className="field">
          <label htmlFor="sourceCode">Source code</label>
          <input autoCapitalize="characters" aria-describedby="source-hint" {...field("sourceCode")} />
          <p id="source-hint" className="field-hint">
            For example AUTOTRADER, WEBSITE or PHONE. Left empty, the source is OTHER.
          </p>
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

        <div className="button-row">
          <button type="submit" className="button-primary" disabled={create.isPending}>
            {create.isPending ? "Saving…" : "Save enquiry"}
          </button>
        </div>
      </form>
    </main>
  );
}
