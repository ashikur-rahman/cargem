-- V22_11: automatic lead assignment (ADR-103; rules MD-06, Q-077, Q-081). Additive only.
--
-- One row per dealership holds the mode (MANUAL by default: nothing changes until a manager switches
-- it on) and the open-lead limit. A dealership without a row behaves as MANUAL with a limit of 15.
-- lead_routing_turns keeps the round-robin order per weight: the salesperson least recently given a
-- lead of that weight goes next, so someone skipped while full keeps their place.

CREATE TABLE crm_assignment_settings (
    dealership_id     BIGINT PRIMARY KEY,
    mode              VARCHAR(8)  NOT NULL DEFAULT 'MANUAL',
    max_open_leads    INTEGER     NOT NULL DEFAULT 15,
    last_run_at       TIMESTAMPTZ,
    last_run_assigned INTEGER,
    updated_by        BIGINT,
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    version           BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_crm_assignment_settings_dealership
        FOREIGN KEY (dealership_id) REFERENCES dealerships (id) ON DELETE CASCADE,
    CONSTRAINT fk_crm_assignment_settings_updated_by
        FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_crm_assignment_settings_mode CHECK (mode IN ('MANUAL', 'AUTO')),
    CONSTRAINT ck_crm_assignment_settings_max CHECK (max_open_leads BETWEEN 1 AND 200)
);

CREATE TABLE lead_routing_turns (
    dealership_id    BIGINT      NOT NULL,
    weight           SMALLINT    NOT NULL,
    user_id          BIGINT      NOT NULL,
    last_assigned_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_lead_routing_turns PRIMARY KEY (dealership_id, weight, user_id),
    CONSTRAINT fk_lead_routing_turns_dealership
        FOREIGN KEY (dealership_id) REFERENCES dealerships (id) ON DELETE CASCADE,
    CONSTRAINT fk_lead_routing_turns_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_lead_routing_turns_weight CHECK (weight BETWEEN 1 AND 5)
);

-- The dispatcher's query: open, unassigned leads of one dealership.
CREATE INDEX ix_leads_unassigned_open
    ON leads (dealership_id, created_at)
    WHERE assigned_user_id IS NULL AND won_at IS NULL AND lost_at IS NULL;
