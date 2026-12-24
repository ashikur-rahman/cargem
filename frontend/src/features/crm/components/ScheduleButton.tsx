import { useState } from "react";
import Icon from "@/components/ui/Icon";
import ScheduleDialog, { type ScheduleTarget } from "@/features/crm/components/ScheduleDialog";

/** The Schedule button and its dialog (ADR-137), for a lead, a customer, or the diary. */
export default function ScheduleButton({
  target,
  label = "Schedule",
  className = "button-secondary",
  initialDate,
}: {
  target?: ScheduleTarget | undefined;
  label?: string;
  className?: string;
  initialDate?: string | undefined;
}) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button type="button" className={`${className} schedule-button`} onClick={() => setOpen(true)}>
        <Icon name="calendar-check" size={className === "lead-quick-item" ? 22 : 15} /> {label}
      </button>
      <ScheduleDialog
        open={open}
        onClose={() => setOpen(false)}
        target={target}
        initialDate={initialDate}
      />
    </>
  );
}
