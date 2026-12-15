-- V22_4: a membership may be PENDING (MD-11, approved 2026-12-15 10:06). A new or invited member waits
-- in PENDING until an administrator of the dealership activates them; accepting an invitation no
-- longer admits. Additive: every existing status stays valid, and no row changes.
ALTER TABLE dealership_memberships DROP CONSTRAINT ck_dm_status;
ALTER TABLE dealership_memberships
    ADD CONSTRAINT ck_dm_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'ENDED'));
