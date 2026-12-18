import { type ClipboardEvent, type KeyboardEvent, useEffect, useRef, useState } from "react";
import { toMarkup } from "@/lib/rich-text";

type Command = "bold" | "italic" | "underline" | "insertUnorderedList" | "insertOrderedList";

// Text faces, not icons: lucide-react is in the approved stack (AGENTS §2) but not installed yet.
const TOOLS: { command: Command; label: string; face: string; cls?: string; key?: string }[] = [
  { command: "bold", label: "Bold", face: "B", cls: "rte-b", key: "Ctrl+B" },
  { command: "italic", label: "Italic", face: "I", cls: "rte-i", key: "Ctrl+I" },
  { command: "underline", label: "Underline", face: "U", cls: "rte-u", key: "Ctrl+U" },
  { command: "insertUnorderedList", label: "Bulleted list", face: "• List" },
  { command: "insertOrderedList", label: "Numbered list", face: "1. List" },
];

/**
 * The email body editor (ADR-100): a formatting toolbar over an editable area. It reports the
 * stored markup (`lib/rich-text.ts`), never HTML; pasting keeps the words and drops the source's
 * formatting, so nothing outside the toolbar's set reaches the email.
 *
 * Internal chat (M-CHAT, client 18 Dec) uses the same editor and markup in its compact form: a
 * placeholder, and Enter sends (Shift+Enter is a new line; Enter inside a list adds an item).
 */
export default function RichTextEditor({
  labelId,
  onChange,
  compact = false,
  placeholder,
  onEnter,
}: {
  labelId: string;
  onChange: (markup: string) => void;
  /** A shorter editing area with a smaller toolbar, for a message box. */
  compact?: boolean;
  /** Shown while the editor is empty. */
  placeholder?: string | undefined;
  /** Called for Enter without Shift, outside a list; the newline is not inserted. */
  onEnter?: (() => void) | undefined;
}) {
  const area = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState<Record<string, boolean>>({});

  useEffect(() => {
    const update = () => {
      const node = area.current;
      const selection = document.getSelection();
      if (!node || !selection?.anchorNode || !node.contains(selection.anchorNode)) return;
      setActive(Object.fromEntries(TOOLS.map((t) => [t.command, document.queryCommandState(t.command)])));
    };
    document.addEventListener("selectionchange", update);
    return () => document.removeEventListener("selectionchange", update);
  }, []);

  const changed = () => {
    if (area.current) onChange(toMarkup(area.current));
  };

  const run = (command: string, value?: string) => {
    // Focusing an editor that already has focus moves the caret to its start in Chrome.
    if (document.activeElement !== area.current) area.current?.focus();
    document.execCommand(command, false, value);
    changed();
  };

  const addLink = () => {
    const selection = document.getSelection();
    const range = selection && selection.rangeCount > 0 ? selection.getRangeAt(0) : null;
    const url = window.prompt("Link address (starting with https://)", "https://");
    if (!url || !/^https?:\/\/[^\s()<>"']+$/.test(url)) return;
    if (document.activeElement !== area.current) area.current?.focus();
    if (range) {
      selection?.removeAllRanges();
      selection?.addRange(range);
    }
    if (range && !range.collapsed) run("createLink", url);
    else run("insertHTML", `<a href="${url.replace(/"/g, "")}">${url.replace(/[<>&]/g, "")}</a>&nbsp;`);
  };

  const onKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    if (!onEnter || e.key !== "Enter" || e.shiftKey || e.nativeEvent.isComposing) return;
    const anchor = document.getSelection()?.anchorNode;
    const element = anchor instanceof Element ? anchor : anchor?.parentElement;
    if (element?.closest("li")) return;
    e.preventDefault();
    onEnter();
  };

  const onPaste = (e: ClipboardEvent<HTMLDivElement>) => {
    e.preventDefault();
    document.execCommand("insertText", false, e.clipboardData.getData("text/plain"));
    changed();
  };

  return (
    <div className={compact ? "rte rte-compact" : "rte"}>
      <div className="rte-toolbar" role="toolbar" aria-label="Formatting" aria-controls={`${labelId}-area`}>
        {TOOLS.map(({ command, label, face, cls, key }) => (
          <button
            key={command}
            type="button"
            className="rte-button"
            aria-label={label}
            title={key ? `${label} (${key})` : label}
            aria-pressed={!!active[command]}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => run(command)}
          >
            <span className={cls} aria-hidden="true">
              {face}
            </span>
          </button>
        ))}
        <button
          type="button"
          className="rte-button"
          aria-label="Link"
          title="Link"
          onMouseDown={(e) => e.preventDefault()}
          onClick={addLink}
        >
          Link
        </button>
        <button
          type="button"
          className="rte-button"
          aria-label="Clear formatting"
          title="Clear formatting"
          onMouseDown={(e) => e.preventDefault()}
          onClick={() => {
            run("removeFormat");
            run("unlink");
          }}
        >
          Clear formatting
        </button>
      </div>
      <div
        id={`${labelId}-area`}
        ref={area}
        className="rte-area"
        role="textbox"
        aria-multiline="true"
        aria-labelledby={labelId}
        tabIndex={0}
        contentEditable
        suppressContentEditableWarning
        data-placeholder={placeholder}
        onInput={changed}
        onKeyDown={onKeyDown}
        onPaste={onPaste}
      />
    </div>
  );
}
