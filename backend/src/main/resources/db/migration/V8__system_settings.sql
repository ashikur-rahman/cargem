-- V8: system settings.
--
-- Settings are how provisional business assumptions stay provisional. OD-003, OD-004 and OD-005
-- are recorded here with `pending_approval = true` so a value can be operational while still being
-- visibly undecided. A literal in Java would silently turn an assumption into a requirement; this
-- table cannot be mistaken for a decision because it names the decision it is waiting on.
--
-- `is_secret` values are write-only through the API and never returned in clear.

CREATE TABLE system_settings (
    key              VARCHAR(80) PRIMARY KEY,
    value            TEXT NOT NULL,
    value_type       VARCHAR(16) NOT NULL,
    category         VARCHAR(32) NOT NULL,
    description      VARCHAR(255) NOT NULL,
    is_secret        BOOLEAN NOT NULL DEFAULT FALSE,
    pending_approval BOOLEAN NOT NULL DEFAULT FALSE,
    decision_ref     VARCHAR(16),
    approved_by      BIGINT,
    approved_at      TIMESTAMPTZ,
    updated_by       BIGINT,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    version          BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_system_settings_value_type
        CHECK (value_type IN ('INTEGER', 'DECIMAL', 'BOOLEAN', 'STRING', 'JSON')),
    CONSTRAINT ck_system_settings_pending
        CHECK (NOT pending_approval OR approved_at IS NULL),
    CONSTRAINT fk_system_settings_approved_by
        FOREIGN KEY (approved_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_system_settings_updated_by
        FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX ix_system_settings_category ON system_settings (category);
CREATE INDEX ix_system_settings_pending ON system_settings (pending_approval) WHERE pending_approval;

-- Seed. Values marked pending_approval are the documented interim positions from DECISIONS §5.1
-- and must not be treated as settled business rules.
INSERT INTO system_settings
    (key, value, value_type, category, description, pending_approval, decision_ref) VALUES
    -- OPERATIONAL (not business policy; safe defaults)
    ('ageing_threshold_days',        '60',    'INTEGER', 'INVENTORY',   'Days in stock after which a vehicle counts as ageing', FALSE, NULL),
    ('report_export_row_cap',        '50000', 'INTEGER', 'REPORTING',   'Maximum rows a single export may contain',             FALSE, NULL),
    ('report_export_max_concurrent', '2',     'INTEGER', 'REPORTING',   'Concurrent exports allowed per user',                  FALSE, NULL),

    -- OD-003 reservation terms: provisional, configurable, awaiting Sales Manager approval
    ('reservation_expiry_days',      '7',     'INTEGER', 'SALES',       'Default reservation duration in days (OD-003 provisional)',      TRUE, 'OD-003'),
    ('reservation_deposit_required', 'false', 'BOOLEAN', 'SALES',       'Whether a reservation requires a deposit (OD-003 provisional)',  TRUE, 'OD-003'),

    -- OD-004 publication gates: provisional, configurable, awaiting Inventory Manager approval
    ('publication_min_images',       '3',     'INTEGER', 'INVENTORY',   'Minimum images before a vehicle may be published (OD-004 provisional)', TRUE, 'OD-004'),
    ('publication_required_documents', '["V5C","HPI_CHECK"]', 'JSON', 'INVENTORY', 'Document categories required before publication (OD-004 provisional)', TRUE, 'OD-004'),
    ('publication_requires_approval', 'false', 'BOOLEAN', 'INVENTORY',  'Whether publishing additionally needs an approver (OD-004 provisional)', TRUE, 'OD-004'),

    -- OD-005 discount approval: provisional, configurable, awaiting Director approval
    ('discount_approval_required',   'true',  'BOOLEAN', 'SALES',       'Whether selling below the minimum price needs approval (OD-005 provisional)', TRUE, 'OD-005'),
    ('discount_approval_margin_pct', '0',     'DECIMAL', 'SALES',       'Margin percentage below which approval is also required; 0 = only below minimum (OD-005 provisional)', TRUE, 'OD-005');

-- Security policy. These mirror cargem.security.* configuration but are stored so an administrator
-- can see them; the enforcing code reads the configuration, not this table, to avoid a mismatch
-- between the displayed policy and the enforced one. Documented here for transparency only.
INSERT INTO system_settings
    (key, value, value_type, category, description, pending_approval, decision_ref) VALUES
    ('password_min_length',       '12', 'INTEGER', 'SECURITY', 'Minimum password length (enforced in code)', FALSE, NULL),
    ('login_max_failures',        '5',  'INTEGER', 'SECURITY', 'Failed logins before lockout (enforced in code)', FALSE, NULL),
    ('session_idle_minutes',      '30', 'INTEGER', 'SECURITY', 'Idle session timeout (enforced in code)', FALSE, NULL);
