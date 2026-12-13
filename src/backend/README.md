# FastAPI 后端

`app/main.py` 装配 FastAPI，默认 API 前缀为 `/api/v1`。Android App 和 Web 管理端共用业务接口。运行与部署步骤见[项目部署说明](../../README.md)。

| 目录或文件 | 职责 |
| --- | --- |
| `app/routers/` | 用户、赛事、导师、社团、公告、经验、组队、简历与管理端接口 |
| `app/deps.py` | 解析访问令牌，区分游客、邮箱认证用户和管理员权限 |
| `app/services/` | 会话、业务规则、组队事务和种子导入 |
| `app/models/`、`app/schemas/` | SQLAlchemy 持久化模型和 API 请求、响应结构 |
| `migrations/` | Alembic 数据库迁移 |
| `Dockerfile`、`docker-compose.yml` | API 镜像、数据库依赖、端口映射和就绪检查 |
| `app/scripts/` | 导入仓库种子、签发管理员令牌 |
| `data_pipeline/` | 赛事公告的定时同步、导师数据的单独采集 |
| `tests/` | API 业务及采集兼容性测试 |

## 身份与权限

`POST /auth/guest` 创建或复用游客设备会话。邮箱验证码通过 Supabase 验证，`POST /auth/exchange` 校验通过后签发本项目的访问令牌和刷新令牌。创建队伍、发布招募、查看招募或简历详情、申请和接受入队会检查邮箱认证。旧会话仍可按所属权限执行部分撤回、退出和删除操作。

管理员角色由后端验证。开发登录使用 `ADMIN_EMAILS` 和 `DEV_LOGIN_SECRET`。线上通过 `python -m app.scripts.mint_admin_token <邮箱>` 发放访问令牌。生产环境的 `DEV_LOGIN_SECRET` 留空。

## 数据与可见性

PostgreSQL 存储业务记录、用户与外部身份映射、学院选项及采集状态。Redis 参与就绪检查。API 公开赛事只返回已发布记录，组织也按发布状态对学生端展示。赛事 Worker 写入同一个 PostgreSQL，管理端可审核和修正。导师种子通过 `python -m app.scripts.import_seed` 导入。更改业务表结构后，使用 Alembic 更新数据库。

## 容器运行

从仓库根目录执行 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --build --wait`。Compose 等待 PostgreSQL 和 Redis 就绪，API 容器启动时运行 `alembic upgrade head`，迁移成功后启动 Uvicorn。API 就绪检查会核对 PostgreSQL 和 Redis。

Compose 中 API 通过 `postgres:5432` 和 `redis:6379` 连接依赖，使用 `.env` 里的 `POSTGRES_DB`、`POSTGRES_USER` 和 `POSTGRES_PASSWORD`。宿主机映射由 `API_BIND_ADDRESS` 和 `API_PORT` 控制，默认 `127.0.0.1:8000`。Android 模拟器、Vite 和宿主机上的 HTTPS 隧道可以沿用原有地址。

更改后端代码后重新运行带 `--build` 的启动命令。更改 `.env` 后重新运行 `up -d --wait` 以应用新的容器环境变量。首次启动会建立表结构，需要演示数据时可在 API 容器里执行种子导入。

| 用途 | `.env` 配置 |
| --- | --- |
| 本地开发登录 | `JWT_SECRET`、`ADMIN_EMAILS`、`DEV_LOGIN_SECRET` |
| 局域网真机联调 | `API_BIND_ADDRESS` 设为电脑的局域网地址。端口变化时同步更新客户端或代理地址 |
| 公网 HTTPS 或同宿主机隧道 | `API_BIND_ADDRESS` 可保留 `127.0.0.1`，由代理接收公网流量。公网部署将 `DEV_LOGIN_SECRET` 留空 |
| 邮箱验证码 | `SUPABASE_URL` 和 `SUPABASE_PUBLISHABLE_KEY` 使用与 APK 相同的 Supabase 项目 |

从 [`.env.example`](.env.example) 创建本地 `.env`。公网入口和客户端的配置步骤见[服务器部署](../../README.md#服务器部署)和[发布体验 APK](../../README.md#发布体验-apk)。

## 使用宿主机 Python 调试

宿主机开发使用 Python 3.14，可用 Uvicorn 热重载。若已启动 API 容器，先在仓库根目录执行 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml stop api`。在根目录创建虚拟环境并仅启动两个依赖容器。

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --wait postgres redis
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m alembic upgrade head
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
```

宿主机 Python 使用 `.env` 中的 `DATABASE_URL` 和 `REDIS_URL`，默认分别连接 `127.0.0.1:55432` 和 `localhost:6379`。macOS/Linux 使用 `python3.14` 和虚拟环境的 `bin/python`。

## 验证入口

- 本地打开 [Swagger](http://127.0.0.1:8000/docs) 查看当前请求和响应结构，或请求 [就绪接口](http://127.0.0.1:8000/api/v1/health/ready) 检查 PostgreSQL 与 Redis。
- 从后端目录执行 `python -m alembic heads` 查看迁移分支。测试前为 `TEST_DATABASE_URL` 建立独立测试库，再执行 `python -m pytest`。
- 接口和业务约束见 [API 契约](API_CONTRACT.md)，采集与排查见[数据管线说明](data_pipeline/README.md)。
