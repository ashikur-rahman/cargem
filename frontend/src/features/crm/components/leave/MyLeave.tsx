import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ErrorState } from "@/components/feedback/States";
import { leaveApi } from "@/features/crm/teams";
import LeaveForm from "./LeaveForm";
import LeaveTable from "./LeaveTable";

const KEY = ["crm", "leave", "mine"];

/** My profile: the signed-in person's own leave (EP-LEAVE-004…006, ADR-110). */
export default function MyLeave() {
  const queryClient = useQueryClient();
  const [adding, setAdding] = useState(false);
  const mine = useQuery({ queryKey: KEY, queryFn: () => leaveApi.mine() });
  const done = (data: Awaited<ReturnType<typeof leaveApi.mine>>) => {
    queryClient.setQueryData(KEY, data);
    void queryClient.invalidateQueries({ queryKey: ["crm", "leave"] });
    setAdding(false);
  };
  const add = useMutation({
    mutationFn: (v: { startDate: string; endDate: string }) => leaveApi.addMine(v.startDate, v.endDate),
    onSuccess: done,
  });
  const cancel = useMutation({ mutationFn: (id: number) => leaveApi.cancelMine(id), onSuccess: done });

  return (
    <section className="card" aria-labelledby="my-leave-title">
      <div className="card-title-row">
        <h2 id="my-leave-title">On leave</h2>
        {!adding && (
          <button type="button" className="button-primary" onClick={() => setAdding(true)}>
            On leave
          </button>
        )}
      </div>
      <p className="text-muted">
        Book a day or a range. While you are on leave you are not given new leads automatically.
      </p>
      {adding && (
        <>
          <LeaveForm
            idPrefix="my-leave"
            pending={add.isPending}
            error={add.error instanceof Error ? add.error.message : null}
            onSubmit={(v) => add.mutate(v)}
          />
          <button type="button" className="button-secondary" onClick={() => setAdding(false)}>
            Close
          </button>
        </>
      )}
      {mine.isError ? (
        <ErrorState message="Could not load your leave." onRetry={() => void mine.refetch()} />
      ) : mine.data && mine.data.length > 0 ? (
        <LeaveTable rows={mine.data} showName={false} cancelling={cancel.isPending} onCancel={(l) => cancel.mutate(l.id)} />
      ) : (
        mine.data && <p className="text-subtle">No leave booked.</p>
      )}
    </section>
  );
}
