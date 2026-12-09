-- V15: TOTP as the second factor, and admin-assisted recovery for accounts with no email.
--
-- Decision (2026-12-08): normal authentication is company username + password + TOTP. An employee is
-- never required to have an email address, so every recovery path has an administrator-assisted form:
-- initial credentials, a forgotten password, and a lost authenticator.
--
-- Temporary credentials are the same mechanism in all three cases: they expire, are single-use, and
-- force a password change at the next sign-in (password_expires_at + must_change_password).

ALTER TABLE users
    -- Base32 RFC 4648 secret. Present without totp_enrolled_at means "enrolment started, not confirmed".
    ADD COLUMN totp_secret        VARCHAR(64),
    -- Set when the user has proved possession of the authenticator once. NULL means not enrolled.
    ADD COLUMN totp_enrolled_at   TIMESTAMPTZ,
    -- Whether a second factor is required to complete sign-in. An administrator may waive it for a
    -- break-glass account, and the waiver is audited like any other security change.
    ADD COLUMN totp_required      BOOLEAN NOT NULL DEFAULT TRUE,
    -- The last accepted time step, so a code cannot be replayed inside its 30-second window.
    ADD COLUMN totp_last_step     BIGINT,
    -- When a temporary credential stops working. NULL means "no expiry" — a normal password.
    ADD COLUMN password_expires_at TIMESTAMPTZ;

-- A confirmed enrolment must have both values; a pending one has only the secret. This cannot be a
-- strict "both or neither" check because the enrolment flow writes the secret first.
ALTER TABLE users
    ADD CONSTRAINT ck_users_totp_enrolled_needs_secret
    CHECK (totp_enrolled_at IS NULL OR totp_secret IS NOT NULL);

COMMENT ON COLUMN users.totp_secret IS
    'Base32 TOTP secret. Sensitive: never returned after enrolment, never audited, never logged.';
COMMENT ON COLUMN users.password_expires_at IS
    'Expiry of an administrator-issued temporary credential. Cleared when the user sets their own password.';
