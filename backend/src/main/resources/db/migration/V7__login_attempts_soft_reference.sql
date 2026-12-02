-- V7: login_attempts.user_id must not be a hard foreign key.
--
-- A login attempt is a security log of what was tried, and it is written before we know whether
-- the account is valid. It must never be blocked by referential integrity, and it must survive the
-- deletion of the account it names. The email is the correlating field; user_id is advisory.

ALTER TABLE login_attempts DROP CONSTRAINT IF EXISTS fk_login_attempts_user;
