import os
from datetime import datetime, timezone
from pathlib import Path
import subprocess
import sys
from urllib.parse import urlsplit

import psycopg
from psycopg import sql
import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, select
from sqlalchemy.orm import sessionmaker


BACKEND = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BACKEND))

from app.core.config import settings  # noqa: E402
from app.core.database import get_db  # noqa: E402
from app.main import app  # noqa: E402
from app.models import AdminLog, Club, Competition, Mentor  # noqa: E402
from app.services.seed import import_clubs  # noqa: E402


RAW_DSN = os.getenv(
    "TEST_DATABASE_URL",
    "postgresql://ingestion:local-ingestion-only@127.0.0.1:55432/ingestion_test",
)
TEST_DSN = RAW_DSN.replace("postgresql+psycopg://", "postgresql://", 1)
TEST_DB = urlsplit(TEST_DSN).path.lstrip("/") or "ingestion_test"
ADMIN_DSN = TEST_DSN.rsplit("/", 1)[0] + "/postgres"
SQLALCHEMY_DSN = TEST_DSN.replace("postgresql://", "postgresql+psycopg://", 1)


@pytest.fixture(scope="module")
def client():
    try:
        with psycopg.connect(ADMIN_DSN, autocommit=True, connect_timeout=3) as conn:
            exists = conn.execute(
                "SELECT 1 FROM pg_database WHERE datname = %s", (TEST_DB,)
            ).fetchone()
            if not exists:
                conn.execute(sql.SQL("CREATE DATABASE {}").format(sql.Identifier(TEST_DB)))
    except Exception as exc:  # noqa: BLE001
        pytest.skip(f"PostgreSQL unavailable for business API test: {exc}")

    env = os.environ.copy()
    env["DATABASE_URL"] = SQLALCHEMY_DSN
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
        conn.execute(
            "TRUNCATE competitions, competition_crawl_state, users, external_identities, "
            "competition_subscriptions, mentors, clubs, competition_feedback, admin_logs "
            "RESTART IDENTITY CASCADE"
        )
        conn.commit()

    engine = create_engine(SQLALCHEMY_DSN, pool_pre_ping=True)
    TestingSession = sessionmaker(bind=engine, expire_on_commit=False)

    def override_get_db():
        db = TestingSession()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    settings.dev_login_secret = "test-secret"
    settings.admin_emails = "admin@example.com"

    with TestingSession() as db:
        published = Competition(
            event_type="competition",
            title="测试挑战杯",
            deadline=None,
            deadline_precision=None,
            deadline_evidence=None,
            target_colleges=["计算机科学与技术学院"],
            category="创业类",
            tags=["创新创业"],
            summary="测试赛事摘要",
            source_url="https://example.com/competition-1",
            source_title="测试赛事公告",
            attachment_url=None,
            url_hash="hash-1",
            content_hash="content-1",
            visibility_status="published",
            extraction_mode="model",
        )
        hidden = Competition(
            event_type="competition",
            title="已下架赛事",
            deadline=None,
            deadline_precision=None,
            deadline_evidence=None,
            target_colleges=[],
            category="其他",
            tags=[],
            summary="下架赛事",
            source_url="https://example.com/competition-2",
            source_title="下架赛事公告",
            attachment_url=None,
            url_hash="hash-2",
            content_hash="content-2",
            visibility_status="unpublished",
            extraction_mode="model",
        )
        mentor = Mentor(
            name="测试导师",
            college="计算机科学与技术学院",
            research_direction="测试研究方向",
            profile_url="https://example.com/mentor-1",
            source="测试师资页",
            fetched_at=datetime.now(timezone.utc),
            extraction_mode="llm",
        )
        club = Club(
            slug="test-club",
            name="测试社团",
            category="学术科技",
            college="校级社团",
            summary="测试社团简介",
            description="测试社团详情",
            official_url="https://example.com/club-1",
            logo_url=None,
            status="published",
            sort_order=0,
        )
        db.add_all([published, hidden, mentor, club])
        db.commit()
        db.refresh(published)

    try:
        yield TestClient(app), published.id
    finally:
        app.dependency_overrides.pop(get_db, None)
        engine.dispose()


def test_business_api_flow(client) -> None:
    http, competition_id = client

    student = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "student@example.com", "secret": "test-secret"},
    )
    assert student.status_code == 200, student.text
    student_token = student.json()["access_token"]
    student_headers = {"Authorization": f"Bearer {student_token}"}

    me = http.patch(
        "/api/v1/users/me",
        headers=student_headers,
        json={
            "nickname": "测试同学",
            "college": "计算机科学与技术学院",
        },
    )
    assert me.status_code == 200, me.text
    assert me.json()["college"] == "计算机科学与技术学院"

    assert http.get("/api/v1/options").status_code == 200
    listing = http.get("/api/v1/competitions")
    assert listing.status_code == 200
    assert listing.json()["total"] == 1
    assert listing.json()["items"][0]["deadline_status"] == "unknown"

    assert http.get(f"/api/v1/competitions/{competition_id}").status_code == 200
    assert http.get("/api/v1/competitions/9999").status_code == 404
    assert http.get("/api/v1/competitions/recommended", headers=student_headers).status_code == 200
    assert http.get("/api/v1/mentors").json()["total"] == 1
    assert http.get("/api/v1/clubs").json()["total"] == 1
    assert http.get("/api/v1/clubs?q=测试").json()["total"] == 1

    feedback = http.post(
        f"/api/v1/competitions/{competition_id}/feedback",
        headers=student_headers,
        json={"reason": "deadline_incorrect", "detail": "官网写的是12月20日"},
    )
    assert feedback.status_code == 201, feedback.text
    feedback_id = feedback.json()["id"]
    assert http.get("/api/v1/admin/feedback", headers=student_headers).status_code == 403

    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    )
    assert admin.status_code == 200, admin.text
    admin_headers = {"Authorization": f"Bearer {admin.json()['access_token']}"}
    queue = http.get("/api/v1/admin/feedback", headers=admin_headers)
    assert queue.status_code == 200
    assert queue.json()["total"] == 1

    created_club = http.post(
        "/api/v1/admin/clubs",
        headers=admin_headers,
        json={
            "slug": "example-academic-club",
            "name": "新社团",
            "category": "学术科技",
            "college": "校级社团",
            "summary": "新社团简介",
            "description": "新社团详情",
            "official_url": "https://example.com/new-club",
            "status": "draft",
            "sort_order": 1,
        },
    )
    assert created_club.status_code == 201, created_club.text
    new_club_id = created_club.json()["id"]
    updated_club = http.patch(
        f"/api/v1/admin/clubs/{new_club_id}",
        headers=admin_headers,
        json={"name": "新社团（已发布）", "status": "published"},
    )
    assert updated_club.status_code == 200, updated_club.text
    assert updated_club.json()["status"] == "published"
    assert http.get("/api/v1/clubs").json()["total"] == 2

    club_path = f"/api/v1/admin/clubs/{new_club_id}"
    assert http.delete(club_path).status_code == 401
    assert http.delete(club_path, headers=student_headers).status_code == 403
    assert http.delete(club_path, headers=admin_headers).status_code == 204
    assert http.delete(club_path, headers=admin_headers).status_code == 404
    assert http.get("/api/v1/clubs").json()["total"] == 1

    dependency = app.dependency_overrides[get_db]()
    db = next(dependency)
    try:
        assert db.get(Club, new_club_id) is None
        assert db.scalar(select(AdminLog).where(
            AdminLog.action == "club.delete",
            AdminLog.target_type == "club",
            AdminLog.target_id == new_club_id,
        )) is not None
        import_clubs(db)
    finally:
        dependency.close()
    admin_clubs = http.get("/api/v1/admin/clubs", headers=admin_headers)
    assert admin_clubs.status_code == 200
    assert all(club["slug"] != "example-academic-club" for club in admin_clubs.json())

    resolved = http.patch(
        f"/api/v1/admin/feedback/{feedback_id}",
        headers=admin_headers,
        json={"status": "resolved", "resolution": "已核对官网"},
    )
    assert resolved.status_code == 200, resolved.text

    updated = http.patch(
        f"/api/v1/admin/competitions/{competition_id}",
        headers=admin_headers,
        json={
            "deadline": "2026-12-20T23:59:00+08:00",
            "deadline_precision": "date",
            "deadline_evidence": "报名截止时间为2026年12月20日",
        },
    )
    assert updated.status_code == 200, updated.text
    assert updated.json()["deadline_status"] == "upcoming"

    detail = http.get(f"/api/v1/competitions/{competition_id}")
    assert detail.json()["deadline_status"] == "upcoming"

    assert (
        http.post(
            f"/api/v1/admin/competitions/{competition_id}/unpublish",
            headers=admin_headers,
        ).status_code
        == 200
    )
    assert http.get("/api/v1/competitions").json()["total"] == 0
    assert http.get(f"/api/v1/competitions/{competition_id}").status_code == 404


def test_correct_competition_while_processing_feedback(client) -> None:
    http, competition_id = client
    event_path = f"/api/v1/competitions/{competition_id}"
    admin_path = f"/api/v1/admin/competitions/{competition_id}"
    admin = http.post("/api/v1/auth/dev-login", json={"email": "admin@example.com", "secret": "test-secret"}).json()
    headers = {"Authorization": f"Bearer {admin['access_token']}"}
    assert http.post(f"{admin_path}/publish", headers=headers).status_code == 200
    guest = http.post("/api/v1/auth/guest").json()
    submission = http.post(
        f"{event_path}/feedback", headers={"Authorization": f"Bearer {guest['access_token']}"},
        json={"reason": "deadline_incorrect"},
    )
    assert submission.status_code == 201, submission.text
    feedback = submission.json()
    feedback_path = f"/api/v1/admin/feedback/{feedback['id']}"
    original = http.get(admin_path, headers=headers).json()

    patch = {
        "expected_updated_at": feedback["updated_at"], "status": "resolved", "resolution": "已核对原文",
        "competition_patch": {
            "expected_updated_at": original["updated_at"], "summary": "赛事公告已更新",
            "deadline": "2027-12-20T16:30:00+08:00", "deadline_precision": "datetime",
            "deadline_evidence": "报名截止时间为12月20日16:30",
        },
    }
    saved = http.patch(feedback_path, headers=headers, json=patch)
    assert saved.status_code == 200, saved.text
    assert saved.json()["status"] == "resolved"
    assert http.get(event_path).json()["deadline"] == "2027-12-20T16:30:00+08:00"
    current = http.get(admin_path, headers=headers).json()
    assert {"deadline", "summary"} <= set(current["manual_fields"])

    pending_deadline = {"deadline": None, "deadline_precision": None, "deadline_evidence": None}
    stale = http.patch(feedback_path, headers=headers, json={
        "status": "closed", "competition_patch": {"expected_updated_at": original["updated_at"], **pending_deadline},
    })
    assert stale.status_code == 409
    assert stale.json()["detail"]["code"] == "COMPETITION_CHANGED"
    resolved = http.get("/api/v1/admin/feedback?status=resolved", headers=headers).json()["items"]
    assert feedback["id"] in {item["id"] for item in resolved}

    invalid = http.patch(feedback_path, headers=headers, json={
        "status": "open", "competition_patch": {"expected_updated_at": current["updated_at"], **pending_deadline},
    })
    assert invalid.status_code == 409
    assert invalid.json()["detail"]["code"] == "INVALID_STATUS_TRANSITION"
    assert http.get(event_path).json()["deadline"] == "2027-12-20T16:30:00+08:00"

    cleared = http.patch(feedback_path, headers=headers, json={
        "expected_updated_at": saved.json()["updated_at"], "status": "closed",
        "competition_patch": {"expected_updated_at": current["updated_at"], **pending_deadline},
    })
    assert cleared.status_code == 200, cleared.text
    public = http.get(event_path).json()
    assert public["deadline_status"] == "unknown" and public["deadline"] is None
    assert public["summary"] == "赛事公告已更新"


def test_guest_login(client) -> None:
    http, _ = client

    first = http.post("/api/v1/auth/guest")
    assert first.status_code == 200, first.text
    body = first.json()
    assert body["access_token"]
    assert body["device_id"]
    assert body["is_new_user"] is True
    first_user_id = body["user"]["id"]
    device_id = body["device_id"]

    same = http.post("/api/v1/auth/guest", json={"device_id": device_id})
    assert same.status_code == 200, same.text
    assert same.json()["user"]["id"] == first_user_id
    assert same.json()["is_new_user"] is False

    other = http.post("/api/v1/auth/guest", json={"device_id": "another-device-0001"})
    assert other.status_code == 200, other.text
    assert other.json()["user"]["id"] != first_user_id

    headers = {"Authorization": f"Bearer {same.json()['access_token']}"}
    assert http.get("/api/v1/users/me", headers=headers).status_code == 200
    assert http.get("/api/v1/admin/feedback", headers=headers).status_code == 403


def test_team_and_mentor_follows(client) -> None:
    http, _ = client

    student = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "student@example.com", "secret": "test-secret"},
    )
    assert student.status_code == 200, student.text
    headers = {"Authorization": f"Bearer {student.json()['access_token']}"}

    club = http.get("/api/v1/clubs").json()["items"][0]
    mentor = http.get("/api/v1/mentors").json()["items"][0]

    updated = http.put(
        "/api/v1/users/me/follows",
        headers=headers,
        json={"club_ids": [club["id"]], "mentor_ids": [mentor["id"]]},
    )
    assert updated.status_code == 200, updated.text
    body = updated.json()
    assert body["club_ids"] == [club["id"]]
    assert body["mentor_ids"] == [mentor["id"]]
    assert body["clubs"][0]["name"] == club["name"]
    assert body["mentors"][0]["name"] == mentor["name"]

    loaded = http.get("/api/v1/users/me/follows", headers=headers)
    assert loaded.status_code == 200
    assert loaded.json()["club_ids"] == [club["id"]]
    assert loaded.json()["mentor_ids"] == [mentor["id"]]

    cleared = http.put(
        "/api/v1/users/me/follows",
        headers=headers,
        json={"club_ids": [], "mentor_ids": []},
    )
    assert cleared.status_code == 200
    assert cleared.json()["clubs"] == []
    assert cleared.json()["mentors"] == []


def test_competition_subscriptions(client) -> None:
    http, competition_id = client

    # 前一个用例把赛事下架了，这里重新上架，保证订阅接口可查到 published 赛事
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    )
    admin_headers = {"Authorization": f"Bearer {admin.json()['access_token']}"}
    assert (
        http.post(
            f"/api/v1/admin/competitions/{competition_id}/publish",
            headers=admin_headers,
        ).status_code
        == 200
    )

    student = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "student@example.com", "secret": "test-secret"},
    )
    assert student.status_code == 200, student.text
    headers = {"Authorization": f"Bearer {student.json()['access_token']}"}

    assert http.get("/api/v1/users/me/subscriptions", headers=headers).json() == {
        "competition_ids": []
    }

    updated = http.put(
        "/api/v1/users/me/subscriptions",
        headers=headers,
        json={"competition_ids": [competition_id]},
    )
    assert updated.status_code == 200, updated.text
    assert updated.json() == {"competition_ids": [competition_id]}

    feed = http.get("/api/v1/competitions?subscribed=true", headers=headers)
    assert feed.status_code == 200, feed.text
    assert feed.json()["total"] == 1
    assert feed.json()["items"][0]["id"] == competition_id

    assert http.get("/api/v1/competitions?subscribed=true").status_code == 401

    http.put(
        "/api/v1/users/me/subscriptions",
        headers=headers,
        json={"competition_ids": []},
    )
    empty = http.get("/api/v1/competitions?subscribed=true", headers=headers)
    assert empty.json()["total"] == 0
