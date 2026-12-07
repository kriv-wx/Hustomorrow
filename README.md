# Hustomorrow 校园赛事与导师信息平台

Hustomorrow 面向高校学生，汇总赛事通知、报名截止时间和导师信息。产品需求见 [PRD](product/README.md)，已实现功能及代码分工见 [实现说明](src/README.md)。

## 本地运行

当前仓库可运行官网公告采集脚本。建议使用 Python 3.14。以下命令从仓库根目录在 Windows PowerShell 执行。

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements-crawler.txt
.\.venv\Scripts\python.exe src/backend/crawler/challenge_cup_crawler.py
```

脚本需要访问公告官网，成功后将 UTF-8 文本写到 `src/backend/crawler/crawler_results/`。失败时请查看终端显示的来源和错误。

## 部署状态

FastAPI、PostgreSQL、Redis、Android 和 Web 管理端将在对应模块提交后补充部署与联调步骤。
