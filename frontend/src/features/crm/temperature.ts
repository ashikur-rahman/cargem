import type { IconName } from "@/components/ui/Icon";
import type { LeadCard, Temperature } from "@/features/crm/types";
import { formatDate } from "@/lib/format";

/**
 * Hot, warm and cold (ADR-149, user 29 Dec 09:49). The server works it out from what is recorded on
 * the lead, or keeps a person's own mark for seven days; this only names and draws it.
 */
export const TEMPERATURES: readonly {
  code: Temperature;
  label: string;
  icon: IconName;
}[] = [
  { code: "HOT", label: "Hot", icon: "flame" },
  { code: "WARM", label: "Warm", icon: "sun" },
  { code: "COLD", label: "Cold", icon: "snowflake" },
];

export function temperatureOf(code: Temperature) {
  return TEMPERATURES.find((t) => t.code === code)!;
}

/** A hot lead marked cold needs a reason (CRM-R-99); the server asks for the same. */
export function needsReason(from: Temperature, to: Temperature): boolean {
  return from === "HOT" && to === "COLD";
}

/** The lines under the state: why, and for a mark made by hand how long it holds. */
export function temperatureWhy(
  info: NonNullable<LeadCard["temperatureInfo"]>,
): string[] {
  return [
    info.marked && info.markedAt
      ? `${info.why}, ${formatDate(info.markedAt)}`
      : (info.why ?? ""),
    info.reason ? `“${info.reason}”` : "",
    info.marked && info.until
      ? `Stays until ${formatDate(info.until)}, then works itself out again.`
      : "",
  ].filter(Boolean);
}

/** "Quiet for 3 days", from whole hours. */
export function quietText(hours: number): string {
  const days = Math.floor(hours / 24);
  return hours < 72 ? `${hours} hours` : `${days} days`;
}

