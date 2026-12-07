# 角色权限与数据范围矩阵（PERMISSIONS）

## 1. 角色定义

| 角色编码 | 角色名称 | 数据范围 | 说明 |
|---|---|---|---|
| `admin` | 平台管理员 | 全部（不含默认财务付款执行权） | 负责伙伴建档、规则配置、系统参数、客户审核；**默认不拥有 `withdrawal:pay` 权限** |
| `sales` | 公司销售 | 分配/管理范围 | 客户报备、跟进、订单录入/确认、回款申请 |
| `finance` | 财务人员 | 财务全量视图 | 回款确认、退款确认、结算批次确认、提现审核/登记付款（支持双人分离） |
| `partner` | 渠道业务员 | **仅限会话 `partner_id` 本人记录** | 报备、查看本人归属客户、本人快照订单、本人佣金账本、提现申请 |
| `auditor` | 审计只读 | 授权只读 | 查看订单、账本、对账、提现、审计日志，无任何写操作权限 |

## 2. 功能权限矩阵

| 操作 | 权限标识 | admin | sales | finance | partner | auditor |
|---|---|---|---|---|---|---|
| 创建/启停伙伴 | `partner:manage` | ✓ | ✗ | ✗ | ✗ | ✗ |
| 客户报备 | `claim:submit` / `admin:claim:create` | ✓ | ✓ | ✗ | 自己 | ✗ |
| 客户审核/归属调整 | `claim:review` / `customer:transfer` | ✓ | 受权 | ✗ | ✗ | ✗ |
| 查看客户 | `customer:view` | 全部 | 范围 | 必需 | 仅当前归属 | 只读 |
| 产品与对外价格 | `product:manage` / `product:view` | ✓ | 受权 | 只读 | 仅已发布 | 只读 |
| 查看内部成本/毛利 | `product:cost:view` | ✓ | 受权 | ✓ | **绝不允许** | 受权 |
| 订单新增/确认 | `order:manage` / `order:confirm` | 受权 | ✓ | 只读 | 仅本人已确认 | 只读 |
| 回款/退款录入 | `receipt:create` / `refund:create` | ✓ | 申请 | ✓ | ✗ | ✗ |
| 回款/退款确认 | `receipt:confirm` / `refund:confirm` | 分离授权 | ✗ | ✓ | ✗ | ✗ |
| 佣金规则管理 | `rule:manage` | ✓ | ✗ | 受权 | 仅适用政策 | 只读 |
| 结算预览/确认 | `settlement:approve` | 分离授权 | ✗ | ✓ | 仅本人结算单 | 只读 |
| 提现申请/撤回 | `partner:withdrawal` | ✗ | ✗ | ✗ | 仅自己 | ✗ |
| 提现审批 | `withdrawal:approve` | 分离授权 | ✗ | ✓ | ✗ | ✗ |
| 提现付款登记 | `withdrawal:pay` | ✗（默认禁止） | ✗ | ✓（与审批人分离） | ✗ | ✗ |
| 账本对账与审计日志 | `reconciliation:view` / `audit:view` | ✓ | ✗ | ✓ | ✗ | ✓ |

## 3. 强制安全约束

1. 业务员 `partner_id` 仅从服务端 Sa-Token 会话获取，**忽略请求体、Query、Header 中任何 `partnerId`**。
2. 资源不存在与无权访问统一返回 `404` / 统一错误文案，防止枚举他人 ID。
3. 伙伴停用时立即调用 `StpUtil.logout(userId)` 撤销所有活跃 Token，历史数据完整保留。
4. 附件下载接口 `GET /api/v1/files/{id}/download` 每次强校验附件 `access_scope` 与当前会话归属。
5. 审付分离：提现单审批人（`approve`）与付款登记人（`record-payment`）在开启双人复核（默认开启）时不得为同一用户，且申请人不可自审。
