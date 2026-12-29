-- V22_49: in which role and at which site a lead changed stage (ADR-151, user 29 Dec 12:31), as V22_22 did for
-- hand-offs. Additive. Who did it was always recorded (actor_user_id).

ALTER TABLE lead_stage_history
    ADD COLUMN actor_role VARCHAR(120),
    ADD COLUMN site_id    BIGINT;

ALTER TABLE lead_stage_history
    ADD CONSTRAINT fk_lead_stage_history_site_dealership
        FOREIGN KEY (site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT;

-- Older rows: the role is the one the audit trail wrote down in the same moment, and stays NULL where it wrote
-- none or two different ones. A lead has never been able to change site, so the lead's site is the site then.
UPDATE lead_stage_history h
SET site_id = l.site_id,
    actor_role = (SELECT CASE WHEN count(DISTINCT a.actor_roles_snapshot) = 1
                              THEN left(max(a.actor_roles_snapshot), 120) END
                  FROM audit_logs a
                  WHERE a.entity_type = 'LEAD' AND a.entity_id = h.lead_id
                    AND a.actor_user_id = h.actor_user_id
                    AND a.action IN ('LEAD_CREATED', 'STATUS_CHANGED') AND a.outcome = 'SUCCESS'
                    AND a.occurred_at BETWEEN h.entered_at - interval '2 seconds'
                                          AND h.entered_at + interval '10 seconds')
FROM leads l
WHERE l.id = h.lead_id;
