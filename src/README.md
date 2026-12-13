# 源代码与实现说明

| 模块 | 入口 | 主要职责 |
| --- | --- | --- |
| [Android 学生端](android-app/README.md) | `android-app/app/src/main/` | Kotlin / Compose 页面、状态管理、API 会话、本地提醒 |
| [Web 管理端](admin-web/README.md) | `admin-web/src/` | 运营管理页面、后台表单、统计与审核 |
| [FastAPI 后端](backend/README.md) | `backend/app/main.py`、`backend/docker-compose.yml` | REST API、身份权限、业务事务、数据库迁移和容器运行 |
| [数据采集](backend/data_pipeline/README.md) | `backend/data_pipeline/worker.py`、`mentors.py` | 官网公告同步与导师快照 |

```text
src/
├── android-app/       Android Gradle 项目
├── admin-web/         Web 管理端及 Vite 配置
└── backend/
    ├── Dockerfile     FastAPI 镜像
    ├── app/           API 路由、校验、业务服务和 ORM 模型
    ├── migrations/    Alembic 数据库迁移
    ├── tests/         后端接口与采集兼容性测试
    └── data_pipeline/ 采集、配置和初始化种子
```

两个客户端共享 [API 契约](backend/API_CONTRACT.md)，API 与赛事 Worker 共享 PostgreSQL。学生端的赛事和组织列表通过 API 读取已发布的数据。修改 API 字段或权限时，检查 Android、Web 和种子导入或采集流程是否一致。数据库结构改动通过新的 Alembic 迁移交付。

Compose 启动 FastAPI、PostgreSQL 和 Redis，Web 和 Android 连接同一个 API。启动顺序见[本地部署](../README.md#本地部署)，真机分发见[发布体验 APK](../README.md#发布体验-apk)，关键业务链路见[系统架构](../docs/ARCHITECTURE.md)。
