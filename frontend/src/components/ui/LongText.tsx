import { useState } from "react";

/** More than this and a text is cut, with a button to show the rest. */
const MAX_LINES = 6;
const MAX_CHARACTERS = 420;

/** Text as it was typed, line breaks included; a long one is cut until someone asks for all of it. */
export default function LongText({
  text,
  className = "",
  whole = false,
}: {
  text: string;
  className?: string;
  /** Always show all of it. */
  whole?: boolean;
}) {
  const [all, setAll] = useState(false);
  const long =
    !whole &&
    (text.length > MAX_CHARACTERS || text.split("\n").length > MAX_LINES);
  return (
    <>
      <p className={`long-text ${long && !all ? "is-cut " : ""}${className}`.trim()}>
        {text}
      </p>
      {long && (
        <button
          type="button"
          className="long-text-more"
          aria-expanded={all}
          onClick={() => setAll((a) => !a)}
        >
          {all ? "Show less" : "Show all"}
        </button>
      )}
    </>
  );
}
