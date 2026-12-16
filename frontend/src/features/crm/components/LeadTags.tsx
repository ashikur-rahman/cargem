/**
 * The highlights under a lead's name (client request 2026-12-16): registrations styled like a
 * number plate, and each source in its own soft colour. Colours come from tokens only; a source
 * keeps the same colour everywhere because the tone is derived from its code.
 */
const SOURCE_TONES = ["accent", "info", "success", "neutral"] as const;

function toneOf(code: string): (typeof SOURCE_TONES)[number] {
  let hash = 0;
  for (const ch of code) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return SOURCE_TONES[hash % SOURCE_TONES.length]!;
}

/** A UK registration with the customary gap before the last three characters. */
function formatPlate(vrm: string): string {
  const v = vrm.replace(/\s+/g, "").toUpperCase();
  return v.length > 4 ? `${v.slice(0, -3)} ${v.slice(-3)}` : v;
}

export function RegPlate({ vrm, primary = false }: { vrm: string; primary?: boolean }) {
  return (
    <span
      className={primary ? "reg-plate reg-plate-primary" : "reg-plate"}
      title={primary ? "Registration on this enquiry" : "Another vehicle this customer asked about"}
    >
      {formatPlate(vrm)}
    </span>
  );
}

export function SourceTag({ code }: { code: string }) {
  return <span className={`source-tag source-tone-${toneOf(code)}`}>{code}</span>;
}
