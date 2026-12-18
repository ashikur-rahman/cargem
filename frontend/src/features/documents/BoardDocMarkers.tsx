import { formatDate } from "@/lib/format";
import {
  FINANCE_STATUS,
  IDD_STATUS,
  type FinanceStatus,
  type IddStatus,
} from "./customerDocuments";
import type { BoardMarker } from "./useBoardMarkers";

/** green done, amber waiting, red expired or declined (theme tokens via the badge tones). */
function tone(status: IddStatus | FinanceStatus): string {
  switch (status) {
    case "SIGNED":
    case "ACKNOWLEDGED":
    case "APPROVED":
      return "is-done";
    case "SENT":
    case "VIEWED":
    case "IN_PROGRESS":
      return "is-waiting";
    case "EXPIRED":
    case "DECLINED":
      return "is-problem";
    default:
      return "is-none";
  }
}

function Marker({
  label,
  status,
  detail,
}: {
  label: string;
  status: IddStatus | FinanceStatus;
  detail: string;
}) {
  return (
    <span
      className={`doc-marker ${tone(status)}`}
      title={detail}
      role="img"
      aria-label={detail}
    >
      <span className="doc-marker-dot" aria-hidden="true" />
      <span aria-hidden="true">{label}</span>
    </span>
  );
}

/**
 * Small coloured markers on a board card: IDD once it has been sent, finance once it has started
 * (client 18 Dec). Hovering or focusing one shows its state and date.
 */
export function DocMarkers({ m }: { m: BoardMarker | undefined }) {
  if (!m) return null;
  const showIdd = m.idd !== "NOT_SENT" && m.idd !== "CANCELLED";
  const showFinance = m.finance !== "NOT_STARTED";
  if (!showIdd && !showFinance) return null;
  return (
    <span className="doc-markers">
      {showIdd && (
        <Marker
          label="IDD"
          status={m.idd}
          detail={`IDD: ${IDD_STATUS[m.idd].label}${m.iddAt ? `, ${formatDate(m.iddAt)}` : ""}`}
        />
      )}
      {showFinance && (
        <Marker
          label="Finance"
          status={m.finance}
          detail={`Finance: ${FINANCE_STATUS[m.finance].label}${m.financeAt ? `, ${formatDate(m.financeAt)}` : ""}`}
        />
      )}
    </span>
  );
}
