/** How long a lead has sat in its stage against the stage's limit (OK, AT_RISK, BREACHED). */
export default function AgeingBadge({ ageing, days }: { ageing: string; days: number }) {
  const label = `${days} ${days === 1 ? "day" : "days"} in stage`;
  if (ageing === "BREACHED") return <span className="badge badge-danger">{label}, overdue</span>;
  if (ageing === "AT_RISK") return <span className="badge badge-warning">{label}, due soon</span>;
  return <span className="badge badge-muted">{label}</span>;
}
