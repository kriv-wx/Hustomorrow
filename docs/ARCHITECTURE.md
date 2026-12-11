# Hustomorrow 三端架构

## 总体结构

```mermaid
flowchart LR
    Student["Android App\nKotlin + Compose"] -->|HTTPS / JSON| API["FastAPI\n/api/v1"]
    Admin["Web 管理端\nReact + Vite"] -->|管理员 Token + JSON| API
    API --> PG[("PostgreSQL\n业务数据与配置")]
    API --> Redis[("Redis\n健康检查/缓存预留")]
    Worker["数据采集 Worker\n赛事/考试/导师"] --> PG
    AppAuth["Supabase Auth\n邮箱验证码"] --> Student
    Student -->|OTP / access token| AppAuth
    API -->|验证 Supabase access token| AppAuth
```

## 三端职责

| 端 | 入口 | 职责 |
|---|---|---|
| Android | `src/android-app/` | 学生浏览、订阅、关注、纠错、邮箱登录、提醒、组队发布/回应/入队；“我的”使用侧边栏 |
| FastAPI | `src/backend/` | 认证、数据校验、权限、组队状态机、事务、学院配置、统计和公开 API |
| Web 管理端 | `src/admin-web/` | 社团维护、赛事反馈处理、用户注册监测、学院选项配置 |
| 数据采集 | `src/backend/data_pipeline/` | 抓取赛事/考试公告和导师公开资料，校验后写入 PostgreSQL |

## 关键业务链路

### 组队

```mermaid
sequenceDiagram
    participant O as 组队发布者
    participant A as App
    participant B as FastAPI
    participant D as PostgreSQL
    participant R as 回应者

    O->>A: 选择赛事库赛事并发布邀请
    A->>B: POST /team-recruitments
    B->>D: 校验赛事已发布，写入邀请
    R->>A: 填写个人信息与 QQ/微信
    A->>B: POST /team-recruitments/{id}/responses
    B->>D: 行锁检查容量并写入 pending 回应
    O->>A: 查看回应详情
    A->>B: GET /team-recruitments/{id}/responses
    O->>A: 线下 QQ 沟通后邀请入队
    A->>B: POST .../responses/{response_id}/accept
    B->>D: 事务内接受并检查满员
    alt 达到目标人数
        B->>D: 邀请状态改为 full
    end
    O->>A: 或浏览个人简历并发出队伍邀请
    A->>B: POST /player-resumes/{id}/invitations
    B->>D: 保存邀请并检查赛事、岗位和截止时间
```

### 学院配置

```mermaid
flowchart LR
    Admin["管理员新增/启停学院"] --> DB[("college_options")]
    DB --> Options["GET /api/v1/options"]
    Options --> App["App 注册/资料学院选择"]
    Options --> Mentor["App 导师学院选择入口"]
    Mentor --> MentorAPI["GET /mentors?college=..."]
```

### 用户监测

```mermaid
flowchart LR
    Users[("users")] --> Stats["GET /admin/users/stats"]
    Stats --> Web["Web 用户监测页"]
```

## 数据表边界

| 表 | 用途 |
|---|---|
| `users` / `external_identities` | 本地用户、Supabase/游客身份映射 |
| `competitions` | 赛事/考试主数据 |
| `mentors` / `clubs` | 导师与学生组织资料 |
| `team_recruitments` | 组队邀请、联系方式、人数与状态 |
| `team_responses` | 回应人个人信息、联系方式与审核状态 |
| `college_options` | App 动态学院选项 |
| `competition_subscriptions` / `user_follows` | 订阅与关注 |
| `competition_feedback` / `admin_logs` | 纠错工单和管理审计 |

## 组队状态

```text
邀请：open -> full
回应：pending -> accepted / rejected / withdrawn
```

目标人数包含发布者本人。后端使用数据库行锁和事务，在回应与接受入队时再次检查容量，避免并发超员。

## 部署建议

- 开发：FastAPI `:8000`，Vite 管理端 `:5173`，Android 通过模拟器 `10.0.2.2` 或局域网 IP 连接。
- 生产：FastAPI、PostgreSQL、Redis 和静态 Web 构建部署到可公网访问的服务器；Android 使用公网 HTTPS API 地址。
- Supabase 只承载邮箱认证；Hustomorrow 用户资料、组队和业务数据保存在自己的 PostgreSQL。
