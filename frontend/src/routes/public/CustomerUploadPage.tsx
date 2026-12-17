import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { useParams } from "react-router-dom";
import {
  customerDocumentsApi,
  type PublicRequest,
} from "@/features/documents/customerDocuments";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import "@/styles/documents.css";

const MAX_BYTES = 20 * 1024 * 1024;
const ACCEPT = "image/jpeg,image/png,application/pdf";

const STATUS: Record<
  PublicRequest["items"][number]["status"],
  { label: string; tone: string }
> = {
  NEEDED: { label: "Needed", tone: "badge-muted" },
  RECEIVED: { label: "Received, thank you", tone: "badge-info" },
  ACCEPTED: { label: "Accepted", tone: "badge-success" },
  SEND_AGAIN: { label: "Please send it again", tone: "badge-warning" },
};

function UploadItem({
  token,
  item,
  disabled,
}: {
  token: string;
  item: PublicRequest["items"][number];
  disabled: boolean;
}) {
  const queryClient = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const [tooBig, setTooBig] = useState(false);
  const upload = useMutation({
    mutationFn: (file: File) =>
      customerDocumentsApi.publicUpload(token, item.publicId, file),
    onSuccess: (result) =>
      queryClient.setQueryData(["public-request", token], result),
    onSettled: () => {
      if (input.current) input.current.value = "";
    },
  });
  const status = STATUS[item.status];
  const canSend =
    item.status === "NEEDED" ||
    item.status === "SEND_AGAIN" ||
    item.status === "RECEIVED";
  const id = `cu-file-${item.publicId}`;
  return (
    <li className="cu-item">
      <div className="cu-item-row">
        <h2 className="cu-item-title">{item.label}</h2>
        <span className={`badge ${status.tone}`}>{status.label}</span>
      </div>
      {item.rejectReason && (
        <p className="cu-reason">
          {item.rejectReason}. Please send a clear photo or PDF.
        </p>
      )}
      {canSend && item.status !== "ACCEPTED" && (
        <div className="cu-pick">
          <label htmlFor={id} className="button-secondary">
            {item.status === "RECEIVED"
              ? "Add another page"
              : "Take a photo or choose a file"}
          </label>
          <input
            ref={input}
            id={id}
            className="visually-hidden"
            type="file"
            accept={ACCEPT}
            disabled={disabled || upload.isPending}
            onChange={(e) => {
              const file = e.target.files?.[0];
              if (!file) return;
              if (file.size > MAX_BYTES) {
                setTooBig(true);
                e.target.value = "";
                return;
              }
              setTooBig(false);
              upload.mutate(file);
            }}
          />
          {upload.isPending && (
            <span role="status" className="text-subtle">
              Sending…
            </span>
          )}
        </div>
      )}
      {tooBig && (
        <p className="form-error" role="alert">
          That file is larger than 20 MB. Please send a smaller photo or PDF.
        </p>
      )}
      {upload.isError && (
        <p className="form-error" role="alert">
          {upload.error instanceof ApiError
            ? upload.error.problem.detail
            : "It was not sent. Please try again."}
        </p>
      )}
    </li>
  );
}

/**
 * The page a customer opens to send documents (ADR-124, EP-DOC-024/025). No login and no staff
 * names: what was asked for, a button per item that opens the camera or files, and what has been
 * received. Any failure reads the same, so an old link reveals nothing.
 */
export default function CustomerUploadPage() {
  const { token = "" } = useParams();
  const request = useQuery({
    queryKey: ["public-request", token],
    queryFn: () => customerDocumentsApi.publicRequest(token),
    retry: false,
    refetchOnWindowFocus: false,
  });

  useEffect(() => {
    // The link is a credential: keep it out of the window title and other sites' referrers.
    document.title = request.data
      ? `Send your documents · ${request.data.dealershipName}`
      : "Send your documents";
    const meta = document.createElement("meta");
    meta.name = "referrer";
    meta.content = "no-referrer";
    document.head.appendChild(meta);
    const robots = document.createElement("meta");
    robots.name = "robots";
    robots.content = "noindex, nofollow";
    document.head.appendChild(robots);
    return () => {
      meta.remove();
      robots.remove();
    };
  }, [request.data]);

  if (request.isLoading) {
    return (
      <main className="cd-public" aria-busy="true">
        <p role="status">Opening…</p>
      </main>
    );
  }
  if (request.isError || !request.data) {
    const rateLimited =
      request.error instanceof ApiError && request.error.status === 429;
    return (
      <main className="cd-public">
        <div className="cd-public-paper">
          <h1>
            {rateLimited
              ? "Please try again shortly"
              : "This link is no longer valid"}
          </h1>
          <p>
            {rateLimited
              ? "This link was opened many times in a short time. Wait a few minutes and try again."
              : "Please contact the dealership and ask for a new link."}
          </p>
        </div>
      </main>
    );
  }

  const r = request.data;
  const outOfRoom = r.filesRemaining <= 0;
  const allIn = r.items.every(
    (i) => i.status === "RECEIVED" || i.status === "ACCEPTED",
  );
  return (
    <main className="cd-public">
      <header className="cd-public-header">
        <p className="cd-public-from">{r.dealershipName}</p>
      </header>
      <article className="cd-public-paper" aria-labelledby="cu-title">
        <h1 id="cu-title" className="cd-public-title">
          Send your documents
        </h1>
        <p>
          {r.customerFirstName
            ? `Hello ${r.customerFirstName}, please`
            : "Please"}{" "}
          send us the documents below. A clear photo from your phone is fine, or
          a PDF. Each file can be up to 20 MB.
        </p>
        {r.message && <p className="cu-message">{r.message}</p>}
        <ul className="cu-items">
          {r.items.map((i) => (
            <UploadItem
              key={i.publicId}
              token={token}
              item={i}
              disabled={!r.open || outOfRoom}
            />
          ))}
        </ul>
        {!r.open && (
          <p className="notice" role="status">
            We have everything we asked for. Thank you.
          </p>
        )}
        {r.open && allIn && (
          <p className="notice" role="status">
            Thank you. We have received your documents and will check them.
          </p>
        )}
        {outOfRoom && r.open && (
          <p className="form-error" role="alert">
            You have sent the most files allowed on this link. Please contact
            the dealership.
          </p>
        )}
        <p className="text-subtle cu-privacy">
          Your files are sent securely and kept only by {r.dealershipName}. Do
          not share this link.
          {r.expiresAt && <> It works until {formatDate(r.expiresAt)}.</>}
        </p>
      </article>
    </main>
  );
}
