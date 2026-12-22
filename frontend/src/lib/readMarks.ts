import { useState } from "react";

/** Ids marked read, kept in this browser under {@code key}. */
export function useReadMarks(key: string) {
  const [read, setRead] = useState<string[]>(() => {
    try {
      return (JSON.parse(localStorage.getItem(key) ?? "[]") as unknown[]).map(String);
    } catch {
      return [];
    }
  });
  /** Marks {@code ids} read, keeping only ids in {@code live} so the list does not grow for ever. */
  function mark(ids: string[], live: string[]) {
    const keep = new Set(live);
    const next = [...new Set([...read, ...ids])].filter((i) => keep.has(i));
    setRead(next);
    try {
      localStorage.setItem(key, JSON.stringify(next));
    } catch {
      /* private mode: the marks last for this page only */
    }
  }
  return { read, mark };
}
