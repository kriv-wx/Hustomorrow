# 业务数据流

各模块入口见[源代码说明](../src/README.md)，服务连接方式、端口和代理配置见[项目部署说明](../README.md#网络层)。

## 公告采集与发布

```mermaid
flowchart LR
    Sources["赛事官网与报名门户"] --> Worker["赛事和考试 Worker"]
    Worker --> State[("competition_crawl_state")]
    Worker --> Published[("competitions")]
    Web["Web 管理端"] -->|纠错、发布或下架| API["FastAPI"]
    API <-->|查询和更新| Published
    API -->|已发布列表和详情| App["Android App"]
    App -->|纠错反馈| API
```

Worker 根据来源配置选择公告，校验模型结果并在同一数据库事务更新赛事和采集状态。学生端仅通过 API 获取已发布记录。管理员的更正记录保存在 `admin_logs`。导师目录走单独的分学院快照和种子导入流程，详见[采集管线](../src/backend/data_pipeline/README.md)。

## 邮箱会话与组队

```mermaid
sequenceDiagram
    participant App as Android App
    participant Auth as Supabase Auth
    participant API as FastAPI
    participant DB as PostgreSQL

    App->>API: 设备 ID 创建游客会话
    App->>Auth: 发出并验证邮箱验证码
    App->>API: POST /auth/exchange
    API->>Auth: 校验 access token
    API->>DB: 查询或绑定已认证用户
    API-->>App: 返回业务访问令牌与刷新令牌
    App->>API: 创建队伍与发布招募
    API->>DB: 校验权限和赛事后保存
    App->>API: 发起或处理申请
    API->>DB: 事务内核对截止时间、岗位与容量
```

队伍实体存储成员和比赛结束日期，招募帖存储岗位、容量和招募截止时间。队长填写的赛后日期由 App 转换为本地提醒时间。详细字段见 [API 契约](../src/backend/API_CONTRACT.md)。

## 学院与用户统计

学院选项来自 `college_options`，App 用于资料、导师和组织筛选，管理端也用于录入组织。组织使用 `GET /options` 的 `club_colleges`。管理员的邮箱注册统计由邮箱验证状态及 Supabase 身份映射得出，按用户去重。

| 表 | 数据 |
| --- | --- |
| `users`、`external_identities` | 用户资料和 Supabase 或游客身份映射 |
| `competitions`、`competition_crawl_state` | 赛事、考试及定时采集状态 |
| `mentors`、`clubs`、`college_options` | 导师、组织及学院资料 |
| `teams`、`team_memberships` | 队伍看板、赛后日期和成员 |
| `team_recruitments`、`team_responses` | 招募帖和入队申请 |
| `competition_subscriptions`、`user_follows` | 赛事订阅和资料关注 |
| `competition_feedback`、`admin_logs` | 纠错工单与管理审计 |
