import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { CreateLeadBody, LeadDetail } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import { useCustomerFill } from "@/features/crm/customerFill";
import CustomerMatchNotice from "./CustomerMatchNotice";
import PostcodeLookup from "./PostcodeLookup";
import SourceSelect from "./SourceSelect";

type Key = Exclude<keyof CreateLeadBody, never>;

/** In the order of the customer form, so the two read the same (client 17 Dec). */
const TEXT_FIELDS: { key: Key; label: string; type?: string }[] = [
  { key: "title", label: "Title" },
  { key: "firstName", label: "First name" },
  { key: "middleName", label: "Middle name" },
  { key: "lastName", label: "Last name" },
  { key: "companyName", label: "Company" },
  { key: "email", label: "Email", type: "email" },
  { key: "phone", label: "Phone", type: "tel" },
  { key: "telephone", label: "Landline", type: "tel" },
  { key: "postcode", label: "Postcode" },
  { key: "addressLine1", label: "Address line 1" },
  { key: "addressLine2", label: "Address line 2" },
  { key: "city", label: "Town or city" },
  { key: "county", label: "County" },
];

const KEYS: Key[] = [
  ...TEXT_FIELDS.map((f) => f.key),
  "vehicleRegistration",
  "sourceCode",
];

/**
 * Staff capture of an enquiry (EP-LBC-003), shared by the New enquiry dialog and the
 * `/crm/leads/new` page. Every field is optional, but at least one of phone, email, first name or
 * registration is needed. The server decides whether it belongs to a known customer, and then
 * whether it goes onto that customer's open lead or opens a new one (ADR-135). When the open lead is
 * a colleague's, the form says whose and stays open: the lead itself is not the caller's to open.
 */
export default function NewEnquiryForm({
  email = "",
  phone = "",
  onSaved,
  onCancel,
}: {
  /** Of the customer it is for, when that is known; their record then fills in the rest (ADR-142). */
  email?: string | undefined;
  phone?: string | undefined;
  onSaved: (lead: LeadDetail) => void;
  onCancel?: () => void;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<Record<Key, string>>(() => {
    const out = {} as Record<Key, string>;
    for (const k of KEYS) out[k] = "";
    return { ...out, email, phone };
  });
  const known = useCustomerFill<Key>({
    form,
    setForm,
    keys: { email: "email", mobile: "phone", telephone: "telephone" },
    values: ({ publicId: _id, mobile, ...c }) => ({ ...c, phone: mobile }),
  });
  const [localError, setLocalError] = useState<string | null>(null);
  const [elsewhere, setElsewhere] = useState<string | null>(null);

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
      if (lead.outcome === "ATTACHED_ELSEWHERE") {
        setElsewhere(lead.assignedUserName ?? "");
        return;
      }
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
    setElsewhere(null);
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
      <CustomerMatchNotice {...known} />
      <div className="form-grid">
        {TEXT_FIELDS.map((f) =>
          f.key === "postcode" ? (
            <PostcodeLookup
              key={f.key}
              id="enquiry-postcode"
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
              <label htmlFor={`enquiry-${f.key}`}>{f.label}</label>
              <input
                type={f.type ?? "text"}
                autoComplete="off"
                {...field(f.key)}
              />
            </div>
          ),
        )}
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
          <label htmlFor="enquiry-sourceCode">Source</label>
          <SourceSelect
            id="enquiry-sourceCode"
            value={form.sourceCode}
            emptyLabel="Other / not known"
            onChange={(code) => setForm({ ...form, sourceCode: code })}
          />
        </div>
      </div>

      {elsewhere !== null && (
        <div className="notice" role="status">
          This customer already has an open lead
          {elsewhere ? `, held by ${elsewhere}` : ", not yet assigned"}. Your
          enquiry was added to it, with its source and registration, instead of
          opening a second lead.
        </div>
      )}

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
          disabled={known.checking || create.isPending}
        >
          {create.isPending
            ? "Saving…"
            : known.checking
              ? "Checking…"
              : "Save enquiry"}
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
