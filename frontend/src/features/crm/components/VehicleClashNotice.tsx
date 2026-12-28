import { useQuery } from "@tanstack/react-query";
import { activitiesApi } from "@/features/crm/activities";
import { formatTime } from "@/lib/format";

/**
 * ADR-137: the same car booked at the same time is a warning, not a refusal. Shown wherever a car is
 * booked: Schedule, and the Viewing and Handover pop-ups.
 */
export default function VehicleClashNotice({
  vrm,
  startIso,
  endIso,
}: {
  vrm: string;
  startIso: string | undefined;
  endIso: string | undefined;
}) {
  const clashes = useQuery({
    queryKey: ["crm", "vehicle-clashes", vrm, startIso, endIso],
    queryFn: () => activitiesApi.clashes(vrm, startIso!, endIso),
    enabled: vrm.length >= 2 && Boolean(startIso),
  });
  if (!clashes.data?.length) return null;
  return (
    <div className="notice notice-warning" role="status">
      {vrm} is already booked then:
      <ul>
        {clashes.data.map((c) => (
          <li key={c.id}>
            {c.typeLabel}, {formatTime(c.dueAt)}
            {c.endsAt ? `–${formatTime(c.endsAt)}` : ""} with {c.responsibleName}
          </li>
        ))}
      </ul>
      You can still book it.
    </div>
  );
}
