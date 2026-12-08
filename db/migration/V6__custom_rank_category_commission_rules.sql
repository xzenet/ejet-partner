-- ============================================================================
-- EJET Partner Platform - V6 Custom Partner Ranks, Product Categories &
-- 8-Level Commission Rule Engine (supports RANK_PRODUCT / RANK_CATEGORY / RANK_DEFAULT)
-- ============================================================================

ALTER TABLE commission_rule_version
  ADD COLUMN rank_code VARCHAR(32) NULL AFTER partner_id;

CREATE INDEX idx_rule_rank_scope ON commission_rule_version (scope, rank_code, status);

ALTER TABLE partner
  MODIFY COLUMN rank_code VARCHAR(32) NOT NULL DEFAULT 'NORMAL';

-- Align rank thresholds per business rules:
-- 默认普通 (0) / 50万以上铜牌 / 100万以上银牌 / 200万以上金牌
DELETE FROM partner_rank_config WHERE rank_code = 'CITY_PARTNER';

INSERT INTO partner_rank_config
  (rank_code, rank_name, min_received_sales, max_active_claims, lead_protect_days, opp_protect_days, sort_order)
VALUES
  ('NORMAL', '普通伙伴',       0.00,  15, 30, 180, 1),
  ('BRONZE', '铜牌伙伴',  500000.00,  30, 45, 240, 2),
  ('SILVER', '银牌伙伴', 1000000.00,  60, 60, 300, 3),
  ('GOLD',   '金牌伙伴', 2000000.00, 120, 90, 365, 4)
ON DUPLICATE KEY UPDATE
  rank_name = VALUES(rank_name),
  min_received_sales = VALUES(min_received_sales),
  max_active_claims = VALUES(max_active_claims),
  lead_protect_days = VALUES(lead_protect_days),
  opp_protect_days = VALUES(opp_protect_days),
  sort_order = VALUES(sort_order);

-- Seed standard customizable product categories if not already present
INSERT INTO product_category (name, sort_order, status)
SELECT '电脑硬件', 1, 'ACTIVE' WHERE NOT EXISTS (SELECT 1 FROM product_category WHERE name = '电脑硬件');
INSERT INTO product_category (name, sort_order, status)
SELECT '服务器', 2, 'ACTIVE' WHERE NOT EXISTS (SELECT 1 FROM product_category WHERE name = '服务器');
INSERT INTO product_category (name, sort_order, status)
SELECT '软件', 3, 'ACTIVE' WHERE NOT EXISTS (SELECT 1 FROM product_category WHERE name = '软件');
INSERT INTO product_category (name, sort_order, status)
SELECT '系统集成', 4, 'ACTIVE' WHERE NOT EXISTS (SELECT 1 FROM product_category WHERE name = '系统集成');
INSERT INTO product_category (name, sort_order, status)
SELECT '广告', 5, 'ACTIVE' WHERE NOT EXISTS (SELECT 1 FROM product_category WHERE name = '广告');
