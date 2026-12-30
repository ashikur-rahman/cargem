import type { IconName } from "@/components/ui/Icon";

/** One icon per type of booking or follow-up. */
const BOOKING_ICONS: Record<string, IconName> = {
  CALL: "phone",
  MEETING: "users",
  EMAIL: "mail",
  TASK: "calendar-check",
  TEST_DRIVE: "car",
  HANDOVER: "key-round",
};

export function bookingIcon(typeCode: string): IconName {
  return BOOKING_ICONS[typeCode] ?? "calendar-check";
}
