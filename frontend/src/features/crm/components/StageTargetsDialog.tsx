import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useEffect, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { crmApi } from "@/features/crm/api";
import type { StageSetting } from "@/features/crm/types";
import Icon from "@/components/ui/Icon";

type Row = { label: string; target: string; warning: string };

const EMPTY: Row = { label: "", target: "", warning: "" };

/**
 * ADR-143 (user 28 Dec 12:36): each stage's title and its target in clock hours, for a holder of
 * crm.configure, and the order of the working stages (user 28 Dec 13:13). A final stage has no
 * target and stays last.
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
  const [order, setOrder] = useState<string[]>([]);

  useEffect(() => {
    if (!stages.data) return;
    setOrder(stages.data.filter((s) => !s.terminal).map((s) => s.code));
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
        reordered ? order : undefined,
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  const original = (stages.data ?? [])
    .filter((s) => !s.terminal)
    .map((s) => s.code);
  const reordered = order.join(",") !== original.join(",");
  const byCode = new Map((stages.data ?? []).map((s) => [s.code, s]));
  const shown = [
    ...order
      .map((code) => byCode.get(code))
      .filter((s): s is StageSetting => !!s),
    ...(stages.data ?? []).filter((s) => s.terminal),
  ];
  const move = (code: string, by: -1 | 1) =>
    setOrder((o) => {
      const i = o.indexOf(code);
      const j = i + by;
      if (i < 0 || j < 0 || j >= o.length) return o;
      const next = [...o];
      [next[i], next[j]] = [next[j] as string, next[i] as string];
      return next;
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
                <th scope="col">
                  <span className="visually-hidden">Order</span>
                </th>
                <th scope="col">Stage</th>
                <th scope="col">Target (hours)</th>
                <th scope="col">Warn (hours left)</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((s) => {
                const row = rows[s.code];
                const at = order.indexOf(s.code);
                return row ? (
                  <tr key={s.code}>
                    <td className="stage-targets-order">
                      {s.terminal ? (
                        <span className="stage-targets-none">Last</span>
                      ) : (
                        <>
                          <button
                            type="button"
                            className="button-ghost stage-move"
                            aria-label={`Move ${row.label || s.label} up`}
                            title="Move up"
                            disabled={at <= 0}
                            onClick={() => move(s.code, -1)}
                          >
                            <Icon name="chevron-up" size={14} />
                          </button>
                          <button
                            type="button"
                            className="button-ghost stage-move"
                            aria-label={`Move ${row.label || s.label} down`}
                            title="Move down"
                            disabled={at < 0 || at >= order.length - 1}
                            onClick={() => move(s.code, 1)}
                          >
                            <Icon name="chevron-down" size={14} />
                          </button>
                        </>
                      )}
                    </td>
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
        {reordered && (
          <p className="form-warning" role="status">
            The new order changes what counts as moving a lead on or back, and a
            reservation email only moves a lead on to Reserved / Deposit. Every
            lead keeps its stage.
          </p>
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
