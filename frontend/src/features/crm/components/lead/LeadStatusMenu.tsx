import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type ReactNode, useState } from "react";
import Icon from "@/components/ui/Icon";
import PillMenu from "@/components/ui/PillMenu";
import { crmApi } from "@/features/crm/api";
import AgeingBadge from "@/features/crm/components/AgeingBadge";
import MarkLostDialog from "@/features/crm/components/MarkLostDialog";
import StageList from "@/features/crm/components/StageList";
import { stageIcon } from "@/features/crm/stageIcons";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useStageMove } from "@/features/crm/useStageMove";
import { useCan, P } from "@/lib/permissions";

/**
 * Where the lead stands, at the top of its page (ADR-158): its stage and how long it has been there, or
 * how it ended. Pressing it offers what the person may do about that: move it to another stage with
 * the stage's own pop-up (ADR-145), mark it lost, hide it from the board, or open it again (ADR-142).
 * Someone who may do none of these sees the same pill without a menu. The server checks each again.
 */
export default function LeadStatusMenu({
  lead: l,
  options,
}: {
  lead: LeadDetail;
  options?: LeadOptions | undefined;
}) {
  const queryClient = useQueryClient();
  const canMove = useCan(P.crmMoveLead);
  // ADR-142: whoever assigns leads hides them; a Sales Manager or System Admin reopens them.
  const canHide = useCan(P.crmAssignLead);
  const canReopen = useCan(P.crmConfigure);
  const [losing, setLosing] = useState(false);
  const move = useStageMove(options?.stages ?? []);
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ["crm"] });
  const visibility = useMutation({
    mutationFn: (hidden: boolean) => crmApi.setBoardVisibility(l.publicId, hidden),
    onSettled: refresh,
  });
  const reopen = useMutation({
    mutationFn: () => crmApi.reopen(l.publicId),
    onSettled: refresh,
  });

  const isOpen = !l.wonAt && !l.lostAt;
  const moves = canMove && isOpen && !!options;
  const hides = canHide && !l.lostAt;
  const reopens = canReopen && !isOpen;
  const error =
    move.error ??
    (visibility.isError ? messageOf(visibility.error, "Not changed.") : null) ??
    (reopen.isError ? messageOf(reopen.error, "The lead could not be reopened.") : null);

  let tone = "";
  let pill: ReactNode;
  if (l.lostAt) {
    const reason =
      options?.lostReasons.find((r) => r.code === l.lostReasonCode)?.label ??
      l.lostReasonCode;
    tone = "is-lost";
    pill = (
      <>
        <span className="pill-text">Lost: {reason}</span>
        <span className="pill-note">· in {l.stageLabel}</span>
      </>
    );
  } else if (l.wonAt) {
    tone = "is-won";
    pill = (
      <>
        <Icon name="trophy" size={15} />
        <span>Won</span>
      </>
    );
  } else {
    const limit =
      l.ageing === "BREACHED" ? "overdue" : l.ageing === "AT_RISK" ? "due soon" : null;
    pill = (
      <>
        <Icon name={stageIcon(l.stageCode)} size={15} />
        <span>
          <span className="visually-hidden">Stage: </span>
          {l.stageLabel}
        </span>
        {l.daysInStage != null && (
          <span
            className={`pill-note${limit === "overdue" ? " is-late" : limit ? " is-soon" : ""}`}
          >
            {l.daysInStage} {l.daysInStage === 1 ? "day" : "days"}
            {limit && <span className="pill-limit">, {limit}</span>}
          </span>
        )}
      </>
    );
  }

  return (
    <>
      {moves || hides || reopens ? (
        <PillMenu
          title={isOpen ? "Move to another stage" : "This lead is closed"}
          className={tone}
          pill={pill}
        >
          {(close) => (
            <>
              {/* Where the bar is too narrow for all of it (lead.css). */}
              {isOpen && l.daysInStage != null && (
                <AgeingBadge ageing={l.ageing ?? "OK"} days={l.daysInStage} />
              )}
              {moves && (
                <StageList
                  stages={options.stages}
                  current={l.stageCode}
                  disabled={!!move.moving}
                  onChoose={(code) => {
                    close();
                    move.start(l, code);
                  }}
                />
              )}
              <div className="pill-panel-foot">
                {canMove && isOpen && (
                  <button
                    type="button"
                    className="lead-mark-lost"
                    onClick={() => {
                      close();
                      setLosing(true);
                    }}
                  >
                    <Icon name="x-circle" size={14} />
                    Mark lost
                  </button>
                )}
                {hides && (
                  <button
                    type="button"
                    className="button-secondary lw-small"
                    onClick={() => {
                      close();
                      visibility.mutate(!l.boardHidden);
                    }}
                  >
                    {l.boardHidden ? "Show on board" : "Hide from board"}
                  </button>
                )}
                {reopens && (
                  <button
                    type="button"
                    className="button-secondary lw-small"
                    onClick={() => {
                      close();
                      reopen.mutate();
                    }}
                  >
                    Reopen lead
                  </button>
                )}
              </div>
            </>
          )}
        </PillMenu>
      ) : (
        <span className={`pill is-static ${tone}`.trim()}>{pill}</span>
      )}
      {(move.moving || visibility.isPending || reopen.isPending) && (
        <span role="status" className="text-muted">
          {reopen.isPending ? "Reopening…" : move.moving ? "Moving…" : "Saving…"}
        </span>
      )}
      {l.boardHidden && <span className="badge badge-muted">Hidden from board</span>}
      {error && (
        <p className="form-error lw-error" role="alert">
          {error}
        </p>
      )}
      {move.dialog}
      {losing && (
        <MarkLostDialog
          lead={{ publicId: l.publicId, customerName: l.customerName }}
          onClose={() => setLosing(false)}
        />
      )}
    </>
  );
}

function messageOf(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}
