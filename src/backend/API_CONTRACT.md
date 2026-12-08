# Hustomorrow 后端 API 设计文档（App / Web 管理端契约）

版本 v1 · 基于 `feat/backend-data-layer` 当前实现 · 以 FastAPI Swagger `/docs` 为最终事实来源

> 使用方：Android 学生端（`src/android-app`）、Web 管理端（`src/admin-web`）。文档按「App 业务流」与「管理端业务流」组织，覆盖全部已实现接口、请求/响应、权限、错误码与后端业务逻辑规则。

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
| GET | `/clubs` | 公开 | 列表（**仅 `status=published`**），支持 `q` 与 `category` |

- 参数：`category`、`page`、`page_size`；按 `sort_order` 升序。
- 响应项 `ClubOut`：`{id, slug, name, category, college, summary, description, official_url, logo_url, sort_order}`。
- draft/hidden 社团对学生不可见（由管理端发布，见 §7）。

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
- 不接 App 时：`POST /auth/guest`（Swagger 里直接调）即可拿到游客令牌走完整业务流；管理端用 `mint_admin_token`。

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
