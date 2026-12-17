-- V22_21: finance emails get their own tab (ADR-113). A sender address containing "finance" marks
-- the item; set on arrival from now on, filled here from the stored original. Additive.

ALTER TABLE integration_ingestion ADD COLUMN is_finance BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE integration_ingestion
SET is_finance = TRUE
WHERE lower(raw_payload ->> 'from') LIKE '%finance%';

CREATE INDEX ix_integration_ingestion_finance_received
    ON integration_ingestion (dealership_id, is_finance, received_at DESC);
