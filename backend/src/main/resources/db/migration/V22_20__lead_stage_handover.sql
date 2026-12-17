-- V22_20: a Handover stage on the lead board, between Reserved / Deposit and Won (ADR-112, client
-- 2026-12-17). The deposit is paid and the customer is coming to collect: the workshop washes the
-- car and does the final inspection. Won moves one place right; no lead changes stage.

UPDATE pipeline_stages SET position = 6
WHERE board = 'LEAD' AND code = 'WON' AND position = 5;

INSERT INTO pipeline_stages
    (dealership_id, board, code, label, position, probability, max_days, warning_days,
     notifications_enabled, is_terminal, is_active)
SELECT d.id, 'LEAD', 'HANDOVER', 'Handover', 5, 90.00, 7, 2, TRUE, FALSE, TRUE
FROM dealerships d
ON CONFLICT (dealership_id, board, code) DO NOTHING;
