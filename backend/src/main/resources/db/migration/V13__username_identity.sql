-- V13: sign-in identity becomes username-first.
--
-- Decision (2026-12-08): a company username is the sign-in identity and a personal email address is
-- optional contact data. Employees must not be required to give a personal address in order to log
-- in or to recover a password.
--
-- Forward-only and additive. The column is added, backfilled from the existing email local part,
-- then made mandatory. `users.email` keeps its unique constraint — PostgreSQL permits many NULLs in
-- a UNIQUE constraint — so an authorised account may deliberately have no address.

ALTER TABLE users ADD COLUMN username CITEXT;

-- Backfill from the address that exists today. Lowercase FIRST, then strip characters outside the
-- permitted set, then trim leading/trailing punctuation. Collisions are broken with a row number,
-- which is deterministic on id order.
WITH derived AS (
    SELECT id,
           trim(both '._-' from
                regexp_replace(
                    lower(split_part(email::text, '@', 1)),
                    '[^a-z0-9._-]', '', 'g')) AS leaf
    FROM users
),
cleaned AS (
    SELECT u.id,
           CASE WHEN length(d.leaf) >= 3 THEN left(d.leaf, 48) ELSE 'user' END AS base
    FROM users u
    JOIN derived d ON d.id = u.id
),
deduped AS (
    SELECT id, base, row_number() OVER (PARTITION BY base ORDER BY id) AS rn
    FROM cleaned
)
UPDATE users u
SET username = (CASE WHEN d.rn = 1 THEN d.base ELSE d.base || d.rn END)::citext
FROM deduped d
WHERE u.id = d.id;

ALTER TABLE users ALTER COLUMN username SET NOT NULL;

ALTER TABLE users ADD CONSTRAINT uq_users_username UNIQUE (username);

-- A username can never look like an address. That keeps the two namespaces disjoint, so resolving a
-- login identifier has no ambiguity to arbitrate and no precedence rule to remember.
ALTER TABLE users
    ADD CONSTRAINT ck_users_username_format
    CHECK (username::text = lower(username::text)
           AND username::text ~ '^[a-z0-9._-]{3,64}$'
           AND position('@' in username::text) = 0);

ALTER TABLE users ALTER COLUMN email DROP NOT NULL;

-- The comment already records what was attempted at sign-in. It is no longer necessarily an address.
ALTER TABLE login_attempts RENAME COLUMN email_attempted TO identifier_attempted;
ALTER INDEX ix_login_attempts_email_time RENAME TO ix_login_attempts_identifier_time;
