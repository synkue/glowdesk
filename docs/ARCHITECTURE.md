# 架构设计

## 1. 总体架构

```
浏览器（Vue 3 SPA）
   │  HTTP JSON + Bearer Token + X-Store-Id
   ▼
Nginx（生产：静态资源 + /api、/uploads 反向代理）
   ▼
Spring Boot 3.5 单体后端（按业务模块分包）
   ├── Spring Security + JWT 过滤器 ── 建立 TenantContext（租户、用户、门店、权限、套餐功能）
   ├── Controller（@PreAuthorize 权限校验、参数校验、统一响应）
   ├── Service（业务规则、事务、并发控制、幂等）
   ├── Mapper（MyBatis-Plus + TenantLineInnerInterceptor 自动追加 tenant_id 条件）
   ├── PostgreSQL（Flyway 管理表结构与基础数据）
   └── Redis（refresh token、JWT 黑名单、登录失败计数、限流、认证上下文缓存）
```

后端为模块化单体：`com.glowdesk.modules.*` 下每个业务域独立包含 `controller / service / mapper / entity / dto`，跨模块调用通过 Service 完成，不直接操作对方的表。

## 2. 后端模块

| 模块 | 路径前缀 | 职责 |
| --- | --- | --- |
| `auth` | `/api/auth` | 登录、刷新、登出、当前用户与动态菜单/权限、修改资料与密码 |
| `tenant` | `/api/platform`、`/api/public`、`/api/stores` | 平台租户/套餐/订阅/日志、自助注册与审核、门店管理 |
| `crm` | `/api/crm` | 客户档案、标签、跟进记录、回访任务 |
| `appointment` | `/api/appointments` | 预约创建/改约/日历/状态流转，员工时段冲突保护 |
| `schedule` | `/api/schedules` | 排班、请假、调班、考勤 |
| `service` | `/api/services` | 服务项目与分类、门店差价 |
| `employee` | `/api/employees` | 员工档案、技能、提成关联 |
| `member` | `/api/member` | 会员等级、储值卡/次卡/套餐卡、充值、消费、退款、积分 |
| `marketing` | `/api/marketing` | 优惠券、活动、发券与核销 |
| `order` | `/api/orders` | 收银开单（含挂单/释放/取消）、订单详情、支付结算 |
| `payment` | `/api/refunds` | 退款申请与审批、原路退回分摊 |
| `finance` | `/api/finance` | 提成规则、提成明细、调整、结算单、门店结算 |
| `report` | `/api/reports` | 驾驶舱、财务报表、日汇总与刷新 |
| `inventory` | `/api/inventory` | 供应商、商品、采购入库、库存调整 |
| `ai` | `/api/ai` | AI 配置、客户洞察、流失预警、经营诊断、调用日志（规则引擎不依赖外部 Key） |
| `system` | `/api/system` | 用户、角色、菜单、部门、岗位、字典、参数、登录/操作日志、文件管理 |

公共能力位于 `com.glowdesk.common`：统一响应 `ApiResponse`、分页 `PageResult`、业务异常 `BizException` + 全局异常处理、`@OperLog` 操作日志切面、`@RateLimit` 限流、`ScheduledJobs` 定时任务、`TimeUtils` 时间工具、`SystemConfigController` 中的公开配置等。

## 3. 请求处理链路

1. **认证**：`JwtAuthenticationFilter` 解析 `Authorization: Bearer <accessToken>`，校验签名、类型（`ACCESS`）、Redis 黑名单与刷新令牌会话；再读取认证上下文（用户、租户、权限、门店范围、套餐功能），建立 `TenantContext`，写入 Spring Security `Authentication`。
2. **鉴权**：接口方法上使用 `@PreAuthorize("hasAuthority('xxx:yyy')")` 校验权限码；前端菜单与按钮权限来自 `/api/auth/me` 的 `permissions/menus`，但后端始终做最终校验。
3. **租户隔离**：MyBatis-Plus `TenantLineInnerInterceptor` 对租户业务表自动追加 `tenant_id = ?`（详见 [MULTI-TENANT.md](MULTI-TENANT.md)）。
4. **业务执行**：Service 内完成校验、计算与事务；业务异常抛 `BizException(code, message)`，全局异常处理转为对应 HTTP 状态码与 `{code, message, data}`。
5. **请求结束**：过滤器在 `finally` 中清理 `TenantContext`（ThreadLocal），避免线程复用导致租户串数据。

## 4. 安全设计

- **JWT 双令牌**：access token（默认 120 分钟）与 refresh token（默认 7 天）；refresh token 存 Redis 并轮换；登出时 access token 的 `jti` 进入 Redis 黑名单直至过期。
- **租户身份不可伪造**：`tenantId` 只取自签名的 JWT 与数据库中的用户记录，忽略任何前端传入的 `tenantId`；若令牌与数据库不一致直接拒绝。
- **登录保护**：Redis 记录账号失败次数并临时锁定；登录/操作日志记录 IP、结果并入库。
- **密码存储**：BCrypt 加密；密码强度在 DTO 校验（8-32 位，同时含字母与数字）。
- **接口限流**：如自助注册 `/api/public/tenant-register` 使用 `@RateLimit` 限制频率。
- **文件上传**：扩展名白名单 + 5MB 单文件 / 10MB 请求上限，文件存 `UPLOAD_DIR`，通过 `/uploads/**` 只读访问。
- **CORS**：`glowdesk.cors.allowed-origins` 支持精确来源或通配模式；生产通过 `CORS_ORIGINS` 配置精确域名。
- **参数校验**：DTO 使用 Jakarta Validation 注解，错误统一返回 400 与中文提示。

## 5. 关键业务设计

### 5.1 金额与时间

- 金额统一 `BigDecimal`，保留 2 位小数、`HALF_UP` 舍入；数据库使用 `numeric` 类型。
- 业务时区为 `Asia/Shanghai`；Java 侧统一通过 `TimeUtils.now()/today()` 获取时间；Jackson 不序列化为时间戳。
- 公共字段（创建/更新时间、创建人/更新人）由 MyBatis-Plus `MetaObjectHandler` 自动填充，逻辑删除字段为 `deleted`。

### 5.2 收银与订单

- 下单时按服务项目标准价/会员价、会员等级折扣、优惠券、积分抵扣与手动优惠计算应收；订单支持挂单（`hold=true`，需 `/release` 释放后才能支付）。
- 支付支持多种渠道组合（现金、微信、支付宝、银行卡、储值余额、次卡/套餐卡等）；每次支付携带 `idempotentKey`，重复请求返回首次结果并标记 `duplicated=true`。
- 储值卡余额扣减在数据库行锁内校验余额，并发支付不会透支为负；次卡按次数扣减。
- 支付成功后按提成规则生成提成记录，并更新客户消费统计、会员卡余额/次数、流水。

### 5.3 提成与退款

- 提成规则匹配维度：`ALL`、`CATEGORY`、`SERVICE`/`GOODS`、员工专属；优先级：员工专属 +4、项目 +2、分类 +1、ALL；同分取 `priority` 小者，再取 id 大者。
- 提成类型支持 `PERCENT`（按比例）、`FIXED`（固定金额）、`TIERED`（阶梯）。
- 退款必须经过审批（`refund:audit`）才生效；审批通过后按原支付渠道/金额生成退款分摊 `pay_refund_leg`：
  - 储值余额部分按比例退回余额卡；
  - 次卡/套餐卡订单仅支持整笔退款（恢复次数）；
  - 订单状态更新为 `PARTIAL_REFUNDED` 或 `REFUNDED`。
- 退款同步冲回提成：写入 `fin_commission_adjust`（`adjustType=REFUND_REVERSAL`，金额为负数），不新建结算单；已结算部分由结算流程处理。
- 退款申请携带 `idempotentKey` 保证幂等。

### 5.4 预约并发冲突

- 数据库层使用 PostgreSQL 排他约束防止同一员工时间重叠（`ex_app_appointment_employee_no_overlap`），Service 层也会预先检查；并发请求时捕获约束冲突/冲突检测结果并返回 409。
- 集成测试验证：同一员工同一时段两线程并发预约，仅 1 个成功，另 1 个返回 409。

### 5.5 定时任务

`ScheduledJobs` 受 `glowdesk.scheduler.enabled` 控制，遍历所有启用租户并在 `TenantContext.runAsTenant(tenantId, ...)` 中执行：

- 每日 00:15：生成回访任务（生日关怀、沉睡唤醒、卡到期提醒）、过期会员卡处理、刷新昨日经营日汇总。
- 每日 23:50：刷新当日经营日汇总（营收、订单数、新客数、充值、退款、余额消费、成本、提成、毛利等）。

单个租户失败只记录日志，不影响其他租户。

### 5.6 AI 智能分析

- 规则引擎（客户洞察、流失风险、经营诊断）完全本地计算，不依赖外部大模型 Key。
- LLM 增强能力需在 AI 配置中开启并从环境变量读取 API Key（默认 `GLOWDESK_AI_API_KEY`）；未配置时不会报错，调用日志记录为 `SKIPPED`。
- 每次调用记录至调用日志便于审计与成本观察。

## 6. 前端架构

- `src/api/http.ts`：Axios 实例，`baseURL=/api`；自动携带 `Authorization` 与 `X-Store-Id`；统一解包 `{code,message,data}`；401 时使用 refresh token 自动刷新并重试一次，失败跳转登录页。
- `src/stores/auth.ts`（Pinia）：保存登录态、用户、权限、门店列表与当前门店；菜单动态生成路由。
- `src/router/index.ts`：`createWebHistory` 路由 + 全局守卫（未登录跳转登录页，按权限过滤页面）；平台端与租户端两套布局。
- `src/layouts/AppLayout.vue`：侧边菜单、顶部门店切换、用户信息与退出。
- `src/views/**`：30 个页面组件，对应全部租户端与平台端菜单；仪表盘与报表图表使用 `ChartBox`（ECharts 封装）。
- `src/utils/format.ts`：金额、日期、状态字典等格式化工具；`src/styles/index.scss` 提供统一页面样式类。
- 构建：Vite 6，`npm run build` 输出 `frontend/dist`；开发代理 `/api`、`/uploads`、`/actuator` 到后端 8080。

## 7. 数据库与迁移

- Flyway 迁移脚本位于 `backend/src/main/resources/db/migration`：
  - `V1__init_schema.sql`：全部租户业务表、平台表、索引、约束与排他约束；
  - `V2__init_base_data.sql`：平台管理员、平台菜单、租户端菜单与按钮权限、套餐、默认角色等；
  - `V3__platform_permissions.sql`：平台端权限数据。
- 所有租户业务表包含 `tenant_id` 并建立组合索引；核心业务表包含唯一约束（如租户内客户手机号、订单号、幂等键）保证数据一致性。
- 启动时自动执行迁移（`spring.flyway.enabled=true`，`validate-on-migrate=true`）。

## 8. 设计约定与边界

- 凭据不落库、不进仓库：敏感配置仅存在本地/部署环境变量或 git-ignored 配置文件。
- API 响应始终为 HTTP 状态码 + 业务 `code` 双重语义（如 400/403/404/409）；前端以 HTTP 状态与 `code` 共同判断。
- 金额计算与退款/提成等财务逻辑集中在 Service 层，Controller 不包含业务规则。
- 不做跨租户数据聚合的租户端接口；平台端统计通过平台专用 Service 以受控方式查询。
