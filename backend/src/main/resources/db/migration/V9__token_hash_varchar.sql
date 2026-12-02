-- V9: token_hash must be VARCHAR, not CHAR.
--
-- CHAR(n) is blank-padded to a fixed width in PostgreSQL, so a 64-character hex digest stored in
-- CHAR(64) compares unequal to the same digest supplied as a VARCHAR — the lookup silently finds
-- nothing. This is exactly the kind of defect that looks fine in a fixture and fails for real users.
--
-- The table is new in this milestone and empty in every environment, so the type is corrected in
-- place rather than through an expand/contract pair.

ALTER TABLE user_tokens ALTER COLUMN token_hash TYPE VARCHAR(64);
