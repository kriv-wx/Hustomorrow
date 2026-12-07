# 实现说明

| 目录 | 负责人 | 内容 |
| --- | --- | --- |
| `backend/` | 后端 A、B | 共用一个 FastAPI 工程。A 负责运行环境、数据库连接、认证和订阅，B 负责采集、赛事、导师和纠错。 |
| `android-app/` | Android 组 | 学生端工程入口。 |
| `admin-web/` | Web 组 | 管理端工程入口。 |

## 当前代码

`backend/crawler/` 包含五个公告采集入口和一个公共模块。HTML 脚本用 BeautifulSoup 提取并校验公告正文。蓝桥杯脚本从官网通知找到 PDF 附件，用 pypdf 提取赛程文本。各入口可单独执行，结果保存为 UTF-8 文件。

自动调度、LLM 提取、数据库入库及线上 API 是后续集成项。运行命令见 [根目录 README](../README.md)。
