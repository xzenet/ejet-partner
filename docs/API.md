# API 契约文档（API）

- 统一前缀：`/api/v1`
- 统一响应结构：`{ "code": 200, "message": "ok", "data": ..., "requestId": "uuid" }`
- 认证方式：Sa-Token Header `Authorization: Bearer <token>`（同时支持 `satoken` Header）
- 列表分页：`pageNum`（默认 1）、`pageSize`（默认 20，最大强制限制 100）
- 金额格式：JSON 中返回精确两位小数字符串/数字，前端展示人民币 `¥#,##0.00`

## 1. 认证与通用接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/v1/auth/login` | 账号密码登录（含失败锁定计数） |
| POST | `/api/v1/auth/logout` | 注销当前会话 |
| GET | `/api/v1/auth/me` | 获取当前用户信息、角色、权限、品牌配置 |
| POST | `/api/v1/auth/password` | 修改本人密码 |
| POST | `/api/v1/files/upload` | 上传受控附件（校验扩展名、魔数/MIME、大小限制） |
| GET | `/api/v1/files/{id}/download` | 下载附件（强校验对象归属与权限） |

## 2. 业务员门户接口（严格绑定会话 `partnerId`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/v1/partner/dashboard` | 本人可提现、待结算、冻结、已付、待抵扣、销售额、客户/订单统计及下次提现窗口 |
| POST | `/api/v1/partner/claims` | 提交客户报备（HMAC 查重，不泄露他人信息） |
| GET | `/api/v1/partner/claims` | 本人报备记录及审核进度 |
| GET | `/api/v1/partner/customers` | 当前归属本人的客户列表 |
| GET | `/api/v1/partner/customers/{id}` | 当前归属本人的客户详情及已确认订单摘要 |
| GET | `/api/v1/partner/orders` | 本人快照归属订单列表（仅允许字段，无成本/毛利） |
| GET | `/api/v1/partner/orders/{id}` | 本人订单详情及明细（按快照归属，转移后仍可查历史结算信息） |
| GET | `/api/v1/partner/products` | 已发布产品与资料（仅返回本人适用费率） |
| GET | `/api/v1/partner/products/{id}` | 产品详情与宣传资料 |
| GET | `/api/v1/partner/commissions/summary` | 本人分类余额汇总 |
| GET | `/api/v1/partner/commissions` | 本人佣金计提与账本流水（支持按月筛选） |
| GET | `/api/v1/partner/commissions/export` | 导出本人对账单 CSV |
| GET | `/api/v1/partner/settlements` | 本人结算单列表 |
| GET | `/api/v1/partner/withdrawal-policy` | 当前生效提现政策与窗口状态 |
| GET | `/api/v1/partner/payees` | 本人脱敏收款账户列表 |
| POST | `/api/v1/partner/payees` | 提交收款账户（待财务/管理员审核） |
| POST | `/api/v1/partner/withdrawals` | 申请提现（`amount`, `payeeId`, `idempotencyKey`） |
| GET | `/api/v1/partner/withdrawals` | 本人提现记录列表 |
| GET | `/api/v1/partner/withdrawals/{id}` | 本人提现详情 |
| POST | `/api/v1/partner/withdrawals/{id}/cancel` | 未审批状态撤回提现 |

## 3. 公司管理端接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/v1/admin/dashboard` | 经营工作台 KPI、待办、伙伴排名与筛选 |
| GET/POST | `/api/v1/admin/partners` | 伙伴列表、创建伙伴账号与档案 |
| POST | `/api/v1/admin/partners/{id}/status` | 启停伙伴（停用立即踢出会话） |
| POST | `/api/v1/admin/payees/{id}/verify` | 审核通过/驳回伙伴收款账户 |
| GET | `/api/v1/admin/claims` | 客户报备箱与查重线索 |
| POST | `/api/v1/admin/claims/{id}/approve` | 事务锁定批准报备并建立归属 |
| POST | `/api/v1/admin/claims/{id}/reject` | 驳回报备（必填原因） |
| GET | `/api/v1/admin/customers` | 客户列表与当前归属 |
| POST | `/api/v1/admin/customers/{id}/transfer` | 客户归属转移（记录原因与历史） |
| GET/POST/PUT | `/api/v1/admin/products` | 产品管理（`internalCost` 独立权限控制） |
| GET/POST | `/api/v1/admin/rules` | 佣金规则版本管理 |
| POST | `/api/v1/admin/rules/{id}/publish` | 发布规则版本（防同级重叠校验） |
| GET/POST | `/api/v1/admin/orders` | 销售订单创建与查询 |
| POST | `/api/v1/admin/orders/{id}/confirm` | 确认订单（锁定伙伴快照、基数与费率） |
| POST | `/api/v1/admin/orders/{id}/adjustments` | 已确认订单审批更正 |
| GET/POST | `/api/v1/admin/receipts` | 回款录入与列表 |
| POST | `/api/v1/admin/receipts/{id}/confirm` | 财务确认回款、按比例分配至分并触发计佣 |
| GET/POST | `/api/v1/admin/refunds` | 退款录入与列表 |
| POST | `/api/v1/admin/refunds/{id}/confirm` | 财务确认退款并冲减佣金/处理冻结与待抵扣 |
| GET/POST | `/api/v1/admin/settlements/policy` | 查询/更新结算与提现政策配置 |
| POST | `/api/v1/admin/settlements/preview` | 预览生成待复核结算批次 |
| POST | `/api/v1/admin/settlements/{id}/approve` | 财务确认结算批次（PENDING -> AVAILABLE，自动抵扣 RECOVERY） |
| GET | `/api/v1/admin/settlements` | 结算批次列表 |
| GET | `/api/v1/admin/withdrawals` | 提现审核队列 |
| POST | `/api/v1/admin/withdrawals/{id}/approve` | 审核通过提现 |
| POST | `/api/v1/admin/withdrawals/{id}/reject` | 拒绝提现并解冻余额 |
| POST | `/api/v1/admin/withdrawals/{id}/mark-review` | 标记付款结果未知（`PAYMENT_REVIEW`，保持冻结） |
| POST | `/api/v1/admin/withdrawals/{id}/record-payment` | 登记线下付款与凭证（审付分离、凭证唯一） |
| GET | `/api/v1/admin/reconciliation` | 账本核对（Journal 平衡校验 + 投影重建比对） |
| GET | `/api/v1/admin/audit-logs` | 业务审计日志查询（已脱敏） |
| GET/PUT | `/api/v1/admin/settings` | 品牌与系统参数配置 |
