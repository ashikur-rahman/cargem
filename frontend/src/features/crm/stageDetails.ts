import type { IconName } from "@/components/ui/Icon";

/**
 * What a stage asks for when a lead is moved into it (ADR-145, user 28 Dec 13:49 and 13:54). It goes
 * by the stage's code, never its place, so it still asks after the stages are put in another order
 * (ADR-144). Won says that the lead closes and asks for the deposit it still needs (ADR-148). The
 * server asks for the same and decides.
 */
export type StageAsk = "contact" | "deposit" | "viewing" | "handover" | "won";

const ASKS: Partial<Record<string, StageAsk>> = {
  QUALIFIED: "contact",
  RESERVED_DEPOSIT: "deposit",
  BOOKING_VIEWING: "viewing",
  HANDOVER: "handover",
  WON: "won",
};

export function stageAsks(stageCode: string): StageAsk | undefined {
  return ASKS[stageCode];
}

export type ContactChannel = "EMAIL" | "SMS" | "WHATSAPP" | "CALL";
export type DepositMethod =
  "CARD_MACHINE" | "BANK_TRANSFER" | "STRIPE_LINK" | "CASH";

type Choice<T> = { code: T; label: string; icon: IconName };

export const CONTACT_CHANNELS: readonly Choice<ContactChannel>[] = [
  { code: "EMAIL", label: "Email", icon: "mail" },
  { code: "SMS", label: "SMS", icon: "message-square-text" },
  { code: "WHATSAPP", label: "WhatsApp", icon: "message-circle" },
  { code: "CALL", label: "Call", icon: "phone" },
];

export const DEPOSIT_METHODS: readonly Choice<DepositMethod>[] = [
  { code: "CARD_MACHINE", label: "Card machine", icon: "credit-card" },
  { code: "BANK_TRANSFER", label: "Bank transfer", icon: "landmark" },
  { code: "STRIPE_LINK", label: "Stripe link", icon: "link" },
  { code: "CASH", label: "Cash", icon: "banknote" },
];

/** How a deposit was paid, in words; one without a method came from a reservation email (ADR-136). */
export function paidBy(method: string | undefined): string {
  return (
    DEPOSIT_METHODS.find((m) => m.code === method)?.label.replace(
      /^[CB](?=a)/,
      (c) => c.toLowerCase(),
    ) ?? "reservation email"
  );
}

/** What is still missing of a deposit's amount and how it was paid, or null. */
export function depositProblem(
  typed: string,
  method: DepositMethod | null,
): string | null {
  if (!depositAmount(typed))
    return "Enter the deposit in pounds, more than £0, such as 99 or 250.50.";
  return method ? null : "Choose how the deposit was paid.";
}

/** Whether one amount as the API writes it ("401.00") covers another; compared in whole pence. */
export function covers(amount: string, needed: string): boolean {
  const pence = (a: string) => Number(a.replace(".", ""));
  return pence(amount) >= pence(needed);
}

/** Two amounts as the API writes them, added in whole pence ("99.00" and "401.00" are "500.00"). */
export function addAmounts(a: string, b: string): string {
  const pence = String(
    Number(a.replace(".", "")) + Number(b.replace(".", "")),
  ).padStart(3, "0");
  return `${pence.slice(0, -2)}.${pence.slice(-2)}`;
}

/** What Viewing and Handover put in the diary, and for how long, as Schedule does. */
export const STAGE_BOOKINGS = {
  viewing: { title: "Test Drive / Viewing", minutes: 30 },
  handover: { title: "Vehicle handover", minutes: 60 },
} as const;

/** The details a move carries (EP-LBC-004). */
export type MoveDetails = {
  contact?: { channels: ContactChannel[]; note?: string };
  /** `paymentsSeen` is how many the pop-up showed; the server refuses another number (ADR-162). */
  deposit?: { amount: string; method: DepositMethod; paymentsSeen?: number };
  booking?: { dueAt: string; endsAt?: string };
};

/**
 * An amount as people type it ("£1,250", "99.5") as the API takes it ("1250.00", "99.50"), or null
 * when it is not an amount of pounds above £0. Worked out from the digits, never through a float.
 */
export function depositAmount(typed: string): string | null {
  const m = /^£?\s*(\d{1,3}(?:,\d{3})+|\d{1,7})(?:\.(\d{1,2}))?$/.exec(
    typed.trim(),
  );
  if (!m) return null;
  const pounds = m[1]!.replace(/,/g, "").replace(/^0+(?=\d)/, "");
  const amount = `${pounds}.${(m[2] ?? "").padEnd(2, "0")}`;
  return /[1-9]/.test(amount) ? amount : null;
}
