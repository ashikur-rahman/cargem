-- In-house electronic signature (ADR-123, SIG-R-1..5): the customer types their name, draws a
-- signature and ticks consent. The drawn signature is kept as the pen strokes themselves (points in a
-- 600 x 200 box), not as an image file, so it needs no file store and is redrawn exactly on the
-- lead, the profile and the printed copy. signature_sha256 fingerprints the strokes.
ALTER TABLE document_acknowledgements
    ADD COLUMN signature_strokes JSONB,
    ADD COLUMN signature_sha256  CHAR(64);

-- A signature through the customer link must carry its strokes; a wet-signed upload (SIG-R-6) keeps
-- its file in signature_file_id instead.
ALTER TABLE document_acknowledgements
    ADD CONSTRAINT ck_document_acknowledgements_signature_artefact CHECK (
        kind <> 'SIGNATURE'
        OR (method = 'CUSTOMER_LINK' AND signature_strokes IS NOT NULL AND signature_sha256 IS NOT NULL)
        OR (method = 'UPLOAD' AND signature_file_id IS NOT NULL)
    );
