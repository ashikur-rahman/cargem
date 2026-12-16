/** A headline number with the words that say what it counts (FR-CRM-068, MET-R-1). */
export function StatCard({
  value,
  label,
  help,
  alert = false,
}: {
  value: number;
  label: string;
  help: string;
  alert?: boolean;
}) {
  return (
    <div className={alert ? "stat-card stat-card-alert" : "stat-card"}>
      <span className="stat-value">{value}</span>
      <span className="stat-label">{label}</span>
      <span className="stat-help">{help}</span>
    </div>
  );
}
