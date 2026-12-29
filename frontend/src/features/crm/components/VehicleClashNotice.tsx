import { useQuery } from "@tanstack/react-query";
import { activitiesApi, type VehicleClash } from "@/features/crm/activities";
import { formatDay, formatTime, londonDay } from "@/lib/format";

/**
 * ADR-137: the same car booked at the same time is a warning, not a refusal; so are two viewings of
 * one car within 48 hours (ADR-150, user 29 Dec 09:49). Shown wherever a car is booked: Schedule, and
 * the Viewing and Handover pop-ups.
 */
export default function VehicleClashNotice({
  vrm,
  startIso,
  endIso,
  typeCode,
}: {
  vrm: string;
  startIso: string | undefined;
  endIso: string | undefined;
  typeCode: string;
}) {
  const clashes = useQuery({
    queryKey: ["crm", "vehicle-clashes", vrm, startIso, endIso, typeCode],
    queryFn: () =>
      activitiesApi.clashes(vrm, startIso!, endIso, undefined, typeCode),
    enabled: vrm.length >= 2 && Boolean(startIso),
  });
  if (!clashes.data?.length) return null;
  const same = clashes.data.filter((c) => c.sameTime);
  const near = clashes.data.filter((c) => !c.sameTime);
  return (
    <div className="notice notice-warning" role="status">
      {same.length > 0 && (
        <>
          {vrm} is already booked then:
          <Bookings of={same} />
        </>
      )}
      {near.length > 0 && (
        <>
          {vrm} has another viewing within 48 hours:
          <Bookings of={near} />
        </>
      )}
      You can still book it.
    </div>
  );
}

function Bookings({ of }: { of: VehicleClash[] }) {
  return (
    <ul>
      {of.map((c) => (
        <li key={c.id}>
          {c.typeLabel}, {formatDay(londonDay(c.dueAt))}, {formatTime(c.dueAt)}
          {c.endsAt ? `–${formatTime(c.endsAt)}` : ""} with {c.responsibleName}
        </li>
      ))}
    </ul>
  );
}
