import CopyButton from "@/components/ui/CopyButton";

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
/** A registration as the dealership writes it: capitals, no space (client 2026-12-18 10:13). */
function formatPlate(vrm: string): string {
  return vrm.replace(/\s+/g, "").toUpperCase();
}

export function RegPlate({
  vrm,
  primary = false,
  copy = true,
}: {
  vrm: string;
  primary?: boolean;
  /** Off where the plate sits inside a control: a button may not hold another button. */
  copy?: boolean;
}) {
  // With a copy button beside it, as on the board (client 24 Dec).
  return (
    <span className="reg-plate-wrap">
      <span
        className={primary ? "reg-plate reg-plate-primary" : "reg-plate"}
        title={
          primary
            ? "Registration on this enquiry"
            : "Another vehicle this customer asked about"
        }
      >
        {formatPlate(vrm)}
      </span>
      {copy && <CopyButton text={formatPlate(vrm)} />}
    </span>
  );
}

export function SourceTag({ code }: { code: string }) {
  return (
    <span className={`source-tag source-tone-${toneOf(code)}`}>{code}</span>
  );
}

/** On a lead a source is plain, the same as the location beside it (user 30 Dec 12:15). */
export function SourceChip({
  code,
  primary = false,
  label,
}: {
  code: string;
  primary?: boolean;
  /** What the code is, where the chip stands alone: "Source: AUTOTRADER". */
  label?: string | undefined;
}) {
  return (
    <span
      className="chip"
      title={primary ? "Primary source: credited with the sale" : undefined}
    >
      {label ? `${label}: ${code}` : code}
    </span>
  );
}
