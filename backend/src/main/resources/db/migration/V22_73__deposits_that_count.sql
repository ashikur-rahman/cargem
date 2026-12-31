-- V22_73 — Which deposits on a lead count (ADR-162, user 2026-12-31).
--
-- A payment on a lead counts unless it is the same payment told twice, or it was removed. Before this, a reservation
-- email added its amount although the £99 had been typed in already or another email had reported it, and a payment
-- recorded by mistake could not be taken off.
--
--   same_as_id  what a reservation email reported was on the lead already: the payment it is about. The email's own
--               row stays, with its date, so nothing is dropped in silence and the email is not read as new again.
--   removed_*   a Sales Manager or System Admin took the payment off the lead: when, who and why.
--
-- Additive: rows already here keep counting. The previous application version ignores the columns, so after going back
-- to it a removed or repeated payment would count again until this version is back.

ALTER TABLE lead_reservations
    ADD COLUMN same_as_id     BIGINT,
    ADD COLUMN removed_at     TIMESTAMPTZ,
    ADD COLUMN removed_by     BIGINT,
    ADD COLUMN removed_reason VARCHAR(500),
    ADD CONSTRAINT fk_lres_same_as    FOREIGN KEY (same_as_id) REFERENCES lead_reservations (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_lres_removed_by FOREIGN KEY (removed_by) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_lres_same_as    CHECK (same_as_id IS NULL OR (same_as_id <> id AND method IS NULL)),
    ADD CONSTRAINT ck_lres_removed    CHECK (
        (removed_at IS NULL AND removed_by IS NULL AND removed_reason IS NULL)
        OR (removed_at IS NOT NULL AND removed_reason IS NOT NULL AND length(trim(removed_reason)) > 0));

CREATE INDEX ix_lres_same_as ON lead_reservations (same_as_id) WHERE same_as_id IS NOT NULL;

COMMENT ON COLUMN lead_reservations.same_as_id IS
    'The payment on the same lead that this reservation email reported again; such a row does not count (ADR-162)';
COMMENT ON COLUMN lead_reservations.removed_at IS
    'When a manager removed the payment from the lead; a removed payment does not count (ADR-162)';
