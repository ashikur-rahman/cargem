-- V22_3: the platform permission that edits or deletes a shared role definition (MD-12 amendment,
-- approved 2026-12-15 10:13). One concern: one catalogue row. Not implied by platform.admin.manage;
-- assigned only through the audited bootstrap or by a platform administrator.
INSERT INTO platform_permissions (code, description) VALUES
    ('platform.roles.manage', 'Edit the permissions of, or delete, a shared role definition (never SYSTEM_ADMIN); audited');
