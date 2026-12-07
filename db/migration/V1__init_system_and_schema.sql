-- ============================================================================
-- EJET Partner Platform - V1 Core Schema Migration (MySQL 8.0 InnoDB utf8mb4)
-- All timestamps stored in UTC. Monetary values DECIMAL(18,2), rates DECIMAL(9,6).
-- ============================================================================

SET NAMES utf8mb4;

-- 1. System & RBAC (RuoYi-Vue-Plus compatible naming)
CREATE TABLE sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until DATETIME NULL,
    last_login_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_role (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    role_key VARCHAR(64) NOT NULL,
    role_name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_sys_role_key (role_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_menu (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    perm_key VARCHAR(100) NOT NULL,
    menu_name VARCHAR(100) NOT NULL,
    parent_id BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_sys_menu_perm (perm_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_sur_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_sur_role FOREIGN KEY (role_id) REFERENCES sys_role(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_role_menu (
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, menu_id),
    CONSTRAINT fk_srm_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
    CONSTRAINT fk_srm_menu FOREIGN KEY (menu_id) REFERENCES sys_menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE system_config (
    config_key VARCHAR(100) PRIMARY KEY,
    config_value TEXT NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 2. Attachment, Notification & Business Audit
CREATE TABLE attachment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    object_key VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    owner_type VARCHAR(64) NOT NULL,
    owner_id BIGINT NOT NULL,
    access_scope VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    mime VARCHAR(120) NOT NULL,
    size BIGINT NOT NULL,
    checksum VARCHAR(128) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_attachment_object_key (object_key),
    KEY idx_attachment_owner (owner_type, owner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notification (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    receiver_user_id BIGINT NOT NULL,
    type VARCHAR(64) NOT NULL,
    payload JSON NOT NULL,
    state VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    sent_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_notification_receiver (receiver_user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_audit (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    actor_id BIGINT NULL,
    actor_role VARCHAR(64) NULL,
    action VARCHAR(100) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(64) NULL,
    before_redacted JSON NULL,
    after_redacted JSON NULL,
    reason VARCHAR(500) NULL,
    request_id VARCHAR(64) NULL,
    occurred_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_audit_target (target_type, target_id),
    KEY idx_audit_occurred (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. Settlement Policy & Channel Partner
CREATE TABLE settlement_policy (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Shanghai',
    cycle VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    cutoff_day INT NOT NULL DEFAULT 1,
    unlock_delay_days INT NOT NULL DEFAULT 0,
    window_start_day INT NOT NULL DEFAULT 5,
    window_end_day INT NOT NULL DEFAULT 10,
    min_amount DECIMAL(18,2) NOT NULL DEFAULT 100.00,
    max_amount DECIMAL(18,2) NOT NULL DEFAULT 100000.00,
    dual_review_threshold DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    require_dual_review TINYINT(1) NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE partner (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    type VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    risk_frozen TINYINT(1) NOT NULL DEFAULT 0,
    agreement_id BIGINT NULL,
    approved_at DATETIME NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_partner_user (user_id),
    UNIQUE KEY uk_partner_code (code),
    CONSTRAINT fk_partner_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE partner_agreement (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    partner_id BIGINT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    valid_from DATETIME NOT NULL,
    valid_to DATETIME NULL,
    terms_file_id BIGINT NULL,
    settlement_policy_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_agreement_partner (partner_id, status),
    CONSTRAINT fk_agreement_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE partner_payee (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    partner_id BIGINT NOT NULL,
    holder VARCHAR(120) NOT NULL,
    encrypted_account VARCHAR(512) NOT NULL,
    account_masked VARCHAR(64) NOT NULL,
    bank VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    verified_at DATETIME NULL,
    verified_by BIGINT NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_payee_partner (partner_id, status),
    CONSTRAINT fk_payee_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. Customer, Claims & Assignment History
CREATE TABLE customer (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_code VARCHAR(64) NOT NULL,
    legal_name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    identity_code VARCHAR(64) NULL,
    name_hmac VARCHAR(128) NOT NULL,
    identity_hmac VARCHAR(128) NULL,
    industry VARCHAR(100) NULL,
    region VARCHAR(100) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_customer_code (customer_code),
    UNIQUE KEY uk_customer_identity (identity_code),
    KEY idx_customer_name_hmac (name_hmac),
    KEY idx_customer_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_contact (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    encrypted_phone VARCHAR(512) NOT NULL,
    phone_masked VARCHAR(32) NOT NULL,
    phone_hmac VARCHAR(128) NOT NULL,
    role VARCHAR(64) NULL,
    contact_scope VARCHAR(32) NOT NULL DEFAULT 'PARTNER_VISIBLE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_contact_customer (customer_id),
    KEY idx_contact_phone_hmac (phone_hmac),
    CONSTRAINT fk_contact_customer FOREIGN KEY (customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_claim (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    applicant_partner_id BIGINT NOT NULL,
    submitted_name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    identity_code VARCHAR(64) NULL,
    industry VARCHAR(100) NULL,
    region VARCHAR(100) NULL,
    contact_name VARCHAR(100) NULL,
    contact_phone_encrypted VARCHAR(512) NULL,
    contact_phone_hmac VARCHAR(128) NULL,
    demand_note VARCHAR(1000) NULL,
    match_key_hash VARCHAR(128) NOT NULL,
    matched_customer_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    reason VARCHAR(500) NULL,
    review_by BIGINT NULL,
    review_at DATETIME NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_claim_partner (applicant_partner_id, created_at),
    KEY idx_claim_match (match_key_hash),
    KEY idx_claim_status (status, created_at),
    CONSTRAINT fk_claim_partner FOREIGN KEY (applicant_partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_assignment_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    partner_id BIGINT NULL,
    effective_from DATETIME NOT NULL,
    effective_to DATETIME NULL,
    source_claim_id BIGINT NULL,
    approved_by BIGINT NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_cah_customer (customer_id, effective_from),
    KEY idx_cah_partner (partner_id, effective_from),
    CONSTRAINT fk_cah_customer FOREIGN KEY (customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_assignment_current (
    customer_id BIGINT PRIMARY KEY,
    partner_id BIGINT NULL,
    assignment_id BIGINT NOT NULL,
    protection_until DATETIME NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_cac_partner (partner_id),
    CONSTRAINT fk_cac_customer FOREIGN KEY (customer_id) REFERENCES customer(id),
    CONSTRAINT fk_cac_assignment FOREIGN KEY (assignment_id) REFERENCES customer_assignment_history(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 5. Product & Assets
CREATE TABLE product_category (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    parent_id BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(120) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sku VARCHAR(64) NOT NULL,
    category_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    spec VARCHAR(500) NULL,
    unit VARCHAR(32) NOT NULL DEFAULT '套',
    external_price DECIMAL(18,2) NOT NULL,
    internal_cost DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    description TEXT NULL,
    demo_url VARCHAR(500) NULL,
    tags VARCHAR(255) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_product_sku (sku),
    KEY idx_product_category (category_id, status),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES product_category(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product_asset (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    file_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    asset_url VARCHAR(500) NULL,
    visibility VARCHAR(32) NOT NULL DEFAULT 'PARTNER',
    asset_type VARCHAR(32) NOT NULL DEFAULT 'PDF',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_asset_product (product_id, status),
    CONSTRAINT fk_asset_product FOREIGN KEY (product_id) REFERENCES product(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 6. Commission Rules
CREATE TABLE commission_rule_version (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    rule_id VARCHAR(64) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    scope VARCHAR(32) NOT NULL,
    partner_id BIGINT NULL,
    category_id BIGINT NULL,
    product_id BIGINT NULL,
    basis_type VARCHAR(32) NOT NULL DEFAULT 'TAX_INCLUDED',
    rate DECIMAL(9,6) NOT NULL,
    valid_from DATETIME NOT NULL,
    valid_to DATETIME NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_rule_scope (scope, status, valid_from),
    KEY idx_rule_partner (partner_id, category_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 7. Opportunity, Sales Orders & Adjustments
CREATE TABLE opportunity (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    partner_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    stage VARCHAR(32) NOT NULL DEFAULT 'INITIAL',
    demand TEXT NULL,
    estimated_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    followup_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_opp_customer (customer_id),
    KEY idx_opp_partner (partner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sales_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    assignment_id BIGINT NULL,
    partner_id_snapshot BIGINT NULL,
    project_name VARCHAR(200) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    receipt_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    zero_commission_approved TINYINT(1) NOT NULL DEFAULT 0,
    confirmed_at DATETIME NULL,
    gross_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    net_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    received_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    expected_commission DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    internal_remark VARCHAR(500) NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_order_customer_status (customer_id, status),
    KEY idx_order_partner_created (partner_id_snapshot, created_at),
    CONSTRAINT fk_order_customer FOREIGN KEY (customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sales_order_item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_snapshot JSON NOT NULL,
    quantity DECIMAL(18,2) NOT NULL,
    unit_price DECIMAL(18,2) NOT NULL,
    discount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    tax DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    gross_amount DECIMAL(18,2) NOT NULL,
    commission_base DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    special_rate DECIMAL(9,6) NULL,
    special_rate_approved TINYINT(1) NOT NULL DEFAULT 0,
    rate_snapshot DECIMAL(9,6) NOT NULL DEFAULT 0.000000,
    basis_type_snapshot VARCHAR(32) NOT NULL DEFAULT 'TAX_INCLUDED',
    rule_version_id BIGINT NULL,
    expected_commission DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    net_received_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    cumulative_accrued_commission DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_order_item_order (order_id, id),
    CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES sales_order(id),
    CONSTRAINT fk_item_product FOREIGN KEY (product_id) REFERENCES product(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE order_adjustment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    original_order_id BIGINT NOT NULL,
    order_item_id BIGINT NULL,
    type VARCHAR(32) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    delta DECIMAL(18,2) NOT NULL,
    approved_by BIGINT NOT NULL,
    approved_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_adj_order (original_order_id),
    CONSTRAINT fk_adj_order FOREIGN KEY (original_order_id) REFERENCES sales_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 8. Receipts & Refunds
CREATE TABLE receipt (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    receipt_no VARCHAR(64) NOT NULL,
    order_id BIGINT NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    allocated_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    unallocated_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    payment_method VARCHAR(64) NOT NULL DEFAULT 'BANK_TRANSFER',
    received_at DATETIME NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    external_ref VARCHAR(128) NOT NULL,
    proof_file_id BIGINT NULL,
    confirmed_at DATETIME NULL,
    confirmed_by BIGINT NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_receipt_no (receipt_no),
    UNIQUE KEY uk_receipt_ext_ref (external_ref),
    KEY idx_receipt_order (order_id, status),
    CONSTRAINT fk_receipt_order FOREIGN KEY (order_id) REFERENCES sales_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE receipt_allocation (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    receipt_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    refunded_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_receipt_alloc (receipt_id, order_item_id),
    KEY idx_alloc_item (order_item_id),
    CONSTRAINT fk_ra_receipt FOREIGN KEY (receipt_id) REFERENCES receipt(id),
    CONSTRAINT fk_ra_item FOREIGN KEY (order_item_id) REFERENCES sales_order_item(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refund (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    refund_no VARCHAR(64) NOT NULL,
    original_receipt_id BIGINT NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    confirmed_at DATETIME NULL,
    confirmed_by BIGINT NULL,
    proof_file_id BIGINT NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_refund_receipt (original_receipt_id, status),
    CONSTRAINT fk_refund_receipt FOREIGN KEY (original_receipt_id) REFERENCES receipt(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refund_allocation (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    refund_id BIGINT NOT NULL,
    original_allocation_id BIGINT NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_refund_alloc (refund_id, original_allocation_id),
    CONSTRAINT fk_rfa_refund FOREIGN KEY (refund_id) REFERENCES refund(id),
    CONSTRAINT fk_rfa_orig_alloc FOREIGN KEY (original_allocation_id) REFERENCES receipt_allocation(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 9. Append-Only Double-Entry Commission Ledger & Balance Projection
CREATE TABLE commission_accrual (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_item_id BIGINT NOT NULL,
    source_type VARCHAR(32) NOT NULL,
    source_id BIGINT NOT NULL,
    partner_id BIGINT NOT NULL,
    signed_amount DECIMAL(18,2) NOT NULL,
    eligible_at DATETIME NOT NULL,
    settled TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_accrual_source (source_type, source_id, order_item_id),
    KEY idx_accrual_partner_eligible (partner_id, settled, eligible_at),
    CONSTRAINT fk_accrual_item FOREIGN KEY (order_item_id) REFERENCES sales_order_item(id),
    CONSTRAINT fk_accrual_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE commission_journal (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    journal_no VARCHAR(64) NOT NULL,
    partner_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    source_id BIGINT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    occurred_at DATETIME NOT NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_journal_no (journal_no),
    UNIQUE KEY uk_journal_idempotency (idempotency_key),
    KEY idx_journal_partner_created (partner_id, created_at),
    CONSTRAINT fk_journal_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE commission_entry (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    journal_id BIGINT NOT NULL,
    partner_id BIGINT NOT NULL,
    account_bucket VARCHAR(32) NOT NULL,
    signed_amount DECIMAL(18,2) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'CNY',
    source_accrual_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_entry_journal (journal_id),
    KEY idx_entry_partner_bucket (partner_id, account_bucket),
    CONSTRAINT fk_entry_journal FOREIGN KEY (journal_id) REFERENCES commission_journal(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE partner_balance (
    partner_id BIGINT PRIMARY KEY,
    pending DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    available DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    frozen DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    paid DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    recovery DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    deduction DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    CONSTRAINT fk_balance_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 10. Settlement & Withdrawal
CREATE TABLE settlement_batch (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    batch_no VARCHAR(64) NOT NULL,
    period_start DATETIME NOT NULL,
    period_end DATETIME NOT NULL,
    policy_snapshot JSON NOT NULL,
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'PREVIEW',
    approved_by BIGINT NULL,
    approved_at DATETIME NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_batch_no (batch_no),
    KEY idx_batch_status (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE settlement_detail (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    batch_id BIGINT NOT NULL,
    accrual_id BIGINT NOT NULL,
    partner_id BIGINT NOT NULL,
    settled_amount DECIMAL(18,2) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_settlement_accrual (accrual_id),
    KEY idx_settlement_batch_partner (batch_id, partner_id),
    CONSTRAINT fk_sd_batch FOREIGN KEY (batch_id) REFERENCES settlement_batch(id),
    CONSTRAINT fk_sd_accrual FOREIGN KEY (accrual_id) REFERENCES commission_accrual(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE withdrawal (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    withdrawal_no VARCHAR(64) NOT NULL,
    partner_id BIGINT NOT NULL,
    payee_id BIGINT NOT NULL,
    requested_amount DECIMAL(18,2) NOT NULL,
    deduction_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    paid_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    account_snapshot_encrypted VARCHAR(1024) NOT NULL,
    account_snapshot_masked VARCHAR(255) NOT NULL,
    state VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    idempotency_key VARCHAR(128) NOT NULL,
    reason VARCHAR(500) NULL,
    request_at DATETIME NOT NULL,
    approved_by BIGINT NULL,
    approved_at DATETIME NULL,
    paid_at DATETIME NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_withdrawal_no (withdrawal_no),
    UNIQUE KEY uk_withdrawal_idem (partner_id, idempotency_key),
    KEY idx_withdrawal_state (state, created_at),
    KEY idx_withdrawal_partner (partner_id, created_at),
    CONSTRAINT fk_withdrawal_partner FOREIGN KEY (partner_id) REFERENCES partner(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE withdrawal_review (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    withdrawal_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    reviewer_id BIGINT NOT NULL,
    note VARCHAR(500) NULL,
    happened_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    KEY idx_wr_withdrawal (withdrawal_id),
    CONSTRAINT fk_wr_withdrawal FOREIGN KEY (withdrawal_id) REFERENCES withdrawal(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_voucher (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    withdrawal_id BIGINT NOT NULL,
    transaction_no VARCHAR(128) NOT NULL,
    actual_amount DECIMAL(18,2) NOT NULL,
    deduction_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    proof_file_id BIGINT NULL,
    verified_by BIGINT NOT NULL,
    paid_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    UNIQUE KEY uk_voucher_withdrawal (withdrawal_id),
    UNIQUE KEY uk_voucher_tx_no (transaction_no),
    CONSTRAINT fk_voucher_withdrawal FOREIGN KEY (withdrawal_id) REFERENCES withdrawal(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
