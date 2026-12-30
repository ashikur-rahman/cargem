import { useState } from "react";
import Icon from "@/components/ui/Icon";
import { copyText } from "@/lib/browser";

/** A phone, email or address with a copy button; "None" when blank. */
export default function ContactLine({
  label,
  value,
}: {
  label: string;
  value?: string | null | undefined;
}) {
  const [copied, setCopied] = useState(false);
  if (!value)
    return (
      <li className="contact-line">
        <span className="text-subtle">{label}: None</span>
      </li>
    );
  return (
    <li className="contact-line">
      <span className="visually-hidden">{label}: </span>
      <span className="contact-value">{value}</span>
      <button
        type="button"
        className="contact-copy"
        aria-label={copied ? `${label} copied` : `Copy ${label.toLowerCase()}`}
        title={copied ? "Copied" : "Copy"}
        onClick={() => {
          void copyText(value).then((ok) => {
            setCopied(ok);
            if (ok) window.setTimeout(() => setCopied(false), 1500);
          });
        }}
      >
        <Icon name={copied ? "check" : "copy"} size={13} />
      </button>
    </li>
  );
}
