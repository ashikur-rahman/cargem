-- V22_76: a WhatsApp chat of somebody Cargem does not know waits for a person (decision 170, user 2026-12-31, 15:36). Additive.
--
-- Until this version an unknown number became a customer and a lead by itself. Now the chat waits in WhatsApp Intake,
-- where it is made a lead, put in junk or blocked. What already became a lead stays one.
ALTER TABLE whatsapp_conversations
    -- Null for a chat that waits for nobody: it is on a lead, or only staff wrote in it.
    ADD COLUMN intake_state    VARCHAR(8),
    -- Who put it in junk, blocked it or took it back last.
    ADD COLUMN reviewed_by     BIGINT,
    ADD COLUMN reviewed_at     TIMESTAMPTZ,
    -- Since when Meta blocks the person. Null while only Cargem does: Meta blocks nobody who has not written for 24 hours.
    ADD COLUMN meta_blocked_at TIMESTAMPTZ,
    -- When Meta last refused to block the person. It is asked again only once they write after that.
    ADD COLUMN meta_refused_at TIMESTAMPTZ;
ALTER TABLE whatsapp_conversations
    ADD CONSTRAINT ck_whatsapp_conversations_intake CHECK (intake_state IN ('NEW', 'JUNK', 'BLOCKED')),
    ADD CONSTRAINT fk_whatsapp_conversations_reviewed_by
        FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX ix_whatsapp_conversations_intake
    ON whatsapp_conversations (dealership_id, intake_state, last_message_at DESC) WHERE intake_state IS NOT NULL;

UPDATE whatsapp_conversations SET intake_state = 'NEW' WHERE hold_reason IS NOT NULL;
