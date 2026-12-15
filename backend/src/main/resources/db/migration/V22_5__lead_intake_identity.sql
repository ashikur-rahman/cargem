-- V22_5: a lead may exist without a customer, and keeps what the enquiry said (MD-14, 2026-12-15).
-- Additive: one constraint relaxed, three nullable columns added, no existing row changes.
--   * customer_id becomes nullable: an enquiry with no phone or email (e.g. an Auto Trader email) is a
--     lead with a first name and a registration, and no customer until one is identified (LEAD-R-26).
--   * intake_first_name / intake_last_name: the names as received, never updated (LEAD-R-30).
--   * customer_match: how the customer was resolved. NULL for leads created before this migration.
ALTER TABLE leads ALTER COLUMN customer_id DROP NOT NULL;

ALTER TABLE leads ADD COLUMN intake_first_name VARCHAR(80);
ALTER TABLE leads ADD COLUMN intake_last_name  VARCHAR(80);
ALTER TABLE leads ADD COLUMN customer_match    VARCHAR(10);

ALTER TABLE leads ADD CONSTRAINT ck_leads_customer_match
    CHECK (customer_match IS NULL OR customer_match IN ('CREATED', 'MATCHED', 'NONE', 'AMBIGUOUS'));

-- A lead without a customer says why: nobody to match (NONE) or more than one candidate (AMBIGUOUS).
ALTER TABLE leads ADD CONSTRAINT ck_leads_customer_or_reason
    CHECK (customer_id IS NOT NULL OR customer_match IN ('NONE', 'AMBIGUOUS'));

CREATE INDEX ix_leads_customer ON leads (customer_id) WHERE customer_id IS NOT NULL;
