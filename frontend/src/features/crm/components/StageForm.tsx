import type { FormEvent, ReactNode } from "react";

/**
 * The form of a pop-up about a lead's stage (ADR-145, ADR-146); its button is in the pop-up's foot
 * and names it by `id`. What is still missing shows after the first try, and goes as soon as it is
 * put right.
 */
export default function StageForm({
  id,
  problem,
  onSubmit,
  children,
}: {
  id: string;
  problem: string | null;
  onSubmit: (e: FormEvent) => void;
  children: ReactNode;
}) {
  return (
    <form id={id} className="stage-form" onSubmit={onSubmit} noValidate>
      {children}
      {problem && (
        <p className="form-error" role="alert">
          {problem}
        </p>
      )}
    </form>
  );
}
