-- V1: extensions.
--
-- citext gives case-insensitive email uniqueness without lower() indexes.
-- pg_trgm powers VRM/VIN/name search.
--
-- Deliberately NO dedicated application schema. Every object lives in `public` and every
-- migration states it explicitly. A separate schema looks tidy but silently splits the
-- application in two the moment two tools disagree about search_path; that exact failure
-- happened once during initial development.

CREATE EXTENSION IF NOT EXISTS citext;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
