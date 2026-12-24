import { useState } from "react";
import Icon from "@/components/ui/Icon";
import { copyText } from "@/lib/browser";

/**
 * A small button that copies a value, such as a registration, and shows a tick for a moment
 * (client 18 Dec on the board; everywhere a registration is shown, 24 Dec). It stops the click so a
 * card or row behind it does not open; it must not sit inside a link or another button.
 */
export default function CopyButton({
  text,
  what = "registration",
  className = "",
}: {
  text: string;
  /** What is copied, for the label: "Copy registration AB12CDE". */
  what?: string;
  className?: string;
}) {
  const [copied, setCopied] = useState(false);
  return (
    <button
      type="button"
      className={`copy-button ${className}`.trim()}
      draggable={false}
      aria-label={copied ? `${text} copied` : `Copy ${what} ${text}`}
      title={copied ? "Copied" : `Copy ${what}`}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        void copyText(text).then((ok) => {
          setCopied(ok);
          if (ok) window.setTimeout(() => setCopied(false), 1500);
        });
      }}
    >
      <Icon name={copied ? "check" : "copy"} size={12} />
    </button>
  );
}
