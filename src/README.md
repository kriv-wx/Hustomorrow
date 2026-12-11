# 实现说明

| 目录 | 负责人 | 内容 |
| --- | --- | --- |
| [`backend/`](backend/README.md) | 后端 A、B | 共用一个 FastAPI 工程。A 负责运行环境、数据库连接、认证和订阅，B 负责采集、赛事、导师和纠错。 |
| [`android-app/`](android-app/README.md) | Android 组 | 学生端工程，使用 Kotlin、Jetpack Compose 和 MVVM。 |
| [`admin-web/`](admin-web/README.md) | Web 组 | 管理端工程，使用 React、TypeScript、Vite 和 Ant Design。 |

## 当前三端能力

- Android：赛事、导师、团队、发现/组队、订阅关注、邮箱登录、提醒、深色模式和“我的”侧边栏。
- FastAPI：认证、个人资料、赛事、导师、社团、纠错、真实组队邀请与回应、管理员统计和动态学院选项。
- Web 管理端：社团、反馈、用户注册监测、学院选项维护。

三端数据流、职责边界和部署结构见 [项目架构图](../docs/ARCHITECTURE.md)。

## 当前代码

`backend/data_pipeline/crawl_competitions.py` 是统一采集入口，可按 ID 选取来源。竞赛名单在 `backend/data_pipeline/config/competitions.json`，考试名单在 `backend/data_pipeline/config/exams.json`，固定快照来源在 `backend/data_pipeline/config/reference_sources.json`。HTML 公告用 BeautifulSoup 提取，PDF 附件用 pypdf 提取，Word（docx）附件用标准库解包读取正文，结果保存为 UTF-8 文件。

服务器采集 Worker 定期扫描赛事名单中已接入公告栏的来源，校验模型结果后写入 PostgreSQL。导师库用 `backend/data_pipeline/mentors.py` 一次性采集，快照在 `backend/data_pipeline/seed/mentors.json`。开发时可手工按单条公告验证。运行命令见 [使用前必看](../使用前必看.md)。

赛事公告的 TXT、JSON 与 PostgreSQL 验证步骤见 [采集与入库说明](backend/data_pipeline/README.md)。
