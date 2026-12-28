import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { crmApi } from "./api";

/**
 * Choosing several leads to take off the board, or put back, together (EP-LBC-030, ADR-142). The
 * last change can be undone, because a hidden lead is no longer there to choose.
 */
export function useBoardSelection() {
  const queryClient = useQueryClient();
  const [on, setOn] = useState(false);
  const [chosen, setChosen] = useState<ReadonlySet<string>>(new Set());
  const [last, setLast] = useState<{ leads: string[]; hidden: boolean } | null>(
    null,
  );
  const change = useMutation({
    mutationFn: (c: { leads: string[]; hidden: boolean }) =>
      crmApi.setBoardVisibilityOf(c.leads, c.hidden),
    onSuccess: (_r, c) => {
      setLast(c);
      setChosen(new Set());
    },
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  /** Chooses all of these, or none of them when all are chosen already. */
  function toggle(ids: string[]) {
    const next = new Set(chosen);
    const all = ids.every((id) => next.has(id));
    for (const id of ids) {
      if (all) next.delete(id);
      else next.add(id);
    }
    setChosen(next);
    setLast(null);
  }

  return {
    on,
    chosen,
    last,
    change,
    toggle,
    start: () => setOn(true),
    stop: () => {
      setOn(false);
      setChosen(new Set());
      setLast(null);
      change.reset();
    },
  };
}

export type BoardSelection = ReturnType<typeof useBoardSelection>;
