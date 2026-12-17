import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { addressApi, type FoundAddress } from "@/features/crm/address";
import { ApiError } from "@/lib/api-client";

/**
 * The customer's Postcode field with Find address beside it (ADR-114): one field, so what is typed
 * is what is saved. Find address asks the server (EasyPostcodes); choosing an address fills the
 * address lines, town, county and postcode in the form. Nothing is saved until the form is.
 */
export default function PostcodeLookup({
  id,
  value,
  readOnly = false,
  onChange,
  onPick,
}: {
  id: string;
  value: string;
  readOnly?: boolean;
  onChange: (value: string) => void;
  onPick: (a: FoundAddress) => void;
}) {
  const [chosen, setChosen] = useState("");
  const find = useMutation({ mutationFn: () => addressApi.lookup(value) });
  const found = find.data ?? [];

  return (
    <div className="field postcode-field">
      <label htmlFor={id}>Postcode</label>
      <div className="postcode-row">
        <input
          id={id}
          value={value}
          autoComplete="postal-code"
          readOnly={readOnly}
          aria-readonly={readOnly || undefined}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") {
              e.preventDefault();
              if (value.trim()) find.mutate();
            }
          }}
        />
        <button
          type="button"
          className="button-secondary"
          disabled={!value.trim() || find.isPending}
          onClick={() => {
            setChosen("");
            find.mutate();
          }}
        >
          {find.isPending ? "Finding…" : "Find address"}
        </button>
      </div>
      {find.isSuccess && found.length === 0 && (
        <p className="text-muted">No addresses found for that postcode.</p>
      )}
      {found.length > 0 && (
        <>
          <label htmlFor={`${id}-results`}>
            Choose the address ({found.length})
          </label>
          <select
            id={`${id}-results`}
            value={chosen}
            onChange={(e) => {
              setChosen(e.target.value);
              const a = found[Number(e.target.value)];
              if (a) onPick(a);
            }}
          >
            <option value="">Choose…</option>
            {found.map((a, i) => (
              <option key={`${a.label}-${i}`} value={i}>
                {a.label}
              </option>
            ))}
          </select>
        </>
      )}
      {find.isError && (
        <p className="form-error" role="alert">
          {find.error instanceof ApiError
            ? find.error.problem.detail
            : "Could not look up the postcode."}{" "}
          You can type the address instead.
        </p>
      )}
    </div>
  );
}
