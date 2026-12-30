# 多租户与权限设计

## 1. 租户模型

- **平台（Platform）**：`sys_user.user_type = PLATFORM` 的账号（初始化账号 `platform_admin`），管理套餐、租户、订阅与平台日志。
- **租户（Tenant）**：`ten_tenant` 表中的一家美业商户，拥有独立编码、套餐、到期时间、门店上限、员工上限与功能集合 `features`。
- **租户用户**：`sys_user.user_type = TENANT`，归属唯一 `tenant_id`，通过角色关联权限菜单，通过 `sys_user_store` 绑定可访问门店。
- 租户开通方式：
  1. 平台管理员直接创建（`POST /api/platform/tenants`）：状态直接为 `ACTIVE`，同时初始化门店、角色、默认会员等级与管理员账号；
  2. 公开自助注册（`POST /api/public/tenant-register`）：状态为 `PENDING`，配置免费体验套餐，由平台审核通过后变为 `ACTIVE`（可拒绝为 `REJECTED`）。
- 租户状态：`PENDING` / `ACTIVE` / `REJECTED` / `DISABLED`；仅 `ACTIVE` 且套餐未到期可登录。平台可禁用/启用、续费/升级套餐。
- 平台表（`sys_menu`、`sys_role_menu`、`sys_user_role`、`sys_user_post`、`sys_dict_*`、`sys_login_log`、`sys_oper_log`、`ten_plan`、`ten_tenant`、`ten_subscription`、`flyway_schema_history`）不做租户行隔离。

## 2. 隔离机制（多层防线）

### 2.1 认证层：租户身份来自令牌与数据库

- `JwtAuthenticationFilter` 校验 JWT 签名、类型、Redis 黑名单，并从认证上下文缓存/数据库加载用户的 `tenantId`。
- 若令牌声明的 `tenantId` 与数据库不一致，直接判定认证失败。
- **任何前端传入的 `tenantId` 参数一律不信任**，业务代码只从 `TenantContext` 取当前租户。

### 2.2 数据层：MyBatis-Plus 行级隔离

`TenantLineHandlerImpl` 在 `TenantContext.isTenantScoped()` 为真（非平台管理员且已识别租户）时：

- `SELECT / UPDATE / DELETE` 自动追加 `tenant_id = <当前租户>`；
- `INSERT` 自动写入 `tenant_id`；
- 平台表通过 `ignoreTable` 放行。

平台管理员（`platformAdmin=true`）与定时任务/演示数据初始化等内部场景不启用自动拼接，由业务代码以 `TenantContext.runAsTenant(tenantId, ...)` 显式切换租户后执行。

### 2.3 服务层：归属校验

- 单条查询/更新（如客户详情、订单详情、退款审核、会员卡操作）在 Service 中显式校验记录所属租户与门店，跨租户访问返回 404/403，不泄露存在性。
- 跨租户引用（如订单引用其他租户的客户/服务/员工、预约引用客户/员工）在创建时校验归属。
- 集成测试 `multiTenantIsolationAndRbac` 验证：租户 B 查询租户 A 的客户列表为空，访问详情返回 404，订单列表为空。

### 2.4 缓存层

- Redis 中的认证上下文 key 包含用户 ID，登录/角色/租户变更时主动失效（`authContextService.evictTenant(...)` 等）。

## 3. 门店上下文与数据范围

- 当前门店来自请求头 `X-Store-Id`（前端登录后在 `auth` store 与本地存储中维护当前门店并自动附加）。
- `JwtAuthenticationFilter.resolveStoreId`：
  - 角色数据范围为 `ALL` 时：优先使用请求的 `X-Store-Id`，未传则取用户所属门店中的第一个；
  - 非 `ALL` 时：仅当请求门店在用户绑定的门店集合内才采用，否则默认取绑定门店中的第一个。
- 角色 `dataScope` 取值：
  - `ALL`：全部门店（如管理员、财务）；
  - `STORE`：本门店（门店经理、收银员）；
  - `OWN`：仅本人相关数据（美容师/技师，例如客户、回访与预约按归属员工过滤）。
- 多角色用户的数据范围按最宽角色合并（`AuthContextService`）。

## 4. RBAC 权限模型

- **用户 ↔ 角色**（`sys_user_role`）、**角色 ↔ 菜单/按钮**（`sys_role_menu`）、**角色**（`sys_role`，含 `role_code`、`data_scope`）。
- **菜单与权限码**（`sys_menu`）：`DIR/MENU/BUTTON`，`perms` 即权限码（如 `crm:customer:list`、`order:cashier`、`refund:audit`、`commission:settle`、`platform:tenant:edit`）。
- 登录后 `/api/auth/me` 返回 `permissions`（权限码集合）、`menus`（动态菜单树）、`stores`、`defaultStoreId`、`dataScope`、`features`。
- 后端所有敏感接口使用 `@PreAuthorize("hasAuthority('权限码')")`；平台接口额外要求 `ROLE_PLATFORM` 权限或平台权限码。

### 4.1 租户初始化角色

租户开通时自动创建 5 个角色：

| 角色编码 | 名称 | 数据范围 | 典型权限 |
| --- | --- | --- | --- |
| `ADMIN` | 管理员 | ALL | 租户全部菜单与按钮权限 |
| `MANAGER` | 门店经理 | STORE | 本门店客户/回访、预约排班、收银、会员、营销、库存、提成查看、财务查看、AI |
| `STAFF` | 美容师/技师 | OWN | 本人客户与预约、排班查看、收银开单、AI 分析 |
| `CASHIER` | 收银员 | STORE | 驾驶舱、客户查看/新增、预约查看、收银开单、订单查看、会员查看/充值、退款申请、库存查看 |
| `FINANCE` | 财务 | ALL | 订单查看、退款审核、提成查看/结算/审核、财务报表/结算/导出、库存查看 |

集成测试 `multiTenantIsolationAndRbac` 验证收银员边界：访问用户管理、新增服务、审核退款均返回 403；查询订单与驾驶舱返回 200。

### 4.2 平台角色

`platform_admin` 关联平台角色（`ROLE_PLATFORM`），拥有平台菜单权限：平台概览、租户管理、套餐管理、平台日志（登录日志/操作日志）。

## 5. 套餐功能与限额

- 套餐（`ten_plan`）定义月/年价格、最大门店数、最大员工数、功能列表 `features`、试用天数；租户创建/续费时快照到租户（`max_stores`、`max_employees`、`features`），并生成订阅记录 `ten_subscription`。
- 登录上下文返回 `features` 与到期时间；`TenantContext.hasFeature(feature)` 与 `TenantContext.getFeatures()` 已提供给业务做功能级开关（平台管理员默认拥有全部功能）。
- 套餐配额（门店数/员工数）与功能集合当前作为租户配置与展示数据保存；如需强制限制，可在门店/员工创建接口或功能入口处基于 `TenantContext` 与租户实体补充校验。

## 6. 敏感操作与审计

- `@OperLog` 注解记录模块、操作、操作人、租户、请求参数摘要、IP、结果与耗时到 `sys_oper_log`。
- 登录成功/失败（含失败原因、账号锁定）写入 `sys_login_log`；平台端与租户端日志查询均按各自范围隔离。
- 退款、审核、结算、提成调整、角色权限变更等关键动作均有操作日志。

## 7. 多租户开发约定

1. 新增租户业务表必须包含 `tenant_id`、`deleted`、审计字段，并在 Flyway 迁移中建立以 `tenant_id` 开头的索引；不要将新租户表加入 `IGNORED_TABLES`。
2. 定时任务、演示数据、跨租户平台统计必须通过 `TenantContext.runAsTenant(tenantId, ...)` 显式进入租户上下文。
3. 任何按 ID 读取/更新业务数据的 Service 方法都要校验归属（依赖租户拦截器 + 必要时显式校验），避免越权。
4. 新接口必须声明权限码并加入相应角色/菜单（或通过角色管理界面配置）。
5. 集成测试新增用例时使用平台 API 创建独立测试租户，不依赖 DEMO 数据，避免相互干扰。
