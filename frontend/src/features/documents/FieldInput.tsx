import type { TemplateField } from "./api";

/** A staff field as the salesperson will fill it: the input suits the type. */
export default function FieldInput({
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
