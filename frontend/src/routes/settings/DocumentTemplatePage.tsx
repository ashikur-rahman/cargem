import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  contentOf,
  FIELD_TYPE_LABEL,
  templatesApi,
  TRIGGER_LABEL,
  type FieldType,
  type TemplateContent,
  type TemplateDetail,
  type TemplateField,
} from "@/features/documents/api";
import DocumentBlocks from "@/features/documents/DocumentBlocks";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { P, useCan } from "@/lib/permissions";
import "@/styles/documents.css";

const TYPES: FieldType[] = [
  "TEXT",
  "MULTILINE",
  "MONEY",
  "INTEGER",
  "PERCENT",
  "DATE",
  "CHOICE",
];

/** Waits until a value has stopped changing, so the preview is not asked for on every keystroke. */
function useSettled<T>(value: T, ms = 300): T {
  const [settled, setSettled] = useState(value);
  useEffect(() => {
    const t = window.setTimeout(() => setSettled(value), ms);
    return () => window.clearTimeout(t);
  }, [value, ms]);
  return settled;
}

/** A staff field as the salesperson will fill it: the input suits the type. */
function FieldInput({
  field,
  value,
  onChange,
  error,
}: {
  field: TemplateField;
  value: string;
  onChange: (v: string) => void;
  error?: string | undefined;
}) {
  const id = `fv-${field.key}`;
  const common = {
    id,
    value,
    "aria-invalid": error ? true : undefined,
  } as const;
  return (
    <div className="field">
      <label htmlFor={id}>
        {field.label}
        {!field.required && <span className="text-subtle"> (optional)</span>}
      </label>
      {field.type === "MULTILINE" ? (
        <textarea
          {...common}
          rows={3}
          onChange={(e) => onChange(e.target.value)}
        />
      ) : field.type === "CHOICE" ? (
        <select {...common} onChange={(e) => onChange(e.target.value)}>
          <option value="">Choose…</option>
          {(field.choices ?? []).map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>
      ) : (
        <input
          {...common}
          type={field.type === "DATE" ? "date" : "text"}
          inputMode={
            ["MONEY", "INTEGER", "PERCENT"].includes(field.type)
              ? "decimal"
              : undefined
          }
          onChange={(e) => onChange(e.target.value)}
        />
      )}
      {error && <p className="field-error">{error}</p>}
    </div>
  );
}

function FieldRow({
  field,
  editable,
  onChange,
  onRemove,
}: {
  field: TemplateField;
  editable: boolean;
  onChange: (f: TemplateField) => void;
  onRemove: () => void;
}) {
  return (
    <tr>
      <td>
        <input
          aria-label="Field key"
          value={field.key}
          disabled={!editable}
          onChange={(e) =>
            onChange({
              ...field,
              key: e.target.value.replace(/[^A-Za-z0-9]/g, ""),
            })
          }
        />
      </td>
      <td>
        <input
          aria-label="Label"
          value={field.label}
          disabled={!editable}
          onChange={(e) => onChange({ ...field, label: e.target.value })}
        />
      </td>
      <td>
        <select
          aria-label="Type"
          value={field.type}
          disabled={!editable}
          onChange={(e) =>
            onChange({ ...field, type: e.target.value as FieldType })
          }
        >
          {TYPES.map((t) => (
            <option key={t} value={t}>
              {FIELD_TYPE_LABEL[t]}
            </option>
          ))}
        </select>
        {field.type === "CHOICE" && (
          <input
            aria-label="Options, separated by commas"
            placeholder="Options, comma separated"
            value={(field.choices ?? []).join(", ")}
            disabled={!editable}
            onChange={(e) =>
              onChange({
                ...field,
                choices: e.target.value
                  .split(",")
                  .map((c) => c.trim())
                  .filter(Boolean),
              })
            }
          />
        )}
      </td>
      <td className="tpl-center">
        <input
          type="checkbox"
          aria-label="Required"
          checked={field.required}
          disabled={!editable}
          onChange={(e) => onChange({ ...field, required: e.target.checked })}
        />
      </td>
      <td>
        {editable && (
          <button type="button" className="button-ghost" onClick={onRemove}>
            Remove
          </button>
        )}
      </td>
    </tr>
  );
}

function Editor({ t }: { t: TemplateDetail }) {
  const canManage = useCan(P.documentsManageTemplates);
  const queryClient = useQueryClient();
  const [draft, setDraft] = useState<TemplateContent>(() =>
    contentOf(t.current),
  );
  const [values, setValues] = useState<Record<string, string>>({});
  const [saved, setSaved] = useState<string | null>(null);
  const bodyRef = useRef<HTMLTextAreaElement>(null);
  const isDocument = t.kind === "DOCUMENT";
  const dirty =
    JSON.stringify({ ...draft, changeNote: null }) !==
    JSON.stringify(contentOf(t.current));

  const settledDraft = useSettled(draft);
  const settledValues = useSettled(values);
  const preview = useQuery({
    queryKey: ["documents", "preview", t.id, settledDraft, settledValues],
    queryFn: () => templatesApi.preview(t.id, settledDraft, settledValues),
    placeholderData: (prev) => prev,
  });

  const save = useMutation({
    mutationFn: () =>
      templatesApi.update(t.id, { version: t.version, content: draft }),
    onSuccess: (next) => {
      queryClient.setQueryData(["documents", "template", t.id], next);
      void queryClient.invalidateQueries({
        queryKey: ["documents", "templates"],
      });
      void queryClient.invalidateQueries({
        queryKey: ["documents", "versions", t.id],
      });
      setDraft(contentOf(next.current));
      setSaved(`Saved as version ${next.current.versionNo}.`);
    },
  });
  const toggle = useMutation({
    mutationFn: () =>
      templatesApi.update(t.id, { version: t.version, active: !t.active }),
    onSuccess: (next) => {
      queryClient.setQueryData(["documents", "template", t.id], next);
      void queryClient.invalidateQueries({
        queryKey: ["documents", "templates"],
      });
    },
  });

  const insert = (key: string) => {
    const el = bodyRef.current;
    const token = `{{${key}}}`;
    if (!el) {
      setDraft((d) => ({ ...d, body: d.body + token }));
      return;
    }
    const start = el.selectionStart ?? draft.body.length;
    const end = el.selectionEnd ?? start;
    const body = draft.body.slice(0, start) + token + draft.body.slice(end);
    setDraft((d) => ({ ...d, body }));
    window.requestAnimationFrame(() => {
      el.focus();
      el.setSelectionRange(start + token.length, start + token.length);
    });
  };

  const fieldErrors = useMemo(() => {
    const m: Record<string, string> = {};
    (preview.data?.problems ?? []).forEach((p) => {
      if (p.field) m[p.field] = p.message;
    });
    return m;
  }, [preview.data]);
  const templateProblems = (preview.data?.problems ?? []).filter(
    (p) => !p.field,
  );
  const staffFields = draft.fields;

  return (
    <div className="tpl-layout">
      <section className="card tpl-editor" aria-labelledby="tpl-edit">
        <div className="card-heading">
          <h2 id="tpl-edit">{canManage ? "Edit template" : "Template"}</h2>
          {canManage && (
            <button
              type="button"
              className="button-secondary"
              disabled={toggle.isPending}
              onClick={() => toggle.mutate()}
            >
              {t.active ? "Deactivate" : "Activate"}
            </button>
          )}
        </div>

        <div className="field">
          <label htmlFor="tpl-subject">
            {isDocument ? "Title" : "Email subject"}
          </label>
          <input
            id="tpl-subject"
            value={draft.subject ?? ""}
            disabled={!canManage}
            onChange={(e) => setDraft({ ...draft, subject: e.target.value })}
          />
        </div>

        <div className="field">
          <label htmlFor="tpl-body">Body</label>
          <p className="field-hint">
            A blank line starts a new paragraph. Start a line with{" "}
            <code># </code> for a heading or <code>- </code> for a bullet; wrap
            words in <code>**</code> for bold.
          </p>
          <textarea
            id="tpl-body"
            ref={bodyRef}
            className="tpl-body"
            rows={16}
            value={draft.body}
            disabled={!canManage}
            onChange={(e) => setDraft({ ...draft, body: e.target.value })}
          />
        </div>

        {canManage && (
          <div className="tpl-insert">
            <span className="field-label">Insert a field</span>
            <div className="chip-list">
              {t.systemFields.map((s) => (
                <button
                  key={s.key}
                  type="button"
                  className="tpl-chip"
                  title={`Filled by the system, e.g. ${s.sample}`}
                  onClick={() => insert(s.key)}
                >
                  {s.label}
                </button>
              ))}
              {staffFields
                .filter((f) => f.key)
                .map((f) => (
                  <button
                    key={f.key}
                    type="button"
                    className="tpl-chip tpl-chip-staff"
                    title="Completed by the salesperson"
                    onClick={() => insert(f.key)}
                  >
                    {f.label || f.key}
                  </button>
                ))}
            </div>
          </div>
        )}

        <div className="field">
          <span className="field-label">Fields the salesperson completes</span>
          {staffFields.length === 0 && (
            <p className="text-subtle">
              None. Everything in this template is filled by the system.
            </p>
          )}
          {staffFields.length > 0 && (
            <table className="tpl-fields">
              <thead>
                <tr>
                  <th scope="col">Key</th>
                  <th scope="col">Label</th>
                  <th scope="col">Type</th>
                  <th scope="col">Required</th>
                  <th scope="col">
                    <span className="visually-hidden">Remove</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {staffFields.map((f, i) => (
                  <FieldRow
                    key={i}
                    field={f}
                    editable={canManage}
                    onChange={(nf) =>
                      setDraft({
                        ...draft,
                        fields: staffFields.map((x, j) => (j === i ? nf : x)),
                      })
                    }
                    onRemove={() =>
                      setDraft({
                        ...draft,
                        fields: staffFields.filter((_, j) => j !== i),
                      })
                    }
                  />
                ))}
              </tbody>
            </table>
          )}
          {canManage && (
            <button
              type="button"
              className="button-secondary tpl-add"
              onClick={() =>
                setDraft({
                  ...draft,
                  fields: [
                    ...staffFields,
                    {
                      key: `field${staffFields.length + 1}`,
                      label: "",
                      type: "TEXT",
                      required: true,
                    },
                  ],
                })
              }
            >
              Add a field
            </button>
          )}
        </div>

        {isDocument && (
          <fieldset className="tpl-behaviour">
            <legend>What the customer does</legend>
            <label className="tpl-radio">
              <input
                type="radio"
                name="tpl-response"
                checked={
                  !draft.acknowledgementRequired && !draft.signatureRequired
                }
                disabled={!canManage}
                onChange={() =>
                  setDraft({
                    ...draft,
                    acknowledgementRequired: false,
                    signatureRequired: false,
                  })
                }
              />
              Reads it (information only)
            </label>
            <label className="tpl-radio">
              <input
                type="radio"
                name="tpl-response"
                checked={draft.acknowledgementRequired}
                disabled={!canManage}
                onChange={() =>
                  setDraft({
                    ...draft,
                    acknowledgementRequired: true,
                    signatureRequired: false,
                  })
                }
              />
              Acknowledges it
            </label>
            <label className="tpl-radio">
              <input
                type="radio"
                name="tpl-response"
                checked={draft.signatureRequired}
                disabled={!canManage}
                onChange={() =>
                  setDraft({
                    ...draft,
                    acknowledgementRequired: false,
                    signatureRequired: true,
                  })
                }
              />
              Signs it
            </label>
            {(draft.acknowledgementRequired || draft.signatureRequired) && (
              <div className="field">
                <label htmlFor="tpl-consent">
                  Consent sentence the customer ticks
                </label>
                <textarea
                  id="tpl-consent"
                  rows={3}
                  value={draft.consentText ?? ""}
                  disabled={!canManage}
                  onChange={(e) =>
                    setDraft({ ...draft, consentText: e.target.value })
                  }
                />
              </div>
            )}
            <div className="field tpl-days">
              <label htmlFor="tpl-days">Link stays valid for (days)</label>
              <input
                id="tpl-days"
                type="number"
                min={1}
                max={90}
                value={draft.linkValidDays ?? ""}
                disabled={!canManage}
                onChange={(e) =>
                  setDraft({
                    ...draft,
                    linkValidDays: e.target.value
                      ? Number(e.target.value)
                      : null,
                  })
                }
              />
            </div>
          </fieldset>
        )}

        {canManage && (
          <div className="tpl-save">
            <div className="field">
              <label htmlFor="tpl-note">What changed (optional)</label>
              <input
                id="tpl-note"
                value={draft.changeNote ?? ""}
                onChange={(e) =>
                  setDraft({ ...draft, changeNote: e.target.value })
                }
              />
            </div>
            {save.isError && (
              <p className="form-error" role="alert">
                {save.error instanceof ApiError
                  ? save.error.message
                  : "The template could not be saved."}
              </p>
            )}
            {saved && !dirty && (
              <p className="form-notice" role="status">
                {saved}
              </p>
            )}
            <div className="button-row">
              <button
                type="button"
                className="button-primary"
                disabled={!dirty || save.isPending}
                onClick={() => {
                  setSaved(null);
                  save.mutate();
                }}
              >
                {save.isPending
                  ? "Saving…"
                  : `Save as version ${t.current.versionNo + 1}`}
              </button>
              {dirty && (
                <button
                  type="button"
                  className="button-ghost"
                  onClick={() => setDraft(contentOf(t.current))}
                >
                  Discard changes
                </button>
              )}
            </div>
          </div>
        )}
      </section>

      <section className="card tpl-preview" aria-labelledby="tpl-preview">
        <div className="card-heading">
          <h2 id="tpl-preview">Preview</h2>
          <span className="text-subtle">As the customer receives it</span>
        </div>
        {staffFields.length > 0 && (
          <div className="tpl-dynamic">
            <p className="tpl-eyebrow">
              Dynamic fields: the salesperson must complete
            </p>
            {staffFields
              .filter((f) => f.key)
              .map((f) => (
                <FieldInput
                  key={f.key}
                  field={f}
                  value={values[f.key] ?? ""}
                  error={values[f.key] ? fieldErrors[f.key] : undefined}
                  onChange={(v) => setValues({ ...values, [f.key]: v })}
                />
              ))}
          </div>
        )}
        {preview.isError && (
          <ErrorState
            message="The preview could not be produced."
            onRetry={() => void preview.refetch()}
          />
        )}
        {preview.data && (
          <>
            {preview.data.subject && (
              <p className="tpl-subject">
                <span className="text-subtle">Subject: </span>
                {preview.data.subject}
              </p>
            )}
            <div className="doc-paper">
              <DocumentBlocks blocks={preview.data.blocks} />
            </div>
            {templateProblems.length > 0 && (
              <ul className="form-error tpl-problems" role="alert">
                {templateProblems.map((p, i) => (
                  <li key={i}>{p.message}</li>
                ))}
              </ul>
            )}
            {preview.data.complete ? (
              <span className="badge badge-success">
                Required fields completed
              </span>
            ) : (
              templateProblems.length === 0 && (
                <span className="badge badge-warning">
                  {preview.data.problems.length} field
                  {preview.data.problems.length === 1 ? "" : "s"} still to
                  complete
                </span>
              )
            )}
            <p className="text-subtle tpl-sample-note">
              System fields show sample values here; the real customer,
              salesperson and link are used when it is sent.
            </p>
          </>
        )}
      </section>
    </div>
  );
}

function History({ id }: { id: number }) {
  const [open, setOpen] = useState(false);
  const versions = useQuery({
    queryKey: ["documents", "versions", id],
    queryFn: () => templatesApi.versions(id),
    enabled: open,
  });
  return (
    <section className="card" aria-labelledby="tpl-history">
      <div className="card-heading">
        <h2 id="tpl-history">Version history</h2>
        <button
          type="button"
          className="button-ghost"
          aria-expanded={open}
          onClick={() => setOpen(!open)}
        >
          {open ? "Hide" : "Show"}
        </button>
      </div>
      {open && versions.isLoading && <TableSkeleton rows={3} columns={3} />}
      {open && versions.data && (
        <ol className="tpl-versions">
          {versions.data.versions.map((v) => (
            <li key={v.versionNo}>
              <details>
                <summary>
                  <strong>Version {v.versionNo}</strong> ·{" "}
                  {formatDate(v.createdAt)} · {v.createdBy}
                  {v.changeNote && (
                    <span className="text-subtle"> · {v.changeNote}</span>
                  )}
                </summary>
                {v.subject && (
                  <p className="tpl-subject">Subject: {v.subject}</p>
                )}
                <pre className="tpl-raw">{v.body}</pre>
              </details>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}

/** One template: edit, preview with the salesperson's fields, and its version history (EP-DOC-001…005). */
export default function DocumentTemplatePage() {
  const { templateId } = useParams<{ templateId: string }>();
  const id = Number(templateId);
  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["documents", "template", id],
    queryFn: () => templatesApi.get(id),
    enabled: Number.isFinite(id),
  });

  return (
    <main className="page">
      <p>
        <Link to="/settings/documents" className="row-link">
          ← Document templates
        </Link>
      </p>
      {isLoading && <TableSkeleton rows={6} columns={2} />}
      {isError && (
        <ErrorState
          title={
            error instanceof ApiError && error.status === 404
              ? "Template not found"
              : "Something went wrong"
          }
          message={
            error instanceof ApiError
              ? error.message
              : "Could not load the template."
          }
          requestId={
            error instanceof ApiError ? error.problem.requestId : undefined
          }
          onRetry={() => void refetch()}
        />
      )}
      {data && (
        <>
          <header className="page-header">
            <div>
              <h1>{data.name}</h1>
              <p className="page-subtitle">
                {data.kind === "DOCUMENT"
                  ? "Customer document"
                  : "Email or message"}{" "}
                · Sent when:{" "}
                {TRIGGER_LABEL[data.triggerCode] ?? data.triggerCode} · Version{" "}
                {data.current.versionNo}, by {data.current.createdBy} on{" "}
                {formatDate(data.current.createdAt)}
              </p>
            </div>
            <div className="tpl-badges">
              {data.active ? (
                <span className="badge badge-success">Active</span>
              ) : (
                <span className="badge badge-muted">Inactive</span>
              )}
            </div>
          </header>
          {data.unavailableReason && (
            <p className="form-notice" role="note">
              {data.unavailableReason}
            </p>
          )}
          <Editor key={`${data.id}-${data.current.versionNo}`} t={data} />
          <History id={data.id} />
        </>
      )}
    </main>
  );
}
