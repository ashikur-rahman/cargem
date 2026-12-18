-- ADR-130: the signed (or acknowledged) PDF kept with the customer's documents. Written once, when
-- the customer completes the document, or on first download for one completed before this.
ALTER TABLE generated_documents
    ADD COLUMN signed_pdf_file_id BIGINT;

ALTER TABLE generated_documents
    ADD CONSTRAINT fk_generated_documents_signed_pdf
        FOREIGN KEY (signed_pdf_file_id) REFERENCES stored_files (id) ON DELETE SET NULL;
