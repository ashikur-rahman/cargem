-- V22_19: "Duplicate" as a lost reason for every dealership (client 2026-12-17). Used to close the
-- leads made twice for one customer before ADR-111, and by staff for any lead that repeats another.
-- Additive.

INSERT INTO lost_reasons (dealership_id, code, label)
SELECT d.id, 'DUPLICATE', 'Duplicate'
FROM dealerships d
ON CONFLICT (dealership_id, code) DO NOTHING;
