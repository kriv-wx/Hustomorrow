# Hustomorrow

面向华中科技大学学生的校园机会聚合与协作平台。项目把赛事、导师、学生组织、组队招募、个人简历和经验分享集中到一个 Android App，并配套 Web 管理端、FastAPI 后端和赛事数据采集流水线。

> 发现校园里的下一个机会，也找到一起行动的人。

## 项目组成

| 端 | 技术栈 | 主要职责 |
| --- | --- | --- |
| Android 学生端 | Kotlin、Jetpack Compose、MVVM、Retrofit | 浏览与订阅赛事、关注导师和组织、组队、简历、经验分享、通知和个人设置 |
| Web 管理端 | React、TypeScript、Vite、Ant Design | 组织、公告、经验审核、组队与简历、赛事反馈、用户统计和学院配置 |
| FastAPI 后端 | FastAPI、SQLAlchemy 2、Alembic、PostgreSQL、Redis | 身份认证、业务校验、权限、组队事务、管理接口和公开 API |
| 数据采集 | Python、BeautifulSoup、pypdf | 抓取赛事、考试和导师公开信息，校验后写入 PostgreSQL |

## 当前能力

- 游客可以先体验，登录邮箱后可跨设备恢复订阅；绑定邮箱时保留现有数据。
- 赛事支持关键词、学院、类型、截止状态和排序筛选，并展示报名时间、来源、附件与适用学院。
- 用户可以订阅赛事、关注导师和创新组织，并在重要截止时间前收到本地提醒。
- 学生可以在组队广场发布队伍招募或个人简历，按岗位管理成员、申请、邀请和队伍看板。
- 用户可以发布经验分享，经管理端审核后公开展示、点赞和筛选。
- 通知中心聚合赛事提醒、组队申请、审核结果和公告；侧边栏提供资料、邮箱、通知、公告和设置。
- 首次进入提供 Arc List 新手教程，并可从公告页随时回顾。
- 管理端可以维护组织和学院、处理赛事纠错、审核经验与公告、查看简历和组队数据、监测用户增长。
- 后端通过 Alembic 管理数据库迁移，采集 Worker 与 App、管理端共享同一套业务数据。

## 系统架构

```mermaid
flowchart LR
    App["Android 学生端\nKotlin + Compose"] -->|HTTPS / JSON| API["FastAPI\n/api/v1"]
    Admin["Web 管理端\nReact + Vite"] -->|管理员 Token / JSON| API
    API --> PG[("PostgreSQL\n业务数据")]
    API --> Redis[("Redis\n健康检查与缓存预留")]
    Auth["Supabase Auth\n邮箱验证码"] --> App
    App -->|OTP / Access Token| Auth
    API -->|验证令牌| Auth
    Worker["采集 Worker\n赛事 / 导师"] --> PG
```

Supabase 只负责邮箱认证；用户资料、订阅、组队、经验、公告和管理数据都保存在本项目自己的 PostgreSQL 中。

## 仓库结构

```text
Hustomorrow/
├─ src/
│  ├─ android-app/        Android 学生端
│  ├─ admin-web/          React Web 管理端
│  └─ backend/
│     ├─ app/             FastAPI 路由、模型、服务和配置
│     ├─ migrations/      Alembic 数据库迁移
│     ├─ tests/           后端自动化测试
│     └─ data_pipeline/   赛事与导师采集流水线
├─ docs/                  架构和团队联调文档
├─ product/               产品需求与功能说明
├─ 使用前必看.md           从零安装和启动的完整教程
└─ README.md
```

## 本地快速启动

### 1. 环境要求

| 工具 | 建议版本 |
| --- | --- |
| Git | 最新稳定版 |
| Docker Desktop / Docker Engine | 支持 Docker Compose v2 |
| Python | 3.14 |
| Node.js | 24，包含 npm |
| Android Studio | 支持 AGP 8.13；JDK 17；Android SDK 35 |

Windows 的逐步安装说明、macOS/Linux 差异和常见故障排查见 [使用前必看](使用前必看.md)。

### 2. 克隆并创建配置

```powershell
git clone https://github.com/kriv-wx/Hustomorrow.git
Set-Location Hustomorrow
Copy-Item src/backend/.env.example src/backend/.env
```

至少修改 `src/backend/.env` 中的以下字段：

```text
ADMIN_EMAILS=你的管理员邮箱
DEV_LOGIN_SECRET=本地管理端登录密钥
JWT_SECRET=足够长的随机字符串
SUPABASE_URL=你的 Supabase 项目地址
SUPABASE_PUBLISHABLE_KEY=你的 Supabase publishable key
```

### 3. 启动数据库和后端

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml up -d --wait
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m alembic upgrade head
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
```

启动后可访问：

- Swagger：<http://127.0.0.1:8000/docs>
- 服务健康检查：<http://127.0.0.1:8000/api/v1/health>
- 数据库与 Redis 就绪检查：<http://127.0.0.1:8000/api/v1/health/ready>

需要演示赛事、导师和组织数据时，在 `src/backend` 目录执行：

```powershell
..\..\.venv\Scripts\python.exe -m app.scripts.import_seed
```

### 4. 启动 Web 管理端

新开一个终端：

```powershell
Set-Location src/admin-web
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

打开 <http://127.0.0.1:5173>，使用 `.env` 中的管理员邮箱和 `DEV_LOGIN_SECRET` 登录。

### 5. 运行 Android App

1. 用 Android Studio 打开 `src/android-app`。
2. 等待 Gradle 同步，启动 API 35 模拟器。
3. 选择 `app` 配置并运行。
4. 默认后端地址为模拟器访问宿主机的 `http://10.0.2.2:8000/api/v1/`。

也可以从命令行构建：

```powershell
Set-Location src/android-app
.\gradlew.bat :app:assembleDebug
```

APK 输出到 `src/android-app/app/build/outputs/apk/debug/app-debug.apk`。

真机、局域网共享后端和临时公网隧道配置见 [团队联调指南](docs/DEVELOPER_GUIDE.md)。

## 测试与检查

```powershell
# 后端
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m pytest

# Android Lint 与构建
Set-Location ../android-app
.\gradlew.bat :app:lintDebug :app:assembleDebug

# Web 管理端
Set-Location ../admin-web
npm.cmd run lint
npm.cmd run build
```

提交代码前至少执行与改动范围相关的检查。修改接口时，还需要同步更新 [API 契约](src/backend/API_CONTRACT.md)。

## 配置与安全

- `.env`、`.env.ingestion`、Supabase `service_role` key、管理员密钥、签名文件和数据库备份不得提交到 Git。
- Android 只能内置 Supabase **publishable key**，不能把 `service_role` key 打进 APK。
- PostgreSQL 与 Redis 的本地端口不应直接暴露到公网。
- Cloudflare Tunnel 或局域网地址适合临时联调和真机测试，不作为正式生产部署方案。
- 生产环境应使用稳定的 HTTPS 域名，并分别部署 FastAPI、PostgreSQL、Redis 和 Web 静态资源。

## 常用文档

| 文档 | 内容 |
| --- | --- |
| [使用前必看](使用前必看.md) | 从安装工具到启动三端的完整步骤 |
| [项目架构](docs/ARCHITECTURE.md) | 三端职责、数据流和关键业务链路 |
| [团队联调指南](docs/DEVELOPER_GUIDE.md) | 分支、局域网、隧道和设备连接方式 |
| [API 契约](src/backend/API_CONTRACT.md) | 请求响应、权限、错误码和业务规则 |
| [产品需求](product/README.md) | 产品定位、用户场景与功能范围 |
| [实现说明](src/README.md) | 模块分工与已实现能力 |
| [Android 学生端](src/android-app/README.md) | Compose 工程、构建参数和运行说明 |
| [Web 管理端](src/admin-web/README.md) | 管理功能与本地开发方式 |
| [FastAPI 后端](src/backend/README.md) | 数据库、迁移、接口和联调说明 |
| [数据采集](src/backend/data_pipeline/README.md) | 赛事与导师采集、校验和入库流程 |

## 团队协作

- 开发工作使用功能分支，提交 Pull Request 后由队友验证并合并。
- 不提交构建产物、真实数据库、密钥、采集中间文件或 Android 本地 SDK 路径。
- 修改数据库结构时新增 Alembic 迁移，不直接修改已经应用的历史迁移。
- 修改接口时同步维护 `API_CONTRACT.md`，避免 Android、Web 和后端各自猜测字段。
- 合并前检查 `git diff`，只暂存本次任务相关文件。

## 项目状态

Hustomorrow 仍在持续开发中，接口和 UI 可能继续调整。当前仓库以团队共享分支为准；正式发布前还需要完成生产部署、密钥轮换、数据备份和端到端验收。
