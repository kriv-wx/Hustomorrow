# Hustomorrow

Hustomorrow 是面向华中科技大学学生的校园机会与协作平台。Android App 提供赛事、导师、学生组织、组队和经验分享，Web 管理端用于内容维护与用户监测。

## 仓库结构

| 目录 | 内容 |
| --- | --- |
| [`src/`](src/README.md) | 源代码与实现说明。包含 Android 学生端、Web 管理端、FastAPI 后端和数据采集管线 |
| [`product/`](product/README.md) | 产品说明与 [PRD](product/PRD.md) |
| [`docs/`](docs/ARCHITECTURE.md) | 业务数据流和[团队联调约定](docs/DEVELOPER_GUIDE.md) |

## 网络层

```mermaid
flowchart LR
    App["Android App"] -->|HTTPS /api/v1| Gateway["HTTPS 入口"]
    Browser["浏览器 · Web 管理端"] -->|同源 HTTPS /api/v1| Gateway
    Gateway -->|静态文件| Web["Vite dist/"]
    Gateway -->|保留原 API 路径| API["FastAPI :8000"]
    App -->|发送和验证邮箱验证码| Supabase["Supabase Auth"]
    API -->|校验 Supabase access token| Supabase
    API --> Postgres[("PostgreSQL")]
    API --> Redis[("Redis · 就绪检查")]
    Worker["赛事/考试 Worker"] -->|抓取公开公告| Sites["赛事官网"]
    Worker -->|提取结构化字段| Model["配置的模型服务"]
    Worker -->|直接入库| Postgres
```

- **业务 API**。Android 使用 Retrofit/OkHttp，Web 使用相对路径请求 `/api/v1`。业务接口使用 FastAPI 签发的 Bearer token，管理员权限由后端检查。
- **邮箱认证**。App 与 Supabase 执行邮箱验证码流程，将 Supabase access token 交给 `POST /api/v1/auth/exchange`。FastAPI 核验已确认的邮箱后签发项目会话。业务数据存放在本项目的 PostgreSQL。
- **公告同步**。定时 Worker 将结构化结果写入 API 使用的 PostgreSQL，无需连接浏览器或调用管理端。导师走单独的抓取和导入流程。Redis 当前用于就绪检查。
- **开发与生产入口**。开发时 Vite 将同源 `/api` 转发到 FastAPI，Android 模拟器用 `10.0.2.2` 访问宿主机。部署时由反向代理提供 HTTPS、静态文件和同源 API，数据库端口仅供后端进程与内部容器使用。

## 本地部署

需要 Git、Python 3.14、Docker Compose v2、Node.js 24，以及 Android Studio、JDK 17 和 Android SDK 35。Android Studio 打开 `src/android-app`，使用仓库内 Gradle Wrapper。仅运行 API 和 Web 时可以跳过 Android 工具。

以下为 Windows PowerShell 命令。

### 1. 配置并启动 API

```powershell
git clone https://github.com/kriv-wx/Hustomorrow.git
Set-Location Hustomorrow

# 联调当前功能分支时运行
git switch feat/team-workspace-ui-v2

if (-not (Test-Path src/backend/.env)) {
    Copy-Item src/backend/.env.example src/backend/.env
}
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt
```

在 `src/backend/.env` 设置随机 `JWT_SECRET`。本地 Web 开发登录需设置 `ADMIN_EMAILS`（多个邮箱用英文逗号分隔）和 `DEV_LOGIN_SECRET`。如需测试真实邮箱验证码，在这里填入 `SUPABASE_URL` 和 `SUPABASE_PUBLISHABLE_KEY`，App 构建时也使用同一项目的公开配置。

运行 `py -3.14 -c "import secrets; print(secrets.token_urlsafe(32))"` 生成随机字符串。为两个密钥分别生成值。

```powershell
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --wait
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m alembic upgrade head
..\..\.venv\Scripts\python.exe -m app.scripts.import_seed
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
```

`import_seed` 可选，用来导入可演示的赛事、导师和组织。macOS/Linux 使用 `python3.14 -m venv .venv`、`./.venv/bin/python`（进入后端目录后为 `../../.venv/bin/python`）和 `cd`。数据库有历史数据时直接运行迁移。日常停用容器使用 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml stop` 保留卷。

- [Swagger](http://127.0.0.1:8000/docs)
- [API 存活检查](http://127.0.0.1:8000/api/v1/health)
- [PostgreSQL 和 Redis 就绪检查](http://127.0.0.1:8000/api/v1/health/ready)

### 2. 启动 Web 管理端

从仓库根目录另开终端。

```powershell
Set-Location src/admin-web
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

打开 [Web 管理端](http://127.0.0.1:5173)。选择「开发登录」并使用 `.env` 中配置的管理员邮箱和开发登录密钥。macOS/Linux 使用 `npm`。连接共享后端时，在启动 Vite 的终端设置 `HUSTOMORROW_API_PROXY` 为后端根地址，如 `http://192.168.1.20:8000`。

### 3. 构建 Android App

从仓库根目录另开终端。Android Studio 也可直接在模拟器上运行 `app`。

```powershell
Set-Location src/android-app
.\gradlew.bat :app:assembleDebug
```

APK 位于 `src/android-app/app/build/outputs/apk/debug/app-debug.apk`。

| 运行设备 | API 地址 |
| --- | --- |
| Android 官方模拟器 | 默认 `http://10.0.2.2:8000/api/v1/` |
| 与后端同局域网的真机 | 用 `-PapiBaseUrl=http://<电脑局域网IP>:8000/api/v1/`。FastAPI 绑定 `0.0.0.0`，防火墙在局域网放行 `8000` |
| 跨网段或生产 | 用 `-PapiBaseUrl=https://<部署域名>/api/v1/` |

要启用邮箱验证码，在构建命令同时传入 `-PsupabaseUrl=https://<项目ID>.supabase.co` 和 `-PsupabasePublishableKey=<公开密钥>`。本地可使用 HTTP 联调，公网连接使用 HTTPS。

## 服务器部署

以下示例按单机部署组织。FastAPI 跑在宿主机，PostgreSQL、Redis 和可选 Worker 走 Compose，反向代理在 HTTPS 域名下对外提供 Web 和 API。服务器运行账户、证书、反向代理、持久化目录和进程监管由部署方配置。

1. 配置 `src/backend/.env`。设置生产数据库密码及与之匹配的 `DATABASE_URL`，设置 `REDIS_URL`、随机 `JWT_SECRET` 和 Supabase 公开配置。`APP_ENV=production` 用于标识环境。`DEV_LOGIN_SECRET` 留空以关闭开发登录。密钥、真实环境文件、签名文件和数据库备份保存在仓库外或 Git 忽略目录。
2. 在仓库根目录执行 `python3.14 -m venv .venv` 和 `./.venv/bin/python -m pip install -r src/backend/requirements.txt`。运行 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --wait`，进入 `src/backend` 执行 `../../.venv/bin/python -m alembic upgrade head`。按部署需要选择导入种子或启动采集。
3. 由进程管理器以 `src/backend` 为工作目录启动 `../../.venv/bin/python -m uvicorn app.main:app --host 127.0.0.1 --port 8000`。在 `src/admin-web` 执行 `npm ci`、`npm run build`，将 `dist/` 复制到 Web 根目录。
4. 在 HTTPS 虚拟主机中提供静态站点并转发 `/api/v1/`。例如 Nginx 的下列片段放入已配置域名和 TLS 证书的 `server` 块。

```nginx
root /srv/hustomorrow/admin-web;
index index.html;

location /api/v1/ {
    proxy_pass http://127.0.0.1:8000;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
}

location / {
    try_files $uri $uri/ /index.html;
}
```

`proxy_pass` 在此保留 `/api/v1/…` 前缀。Web 构建包仍请求同源 `/api/v1`，不需要 Vite 开发服务器。服务端在可信终端运行 `python -m app.scripts.mint_admin_token <管理员邮箱>` 签发管理员令牌，管理端通过「访问令牌」登录。

5. 如需自动更新赛事，按照 [采集 Worker 部署](src/backend/data_pipeline/README.md#服务器部署)挂载模型密钥和数据库连接串。与数据库同一 Compose 网络的 Worker 使用 `postgres:5432`，宿主机上的 API 使用 `127.0.0.1:55432`。
6. Android 发布构建使用步骤 3 中的公网 HTTPS 地址与 Supabase 公开配置。将这些 Gradle 属性写入本机 Gradle 用户配置，或传给命令行构建。通过 Android Studio 的 **Generate Signed Bundle / APK** 生成签名发行包，保管同一发布密钥供后续升级。
7. 验证公网 `/api/v1/health/ready`，再登录 Web、打开 App 的赛事列表和详情。按需执行 Worker 的 `--check` 或 `--once`，核对采集日志与发布结果。升级时先备份数据库并执行迁移，再更换 API、Web 产物和 Worker。

## 维护入口

- [各模块实现说明](src/README.md)与 [API 契约](src/backend/API_CONTRACT.md)
- [架构与数据流](docs/ARCHITECTURE.md)和[团队联调](docs/DEVELOPER_GUIDE.md)
- [产品说明](product/README.md)与 [PRD 验收项](product/PRD.md#验收标准)
