-- V22_72: the photos, voice notes, videos and documents customers send on WhatsApp (decision 161). Additive.
--
-- Meta keeps such a file for 7 days. Cargem fetches it with the access token and keeps it like every other file.

CREATE TABLE whatsapp_media (
    message_id      BIGINT       PRIMARY KEY,
    dealership_id   BIGINT       NOT NULL,
    -- Meta's id of the file; of no use without the access token.
    wa_media_id     VARCHAR(64)  NOT NULL,
    mime_declared   VARCHAR(120),
    file_name       VARCHAR(255),
    -- WAITING: not fetched yet. REFUSED: a kind or size Cargem does not keep. LOST: Meta no longer has it.
    state           VARCHAR(8)   NOT NULL DEFAULT 'WAITING',
    stored_file_id  BIGINT,
    attempts        INTEGER      NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_whatsapp_media_message FOREIGN KEY (message_id, dealership_id)
        REFERENCES lead_messages (id, dealership_id) ON DELETE CASCADE,
    CONSTRAINT fk_whatsapp_media_dealership FOREIGN KEY (dealership_id)
        REFERENCES dealerships (id) ON DELETE RESTRICT,
    CONSTRAINT fk_whatsapp_media_file FOREIGN KEY (stored_file_id, dealership_id)
        REFERENCES stored_files (id, dealership_id) ON DELETE RESTRICT,
    CONSTRAINT ck_whatsapp_media_state CHECK (state IN ('WAITING', 'SAVED', 'REFUSED', 'LOST')),
    CONSTRAINT ck_whatsapp_media_saved CHECK ((state = 'SAVED') = (stored_file_id IS NOT NULL))
);
CREATE INDEX ix_whatsapp_media_waiting ON whatsapp_media (dealership_id, next_attempt_at) WHERE state = 'WAITING';

-- A voice note or a video can only come from a customer's message; uploads stay photos and PDFs.
ALTER TABLE stored_files DROP CONSTRAINT ck_stored_files_mime;
ALTER TABLE stored_files ADD CONSTRAINT ck_stored_files_mime CHECK (mime_detected IN (
    'image/jpeg', 'image/png', 'image/webp', 'application/pdf')
    OR (uploaded_via = 'WHATSAPP' AND mime_detected IN (
        'audio/ogg', 'audio/mpeg', 'audio/mp4', 'audio/aac', 'audio/amr', 'video/mp4', 'video/3gpp')));
ALTER TABLE stored_files DROP CONSTRAINT ck_stored_files_uploaded_via;
ALTER TABLE stored_files ADD CONSTRAINT ck_stored_files_uploaded_via
    CHECK (uploaded_via IN ('STAFF', 'CUSTOMER_LINK', 'WHATSAPP'));
ALTER TABLE stored_files DROP CONSTRAINT ck_stored_files_uploader;
ALTER TABLE stored_files ADD CONSTRAINT ck_stored_files_uploader
    CHECK (uploaded_via IN ('CUSTOMER_LINK', 'WHATSAPP') OR uploaded_by IS NOT NULL);
