import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useEffect, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { crmApi } from "@/features/crm/api";
import type { StageSetting } from "@/features/crm/types";

type Row = { label: string; target: string; warning: string };

const EMPTY: Row = { label: "", target: "", warning: "" };

/**
 * ADR-143 (user 28 Dec 12:36): each stage's title and its target in clock hours, for a holder of
 * crm.configure. A final stage has no target. The order is not changed here.
 */
export default function StageTargetsDialog({
  onClose,
}: {
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const stages = useQuery({
    queryKey: ["crm", "stages"],
    queryFn: () => crmApi.stages(),
  });
  const [rows, setRows] = useState<Record<string, Row>>({});

  useEffect(() => {
    if (!stages.data) return;
    setRows(
      Object.fromEntries(
        stages.data.map((s) => [
          s.code,
          {
            label: s.label,
            target: s.targetHours == null ? "" : String(s.targetHours),
            warning: String(s.warningHours),
          },
        ]),
      ),
    );
  }, [stages.data]);

  const save = useMutation({
    mutationFn: (list: StageSetting[]) =>
      crmApi.saveStages(
        list.map((s) => {
          const row = rows[s.code] ?? EMPTY;
          return {
            code: s.code,
            label: row.label.trim(),
            targetHours:
              s.terminal || row.target === "" ? null : Number(row.target),
            warningHours: Number(row.warning || "0"),
            version: s.version,
          };
        }),
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  const set = (code: string, field: keyof Row, value: string) =>
    setRows((r) => ({
      ...r,
      [code]: { ...(r[code] ?? EMPTY), [field]: value },
    }));

  const invalid = (stages.data ?? []).some((s) => {
    const row = rows[s.code];
    if (!row || !row.label.trim()) return true;
    const t = Number(row.target);
    const w = Number(row.warning);
    return (
      (!s.terminal &&
        row.target !== "" &&
        (!Number.isInteger(t) || t < 1 || t > 8760)) ||
      !Number.isInteger(w) ||
      w < 0 ||
      w > 8760
    );
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    if (stages.data && !invalid) save.mutate(stages.data);
  }

  return (
    <Dialog open title="Stage targets" onClose={onClose}>
      <form onSubmit={submit} noValidate className="stage-targets">
        <p className="page-subtitle">
          Clock hours, counted from when a lead enters the stage. A lead shows
          &ldquo;due soon&rdquo; in the last warning hours and
          &ldquo;overdue&rdquo; once the target has passed. Leave a target empty
          for none.
        </p>
        {stages.isPending && <p role="status">Loading…</p>}
        {stages.isError && (
          <p className="form-error" role="alert">
            Could not load the stages.
          </p>
        )}
        {stages.data && (
          <table className="data-table stage-targets-table">
            <thead>
              <tr>
                <th scope="col">Stage</th>
                <th scope="col">Target (hours)</th>
                <th scope="col">Warn (hours left)</th>
              </tr>
            </thead>
            <tbody>
              {stages.data.map((s) => {
                const row = rows[s.code];
                return row ? (
                  <tr key={s.code}>
                    <td>
                      <input
                        aria-label={`Title of ${s.label}`}
                        value={row.label}
                        maxLength={80}
                        onChange={(e) => set(s.code, "label", e.target.value)}
                      />
                    </td>
                    <td>
                      {s.terminal ? (
                        <span className="stage-targets-none">No target</span>
                      ) : (
                        <input
                          aria-label={`Target hours for ${s.label}`}
                          inputMode="numeric"
                          value={row.target}
                          onChange={(e) =>
                            set(
                              s.code,
                              "target",
                              e.target.value.replace(/\D/g, ""),
                            )
                          }
                        />
                      )}
                    </td>
                    <td>
                      {s.terminal ? (
                        <span className="stage-targets-none">&mdash;</span>
                      ) : (
                        <input
                          aria-label={`Warning hours for ${s.label}`}
                          inputMode="numeric"
                          value={row.warning}
                          onChange={(e) =>
                            set(
                              s.code,
                              "warning",
                              e.target.value.replace(/\D/g, ""),
                            )
                          }
                        />
                      )}
                    </td>
                  </tr>
                ) : null;
              })}
            </tbody>
          </table>
        )}
        {save.isError && (
          <p className="form-error" role="alert">
            {save.error instanceof Error
              ? save.error.message
              : "Could not save the targets."}
          </p>
        )}
        <div className="detail-actions">
          <button
            type="submit"
            className="button-primary"
            disabled={!stages.data || invalid || save.isPending}
          >
            {save.isPending ? "Saving…" : "Save targets"}
          </button>
          <button type="button" className="button-ghost" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
