-- V22_22: who assigned a lead, in which role and at which site (ADR-116, management meeting 2026-12-17 §9.4).
-- Additive. Existing rows keep NULL for both new columns: the role and site at the time were not recorded
-- and are not guessed. 'CREATED' marks the first assignment of a lead to the staff member who captured it,
-- which before this change was set on the lead but never written here.

ALTER TABLE lead_assignments
    ADD COLUMN actor_role VARCHAR(120),
    ADD COLUMN site_id    BIGINT;

ALTER TABLE lead_assignments
    ADD CONSTRAINT fk_lead_assignments_site_dealership
        FOREIGN KEY (site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT;

ALTER TABLE lead_assignments DROP CONSTRAINT ck_lead_assignments_type;
ALTER TABLE lead_assignments
    ADD CONSTRAINT ck_lead_assignments_type
        CHECK (assignment_type IN ('CREATED', 'MANUAL', 'ROUND_ROBIN', 'REASSIGN', 'BULK'));
