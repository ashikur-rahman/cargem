import { type ReactNode, useRef } from "react";
import { printReport } from "@/features/crm/print";

/** What every printout carries besides the section itself (ADR-108). */
export type PrintInfo = { filters: string; period: string; generatedAt: string };

/** A report card with its own Print button and the header that only appears on paper. */
export function ReportSection({
  id,
  title,
  description,
  print,
  actions,
  className,
  children,
}: {
  id: string;
  title: string;
  description: string;
  print: PrintInfo;
  actions?: ReactNode;
  className?: string;
  children: ReactNode;
}) {
  const ref = useRef<HTMLElement>(null);
  return (
    <section ref={ref} id={id} className={`card report-section ${className ?? ""}`} aria-labelledby={`${id}-title`}>
      <div className="print-only print-header">
        <strong>Cargem · Sales performance · {title}</strong>
        <span>{print.filters}</span>
        <span>{print.period}</span>
        <span>Generated {print.generatedAt}</span>
      </div>
      <div className="report-heading">
        <div>
          <h2 id={`${id}-title`}>{title}</h2>
          <p className="text-muted">{description}</p>
        </div>
        <div className="report-actions no-print">
          {actions}
          <button type="button" className="button-ghost" onClick={() => printReport(ref.current)} aria-label={`Print ${title}`}>
            Print
          </button>
        </div>
      </div>
      {children}
    </section>
  );
}
