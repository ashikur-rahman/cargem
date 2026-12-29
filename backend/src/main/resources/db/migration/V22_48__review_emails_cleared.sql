-- V22_48 — Review emails the system cleared by itself (ADR-150, MD-19, user 2026-12-29 09:49).
--
-- An email still waiting for review seven days after it arrived leaves the review list as a deleted one does (IGNORED).
-- system_cleared_at tells the system's clearing from a person's. The stored original stays. Additive.

ALTER TABLE integration_ingestion
    ADD COLUMN system_cleared_at TIMESTAMPTZ;

COMMENT ON COLUMN integration_ingestion.system_cleared_at IS
    'When the system cleared this email from the review list; empty when a person did (ADR-150)';
