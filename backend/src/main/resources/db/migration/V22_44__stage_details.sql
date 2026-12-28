-- V22_44 — What a lead brings into a stage (ADR-145, user 2026-12-28 13:49 and 13:54).
--
-- A person who moves a lead into Commu. Started says how the customer was contacted, into Reserved / Deposit what was
-- paid and how, and into Viewing or Handover when it is booked. The contact is kept on the move itself, the payment
-- beside the reservations that emails report, and the booking is the same crm_activities row Schedule makes.
-- Additive: the previous application version ignores the new columns, and its own inserts still work.

ALTER TABLE lead_stage_history
    ADD COLUMN contact_channels VARCHAR(40),
    ADD COLUMN note             VARCHAR(1000),
    ADD CONSTRAINT ck_lead_stage_history_channels CHECK (
        contact_channels IS NULL
        OR contact_channels ~ '^(EMAIL|SMS|WHATSAPP|CALL)(,(EMAIL|SMS|WHATSAPP|CALL)){0,3}$');

COMMENT ON COLUMN lead_stage_history.contact_channels IS
    'How the customer was contacted before this move: EMAIL, SMS, WHATSAPP, CALL, joined by commas (ADR-145)';

-- method is empty for a payment an email reported.
ALTER TABLE lead_reservations
    ADD COLUMN method      VARCHAR(20),
    ADD COLUMN recorded_by BIGINT,
    ADD CONSTRAINT ck_lres_method CHECK (
        method IS NULL OR method IN ('CARD_MACHINE', 'BANK_TRANSFER', 'STRIPE_LINK', 'CASH')),
    ADD CONSTRAINT fk_lres_recorded_by FOREIGN KEY (recorded_by) REFERENCES users (id) ON DELETE SET NULL;

-- A viewing is booked as a test drive, whose title now says both (user 13:54). Only the shipped title changes, and
-- bookings already made keep the title they were given.
UPDATE activity_types
SET label = 'Test Drive / Viewing'
WHERE code = 'TEST_DRIVE' AND label = 'Test drive';
