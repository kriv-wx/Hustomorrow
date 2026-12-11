# 赛事采集与入库

本目录是赛事爬虫的完整任务目录：代码、赛事名单、运行数据和说明都在这里。流程是：

```
赛事/考试名单 → 定时抓取官网最新公告 → 保存 TXT → 大模型提取并校验 → JSON → PostgreSQL → 后端 API 返回 JSON（含官网原文链接）→ App / 管理端
```

## 目录结构

| 路径 | 内容 |
| --- | --- |
| `crawl_competitions.py` | 采集入口：读取名单，发现最新公告，提取正文（HTML / PDF / docx） |
| `storage.py` | 本地 TXT 与去重状态存储 |
| `ingestion.py` | 大模型提取、JSON 校验与 PostgreSQL 入库 |
| `mentors.py` | 导师库采集：列表页 → 个人主页 → 大模型精简研究方向 |
| `worker.py` | 服务器定时任务（默认每 6 小时） |
| `config/competitions.json` | **竞赛名单**：18 个自动轮询来源，增删赛事改这里 |
| `config/exams.json` | **考试名单**：四六级、软考 2 个自动轮询来源 |
| `config/mentors.json` | **导师来源**：学院师资页配置 |
| `config/clubs.schema.json` | **社团字段定义**：管理端表单与 App 展示字段 |
| `config/clubs.template.csv` | 社团批量导入模板 |
| `config/reference_sources.json` | 固定快照来源：12 个竞赛，不参与定时轮询 |
| `seed/mentors.json` | 导师数据快照（提交到仓库，供 App/演示直接使用） |
| `seed/clubs.json` | 社团示例数据（草稿状态，正式数据由管理端录入） |
| `data/mentors/` | 每次导师刷新的分学院 JSON（`data/` 由 Git 忽略） |
| `data/txt/latest/` | 各来源最新公告正文（`data/` 由 Git 忽略） |
| `data/txt/reference/` | 固定来源快照 |
| `data/extractions/` | 大模型提取后的 JSON |
| `data/state.sqlite3` | 去重与排序状态 |

## 数据产物

`data/txt/latest/{source_id}.txt` 是原始正文，前两行为标题和来源 URL。`data/extractions/{source_id}.json` 是交给后端/App 的结构化结果：

```json
{
  "notice": {
    "title": "官网公告标题",
    "source_url": "https://官网原文链接",
    "attachment_url": null,
    "content_hash": "..."
  },
  "extraction_mode": "model",
  "extraction": {
    "event_type": "competition",
    "title": "规范化赛事名称",
    "deadline": "2027-05-20T23:59:00+08:00",
    "deadline_precision": "date",
    "deadline_evidence": "报名截止时间为2027年5月20日",
    "target_colleges": [],
    "category": "电子类",
    "tags": [],
    "summary": "不超过 100 字"
  }
}
```

App 用 `notice.source_url` 打开官网原文，核对信息或向管理端提交纠错。`event_type` 为 `competition` 或 `exam`，App 可用它做「竞赛 / 考试」分栏；无法判断的公告为 `none`，不会入库。

## 一次性准备

从仓库根目录运行以下 PowerShell 命令。已有虚拟环境或配置文件时可沿用。

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements-ingestion.txt
Copy-Item src/backend/.env.ingestion.example src/backend/.env.ingestion
docker compose -p hustomorrow-ingestion -f src/backend/compose.ingestion.yaml up -d --wait
```

打开 `src/backend/.env.ingestion`，填写 `DEEPSEEK_API_KEY`。默认模型为 `deepseek-flash`。本地验证库绑定 `127.0.0.1:55432`，连接字符串已写在配置示例里。真实配置和生成文件由 Git 忽略。

## 赛事名单与采集

赛事名单在 `config/competitions.json`，考试名单在 `config/exams.json`，每项包含 ID、名称、官网、关键词和公告栏配置。带 `index` 的来源会轮询官方公告栏自动发现新通知；`index` 支持 `url`（或 `urls` 配多个列表页）、`links`、`link_pattern`、`title_pattern`，以及可选的 `selector`、`attachments`、`limit`、`rank_by`、`prefer_attachment`、`require_schedule`。`rank_by: "order"` 按公告栏自身排序（置顶优先），适用于没有独立日期/编号可排序的列表。官方 JSON 接口可通过 `feed` 适配，目前支持蓝桥杯、软考报名门户和医学创新大赛。

考试名单中，四六级接湖北省教育考试院四六级栏目，软考接全国报名门户的湖北考区报名窗口；原文若按省份给出不同报名时间，以湖北省为准，没有湖北信息时截止时间留空。

`config/reference_sources.json` 里的来源没有稳定列表接口（JavaScript 单页、扫描版 PDF 或图片正文），仅在完整采集时抓取固定快照，需要时再逐步升级为自动轮询。
采集默认使用浏览器 UA，遇到反爬挑战页或空响应会自动换用简单 UA 重试；限流和 5xx 会退避重试一次。公告正文在 HTML 中时直接提取；正文外链为 PDF 或 Word（docx）附件时自动下载并提取文本。`require_schedule: false` 用于官方通知本身不含「报名/截止 + 日期」句式的来源（如赛事规则页）。获奖、名单、公示、证书、成绩等结果类标题会被过滤，避免挤占最新通知的候选名额。

```powershell
$env:PYTHONUTF8 = '1'
# 完整采集：竞赛/考试名单 + 固定快照
.\.venv\Scripts\python.exe src/backend/data_pipeline/crawl_competitions.py
# 只轮询竞赛/考试名单里的公告栏
.\.venv\Scripts\python.exe src/backend/data_pipeline/crawl_competitions.py --latest-only
# 只检查指定赛事的最新通知
.\.venv\Scripts\python.exe src/backend/data_pipeline/crawl_competitions.py icpc cumcm --latest-only
```

`data/state.sqlite3` 只保留当前记录的去重与顺序信息。查不到新正文时保留现有公告，正文不变时不重写 TXT。完整采集也会更新固定来源快照，每个来源保留一份。

## 导师与实验室数据

导师库采用「一次性导入 + 学期级手动刷新」，不参与每 6 小时的公告轮询。联系方式统一使用官网个人主页链接：**不采集、不保存、不展示邮箱**，避免个人信息合规风险。按个人主页 URL 去重，同名教师不会合并。当前覆盖两个学院：

| 学院 | 来源 | 人数 |
| --- | --- | --- |
| 计算机科学与技术学院 | 学院教师名录 → `faculty.hust.edu.cn` 个人主页 | 147 |
| 机械科学与工程学院 | 学院教师名录 → 个人主页 | 231 |

每条记录字段：`name`、`college`、`research_direction`（大模型精简，≤80 字）、`profile_url`、`source`、`fetched_at`、`extraction_mode`。合并快照写入 `seed/mentors.json`，供后端导入和 App 展示；分学院明细在 `data/mentors/`。

```powershell
cd src/backend
# 刷新某个学院
.\.venv\Scripts\python.exe -m crawler.mentors --only hust_cs
# 只补跑未用上大模型或失败的记录，保留已有结果
.\.venv\Scripts\python.exe -m crawler.mentors --upgrade
```

调用大模型时限速 40 次/分钟（DeepSeek 默认上限 50），遇到 429 会退避重试；`--no-llm` 可用规则提取兜底。个人主页标注「暂无内容」的教师不会有研究方向。

## 社团模块（管理端维护）

社团不通过爬虫采集，数据由 Web 管理端写入 PostgreSQL，App 只读。字段定义见 `config/clubs.schema.json`，目前包含：

- **基本信息（必填）**：名称、类别、所属学院/指导单位、一句话简介、官网链接
- **展示信息（选填）**：详细介绍、Logo
- **系统字段（不由管理员填写）**：slug、状态、排序、更新时间、操作人

`seed/clubs.json` 是 3 条示例草稿，`config/clubs.template.csv` 是批量导入模板；正式数据通过管理端录入或导入后替换。App 端只调用 `GET /api/v1/clubs`，只返回 `status=published` 的记录。

不采集、不保存、不展示邮箱、手机号、成员名单等个人信息，联系方式统一使用 `official_url`。

## 导师学院扩展

`config/mentors.json` 当前覆盖计算机科学与技术学院、机械科学与工程学院、光电与集成学院、电气自动化学院、人工智能与自动化学院、能源与动力学院和同济医学院。

如果学校调整师资栏目 URL，先更新对应条目的 `list_url`、`list_selector` 和 `profile_selectors`，再按学院 ID 小规模验证：

```powershell
python data_pipeline/mentors.py --only hust_aia --limit 5 --no-llm
```

正式抓取应遵守目标网站访问规则，不绕过登录、验证码或访问控制。

## 服务器部署

服务器运行一个 `competition-worker` 容器，默认每 6 小时按北京时间整点（00/06/12/18）自动扫描竞赛与考试名单，可通过环境变量 `CRAWL_INTERVAL_HOURS` 调整间隔。容器启动后等待下一个时段，需要立即拉取时使用 `--once`。正文在内存中处理，PostgreSQL 保存结构化赛事、原文链接及每个来源的去重指纹。正文未变时跳过模型调用。容器不挂载 TXT 或 JSON 目录，也不对外开放端口。

1. A、B 确认 `competitions` 与 API 共用同一张表，将 `ingestion.preview.sql` 的赛事字段和 `worker_state.sql` 的去重表纳入正式 Alembic 迁移。先执行迁移。
2. 团队确定 DeepSeek API 的账单负责人，给本项目创建单独的 Key。默认将密钥和数据库连接串分别放在服务器私有文件 `src/backend/.secrets/deepseek_key` 和 `src/backend/.secrets/database_url`。也可设置 `DEEPSEEK_KEY_FILE` 和 `INGESTION_DATABASE_FILE` 指向仓库外的私有文件。数据库连接串须从容器可达，使用同一 Compose 网络时用数据库服务名。
3. 从服务器的仓库根目录启动 Worker。如果数据库由 A 的 Compose 管理，把 Worker 的 Compose 文件作为同一项目的附加文件加载。独立部署时提供 Worker 可访问的 PostgreSQL 地址。

```sh
docker compose -f src/backend/compose.worker.yaml run --rm --build competition-worker --once
docker compose -f src/backend/compose.worker.yaml up -d competition-worker
docker compose -f src/backend/compose.worker.yaml logs --tail=100 competition-worker
```

`CRAWL_INTERVAL_HOURS` 默认 6，调整后需重建容器生效，例如 `CRAWL_INTERVAL_HOURS=12 docker compose -f src/backend/compose.worker.yaml up -d competition-worker`。

`--once` 会使用配置的模型服务并写入数据库。测试官网抓取可在 `src/backend` 目录运行 `python -m data_pipeline.worker --check`，此模式只检查采集，不调用模型或连接数据库。当前 18 个竞赛和 2 项考试已接入公告栏；其余 12 个竞赛来源的官网只有 JavaScript 单页、扫描版 PDF 或图片正文，暂保留固定快照。日志按 5 MiB、两份滚动保留。

## 单条公告的采集、提取与入库

以挑战杯公开通知为例，按顺序运行，每一步成功后再继续。

```powershell
$python = '.\.venv\Scripts\python.exe'
$txt = 'src/backend/data_pipeline/data/txt/latest/challenge_entrepreneurship.txt'
$json = 'src/backend/data_pipeline/data/extractions/challenge_entrepreneurship.json'
& $python src/backend/data_pipeline/crawl_competitions.py challenge_entrepreneurship --latest-only
& $python src/backend/data_pipeline/ingestion.py extract $txt --out $json
& $python src/backend/data_pipeline/ingestion.py import $txt $json
docker compose -p hustomorrow-ingestion -f src/backend/compose.ingestion.yaml exec -T postgres psql -U ingestion -d ingestion -c "SELECT id, title, deadline, visibility_status, extraction_mode FROM competitions;"
```

`extract` 发送标题和正文，来源 URL 与附件信息从采集结果读取。程序校验名称、分类、摘要等字段。报名截止必须有原文证据：原文写明截止时刻时精度为 `datetime`；原文只写日期时精度为 `date`，截止时间取当天 23:59（北京时间）；原文用「9月14日10:00至9月23日17:00」这类未写年份的时间段时，从公告标题或正文推断年份，并取区间结束时间作为截止；年份不明、各校不同或原文未提及时 `deadline` 为空，App 显示「截止时间待确认」。导入时若 TXT 与 JSON 的来源或正文指纹不一致，会要求重新提取。`event_type` 为 `none` 的公告跳过。相同来源重复导入只保留一行，正文变化时提示复核，已有正式记录的字段保留管理员修改。

在无密钥环境，可为 `extract` 加 `--model-response <手工JSON样例>` 验证后续流程。样例进入 JSON 后标记为 `fixture`，必须用 `import ... --allow-fixture` 才能写入验证库，写入时状态为 `unpublished`。正常模型结果可替换同一来源的离线样例。

## 与 A 联调

`ingestion.preview.sql` 是隔离验证库的建表脚本。A、B 后续共同确认正式数据库字段，把表结构纳入 Alembic 迁移，再让采集导入和赛事查询使用统一的表。`competitions` 表包含 `event_type`（`competition` / `exam`）和 `deadline_precision`（`datetime` / `date`），迁移须一并纳入；赛事查询接口建议返回 `event_type` 供 App 做「竞赛 / 考试」分栏，并由 `deadline` 与当前时间在查询时计算「报名中 / 已截止 / 待确认」状态，不要在库中存储易过期的布尔字段。建表脚本变更后，已有验证库需先执行 `docker compose -p hustomorrow-ingestion -f src/backend/compose.ingestion.yaml down -v` 清理数据卷再启动。服务器 Worker 已接上 DeepSeek 提取和数据库导入，实际发布前需配置服务器凭证并验证正式迁移。
