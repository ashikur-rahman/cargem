-- V22_14: each person's default Leads view (ADR-105). Additive. No row means "not chosen":
-- the default is then derived from the person's capabilities, never stored for them.

CREATE TABLE crm_user_preferences (
    dealership_id BIGINT      NOT NULL REFERENCES dealerships (id) ON DELETE CASCADE,
    user_id       BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    lead_view     VARCHAR(8)  NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_crm_user_preferences PRIMARY KEY (dealership_id, user_id),
    CONSTRAINT ck_crm_user_preferences_lead_view CHECK (lead_view IN ('LIST', 'BOARD'))
);
