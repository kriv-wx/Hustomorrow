# Hustomorrow 后端 API 设计文档（App / Web 管理端契约）

版本 v1 · 当前请求和响应结构可在 FastAPI Swagger `/docs` 查看。

面向 Android 学生端（`src/android-app`）和 Web 管理端（`src/admin-web`），记录主要业务接口、权限和错误码。

---

## 0. 通用约定

- **Base URL**：本地 `http://127.0.0.1:8000/api/v1`；Android 模拟器 `http://10.0.2.2:8000/api/v1`；互联网真机 `https://<隧道域名>/api/v1`。
- **鉴权**：除标注「公开」外，均需 `Authorization: Bearer <access_token>`。令牌为 Hustomorrow JWT，`access` 默认 30 分钟有效，`refresh` 默认 7 天。
- **时间格式**：所有时间序列化为北京时间 `+08:00` ISO8601，如 `2026-12-08T09:28:14.391987+08:00`；`null` 表示无截止时间。
- **分页**：列表统一返回 `Page`：`{"items": [...], "page": 1, "page_size": 20, "total": n, "has_next": false}`；请求参数 `page`（≥1）、`page_size`（1~50，默认 20）。
- **错误**：HTTP 状态码 + `{"detail": {"code": "ERROR_CODE", "message": "中文提示"}}`。完整错误码见 §9。
- **枚举不硬编码**：学院、赛事分类、社团分类、反馈原因一律以 `GET /options` 返回值为准。

---

## 1. 认证与会话（App）

流程：**游客登入**——App 首次启动生成设备 UUID，调 `POST /auth/guest` 即获得会话，无需注册/邮箱；同设备再次进入时传回 `device_id` 复用同一账号（见 §10）。

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/auth/guest` | 公开 | 游客登入（无注册），返回 access + refresh + device_id |
| POST | `/auth/exchange` | 公开或游客 | 用 Supabase 邮箱 Token 换取 Hustomorrow Token；带游客 Token 时绑定当前游客 |
| POST | `/auth/refresh` | 公开 | refresh_token 换新会话 |
| POST | `/auth/logout` | 登录 | 结束会话（204，无 body） |
| POST | `/auth/dev-login` | 仅开发 | 开发环境联调登录（团队自用，配 `DEV_LOGIN_SECRET`） |

### POST /auth/guest
- 请求（可选）：`{"device_id": "<App 生成的设备 UUID>"}`；不传则后端生成并返回。
- 响应 200：

```json
{
  "access_token": "eyJ...", "refresh_token": "eyJ...", "token_type": "bearer",
  "expires_in": 1800, "is_new_user": true,
  "device_id": "f75faef6095f41cb9ab13e4bb8fc6d54",
  "user": {"id": 3, "email": null, "nickname": null, "student_id": null,
           "college": null, "role": "student", "status": "active",
           "created_at": "...", "updated_at": "...", "last_login_at": "..."}
}
```

- `device_id`：App 必须保存，下次登入传回以复用同一账号（跨启动保留兴趣/订阅/反馈）。
- `is_new_user=true` → App 引导进入「选学院 → 勾选订阅赛事」引导页。
- 游客固定 `role=student`，访问 `/admin/*` 一律 403。

### POST /auth/refresh
- 请求：`{"refresh_token": "..."}`；响应结构与 guest 相同（`is_new_user=false`）。
- 错误：`INVALID_SESSION`(401，过期/无效)、`ACCOUNT_DISABLED`(403)。

### POST /auth/exchange
- 请求：`{"supabase_access_token":"Supabase access token"}`。
- 后端先按 Supabase 身份查找已绑定的学生账号。首次绑定且携带游客的 Hustomorrow 令牌时，将核验过的邮箱绑定到游客账号，保留其订阅与关注。
- 首次绑定且未提供本项目令牌时，按邮箱匹配已有学生账号，或创建学生账号。
- 绑定发生身份冲突时返回 `EMAIL_ALREADY_LINKED` 或 `ACCOUNT_EMAIL_CONFLICT`（409）。
- Supabase 验证用于学生账号。涉及管理员账号时返回 `ADMIN_EMAIL_RESERVED`（403），管理员使用后台发放的令牌或开发登录入口。
- 响应结构同游客登录，但返回的是 Hustomorrow Token，后续接口不再使用 Supabase Token。

### POST /auth/logout
- 登录态调用，返回 204；客户端本地丢弃令牌即可（服务端无状态）。

### POST /auth/dev-login（仅开发环境且配置 `DEV_LOGIN_SECRET`）
- 请求：`{"email": "...", "secret": "local-dev-secret"}`；响应同 TokenResponse。
- `ADMIN_EMAILS` 中的邮箱自动提升为 `admin`。
- 未启用 `DEV_LOGIN_DISABLED`(404)；密钥错 `DEV_LOGIN_FORBIDDEN`(403)；邮箱格式 `INVALID_EMAIL`(422)。

---

## 2. 用户资料与订阅（App）

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/users/me` | 登录 | 当前用户资料 |
| PATCH | `/users/me` | 登录 | 更新昵称/学号/学院（仅传要改的字段） |
| GET | `/users/me/subscriptions` | 登录 | 已订阅赛事 id 列表 |
| PUT | `/users/me/subscriptions` | 登录 | **整体替换**订阅的赛事（引导页提交） |
| GET | `/users/me/follows` | 登录 | 已关注的团队与导师，返回 ID 和完整资料 |
| PUT | `/users/me/follows` | 登录 | **整体替换**关注的团队与导师 |

- `UserOut`：`{id, email, nickname, student_id, college, role, status, created_at, updated_at, last_login_at}`。
- PATCH 校验规则（后端强制）：
  - `college` 必须 ∈ `GET /options`.colleges，否则 `INVALID_COLLEGE`(422)；
  - `nickname`/`student_id` ≤ 50 字符；
  - 学号/邮箱唯一冲突 → `CONFLICT`(409)。
- `GET /users/me/subscriptions` 响应：`{"competition_ids": [1, 5, 8]}`。
- `PUT /users/me/subscriptions` 请求：`{"competition_ids": [1, 5, 8]}`（整体替换；传不存在的 id → `NOT_FOUND`(404)）。
- `PUT /users/me/follows` 请求：`{"club_ids": [1], "mentor_ids": [10]}`，响应同时包含 `clubs`、`mentors` 完整资料，供首页聚合展示。
- 业务逻辑：`college` + `competition_subscriptions` 即「订阅画像」——首页「我的赛事」用 `GET /competitions?subscribed=true`，推荐用学院匹配（§3、§8）。

---

## 3. 赛事（App）

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/competitions` | 公开 | 列表：多条件筛选 + 排序；`subscribed=true` 需登录 |
| GET | `/competitions/recommended` | 登录 | 按学院匹配个性化推荐 |
| GET | `/competitions/{id}` | 公开 | 详情（含原文链接） |
| POST | `/competitions/{id}/feedback` | 登录 | 提交纠错反馈（见 §6） |

### GET /competitions
查询参数（全部可选）：

| 参数 | 取值 | 行为 |
|---|---|---|
| `event_type` | `competition` / `exam` | 精确匹配 |
| `category` | `options.competition_categories` | 精确匹配 |
| `college` | 学院名 | `target_colleges` 包含该学院，**或 `target_colleges` 为空**（面向所有学院） |
| `q` | 关键词 | 标题或摘要 `ilike` 模糊匹配（已转义通配符） |
| `deadline_status` | `upcoming` / `expired` / `unknown` | `unknown`=无截止时间；其余按当前时间与 deadline 比较 |
| `sort` | `deadline`（默认）/ `latest` | 见下 |
| `subscribed` | `true` | **只看已订阅赛事**（首页「我的赛事」）；需登录，未登录返回 401 |

- **只返回 `visibility_status=published`**。
- 排序 `deadline`：**未过期 → 无截止时间 → 已过期**；同档内 deadline 升序，再按新发布优先。
- 响应项 `CompetitionOut`：

```json
{
  "id": 1, "event_type": "competition",
  "title": "第十五届“挑战杯”…创业计划竞赛",
  "deadline": null, "deadline_status": "unknown",
  "target_colleges": [], "category": "创业类", "tags": ["创新创业","挑战杯","创业计划"],
  "summary": "…", "source_url": "https://…", "source_title": "…",
  "attachment_url": null, "created_at": "…", "updated_at": "…"
}
```

- `deadline_status` 三态语义：`upcoming`（未过期）、`expired`（已过期）、`unknown`（无截止时间）。`unknown` 时 App 显示「截止时间待确认」，不生成倒计时。

### GET /competitions/recommended
- 参数：`limit`（1~50，默认 20）。
- 推荐算法（后端内存打分）：**学院命中 `+2`**（目标学院为空或含该生学院）；同分排序：无截止时间靠后 → 截止日期近者优先 → 新发布优先；未设置学院则按最新 20 条。
- 只含 published 且未过期的赛事。

### GET /competitions/{id}
- 返回 `CompetitionOut`；不存在或已下架 → `NOT_FOUND`(404)。App 收到 404 即停止展示该赛事。

---

## 4. 导师（App）

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/mentors` | 公开 | 列表：按学院筛选 + 关键词检索 |
| GET | `/mentors/{id}` | 公开 | 详情 |

- 参数：`college`（精确）、`q`（匹配 `name` 或 `research_direction` 模糊）、`page`、`page_size`。
- 响应项 `MentorOut`：`{id, name, college, research_direction, profile_url, source, fetched_at}`。
- `research_direction` 可能为 `null`（未提取到）；`profile_url` 为学院官方主页，App 提供「打开官方主页」。

---

## 5. 社团（App）

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/clubs` | 公开 | 列表（**仅 `status=published`**），支持 `q`、`category` 与 `college` |

- 参数包括 `q`、`category`、`college`、`page` 与 `page_size`。学院选项取 `GET /options` 的 `club_colleges`。
- 响应项 `ClubOut`：`{id, slug, name, category, college, summary, description, official_url, logo_url, sort_order}`。
- draft/hidden 社团对学生不可见（由管理端发布，见 §7）。

### 组队邀请（App）

组队接口需要登录。游客可以读取广场列表。查看招募或简历详情、创建和编辑招募、申请以及接受入队需要邮箱账号，游客调用这些接口返回 `EMAIL_REQUIRED`（403）。已有内容的删除、撤回等操作由后端按所属权限检查。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/team-recruitments` | 列表，支持 `competition_id`、`status`、`q`、分页 |
| POST | `/team-recruitments` | 发布组队邀请 |
| GET | `/team-recruitments/{id}` | 邀请详情及当前用户回应状态 |
| PATCH | `/team-recruitments/{id}` | 发布者编辑邀请 |
| DELETE | `/team-recruitments/{id}` | 发布者删除邀请及关联回应 |
| POST | `/team-recruitments/{id}/responses` | 回应邀请 |
| PATCH | `/team-recruitments/{id}/responses/mine` | 回应人在待处理阶段修改岗位和简历 |
| GET | `/team-recruitments/{id}/responses` | 发布者查看回应人列表 |
| POST | `/team-recruitments/{id}/responses/{response_id}/accept` | 邀请回应人入队 |
| POST | `/team-recruitments/{id}/responses/{response_id}/reject` | 暂不邀请 |
| DELETE | `/team-recruitments/responses/{response_id}` | 回应人撤回待处理申请 |

- 邀请只能关联 `event_type=competition` 且 `visibility_status=published` 的赛事。
- 邀请字段：`competition_id`、`team_name`、`contact_type`（默认 `qq`）、`contact_value`、`existing_members`（已有成员）、`roles`（自定义岗位及需求人数）、`recruitment_deadline`、`self_intro`、`commitment_hours`（可空）、`collaboration_mode`（可空）。`expected_recruits` 和 `team_size` 由岗位需求自动合计。
- 岗位字段：`key`（编辑时保留）、`name`、`required_count`；响应额外返回 `accepted_count` 和 `is_full`。
- 响应同时包含 `competition_category`，供 App 按赛事类别筛选。
- 回应字段：`role_key`（申请岗位），以及 `resume_id` 或 `resume` 二选一。`resume_id` 必须是本人发布、状态为 `open` 且意愿赛事与队伍一致的简历；`resume` 用于申请时直接新建简历。
- 新建简历载荷：`personal_info`、`contact_type`、`contact_value`、`self_intro`、`available_time`、`skills`。简历创建与回应提交在同一事务内完成。
- 新建内联简历默认 `publish_resume=false`，保存为私有 `draft`；设置 `publish_resume=true` 才会同步进入队友自荐。回应人在 `pending` 阶段可修改申请，已处理的申请不可再编辑。
- 发布者回应列表包含完整的 `resume` 快照、联系方式和个人信息；简历之后被删除也不会影响已经提交的申请快照。普通用户只能看到自己的回应状态，不能读取回应人列表。
- 组队与简历创建/更新均可传 `save_as_draft=true`。草稿只在发布者自己的列表、我的内容和管理端可见，不进入公开广场，也不能被回应。
- 队伍详情中的 `my_response_role_key`、`my_response_role_name`、`my_response_resume` 和 `my_response_resume_status` 用于 App 展示和编辑本人申请。
- 每个岗位独立计算已接受人数；岗位满时 `ROLE_FULL`(409)。所有岗位合计达到预计招募人数时队伍为满员，后续回应和邀请均返回 `TEAM_FULL`(409)。
- 超过 `recruitment_deadline` 后，新回应和邀请入队均返回 `RECRUITMENT_CLOSED`(409)。

### 个人简历与队伍邀请（App）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/player-resumes` | 公开简历列表，需登录，支持 `competition_id`、`q`、分页 |
| GET | `/player-resumes/mine` | 当前用户发布的简历 |
| POST | `/player-resumes` | 发布个人简历 |
| GET/PATCH/DELETE | `/player-resumes/{id}` | 简历详情、编辑或删除；PATCH/DELETE 仅本人可用 |
| POST | `/player-resumes/{id}/invitations` | 队伍发布者向简历作者发邀请 |
| GET | `/resume-invitations/mine` | 当前用户简历收到的队伍邀请 |
| POST | `/resume-invitations/{id}/accept` | 接受邀请并直接成为队伍成员 |
| POST | `/resume-invitations/{id}/reject` | 拒绝邀请 |

- 简历字段：`competition_id`、`personal_info`、`contact_type`、`contact_value`、`self_intro`、`available_time`、`skills`。
- 简历响应包含 `competition_category`，供 App 的类别筛选使用。
- 邀请绑定 `team_id` 和 `role_key`；队伍发布者、简历作者、赛事和岗位必须合法。
- 简历作者接受邀请时，后端重新检查招募截止时间、队伍容量和岗位容量，并写入一条 `accepted` 队伍回应。
- 同一用户对同一邀请只保留一条回应；撤回后可重新回应。

### 队伍看板（App）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/teams/mine` | 查看本人创建或加入的队伍 |
| POST | `/teams` | 邮箱账号创建队伍 |
| GET | `/teams/{team_id}` | 队伍成员查看看板 |
| PATCH | `/teams/{team_id}` | 邮箱账号持有者以队长身份更新看板 |
| DELETE | `/teams/{team_id}` | 队长解散队伍 |
| DELETE | `/teams/{team_id}/members/{member_user_id}` | 队长移除指定成员 |
| DELETE | `/teams/{team_id}/membership` | 成员退出队伍 |

队长可通过 PATCH 设置 `competition_end_date`（`YYYY-MM-DD`），或传 `{"clear_competition_end_date": true}` 清除日期。App 根据日期在本机安排赛后提醒。

---

## 6. 纠错反馈（App）

### POST /competitions/{id}/feedback
- 登录态调用，成功 201。
- 请求：`{"reason": "deadline_incorrect | info_incorrect | source_invalid | other", "detail": "≤1000 字，可空"}`
- 响应 `FeedbackOut`：`{id, competition_id, user_id, reason, detail, status: "open", resolution: null, created_at, updated_at}`。
- 赛事不存在/已下架 → `NOT_FOUND`(404)。
- 业务逻辑：提交后生成待处理工单（`status=open`），**赛事当前展示不变**；由管理端复核处理（§7）。

---

## 7. 管理端（Web 管理端 / Swagger 演示）

全部接口需 `role=admin`，否则 `ADMIN_REQUIRED`(403)。管理员凭 `dev-login`（`ADMIN_EMAILS` 邮箱）或 `mint_admin_token` 获取。

### 7.1 反馈工单

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/admin/feedback` | 管理员 | 待办列表，可按状态过滤，按创建时间升序 |
| PATCH | `/admin/feedback/{id}` | 管理员 | 更新状态、处理结果或修正关联赛事 |

- GET 参数：`status`（`open`/`in_review`/`resolved`/`closed`）、`page`、`page_size`。
- 响应 `AdminFeedbackOut` = `FeedbackOut` + `competition`（内嵌赛事详情，管理员对照原文复核）+ `reporter`（`{id, nickname}`）。
- PATCH 至少提交 `status`、`resolution`、`competition_patch` 之一。可传反馈的 `expected_updated_at`，版本过期时返回 `FEEDBACK_CHANGED`（409）。
- `competition_patch` 接受赛事 PATCH 的字段，须包含赛事详情接口返回的 `updated_at`，请求字段名为 `expected_updated_at`。赛事由反馈的 `competition_id` 确定。赛事与反馈在同一个事务中保存，赛事版本过期返回 `COMPETITION_CHANGED`（409）。
- **状态机**（后端强制，非法转移 `INVALID_STATUS_TRANSITION`(409)）：

```
open ──→ in_review / resolved / closed
in_review ──→ open / resolved / closed
resolved ──→ closed
closed（终态，不可再变）
```

- 置为 `resolved`/`closed` 时后端自动记录 `resolved_by`、`resolved_at` 并写审计日志。

### 7.2 赛事管理

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/competitions` | 列表（含未发布），按 `status`/`event_type` 过滤 |
| GET | `/admin/competitions/{id}` | 详情（含 `deadline_precision`/`deadline_evidence`/`visibility_status`/`extraction_mode`） |
| PATCH | `/admin/competitions/{id}` | 修正字段 |
| POST | `/admin/competitions/{id}/publish` | 发布（对学生可见） |
| POST | `/admin/competitions/{id}/unpublish` | 下架（学生端停止展示） |

- PATCH 可改字段：`event_type`、`title`、`deadline`、`deadline_precision`、`deadline_evidence`、`target_colleges`、`category`、`tags`、`summary`、`attachment_url`、`visibility_status`。
- **截止时间三件套规则**（后端强制，违反 → `INVALID_DEADLINE`(422)）：
  - `deadline`、`deadline_precision`、`deadline_evidence` **必须同时传入或同时不传**；
  - `deadline` 非空时：`precision ∈ {datetime, date}`，`evidence`（原文证据）必填且非空；
  - `precision=date` 时 deadline 必须为北京时间当天 `23:59`；
  - `deadline` 为空时 precision/evidence 也必须为空。
- 必填字段（event_type/title/target_colleges/category/tags/summary/visibility_status）不可置空，否则 `INVALID_FIELD`(422)。
- 每次修改/发布/下架均写入 `admin_logs` 审计日志。
- 赛事详情返回 `manual_fields`。采集将样例升级为正式记录时会保留人工字段。人工清空截止时间后，同一来源公告正文更新且新截止证据通过校验时，采集会写入时间、精度和依据并移除 `deadline` 的人工标记。未变化的正文或之前被否定的依据会保留「待确认」。

### 7.3 社团管理

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/clubs` | 全部社团（含 draft） |
| POST | `/admin/clubs` | 新建（默认 `status=draft`） |
| PATCH | `/admin/clubs/{id}` | 修改 |
| DELETE | `/admin/clubs/{id}` | 永久删除，成功返回 `204` |

- 校验：`category` ∈ `CLUB_CATEGORIES`（学术科技/文艺/体育/公益/创新创业/其他）；`status` ∈ `{draft, published, hidden}`；`official_url` 必须 `https://` 开头（`INVALID_URL`）。
- 新建 slug 冲突 → `SLUG_EXISTS`(409)。PATCH 空字段 → `EMPTY_UPDATE`(400)。
- 删除后管理端和学生端都无法查询到该条目，后台保留删除审计记录。重新导入默认社团种子时会跳过已删除的示例。

### 7.4 用户监测

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/users/stats?days=14` | 统计账号、邮箱验证人数及每日新增 |

- 返回 `total_users`、`registered_users`（有邮箱）、`email_registered_users`（关联已验证 Supabase 邮箱的去重用户数）、`guest_users`、`active_users_30d`、`new_today`、`new_last_7_days`、`daily_signups`。
- `daily_signups` 按北京时间聚合，包含所有新账号。 `days` 范围 7–90。

### 7.5 学院配置

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/college-options` | 全部学院选项（含停用） |
| POST | `/admin/college-options` | 新增学院 |
| PATCH | `/admin/college-options/{id}` | 修改名称、排序或启用状态 |

- 公开 `GET /options` 的 `colleges` 来自 `college_options` 中 `active=true` 的记录，按排序值返回。
- `club_colleges` 在启用学院基础上补充「校级组织」与「启明学院」，供组织筛选和管理端选项使用。
- 用户资料 PATCH 的 `college` 必须是当前启用的学院；停用后不再允许新用户选择，但已有用户资料不删除。

### 7.6 组队与简历管理

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/team-recruitments` | 查看全部组队，包括开放、满员和关闭状态 |
| DELETE | `/admin/team-recruitments/{id}` | 管理员永久删除任意组队及其申请、邀请 |
| GET | `/admin/player-resumes` | 查看全部简历，包括开放和关闭状态 |
| DELETE | `/admin/player-resumes/{id}` | 管理员永久删除任意简历及其关联邀请 |

- 两类列表均支持 `page`、`page_size`、`query` 和 `status` 查询参数；`query` 可搜索发布者、联系方式、赛事及正文。
- 管理员列表返回发布者的昵称、学院、学号和联系方式，供内容治理使用。
- 删除成功返回 `204`，不存在返回 `NOT_FOUND`(404)；每次删除均写入 `admin_logs`。

---

## 8. 业务逻辑规则汇总（后端实现，前端按此表现）

1. **自动发布**：官网公告经过采集、提取和校验后以 `published` 入库。开发导入时，只有明确标为 `published` 的公告进入学生端，只有官网入口的样例保持 `unpublished`。
2. **去重**：`url_hash` 唯一约束；同 URL 同正文重复采集直接跳过；model 提取结果不覆盖管理员已修改的正式记录。
3. **截止时间未知**：`deadline=null` → App 显示「截止时间待确认」，不生成倒计时/提醒。
4. **可见性**：只有 `published` 出现在公开接口；下架后学生端刷新即 404/消失。
5. **纠错工单**：学生提交后赛事展示不变，工单进入管理端待办；管理端修正/下架后才影响学生端显示。
6. **订阅画像**：个性化由「学院 + 订阅的赛事」构成——首页「我的赛事」=`subscribed=true`，推荐=学院匹配；无学院时按最新。
7. **时间展示**：后端统一输出北京时间 +08:00，前端无需自行换算时区。

---

## 9. 错误码表

| code | HTTP | 场景 |
|---|---|---|
| `AUTH_REQUIRED` | 401 | 未携带或无法解析 token（如 `subscribed=true` 未登录） |
| `INVALID_SESSION` | 401 | token 过期 / 身份无效 / 关联账号不存在 |
| `ACCOUNT_DISABLED` | 403 | 账号已被禁用 |
| `ADMIN_REQUIRED` | 403 | 需要管理员权限 |
| `EMAIL_REQUIRED` | 403 | 组队或简历操作需要邮箱账号 |
| `DEV_LOGIN_DISABLED` | 404 | dev-login 未启用 |
| `DEV_LOGIN_FORBIDDEN` | 403 | dev-login 密钥错误 |
| `INVALID_EMAIL` | 422 | 邮箱格式不正确 |
| `INVALID_COLLEGE` | 422 | 学院不在可选项中 |
| `INVALID_DEADLINE` | 422 | 截止时间三件套规则破坏 |
| `INVALID_FIELD` | 422 | 必填字段置空 / 字段为空 |
| `INVALID_CATEGORY` | 422 | 社团类别不合法 |
| `INVALID_STATUS` | 422 | 社团状态不合法 |
| `INVALID_URL` | 422 | 官网链接不是 https |
| `INVALID_STATUS_TRANSITION` | 409 | 反馈状态机非法转移 |
| `SLUG_EXISTS` | 409 | 社团 slug 已存在 |
| `CONFLICT` | 409 | 学号或邮箱已被使用 |
| `EMPTY_UPDATE` | 400 | PATCH 没有可更新字段 |
| `NOT_FOUND` | 404 | 资源不存在或已下架 |

---

## 10. 游客登入接入（App）

**无需注册/邮箱/第三方，零门槛进入。**

### App 接入流程
1. **首次启动**：生成设备 UUID（如 `UUID.randomUUID()`），保存到本地存储（SharedPreferences 等）。
2. **登入**：`POST /auth/guest`，body `{"device_id": "<该 UUID>"}` → 拿到 `access_token`/`refresh_token`/`device_id`。若 `is_new_user=true` → 进入引导页。
3. **引导页**：① `GET /competitions` 拉全量已发布赛事供勾选；② `PATCH /users/me` 设学院（`college` ∈ `/options.colleges`）；③ `PUT /users/me/subscriptions` 提交勾选的赛事 id。
4. **再次启动**：从本地存储读 `device_id`，重复第 2 步 → `is_new_user=false`，直接进首页（学院/订阅/反馈历史保留在同一账号）。
5. **令牌刷新/退出**：`/auth/refresh`、`/auth/logout`；401 `INVALID_SESSION` 时用 refresh_token 重试，仍失败则重新游客登入。

### 权限边界
- 游客/学生固定 `role=student`，可浏览、设资料、订阅、提交纠错；`/admin/*` 一律 403。
- 管理员由团队自用入口获取：`dev-login`（`ADMIN_EMAILS` 邮箱，仅开发环境）或 `python -m app.scripts.mint_admin_token <email>`。

### 开发联调降级
- 在 Swagger 中调用 `POST /auth/guest` 获取游客令牌，可测试浏览、订阅、反馈和权限拦截。组队操作使用邮箱会话，管理端可使用 `mint_admin_token` 发放的令牌。

---

## 附录：客户端对接检查清单

- [ ] 首次启动生成并保存 `device_id`，`POST /auth/guest` 拿令牌
- [ ] `is_new_user=true` → 引导页：`GET /options` 拉学院 → `PATCH /users/me` 设学院 → `GET /competitions` 勾选 → `PUT /users/me/subscriptions` 提交
- [ ] 首页「我的赛事」：`GET /competitions?subscribed=true`
- [ ] 列表页：`GET /competitions`（`sort=deadline` 默认，`deadline_status` 三态渲染）
- [ ] 详情页：打开 `source_url` 原文；`deadline=null` 显示「截止时间待确认」
- [ ] 纠错：`POST /competitions/{id}/feedback`，成功后提示已提交
- [ ] 导师检索：`GET /mentors?q=研究方向&college=…`
- [ ] 管理端：`/admin/feedback` 待办 → 打开 `competition.source_url` 复核 → PATCH 修正/上下架 → 关闭工单
- [ ] 令牌过期：401 → `/auth/refresh` 重试一次 → 仍失败重新游客登入
