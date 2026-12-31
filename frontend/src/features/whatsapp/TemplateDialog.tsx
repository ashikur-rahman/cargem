import { useQuery } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { type WhatsAppTemplate, waApi } from "./api";
import { preview, readable } from "./chat";

/** Choose a template Meta approved, fill in its parts and see it as the customer will (ADR-161). */
export default function TemplateDialog({
  known,
  sending,
  error,
  onClose,
  onSend,
}: {
  /** What Cargem knows for the parts of a template, by their names. It can be changed before sending. */
  known: Record<string, string>;
  sending: boolean;
  error?: string | undefined;
  onClose: () => void;
  onSend: (template: WhatsAppTemplate, values: string[]) => void;
}) {
  const templates = useQuery({
    queryKey: ["whatsapp", "templates"],
    queryFn: () => waApi.templates(),
    staleTime: 60_000,
  });
  const [chosen, setChosen] = useState("");
  const [values, setValues] = useState<string[]>([]);
  const key = (t: WhatsAppTemplate) => `${t.name}/${t.language}`;
  const template = templates.data?.find((t) => key(t) === chosen);
  const complete = !!template && template.placeholders.every((_p, i) => values[i]?.trim());

  function submit(e: FormEvent) {
    e.preventDefault();
    if (template && complete && !sending) onSend(template, values);
  }

  return (
    <Dialog open title="Send a template" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        {templates.isLoading && <p className="text-subtle">Loading templates…</p>}
        {templates.isError && (
          <p className="form-error" role="alert">
            {templates.error.message}
          </p>
        )}
        {templates.data?.length === 0 && (
          <p className="notice" role="status">
            Meta has not approved a template Cargem can use yet. An administrator creates them in
            Meta's WhatsApp Manager.
          </p>
        )}
        {!!templates.data?.length && (
          <div className="field">
            <label htmlFor="wa-template">Template</label>
            <select
              id="wa-template"
              value={chosen}
              onChange={(e) => {
                const next = templates.data.find((t) => key(t) === e.target.value);
                setChosen(e.target.value);
                setValues(next?.placeholders.map((name) => known[name] ?? "") ?? []);
              }}
            >
              <option value="">Choose…</option>
              {templates.data.map((t) => (
                <option key={key(t)} value={key(t)}>
                  {readable(t.name)} ({t.language})
                </option>
              ))}
            </select>
          </div>
        )}
        {template?.placeholders.map((name, i) => (
          <div className="field" key={name}>
            <label htmlFor={`wa-value-${i}`}>
              {/^\d+$/.test(name) ? `Part ${name}` : readable(name)}
            </label>
            <input
              id={`wa-value-${i}`}
              maxLength={1000}
              value={values[i] ?? ""}
              onChange={(e) => {
                const next = template.placeholders.map((_p, at) => values[at] ?? "");
                next[i] = e.target.value;
                setValues(next);
              }}
            />
          </div>
        ))}
        {template && (
          <div className="wa-preview" aria-live="polite">
            <p className="field-label">The customer reads</p>
            <p className="chat-message is-mine chat-message-body">{preview(template, values)}</p>
          </div>
        )}
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-primary" disabled={!complete || sending}>
            {sending ? "Sending…" : "Send"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
