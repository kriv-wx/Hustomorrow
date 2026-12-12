import os
from datetime import datetime
from hashlib import sha256
import json
from pathlib import Path
import subprocess
import sys
from urllib.parse import urlsplit

import psycopg
from psycopg import sql
import pytest
from sqlalchemy import create_engine, select
from sqlalchemy.orm import Session


BACKEND = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BACKEND))

from data_pipeline.ingestion import Artifact, Extraction, Notice, check_evidence, write_competition  # noqa: E402
from data_pipeline import mentors as mentor_pipeline  # noqa: E402
from data_pipeline import worker  # noqa: E402
from app.models import Competition  # noqa: E402
from app.services.competition import get_published, list_competitions  # noqa: E402
from app.services.seed import import_competitions  # noqa: E402


def test_mentor_pipeline_follows_public_directory_pages(monkeypatch) -> None:
    seen = []

    def download(url):
        page = len(seen) + 1
        assert f"pageindex={page}" in url
        seen.append(url)
        teacher = {
            "name": f"导师{page}", "gtutor": "研究生导师" if page == 1 else "",
            "doctorTutor": "博士生导师" if page == 2 else "",
            "url": f"http://faculty.hust.edu.cn/t{page}/zh_CN/index.htm",
        }
        teachers = [teacher]
        if page == 1:
            teachers.append({"name": "普通教师", "url": "https://faculty.hust.edu.cn/staff/zh_CN/index.htm"})
        return json.dumps({
            "pageindex": page, "totalpage": 2, "totalnum": 3, "teacherData": teachers,
        }).encode(), url, "utf-8"

    monkeypatch.setattr(mentor_pipeline, "download", download)
    assert mentor_pipeline.collect_directory_teachers(2264) == {
        "https://faculty.hust.edu.cn/t1/zh_CN/index.htm": "导师1",
        "https://faculty.hust.edu.cn/t2/zh_CN/index.htm": "导师2",
    }


def test_mentor_pipeline_preserves_seed_when_only_one_college_is_crawled(tmp_path, monkeypatch) -> None:
    monkeypatch.setattr(mentor_pipeline, "DATA", tmp_path)
    monkeypatch.setattr(mentor_pipeline, "SEED", tmp_path / "seed.json")
    old = {"college": "计算机科学与技术学院", "name": "甲", "profile_url": "https://faculty.hust.edu.cn/a"}
    new = {"college": "物理学院", "name": "乙", "profile_url": "https://faculty.hust.edu.cn/b"}
    mentor_pipeline.write_json(tmp_path / "phys.json", [new])
    assert mentor_pipeline.combine([{"id": "phys", "college": "物理学院"}], [old]) == [old, new]


RAW_DSN = os.getenv(
    "TEST_DATABASE_URL",
    "postgresql://ingestion:local-ingestion-only@127.0.0.1:55432/ingestion_test",
)
TEST_DSN = RAW_DSN.replace("postgresql+psycopg://", "postgresql://", 1)
TEST_DB = urlsplit(TEST_DSN).path.lstrip("/") or "ingestion_test"
ADMIN_DSN = TEST_DSN.rsplit("/", 1)[0] + "/postgres"


@pytest.fixture(scope="session")
def migrated_db() -> str:
    try:
        with psycopg.connect(ADMIN_DSN, autocommit=True, connect_timeout=3) as conn:
            exists = conn.execute(
                "SELECT 1 FROM pg_database WHERE datname = %s", (TEST_DB,)
            ).fetchone()
            if not exists:
                conn.execute(
                    sql.SQL("CREATE DATABASE {}").format(sql.Identifier(TEST_DB))
                )
    except Exception as exc:  # noqa: BLE001 - skip when no local database
        pytest.skip(f"PostgreSQL unavailable for pipeline compatibility test: {exc}")

    env = os.environ.copy()
    env["DATABASE_URL"] = TEST_DSN.replace("postgresql://", "postgresql+psycopg://", 1)
    result = subprocess.run(
        [
            sys.executable,
            "-m",
            "alembic",
            "-c",
            str(BACKEND / "alembic.ini"),
            "upgrade",
            "head",
        ],
        cwd=BACKEND,
        env=env,
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        pytest.fail(f"alembic upgrade failed:\n{result.stdout}\n{result.stderr}")

    with psycopg.connect(TEST_DSN) as conn:
        conn.execute("TRUNCATE competitions, competition_crawl_state, admin_logs RESTART IDENTITY CASCADE")
        conn.commit()
    return TEST_DSN


def test_worker_keeps_verified_notice_when_deadline_is_unverified(migrated_db, monkeypatch) -> None:
    source = {"id": "test_unverified_deadline", "type": "competition", "category": "学科竞赛"}
    entry = {"rank": 1, "rank_basis": "schedule:test"}
    url = "https://example.com/unverified-deadline"
    collected = ("测试大赛", "测试大赛将于五月举行，报名安排另行公布。", url, None, "html")
    response = {
        "event_type": "competition", "title": "测试大赛", "category": "未知分类",
        "summary": "测试大赛的官方公告。", "deadline": "2026-04-30T23:59:00+08:00",
        "deadline_precision": "date", "deadline_evidence": "报名截止时间为2026年4月30日",
    }
    monkeypatch.setattr(worker, "call_model", lambda *_: json.dumps(response))
    with psycopg.connect(migrated_db) as db, db.cursor() as cursor:
        try:
            assert "报名截止时间待确认" in worker.persist_notice(cursor, source, entry, collected)
            assert cursor.execute(
                "SELECT visibility_status, category, deadline, deadline_evidence FROM competitions WHERE source_url = %s", (url,),
            ).fetchone() == ("published", "学科竞赛", None, None)
            assert "正文未变" in worker.persist_notice(cursor, source, entry, collected)
        finally:
            db.rollback()


def test_competitions_schema_contract(migrated_db: str) -> None:
    required = {
        "id",
        "event_type",
        "title",
        "deadline",
        "deadline_precision",
        "deadline_evidence",
        "target_colleges",
        "category",
        "tags",
        "summary",
        "source_url",
        "source_title",
        "attachment_url",
        "url_hash",
        "content_hash",
        "visibility_status",
        "extraction_mode",
        "created_at",
    }
    with psycopg.connect(migrated_db) as conn:
        columns = {
            row[0]
            for row in conn.execute(
                "SELECT column_name FROM information_schema.columns "
                "WHERE table_schema = 'public' AND table_name = 'competitions'"
            ).fetchall()
        }
        assert required <= columns

        uniques = [
            row[0]
            for row in conn.execute(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                "WHERE conrelid = 'competitions'::regclass AND contype = 'u'"
            ).fetchall()
        ]
        assert any("url_hash" in definition for definition in uniques)

        checks = " ".join(
            row[0]
            for row in conn.execute(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                "WHERE conrelid = 'competitions'::regclass AND contype = 'c'"
            ).fetchall()
        )
        assert "deadline_evidence" in checks
        assert "deadline_precision" in checks
        assert "event_type" in checks
        assert "visibility_status" in checks
        assert "extraction_mode" in checks

        primary_keys = [
            row[0]
            for row in conn.execute(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                "WHERE conrelid = 'competition_crawl_state'::regclass AND contype = 'p'"
            ).fetchall()
        ]
        assert any("source_id" in definition for definition in primary_keys)


def test_seed_import_backfills_verified_notice_on_existing_id(migrated_db: str) -> None:
    url = "https://www.hbea.edu.cn/html/cet/index.html"
    engine = create_engine(migrated_db.replace("postgresql://", "postgresql+psycopg://", 1))
    with engine.connect() as connection, connection.begin() as transaction, Session(
        connection, join_transaction_mode="create_savepoint"
    ) as db:
        event = Competition(
            event_type="exam", title="四六级旧种子", target_colleges=[], tags=[], category="考试",
            summary="赛事入口", source_url=url, source_title="旧种子",
            content_hash=sha256(("seed:" + url).encode()).hexdigest(),
            url_hash=sha256(url.encode()).hexdigest(), extraction_mode="fixture",
        )
        db.add(event)
        db.flush()
        original_id = event.id
        db.commit()

        _, updated_count, _ = import_competitions(db)
        assert updated_count == 1
        seed_path = BACKEND / "data_pipeline" / "seed" / "competitions.json"
        seed_urls = {row["source_url"] for row in json.loads(seed_path.read_text(encoding="utf-8"))}
        assert import_competitions(db) == (0, 0, len(seed_urls))

        updated = db.get(Competition, original_id)
        assert updated is not None
        assert updated.deadline is not None
        assert updated.deadline == datetime.fromisoformat("2026-09-23T17:00:00+08:00")
        assert updated.source_url == "https://www.hbea.edu.cn/html/2026-09/16111.html"
        assert updated.deadline_precision == "datetime"
        transaction.rollback()


def test_seed_import_retires_placeholder_without_hiding_official_notice(migrated_db: str) -> None:
    url = "https://icpc.global/"
    engine = create_engine(migrated_db.replace("postgresql://", "postgresql+psycopg://", 1))
    with engine.connect() as connection, connection.begin() as transaction, Session(
        connection, join_transaction_mode="create_savepoint"
    ) as db:
        sample = Competition(
            event_type="competition", title="ICPC 旧样例", target_colleges=[], tags=[], category="学科竞赛",
            summary="只有赛事官网入口", source_url=url, source_title="ICPC 官网（种子样例）",
            content_hash=sha256(("seed:" + url).encode()).hexdigest(),
            url_hash=sha256(url.encode()).hexdigest(), extraction_mode="fixture", visibility_status="published",
        )
        db.add(sample)
        db.flush()
        sample_id = sample.id
        db.commit()

        import_competitions(db)
        assert get_published(db, sample_id) is None
        assert db.get(Competition, sample_id).visibility_status == "unpublished"
        pending = list_competitions(db, page=1, page_size=20, status="unknown", query="ICPC")
        assert [item.source_url for item in pending.items] == [
            "https://icpc.pku.edu.cn/tzgg/bd2cec641fa04d9884104c6509261186.htm"
        ]
        transaction.rollback()


def test_pipeline_write_is_idempotent(migrated_db: str) -> None:
    body = "兼容性测试公告正文。" * 20
    notice = Notice(
        title="兼容性测试公告",
        source_url="https://example.com/pipeline-compat",
        attachment_url=None,
        content_hash=sha256(body.encode("utf-8")).hexdigest(),
    )
    extraction = Extraction(
        event_type="competition",
        title="兼容性测试赛事",
        deadline=None,
        deadline_precision=None,
        deadline_evidence=None,
        target_colleges=[],
        category="测试类",
        tags=["测试"],
        summary="兼容性测试摘要",
    )
    artifact = Artifact(
        notice=notice,
        extraction=extraction,
        extraction_mode="model",
    )

    with psycopg.connect(migrated_db) as conn:
        with conn.cursor() as cursor:
            first = write_competition(cursor, artifact)
        conn.commit()
        assert "已入库" in first

        with conn.cursor() as cursor:
            second = write_competition(cursor, artifact)
        conn.commit()
        assert "跳过" in second

        row = conn.execute(
            "SELECT event_type, title, visibility_status, extraction_mode, "
            "deadline, target_colleges, tags FROM competitions"
        ).fetchall()
        assert len(row) == 1
        assert row[0] == (
            "competition",
            "兼容性测试赛事",
            "published",
            "model",
            None,
            [],
            ["测试"],
        )

        conn.execute(
            "INSERT INTO competition_crawl_state "
            "(source_id, rank_basis, notice_rank, source_url, fingerprint) "
            "VALUES (%s, %s, %s, %s, %s) "
            "ON CONFLICT (source_id) DO UPDATE SET "
            "rank_basis = EXCLUDED.rank_basis, notice_rank = EXCLUDED.notice_rank, "
            "source_url = EXCLUDED.source_url, fingerprint = EXCLUDED.fingerprint",
            ("test_source", "publication_date", 20260101, notice.source_url, "fp"),
        )
        conn.commit()
        assert conn.execute(
            "SELECT count(*) FROM competition_crawl_state"
        ).fetchone()[0] == 1


def test_pipeline_preserves_manual_deadline_and_summary(migrated_db: str) -> None:
    notice = Notice(
        title="公告", source_url="https://example.com/pipeline-manual-fields", attachment_url=None,
        content_hash=sha256(b"manual-fields").hexdigest(),
    )
    fixture = Extraction(event_type="competition", title="旧标题", target_colleges=[], category="其他", tags=[], summary="旧摘要")
    modeled = Extraction(
        event_type="competition", title="采集标题", target_colleges=[], category="其他", tags=[], summary="采集摘要",
        deadline="2027-12-20T23:59:00+08:00", deadline_precision="date", deadline_evidence="报名截止日期为12月20日",
    )
    with psycopg.connect(migrated_db) as conn, conn.cursor() as cursor:
        try:
            write_competition(cursor, Artifact(notice=notice, extraction=fixture, extraction_mode="fixture"))
            cursor.execute("""
                UPDATE competitions SET summary = '人工摘要', manual_fields = ARRAY['deadline', 'summary']
                WHERE source_url = %s
                RETURNING id
            """, (notice.source_url,))
            original_id, = cursor.fetchone()
            write_competition(cursor, Artifact(notice=notice, extraction=modeled, extraction_mode="model"))
            cursor.execute("""
                SELECT id, title, summary, deadline, deadline_precision, deadline_evidence, extraction_mode
                FROM competitions WHERE source_url = %s
            """, (notice.source_url,))
            assert cursor.fetchone() == (original_id, "采集标题", "人工摘要", None, None, None, "model")
        finally:
            conn.rollback()


def test_pending_deadline_resumes_after_updated_announcement(migrated_db: str) -> None:
    url = "https://example.com/competition-deadline-review"
    old_evidence = "报名截止时间为2027年12月20日。"
    baseline = "赛事公告。" + old_evidence

    def collect(cursor, body, day, evidence):
        notice = Notice(title="赛事公告", source_url=url, content_hash=sha256(body.encode()).hexdigest())
        extraction = Extraction(
            event_type="competition", title="赛事标题", summary="采集摘要", category="其他", target_colleges=[], tags=[],
            deadline=f"2027-12-{day}T23:59:00+08:00" if day else None,
            deadline_precision="date" if day else None, deadline_evidence=evidence,
        )
        check_evidence(extraction, body)
        return write_competition(cursor, Artifact(notice=notice, extraction=extraction, extraction_mode="model"))

    with psycopg.connect(migrated_db) as conn, conn.cursor() as cursor:
        try:
            collect(cursor, baseline, "20", old_evidence)
            cursor.execute("""
                UPDATE competitions
                SET deadline_review = jsonb_build_object('content_hash', content_hash, 'rejected_evidence', deadline_evidence),
                    deadline = NULL, deadline_precision = NULL, deadline_evidence = NULL,
                    summary = '人工摘要', manual_fields = ARRAY['deadline', 'summary']
                WHERE source_url = %s
            """, (url,))

            assert "跳过" in collect(cursor, baseline, "20", old_evidence)
            assert "跳过" in collect(cursor, baseline + "新增主办方联系方式。", "20", old_evidence)
            assert "跳过" in collect(cursor, "后续报名日期另行通知。", None, None)
            new_evidence = "报名截止时间调整为2027年12月24日。"
            assert "恢复采集截止时间" in collect(cursor, new_evidence, "24", new_evidence)
            cursor.execute("""
                SELECT deadline, deadline_precision, deadline_evidence, manual_fields, deadline_review, summary
                FROM competitions WHERE source_url = %s
            """, (url,))
            assert cursor.fetchone() == (
                datetime.fromisoformat("2027-12-24T23:59:00+08:00"), "date", new_evidence, ["summary"], None, "人工摘要",
            )

            later = "报名截止时间延长至2027年12月27日。"
            assert "更新采集截止时间" in collect(cursor, later, "27", later)
            cursor.execute("UPDATE competitions SET manual_fields = ARRAY['deadline', 'summary'] WHERE source_url = %s", (url,))
            assert "跳过" in collect(cursor, new_evidence, "24", new_evidence)
            cursor.execute("SELECT deadline FROM competitions WHERE source_url = %s", (url,))
            assert cursor.fetchone()[0] == datetime.fromisoformat("2027-12-27T23:59:00+08:00")
        finally:
            conn.rollback()
