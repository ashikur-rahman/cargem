/**
 * Printing a report section (ADR-108): the browser's own print, limited by CSS to one section, or to
 * the whole report when no section is given. Nothing is rendered twice and no library is involved.
 */
export function printReport(section: HTMLElement | null): void {
  const body = document.body;
  body.classList.add(section ? "printing-one" : "printing-all");
  section?.classList.add("print-target");
  const done = () => {
    body.classList.remove("printing-one", "printing-all");
    section?.classList.remove("print-target");
    window.removeEventListener("afterprint", done);
  };
  window.addEventListener("afterprint", done);
  window.print();
}

/** The chart colours for stages, in stage order. Tokens only (AGENTS §8c). */
export const STAGE_COLOURS = [
  "var(--c2)",
  "var(--c3)",
  "var(--hl2)",
  "var(--c1)",
  "var(--c4)",
  "var(--hl)",
];

/** A round axis for counts: four equal steps that cover the largest value. */
export function axisTicks(max: number): number[] {
  const step = Math.max(1, Math.ceil(max / 4));
  return [0, step, step * 2, step * 3, step * 4];
}
