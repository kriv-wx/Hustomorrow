import os
from hashlib import sha256
from pathlib import Path
import subprocess
import sys
from urllib.parse import urlsplit

import psycopg
from psycopg import sql
import pytest


BACKEND = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BACKEND))

from data_pipeline.ingestion import Artifact, Extraction, Notice, write_competition  # noqa: E402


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
        conn.execute("TRUNCATE competitions, competition_crawl_state RESTART IDENTITY CASCADE")
        conn.commit()
    return TEST_DSN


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
