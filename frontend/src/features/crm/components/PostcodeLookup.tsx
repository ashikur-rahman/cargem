import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { addressApi, type FoundAddress } from "@/features/crm/address";
import { ApiError } from "@/lib/api-client";

/**
 * Find an address by postcode (ADR-114): the server asks EasyPostcodes, the person picks one, and
 * the form's address lines, town, county and postcode are filled in. Nothing is saved until the
 * form is.
 */
export default function PostcodeLookup({
  initial,
  onPick,
}: {
  initial: string;
  onPick: (a: FoundAddress) => void;
}) {
  const [postcode, setPostcode] = useState(initial);
  const [chosen, setChosen] = useState("");
  const find = useMutation({ mutationFn: () => addressApi.lookup(postcode) });
  const found = find.data ?? [];

  return (
    <div className="postcode-lookup">
      <div className="field">
        <label htmlFor="lookup-postcode">Find address by postcode</label>
        <input
          id="lookup-postcode"
          value={postcode}
          autoComplete="postal-code"
          onChange={(e) => setPostcode(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") {
              e.preventDefault();
              if (postcode.trim()) find.mutate();
            }
          }}
        />
      </div>
      <button
        type="button"
        className="button-secondary"
        disabled={!postcode.trim() || find.isPending}
        onClick={() => find.mutate()}
      >
        {find.isPending ? "Finding…" : "Find address"}
      </button>
      {find.isSuccess && found.length === 0 && <p className="text-muted">No addresses found for that postcode.</p>}
      {found.length > 0 && (
        <div className="field postcode-results">
          <label htmlFor="lookup-results">Choose the address ({found.length})</label>
          <select
            id="lookup-results"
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
        </div>
      )}
      {find.isError && (
        <p className="form-error" role="alert">
          {find.error instanceof ApiError ? find.error.problem.detail : "Could not look up the postcode."} You can type the
          address below.
        </p>
      )}
    </div>
  );
}
