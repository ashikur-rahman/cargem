-- V22_17: teams become editable in the application (ADR-110). Additive: optimistic locking for renames
-- and switching a team off (AGENTS §6.3).

ALTER TABLE teams ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
