-- V22_34: lead API gateway (ADR-132). Additive only.
-- integration_ingestion: which channel a record came through, so the email intake lists only emails
-- and the gateway lists only provider records (D1), and whether it came from a provider's sandbox.
-- lead_messages: a PORTAL channel for a message the customer wrote on a marketplace (an Autotrader deal).
ALTER TABLE integration_ingestion
    ADD COLUMN channel VARCHAR(8) NOT NULL DEFAULT 'EMAIL',
    ADD COLUMN sandbox BOOLEAN    NOT NULL DEFAULT FALSE;

ALTER TABLE integration_ingestion
    ADD CONSTRAINT ck_integration_ingestion_channel CHECK (channel IN ('EMAIL', 'API'));

CREATE INDEX ix_integration_ingestion_channel
    ON integration_ingestion (dealership_id, channel, received_at DESC);

ALTER TABLE lead_messages DROP CONSTRAINT ck_lead_messages_channel;
ALTER TABLE lead_messages ADD CONSTRAINT ck_lead_messages_channel
    CHECK (channel IN ('SMS', 'EMAIL', 'WHATSAPP', 'PHONE_NOTE', 'NOTE', 'PORTAL'));
