import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";

/**
 * The place of an AI assistant on the lead page (ADR-158, the user's reference of 29 Dec). None is
 * connected, so the button says "off" and explains that instead of looking as if it answers.
 */
export default function AskAi() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        type="button"
        className="button-ghost lw-ai"
        title="The AI assistant is not set up yet"
        onClick={() => setOpen(true)}
      >
        <Icon name="sparkles" size={16} />
        <span>
          <span className="lw-ask">Ask </span>AI
        </span>
        <span className="badge badge-muted">off</span>
      </button>
      <Dialog open={open} title="The AI assistant is off" onClose={() => setOpen(false)}>
        <p>
          Cargem has no AI assistant yet. Nothing about this lead or its customer
          is sent anywhere from this button.
        </p>
        <p>
          Before one is switched on, the dealership has to choose which AI
          service it uses and which customer details that service may read.
        </p>
      </Dialog>
    </>
  );
}
