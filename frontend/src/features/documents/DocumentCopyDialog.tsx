import { useQuery } from "@tanstack/react-query";
import Dialog from "@/components/ui/Dialog";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { formatDate } from "@/lib/format";
import DocumentBlocks from "./DocumentBlocks";
import EvidenceDetails from "./EvidenceDetails";
import { DOCUMENT_STATUS, customerDocumentsApi } from "./customerDocuments";

/**
 * The staff copy of an issued document (EP-DOC-028): the text exactly as the customer saw it, its
 * status, and the evidence of what the customer did — typed name, signature, time, address and the
 * fingerprint of the text (ADR-123).
 */
export default function DocumentCopyDialog({
  documentPublicId,
  onClose,
}: {
  documentPublicId: string | null;
  onClose: () => void;
}) {
  const copy = useQuery({
    queryKey: ["documents", "copy", documentPublicId],
    queryFn: () => customerDocumentsApi.copy(documentPublicId!),
    enabled: documentPublicId !== null,
  });
  const d = copy.data?.document;
  return (
    <Dialog
      open={documentPublicId !== null}
      title={d ? `${d.title} · ${d.reference}` : "Document"}
      onClose={onClose}
      wide
    >
      {copy.isLoading && <TableSkeleton rows={4} columns={1} />}
      {copy.isError && (
        <ErrorState
          message="Could not open the document."
          onRetry={() => void copy.refetch()}
        />
      )}
      {copy.data && d && (
        <div className="cd-copy">
          <p className="text-subtle cd-meta">
            {DOCUMENT_STATUS[d.status]} · version {d.templateVersionNo} · issued{" "}
            {formatDate(d.createdAt)} by {d.issuedByName}
            {d.expiresAt &&
              d.status !== "SIGNED" &&
              d.status !== "ACKNOWLEDGED" && (
                <> · link expires {formatDate(d.expiresAt)}</>
              )}
          </p>
          <div className="cd-copy-paper">
            <DocumentBlocks blocks={copy.data.blocks} />
          </div>
          {d.evidence ? (
            <section className="cd-copy-evidence" aria-label="Evidence">
              <h3 className="cd-title">
                {d.evidence.kind === "SIGNATURE"
                  ? "Signed by the customer"
                  : "Acknowledged by the customer"}
              </h3>
              <EvidenceDetails e={d.evidence} doc={d} open />
            </section>
          ) : (
            <p className="text-subtle">
              The customer has not completed it yet.
            </p>
          )}
        </div>
      )}
    </Dialog>
  );
}
