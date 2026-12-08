# Hustomorrow 校园赛事与导师信息平台

Hustomorrow 面向高校学生，汇总赛事通知、报名截止时间和导师信息。产品需求见 [PRD](product/README.md)，已实现功能及代码分工见 [实现说明](src/README.md)。

## 本地运行

当前仓库可运行官网公告采集脚本。建议使用 Python 3.14。以下命令从仓库根目录在 Windows PowerShell 执行。

**队友接入**（Android / Web 开发）：见 [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md) —— clone 后本地起后端（含 378 导师 + 3 社团 + 9 赛事种子）、打开 App、连接共享后端（本地 / 热点 / 隧道）。

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements-scraping.txt
.\.venv\Scripts\python.exe src/backend/data_pipeline/crawl_competitions.py challenge_entrepreneurship --latest-only
```

脚本需要访问公告官网，成功后将最新通知写入 `src/backend/data_pipeline/data/txt/latest/`。赛事名单、批量采集、去重、定时任务和入库见 [采集与入库说明](src/backend/data_pipeline/README.md)。

## 部署状态

FastAPI、PostgreSQL、Redis、Android 和 Web 管理端将在对应模块提交后补充部署与联调步骤。
