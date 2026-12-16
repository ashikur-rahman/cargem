-- V22_15: per-source window for the quiet-source warning (ADR-107). Additive, nullable:
-- null = default (48 h for a source that has produced an automatic lead), 0 = not watched.

ALTER TABLE lead_sources ADD COLUMN quiet_after_hours SMALLINT;

ALTER TABLE lead_sources ADD CONSTRAINT ck_lead_sources_quiet_after_hours
    CHECK (quiet_after_hours IS NULL OR quiet_after_hours BETWEEN 0 AND 720);
