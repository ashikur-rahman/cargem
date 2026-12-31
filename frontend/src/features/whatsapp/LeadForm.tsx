import { useMutation, useQuery } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { crmApi } from "@/features/crm/api";
import { ApiError } from "@/lib/api-client";
import type { WhatsAppIntakeChat, waApi } from "./api";

/**
 * "Lead" in WhatsApp Intake (EP-WA-019, ADR-170): a customer and a lead from a chat, filled in from
 * what WhatsApp and the messages say. The server names whoever has the number or email already: then
 * the chat goes on their lead, or the person says that somebody else shares it.
 */
export default function LeadForm({
  chat: c,
  put,
  onClose,
  onKnown,
  onPlaced,
}: {
  chat: WhatsAppIntakeChat;
  put: typeof waApi.place;
  onClose: () => void;
  /** Choose an existing customer instead; `find` is what they are known by. */
  onKnown: (find: string) => void;
  onPlaced: (leadPublicId: string) => void;
}) {
  const [firstName, setFirstName] = useState(c.firstName ?? "");
  const [lastName, setLastName] = useState(c.lastName ?? "");
  const [email, setEmail] = useState("");
  const [registration, setRegistration] = useState("");
  const [assignTo, setAssignTo] = useState("");
  const options = useQuery({
    queryKey: ["crm", "lead-options"],
    queryFn: () => crmApi.options(),
    staleTime: 60_000,
  });
  const make = useMutation({
    mutationFn: (sharesNumber: boolean) =>
      put(c.chat.conversationId, {
        newCustomer: true,
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        ...(email.trim() && { email: email.trim() }),
        ...(registration.trim() && { vehicleRegistration: registration.trim() }),
        ...(assignTo && { assignTo: Number(assignTo) }),
        ...(sharesNumber && { sharesNumber }),
      }),
    onSuccess: (placed) => onPlaced(placed.leadPublicId),
  });
  const taken = make.error instanceof ApiError && make.error.code === "DUPLICATE_CUSTOMER";
  const [asked, setAsked] = useState(false);
  const unnamed = !firstName.trim() && !lastName.trim();

  function submit(e: FormEvent) {
    e.preventDefault();
    setAsked(true);
    if (!unnamed && !make.isPending) make.mutate(false);
  }

  return (
    <Dialog open title="New lead from this chat" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <dl className="wa-facts">
          <dt>WhatsApp number</dt>
          <dd>{c.chat.phone ?? "Hidden by WhatsApp"}</dd>
          <dt>Source</dt>
          <dd>WhatsApp</dd>
        </dl>
        <div className="field">
          <label htmlFor="wa-first">First name</label>
          <input
            id="wa-first"
            value={firstName}
            maxLength={80}
            autoComplete="off"
            aria-invalid={asked && unnamed}
            aria-describedby={asked && unnamed ? "wa-first-error" : undefined}
            onChange={(e) => setFirstName(e.target.value)}
          />
          {asked && unnamed && (
            <p id="wa-first-error" className="form-error" role="alert">
              Enter a first or last name.
            </p>
          )}
        </div>
        <div className="field">
          <label htmlFor="wa-last">Last name</label>
          <input
            id="wa-last"
            value={lastName}
            maxLength={80}
            autoComplete="off"
            onChange={(e) => setLastName(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="wa-reg">Registration (optional)</label>
          <input
            id="wa-reg"
            value={registration}
            maxLength={20}
            autoComplete="off"
            onChange={(e) => setRegistration(e.target.value)}
          />
          <Found value={c.registration} current={registration} onUse={setRegistration} />
        </div>
        <div className="field">
          <label htmlFor="wa-email">Email (optional)</label>
          <input
            id="wa-email"
            type="email"
            value={email}
            maxLength={254}
            autoComplete="off"
            onChange={(e) => setEmail(e.target.value)}
          />
          <Found value={c.email} current={email} onUse={setEmail} />
        </div>
        <div className="field">
          <label htmlFor="wa-assign">Salesperson</label>
          <select id="wa-assign" value={assignTo} onChange={(e) => setAssignTo(e.target.value)}>
            <option value="">By the usual rules</option>
            {(options.data?.assignees ?? []).map((a) => (
              <option key={a.id} value={String(a.id)}>
                {a.name}
              </option>
            ))}
          </select>
        </div>
        {make.error && (
          <p className="form-error" role="alert">
            {make.error.message}
          </p>
        )}
        <div className="detail-actions">
          {taken ? (
            <>
              <button
                type="button"
                className="button-primary"
                onClick={() => onKnown(email.trim() || (c.chat.phone ?? ""))}
              >
                Put it on their lead
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={make.isPending || unnamed}
                onClick={() => make.mutate(true)}
              >
                It is someone else, create it
              </button>
            </>
          ) : (
            <button type="submit" className="button-primary" disabled={make.isPending}>
              {make.isPending ? "Saving…" : "Create lead"}
            </button>
          )}
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}

/** Read in the messages, so a person takes it over or leaves it. */
function Found({
  value,
  current,
  onUse,
}: {
  value: string | undefined;
  current: string;
  onUse: (value: string) => void;
}) {
  if (!value || current === value) return null;
  return (
    <p className="wa-found">
      <span className="text-subtle">In the messages:</span>{" "}
      <button type="button" className="button-ghost" onClick={() => onUse(value)}>
        Use {value}
      </button>
    </p>
  );
}
