# Third-Party Notices & License Compliance

本项目遵循许可证合规原则：所有引入的第三方依赖均采用商业友好的宽松开源许可证（MIT / Apache-2.0 / BSD）。对于 GPL-3.0 / AGPL-3.0 项目（如 ERPNext、OCA/commission），本项目**仅参考其公开的业务领域概念设计，未复制或链接其任何源码**。

## 1. 后端核心依赖（Java / Maven）

| 组件 | 许可证 | 用途 |
|---|---|---|
| Spring Boot 3.4 | Apache-2.0 | 应用核心框架、Web、事务与定时任务 |
| MyBatis-Plus 3.5 | Apache-2.0 | ORM 与分页查询 |
| Sa-Token 1.39 | Apache-2.0 | 认证会话、RBAC 权限校验与会话踢出 |
| Flyway | Apache-2.0 | 数据库版本化迁移 |
| MySQL Connector/J | GPL-2.0 with FOSS Exception | MySQL 8 JDBC 驱动（或生产可替换为 MariaDB LGPL 驱动） |
| Spring Data Redis / Lettuce | Apache-2.0 | Redis 缓存与分布式会话存储 |
| Springdoc OpenAPI | Apache-2.0 | OpenAPI 3 规范生成（生产默认关闭公开访问） |
| JUnit 5 / Mockito | EPL-2.0 / MIT | 自动化单元测试与集成测试 |

## 2. 前端核心依赖（Node.js / npm）

| 组件 | 许可证 | 用途 |
|---|---|---|
| Vue 3 | MIT | 前端响应式框架 |
| TypeScript | Apache-2.0 | 类型安全 |
| Vite | MIT | 前端构建工具 |
| Element Plus | MIT | 公司管理后台 UI 组件库 |
| Vant 4 | MIT | 业务员 PC/H5 门户 UI 组件库 |
| Vue Router / Pinia | MIT | 路由与状态管理 |
| Axios | MIT | HTTP 客户端 |
| Playwright | Apache-2.0 | 端到端与多分辨率响应式测试 |

## 3. 架构与业务设计参考（非源码依赖）

| 项目 | 原项目许可证 | 参考说明 |
|---|---|---|
| RuoYi-Vue-Plus (`dromara/RuoYi-Vue-Plus`) | MIT | 参考系统表约定（`sys_user`/`sys_role`/`sys_menu`）、Sa-Token 权限模型与响应体规范 |
| ERPNext (`frappe/erpnext`) | GPL-3.0 | 仅参考公开文档中的销售伙伴、客户归属与订单回款业务概念，未复制任何代码 |
| OCA/commission | AGPL-3.0 | 仅参考佣金规则、结算周期与退款冲减业务概念，未复制任何代码 |
| CRMEB | 自定义开源协议 | 仅参考移动端收益中心信息架构，未引入商城源码 |
| JeecgBoot | Apache-2.0 | 仅参考审批与报表展示模式，未引入其后台框架 |
