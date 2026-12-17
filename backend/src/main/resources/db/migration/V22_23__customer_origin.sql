-- V22_23: where and by whom a customer profile was first created (ADR-117, management meeting 2026-12-17 §9.7).
-- One profile per customer per dealership already spans all its sites (MD-01, MD-05). Additive; existing
-- customers keep NULL ("not recorded") rather than a guessed site or creator.

ALTER TABLE customers
    ADD COLUMN created_site_id    BIGINT,
    ADD COLUMN created_by_user_id BIGINT;

ALTER TABLE customers
    ADD CONSTRAINT fk_customers_created_site_dealership
        FOREIGN KEY (created_site_id, dealership_id) REFERENCES sites (id, dealership_id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_customers_created_by_membership
        FOREIGN KEY (created_by_user_id, dealership_id)
        REFERENCES dealership_memberships (user_id, dealership_id) ON DELETE RESTRICT;
