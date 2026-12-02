import type { UserStatus } from "@/features/admin/types";

/**
 * Account status badge.
 *
 * Colour is never the only signal: the text label is always present, which is required for
 * accessibility (WCAG 2.2 AA, no colour-only status) and also for anyone reading a printed screen.
 */
const STYLES: Record<UserStatus, { label: string; className: string }> = {
  ACTIVE: { label: "Active", className: "badge badge-success" },
  INVITED: { label: "Invited", className: "badge badge-info" },
  SUSPENDED: { label: "Suspended", className: "badge badge-warning" },
  DISABLED: { label: "Disabled", className: "badge badge-muted" },
};

export function UserStatusBadge({ status }: { status: UserStatus }) {
  const style = STYLES[status] ?? { label: status, className: "badge badge-muted" };
  return <span className={style.className}>{style.label}</span>;
}
