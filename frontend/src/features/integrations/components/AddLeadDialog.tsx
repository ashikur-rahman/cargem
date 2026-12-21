import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import { sourcesApi } from "@/features/crm/sources";
import { emailIntakeApi } from "@/features/integrations/api";
import { guessSource } from "@/features/integrations/source-guess";
import type { AddLeadBody, IngestionDetail } from "@/features/integrations/types";

type Field = "firstName" | "lastName" | "email" | "phone" | "vehicleRegistration";

const FIELDS: { key: Field; label: string; type?: string }[] = [
  { key: "firstName", label: "First name" },
  { key: "lastName", label: "Last name" },
  { key: "email", label: "Email", type: "email" },
  { key: "phone", label: "Phone", type: "tel" },
  { key: "vehicleRegistration", label: "Registration" },
];

/**
 * Add as lead (EP-MAIL-008, ADR-109): a reviewer makes a lead from an email the reader could not,
 * starting from whatever the reader found. The email's text goes on the lead's timeline.
 */
export default function AddLeadDialog({
  detail,
  open,
  onClose,
}: {
  detail: IngestionDetail;
  open: boolean;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const sources = useQuery({ queryKey: ["crm", "source-health"], queryFn: () => sourcesApi.health() });
  const x = detail.extracted;
  const [form, setForm] = useState<Record<Field, string>>({
    firstName: x?.firstName ?? "",
    lastName: x?.lastName ?? "",
    email: x?.email ?? "",
    phone: x?.phone ?? "",
    vehicleRegistration: x?.vehicleRegistration ?? "",
  });
  const [source, setSource] = useState(() => guessSource(detail.item.parserSource, detail.sender));
  const [problem, setProblem] = useState<string | null>(null);

  const save = useMutation({
    mutationFn: () => {
      const body: AddLeadBody = { sourceCode: source };
      for (const f of FIELDS) if (form[f.key].trim()) body[f.key] = form[f.key].trim();
      return emailIntakeApi.addLead(detail.item.id, body);
    },
    onSuccess: (item) => {
      void queryClient.invalidateQueries({ queryKey: ["integrations", "email"] });
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
      // ADR-135: a known customer's email may join their open lead; the lead page then says so.
      if (item.leadPublicId)
        navigate(`/crm/leads/${item.leadPublicId}?outcome=${item.leadOutcome ?? "CREATED"}`);
    },
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!form.firstName.trim() && !form.lastName.trim() && !form.email.trim() && !form.phone.trim()) {
      setProblem("Give at least a name, an email address or a phone number.");
      return;
    }
    if (!source) {
      setProblem("Choose where the lead came from.");
      return;
    }
    setProblem(null);
    save.mutate();
  }

  return (
    <Dialog open={open} title="Add as lead" onClose={onClose}>
      <form onSubmit={onSubmit} noValidate>
        <p className="text-muted">
          Check what was read from the email and fill in anything missing. The email itself is kept on
          the lead.
        </p>
        <div className="form-grid">
          {FIELDS.map((f) => (
            <div className="field" key={f.key}>
              <label htmlFor={`add-${f.key}`}>{f.label}</label>
              <input
                id={`add-${f.key}`}
                type={f.type ?? "text"}
                value={form[f.key]}
                onChange={(e) => setForm({ ...form, [f.key]: e.target.value })}
              />
            </div>
          ))}
          <div className="field">
            <label htmlFor="add-source">Lead source</label>
            <select id="add-source" value={source} onChange={(e) => setSource(e.target.value)}>
              <option value="">Choose…</option>
              {(sources.data ?? []).map((s) => (
                <option key={s.code} value={s.code}>
                  {s.label}
                </option>
              ))}
            </select>
          </div>
        </div>
        {(problem || save.isError) && (
          <p className="form-error" role="alert">
            {problem ?? (save.error instanceof Error ? save.error.message : "Could not add the lead.")}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-primary" disabled={save.isPending}>
            {save.isPending ? "Adding…" : "Add lead"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
