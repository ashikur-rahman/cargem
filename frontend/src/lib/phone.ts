/** The digits WhatsApp wants: country code first, 44 for a UK number that starts with 0. */
export function whatsAppNumber(phone: string): string {
  const digits = phone.replace(/\D/g, "");
  if (digits.startsWith("00")) return digits.slice(2);
  return digits.startsWith("0") ? `44${digits.slice(1)}` : digits;
}

/** A link that dials a number with whatever the device calls with. */
export function telLink(phone: string): string {
  return `tel:${phone.replace(/[^+\d]/g, "")}`;
}

/**
 * The digits to look for when a phone number, or part of one, is typed into a search: without the
 * leading 0, 44 or 0044, so 07700 900 finds +447700900123. Null when the text is not a number or has
 * fewer than three digits to go on. The server's searches do the same (LeadCaptureService.phoneTail).
 */
export function phoneTail(typed: string): string | null {
  if (!/^[\d+()\-. ]+$/.test(typed)) return null;
  const digits = typed.replace(/\D/g, "").replace(/^(?:0044|44|0)0?/, "");
  return digits.length < 3 ? null : digits;
}
