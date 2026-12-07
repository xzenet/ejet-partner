-- ============================================================================
-- EJET Partner Platform - V2 Roles, Permissions, Default Configs & Categories
-- Note: No hardcoded default admin password in migration; admin account is
-- initialized via EJET_INIT_ADMIN_PASSWORD or deploy/scripts/init-admin.sh.
-- ============================================================================

INSERT INTO sys_role (id, role_key, role_name, status) VALUES
  (1, 'admin', '平台管理员', 'ACTIVE'),
  (2, 'sales', '公司销售', 'ACTIVE'),
  (3, 'finance', '财务人员', 'ACTIVE'),
  (4, 'partner', '渠道业务员', 'ACTIVE'),
  (5, 'auditor', '审计只读', 'ACTIVE');

INSERT INTO sys_menu (id, perm_key, menu_name, parent_id) VALUES
  (1,  'dashboard:admin',      '经营工作台', 0),
  (2,  'partner:manage',       '渠道伙伴管理', 0),
  (3,  'claim:review',         '客户报备审核', 0),
  (4,  'customer:view',        '客户查看', 0),
  (5,  'customer:transfer',    '客户归属转移', 0),
  (6,  'product:manage',       '产品与资料管理', 0),
  (7,  'product:view',         '产品查看', 0),
  (8,  'product:cost:view',    '查看内部成本与毛利', 0),
  (9,  'order:manage',         '销售订单管理', 0),
  (10, 'order:confirm',        '销售订单确认', 0),
  (11, 'order:adjust',         '订单审批更正', 0),
  (12, 'receipt:create',       '回款录入', 0),
  (13, 'receipt:confirm',      '回款确认', 0),
  (14, 'refund:create',        '退款录入', 0),
  (15, 'refund:confirm',       '退款确认', 0),
  (16, 'rule:manage',          '佣金规则管理', 0),
  (17, 'settlement:approve',   '结算批次确认', 0),
  (18, 'withdrawal:view',      '提现查看', 0),
  (19, 'withdrawal:approve',   '提现审批', 0),
  (20, 'withdrawal:pay',       '提现付款登记', 0),
  (21, 'reconciliation:view',  '账本对账查看', 0),
  (22, 'audit:view',           '审计日志查看', 0),
  (23, 'settings:manage',      '系统参数配置', 0),
  (24, 'partner:portal',       '业务员门户权限', 0);

-- admin: platform management, explicitly WITHOUT withdrawal:pay by default (separation of duties)
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
  (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),(1,10),(1,11),
  (1,12),(1,14),(1,16),(1,18),(1,19),(1,21),(1,22),(1,23);

-- sales: assigned customers, products, orders, receipt/refund application
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
  (2,1),(2,3),(2,4),(2,7),(2,8),(2,9),(2,10),(2,12),(2,14);

-- finance: receipts/refunds confirm, settlement approve, withdrawal approve & pay (separated per actor)
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
  (3,1),(3,4),(3,7),(3,8),(3,11),(3,12),(3,13),(3,14),(3,15),(3,16),
  (3,17),(3,18),(3,19),(3,20),(3,21),(3,22);

-- partner: strictly portal-only
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
  (4,24);

-- auditor: read-only visibility
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
  (5,1),(5,4),(5,7),(5,8),(5,18),(5,21),(5,22);

-- Default brand & configurable business parameters
INSERT INTO system_config (config_key, config_value, description) VALUES
  ('brand.name', 'EJET 渠道销售管理平台', '平台名称'),
  ('brand.short_name', 'EJET Partner', '平台简称'),
  ('brand.slogan', '合作共赢 · 透明结算 · 共创价值', '品牌标语'),
  ('brand.support_phone', '400-800-EJET', '客服联系电话'),
  ('brand.support_email', 'partner-support@ejet.example.com', '客服邮箱'),
  ('commission.max_rate', '0.500000', '佣金比例上限（超出需二次审批或拒绝）'),
  ('commission.default_basis', 'TAX_INCLUDED', '默认计佣口径：TAX_INCLUDED / TAX_EXCLUDED'),
  ('commission.include_freight', 'false', '运费是否计入佣金基数'),
  ('customer.default_protection_days', '0', '客户保护期天数（0表示长期有效）');

-- Default configurable settlement & withdrawal policy (example configuration)
INSERT INTO settlement_policy (
    id, name, timezone, cycle, cutoff_day, unlock_delay_days,
    window_start_day, window_end_day, min_amount, max_amount,
    dual_review_threshold, require_dual_review, status
) VALUES (
    1, '默认月度结算与提现政策（示例配置）', 'Asia/Shanghai', 'MONTHLY', 1, 0,
    5, 10, 100.00, 100000.00, 0.00, 1, 'ACTIVE'
);

-- Default product categories
INSERT INTO product_category (id, parent_id, name, sort_order, status) VALUES
  (1, 0, '信创电脑', 1, 'ACTIVE'),
  (2, 0, '服务器与AI工作站', 2, 'ACTIVE'),
  (3, 0, 'AI智能体解决方案', 3, 'ACTIVE'),
  (4, 0, '自研软件产品', 4, 'ACTIVE'),
  (5, 0, '软件定制开发', 5, 'ACTIVE'),
  (6, 0, '系统集成工程', 6, 'ACTIVE'),
  (7, 0, '技术维护服务', 7, 'ACTIVE');
