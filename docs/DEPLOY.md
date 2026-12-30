# 部署与运维

## 1. 部署方式

两种方式任选其一：

- **Docker Compose（推荐）**：`deploy/docker-compose.yml` 一键启动 PostgreSQL 17、Redis 7、后端与 Nginx 前端。
- **手工部署**：自备 PostgreSQL/Redis/Nginx，后端 `java -jar` 运行，前端 `npm run build` 后由 Nginx 托管 `dist` 并反向代理 `/api`、`/uploads`。

## 2. Docker Compose 部署

### 2.1 前置

- Docker 24+ 与 Docker Compose v2
- 服务器开放 80/443（或自定义 `HTTP_PORT`）

### 2.2 配置环境变量

```bash
cd deploy
cp .env.example .env
```

编辑 `deploy/.env`（已被 `.gitignore` 忽略，禁止提交）：

| 变量 | 必填 | 说明 |
| --- | --- | --- |
| `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` | 是 | PostgreSQL 库名、账号、密码 |
| `REDIS_PASSWORD` / `REDIS_DB` | 是 | Redis 密码（容器启用 `requirepass`） |
| `JWT_SECRET` | 是 | JWT 签名密钥，至少 32 字节随机字符串（如 `openssl rand -base64 48`） |
| `JWT_ACCESS_MINUTES` / `JWT_REFRESH_DAYS` | 否 | 令牌有效期，默认 120 分钟 / 7 天 |
| `CORS_ORIGINS` | 是 | 允许跨域来源，填对外访问的精确域名，如 `https://glowdesk.example.com` |
| `HTTP_PORT` | 否 | 前端 Nginx 映射端口，默认 80 |
| `GLOWDESK_AI_API_KEY` | 否 | AI 大模型 API Key；不填时 AI 规则引擎仍可用 |
| `SWAGGER_ENABLED` | 否 | 是否暴露 Swagger UI，生产默认 `false` |

### 2.3 启动与更新

```bash
cd deploy
docker compose up -d --build      # 首次构建并启动
docker compose ps                 # 查看容器与健康状态
docker compose logs -f backend    # 查看后端日志
docker compose up -d --build backend frontend   # 发布新版本（数据库迁移随启动自动执行）
docker compose down               # 停止（数据卷保留）
```

- 首次启动后端会自动执行 Flyway 迁移（V1 建表、V2 基础数据、V3 平台权限），并创建平台管理员 `platform_admin / Admin@123456`。
- **上线后请立即登录修改 `platform_admin` 密码**；生产环境 `glowdesk.demo.enabled` 默认关闭，不会生成演示租户。
- 数据持久化：`pgdata`（数据库）、`redisdata`（Redis AOF）、`uploads`（上传文件）。

### 2.4 验证部署

```bash
curl -fsS http://localhost/actuator/health          # 期望 {"status":"UP",...}
curl -s -X POST http://localhost/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"platform_admin","password":"Admin@123456"}'
```

返回 `code=0` 且包含 `accessToken` 即部署成功；浏览器访问 `http://<服务器地址>/` 进入登录页。

## 3. 手工部署（不使用 Docker）

### 3.1 数据库与 Redis

准备 PostgreSQL 17 数据库 `glowdesk`（建议独立账号 + 强密码）与 Redis 7（建议启用密码、仅内网访问）。

### 3.2 后端

```bash
cd backend
mvn -DskipTests package            # 产出 target/glowdesk-backend.jar
```

在运行目录准备环境变量（或 `application-prod.yml`，参考 `src/main/resources/application-prod.yml.example`）：

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_HOST=127.0.0.1 DB_PORT=5432 DB_NAME=glowdesk DB_USERNAME=glowdesk DB_PASSWORD='...'
export REDIS_HOST=127.0.0.1 REDIS_PORT=6379 REDIS_PASSWORD='...'
export JWT_SECRET='<至少 32 字节随机字符串>'
export UPLOAD_DIR=/data/glowdesk/uploads
export CORS_ORIGINS=https://glowdesk.example.com
export SWAGGER_ENABLED=false
export GLOWDESK_AI_API_KEY=''      # 可选
java -Dfile.encoding=UTF-8 -Xms256m -Xmx512m -jar target/glowdesk-backend.jar
```

建议使用 systemd/supervisor 托管进程并配置日志轮转。若由 Nginx 终止 TLS，保持 `server.forward-headers-strategy=framework`（可由 `SERVER_FORWARD_HEADERS_STRATEGY=framework` 设置）。

### 3.3 前端

```bash
cd frontend
npm ci
npm run build                      # 产出 frontend/dist
```

将 `frontend/dist` 复制到 Nginx 静态目录，并使用 `deploy/nginx/default.conf`（将 `proxy_pass http://backend:8080;` 改为实际后端地址如 `http://127.0.0.1:8080;`）：

- SPA 路由回退 `try_files $uri $uri/ /index.html;`
- 代理 `/api/`、`/uploads/`、`/actuator/health` 到后端
- `client_max_body_size 10m;`（与后端上传限制一致）
- `/assets/` 长缓存，`index.html` 不缓存

### 3.4 HTTPS

建议在 Nginx 前或 Nginx 上配置 TLS 证书（如 Certbot），并将 `CORS_ORIGINS` 更新为 `https://` 域名来源；HTTP 80 跳转 HTTPS。

## 4. 运维要点

### 4.1 日志与监控

- 应用日志输出到标准输出（容器由 Docker 收集，手工部署建议重定向到文件并轮转）。
- 健康检查：`GET /actuator/health`（已纳入 Compose healthcheck）。
- 业务审计：平台端与租户端均在「日志管理」中提供登录日志与操作日志。

### 4.2 定时任务

- 由 `glowdesk.scheduler.enabled` 控制（默认开启），按 `Asia/Shanghai` 时区执行：
  - 每日 00:15：生成回访任务、处理过期会员卡、刷新昨日经营日汇总；
  - 每日 23:50：刷新当日经营日汇总。
- 多实例部署时每个实例都会触发定时任务，建议定时任务只保留单实例运行（或通过配置在其他实例关闭 `glowdesk.scheduler.enabled=false`）。
- 需要补数据时可由管理员调用 `POST /api/reports/refresh?date=YYYY-MM-DD` 手动刷新指定日期日汇总。

### 4.3 备份与恢复

- PostgreSQL：定期 `pg_dump -Fc` 备份，保留异地副本，并定期演练恢复。
- 上传目录 `uploads`（Docker 卷或 `UPLOAD_DIR`）：与数据库备份同频备份。
- Redis：主要存令牌、黑名单、限流计数与认证上下文缓存，丢失后用户重新登录即可，不影响业务数据。

### 4.4 升级

1. 备份数据库与上传目录。
2. 拉取新代码并构建发布（`docker compose up -d --build` 或重新打包替换 jar）。
3. 后端启动时 Flyway 自动校验并执行新增迁移（`validate-on-migrate=true`，迁移文件不可修改已发布版本）。
4. 观察 `/actuator/health` 与日志；前端为 SPA 静态资源，刷新即可生效（`index.html` 不缓存）。

### 4.5 回滚

- 应用回滚：切回上一版本镜像/jar；如新版本包含不兼容的数据库迁移，需使用升级前备份恢复数据库后再回滚应用。

## 5. 上线安全检查清单

- [ ] 已修改 `platform_admin` 默认密码，且不存在演示账号（`glowdesk.demo.enabled=false`）
- [ ] `JWT_SECRET` 为随机强密钥且未提交到仓库
- [ ] 数据库、Redis 未直接暴露公网，使用强密码
- [ ] `CORS_ORIGINS` 仅包含正式访问域名，不含通配
- [ ] `SWAGGER_ENABLED=false`
- [ ] 已配置 HTTPS 与证书自动续期
- [ ] 已配置数据库与上传目录定时备份
- [ ] 防火墙仅开放 80/443（或自定义 HTTP_PORT），8080 不对外暴露
