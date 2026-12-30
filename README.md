# GlowDesk 美业云管家

面向美容美发、美甲美睫、皮肤管理等美业门店的 SaaS 多租户经营管理系统。覆盖平台运营（租户/套餐/日志）、经营驾驶舱、客户与回访、预约排班、门店/服务/员工、会员卡与营销、收银开单与退款、员工业绩提成与结算、财务报表、库存、AI 智能分析、系统权限（用户/角色/菜单/部门/字典/日志/文件）等模块。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5、Spring Security + JWT（access/refresh）、MyBatis-Plus、PostgreSQL 17、Flyway、Redis、springdoc-openapi |
| 前端 | Vue 3、TypeScript、Vite 6、Vue Router 4、Pinia、Element Plus、ECharts、Axios |
| 部署 | Docker Compose（PostgreSQL + Redis + 后端 + Nginx 托管前端并反向代理） |

## 仓库结构

```
glowdesk/
├── backend/                         Spring Boot 后端（Maven，产物 target/glowdesk-backend.jar）
│   ├── src/main/java/com/glowdesk/
│   │   ├── config/                  Security、MyBatis-Plus、Web、OpenAPI、配置属性
│   │   ├── security/                JWT 签发与认证过滤器（建立租户/门店上下文）
│   │   ├── tenant/                  TenantContext 与 MyBatis-Plus 租户行级隔离处理器
│   │   ├── common/                  统一响应、异常、分页、限流、操作日志、定时任务
│   │   ├── demo/                    DemoDataSeeder（本地演示数据）
│   │   └── modules/                 auth、tenant(platform)、crm、appointment、schedule、service、
│   │                                employee、member、marketing、order、payment、finance、report、
│   │                                inventory、ai、system
│   ├── src/main/resources/
│   │   ├── application.yml          主配置（全部敏感项走环境变量）
│   │   ├── application-local.yml.example / application-prod.yml.example
│   │   └── db/migration/            Flyway 迁移（V1 建表、V2 基础数据、V3 平台权限）
│   └── src/test/java/com/glowdesk/  GlowDeskIntegrationTest 集成测试
├── frontend/                        Vue 3 前端（Vite 构建产物 frontend/dist）
│   └── src/{api,stores,router,layouts,views,components,utils,styles}
├── deploy/                          docker-compose、Dockerfile、nginx 配置
├── docs/                            架构、多租户与权限、API、部署文档
├── scripts/                         本地辅助脚本（scripts/.local/ 不提交）
└── .env.example                     环境变量示例（占位值）
```

## 快速开始（本地开发）

### 1. 准备依赖

- JDK 17、Maven 3.9+
- Node.js 22 + npm 10
- PostgreSQL 17（默认库名 `glowdesk`，首次连接自动执行 Flyway 迁移）
- Redis 7

### 2. 后端配置与启动

```bash
cd backend
cp src/main/resources/application-local.yml.example application-local.yml
# 编辑 application-local.yml，填入本机 PostgreSQL/Redis 密码与 JWT 密钥；
# 需要演示数据时加入：
# glowdesk:
#   demo:
#     enabled: true
```

`application-local.yml` 已被 `.gitignore` 忽略，**禁止提交真实凭据**。启动：

```bash
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -Xmx512m -jar target/glowdesk-backend.jar
```

- 健康检查：`http://localhost:8080/actuator/health`（返回 `UP`）
- 接口文档（本地默认开启）：`http://localhost:8080/swagger-ui.html`
- 返回体统一为 `{ "code": 0, "message": "ok", "data": ... }`，`code != 0` 或 HTTP 非 2xx 表示失败。

### 3. 前端启动

```bash
cd frontend
npm install
npm run dev        # 默认 5173，端口被占用时可加 -- --port 5180
```

Vite 开发服务器将 `/api`、`/uploads`、`/actuator` 代理到 `http://localhost:8080`。生产构建：

```bash
npm run build      # 产出 frontend/dist
```

### 4. 演示账号

开启 `glowdesk.demo.enabled=true` 后，后端启动时若不存在 DEMO 租户会自动初始化一套演示数据（门店、服务、员工、客户、会员卡、订单、回访等）：

| 入口 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 平台管理端 | `platform_admin` | `Admin@123456` | 平台管理员（租户/套餐/平台日志） |
| 租户端（演示租户） | `demo_admin` | `Glow@123456` | 管理员，拥有全部租户菜单权限 |

> 演示密码仅用于本地体验与测试，生产环境请务必修改/禁用演示数据（`glowdesk.demo.enabled=false` 为默认值）。

## 测试与验证

后端集成测试基于真实 PostgreSQL + Redis（启动随机端口的 Spring Boot 上下文，关闭 demo 初始化与定时任务），覆盖：

1. 多租户数据隔离（B 租户列表不可见、详情 404）与 RBAC（收银员 403/200 边界）
2. 并发预约时间冲突（同员工同时段并发仅 1 个成功，另一个 409）
3. 会员充值幂等 + 并发余额支付不透支
4. 退款审核后自动冲回提成（负数 adjust，不新建结算单）
5. 定时任务底层逻辑（回访任务生成、过期卡处理、日汇总刷新）

```bash
cd backend
mvn test -Dtest=GlowDeskIntegrationTest
```

测试会连接 `backend/application-local.yml` 配置的本地数据库并创建独立测试租户（编码 `ITA*`/`ITB*`），不会修改 DEMO 租户数据。

## 配置说明

所有敏感配置只放在 `.env`（部署）或 `backend/application-local.yml`（本地，git-ignored），示例见 `.env.example`：

| 变量 | 说明 |
| --- | --- |
| `DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD` | PostgreSQL 连接 |
| `REDIS_HOST/REDIS_PORT/REDIS_PASSWORD/REDIS_DB` | Redis 连接 |
| `JWT_SECRET` | JWT 签名密钥（至少 32 字节随机字符串） |
| `JWT_ACCESS_MINUTES/JWT_REFRESH_DAYS` | access/refresh 有效期 |
| `SERVER_PORT` | 后端端口，默认 8080 |
| `CORS_ORIGINS` | 允许跨域来源，支持通配模式（默认 `http://localhost:*,http://127.0.0.1:*`）；生产建议填精确域名 |
| `UPLOAD_DIR` | 上传文件目录，默认 `./uploads` |
| `GLOWDESK_AI_API_KEY` | AI 大模型密钥（可选；未配置时规则引擎仍可用，LLM 调用记 SKIPPED 日志） |

## 部署

```bash
cd deploy
cp .env.example .env    # 填入数据库/Redis 密码、JWT 密钥、对外访问域名等
docker compose up -d --build
```

默认前端 Nginx 监听 80 端口，托管 `frontend/dist` 并将 `/api`、`/uploads`、`/actuator/health` 反向代理到后端容器。详见 [docs/DEPLOY.md](docs/DEPLOY.md)。

## 文档

- [架构设计](docs/ARCHITECTURE.md)
- [多租户与权限设计](docs/MULTI-TENANT.md)
- [API 概览](docs/API.md)
- [部署与运维](docs/DEPLOY.md)
