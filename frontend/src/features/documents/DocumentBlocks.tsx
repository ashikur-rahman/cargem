import type { Block, Span } from "./api";

function Spans({ spans }: { spans: Span[] }) {
  return (
    <>
      {spans.map((s, i) => {
        const text = s.missing ? (
          <mark className="doc-missing">{s.text}</mark>
        ) : (
          s.text
        );
        return s.bold ? (
          <strong key={i}>{text}</strong>
        ) : (
          <span key={i}>{text}</span>
        );
      })}
    </>
  );
}

/**
 * A rendered template drawn from structured blocks: headings, paragraphs, bullet lists and bold.
 * The server never sends HTML for a screen to inject (AGENTS §6.7), so a value or a template line
 * can only ever appear as text.
 */
export default function DocumentBlocks({ blocks }: { blocks: Block[] }) {
  return (
    <div className="doc-body">
      {blocks.map((b, i) => {
        if (b.kind === "HEADING") {
          return (
            <h3 key={i} className="doc-heading">
              <Spans spans={b.items[0] ?? []} />
            </h3>
          );
        }
        if (b.kind === "BULLETS") {
          return (
            <ul key={i}>
              {b.items.map((item, j) => (
                <li key={j}>
                  <Spans spans={item} />
                </li>
              ))}
            </ul>
          );
        }
        return (
          <p key={i}>
            {b.items.map((line, j) => (
              <span key={j} className="doc-line">
                <Spans spans={line} />
              </span>
            ))}
          </p>
        );
      })}
    </div>
  );
}
