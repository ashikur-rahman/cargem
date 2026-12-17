import { useQuery } from "@tanstack/react-query";
import { crmApi } from "@/features/crm/api";

/**
 * A lead source chosen from the dealership's active sources (client 17 Dec: a source is always
 * picked from a list, never typed). Read from the lead options, which every lead user may read.
 */
export default function SourceSelect({
  id,
  value,
  onChange,
  emptyLabel = "Choose…",
}: {
  id: string;
  value: string;
  onChange: (code: string) => void;
  emptyLabel?: string;
}) {
  const options = useQuery({
    queryKey: ["crm", "lead-options"],
    queryFn: () => crmApi.options(),
  });
  return (
    <select id={id} value={value} onChange={(e) => onChange(e.target.value)}>
      <option value="">{emptyLabel}</option>
      {(options.data?.sources ?? []).map((s) => (
        <option key={s.code} value={s.code}>
          {s.label}
        </option>
      ))}
    </select>
  );
}
