import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import LeaveForm from "@/features/crm/components/leave/LeaveForm";
import LeaveTable from "@/features/crm/components/leave/LeaveTable";
import { leaveApi } from "@/features/crm/teams";
import { ApiError } from "@/lib/api-client";

const KEY = ["crm", "leave"];

/**
 * Staff leave (EP-LEAVE-001…003, ADR-110): System Admin, Sales Manager and Sales Controller book a
 * day or a range for any sales executive. Automatic assignment skips them on those days. Interim
 * until the HR module.
 */
export default function LeavePage() {
  const queryClient = useQueryClient();
  const list = useQuery({ queryKey: KEY, queryFn: () => leaveApi.all() });
  const done = (data: Awaited<ReturnType<typeof leaveApi.all>>) => {
    queryClient.setQueryData(KEY, data);
    void queryClient.invalidateQueries({ queryKey: ["crm", "assignment"] });
  };
  const add = useMutation({
    mutationFn: (v: { userId?: number; startDate: string; endDate: string }) =>
      leaveApi.add(v.userId ?? 0, v.startDate, v.endDate),
    onSuccess: done,
  });
  const cancel = useMutation({ mutationFn: (id: number) => leaveApi.cancel(id), onSuccess: done });

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Staff leave</h1>
          <p className="page-subtitle">
            Book leave for a sales executive. While they are on leave, automatic assignment gives their share of new
            leads to the others. Everyone can also book their own leave on My profile.
          </p>
        </div>
      </header>

      <section className="card" aria-labelledby="leave-add-title">
        <h2 id="leave-add-title">Add leave</h2>
        {list.data && list.data.executives.length === 0 ? (
          <p className="text-muted">There are no sales executives yet.</p>
        ) : (
          <LeaveForm
            idPrefix="staff-leave"
            people={list.data?.executives ?? []}
            pending={add.isPending}
            error={add.error instanceof Error ? add.error.message : null}
            onSubmit={(v) => add.mutate(v)}
          />
        )}
      </section>

      <section className="card" aria-labelledby="leave-list-title">
        <h2 id="leave-list-title">Booked leave</h2>
        {list.isLoading ? (
          <TableSkeleton rows={3} columns={4} />
        ) : list.isError || !list.data ? (
          <ErrorState
            message="Could not load the leave."
            requestId={list.error instanceof ApiError ? list.error.problem.requestId : undefined}
            onRetry={() => void list.refetch()}
          />
        ) : list.data.leave.length === 0 ? (
          <EmptyState title="No leave booked" description="Leave that is on now or to come shows here." />
        ) : (
          <LeaveTable
            rows={list.data.leave}
            showName
            cancelling={cancel.isPending}
            onCancel={(l) => cancel.mutate(l.id)}
          />
        )}
        {cancel.isError && (
          <p className="form-error" role="alert">
            {cancel.error instanceof Error ? cancel.error.message : "Could not cancel."}
          </p>
        )}
      </section>
    </main>
  );
}
