import type { IconName } from "@/components/ui/Icon";

/** One icon per lead stage (design skill §2: meaningful icons, not coloured dots). Unknown codes get a dot. */
const STAGE_ICONS: Record<string, IconName> = {
  NEW_LEAD: "sprout",
  QUALIFIED: "message-circle",
  BOOKING_VIEWING: "calendar-check",
  RESERVED_DEPOSIT: "badge-pound-sterling",
  HANDOVER: "key-round",
  WON: "trophy",
};

export function stageIcon(code: string): IconName {
  return STAGE_ICONS[code] ?? "circle-dot";
}
