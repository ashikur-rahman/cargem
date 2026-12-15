-- V22_7: the source reporting read model (M1-8, LEAD-R-28, Q-073). Data first; the report screen
-- comes later. One row per dealership and source:
--   * leads_first_source: leads whose own source is this one (the lead keeps its first source).
--   * leads_won: those leads that reached Won. A "completed deal" is a lead with zero balance (Q-073);
--     until the deals table exists, Won is the nearest recorded fact, and the column is named for
--     what it counts, not for what it will become.
--   * leads_open / leads_lost: the remainder.
--   * touches / customers_touched: every arrival from this source, including repeat enquiries
--     attached to an existing lead (INT-R-47).
-- Sandbox leads are excluded (ADR-092). Read-only; callers must filter by dealership_id.
CREATE VIEW v_lead_source_summary AS
SELECT s.dealership_id,
       s.id                                                    AS source_id,
       s.code                                                  AS source_code,
       COALESCE(l.leads_first_source, 0)                       AS leads_first_source,
       COALESCE(l.leads_won, 0)                                AS leads_won,
       COALESCE(l.leads_lost, 0)                               AS leads_lost,
       COALESCE(l.leads_open, 0)                               AS leads_open,
       COALESCE(t.touches, 0)                                  AS touches,
       COALESCE(t.customers_touched, 0)                        AS customers_touched
FROM lead_sources s
LEFT JOIN (
    SELECT source_id,
           count(*)                                          AS leads_first_source,
           count(*) FILTER (WHERE won_at IS NOT NULL)        AS leads_won,
           count(*) FILTER (WHERE lost_at IS NOT NULL)       AS leads_lost,
           count(*) FILTER (WHERE won_at IS NULL AND lost_at IS NULL) AS leads_open
    FROM leads
    WHERE NOT sandbox
    GROUP BY source_id
) l ON l.source_id = s.id
LEFT JOIN (
    SELECT t.source_id,
           count(*)                       AS touches,
           count(DISTINCT t.customer_id)  AS customers_touched
    FROM lead_source_touches t
    JOIN leads ld ON ld.id = t.lead_id
    WHERE NOT ld.sandbox
    GROUP BY t.source_id
) t ON t.source_id = s.id;
