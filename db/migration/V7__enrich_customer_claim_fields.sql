-- ============================================================================
-- EJET Partner Platform - V7 Enrich Customer Claim Fields
-- Adds contact_title, project_name, product_category, budget_amount, expected_sign_date
-- ============================================================================

ALTER TABLE customer_claim
  ADD COLUMN contact_title VARCHAR(64) NULL AFTER contact_name,
  ADD COLUMN project_name VARCHAR(200) NULL AFTER contact_phone_hmac,
  ADD COLUMN product_category VARCHAR(64) NULL AFTER project_name,
  ADD COLUMN budget_amount DECIMAL(18,2) NULL AFTER product_category,
  ADD COLUMN expected_sign_date VARCHAR(32) NULL AFTER budget_amount;
