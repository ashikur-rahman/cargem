import { DEPOSIT_METHODS } from "@/features/crm/stageDetails";
import { P, useCan } from "@/lib/permissions";

/**
 * The ways of paying this person may record. Cash is offered only to those who may enter it, the
 * Sales Manager (ADR-148, user 29 Dec 09:49); the server refuses it from anyone else.
 */
export function useDepositMethods() {
  const entersCash = useCan(P.crmConfigure);
  return {
    entersCash,
    methods: entersCash
      ? DEPOSIT_METHODS
      : DEPOSIT_METHODS.filter((m) => m.code !== "CASH"),
  };
}
