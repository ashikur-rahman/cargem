import { confirmMoveBack } from "./confirmMoveBack";

/**
 * The questions before a lead changes stage: moving to Won always asks (client 28 Dec, ADR-142),
 * and a reserved lead going back asks as before. True when the move may go ahead.
 */
export function confirmMove(
  lead: {
    customerName?: string | undefined;
    reservation?: { amount?: string } | undefined;
  },
  to: string,
  stageOrder: string[],
): boolean {
  if (to === "WON") {
    return window.confirm(
      `Mark ${lead.customerName ?? "this lead"} as Won? The lead closes. Only a Sales Manager or System Admin can reopen it.`,
    );
  }
  return confirmMoveBack(lead, to, stageOrder);
}
