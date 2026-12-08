-- ============================================================================
-- EJET Partner Platform - V4 Compliant High-Incentive Engine
-- 1) Partner Rank & Privileges (non-pyramid, based on real received sales)
-- 2) Monthly Tier Sprint Bonus (TIER_BONUS)
-- 3) Strictly 1-Level Direct Mentor Service Fee (MENTOR_SERVICE_FEE)
-- ============================================================================

ALTER TABLE partner
  ADD COLUMN referrer_partner_id BIGINT NULL AFTER agreement_id,
  ADD COLUMN mentor_valid_until DATETIME NULL AFTER referrer_partner_id,
  ADD COLUMN rank_code VARCHAR(32) NOT NULL DEFAULT 'BRONZE' AFTER mentor_valid_until;

CREATE INDEX idx_partner_referrer ON partner (referrer_partner_id);

CREATE TABLE partner_rank_config (
  rank_code VARCHAR(32) PRIMARY KEY,
  rank_name VARCHAR(64) NOT NULL,
  min_received_sales DECIMAL(18,2) NOT NULL DEFAULT 0.00,
  max_active_claims INT NOT NULL DEFAULT 15,
  lead_protect_days INT NOT NULL DEFAULT 30,
  opp_protect_days INT NOT NULL DEFAULT 180,
  sort_order INT NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO partner_rank_config
  (rank_code, rank_name, min_received_sales, max_active_claims, lead_protect_days, opp_protect_days, sort_order)
VALUES
  ('BRONZE',       '铜牌合作伙伴',      0.00,  15, 30, 180, 1),
  ('SILVER',       '银牌合作伙伴', 200000.00,  30, 45, 240, 2),
  ('GOLD',         '金牌合作伙伴', 500000.00,  60, 60, 365, 3),
  ('CITY_PARTNER', '城市合伙人',  1500000.00, 120, 90, 365, 4);

CREATE TABLE tier_bonus_rule (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  min_monthly_sales DECIMAL(18,2) NOT NULL,
  max_monthly_sales DECIMAL(18,2) NULL,
  bonus_rate DECIMAL(9,6) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO tier_bonus_rule (name, min_monthly_sales, max_monthly_sales, bonus_rate, status) VALUES
  ('基础达标档（月回款 10万–30万）', 100000.00, 300000.00, 0.010000, 'ACTIVE'),
  ('冲刺进阶档（月回款 30万–80万）', 300000.00, 800000.00, 0.020000, 'ACTIVE'),
  ('巅峰领航档（月回款 80万以上）',  800000.00, NULL,      0.030000, 'ACTIVE');

INSERT INTO system_config (config_key, config_value, description) VALUES
  ('incentive.mentor_fee_rate', '0.015000', '合规一级培育服务费比例（独立从公司利润池拨付，不扣新人佣金）'),
  ('incentive.mentor_valid_months', '12', '一级培育服务费默认有效月数');
