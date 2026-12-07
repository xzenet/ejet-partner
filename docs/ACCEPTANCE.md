# 核心验收用例与实测报告（ACCEPTANCE）

测试环境：Ubuntu 24.04 / OpenJDK 21 / MySQL 8.0 (Docker) / Redis 7 (Docker) / Node 22 / Vite 6。

| ID | 类别 | 测试场景 | 自动化载体 | 实测结果 |
|---|---|---|---|---|
| ACL-01 | 权限隔离 | 伙伴 A 查看自己的客户、订单、佣金 | `AcceptanceSuiteTest.acl01_02_03_04_partnerIsolationAndNoCostOrMutation` | **PASS** |
| ACL-02 | 权限隔离 | 伙伴 A 篡改 URL/参数访问伙伴 B 客户/订单 | `AcceptanceSuiteTest.acl01_02_03_04_partnerIsolationAndNoCostOrMutation` | **PASS** |
| ACL-03 | 权限隔离 | 伙伴 A 搜索/导出/分页/附件猜测伙伴 B ID | `AcceptanceSuiteTest.acl01_02_03_04_partnerIsolationAndNoCostOrMutation` | **PASS** |
| ACL-04 | 权限隔离 | 伙伴 A 请求内部成本/利润、尝试修改订单回款 | `AcceptanceSuiteTest.acl01_02_03_04_partnerIsolationAndNoCostOrMutation` | **PASS** |
| ACL-05 | 权限隔离 | 伙伴停用后复用旧 Token 立即被拒 (401) | `AcceptanceSuiteTest.acl05_disabledPartnerTokenRevokedImmediately` | **PASS** |
| CUS-01 | 客户归属 | 两伙伴同时报备同一客户并审核仅唯一生效 | `AcceptanceSuiteTest.cus01_02_03_claimConflictNonLeakingAndTransfer` | **PASS** |
| CUS-02 | 客户归属 | 查重提示不泄露归属人姓名/资料/成交信息 | `AcceptanceSuiteTest.cus01_02_03_claimConflictNonLeakingAndTransfer` | **PASS** |
| CUS-03 | 客户归属 | 客户转移后历史归原伙伴、旧伙伴不可看新资料 | `AcceptanceSuiteTest.cus01_02_03_claimConflictNonLeakingAndTransfer` | **PASS** |
| ORD-01 | 订单快照 | 规则版本或费率更新不影响已确认订单 | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| ORD-02 | 订单快照 | 已确认订单直接修改金额被拒 (409) | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| FIN-01 | 财务计佣 | 6万×3% + 4万×10% = 5800；半款 5万 释放 2900 | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| FIN-02 | 财务计佣 | 多笔小额回款舍入与最终应计完全一致 (3.33) | `AcceptanceSuiteTest.fin02_smallInstallmentsRoundingConvergence` | **PASS** |
| FIN-03 | 财务计佣 | 同一回款确认重试仅生成一次计佣 | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| FIN-04 | 财务计佣 | 超额回款 10,000 留存未分配，不产生额外佣金 | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| FIN-05 | 财务计佣 | 软件退款 1万 冲减 1000 并保留历史 | `AcceptanceSuiteTest.ord01_02_and_fin01_03_04_05_exactCommissionAndRefund` | **PASS** |
| FIN-06 | 财务计佣 | 提现后退款余额不足转入 RECOVERY 且保留 PAID | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| FIN-07 | 财务计佣 | 退款涉及冻结余额自动暂停付款进入复核 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| SET-01 | 结算窗口 | 结算等待期未到不可结算 | `AcceptanceSuiteTest.set01_02_03_settlementWindowAndIdempotency` | **PASS** |
| SET-02 | 结算窗口 | 结算任务重复运行不重复结算 | `AcceptanceSuiteTest.set01_02_03_settlementWindowAndIdempotency` | **PASS** |
| SET-03 | 结算窗口 | 跨月/Asia/Shanghai 时区边界 `[start,end)` 精确校验 | `AcceptanceSuiteTest.set01_02_03_settlementWindowAndIdempotency` | **PASS** |
| WDR-01 | 提现风控 | 低于最低或超可用余额申请被拒 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-02 | 提现风控 | 多线程并发超额申请仅允许 1 笔成功，无超额冻结 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-03 | 提现风控 | 同一幂等键重复申请返回原单据 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-04 | 提现风控 | 合法撤回金额准确解冻 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-05 | 提现风控 | 非法自审/管理员无付款权被拒 (403) | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-06 | 提现风控 | 支付凭证重复提交不重复扣款 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| WDR-07 | 提现风控 | 付款结果未知标记 `PAYMENT_REVIEW` 冻结不可重付 | `AcceptanceSuiteTest.wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery` | **PASS** |
| AUD-01 | 审计对账 | 余额可追溯至结算、回款与原订单 | `AcceptanceSuiteTest.aud01_02_doubleEntryZeroSumAndProjectionRebuildConsistency` | **PASS** |
| AUD-02 | 审计对账 | 各 journal 分录求和恒为 0 且投影重建完全一致 | `AcceptanceSuiteTest.aud01_02_doubleEntryZeroSumAndProjectionRebuildConsistency` | **PASS** |
| UI-01 | 前端交互 | 360 / 768 / 1440px 响应式布局与双账号隔离 E2E | `tests/e2e/ejet.spec.ts`（代码已交付，前端 `vite build` 已通过，Playwright 浏览器运行需按需安装 Chromium） | 已构建待按需执行浏览器 |
| OPS-01 | 运维灾备 | 空库 Flyway V1/V2 迁移 + 备份与隔离恢复 40 张表 | `deploy/scripts/backup.sh` & `restore.sh` | **PASS** |
