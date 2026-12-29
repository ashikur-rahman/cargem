-- V22_47 — A follow-up call nobody answered (ADR-149, user 2026-12-29 09:49).
--
-- Three unanswered calls in a row make a lead cold, so finishing a call can now say that the customer did not answer.
-- Additive: calls finished before this count as answered.

ALTER TABLE crm_activities
    ADD COLUMN no_answer BOOLEAN NOT NULL DEFAULT false;
