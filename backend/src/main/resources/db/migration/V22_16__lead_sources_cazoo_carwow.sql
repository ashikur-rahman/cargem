-- V22_16: Cazoo and Carwow as lead sources of their own (client 2026-12-16 14:36). Until now the
-- email reader recognised both senders but no source existed, so their leads fell back to EMAIL.
-- Additive rows for every dealership, then the email-made leads move to the source their email
-- came from. Only rows whose stored ingestion names the sender are touched; nothing else changes.

INSERT INTO lead_sources (dealership_id, code, label, weight)
SELECT d.id, s.code, s.label, 3
FROM dealerships d
CROSS JOIN (VALUES ('CAZOO', 'Cazoo'), ('CARWOW', 'Carwow')) AS s(code, label)
ON CONFLICT (dealership_id, code) DO NOTHING;

-- Leads created from a Cazoo or Carwow email that were filed under EMAIL.
UPDATE leads l
SET source_id = ns.id
FROM integration_ingestion i
JOIN lead_sources es ON es.dealership_id = i.dealership_id AND es.code = 'EMAIL'
JOIN lead_sources ns ON ns.dealership_id = i.dealership_id AND ns.code = i.parser_source
WHERE i.parser_source IN ('CAZOO', 'CARWOW')
  AND i.lead_outcome = 'CREATED'
  AND l.id = i.lead_id
  AND l.source_id = es.id;

-- lead_source_touches is append-only (a record of what happened at the time) and is not rewritten:
-- those earlier touches keep EMAIL; every new Cazoo or Carwow email records its own source.

UPDATE integration_ingestion
SET lead_source_code = parser_source
WHERE parser_source IN ('CAZOO', 'CARWOW') AND lead_source_code = 'EMAIL';
