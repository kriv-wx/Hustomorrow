# Hustomorrow 队友接入指南

面向「负责开发 Android App / Web 管理端」的同学。目标：clone 后 30 分钟内本地跑起来，能连到共享后端联调。

---

## 0. 仓库与分支

```bash
git clone https://github.com/kriv-wx/Hustomorrow.git
git fetch origin
git checkout feat/android-app      # App 开发在自己的分支；后端在 feat/backend-data-layer
```

| 分支 | 内容 |
|---|---|
| `main` | 稳定版（合并产物） |
| `feat/backend-data-layer` | 后端全套（API + 采集 + 迁移 + 种子） |
| `feat/android-app` | Android 工程（待你从当前 main/后端分支上拉取后继续开发） |

**约定**：接口改动同步更新 `src/backend/API_CONTRACT.md`；小功能单独 PR，至少一人验证后合并。

## 1. 本地起后端（建议先做，最快 5 分钟）

需要：Python 3.14、Docker Desktop（PostgreSQL/Redis）。

```powershell
# 仓库根目录 PowerShell
Copy-Item src/backend/.env.example src/backend/.env
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt

docker compose -f src/backend/docker-compose.yml up -d
.\.venv\Scripts\alembic.exe -c src/backend/alembic.ini upgrade head

# 导入种子：378 导师 + 3 社团 + 9 赛事（published，立即可查）
cd src/backend
..\..\.venv\Scripts\python.exe -m app.scripts.import_seed

# 起 API
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --host 0.0.0.0 --port 8000
```

验证：浏览器开 `http://127.0.0.1:8000/docs`（Swagger），或 `GET /api/v1/competitions` 应返回 9 条赛事。

> 数据从哪来：赛事/导师/社团种子都在仓库 `src/backend/data_pipeline/seed/*.json`，由 `import_seed` 写入本地 PostgreSQL。真实采集数据在 A 的电脑上，不进 git；联调时可连 A 的后端（见 §3）。

## 2. 打开 Android App

```powershell
# Android Studio → Open → 选择 src/android-app 目录（Gradle 8.13 / AGP 8.13.2 / JDK 17）
```

- 工程自带 Gradle wrapper，Sync 完直接 Run（模拟器或真机）。
- 模拟器默认连 `http://10.0.2.2:8000/api/v1/`（宿主机后端）。
- 功能：游客登入 → 引导页（选学院+订阅）→ 我的赛事/全部/导师/我的/纠错。
- 接口契约：**`src/backend/API_CONTRACT.md`**（请求/响应/权限/错误码，改接口先看它）。

## 3. 连接后端（三种方式任选）

| 方式 | App 里填的地址 | 适用 |
|---|---|---|
| 本地 | `http://10.0.2.2:8000/api/v1/`（模拟器） | 自己本地起后端，随便测 |
| **局域网/热点** | `http://<A 电脑热点 IP>:8000/api/v1/`（如 `192.168.137.1`） | 连 A 的电脑热点，直接打共享后端 |
| 隧道 | `https://<稳定域名>/api/v1/` | 不在同一网络时远程联调 |

**改地址**：`app/build.gradle.kts` 里 `apiBaseUrl` 默认值，或构建时 `-PapiBaseUrl=http://192.168.137.1:8000/api/v1/`。正式联调前建议给 App 加「设置页里填后端地址」的能力（A 正在规划）。

> 后端要能被局域网/热点访问：A 的电脑已配置 `uvicorn --host 0.0.0.0` + 防火墙放行 8000。

## 4. 数据与密钥

- 数据库在 Docker 卷里（本机），**不进 git**；需要时用种子重建。
- `.env`、`DEV_LOGIN_SECRET`、`JWT_SECRET` **绝不提交**。管理员/游客权限见 API 契约。
- 采集流水线产物（`data_pipeline/data/`）被 gitignore，只在 A 的机器上。
