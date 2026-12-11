# 后端运行说明

后端使用 FastAPI、SQLAlchemy、PostgreSQL 和 Redis。当前阶段提供公共数据库连接、
配置、健康检查和本地开发容器。

## 首次启动

在仓库根目录打开 PowerShell：

```powershell
Copy-Item src/backend/.env.example src/backend/.env
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt
```

样例中的数据库密码只用于本地开发。部署前应修改 `.env` 中的密码和
`JWT_SECRET`。

启动 PostgreSQL 和 Redis：

```powershell
docker compose -f src/backend/docker-compose.yml up -d
docker compose -f src/backend/docker-compose.yml ps
.\.venv\Scripts\alembic.exe -c src/backend/alembic.ini upgrade head
```

默认数据库连接与 B 的采集流水线一致：

```text
postgresql://ingestion:local-ingestion-only@127.0.0.1:55432/ingestion
```

如果本机之前用旧的 `hustomorrow` 配置启动过，需要先重建 volume：

```powershell
docker compose -f src/backend/docker-compose.yml down -v
```

旧的 `compose.ingestion.yaml` 与新 `docker-compose.yml` 都会占用 55432，不能同时启动；旧文件只保留作预览参考。

启动 FastAPI：

```powershell
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

验证地址：

- Swagger：<http://localhost:8000/docs>
- 存活检查：<http://localhost:8000/api/v1/health>
- 依赖检查：<http://localhost:8000/api/v1/health/ready>

## 业务接口

迁移会创建赛事、用户、导师、社团、纠错、组队邀请、组队回应、学院配置和管理员日志表。完整接口可在 Swagger `/docs` 查看，主要接口：

> **App / Web 管理端对接请以 [API 设计文档](API_CONTRACT.md) 为准**——按使用方组织，含请求/响应样例、权限、错误码与业务逻辑规则、游客登入与订阅指引。

| 方法 | 路径 | 权限 |
|---|---|---|
| POST | `/api/v1/auth/guest` | 公开（游客登入） |
| POST | `/api/v1/auth/refresh` / `logout` | 公开 / 登录 |
| POST | `/api/v1/auth/dev-login` | 仅开发环境 |
| GET/PATCH | `/api/v1/users/me` | 登录 |
| GET/PUT | `/api/v1/users/me/subscriptions` | 登录（赛事订阅） |
| GET | `/api/v1/options` | 公开 |
| GET | `/api/v1/competitions` | 公开（`subscribed=true` 需登录） |
| GET | `/api/v1/competitions/recommended` | 登录 |
| GET | `/api/v1/competitions/{id}` | 公开 |
| POST | `/api/v1/competitions/{id}/feedback` | 登录 |
| GET | `/api/v1/mentors`、`/mentors/{id}` | 公开 |
| GET | `/api/v1/clubs` | 公开（仅 published） |
| GET/POST/PATCH | `/api/v1/team-recruitments...` | 登录 |
| GET | `/api/v1/admin/users/stats` | 管理员（注册用户监测） |
| GET/POST/PATCH | `/api/v1/admin/college-options...` | 管理员（App 学院选项） |
| GET/PATCH | `/api/v1/admin/feedback...` | 管理员 |
| GET/PATCH | `/api/v1/admin/competitions...` | 管理员 |
| POST | `/api/v1/admin/competitions/{id}/publish` / `unpublish` | 管理员 |
| GET/POST/PATCH/DELETE | `/api/v1/admin/clubs...` | 管理员 |

组队规则：

- `team_recruitments` 保存赛事、发布者、QQ/微信联系方式、已有成员、自定义岗位及人数、招募截止时间、自我介绍、每周投入和协作方式。
- `team_responses` 保存申请岗位、个人信息和回应者联系方式；只有发布者能读取回应人详情和邀请入队。
- `player_resumes` 保存意愿赛事、个人信息、联系方式、自我介绍、可投入时间和技能；`resume_invitations` 保存队伍发布者对简历作者发出的岗位邀请。
- 每个岗位独立检查人数，所有岗位招满或招募截止后，后续回应和邀请都会被拒绝。
- 队伍发布者和简历发布者可以删除自己的记录；关联回应和邀请由外键级联删除。

学院选项由 `college_options` 表维护。管理员在 Web 端修改后，App 的 `/options.colleges` 会使用最新启用项。

导师采集配置位于 `data_pipeline/config/mentors.json`，已包含计算机、机械、光电与集成、电气自动化、人工智能与自动化、能源与动力、同济医学院。部分学院站点可能限制校外访问或调整页面结构，采集失败时应以该配置文件中的 `list_url` 和选择器为准单独修复。

首次导入数据（378 位导师、3 条社团草稿、6 条有公告来源的赛事和 3 条未发布的赛事样例）：

```powershell
cd src/backend
..\..\.venv\Scripts\python.exe -m app.scripts.import_seed
```

> 赛事的 `url_hash` 与采集流水线一致（`sha256(source_url)`）。重复导入可下架未经管理端修改的旧样例，也可用带 `replaces_seed_url` 的已核实公告补全旧记录。赛事 ID、订阅和反馈均保留。公开接口只返回已发布记录。已发布公告缺少适用的报名截止时间时，API 返回 `deadline=null`。

**游客登入**（APK 用户无注册直接体验完整功能）：

```powershell
# 不传 device_id 时后端生成并返回；App 应保存并在下次登入时传入以复用同一账号
curl -X POST http://127.0.0.1:8000/api/v1/auth/guest `
  -H "Content-Type: application/json" `
  -d '{"device_id":"<App 生成的设备 UUID>"}'
```

返回的 `access_token` 作为 `Authorization: Bearer <token>` 使用；响应里的 `device_id` 与 `is_new_user` 供 App 判断是否引导「选学院 → 勾选订阅赛事」（`PATCH /users/me` 设学院，`PUT /users/me/subscriptions` 设订阅）。

**dev-login**（仅开发环境，团队联调/管理端测试用）——在 `src/backend/.env` 设置：

```text
ADMIN_EMAILS=admin@hust.edu.cn
DEV_LOGIN_SECRET=local-dev-secret
```

然后：

```powershell
curl -X POST http://127.0.0.1:8000/api/v1/auth/dev-login `
  -H "Content-Type: application/json" `
  -d '{"email":"demo.student@hust.edu.cn","secret":"local-dev-secret"}'
```

管理员邮箱会按 `ADMIN_EMAILS` 自动提升；也可以直接生成管理员 token：

```powershell
..\..\.venv\Scripts\python.exe -m app.scripts.mint_admin_token admin@hust.edu.cn
```

## 与采集流水线联调

Alembic 会创建 `competitions` 和 `competition_crawl_state`。B 的 `.env.ingestion` 保持原 DSN 不变，即可直接写入：

```powershell
.\.venv\Scripts\python.exe src/backend/data_pipeline/ingestion.py import `
  src/backend/data_pipeline/data/txt/latest/challenge_entrepreneurship.txt `
  src/backend/data_pipeline/data/extractions/challenge_entrepreneurship.json
```

`competitions` 的字段、`url_hash` 唯一约束和 deadline 校验必须与 `src/backend/ingestion.preview.sql` 一致；`competition_crawl_state` 与 `worker_state.sql` 一致。

Android 模拟器访问宿主机时使用 `http://10.0.2.2:8000/api/v1/`。真机需要在同一
局域网中使用后端电脑的 IPv4 地址。

## 配置与安全

- `.env` 仅保存在本地，不提交到 Git。
- `.env.example` 只保存字段名和安全的占位值。
- PostgreSQL 与 Redis 端口只用于本地开发，不应直接暴露到公网。
