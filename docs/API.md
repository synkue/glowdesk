# API 概览

## 1. 通用约定

- **基础地址**：本地 `http://localhost:8080`，经前端 Vite/Nginx 代理时为 `/api`。
- **数据格式**：请求与响应均为 `application/json; charset=UTF-8`（文件上传为 `multipart/form-data`）。
- **统一响应**：

```json
{ "code": 0, "message": "ok", "data": {} }
```

  - `code = 0` 表示成功；失败时 HTTP 状态码与 `code` 对应：`400` 参数/业务错误、`401` 未登录或令牌失效、`403` 无权限、`404` 资源不存在、`409` 冲突（预约重叠、唯一约束等）、`429` 限流、`413` 文件过大。
  - 分页数据结构：`{ "records": [], "total": 0, "current": 1, "size": 10, "pages": 0 }`。
- **认证头**：`Authorization: Bearer <accessToken>`（登录/刷新/公开接口/健康检查除外）。
- **门店上下文**：`X-Store-Id: <门店ID>`；拥有 `ALL` 数据范围的角色未传时取默认门店，非 `ALL` 角色仅能使用已绑定门店。
- **幂等键**：下单支付（`idempotentKey`）、退款申请（`idempotentKey`）、会员充值（`idempotentKey`）重复提交返回首次结果并附加 `duplicated=true`。
- **接口文档**：本地默认开启 Swagger UI（`/swagger-ui.html`，OpenAPI JSON `/v3/api-docs`）；生产可通过 `SWAGGER_ENABLED` 关闭。
- **健康检查**：`GET /actuator/health`（公开）；`GET /actuator/info`。

## 2. 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/login` | 账号密码登录，返回 `accessToken`、`refreshToken`、`expiresIn`、`user`、`permissions`、`features`、`menus`、`stores`、`defaultStoreId`、`dataScope` |
| POST | `/api/auth/refresh` | 使用 `refreshToken` 换取新令牌对 |
| POST | `/api/auth/logout` | 登出（access token 加入黑名单、删除 refresh token） |
| GET | `/api/auth/me` | 当前用户信息、权限、菜单与门店 |
| PUT | `/api/auth/profile` | 修改昵称、头像等个人资料 |
| PUT | `/api/auth/password` | 修改密码 |

## 3. 公开接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/public/tenant-register` | 租户自助注册（状态 PENDING，等平台审核；受频率限制） |
| GET | `/api/public/health` | 公共健康探针 |
| GET | `/actuator/health` | 服务健康检查 |

## 4. 平台管理端（需平台权限码，租户账号不可访问）

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/dashboard` | `platform:dashboard:view` | 平台概览统计 |
| GET | `/api/platform/tenants` | `platform:tenant:list` | 租户分页列表 |
| GET | `/api/platform/tenants/{id}` | `platform:tenant:list` | 租户详情 |
| GET | `/api/platform/tenants/{id}/subscriptions` | `platform:tenant:list` | 租户订阅记录 |
| POST | `/api/platform/tenants` | `platform:tenant:edit` | 创建租户（直接 ACTIVE 并初始化默认数据） |
| PUT | `/api/platform/tenants/{id}` | `platform:tenant:edit` | 修改租户信息 |
| POST | `/api/platform/tenants/{id}/approve` | `platform:tenant:edit` | 审核待审核租户（通过/拒绝） |
| POST | `/api/platform/tenants/{id}/status` | `platform:tenant:edit` | 启用/禁用租户 |
| POST | `/api/platform/tenants/{id}/renew` | `platform:tenant:edit` | 续费/升级套餐 |
| GET | `/api/platform/plans` | `platform:plan:list` | 套餐列表 |
| POST/PUT/DELETE | `/api/platform/plans[/{id}]` | `platform:plan:edit` | 套餐维护 |
| GET | `/api/platform/logs/login` | `platform:log:list` | 平台登录日志 |
| GET | `/api/platform/logs/oper` | `platform:log:list` | 平台操作日志 |

## 5. 租户端接口

> 以下接口均需租户登录令牌，并校验对应权限码（`ADMIN` 拥有全部租户权限）。具体请求/响应字段以 Swagger 文档与 DTO 校验为准。

### 5.1 门店与服务（`store` / `service`）

- `/api/stores`：`GET` 列表、`GET /options` 门店选项、`GET /{id}` 详情、`POST` 新增、`PUT /{id}` 编辑、`DELETE /{id}` 删除（`store:list` / `store:edit`）。
- `/api/services`：`GET` 分页、`GET /options` 项目选项、`GET /{id}` 详情、`POST` 新增、`PUT /{id}` 编辑、`DELETE /{id}` 删除、`PUT /{id}/store-prices` 门店差价；分类 `/api/services/categories` 支持 `GET/POST/PUT/DELETE`（`service:list` / `service:edit`）。

### 5.2 员工与排班（`employee` / `schedule`）

- `/api/employees`：`GET` 分页、`GET /options` 选项、`GET /{id}` 详情、`POST` 新增、`PUT /{id}` 编辑、`DELETE /{id}` 删除、`PUT /{id}/services` 保存技能（`employee:list` / `employee:edit`）。
- `/api/schedules`：`GET` 排班查询、`POST` 新增排班、`POST /batch` 批量排班、`DELETE /{id}` 删除；`/leaves` 请假列表/申请/审批（`POST /leaves/{id}/approve`）；`/attendance` 考勤查询/登记；`/shift-changes` 调班申请/审批（`POST /shift-changes/{id}/approve`）。

### 5.3 客户与回访（`crm`）

- `/api/crm/customers`：`GET` 分页（`keyword` 匹配姓名/手机号）、`GET /options` 客户选择、`GET /{id}` 详情（含会员卡、消费统计等）、`POST` 新增、`PUT /{id}` 编辑、`DELETE /{id}` 删除（`crm:customer:list/add/view/edit/delete`）。
- `/api/crm/tags`：`GET/POST/DELETE /{id}` 客户标签（`crm:customer:edit`）。
- `/api/crm/follow-ups`：`GET` 回访记录分页；`POST /api/crm/customers/{id}/follow-ups` 新增跟进（`crm:followup:list/add`）。
- `/api/crm/visit-tasks`：`GET` 回访任务列表、`POST /{id}/complete` 完成、`POST /{id}/cancel` 取消、`POST /generate` 手动生成回访任务（生日/沉睡/卡到期）。

### 5.4 预约（`appointment`）

- `/api/appointments`：`GET` 分页、`GET /calendar` 日历视图、`GET /{id}` 详情、`POST` 新建预约、`PUT /{id}` 改约、`POST /{id}/status` 状态流转（`appointment:list/add/edit/status`）。
- 同一员工同一时段重叠预约返回 `409`（数据库排他约束 + 业务校验双重保护）。

### 5.5 会员与营销（`member` / `marketing`）

- `/api/member/levels`：`GET/POST/PUT /{id}/DELETE /{id}` 会员等级（`member:list` / `member:level`）。
- `/api/member/cards`：`GET` 分页、`GET /{id}` 详情（含卡项与流水）、`GET /api/member/customers/{customerId}/cards` 客户卡列表、`POST` 开卡（`STORED_VALUE` 储值卡 / `TIMES` 次卡 / `PACKAGE` 套餐卡）、`POST /{id}/recharge` 充值、`POST /{id}/refund` 退卡、`PUT /{id}/adjust` 调整余额/次数。
- `/api/member/transactions`：会员卡流水；`/api/member/points`：积分流水；`POST /api/member/customers/{customerId}/points` 调整积分。
- `/api/marketing/coupons`：优惠券模板 `GET/POST/PUT/DELETE`、`POST /{id}/issue` 发券、`GET /coupons/users` 用户券、`GET /coupons/available` 可用券。
- `/api/marketing/activities`：营销活动 `GET/POST/PUT/DELETE`、`GET /activities/records` 活动记录。

### 5.6 收银、订单与退款（`order` / `payment`）

- `/api/orders`：`GET` 分页、`GET /{id}` 详情（订单、项目、支付、退款、提成）、`POST` 开单（支持挂单 `hold=true`）、`POST /{id}/pay` 支付（多渠道分摊 + 幂等键）、`POST /{id}/release` 释放挂单、`POST /{id}/cancel` 取消。
- `/api/refunds`：`GET` 分页、`GET /{id}` 详情、`POST /apply?orderId=` 申请退款（全额/部分、幂等键）、`POST /{id}/audit` 审核（`approve=true/false`，需 `refund:audit`）。
- 退款审核通过后更新订单状态（`PARTIAL_REFUNDED` / `REFUNDED`）、生成原路退款分摊并自动冲回提成。

### 5.7 财务与提成（`finance`）

- `/api/finance/commission-rules`：`GET` 分页、`POST` 新增、`PUT /{id}` 编辑、`DELETE /{id}` 删除（`commission:view` / `commission:rule`）。
- `/api/finance/commissions`：提成明细分页；`GET /performance` 员工业绩汇总；`POST /commissions/adjust` 提成调整（`commission:rule`）；`GET /adjusts` 调整记录。
- `/api/finance/settlements`：`GET` 结算单分页、`GET /{id}` 明细、`POST /generate` 生成月度结算、`POST /{id}/approve` 审核、`POST /{id}/pay` 发放（`commission:settle` / `commission:approve`）。
- `/api/finance/statements`：`GET` 门店结算单分页、`POST /generate` 生成（`finance:settle`）。

### 5.8 报表与驾驶舱（`report`）

- `GET /api/reports/dashboard`：经营驾驶舱核心指标与图表数据（`dashboard:view`）。
- `GET /api/reports/finance`：财务经营报表（`finance:view`）。
- `GET /api/reports/daily`：经营日汇总分页（`finance:view`）。
- `POST /api/reports/refresh?date=&storeId=`：手动刷新日汇总（`finance:settle`）。

### 5.9 库存（`inventory`）

- `/api/inventory/categories`：商品分类 `GET/POST/PUT/DELETE`。
- `/api/inventory/suppliers`：供应商 `GET` 分页、`GET /options`、`POST/PUT/DELETE`。
- `/api/inventory/products`：商品 `GET` 分页、`GET /options`、`POST/PUT/DELETE`。
- `/api/inventory/stocks`：库存查询；`POST /stocks/adjust` 库存调整；`GET /stock-records` 库存流水。
- `/api/inventory/purchases`：采购单 `GET` 分页、`POST` 新增、`POST /{id}/confirm` 确认入库。

### 5.10 AI 智能分析（`ai`）

- `GET /api/ai/overview`：AI 概览（调用统计、洞察摘要等）。
- `GET/PUT /api/ai/config`：AI 模型配置（`enabled`、模型、Base URL、环境变量名等；密钥从环境变量读取，不落库明文）。
- `POST/GET /api/ai/customers/{customerId}/insight`：生成/查询客户洞察。
- `GET /api/ai/churn-customers`：流失风险客户列表。
- `GET /api/ai/diagnosis`：经营诊断建议。
- `GET /api/ai/call-logs`：AI 调用日志（规则引擎/LLM/跳过状态）。

### 5.11 系统管理（`system`）

- 用户：`GET /api/system/users` 分页、`GET /users/options`、`POST /users`、`PUT /users/{id}`、`PUT /users/{id}/password`、`DELETE /users/{id}`（`system:user:list/edit`）。
- 角色：`GET /api/system/roles`、`GET /roles/options`、`POST /roles`、`PUT /roles/{id}`、`DELETE /roles/{id}`（`system:role:list/edit`）。
- 菜单：`GET /api/system/menus/tree`、`POST /menus`、`PUT /menus/{id}`、`DELETE /menus/{id}`。
- 部门/岗位：`/api/system/depts`、`/posts`（含 `/posts/options`）维护。
- 字典：`GET /dicts/all`、`/dicts/types`、`/dicts/data` 及对应 `POST/PUT/DELETE`。
- 参数：`GET/POST /api/system/configs`、`DELETE /configs/{id}`。
- 日志：`GET /api/system/logs/login`、`GET /api/system/logs/oper`。
- 文件：`GET /api/system/files`、`POST /api/system/files/upload`（multipart `file`、`bizType`）、`DELETE /files/{id}`；上传文件通过 `GET /uploads/**` 访问。
- 通知：`GET /api/system/notifications`、`POST /notifications/{id}/read`、`POST /notifications/read-all`。

## 6. 典型调用示例

```bash
# 登录演示租户
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_admin","password":"Glow@123456"}'

# 查询客户列表（携带令牌与门店）
curl -s "http://localhost:8080/api/crm/customers?keyword=138&page=1&size=10" \
  -H "Authorization: Bearer <accessToken>" \
  -H "X-Store-Id: <storeId>"

# 收银下单（服务项目）
curl -s -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <accessToken>" \
  -H "X-Store-Id: <storeId>" \
  -d '{"customerId":1,"storeId":1,"items":[{"itemType":"SERVICE","itemId":1,"quantity":1,"staffs":[{"employeeId":1,"shareRatio":1}]}]}'

# 支付订单（幂等键）
curl -s -X POST http://localhost:8080/api/orders/<orderId>/pay \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <accessToken>" \
  -H "X-Store-Id: <storeId>" \
  -d '{"idempotentKey":"pay-0001","parts":[{"channel":"CASH","amount":298}]}'
```

## 7. 权限码速查

- 平台：`platform:dashboard:view`、`platform:tenant:list/edit`、`platform:plan:list/edit`、`platform:log:list`。
- 租户：`dashboard:view`、`crm:customer:*`、`crm:followup:*`、`appointment:*`、`schedule:*`、`store:*`、`service:*`、`employee:*`、`member:*`、`marketing:*`、`order:*`、`refund:list/apply/audit`、`commission:view/rule/settle/approve`、`finance:view/settle/export`、`inventory:list/edit/purchase/adjust`、`ai:view/analyze`、`system:user:*`、`system:role:*`、`system:menu:*`、`system:dept:*`、`system:dict:*`、`system:log:*`、`system:file:*`。
