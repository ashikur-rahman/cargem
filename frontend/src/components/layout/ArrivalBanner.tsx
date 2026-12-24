import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { activitiesApi, bookingLink } from "@/features/crm/activities";
import { formatTime } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";
import CopyButton from "@/components/ui/CopyButton";

/**
 * "Your customer has arrived" (ADR-137, EP-ACT-009/010): when reception marks a customer arrived,
 * the person the booking is with — and the lead's salesperson — see it here on every page until
 * they press Seen. Checked every 30 seconds.
 */
export default function ArrivalBanner() {
  // The booking's owner, the lead's salesperson, and whoever is told of every arrival (ADR-138).
  const worksBookings = useCan(P.crmManageActivity);
  const usesDiary = useCan(P.diaryUse);
  const toldOfAll = useCan(P.diaryArrivalAlerts);
  const canAct = worksBookings || usesDiary || toldOfAll;
  const queryClient = useQueryClient();
  const arrivals = useQuery({
    queryKey: ["crm", "arrivals"],
    queryFn: () => activitiesApi.arrivals(),
    enabled: canAct,
    refetchInterval: 30_000,
  });
  const seen = useMutation({
    mutationFn: (id: number) => activitiesApi.arrivalSeen(id),
    onSuccess: () =>
      void queryClient.invalidateQueries({ queryKey: ["crm", "arrivals"] }),
  });

  if (!canAct || !arrivals.data || arrivals.data.length === 0) return null;
  return (
    <div className="reminder-stack" role="alert" aria-live="assertive">
      {arrivals.data.map((a) => {
        const link = bookingLink(a);
        return (
          <div key={a.id} className="reminder-banner arrival-banner">
            <strong>Customer arrived:</strong>
            <span>
              {link ? <Link to={link}>{a.leadName}</Link> : a.leadName} is here
              for the {a.typeLabel.toLowerCase()} at {formatTime(a.dueAt)}
              {a.responsibleName ? ` with ${a.responsibleName}` : ""}
              {a.vehicleRegistration && (
                <>
                  {" "}
                  ({a.vehicleRegistration}{" "}
                  <CopyButton text={a.vehicleRegistration} />)
                </>
              )}
              {a.arrivedAt ? `, arrived ${formatTime(a.arrivedAt)}` : ""}
              {a.arrivedByName ? `, told by ${a.arrivedByName}` : ""}.
            </span>
            <button
              type="button"
              className="button-secondary"
              disabled={seen.isPending}
              onClick={() => seen.mutate(a.id)}
            >
              Seen
            </button>
          </div>
        );
      })}
    </div>
  );
}
