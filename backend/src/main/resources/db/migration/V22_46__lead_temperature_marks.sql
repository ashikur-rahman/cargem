-- V22_46 — Hot, warm and cold marked by hand (ADR-149, user 2026-12-29 09:49).
--
-- The system works out a lead's temperature from its activity each time it is shown and stores nothing. A person's own
-- mark is kept in leads.temperature (V16) with who, when and why, and wins for seven days. An empty temperature_set_at
-- means no mark, whatever the column says. Additive: the previous application version ignores the new columns.

ALTER TABLE leads
    ADD COLUMN temperature_set_by BIGINT,
    ADD COLUMN temperature_set_at TIMESTAMPTZ,
    ADD COLUMN temperature_reason VARCHAR(500),
    ADD CONSTRAINT fk_leads_temperature_set_by FOREIGN KEY (temperature_set_by)
        REFERENCES users (id) ON DELETE SET NULL;
