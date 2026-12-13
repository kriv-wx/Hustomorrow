# Hustomorrow

Hustomorrow 是面向华中科技大学学生的校园机会与协作平台。Android App 提供赛事、导师、学生组织、组队和经验分享，Web 管理端用于内容维护与用户监测。

- [本地运行三端](#本地部署) · Compose 后端、Vite 管理端和 Android Studio 模拟器
- [服务器部署](#服务器部署) · HTTPS 入口、Web 静态文件与可选采集 Worker
- [发布体验 APK](#发布体验-apk) · 后端地址、Gradle 配置、签名和真机验证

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
    Gateway -->|保留原 API 路径| API["FastAPI 容器 :8000"]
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
- **开发与生产入口**。Compose 将 FastAPI 容器的 `8000` 映射到宿主机的 `127.0.0.1:8000`。开发时 Vite 转发 `/api`，Android 模拟器用 `10.0.2.2` 访问宿主机。部署时由宿主机的反向代理或隧道提供 HTTPS。容器内的 API 和采集 Worker 通过服务名连接数据库。

## 本地部署

启动后端需要 Git 和 Docker Compose。开发 Web 管理端另需 Node.js 24。构建 App 时用 Android Studio 打开 `src/android-app`，使用仓库内 Gradle Wrapper、JDK 17 和 Android SDK 35。

以下为 Windows PowerShell 命令。

### 1. 配置并启动 API

```powershell
git clone https://github.com/kriv-wx/Hustomorrow.git
Set-Location Hustomorrow

if (-not (Test-Path src/backend/.env)) {
    Copy-Item src/backend/.env.example src/backend/.env
}
```

在 `src/backend/.env` 设置随机 `JWT_SECRET`。本地 Web 开发登录需设置 `ADMIN_EMAILS`（多个邮箱用英文逗号分隔）和 `DEV_LOGIN_SECRET`。如需测试真实邮箱验证码，在这里填入 `SUPABASE_URL` 和 `SUPABASE_PUBLISHABLE_KEY`，App 构建时也使用同一项目的公开配置。

用密码管理器生成两个独立的随机字符串，分别用于 JWT 签名和开发登录。

```powershell
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --build --wait
```

这条命令会启动 PostgreSQL、Redis 和 FastAPI。API 容器先执行 Alembic 迁移，通过就绪检查后命令返回。之前用宿主机 Python 启动过 FastAPI 的话，先停掉占用 `8000` 的旧进程。

从仓库根目录运行下列命令，可选导入赛事、导师和组织的种子数据。

```powershell
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml exec api python -m app.scripts.import_seed
```

用 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml logs -f api` 查看日志。仅停止 API 时执行 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml stop api`。省略 `api` 会停止整个 Compose 项目，数据库卷会保留。需要 Python 热重载时，可以[改用宿主机运行 API](src/backend/README.md#使用宿主机-python-调试)。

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
| 与后端同局域网的真机 | 用 `-PapiBaseUrl=http://<电脑局域网IP>:8000/api/v1/`。在后端 `.env` 设置 `API_BIND_ADDRESS` 为电脑局域网 IP，重新执行 Compose 启动命令，并在防火墙放行局域网访问 `8000` |
| 跨网段或生产 | 用 `-PapiBaseUrl=https://<部署域名>/api/v1/` |

要启用邮箱验证码，在构建命令同时传入 `-PsupabaseUrl=https://<项目ID>.supabase.co` 和 `-PsupabasePublishableKey=<公开密钥>`。本地可使用 HTTP 联调，公网连接使用 HTTPS。

## 服务器部署

以下示例使用单机部署。FastAPI、PostgreSQL、Redis 和可选 Worker 由 Compose 管理，宿主机反向代理在同一个 HTTPS 域名下对外提供 Web 和 API。隧道联调也可以将公网 HTTPS 地址转发到宿主机的 `http://127.0.0.1:8000`。

1. 配置 `src/backend/.env`，设置生产数据库密码 `POSTGRES_PASSWORD`、随机 `JWT_SECRET` 和 Supabase 公开配置。设置 `APP_ENV=production`，将 `DEV_LOGIN_SECRET` 留空以关闭开发登录。保持 `API_BIND_ADDRESS=127.0.0.1`，由宿主机反向代理接入 API。密钥、真实环境文件、签名文件和数据库备份保存在仓库外或 Git 忽略目录。
2. 在仓库根目录运行 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --build --wait`。API 容器使用 Compose 的 PostgreSQL 和 Redis 配置，启动时自动迁移。可按部署需要导入种子或启动采集。
3. 在 `src/admin-web` 执行 `npm ci`、`npm run build`，将 `dist/` 复制到 Web 根目录。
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

`proxy_pass` 在此保留 `/api/v1/…` 前缀。Web 构建包请求同源 `/api/v1`。管理员令牌通过 `docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml exec api python -m app.scripts.mint_admin_token <管理员邮箱>` 签发，管理端通过「访问令牌」登录。

5. 如需自动更新赛事，按照 [采集 Worker 部署](src/backend/data_pipeline/README.md#服务器部署)挂载模型密钥和数据库连接串。同一 Compose 网络内，API 和 Worker 都通过 `postgres:5432` 连接数据库。
6. 按[发布体验 APK](#发布体验-apk)填写 Android 打包参数并生成签名包。
7. 验证公网 `/api/v1/health/ready`，再登录 Web、打开 App 的赛事列表和详情。按需执行 Worker 的 `--check` 或 `--once`，核对采集日志与发布结果。升级前先备份数据库，再重新构建并启动服务。

## 发布体验 APK

### 1. 准备手机可访问的 API

使用服务器的 HTTPS 域名，或让同一台电脑上的 HTTPS 隧道转发到 `http://127.0.0.1:8000`。先在手机浏览器访问 `https://<后端域名>/api/v1/health/ready`，确认返回 `"status":"ready"`。临时隧道地址变更后，需要按新地址重新打包。

### 2. 填写发布配置

可直接在项目的 [`src/android-app/gradle.properties`](src/android-app/gradle.properties) 添加以下内容，Android Studio 打包时会读取。需要把个人或临时配置留在仓库外时，可改填 Gradle 用户目录下的 `gradle.properties`。Windows 默认是 `%USERPROFILE%\.gradle\gradle.properties`，macOS/Linux 默认是 `~/.gradle/gradle.properties`。如果设置过 `GRADLE_USER_HOME`，使用该目录。两处都有同名属性时，用户级配置优先。

```properties
apiBaseUrl=https://<后端域名>/api/v1/
supabaseUrl=https://<Supabase 项目 ID>.supabase.co
supabasePublishableKey=sb_publishable_...
```

体验游客浏览时填写 `apiBaseUrl` 即可，保留 `/api/v1/` 末尾的斜杠。体验邮箱验证码和组队时，还需填写同一个 Supabase 项目的 URL 和 Publishable key，并在服务端的 `src/backend/.env` 中添加这两项。发验证码给 Supabase 项目团队之外的体验者前，需要配置[自定义 SMTP](https://supabase.com/docs/guides/auth/auth-smtp)。

```dotenv
SUPABASE_URL=https://<Supabase 项目 ID>.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_...
```

改完服务端配置后，重新执行 Compose 的 `up -d --wait` 使容器读取新值。数据库密码、后端签名密钥 `JWT_SECRET` 和 Supabase 私有密钥保存在服务端。

### 3. 签名并验证

1. 打开 `src/android-app` 并同步 Gradle。在 Android Studio 选择 **Build → Generate Signed Bundle / APK → APK**，模块选 `app`，构建类型选 `release`。
2. 生成签名 APK 并在真机安装。先以游客打开赛事列表，再测试邮箱验证码和组队。体验者的手机只需能访问已部署的 API，Web 管理端可由运营人员单独运行。
3. 发布更新时沿用签名密钥，并在 [App 构建配置](src/android-app/app/build.gradle.kts) 中提高 `versionCode`。修改打包地址或 Supabase 公开配置后，重新生成 APK。

## 维护入口

- [各模块实现说明](src/README.md)与 [API 契约](src/backend/API_CONTRACT.md)
- [架构与数据流](docs/ARCHITECTURE.md)和[团队联调](docs/DEVELOPER_GUIDE.md)
- [产品说明](product/README.md)与 [PRD 验收项](product/PRD.md#验收标准)
