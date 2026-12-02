-- V6: audit log.
--
-- Append-only by construction: the application role has INSERT and SELECT only, and a trigger
-- rejects UPDATE and DELETE even if a future grant is made by mistake. There are no foreign keys
-- from entity_id because it is polymorphic by design.

CREATE TABLE audit_logs (
    id                    BIGSERIAL PRIMARY KEY,
    occurred_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    actor_user_id         BIGINT,
    actor_email_snapshot  VARCHAR(255),
    actor_roles_snapshot  VARCHAR(255),
    action                VARCHAR(60) NOT NULL,
    entity_type           VARCHAR(40) NOT NULL,
    entity_id             BIGINT,
    vehicle_id            BIGINT,
    changes               JSONB,
    reason                VARCHAR(500),
    outcome               VARCHAR(10) NOT NULL DEFAULT 'SUCCESS',
    ip_address            INET,
    user_agent            VARCHAR(400),
    request_id            UUID,
    CONSTRAINT ck_audit_logs_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILED')),
    CONSTRAINT fk_audit_logs_actor
        FOREIGN KEY (actor_user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX ix_audit_entity ON audit_logs (entity_type, entity_id, occurred_at DESC);
CREATE INDEX ix_audit_actor ON audit_logs (actor_user_id, occurred_at DESC);
CREATE INDEX ix_audit_action ON audit_logs (action, occurred_at DESC);
CREATE INDEX ix_audit_vehicle ON audit_logs (vehicle_id, occurred_at DESC);
CREATE INDEX ix_audit_occurred_brin ON audit_logs USING BRIN (occurred_at);

CREATE OR REPLACE FUNCTION audit_logs_reject_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is append-only; % is not permitted', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_logs_no_update
    BEFORE UPDATE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_reject_mutation();

CREATE TRIGGER trg_audit_logs_no_delete
    BEFORE DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_reject_mutation();
