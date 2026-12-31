import { useMutation, useQuery } from "@tanstack/react-query";
import { type FormEvent, useEffect, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { activitiesApi } from "@/features/crm/activities";
import { type WhatsAppMatch, type WhatsAppWaiting, waApi } from "./api";

const NEW = "new";

/**
 * Whose chat it is (EP-WA-009), for those who may assign leads: a customer who has the number, one
 * found by search, or a new one. The chat goes on that customer's open lead, or on a new lead.
 */
export default function MatchDialog({
  title,
  conversationId,
  note,
  candidates,
  onClose,
  onPlaced,
}: {
  title: string;
  conversationId: string;
  note: string;
  candidates: WhatsAppWaiting["candidates"];
  onClose: () => void;
  onPlaced: (leadPublicId: string) => void;
}) {
  const [q, setQ] = useState("");
  const [term, setTerm] = useState("");
  const [chosen, setChosen] = useState("");
  useEffect(() => {
    const t = window.setTimeout(() => setTerm(q.trim()), 250);
    return () => window.clearTimeout(t);
  }, [q]);
  const found = useQuery({
    queryKey: ["crm", "diary-customers", term],
    queryFn: () => activitiesApi.findCustomers(term),
    enabled: term.length >= 2,
  });
  const place = useMutation({
    mutationFn: (body: WhatsAppMatch) => waApi.match(conversationId, body),
    onSuccess: (placed) => onPlaced(placed.leadPublicId),
  });
  const known = new Set(candidates.map((c) => c.customerPublicId));
  const options = [
    ...candidates.map((c) => ({
      id: c.customerPublicId,
      name: c.name,
      hint:
        c.openLeads === 0
          ? "has this number, no open lead"
          : `has this number, ${c.openLeads} open ${c.openLeads === 1 ? "lead" : "leads"}`,
    })),
    ...(found.data ?? [])
      .filter((c) => !known.has(c.publicId))
      .map((c) => ({ id: c.publicId, name: c.name, hint: c.phone ?? c.email ?? "" })),
  ];

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!chosen || place.isPending) return;
    place.mutate(chosen === NEW ? { newCustomer: true } : { customerPublicId: chosen });
  }

  return (
    <Dialog open title={title} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <p className="text-muted">{note}</p>
        <div className="field">
          <label htmlFor="wa-find">Find a customer</label>
          <input
            id="wa-find"
            value={q}
            autoComplete="off"
            placeholder="Name, phone, email or registration"
            onChange={(e) => setQ(e.target.value)}
          />
        </div>
        <fieldset className="wa-options">
          <legend>Whose chat is it?</legend>
          {options.map((o) => (
            <label key={o.id}>
              <input
                type="radio"
                name="wa-customer"
                checked={chosen === o.id}
                onChange={() => setChosen(o.id)}
              />
              {o.name}
              <span className="text-subtle">{o.hint}</span>
            </label>
          ))}
          <label>
            <input
              type="radio"
              name="wa-customer"
              checked={chosen === NEW}
              onChange={() => setChosen(NEW)}
            />
            Someone new
            <span className="text-subtle">makes a customer and a lead</span>
          </label>
        </fieldset>
        {place.error && (
          <p className="form-error" role="alert">
            {place.error.message}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-primary" disabled={!chosen || place.isPending}>
            {place.isPending ? "Saving…" : "Put the chat there"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
