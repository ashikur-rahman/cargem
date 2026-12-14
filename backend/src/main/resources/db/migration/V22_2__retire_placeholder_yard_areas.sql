-- V22_2 — Retire the four placeholder yard areas seeded in V12 (TQ-5a, answered by the user
-- 2026-12-14 16:00: "Retire it").
--
-- Retired, not deleted: the rows stay, so any record that ever pointed at one still resolves, and
-- nothing is lost. A retired area is inactive and is never offered for new stock. No vehicle is moved.

UPDATE stock_locations l
SET is_active = false
FROM dealerships d
WHERE d.id = l.dealership_id
  AND d.code = 'CARGEM'
  AND l.code IN ('FORECOURT-A', 'FORECOURT-B', 'WORKSHOP', 'OFFSITE')
  AND l.site_id IS NULL;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM stock_locations
               WHERE code IN ('FORECOURT-A', 'FORECOURT-B', 'WORKSHOP', 'OFFSITE') AND is_active) THEN
        RAISE EXCEPTION 'V22_2 guard: a placeholder yard area is still active';
    END IF;
    IF (SELECT count(*) FROM stock_locations
        WHERE code IN ('FORECOURT', 'PREP-SITE-B', 'PREP-SITE-A', 'STORAGE-SITE')
          AND is_active AND site_id IS NOT NULL) <> 4 THEN
        RAISE EXCEPTION 'V22_2 guard: the four named yard areas must stay active at their sites';
    END IF;
END $$;
