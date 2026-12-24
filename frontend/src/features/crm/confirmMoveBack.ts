import { formatMoney } from "@/lib/format";

/** The stage a reservation email moves a lead to (ADR-136). */
const RESERVED_STAGE = "RESERVED_DEPOSIT";

/**
 * Asks before a reserved lead is moved to a stage before Reserved / Deposit, where its reservation
 * marker no longer shows (client 24 Dec, 11:12). True when the move may go ahead: the lead has no
 * reservation, the move is forward or stays reserved, or the user agreed. The server does not stop
 * the move; this guards against a slip of the mouse.
 */
export function confirmMoveBack(
  lead: { reservation?: { amount?: string } | undefined },
  to: string,
  stageOrder: string[],
): boolean {
  if (!lead.reservation) return true;
  const reserved = stageOrder.indexOf(RESERVED_STAGE);
  const target = stageOrder.indexOf(to);
  if (reserved < 0 || target < 0 || target >= reserved) return true;
  const amount = lead.reservation.amount
    ? `${formatMoney(lead.reservation.amount)} `
    : "";
  return window.confirm(
    `This lead has a ${amount}reservation. Move it back anyway?`,
  );
}
