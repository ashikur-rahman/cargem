import { useCallback, useEffect, useRef, useState } from "react";
import { randomId } from "@/lib/browser";
import {
  accepted,
  compressImage,
  formatBytes,
  MAX_FILE_BYTES,
  MAX_FILES,
  MAX_TOTAL_BYTES,
} from "@/features/chat/compress";

/** A file chosen for the next message, compressed in the browser before it is sent (ADR-131). */
export type PendingFile = {
  key: string;
  name: string;
  originalSize: number;
  /** Null while it is being compressed. */
  file: File | null;
  /** A local preview for a photo, revoked when it is removed or sent. */
  preview: string | null;
};

/** The files waiting to go with the next message, with the limits the server also enforces. */
export function usePendingFiles() {
  const [items, setItems] = useState<PendingFile[]>([]);
  const [error, setError] = useState<string | null>(null);
  const live = useRef(items);
  live.current = items;

  useEffect(
    () => () => {
      for (const i of live.current)
        if (i.preview) URL.revokeObjectURL(i.preview);
    },
    [],
  );

  const add = useCallback(async (chosen: File[]) => {
    setError(null);
    const current = live.current;
    const wrong = chosen.filter((f) => !accepted(f));
    if (wrong.length > 0) {
      setError(
        `${wrong[0]!.name} can't be sent. Attach photos (JPEG or PNG) or PDFs.`,
      );
    }
    const usable = chosen
      .filter(accepted)
      .slice(0, Math.max(0, MAX_FILES - current.length));
    if (chosen.filter(accepted).length > usable.length) {
      setError(`Attach at most ${MAX_FILES} files to one message.`);
    }
    const added: PendingFile[] = usable.map((f) => ({
      key: randomId(),
      name: f.name,
      originalSize: f.size,
      file: null,
      preview: null,
    }));
    setItems((all) => [...all, ...added]);
    await Promise.all(
      usable.map(async (original, n) => {
        const key = added[n]!.key;
        const file = await compressImage(original);
        if (file.size > MAX_FILE_BYTES) {
          setItems((all) => all.filter((i) => i.key !== key));
          setError(
            `${original.name} is ${formatBytes(file.size)}; each file can be at most 10 MB.`,
          );
          return;
        }
        const preview = file.type.startsWith("image/")
          ? URL.createObjectURL(file)
          : null;
        setItems((all) =>
          all.map((i) =>
            i.key === key ? { ...i, file, name: file.name, preview } : i,
          ),
        );
      }),
    );
  }, []);

  const remove = useCallback((key: string) => {
    setItems((all) => {
      const gone = all.find((i) => i.key === key);
      if (gone?.preview) URL.revokeObjectURL(gone.preview);
      return all.filter((i) => i.key !== key);
    });
    setError(null);
  }, []);

  const clear = useCallback(() => {
    for (const i of live.current) if (i.preview) URL.revokeObjectURL(i.preview);
    setItems([]);
    setError(null);
  }, []);

  const busy = items.some((i) => i.file === null);
  const files = items.flatMap((i) => (i.file ? [i.file] : []));
  const total = files.reduce((n, f) => n + f.size, 0);
  const tooLarge = total > MAX_TOTAL_BYTES;
  return { items, files, busy, error, tooLarge, add, remove, clear };
}
