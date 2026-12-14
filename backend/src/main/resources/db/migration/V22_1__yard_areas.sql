-- V22_1 — The four yard areas the user named, each at its site (TQ-5, answered by the user 2026-12-14
-- 15:08: "Rainham: Forecourt, Beckton: Prep Site B, Canning Town: Prep Site A, Thames: Storage Site").
--
-- Seed data, not application logic (ADR-046): sites are found by code, never by a literal id, and the
-- dealership is written explicitly because V22 removed the transitional default.
--
-- The four placeholder areas seeded in V12 (FORECOURT-A, FORECOURT-B, WORKSHOP, OFFSITE) are left
-- exactly as they are, at no site. Whether to keep, rename or retire them is the user's decision and is
-- recorded as open; no vehicle is moved and no placeholder is mapped by this migration.

INSERT INTO stock_locations (dealership_id, site_id, code, name, description)
SELECT s.dealership_id, s.id, v.code, v.name, v.description
FROM (VALUES
        ('RAINHAM',      'FORECOURT',    'Forecourt',    'Yard area at Rainham'),
        ('BECKTON',      'PREP-SITE-B',  'Prep Site B',  'Yard area at Beckton'),
        ('CANNING_TOWN', 'PREP-SITE-A',  'Prep Site A',  'Yard area at Canning Town'),
        ('THAMES',       'STORAGE-SITE', 'Storage Site', 'Yard area at Thames')
     ) AS v (site_code, code, name, description)
JOIN sites s ON s.code = v.site_code
JOIN dealerships d ON d.id = s.dealership_id AND d.code = 'CARGEM';

DO $$
BEGIN
    IF (SELECT count(*) FROM stock_locations l
        JOIN sites s ON s.id = l.site_id AND s.dealership_id = l.dealership_id
        WHERE (s.code, l.code) IN (('RAINHAM', 'FORECOURT'), ('BECKTON', 'PREP-SITE-B'),
                                   ('CANNING_TOWN', 'PREP-SITE-A'), ('THAMES', 'STORAGE-SITE'))) <> 4 THEN
        RAISE EXCEPTION 'V22_1 guard: expected the four named yard areas at their sites';
    END IF;
    IF EXISTS (SELECT 1 FROM stock_locations
               WHERE code IN ('FORECOURT-A', 'FORECOURT-B', 'WORKSHOP', 'OFFSITE') AND site_id IS NOT NULL) THEN
        RAISE EXCEPTION 'V22_1 guard: a V12 placeholder area was mapped to a site';
    END IF;
    IF EXISTS (SELECT 1 FROM vehicles WHERE current_site_id IS NOT NULL) THEN
        RAISE EXCEPTION 'V22_1 guard: no vehicle may be placed at a site by migration';
    END IF;
END $$;
