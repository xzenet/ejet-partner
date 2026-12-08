-- ============================================================================
-- EJET Partner Platform - V5 ERP/Inventory Webhook Sync Idempotency Log
-- ============================================================================

CREATE TABLE erp_sync_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  source_system VARCHAR(64) NOT NULL,
  entity_type VARCHAR(32) NOT NULL COMMENT 'ORDER / RECEIPT / REFUND',
  external_id VARCHAR(128) NOT NULL,
  source_version INT NOT NULL DEFAULT 1,
  local_id BIGINT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
  payload_hash VARCHAR(128) NOT NULL,
  processed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_erp_sync_idem (source_system, entity_type, external_id, source_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
