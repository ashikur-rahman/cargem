/** Board cards only (client 18 and 21 Dec): shorter source names; the stored code is unchanged. */
export function shortSource(code: string): string {
  const SHORT: Record<string, string> = {
    AUTOTRADER: "AUTOTR",
    CARGURUS: "CARGUR",
  };
  return SHORT[code] ?? code;
}

/** A site's first three letters, e.g. Rainham → Rai; the full name stays in the title and for screen readers. */
export function shortSite(name: string): string {
  return name.replace(/\s+/g, "").slice(0, 3);
}
