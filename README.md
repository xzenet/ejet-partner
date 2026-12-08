<p align="center">
  <img src="docs/assets/ejet-logo.png" width="320" alt="易捷渠道管理 EJET Channel Management" />
</p>

# EJET 渠道销售管理平台（易捷渠道管理 · EJET Partner）

面向公司内部管理与外部一级渠道合作业务员的 B/S 销售管理平台。采用 **玻璃拟态（Glassmorphism）× 克莱因蓝（Klein Blue `#002FA7`）** 视觉语言，全局采用「易捷渠道管理」品牌协同标志。

## 核心特性

- **克莱因蓝玻璃拟态 UI & 全局官方 Logo**：双端（`admin-web` 管理台 + `partner-web` PC/H5 门户）统一采用通透毛玻璃卡片、克莱因蓝氛围渐变、等宽人民币数字（`tabular-nums`）及「易捷渠道管理」官方标志（[ejet-logo.png](docs/assets/ejet-logo.png)）。
- **严格数据隔离与服务端权限**：基于 Sa-Token + 记录级权限拦截，业务员 `partner_id` 仅从服务端已验签会话提取，禁止跨伙伴访问客户、订单、附件、统计及导出；业务员 DTO 严禁包含内部成本与毛利。
- **客户报备保护与归属历史**：规范化名称 + 受控密钥 HMAC-SHA256 查重（冲突时不泄露已有归属人及交易细节）；审批事务行锁防并发重复批准；归属转移保留完整历史，已确认订单佣金按原快照归属。
- **订单快照与精准佣金核算**：6 级优先级佣金规则引擎，确认订单即锁定伙伴快照、计提基数与费率；全程 `BigDecimal` + `DECIMAL(18,2)` / `DECIMAL(9,6)` + `HALF_UP`，按分期净回款累计差额释放佣金，无浮点误差与重复计提。
- **不可变复式佣金账本**：`commission_journal` + `commission_entry` 追加式记账（每笔分录借贷平衡求和恒为 0），覆盖 `SOURCE / PENDING / AVAILABLE / FROZEN / PAID / RECOVERY / DEDUCTION`，支持 `partner_balance` 投影重建与实时对账。
- **结算窗口与双人复核提现**：按配置时区（默认 `Asia/Shanghai`）计算 `[start, end)` 提现开放窗口与跨月边界；提现并发行锁防超额冻结、幂等键防重、审付分离（双人复核）、`PAYMENT_REVIEW` 冻结锁定与线下转账凭证登记。

## 目录结构

```text
ejet-partner/
├── server/                 # Spring Boot 3.4 + Java 21 + MyBatis-Plus + Sa-Token 后端
├── admin-web/              # 公司管理后台 (Vue 3 + TypeScript + Element Plus · 克莱因蓝玻璃拟态)
├── partner-web/            # 业务员 PC/H5 门户 (Vue 3 + TypeScript + Vant 4 · 克莱因蓝玻璃拟态)
├── db/migration/           # Flyway 版本化 SQL 迁移脚本 (V1/V2)
├── deploy/                 # Nginx HTTPS、systemd、备份与隔离恢复脚本
├── docs/                   # PRD、架构、ERD、权限矩阵、API、验收报告、使用手册与 Logo 资产
├── tests/e2e/              # Playwright 端到端与 360/768/1440px 响应式测试
├── .github/workflows/ci.yml# GitHub Actions 自动化构建与测试流水线
├── docker-compose.yml      # MySQL 8 + Redis 7 + 后端一键编排
├── .env.example            # 环境变量占位模板（不含真实密钥）
├── THIRD_PARTY_NOTICES.md  # 第三方开源组件与许可证声明
└── DEV_STATUS.md           # M0–M4 开发与真实测试记录
```

## 快速启动

```bash
cp .env.example .env
docker compose up -d mysql redis

# 1. 启动后端（演示环境可附加 EJET_SEED_DEMO=true）
cd server && EJET_SEED_DEMO=true mvn spring-boot:run

# 2. 启动公司管理台 (http://127.0.0.1:5173)
cd admin-web && npm install && npm run dev

# 3. 启动业务员门户 (http://127.0.0.1:5174)
cd partner-web && npm install && npm run dev
```

## 自动化测试与构建验证

- 后端 29 项核心业务与安全验收（真实 MySQL 8.0 + Redis 7）：`cd server && mvn -B test` — **8/8 测试组全部通过**
- 前端生产构建：`cd admin-web && npm run build` & `cd partner-web && npm run build` — **通过**
- 灾备演练（OPS-01）：`deploy/scripts/backup.sh` + `deploy/scripts/restore.sh` — **40 张表校验恢复通过**

详细文档见：[PRD](docs/PRD.md) · [ARCHITECTURE](docs/ARCHITECTURE.md) · [ERD](docs/ERD.md) · [PERMISSIONS](docs/PERMISSIONS.md) · [API](docs/API.md) · [ACCEPTANCE](docs/ACCEPTANCE.md) · [USER_MANUAL](docs/USER_MANUAL.md) · [DEV_STATUS](DEV_STATUS.md)

## 开源协议与版权声明（GNU AGPL-3.0）

本项目采用 **[GNU Affero General Public License v3.0 (AGPL-3.0)](LICENSE)** 协议开源，详见 [LICENSE](LICENSE)、[NOTICE](NOTICE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

- **修改必须开源回馈**：任何使用、修改、二次开发或以 B/S 网络服务形式部署修改版的主体，必须依据 AGPL-3.0 协议公开并上传全部修改后的源代码，衍生作品须继续采用 AGPL-3.0 发布。
- **严禁去除版权标识**：源代码、文档、登录页及界面中的 **EJET 版权声明、署名、`LICENSE` 与 `NOTICE` 文件均不得删除、隐藏或篡改**。
- **商业闭源授权**：如需闭源二次开发或定制去版权，请联系版权方（`xzenet / EJET`，联系 QQ：`26881858`）获取书面商业授权。

