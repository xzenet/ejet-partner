# 数据库逻辑模型与 ERD（ERD）

数据库引擎：MySQL 8.0+，字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`，存储引擎 `InnoDB`，所有时间列存 UTC。账务与佣金核心表严禁物理删除或通过逻辑删除撤销业务事实。

## 核心实体关系图

```mermaid
erDiagram
    sys_user ||--o| partner : "1:1 业务员身份"
    partner ||--o{ partner_agreement : "合作协议"
    partner ||--o{ partner_payee : "加密收款账户"
    partner ||--|| partner_balance : "余额投影(行锁)"
    partner ||--o{ customer_claim : "提交报备"
    customer ||--o| customer_assignment_current : "当前唯一归属"
    customer ||--o{ customer_assignment_history : "归属历史"
    customer ||--o{ customer_contact : "联系人(加密)"
    product_category ||--o{ product : "产品分类"
    product ||--o{ product_asset : "宣传资料"
    customer ||--o{ sales_order : "销售订单"
    sales_order ||--|{ sales_order_item : "订单明细快照"
    sales_order_item ||--o{ receipt_allocation : "回款分配"
    receipt ||--|{ receipt_allocation : "回款单"
    receipt ||--o{ refund : "退款单"
    refund ||--|{ refund_allocation : "退款分配"
    sales_order_item ||--o{ commission_accrual : "计提明细"
    commission_journal ||--|{ commission_entry : "复式分录(求和=0)"
    settlement_batch ||--o{ settlement_detail : "结算明细(accrual唯一)"
    partner ||--o{ withdrawal : "提现申请"
    withdrawal ||--o{ withdrawal_review : "审批记录"
    withdrawal ||--o| payment_voucher : "线下打款凭证"
```

## 核心表与唯一/索引约束清单

1. **系统与权限表**：`sys_user`, `sys_role`, `sys_menu`, `sys_user_role`, `sys_role_menu`, `system_config`, `attachment`, `notification`, `business_audit`
2. **渠道伙伴表**：`partner` (`user_id UNIQUE`, `code UNIQUE`), `partner_agreement`, `partner_payee` (`version` 乐观锁)
3. **客户与归属表**：`customer` (`customer_code UNIQUE`, `identity_code UNIQUE`), `customer_contact`, `customer_claim` (`match_key_hash` 索引), `customer_assignment_current` (`customer_id PK` 保证单一有效归属), `customer_assignment_history`
4. **产品与资料表**：`product_category`, `product` (`sku UNIQUE`), `product_asset`
5. **销售与回款表**：`opportunity`, `sales_order` (`order_no UNIQUE`), `sales_order_item`, `order_adjustment`, `receipt` (`receipt_no UNIQUE`, `external_ref UNIQUE`), `receipt_allocation` (`UNIQUE(receipt_id, order_item_id)`), `refund` (`refund_no UNIQUE`), `refund_allocation`
6. **佣金规则与账本表**：`commission_rule_version`, `commission_accrual` (`UNIQUE(source_type, source_id, order_item_id)`), `commission_journal` (`journal_no UNIQUE`, `idempotency_key UNIQUE`), `commission_entry`, `partner_balance` (`partner_id PK`, `version`)
7. **结算与提现表**：`settlement_policy`, `settlement_batch` (`batch_no UNIQUE`), `settlement_detail` (`accrual_id UNIQUE`), `withdrawal` (`withdrawal_no UNIQUE`, `UNIQUE(partner_id, idempotency_key)`), `withdrawal_review`, `payment_voucher` (`withdrawal_id UNIQUE`, `transaction_no UNIQUE`)

完整 DDL 见 [V1__init_system_and_schema.sql](../db/migration/V1__init_system_and_schema.sql)。
