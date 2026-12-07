# 系统架构设计（ARCHITECTURE）

## 1. 总体架构

采用**单体模块化 B/S 架构**（先不上微服务），以 Spring Boot 3.4 + MyBatis-Plus 3.5 + Sa-Token 1.39 为后端核心（遵循 RuoYi-Vue-Plus 权限表约定与响应模型），Vue 3 + TypeScript 为双端前端，MySQL 8.0（InnoDB, `utf8mb4`）与 Redis 7 为持久化与会话缓存层。

```mermaid
flowchart TD
    A[公司管理后台 admin-web<br/>Vue 3 + Element Plus] --> N[Nginx HTTPS 统一入口]
    B[业务员门户 partner-web<br/>Vue 3 + Vant 4 PC/H5] --> N
    N --> S[EJET Partner 后端服务<br/>Spring Boot 3 + MyBatis-Plus + Sa-Token]
    subgraph Modules[后端核心模块]
        M1[system 认证/RBAC/审计/文件]
        M2[partner 渠道档案/收款账户]
        M3[customer 客户报备/HMAC查重/归属锁]
        M4[product 产品目录/分权成本/资料]
        M5[sales 商机/订单/规则快照]
        M6[finance 回款分配/退款/精准计佣]
        M7[ledger 不可变复式账本/投影对账]
        M8[settlement 结算策略/批次/定时任务]
        M9[withdrawal 提现状态机/并发冻结/双审]
    end
    S --> Modules
    Modules --> DB[(MySQL 8.0 InnoDB<br/>UTC存储 + 行锁 + 唯一幂等键)]
    Modules --> R[(Redis 7<br/>Sa-Token 会话/限流)]
```

## 2. 关键技术决策

1. **服务端记录级权限隔离**：所有 `/api/v1/partner/**` 接口均从 Sa-Token 服务端会话中读取 `LoginUser.partnerId`，绝不接收前端传入的 `partnerId` 查询或修改他人数据；管理端与伙伴端使用独立 DTO 类，伙伴端 DTO 从类型层面不包含 `internalCost`、毛利与内部备注。
2. **数据加密与防探测查重**：
   - 手机号、银行账号采用 **AES-256-GCM** 加密落库，展示时统一脱敏，审计日志严禁落明文。
   - 客户报备查重采用 **HMAC-SHA256**（受控服务密钥）对规范化企业名、统一社会信用代码与联系方式生成指纹，防止裸哈希彩虹表枚举。
3. **账务精度与不可变账本**：
   - 金额统一 `BigDecimal` + MySQL `DECIMAL(18,2)`，费率 `DECIMAL(9,6)`，舍入模式 `RoundingMode.HALF_UP`。
   - 所有资金变动均写入追加式 `commission_journal` + `commission_entry`（单笔 journal 所有 entry `signed_amount` 之和恒为 `0.00`）。
   - `partner_balance` 为可重建投影表，每次变动在事务内通过 `SELECT ... FOR UPDATE`（按 `partner_id` 升序加锁防死锁）原子更新。
4. **幂等与并发安全**：
   - 回款确认、计提记录：`UNIQUE(source_type, source_id, order_item_id)` 与 `commission_journal.idempotency_key UNIQUE`。
   - 结算批次：`settlement_detail.accrual_id UNIQUE` 防止定时任务重复/并行运行导致重复结算。
   - 提现申请：`UNIQUE(partner_id, idempotency_key)` + `partner_balance` 行锁防止并发超额冻结。
   - 付款凭证：`payment_voucher.withdrawal_id UNIQUE` + `transaction_no UNIQUE` 防止重复打款登记。
5. **时间与时区规范**：数据库与后端统一存 UTC（`Instant` / MySQL `DATETIME` UTC），结算周期、提现开放窗口 `[start, end)` 与界面展示按可配置时区（默认 `Asia/Shanghai`）计算。
