-- V22_42 (ADR-143, user 28 Dec 12:36): each lead stage's target is set in clock hours, can be
-- changed by a holder of crm.configure, and a lead is flagged in the stage's last warning hours.
-- Additive: max_days and warning_days stay (unused by the lead board from now on).

ALTER TABLE pipeline_stages
    ADD COLUMN target_hours  SMALLINT,
    ADD COLUMN warning_hours SMALLINT NOT NULL DEFAULT 12,
    ADD COLUMN version       INTEGER  NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_pipeline_stages_target_hours CHECK (target_hours IS NULL OR target_hours BETWEEN 1 AND 8760),
    ADD CONSTRAINT ck_pipeline_stages_warning_hours CHECK (warning_hours BETWEEN 0 AND 8760),
    ADD CONSTRAINT ck_pipeline_stages_terminal_no_target CHECK (NOT is_terminal OR target_hours IS NULL);

-- The client's starting targets, clock hours.
UPDATE pipeline_stages
   SET target_hours = CASE code
           WHEN 'NEW_LEAD'         THEN 48
           WHEN 'QUALIFIED'        THEN 48
           WHEN 'BOOKING_VIEWING'  THEN 48
           WHEN 'RESERVED_DEPOSIT' THEN 24
           WHEN 'HANDOVER'         THEN 24
       END
 WHERE board = 'LEAD' AND NOT is_terminal
   AND code IN ('NEW_LEAD', 'QUALIFIED', 'BOOKING_VIEWING', 'RESERVED_DEPOSIT', 'HANDOVER');

-- The client's shorter title, only where the shipped title is still in place.
UPDATE pipeline_stages
   SET label = 'Commu. Started'
 WHERE board = 'LEAD' AND code = 'QUALIFIED' AND label = 'Qualified — Communication Started';
