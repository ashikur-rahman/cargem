import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { ErrorState } from "@/components/feedback/States";
import Icon from "@/components/ui/Icon";
import RichTextEditor from "@/features/crm/components/RichTextEditor";
import { ACCEPT, MAX_FILES } from "@/features/chat/compress";
import { usePendingFiles } from "@/features/chat/pending";
import PendingFiles from "@/features/chat/components/PendingFiles";
import { randomId } from "@/lib/browser";
import {
  chatApi,
  initials,
  mergeMessages,
  type ChatMessage,
} from "@/features/chat/api";
import GroupInfoDialog from "@/features/chat/components/GroupInfoDialog";
import MessageList from "@/features/chat/components/MessageList";
import { ApiError } from "@/lib/api-client";
import { formatDayHeading } from "@/lib/format";

/** How often the open conversation asks for new messages (ADR-126). */
export const OPEN_POLL_MS = 4_000;

/**
 * One conversation: header, members, history by day, and the message box (EP-CHAT-005…009). The
 * newest page is polled; earlier pages load on request and stay. Reading moves the read position
 * forward. There is no edit or delete anywhere (ADR-127).
 */
export default function ChatThread({ id }: { id: number }) {
  const qc = useQueryClient();
  const [older, setOlder] = useState<ChatMessage[]>([]);
  const [hasEarlier, setHasEarlier] = useState<boolean | null>(null);
  const [day, setDay] = useState("");
  const [text, setText] = useState("");
  // Bumped after a send so the editor starts empty again; it keeps its own content.
  const [editorKey, setEditorKey] = useState(0);
  const [info, setInfo] = useState(false);
  const scroller = useRef<HTMLDivElement>(null);
  const lastSeen = useRef(0);

  const detail = useQuery({
    queryKey: ["chat", "conversation", id],
    queryFn: () => chatApi.conversation(id),
  });
  const latest = useQuery({
    queryKey: ["chat", "latest", id],
    queryFn: () => chatApi.messages(id),
    refetchInterval: day ? false : OPEN_POLL_MS,
  });
  const daysForPicker = useQuery({
    queryKey: ["chat", "days", id],
    queryFn: () => chatApi.days(id),
  });
  const dayMessages = useQuery({
    queryKey: ["chat", "day", id, day],
    queryFn: () => chatApi.messages(id, { day }),
    enabled: !!day,
  });

  const messages = day
    ? (dayMessages.data?.messages ?? [])
    : mergeMessages(older, latest.data?.messages ?? []);
  const earlierAvailable = hasEarlier ?? latest.data?.hasEarlier ?? false;
  const newestId = messages.length ? messages[messages.length - 1]!.id : 0;

  // Mark read when new messages from others arrive while this conversation is open and visible.
  const read = useMutation({
    mutationFn: (lastId: number) => chatApi.markRead(id, lastId),
    onSuccess: (u) => {
      qc.setQueryData(["chat", "unread"], u);
      void qc.invalidateQueries({ queryKey: ["chat", "conversations"] });
    },
  });
  useEffect(() => {
    if (day || !newestId || newestId <= lastSeen.current) return;
    if (
      typeof document !== "undefined" &&
      document.visibilityState === "hidden"
    )
      return;
    lastSeen.current = newestId;
    read.mutate(newestId);
    // read is stable enough; only the newest id matters here.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [newestId, day]);

  // Keep the newest message in view when it arrives, unless the reader has scrolled up.
  const nearBottom = useRef(true);
  useEffect(() => {
    const el = scroller.current;
    if (el && nearBottom.current) el.scrollTop = el.scrollHeight;
  }, [newestId]);

  const loadEarlier = useMutation({
    mutationFn: () => chatApi.messages(id, { before: messages[0]?.id }),
    onSuccess: (page) => {
      setOlder((o) => mergeMessages(page.messages, o));
      setHasEarlier(page.hasEarlier);
    },
  });

  const pending = usePendingFiles();
  const picker = useRef<HTMLInputElement>(null);
  const [dragging, setDragging] = useState(false);
  const send = useMutation({
    mutationFn: ({ body, files }: { body: string; files: File[] }) =>
      files.length > 0
        ? chatApi.sendWithFiles(id, body, randomId(), files)
        : chatApi.send(id, body, randomId()),
    onSuccess: () => {
      pending.clear();
      setText("");
      setEditorKey((k) => k + 1);
      nearBottom.current = true;
      void qc.invalidateQueries({ queryKey: ["chat", "latest", id] });
      void qc.invalidateQueries({ queryKey: ["chat", "conversations"] });
      void qc.invalidateQueries({ queryKey: ["chat", "days", id] });
    },
  });

  const canSend =
    (text.trim().length > 0 || pending.files.length > 0) &&
    text.length <= 4000 &&
    !pending.busy &&
    !pending.tooLarge &&
    !send.isPending;

  function submit() {
    if (canSend) send.mutate({ body: text.trim(), files: pending.files });
  }

  if (detail.isLoading)
    return <div className="card skeleton-block chat-skeleton" />;
  if (detail.isError || !detail.data) {
    return (
      <ErrorState
        message="Could not open this conversation."
        requestId={
          detail.error instanceof ApiError
            ? detail.error.problem.requestId
            : undefined
        }
        onRetry={() => void detail.refetch()}
      />
    );
  }
  const c = detail.data;
  const current = c.participants.filter((p) => !p.leftAt);

  return (
    <section className="card chat-thread" aria-labelledby="chat-thread-title">
      <header className="chat-thread-header">
        <span
          className={`chat-avatar${c.kind === "GROUP" ? " is-group" : ""}`}
          aria-hidden="true"
        >
          {initials(c.name)}
        </span>
        <div className="chat-thread-title">
          <h2 id="chat-thread-title">{c.name}</h2>
          <p className="text-subtle">
            {c.kind === "GROUP"
              ? `${current.length} member${current.length === 1 ? "" : "s"}${c.description ? ` · ${c.description}` : ""}`
              : "Private conversation"}
          </p>
        </div>
        <div className="chat-thread-tools">
          <label htmlFor="chat-day" className="visually-hidden">
            Go to a day
          </label>
          <select
            id="chat-day"
            value={day}
            onChange={(e) => setDay(e.target.value)}
          >
            <option value="">Latest</option>
            {(daysForPicker.data?.days ?? []).map((d) => (
              <option key={d.day} value={d.day}>
                {formatDayHeading(d.day)} ({d.messages})
              </option>
            ))}
          </select>
          {c.kind === "GROUP" && (
            <button
              type="button"
              className="button-secondary"
              onClick={() => setInfo(true)}
            >
              {c.canManage ? "Manage group" : "Group info"}
            </button>
          )}
        </div>
      </header>

      <div
        className="chat-scroll"
        ref={scroller}
        onScroll={(e) => {
          const el = e.currentTarget;
          nearBottom.current =
            el.scrollHeight - el.scrollTop - el.clientHeight < 80;
        }}
      >
        {day && (
          <p className="notice chat-day-notice" role="status">
            Showing {formatDayHeading(day)}.{" "}
            <button
              type="button"
              className="button-ghost"
              onClick={() => setDay("")}
            >
              Back to latest
            </button>
          </p>
        )}
        {!day && earlierAvailable && (
          <p className="chat-earlier">
            <button
              type="button"
              className="button-ghost"
              disabled={loadEarlier.isPending}
              onClick={() => loadEarlier.mutate()}
            >
              {loadEarlier.isPending ? "Loading…" : "Show earlier messages"}
            </button>
          </p>
        )}
        {(latest.isLoading || dayMessages.isLoading) && (
          <p className="text-subtle">Loading messages…</p>
        )}
        {latest.isError && !day && (
          <p className="form-error" role="alert">
            Could not load messages.{" "}
            <button
              type="button"
              className="button-ghost"
              onClick={() => void latest.refetch()}
            >
              Try again
            </button>
          </p>
        )}
        {messages.length === 0 &&
          !latest.isLoading &&
          !dayMessages.isLoading && (
            <p className="text-subtle chat-empty">
              No messages yet. Say hello.
            </p>
          )}
        <MessageList
          messages={messages}
          kind={c.kind}
          readStatus
          onImageLoad={() => {
            const el = scroller.current;
            if (el && nearBottom.current) el.scrollTop = el.scrollHeight;
          }}
        />
      </div>

      {c.canPost ? (
        <form
          className={`chat-composer${text.trim() ? "" : " is-empty"}${dragging ? " is-dragging" : ""}`}
          aria-label={`Message ${c.name}`}
          onSubmit={(e) => {
            e.preventDefault();
            submit();
          }}
          onDragOver={(e) => {
            if (e.dataTransfer.types.includes("Files")) {
              e.preventDefault();
              setDragging(true);
            }
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={(e) => {
            if (e.dataTransfer.files.length > 0) {
              e.preventDefault();
              setDragging(false);
              void pending.add([...e.dataTransfer.files]);
            }
          }}
        >
          <span id="chat-input-label" className="visually-hidden">
            Message
          </span>
          <RichTextEditor
            key={editorKey}
            labelId="chat-input-label"
            compact
            placeholder={`Message ${c.name}`}
            onChange={setText}
            onEnter={submit}
          />
          <PendingFiles items={pending.items} onRemove={pending.remove} />
          {(pending.error || pending.tooLarge) && (
            <p className="form-error chat-send-error" role="alert">
              {pending.error ??
                "The files of one message can be at most 20 MB together."}
            </p>
          )}
          <div className="chat-composer-foot">
            <input
              ref={picker}
              id="chat-files"
              aria-label="Attach files"
              type="file"
              multiple
              accept={ACCEPT}
              className="visually-hidden"
              tabIndex={-1}
              onChange={(e) => {
                const chosen = e.target.files ? [...e.target.files] : [];
                e.target.value = "";
                void pending.add(chosen);
              }}
            />
            <button
              type="button"
              className="button-secondary chat-attach"
              onClick={() => picker.current?.click()}
              disabled={pending.items.length >= MAX_FILES}
              title="Attach photos or PDFs (up to 5; photos are compressed)"
            >
              <Icon name="paperclip" size={16} />
              Attach
            </button>
            <span className="chat-composer-hint">
              <kbd>Enter</kbd> to send · <kbd>Shift</kbd> + <kbd>Enter</kbd> for
              a new line
            </span>
            {text.length > 3600 && (
              <span
                className={`chat-composer-count${text.length > 4000 ? " is-over" : ""}`}
              >
                {text.length} / 4000
              </span>
            )}
            <button
              type="submit"
              className="button-primary chat-send"
              disabled={!canSend}
            >
              {send.isPending ? "Sending…" : "Send"}
              <Icon name="send" size={16} />
            </button>
          </div>
          {send.isError && (
            <p className="form-error chat-send-error" role="alert">
              {send.error instanceof ApiError
                ? send.error.problem.detail
                : "The message was not sent."}
            </p>
          )}
        </form>
      ) : (
        <p className="notice chat-left-notice" role="note">
          You are no longer a member of this group. You can read what was said
          while you were in it.
        </p>
      )}
      <p className="chat-retention">
        Messages are kept permanently and cannot be edited or deleted. A system
        administrator may review them.
      </p>

      {c.kind === "GROUP" && info && (
        <GroupInfoDialog open={info} onClose={() => setInfo(false)} group={c} />
      )}
    </section>
  );
}
