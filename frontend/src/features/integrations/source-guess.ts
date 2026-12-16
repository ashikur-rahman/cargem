/**
 * The lead source a reviewer most likely wants for an email (ADR-109): the reader's own source,
 * else one named by the sender's domain. Only a starting value; the reviewer chooses.
 */
const BY_DOMAIN: [RegExp, string][] = [
  [/cargurus/i, "CARGURUS"],
  [/autotrader/i, "AUTOTRADER"],
  [/cazoo/i, "CAZOO"],
  [/carwow/i, "CARWOW"],
  [/ebay/i, "EBAY"],
  [/clickdealer|cargem/i, "WEBSITE"],
];

const BY_PARSER: Record<string, string> = { CLICKDEALER: "WEBSITE" };

export function guessSource(parserSource?: string, sender?: string): string {
  if (parserSource && parserSource !== "MANUAL") return BY_PARSER[parserSource] ?? parserSource;
  const domain = sender?.split("@")[1] ?? "";
  return BY_DOMAIN.find(([re]) => re.test(domain))?.[1] ?? "";
}
