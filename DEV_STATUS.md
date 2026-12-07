# EJET Partner 开发与验收进度（DEV_STATUS）

## 阶段完成总览

| 阶段 | 内容 | 状态 |
|---|---|---|
| M0 | 全套文档（PRD/ARCHITECTURE/ERD/PERMISSIONS/API/ACCEPTANCE/USER_MANUAL/NOTICE）、目录规范、MySQL 8 & Redis 7 容器环境 | **已完成** |
| M1 | 认证、Sa-Token RBAC、渠道伙伴与停用踢出、客户报备/HMAC 防泄露查重/事务归属锁/归属转移、产品分权 | **已完成** |
| M2 | 销售订单快照、6 级佣金规则、回款分期比例分配、超收隔离、退款冲减、不可变复式账本与投影重建对账 | **已完成** |
| M3 | 结算策略/批次、提现状态机/并发冻结/审付分离/PAYMENT_REVIEW、克莱因蓝玻璃拟态管理台与 PC/H5 门户 + 合作共赢 Logo | **已完成** |
| M4 | 29 项核心自动化验收、OPS-01 备份与隔离恢复演练、Nginx/systemd/Docker Compose/CI 流水线、发布 GitHub | **已完成** |

## 实测命令与结果日志

1. **后端编译与 29 项核心验收测试（真实 MySQL 8.0 + Redis 7 + Flyway V1/V2）**：
   - 命令：`cd server && mvn -B test`
   - 结果：`Tests run: 8, Failures: 0, Errors: 0, Skipped: 0` — **BUILD SUCCESS**（覆盖 ACL-01..05, CUS-01..03, ORD-01..02, FIN-01..07, SET-01..03, WDR-01..07, AUD-01..02）
2. **双端前端生产构建与后端可执行 JAR 打包**：
   - 命令：`(cd admin-web && npm run build) && (cd partner-web && npm run build) && (cd server && mvn -B package -DskipTests)`
   - 结果：**全部 BUILD SUCCESS**（产出 `admin-web/dist/`、`partner-web/dist/`、`server/target/ejet-partner-server-1.0.0.jar`）
3. **OPS-01 备份与隔离库恢复演练**：
   - 命令：`BACKUP_DIR=/tmp/ejet-backup-drill ./deploy/scripts/backup.sh && ./deploy/scripts/restore.sh <latest> ejet_partner_restore_drill`
   - 结果：SHA-256 校验 `OK`，隔离恢复 `40 tables restored in ejet_partner_restore_drill` — **PASS**
4. **UI-01 Playwright E2E 脚本**：
   - 已交付 `tests/e2e/ejet.spec.ts`（含 360/768/1440px 溢出检测与双账号隔离用例），因沙盒环境未预装 Chromium 二进制，未在此容器内拉起无头浏览器，部署或 CI 中运行 `cd tests/e2e && npx playwright install && npx playwright test` 即可执行。
