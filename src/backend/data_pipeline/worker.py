"""Poll public notice indexes, extract changed competitions, and store structured rows."""

import argparse
from datetime import datetime, timedelta, timezone
from hashlib import sha256
import json
import os
from pathlib import Path
import time

import psycopg

from .ingestion import Artifact, Extraction, MAX_NOTICE_CHARS, Notice, call_model, check_evidence, write_competition
from .crawl_competitions import CONFIG, EXAM_CONFIG, collect_latest, collect_notices, fingerprint
from .storage import canonical_url


BEIJING = timezone(timedelta(hours=8))
DEFAULT_INTERVAL_HOURS = 6


class UnpublishableNotice(ValueError):
    pass


def next_run(now, interval_hours):
    local = now.astimezone(BEIJING)
    midnight = local.replace(hour=0, minute=0, second=0, microsecond=0)
    slots = int((local - midnight) // timedelta(hours=interval_hours)) + 1
    return midnight + timedelta(hours=slots * interval_hours)


def get_interval_hours():
    raw = (os.getenv("CRAWL_INTERVAL_HOURS") or str(DEFAULT_INTERVAL_HOURS)).strip()
    try:
        hours = int(raw)
    except ValueError:
        hours = 0
    if hours <= 0:
        raise ValueError("CRAWL_INTERVAL_HOURS 必须是正整数小时")
    return hours


def get_setting(name):
    file = os.getenv(name + "_FILE")
    value = Path(file).read_text(encoding="utf-8-sig").strip() if file else os.getenv(name, "").strip()
    if not value:
        raise ValueError(f"请在服务器配置 {name}_FILE 或 {name}")
    return value


def sync_category(cursor, url_hash, category):
    cursor.execute(
        "UPDATE competitions SET category = %s, updated_at = clock_timestamp() "
        "WHERE url_hash = %s AND category IS DISTINCT FROM %s "
        "AND NOT ('category' = ANY(manual_fields))",
        (category, url_hash, category),
    )


def persist_notice(cursor, source, entry, collected):
    title, body, url, attachment, _ = collected
    if len(body) > MAX_NOTICE_CHARS:
        raise ValueError("正文超过提取长度限制")
    cursor.execute("SELECT pg_try_advisory_xact_lock(hashtext(%s))", ("competition:" + source["id"],))
    if not cursor.fetchone()[0]:
        return "另一实例正在处理"
    cursor.execute(
        "SELECT rank_basis, notice_rank, source_url, fingerprint "
        "FROM competition_crawl_state WHERE source_id = %s",
        (source["id"],),
    )
    previous = cursor.fetchone()
    normalized_url = canonical_url(url)
    url_hash = sha256(url.encode("utf-8")).hexdigest()
    digest = fingerprint(body)
    if previous:
        if entry["rank_basis"] == "fallback" and previous[0] != "fallback":
            return "保留已同步的官网公告"
        if previous[0] == entry["rank_basis"] and previous[1] > entry["rank"]:
            return "已有更新的公告"
        if previous[2:] == (normalized_url, digest):
            sync_category(cursor, url_hash, source["category"])
            cursor.execute(
                "UPDATE competition_crawl_state SET rank_basis = %s, notice_rank = %s "
                "WHERE source_id = %s",
                (entry["rank_basis"], entry["rank"], source["id"]),
            )
            return "正文未变，跳过模型调用"

    notice = Notice(
        title=title,
        source_url=url,
        attachment_url=attachment,
        content_hash=sha256(body.encode("utf-8")).hexdigest(),
    )
    extraction = Extraction.model_validate_json(call_model(notice, body))
    if extraction.event_type != source["type"]:
        raise UnpublishableNotice("公告类型与配置不符")
    extraction = extraction.model_copy(update={"category": source["category"]})
    evidence_note = ""
    try:
        check_evidence(extraction, body)
    except ValueError:
        extraction = extraction.model_copy(update={
            "deadline": None, "deadline_precision": None, "deadline_evidence": None,
        })
        evidence_note = "，报名截止时间待确认"
    message = write_competition(cursor, Artifact(
        notice=notice, extraction=extraction, extraction_mode="model",
    )) + evidence_note
    sync_category(cursor, url_hash, source["category"])
    cursor.execute(
        """
        INSERT INTO competition_crawl_state (source_id, rank_basis, notice_rank, source_url, fingerprint)
        VALUES (%s, %s, %s, %s, %s)
        ON CONFLICT (source_id) DO UPDATE SET
            rank_basis = EXCLUDED.rank_basis,
            notice_rank = EXCLUDED.notice_rank,
            source_url = EXCLUDED.source_url,
            fingerprint = EXCLUDED.fingerprint
        """,
        (source["id"], entry["rank_basis"], entry["rank"], normalized_url, digest),
    )
    return message


def sync_source(source, dsn):
    for entry, collected in collect_notices(source):
        try:
            with psycopg.connect(dsn, connect_timeout=5) as connection, connection.cursor() as cursor:
                return persist_notice(cursor, source, entry, collected)
        except UnpublishableNotice:
            continue
    raise UnpublishableNotice("候选公告均不符合配置的赛事或考试类型")


def run_cycle(sources, dsn):
    failures = 0
    print(f"{datetime.now(timezone.utc).isoformat()} 检查 {len(sources)} 个公告栏", flush=True)
    for source in sources:
        try:
            if dsn is None:
                _, collected = collect_latest(source)
                message = f"检查通过，正文 {len(collected[1])} 字符"
            else:
                message = sync_source(source, dsn)
        except psycopg.Error as exc:
            message = f"数据库失败：{type(exc).__name__}"
            failures += 1
        except Exception as exc:
            message = f"采集或提取失败：{type(exc).__name__}"
            if isinstance(exc, ValueError) and not hasattr(exc, "errors"):
                message += f" · {exc}"
            failures += 1
        print(f"{source['id']}: {message}", flush=True)
    return 1 if failures else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", action="store_true", help="只验证抓取，跳过模型调用和数据库")
    mode.add_argument("--once", action="store_true", help="执行一轮真实采集和入库")
    args = parser.parse_args()
    sources = [
        source
        for config in (CONFIG, EXAM_CONFIG)
        for source in json.loads(config.read_text(encoding="utf-8"))
        if source.get("index") and source["type"] in {"competition", "exam"}
    ]
    if args.check:
        return run_cycle(sources, None)
    try:
        dsn = get_setting("INGESTION_DATABASE_URL")
        os.environ["DEEPSEEK_API_KEY"] = get_setting("DEEPSEEK_API_KEY")
    except (OSError, ValueError) as exc:
        print(f"配置错误：{exc}", flush=True)
        return 2

    if args.once:
        return run_cycle(sources, dsn)
    try:
        interval = get_interval_hours()
    except ValueError as exc:
        print(f"配置错误：{exc}", flush=True)
        return 2
    while True:
        scheduled = next_run(datetime.now(BEIJING), interval)
        print(f"下次自动采集：{scheduled.isoformat()}（每 {interval} 小时）", flush=True)
        while (remaining := (scheduled - datetime.now(BEIJING)).total_seconds()) > 0:
            time.sleep(min(remaining, 60))
        run_cycle(sources, dsn)


if __name__ == "__main__":
    raise SystemExit(main())
