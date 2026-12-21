-- V22_35: a later version of a provider record already on a lead is noted on it, and its ingestion row
-- records the outcome UPDATED (ADR-132 D2). Additive: widens one check constraint.
ALTER TABLE integration_ingestion DROP CONSTRAINT ck_integration_ingestion_outcome;
ALTER TABLE integration_ingestion ADD CONSTRAINT ck_integration_ingestion_outcome
    CHECK (lead_outcome IS NULL OR lead_outcome IN ('CREATED', 'ATTACHED', 'UPDATED'));
