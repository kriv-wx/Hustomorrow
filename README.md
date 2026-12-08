# Hustomorrow 校园赛事与导师信息平台

Hustomorrow 面向高校学生，汇总赛事通知、报名截止时间和导师信息。产品需求见 [PRD](product/README.md)，已实现功能及代码分工见 [实现说明](src/README.md)。

## 本地运行

首次克隆请读 [使用前必看](使用前必看.md)。文档包含环境安装、配置文件、数据库迁移、FastAPI、Web 管理端、Android 模拟器和 GitHub 提交流程。

## 项目目录

| 目录 | 内容 |
| --- | --- |
| [`src/android-app/`](src/android-app/README.md) | Android 学生端，使用 Android Studio 打开此目录 |
| [`src/admin-web/`](src/admin-web/README.md) | React 管理端，负责社团录入和赛事反馈处理 |
| [`src/backend/`](src/backend/README.md) | FastAPI、PostgreSQL 和 Redis 的 Compose 配置、Alembic 迁移及测试 |
| [`src/backend/data_pipeline/`](src/backend/data_pipeline/README.md) | 公告采集、数据入库与可选的演示数据 |
| [`docs/`](docs/DEVELOPER_GUIDE.md) | 团队开发和设备联调指南 |
| [`product/`](product/README.md) | 产品需求 |
