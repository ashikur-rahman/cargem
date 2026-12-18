import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import Icon from "@/components/ui/Icon";
import { chatApi, initials, type Person } from "@/features/chat/api";

/**
 * Colleagues who can chat, searchable by name (EP-CHAT-001). In single mode a click chooses one; in
 * multiple mode each name toggles a tick.
 */
export default function PeoplePicker({
  id,
  selected,
  onToggle,
  exclude = [],
  multiple,
}: {
  id: string;
  selected: number[];
  onToggle: (person: Person) => void;
  exclude?: number[];
  multiple: boolean;
}) {
  const [q, setQ] = useState("");
  const people = useQuery({
    queryKey: ["chat", "people"],
    queryFn: () => chatApi.people(),
  });
  const needle = q.trim().toLowerCase();
  const list = (people.data?.people ?? []).filter(
    (p) =>
      !exclude.includes(p.id) &&
      (!needle || p.name.toLowerCase().includes(needle)),
  );
  return (
    <div className="chat-picker">
      <label htmlFor={id} className="visually-hidden">
        Search colleagues by name
      </label>
      <span className="board-search-box">
        <Icon name="search" size={16} />
        <input
          id={id}
          type="search"
          placeholder="Search by name"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          autoComplete="off"
        />
      </span>
      {people.isLoading && <p className="text-subtle">Loading colleagues…</p>}
      {people.isError && (
        <p className="form-error" role="alert">
          Could not load colleagues.
        </p>
      )}
      {people.data && list.length === 0 && (
        <p className="text-subtle">No one matches.</p>
      )}
      <ul className="chat-picker-list">
        {list.map((p) => {
          const chosen = selected.includes(p.id);
          return (
            <li key={p.id}>
              <button
                type="button"
                className={`chat-picker-item${chosen ? " is-chosen" : ""}`}
                aria-pressed={multiple ? chosen : undefined}
                onClick={() => onToggle(p)}
              >
                <span className="chat-avatar" aria-hidden="true">
                  {initials(p.name)}
                </span>
                <span className="chat-picker-name">{p.name}</span>
                {multiple && chosen && <span className="chip">Added</span>}
              </button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
