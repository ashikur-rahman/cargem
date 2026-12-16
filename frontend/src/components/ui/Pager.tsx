/** Previous and next for a paged list: "Page 2 of 5 · 131 emails". Hidden for a single page. */
export default function Pager({
  page,
  totalPages,
  total,
  noun = "leads",
  onPage,
}: {
  page: number;
  totalPages: number;
  total: number;
  noun?: string;
  onPage: (page: number) => void;
}) {
  if (totalPages <= 1) return null;
  return (
    <nav className="pager no-print" aria-label="Pages">
      <button type="button" className="button-secondary" disabled={page === 0} onClick={() => onPage(page - 1)}>
        Previous
      </button>
      <span className="text-muted">
        Page {page + 1} of {totalPages} · {total} {noun}
      </span>
      <button type="button" className="button-secondary" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>
        Next
      </button>
    </nav>
  );
}
