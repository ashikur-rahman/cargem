import { useState } from "react";
import { formatDate } from "@/lib/format";

/**
 * A customer link shown once, with a copy button (LINK-R-2). Anyone holding it opens what it points
 * at, so the hint says to send it only to the customer.
 */
export default function LinkBox({
  id,
  link,
  expiresAt,
  what,
}: {
  id: string;
  link: string;
  expiresAt?: string | undefined;
  what: string;
}) {
  const [copied, setCopied] = useState(false);
  async function copy() {
    try {
      await navigator.clipboard.writeText(link);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  }
  return (
    <div className="cd-link" role="status">
      <label htmlFor={id}>Secure link for the customer (shown once)</label>
      <div className="cd-link-row">
        <input
          id={id}
          readOnly
          value={link}
          onFocus={(e) => e.target.select()}
        />
        <button
          type="button"
          className="button-secondary"
          onClick={() => void copy()}
        >
          {copied ? "Copied" : "Copy"}
        </button>
      </div>
      <p className="text-subtle cd-hint">
        Expires {expiresAt ? formatDate(expiresAt) : "soon"}. Anyone with the
        link can open {what}, so send it only to the customer.
      </p>
    </div>
  );
}
