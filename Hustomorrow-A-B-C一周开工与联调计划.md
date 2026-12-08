# Hustomorrow A、B、C 一周开工与联调计划

**A 后端基础、账号和订阅 · B 采集、赛事、导师和纠错 · C Android 学生端**

验收代码合并到 [GitHub 的 main 分支](https://github.com/kriv-wx/Hustomorrow/tree/main)。当前进度如下：

- **后端数据层（A+B 合并成果）**：FastAPI 全套接口（游客登入/用户/赛事订阅/导师/社团/管理端）、5 个 Alembic 迁移、业务端到端测试已在 `feat/backend-data-layer` 分支实现，**尚未提交合并到 main**（当前是工作区改动）。采集流水线（30 个来源、LLM 提取、去重入库、定时 Worker）已成熟并随 main 交付。
- **Android 学生端**：已实现 **MVP 工程**（游客登入/订阅引导/赛事/导师/纠错/我的），本机已构建 `app-debug.apk` 并在模拟器端到端验证打通后端；剩余：真机验收与视觉打磨。
- **Web 管理端**：仅占位 README，**0 代码**；按既定约定退化为 Swagger 演示完整后台流程。
- **认证**：已**彻底移除 Supabase**，改为**游客登入**（App 生成设备 UUID，零注册进入）；`dev-login` 保留供开发/联调使用。

## 本周交付目标

用 Android 真机演示「**游客登入（无注册）→ 选学院 → 勾选订阅赛事 → 首页看到已订阅赛事 → 提交纠错 → 管理员复核修正 → App 刷新看到更新**」，并展示导师检索。管理员使用预置账号。**App 经互联网真实访问后端**：后端运行在本地电脑（充当服务器），通过隧道提供 https 域名，真机联网即可交互（详见「互联网联调」章节）。冰岩 SSO 留待取得学校接入资料后实现。

## 今天三个人各做什么

| 人员 | 今天先做 | 发给其他组员 |
| --- | --- | --- |
| A | 从 main 开 `feat/backend-foundation`。在 `src/backend/` 搭 FastAPI、`/health`、Compose、Alembic、依赖清单和 `.env.example`。先约定本地用户 ID 类型。 | 后端启动命令、公共数据库和鉴权依赖的约定、登录响应样例。 |
| B | 从 main 开 `feat/backend-competition-ingest`。用 `src/backend/data_pipeline/` 现有脚本验证一个公开赛事来源，选一个学院师资页。先整理一条真实赛事和导师样例。 | 赛事列表、详情、导师检索和纠错的字段及 Mock。样例如用虚构数据，明确标为 Mock。 |
| C | 从 main 开 `feat/android-student-flow`。在 `src/android-app/` 建 Kotlin/Jetpack Compose 工程、导航和可切换的 API Base URL。先用 Mock 做登录、赛事列表和详情。 | 可运行的 Android 工程、需要哪些接口字段，以及至少一台计划联调的真机。 |

A 同步确认 Python 版本，建议使用 B 已验证可用的 Python 3.14.x。Windows 后端开发用 Git、Python、Docker Desktop 和编辑器，A、B 各跑自己的数据库，工件依赖、迁移和样例通过仓库同步。

## A 的交付清单

1. **公共后端。**【已完成】Docker Compose 启动 PostgreSQL 和 Redis，FastAPI 在本机虚拟环境运行。提供 `get_db()`、Alembic、`GET /health`，让 B 按说明从另一台电脑启动。
2. **账号与游客登入。**【已完成】`POST /api/v1/auth/guest`（游客登入，设备 UUID 绑定）、会话刷新/退出、`get_current_user()` 与 `require_admin()`、`mint_admin_token`、`dev-login` 均已完成；**Supabase 已彻底移除**。游客固定 `student` 权限，管理员由 `ADMIN_EMAILS`/`mint_admin_token` 提供，外部身份 `external_identities` 另表维护并设唯一约束（游客复用）。
3. **资料和订阅。**【已完成】`GET/PATCH /api/v1/users/me`（学院）、学院选项（`/options`）、`GET/PUT /api/v1/users/me/subscriptions`（订阅具体赛事）。个性化画像 = 学院 + 订阅赛事（已移除兴趣标签）。业务数据统一引用本地 `user_id`。
4. **联调环境。**【部分完成】演示管理员账号、启动步骤、`.env.example` 已就绪。**待办：互联网联调**（本地电脑充当服务器，App 经隧道通过互联网真实访问后端）见下文「互联网联调：本地电脑充当服务器」。

## B 的交付清单

1. **采集与入库。**【已完成】赛事栏目和学院师资页已跑通，官网原文链接保留。采集、去重（`url_hash` 唯一 + `competition_crawl_state` 状态表）、LLM 结构化提取（DeepSeek）、字段校验、自动发布均实现。原文未给明确截止时间时留空。真实历史结果已保存在 `data/txt/latest/` 与 `data/extractions/`，支持断网演示。
2. **学生端 API。**【已完成】赛事列表（含 `subscribed=true` 我的赛事）、详情、推荐、导师检索和赛事纠错接口全部可用。推荐复用 A 提供的学院偏好与订阅，纠错提交人使用 `get_current_user().id`。
3. **管理端 API。**【已完成】待处理反馈、赛事修正、上下架、关闭反馈全部可用，操作记录 `admin_logs` 审计日志。
4. **给 C 和 Web 的契约。**【已完成】接口即契约（Swagger `/docs`），每个接口含路径、请求、响应样例、权限和典型错误码。**新增交付：《API 设计文档》（`src/backend/API_CONTRACT.md`）**——按 App / Web 管理端两个使用方组织，覆盖全部接口的请求/响应样例、权限、错误码与业务逻辑规则（游客登入、订阅、推荐、排序、deadline 三态、反馈状态机、发布/下架可见性），客户端按此适配、联调。

## C 的交付清单

> **当前状态：✅ MVP 已实现并构建**（`src/android-app/` 已含完整工程，`app-debug.apk` 已在模拟器端到端验证）。下列清单标记剩余工作；真机验收前演示仍可退化为「Swagger + CLI 兜底轨道」。

1. **先跑通页面。**【已完成】游客登入、引导页（选学院 + 勾选订阅赛事）、赛事列表/详情、导师检索、纠错页面均已实现。
2. **接游客登入。**【已完成】App 首次启动生成设备 UUID 并保存，调 `POST /auth/guest`；`is_new_user` 进入引导页；再次启动复用 `device_id` 回到同一账号。
3. **接真实业务。**【已完成】对接赛事、导师、订阅、纠错接口；支持打开官网原文；处理缺失截止时间、空列表。
4. **真机验收。**【待办】游客登入后设置学院并订阅赛事，重启 App 确认仍登录且订阅保留；管理员修正或下架后，刷新 App 确认显示更新；提供可安装 APK 和演示步骤。

现场同时准备已登录真机（离线数据兜底）和本地演示账号。

## 接口交接

| 提供方 → 使用方 | 第一天要确认的内容 |
| --- | --- |
| A → B | 本地 `user_id` 类型，`get_db()`、`get_current_user()`、`require_admin()` 的签名和预定导入路径，偏好读取方式。 |
| A → C | **游客登入契约**：App 生成并保存设备 UUID → `POST /auth/guest` 拿令牌与 `device_id`；`is_new_user` 语义；引导页接口（`/options`、`PATCH /users/me`、`PUT /users/me/subscriptions`）；令牌刷新规则与联调 Base URL。见《API 设计文档》§1/§2/§10。 |
| B → C | 赛事列表、详情、推荐、导师检索、提交纠错的 Mock，包含分页、`deadline: null` 和原文链接，约定下架时客户端看到的状态。 |
| A、B → Web 负责人 | 管理员登录、反馈待办、修正、上下架和关闭反馈。Web 负责人由团队确认。若本周没有独立 Web 人手，先用 Swagger 验证完整的后台处理流程，并在演示时如实说明。 |

## 一周检查点

> 以下从**当前实际状态**出发（后端数据层已实现未合并、Android/Web 为 0）。

| 时间 | 检查点 |
| --- | --- |
| 第 1～2 天 | 提交并合并 `feat/backend-data-layer` 到 main。复核冻结字段、权限和日期格式，确认 Swagger 接口契约。 |
| 第 3 天 | 用 Swagger + CLI 完整走通「采集→提取→入库→登录→查询→纠错→管理员复核→修正→下架」，验证离线兜底数据可用。 |
| 第 4～5 天 | 若 C 组有人力：Android 接真实 API，跑通真机登录、查询、纠错与刷新；否则维持 Swagger 兜底轨道。搭建并测试互联网隧道（本地电脑当服务器）。 |
| 第 6～7 天 | 固定演示版本与样例数据，验证真机/浏览器经隧道可访问，彩排离线断网兜底，修复阻塞问题。 |

每个可验证的小功能单独提 PR，至少一位组员按 PR 说明验证后合并到 main。P0 验收后再做社区、统计和额外提醒。

## 路演演示运行手册

演示主线两条轨道使用同一套业务流（与协作稿 4 步一致）：**采集 → 自动发布 → 学生按订阅查看 → 提交纠错 → 管理员复核修正/下架 → 学生端刷新可见 → 导师检索**。

### 环境启动（本地电脑）

```powershell
# 仓库根目录 PowerShell，首次执行
Copy-Item src/backend/.env.example src/backend/.env
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt

# 启动 PostgreSQL 与 Redis
docker compose -f src/backend/docker-compose.yml up -d

# 建表迁移
.\.venv\Scripts\alembic.exe -c src/backend/alembic.ini upgrade head
```

在 `src/backend/.env` 设置本地演示账号：

```text
ADMIN_EMAILS=admin@hust.edu.cn
DEV_LOGIN_SECRET=local-dev-secret
```

导入种子（378 条导师 + 3 条社团）：

```powershell
cd src/backend
..\..\.venv\Scripts\python.exe -m app.scripts.import_seed
```

生成管理员令牌并发布 3 条 draft 社团（否则公开社团列表为空）：

```powershell
..\..\.venv\Scripts\python.exe -m app.scripts.mint_admin_token admin@hust.edu.cn
# 用返回的令牌：GET /api/v1/admin/clubs → 逐个 PATCH /api/v1/admin/clubs/{id} 把 status 改为 published
```

启动 API：

```powershell
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --host 0.0.0.0 --port 8000
```

打开 Swagger：<http://127.0.0.1:8000/docs>（点击 Authorize 填入令牌即可交互调用）。

### Track B · Swagger + CLI 兜底（当前即可完整演示，无需前端）

以下命令均在**仓库根目录** PowerShell 执行：

```powershell
# 1. 采集（有网实时）：抓取官网最新通知
.\.venv\Scripts\python.exe src/backend/data_pipeline/crawl_competitions.py challenge_entrepreneurship --latest-only

# 2. LLM 提取（需要 .env.ingestion 中 DEEPSEEK_API_KEY）
.\.venv\Scripts\python.exe src/backend/data_pipeline/ingestion.py extract `
  src/backend/data_pipeline/data/txt/latest/challenge_entrepreneurship.txt `
  --out src/backend/data_pipeline/data/extractions/challenge_entrepreneurship.json

# 3. 入库：新赛事以 published 自动发布
.\.venv\Scripts\python.exe src/backend/data_pipeline/ingestion.py import `
  src/backend/data_pipeline/data/txt/latest/challenge_entrepreneurship.txt `
  src/backend/data_pipeline/data/extractions/challenge_entrepreneurship.json
```

4. **登入**：游客登入拿学生令牌 + 管理员令牌：

```powershell
# 游客（学生端体验；响应里的 device_id 保存后可复用同一账号）
curl -X POST http://127.0.0.1:8000/api/v1/auth/guest `
  -H "Content-Type: application/json" `
  -d '{"device_id":"<设备 UUID>"}'

# 管理员（团队自用）
cd src/backend
..\..\.venv\Scripts\python.exe -m app.scripts.mint_admin_token admin@hust.edu.cn
```

引导：`PATCH /users/me` 设学院（`college` ∈ `/options.colleges`）→ `PUT /users/me/subscriptions` 勾选订阅赛事。

5. **查询**：`GET /competitions`（筛选/排序/详情）、`GET /competitions?subscribed=true`（我的赛事）、`GET /competitions/recommended`、`GET /mentors`、`GET /clubs`。
6. **纠错闭环**：学生 `POST /competitions/{id}/feedback` → 管理员 `GET /admin/feedback` → `PATCH /admin/feedback/{id}`（标记处理）→ `PATCH /admin/competitions/{id}`（修正 deadline 等字段）→ 重新查询详情可见更新；再演示 `POST /competitions/{id}/unpublish` 下架后学生列表/详情不再返回。

> 完整接口清单与权限见 `src/backend/README.md`。

### 离线/断网兜底

- 直接用仓库已有的真实采集产物**跳过采集与 LLM**：

```powershell
.\.venv\Scripts\python.exe src/backend/data_pipeline/ingestion.py import `
  src/backend/data_pipeline/data/txt/latest/challenge_entrepreneurship.txt `
  src/backend/data_pipeline/data/extractions/challenge_entrepreneurship.json
```

- 种子（导师/社团）已入库，`/mentors`、`/clubs`、`/options` 随时可查。
- 演示前把 `.env`、`.env.ingestion`、种子导入全部完成，并准备已登录 token 备用。

### Track A · Android 真机主线（需 C 组交付 APK）

真机通过「互联网联调」隧道域名访问后端：**游客登入（App 自动生成/复用设备 UUID）→ 引导页选学院 + 勾选订阅赛事 → 首页「我的赛事」→ 打开详情跳官网 → 提交纠错 → 管理员修正后下拉刷新看更新 → 导师检索**。

## 互联网联调：本地电脑充当服务器

后端部署在本机（自己的电脑充当服务器），路演时让 Android 真机/评委浏览器能联网访问：

1. **前提**：`uvicorn --host 0.0.0.0 --port 8000`，放行本机防火墙 8000 端口。
2. **推荐 · 隧道**（免费、免公网 IP、自带 HTTPS）：
   - Cloudflare Tunnel：`cloudflared tunnel --url http://127.0.0.1:8000`，输出 `https://*.trycloudflare.com`；
   - 备选 ngrok：`ngrok http 8000`（需注册，免费版随机域名）；
   - 备选 frp：自建穿透服务器。
3. **Android Base URL**：真机填隧道 https 域名（`https://<域名>/api/v1/`）；模拟器仍用 `http://10.0.2.2:8000/api/v1/`；同一局域网真机可用后端电脑 IPv4。
4. **注意事项**：临时隧道域名每次重启会变化 → 演示前固定命名隧道/自定义域名并提前测通；开发期不要把密钥和端口暴露公网，仅演示当天开启；路由器端口映射 + 公网 IP + HTTPS 证书方案较重，不推荐当周使用。
