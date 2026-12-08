-- ============================================================================
-- EJET Partner Platform - V3 Immutability Triggers, 4-Category Margin Rules,
-- Protection Stage Lifecycle & Project Final Settlement Extensions
-- ============================================================================

-- 1. Extend commission_rule_version for 4-category differentiated calc_mode & margin red-line
ALTER TABLE commission_rule_version
  ADD COLUMN category_type VARCHAR(32) NULL AFTER product_id,
  ADD COLUMN calc_mode VARCHAR(32) NOT NULL DEFAULT 'FIXED_RATE' AFTER basis_type,
  ADD COLUMN min_margin_rate DECIMAL(9,6) NOT NULL DEFAULT 0.000000 AFTER rate,
  ADD COLUMN below_line_factor DECIMAL(9,6) NOT NULL DEFAULT 1.000000 AFTER min_margin_rate;

-- 2. Extend sales_order & sales_order_item for internal cost (admin/finance only) & final settlement
ALTER TABLE sales_order
  ADD COLUMN category_type VARCHAR(32) NULL AFTER project_name,
  ADD COLUMN internal_cost_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 AFTER expected_commission,
  ADD COLUMN is_final_settled TINYINT(1) NOT NULL DEFAULT 0 AFTER internal_cost_amount;

ALTER TABLE sales_order_item
  ADD COLUMN internal_cost_snapshot DECIMAL(18,2) NOT NULL DEFAULT 0.00 AFTER commission_base,
  ADD COLUMN calc_formula_desc VARCHAR(500) NULL AFTER expected_commission;

-- 3. Extend customer_assignment_current & history for protection lifecycle state machine
-- Stages: LEAD_PROTECTED (30d) -> OPP_PROTECTED (90~180d) -> DEAL_BOUND (365d rolling) -> RELEASED
ALTER TABLE customer_assignment_current
  ADD COLUMN protection_stage VARCHAR(32) NOT NULL DEFAULT 'LEAD_PROTECTED' AFTER protection_until,
  ADD COLUMN renew_count INT NOT NULL DEFAULT 0 AFTER protection_stage,
  ADD COLUMN first_deal_at DATETIME NULL AFTER renew_count,
  ADD COLUMN released_at DATETIME NULL AFTER first_deal_at,
  ADD COLUMN released_reason VARCHAR(128) NULL AFTER released_at;

CREATE INDEX idx_cac_stage_until ON customer_assignment_current (protection_stage, protection_until);

-- 4. Extend withdrawal with settlement_type (PERSONAL_LABOR / INVOICE_COMPANY / INVOICE_SOLE)
ALTER TABLE withdrawal
  ADD COLUMN settlement_type VARCHAR(32) NOT NULL DEFAULT 'PERSONAL_LABOR' AFTER payee_id;

-- 5. Separate finance reconciliation mark table so commission_journal remains 100% UPDATE-free
CREATE TABLE journal_reconcile_mark (
  journal_id BIGINT PRIMARY KEY,
  reconciled_flag TINYINT NOT NULL DEFAULT 0 COMMENT '0:未核对 1:已核对 2:异常',
  reconcile_remark VARCHAR(500) NULL,
  checked_by BIGINT NULL,
  checked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_jrm_journal FOREIGN KEY (journal_id) REFERENCES commission_journal(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 6. Database-level Immutability Guard Triggers on Append-Only Ledger Tables
CREATE TRIGGER trg_commission_journal_no_update
BEFORE UPDATE ON commission_journal
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'commission_journal is immutable: UPDATE is forbidden';

CREATE TRIGGER trg_commission_journal_no_delete
BEFORE DELETE ON commission_journal
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'commission_journal is immutable: DELETE is forbidden';

CREATE TRIGGER trg_commission_entry_no_update
BEFORE UPDATE ON commission_entry
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'commission_entry is immutable: UPDATE is forbidden';

CREATE TRIGGER trg_commission_entry_no_delete
BEFORE DELETE ON commission_entry
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'commission_entry is immutable: DELETE is forbidden';
