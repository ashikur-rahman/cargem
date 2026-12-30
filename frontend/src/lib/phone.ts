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
