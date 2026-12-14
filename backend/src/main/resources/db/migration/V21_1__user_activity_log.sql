-- V21_1 — User activity log: storage only (MD-10, ADR-095; user instruction 2026-12-14 14:22).
--
-- "All user activity needs to be logged in a very efficient manner, and the admin can see the user
-- activity … for now, just add a table." Nothing writes to this table yet: which events are captured,
-- and where, will be decided by the user. No endpoint, permission or capture code is part of V21_1.
--
-- Why not audit_logs: audit_logs records security-relevant changes, in the same transaction as the
-- change, with an append-only trigger and five indexes (SECURITY_DESIGN §7.2). Recording every request
-- there would slow every request and bury the audit trail. Activity is high-volume and
-- best-effort, so it gets its own table, designed for cheap inserts and cheap retention:
--   * partitioned by month on occurred_at, so old months are dropped as whole partitions, never
--     DELETEd row by row;
--   * no foreign keys and no triggers on the insert path (users are soft-deleted, so user_id stays
--     meaningful);
--   * three indexes only — BRIN on time, and two b-trees for "this user's activity" and "this
--     dealership's activity";
--   * route templates and public ids only — never raw URLs, query strings, request bodies, tokens,
--     session ids or customer contact details (AGENTS.md §6.5 applies to details as well).
--
-- Only a DEFAULT partition is created now. Before capture is switched on, monthly partitions must be
-- created ahead of time (a partition cannot be added for a range that already has rows in DEFAULT).

CREATE TABLE user_activity_log (
    id                 BIGINT       GENERATED ALWAYS AS IDENTITY,
    occurred_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    user_id            BIGINT,
    dealership_id      BIGINT,
    site_id            BIGINT,
    support_grant_id   BIGINT,
    activity           VARCHAR(48)  NOT NULL,
    http_method        VARCHAR(8),
    route              VARCHAR(200),
    resource_type      VARCHAR(48),
    resource_public_id UUID,
    status_code        SMALLINT,
    duration_ms        INTEGER,
    client_ip          INET,
    details            JSONB,
    CONSTRAINT pk_user_activity_log         PRIMARY KEY (id, occurred_at),
    CONSTRAINT ck_user_activity_log_activity CHECK (activity ~ '^[A-Z][A-Z0-9_]{1,47}$'),
    CONSTRAINT ck_user_activity_log_status  CHECK (status_code IS NULL OR status_code BETWEEN 100 AND 599),
    CONSTRAINT ck_user_activity_log_duration CHECK (duration_ms IS NULL OR duration_ms >= 0)
) PARTITION BY RANGE (occurred_at);

CREATE TABLE user_activity_log_default PARTITION OF user_activity_log DEFAULT;

CREATE INDEX ix_user_activity_log_time       ON user_activity_log USING BRIN (occurred_at);
CREATE INDEX ix_user_activity_log_user       ON user_activity_log (user_id, occurred_at DESC);
CREATE INDEX ix_user_activity_log_dealership ON user_activity_log (dealership_id, occurred_at DESC);
