# 数据采集与入库

赛事公告定时同步到 FastAPI 使用的 PostgreSQL。导师按学院按需采集，先生成快照再导入。社团由 Web 管理端维护，App 读取已发布记录。

| 路径 | 职责 |
| --- | --- |
| `worker.py` | 轮询官网索引、提取变更公告并写入 PostgreSQL |
| `crawl_competitions.py`、`storage.py` | 获取 HTML、PDF 或 docx 正文，也可将快照和 SQLite 状态保存到本地 |
| `ingestion.py` | 提取结构化字段，校验原文证据，写入赛事表 |
| `mentors.py` | 从院系列表获取个人主页，按学院生成并合并快照 |
| `config/competitions.json`、`config/exams.json` | 18 个竞赛和 2 项考试的轮询配置 |
| `config/reference_sources.json` | 12 个竞赛的固定参考来源，供单独运行完整采集时使用 |
| `config/mentors.json` | 学院及师资来源配置 |
| `seed/`、`data/` | 可随仓库分发的种子和本地生成的中间产物。`data/` 由 Git 忽略 |

## 自动同步赛事

```text
官网列表或配置的官方备用公告
  → 抓取正文，按来源和正文指纹跳过重复
  → 提取、校验赛事字段和截止时间证据
  → 写入 competitions 和 competition_crawl_state
  → FastAPI 读取 published 记录
  → App 展示竞赛或考试
```

`index` 描述网页或官方订阅接口的列表地址、筛选规则和排序方式。Worker 过滤成绩、公示和获奖名单等候选标题，可按来源的 `poll_fallback` 尝试官方备用公告。竞赛或考试分类与配置一致并通过校验后才自动发布。证据无法核验时保留公告并将报名时间设为待确认。仅有日期时用北京时间当天 23:59，原文明确给出时刻时使用该时刻。四六级和软考优先使用湖北考区的报名信息。

同一来源的官网链接和正文未变时跳过模型调用。事务更新赛事与采集状态，保留管理员标记的人工字段。配置中的 18 个竞赛指轮询来源数，数据库记录数会随届次、公告更新及下架而变化。

## 服务器部署

先按[项目部署说明](../../../README.md#服务器部署)启动后端 Compose，等待 API 容器完成迁移并就绪。只演示 App 和 Web 时可以直接导入仓库种子。需要定时抓取赛事时，再启动 Worker。默认在 `src/backend/.secrets/deepseek_key` 和 `src/backend/.secrets/database_url` 分别存放模型密钥和 Worker 数据库连接串。也可通过 `DEEPSEEK_KEY_FILE`、`INGESTION_DATABASE_FILE` 指向其他私有文件。

容器与 PostgreSQL 使用同一个 Compose 网络时，连接串格式为 `postgresql://<用户>:<密码>@postgres:5432/<库名>`。数据库凭据中的保留字符需按 URL 编码。`LLM_PROVIDER` 默认 `deepseek`，也支持 `ppio`。需要指定模型时设置 `DEEPSEEK_MODEL`。默认每 6 小时在北京时间 00、06、12、18 点轮询，可调整 `CRAWL_INTERVAL_HOURS`。

在仓库根目录运行以下命令。首次验证可先执行 `--check`，随后用 `--once` 跑实际提取和入库。

```sh
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml -f src/backend/compose.worker.yaml run --rm --build competition-worker --check
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml -f src/backend/compose.worker.yaml run --rm competition-worker --once
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml -f src/backend/compose.worker.yaml up -d competition-worker
docker compose --env-file src/backend/.env -f src/backend/docker-compose.yml -f src/backend/compose.worker.yaml logs --tail=100 competition-worker
```

`--check` 仅检查抓取，不访问数据库或模型。`--once` 调用模型并写入数据库。单独启动 Worker 时，在进程环境设置 `DEEPSEEK_API_KEY` 和 `INGESTION_DATABASE_URL`，或使用其 `_FILE` 形式。

## 核对同步结果

1. 看 Worker 日志，按 `source_id` 核对轮询成功、正文未变和失败的来源。对曾成功入库的来源，可在 `competition_crawl_state` 按 `source_id` 查询当前公告链接。
2. 在数据库 `competitions` 中按公告的 `source_url` 查看 `event_type`、`visibility_status`、`deadline`。管理端可复核未发布和下架记录。
3. 请求 `GET /api/v1/competitions?event_type=competition&page=1&page_size=50`，对比已发布结果，按分页继续核对。考试把 `event_type` 改为 `exam`。在 App 清除筛选后打开对应列表和详情，确认标题、原文链接和报名状态。

可在目标数据库执行下列只读查询。种子导入只写业务记录，因此需要结合采集状态和运行日志确认 Worker 实际处理的来源。

```sql
SELECT source_id, source_url FROM competition_crawl_state ORDER BY source_id;
SELECT event_type, visibility_status, count(*)
FROM competitions
GROUP BY event_type, visibility_status
ORDER BY event_type, visibility_status;
```

## 本地调试与单条公告

在根目录的虚拟环境安装 `src/backend/requirements-ingestion.txt`。按需从 `src/backend/.env.ingestion.example` 创建 `.env.ingestion`，配置模型密钥及目标数据库 DSN。以下命令从 `src/backend` 运行，示例的 `python` 指已激活的虚拟环境。

```sh
python -m data_pipeline.worker --check
python -m data_pipeline.crawl_competitions challenge_entrepreneurship --latest-only
python -m data_pipeline.ingestion extract data_pipeline/data/txt/latest/challenge_entrepreneurship.txt --out data_pipeline/data/extractions/challenge_entrepreneurship.json
python -m data_pipeline.ingestion import data_pipeline/data/txt/latest/challenge_entrepreneurship.txt data_pipeline/data/extractions/challenge_entrepreneurship.json
```

去掉 `--latest-only` 且不限定来源 ID 时会同时抓取固定参考来源。导入会校验 TXT 与 JSON 的来源和正文指纹。离线时可为 `extract` 提供 `--model-response`，样例须通过 `--allow-fixture` 导入验证库，状态为 `unpublished`。独立的旧预览库配置 `compose.ingestion.yaml` 也使用主机的 `55432`，启动前确认端口和目标库。

## 导师快照

院系名称对齐学校院系设置。计算机科学与技术学院和机械科学与工程学院沿用各自的师资来源，其余来源按配置抓取公开的教师或导师主页。各学院统一使用 `name`、`college`、`research_direction`、`profile_url`、`source`、`fetched_at` 和 `extraction_mode`，按主页 URL 去重。无公开依据时研究方向留空。

从 `src/backend` 运行以下命令。`--limit` 为抽样模式，输出样本。全量和补抓生成 `data/mentors/` 中间快照以及仓库中的 `seed/mentors.json`，复核后再导入。

```sh
python -m data_pipeline.mentors --only hust_aia --limit 5 --no-llm
python -m data_pipeline.mentors --missing-only --no-llm
python -m app.scripts.import_seed
```

种子导入命令同时处理赛事、导师和社团。API 镜像在构建时复制种子文件。如果通过 API 容器导入更新后的快照，先用 `up -d --build --wait` 更新 API 镜像和容器，再执行[种子导入命令](../../../README.md#1-配置并启动-api)。学院命名与数据核对可参考[华中科技大学院系设置](https://www.hust.edu.cn/yxsz.htm)和[学校教师主页](https://faculty.hust.edu.cn/xy_list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1031)。
