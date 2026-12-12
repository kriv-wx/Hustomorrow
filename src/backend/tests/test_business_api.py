import os
from datetime import datetime, timedelta, timezone
from pathlib import Path
import subprocess
import sys
from urllib.parse import urlsplit
from uuid import uuid4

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
from app.models import AdminLog, Club, CollegeOption, Competition, Mentor  # noqa: E402
from app.routers import auth as auth_router  # noqa: E402
from app.services.seed import import_clubs  # noqa: E402
from app.services.supabase_auth import SupabaseAuthError, SupabaseIdentity  # noqa: E402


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
            "TRUNCATE team_responses, team_recruitments, competitions, competition_crawl_state, "
            "users, external_identities, competition_subscriptions, mentors, clubs, "
            "competition_feedback, admin_logs, resume_invitations, player_resumes, "
            "experience_likes, experience_posts "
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
        if db.scalar(
            select(CollegeOption.id).where(
                CollegeOption.name == "计算机科学与技术学院"
            )
        ) is None:
            db.add(
                CollegeOption(
                    name="计算机科学与技术学院",
                    sort_order=0,
                    active=True,
                )
            )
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
    avatar = http.patch(
        "/api/v1/users/me",
        headers=student_headers,
        json={"avatar_data": "data:image/jpeg;base64,AA=="},
    )
    assert avatar.status_code == 200
    assert avatar.json()["avatar_data"] == "data:image/jpeg;base64,AA=="
    styled = http.patch(
        "/api/v1/users/me",
        headers=student_headers,
        json={"name_card_style": "golden_orbit"},
    )
    assert styled.status_code == 200
    assert styled.json()["name_card_style"] == "golden_orbit"
    hex_card = http.patch(
        "/api/v1/users/me",
        headers=student_headers,
        json={"name_card_style": "hexagonal_vault"},
    )
    assert hex_card.status_code == 200
    assert hex_card.json()["name_card_style"] == "hexagonal_vault"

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


def test_supabase_email_exchange_and_guest_binding(client, monkeypatch) -> None:
    http, competition_id = client
    admin = http.post("/api/v1/auth/dev-login", json={"email": "admin@example.com", "secret": "test-secret"}).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    previous_count = http.get("/api/v1/admin/users/stats", headers=admin_headers).json()["email_registered_users"]
    identity = SupabaseIdentity(
        subject="supabase-user-email-1",
        email="email-login@example.com",
        email_confirmed_at=datetime.now(timezone.utc),
    )
    monkeypatch.setattr(auth_router, "verify_supabase_token", lambda _: identity)

    first = http.post(
        "/api/v1/auth/exchange",
        json={"supabase_access_token": "valid-supabase-access-token"},
    )
    assert first.status_code == 200, first.text
    first_user = first.json()["user"]
    assert first_user["email"] == identity.email
    assert first_user["role"] == "student"

    guest = http.post("/api/v1/auth/guest").json()
    guest_headers = {"Authorization": f"Bearer {guest['access_token']}"}
    http.put(
        "/api/v1/users/me/subscriptions",
        headers=guest_headers,
        json={"competition_ids": [competition_id]},
    )
    linked_identity = SupabaseIdentity(
        subject="supabase-user-email-2",
        email="linked-guest@example.com",
        email_confirmed_at=datetime.now(timezone.utc),
    )
    monkeypatch.setattr(auth_router, "verify_supabase_token", lambda _: linked_identity)
    linked = http.post(
        "/api/v1/auth/exchange",
        headers=guest_headers,
        json={"supabase_access_token": "another-valid-supabase-token"},
    )
    assert linked.status_code == 200, linked.text
    assert linked.json()["user"]["id"] == guest["user"]["id"]
    assert linked.json()["user"]["email"] == linked_identity.email
    linked_headers = {"Authorization": f"Bearer {linked.json()['access_token']}"}
    assert http.get("/api/v1/users/me/subscriptions", headers=linked_headers).json() == {
        "competition_ids": [competition_id]
    }
    assert http.post("/api/v1/auth/refresh", json={"refresh_token": guest["refresh_token"]}).status_code == 401
    next_guest = http.post("/api/v1/auth/guest", json={"device_id": guest["device_id"]}).json()
    assert next_guest["user"]["id"] != guest["user"]["id"]
    assert next_guest["user"]["email"] is None
    recovered = http.post(
        "/api/v1/auth/exchange",
        headers={"Authorization": f"Bearer {next_guest['access_token']}"},
        json={"supabase_access_token": "another-valid-supabase-token"},
    )
    assert recovered.json()["user"]["id"] == guest["user"]["id"]

    monkeypatch.setattr(auth_router, "verify_supabase_token", lambda _: identity)
    repeated = http.post(
        "/api/v1/auth/exchange",
        json={"supabase_access_token": "valid-supabase-access-token"},
    )
    assert repeated.status_code == 200
    assert repeated.json()["user"]["id"] == first_user["id"]
    assert http.get("/api/v1/admin/users/stats", headers=admin_headers).json()["email_registered_users"] == previous_count + 2


def test_supabase_email_conflict_and_invalid_token(client, monkeypatch) -> None:
    http, _ = client
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "taken@example.com", "secret": "test-secret"},
    ).json()
    guest = http.post("/api/v1/auth/guest").json()

    conflict_identity = SupabaseIdentity(
        subject="supabase-user-conflict",
        email="taken@example.com",
        email_confirmed_at=datetime.now(timezone.utc),
    )
    monkeypatch.setattr(auth_router, "verify_supabase_token", lambda _: conflict_identity)
    conflict = http.post(
        "/api/v1/auth/exchange",
        headers={"Authorization": f"Bearer {guest['access_token']}"},
        json={"supabase_access_token": "valid-but-conflicting-token"},
    )
    assert conflict.status_code == 409
    assert conflict.json()["detail"]["code"] == "EMAIL_ALREADY_LINKED"

    def invalid(_: str) -> SupabaseIdentity:
        raise SupabaseAuthError("INVALID_SUPABASE_TOKEN", "邮箱登录凭证无效或已过期")

    monkeypatch.setattr(auth_router, "verify_supabase_token", invalid)
    invalid_response = http.post(
        "/api/v1/auth/exchange",
        json={"supabase_access_token": "invalid-supabase-access-token"},
    )
    assert invalid_response.status_code == 401
    assert invalid_response.json()["detail"]["code"] == "INVALID_SUPABASE_TOKEN"


def test_supabase_email_cannot_reuse_admin_account(client, monkeypatch) -> None:
    http, _ = client
    admin_login = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    )
    assert admin_login.status_code == 200
    assert admin_login.json()["user"]["role"] == "admin"

    admin_identity = SupabaseIdentity(
        subject="supabase-admin-email",
        email="admin@example.com",
        email_confirmed_at=datetime.now(timezone.utc),
    )
    monkeypatch.setattr(auth_router, "verify_supabase_token", lambda _: admin_identity)
    response = http.post(
        "/api/v1/auth/exchange",
        json={"supabase_access_token": "valid-admin-email-token"},
    )
    assert response.status_code == 403
    assert response.json()["detail"]["code"] == "ADMIN_EMAIL_RESERVED"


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


def test_team_recruitment_lifecycle(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )

    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "team-owner@example.com", "secret": "test-secret"},
    ).json()
    owner_headers = {"Authorization": f"Bearer {owner['access_token']}"}
    http.patch(
        "/api/v1/users/me",
        headers=owner_headers,
        json={"name_card_style": "sunburst"},
    )
    applicant = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "team-applicant@example.com", "secret": "test-secret"},
    ).json()
    applicant_headers = {"Authorization": f"Bearer {applicant['access_token']}"}
    http.patch(
        "/api/v1/users/me",
        headers=applicant_headers,
        json={"name_card_style": "ginkgo_wave"},
    )
    outsider = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "team-outsider@example.com", "secret": "test-secret"},
    ).json()
    outsider_headers = {"Authorization": f"Bearer {outsider['access_token']}"}

    created = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_name": "测试后端小队",
            "contact_type": "qq",
            "contact_value": "10001",
            "contacts": [
                {"type": "qq", "value": "10001"},
                {"type": "wechat", "value": "team-owner-wechat"},
            ],
            "expected_recruits": 1,
            "existing_members": 1,
            "recruitment_deadline": (datetime.now(timezone.utc) + timedelta(days=7)).isoformat(),
            "self_intro": "需要一名后端一起完成比赛原型",
            "roles": [{"name": "后端", "required_count": 1}],
            "commitment_hours": 8,
            "collaboration_mode": "线上为主",
        },
    )
    assert created.status_code == 201, created.text
    team = created.json()
    assert team["team_id"] > 0
    auto_team = http.get(
        f"/api/v1/teams/{team['team_id']}",
        headers=owner_headers,
    )
    assert auto_team.status_code == 200
    assert auto_team.json()["declaration"] == ""
    assert auto_team.json()["contacts"] == []
    assert team["is_owner"] is True
    assert team["owner"]["name_card_style"] == "sunburst"
    assert team["occupied_count"] == 1
    assert team["expected_recruits"] == 1
    assert team["existing_members"] == 1
    assert team["roles"][0]["name"] == "后端"
    assert team["is_full"] is False
    assert team["contacts"] == [
        {"type": "qq", "value": "10001"},
        {"type": "wechat", "value": "team-owner-wechat"},
    ]

    listing = http.get("/api/v1/team-recruitments", headers=applicant_headers)
    assert listing.status_code == 200
    assert listing.json()["total"] == 1
    assert listing.json()["items"][0]["competition_title"] == "测试挑战杯"

    resume = http.post(
        "/api/v1/player-resumes",
        headers=applicant_headers,
        json={
            "competition_id": competition_id,
            "personal_info": "会 FastAPI 和 PostgreSQL，可以负责后端",
            "contact_type": "qq",
            "contact_value": "20002",
            "contacts": [
                {"type": "qq", "value": "20002"},
                {"type": "wechat", "value": "applicant-wechat"},
            ],
            "self_intro": "希望参与后端开发并完成完整原型",
                "available_time": "8",
            "skills": ["Python", "FastAPI", "PostgreSQL"],
            "save_as_draft": True,
        },
    )
    assert resume.status_code == 201, resume.text
    assert resume.json()["owner"]["name_card_style"] == "ginkgo_wave"
    assert resume.json()["contacts"] == [
        {"type": "qq", "value": "20002"},
        {"type": "wechat", "value": "applicant-wechat"},
    ]
    assert resume.json()["status"] == "draft"
    resume_id = resume.json()["id"]

    response = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=applicant_headers,
        json={
            "role_key": team["roles"][0]["key"],
            "resume_id": resume_id,
        },
    )
    assert response.status_code == 200, response.text
    assert response.json()["my_response_status"] == "pending"
    assert response.json()["my_response_resume_status"] == "draft"

    assert (
        http.get(
            f"/api/v1/team-recruitments/{team['id']}/responses",
            headers=applicant_headers,
        ).status_code
        == 403
    )
    responses = http.get(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=owner_headers,
    )
    assert responses.status_code == 200
    assert responses.json()["total"] == 1
    response_id = responses.json()["items"][0]["id"]
    assert responses.json()["items"][0]["contact_value"] == "20002"
    assert responses.json()["items"][0]["role_name"] == "后端"
    assert responses.json()["items"][0]["resume_id"] == resume_id
    assert responses.json()["items"][0]["resume"]["skills"] == [
        "Python",
        "FastAPI",
        "PostgreSQL",
    ]
    assert responses.json()["items"][0]["resume"]["contacts"] == [
        {"type": "qq", "value": "20002"},
        {"type": "wechat", "value": "applicant-wechat"},
    ]
    inbox = http.get(
        "/api/v1/team-recruitments/incoming-applications",
        headers=owner_headers,
    )
    assert inbox.status_code == 200, inbox.text
    assert inbox.json()["total"] == 1
    assert inbox.json()["items"][0]["status"] == "pending"
    assert inbox.json()["items"][0]["team_name"] == "测试后端小队"

    accepted = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses/{response_id}/accept",
        headers=owner_headers,
    )
    assert accepted.status_code == 200, accepted.text
    assert accepted.json()["is_full"] is True
    assert accepted.json()["occupied_count"] == 2
    accepted_retry = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses/{response_id}/accept",
        headers=owner_headers,
    )
    assert accepted_retry.status_code == 200
    assert accepted_retry.json()["occupied_count"] == 2
    processed_inbox = http.get(
        "/api/v1/team-recruitments/incoming-applications",
        headers=owner_headers,
    )
    assert processed_inbox.status_code == 200
    assert processed_inbox.json()["total"] == 1
    assert processed_inbox.json()["items"][0]["status"] == "accepted"

    blocked = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=outsider_headers,
        json={
            "role_key": team["roles"][0]["key"],
            "resume": {
                "personal_info": "我也希望加入这个队伍",
                "contact_type": "qq",
                "contact_value": "30003",
                "self_intro": "愿意投入时间一起推进",
                "available_time": "每周 6 小时",
                "skills": [],
            },
        },
    )
    assert blocked.status_code == 409
    assert blocked.json()["detail"]["code"] == "TEAM_FULL"

    assert http.delete(
        f"/api/v1/team-recruitments/{team['id']}/members/{applicant['user']['id']}",
        headers=outsider_headers,
    ).status_code == 403
    kicked = http.delete(
        f"/api/v1/team-recruitments/{team['id']}/members/{applicant['user']['id']}",
        headers=owner_headers,
    )
    assert kicked.status_code == 200, kicked.text
    assert kicked.json()["status"] == "open"
    assert kicked.json()["is_full"] is False
    assert kicked.json()["occupied_count"] == 1
    assert kicked.json()["roles"][0]["accepted_count"] == 0
    assert [member["id"] for member in kicked.json()["members"]] == [
        owner["user"]["id"]
    ]
    kicked_view = http.get(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=applicant_headers,
    )
    assert kicked_view.status_code == 200
    assert kicked_view.json()["my_response_status"] is None

    assert http.delete(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=outsider_headers,
    ).status_code == 403
    assert http.delete(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=owner_headers,
    ).status_code == 204
    assert http.get(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=owner_headers,
    ).status_code == 404


def test_team_workspace_is_separate_from_recruitment(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "team-workspace-owner@example.com", "secret": "test-secret"},
    ).json()
    owner_headers = {"Authorization": f"Bearer {owner['access_token']}"}

    guest = http.post("/api/v1/auth/guest").json()
    guest_headers = {"Authorization": f"Bearer {guest['access_token']}"}
    blocked = http.post(
        "/api/v1/teams", headers=guest_headers,
        json={"competition_id": competition_id, "name": "未认证游客队伍"},
    )
    assert blocked.status_code == 403
    assert blocked.json()["detail"]["code"] == "EMAIL_REQUIRED"

    created_team = http.post(
        "/api/v1/teams",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "name": "独立队伍空间",
            "declaration": "先建立队伍，再决定什么时候发布招募。",
            "contacts": [{"type": "qq", "value": "workspace-group"}],
        },
    )
    assert created_team.status_code == 201, created_team.text
    workspace = created_team.json()
    assert workspace["members"][0]["role_name"] == "队长"
    assert workspace["recruitment_id"] is None
    path = f"/api/v1/teams/{workspace['id']}"
    reminder = http.patch(path, headers=owner_headers, json={"competition_end_date": "2030-09-20"})
    assert reminder.json()["competition_end_date"] == "2030-09-20"
    edited = http.patch(path, headers=owner_headers, json={"name": workspace["name"], "competition_end_date": None})
    assert edited.json()["competition_end_date"] == "2030-09-20"
    cleared = http.patch(path, headers=owner_headers, json={"clear_competition_end_date": True})
    assert cleared.json()["competition_end_date"] is None
    assert http.delete(
        f"/api/v1/teams/{workspace['id']}/membership",
        headers=owner_headers,
    ).status_code == 422

    recruitment = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_id": workspace["id"],
            "team_name": workspace["name"],
            "contact_value": "recruitment-contact",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=5)
            ).isoformat(),
            "self_intro": "招募说明与队伍宣言相互独立。",
            "roles": [{"name": "后端", "required_count": 1}],
        },
    )
    assert recruitment.status_code == 201, recruitment.text
    recruitment_id = recruitment.json()["id"]
    assert recruitment.json()["team_id"] == workspace["id"]
    assert http.get("/api/v1/team-recruitments", headers=guest_headers).status_code == 200
    assert http.get(f"/api/v1/team-recruitments/{recruitment_id}", headers=guest_headers).status_code == 403
    assert http.post(
        f"/api/v1/team-recruitments/{recruitment_id}/responses", headers=guest_headers,
        json={"role_key": recruitment.json()["roles"][0]["key"], "resume_id": 1},
    ).status_code == 403

    assert http.delete(
        f"/api/v1/team-recruitments/{recruitment_id}",
        headers=owner_headers,
    ).status_code == 204
    preserved = http.get(f"/api/v1/teams/{workspace['id']}", headers=owner_headers)
    assert preserved.status_code == 200
    assert preserved.json()["recruitment_id"] is None
    assert preserved.json()["declaration"] == "先建立队伍，再决定什么时候发布招募。"

    second = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_id": workspace["id"],
            "team_name": workspace["name"],
            "contact_value": "recruitment-contact-2",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=5)
            ).isoformat(),
            "self_intro": "第二次绑定招募。",
            "roles": [{"name": "产品", "required_count": 1}],
        },
    )
    assert second.status_code == 201, second.text
    second_id = second.json()["id"]

    assert http.delete(
        f"/api/v1/teams/{workspace['id']}",
        headers=owner_headers,
    ).status_code == 204
    assert http.get(
        f"/api/v1/teams/{workspace['id']}",
        headers=owner_headers,
    ).status_code == 404
    assert http.get(
        f"/api/v1/team-recruitments/{second_id}",
        headers=owner_headers,
    ).status_code == 404


def test_team_application_requires_resume_and_supports_inline_creation(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "inline-resume-owner@example.com", "secret": "test-secret"},
    ).json()
    owner_headers = {"Authorization": f"Bearer {owner['access_token']}"}
    applicant = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "inline-resume-applicant@example.com", "secret": "test-secret"},
    ).json()
    applicant_headers = {"Authorization": f"Bearer {applicant['access_token']}"}
    team = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_name": "内联简历测试队",
            "contact_value": "inline-owner",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=6)
            ).isoformat(),
            "self_intro": "验证申请时可以同时新建个人简历",
            "roles": [{"name": "前端", "required_count": 1}],
        },
    ).json()

    missing = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=applicant_headers,
        json={"role_key": team["roles"][0]["key"]},
    )
    assert missing.status_code == 422

    applied = http.post(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=applicant_headers,
        json={
            "role_key": team["roles"][0]["key"],
            "resume": {
                "personal_info": "会 React 和 TypeScript",
                "contact_type": "wechat",
                "contact_value": "inline-applicant",
                "self_intro": "希望负责前端交互与页面实现",
                "available_time": "每周 12 小时",
                "skills": ["React", "TypeScript"],
            },
        },
    )
    assert applied.status_code == 200, applied.text
    assert applied.json()["my_response_status"] == "pending"

    mine = http.get("/api/v1/player-resumes/mine", headers=applicant_headers)
    assert mine.status_code == 200
    assert mine.json()["total"] == 1
    assert mine.json()["items"][0]["skills"] == ["React", "TypeScript"]
    assert mine.json()["items"][0]["status"] == "draft"

    responses = http.get(
        f"/api/v1/team-recruitments/{team['id']}/responses",
        headers=owner_headers,
    )
    assert responses.status_code == 200
    assert responses.json()["items"][0]["resume_id"] == mine.json()["items"][0]["id"]
    assert responses.json()["items"][0]["resume"]["available_time"] == "每周 12 小时"

    updated = http.patch(
        f"/api/v1/team-recruitments/{team['id']}/responses/mine",
        headers=applicant_headers,
        json={
            "role_key": team["roles"][0]["key"],
            "resume": {
                "personal_info": "会 React、TypeScript 和组件测试",
                "contact_type": "wechat",
                "contact_value": "inline-applicant",
                "self_intro": "希望负责前端交互、状态管理与页面实现",
                "available_time": "每周 14 小时",
                "skills": ["React", "TypeScript", "Vitest"],
            },
            "publish_resume": False,
        },
    )
    assert updated.status_code == 200, updated.text
    assert updated.json()["my_response_resume"]["available_time"] == "每周 14 小时"
    assert updated.json()["my_response_resume_status"] == "draft"

    published = http.patch(
        f"/api/v1/team-recruitments/{team['id']}/responses/mine",
        headers=applicant_headers,
        json={
            "role_key": team["roles"][0]["key"],
            "resume": {
                "personal_info": "会 React、TypeScript 和组件测试",
                "contact_type": "wechat",
                "contact_value": "inline-applicant",
                "self_intro": "希望负责前端交互、状态管理与页面实现",
                "available_time": "每周 14 小时",
                "skills": ["React", "TypeScript", "Vitest"],
            },
            "publish_resume": True,
        },
    )
    assert published.status_code == 200, published.text
    assert published.json()["my_response_resume_status"] == "open"
    public_resumes = http.get(
        "/api/v1/player-resumes",
        headers=applicant_headers,
        params={"q": "组件测试"},
    )
    assert public_resumes.status_code == 200
    assert public_resumes.json()["total"] == 1


def test_team_and_resume_drafts_are_private_until_published(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "draft-owner@example.com", "secret": "test-secret"},
    ).json()
    owner_headers = {"Authorization": f"Bearer {owner['access_token']}"}
    viewer = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "draft-viewer@example.com", "secret": "test-secret"},
    ).json()
    viewer_headers = {"Authorization": f"Bearer {viewer['access_token']}"}

    draft_team = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_name": "私密草稿队伍",
            "contact_value": "draft-owner-contact",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=5)
            ).isoformat(),
            "self_intro": "草稿不应出现在其他人的招募列表",
            "roles": [{"name": "后端", "required_count": 1}],
            "save_as_draft": True,
        },
    )
    assert draft_team.status_code == 201, draft_team.text
    team_id = draft_team.json()["id"]
    assert draft_team.json()["status"] == "draft"
    assert http.get(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        params={"q": "私密草稿队伍"},
    ).json()["total"] == 1
    assert http.get(
        "/api/v1/team-recruitments",
        headers=viewer_headers,
        params={"q": "私密草稿队伍"},
    ).json()["total"] == 0
    assert http.get(
        f"/api/v1/team-recruitments/{team_id}",
        headers=viewer_headers,
    ).status_code == 404
    published_team = http.patch(
        f"/api/v1/team-recruitments/{team_id}",
        headers=owner_headers,
        json={"save_as_draft": False},
    )
    assert published_team.status_code == 200
    assert published_team.json()["status"] == "open"

    draft_resume = http.post(
        "/api/v1/player-resumes",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "personal_info": "仅本人可见的简历草稿",
            "contact_type": "qq",
            "contact_value": "draft-resume-contact",
            "self_intro": "草稿暂不公开",
            "available_time": "每周 5 小时",
            "skills": ["FastAPI"],
            "save_as_draft": True,
        },
    )
    assert draft_resume.status_code == 201, draft_resume.text
    resume_id = draft_resume.json()["id"]
    assert draft_resume.json()["status"] == "draft"
    assert http.get(
        "/api/v1/player-resumes",
        headers=viewer_headers,
        params={"q": "仅本人可见"},
    ).json()["total"] == 0
    assert http.get(
        f"/api/v1/player-resumes/{resume_id}",
        headers=viewer_headers,
    ).status_code == 404
    published_resume = http.patch(
        f"/api/v1/player-resumes/{resume_id}",
        headers=owner_headers,
        json={"save_as_draft": False},
    )
    assert published_resume.status_code == 200
    assert published_resume.json()["status"] == "open"


def test_expired_recruitment_is_closed_and_sorted_last(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "expiry-owner@example.com", "secret": "test-secret"},
    ).json()
    headers = {"Authorization": f"Bearer {owner['access_token']}"}
    prefix = f"过期排序-{uuid4().hex[:6]}"

    def create(name: str, days: int) -> int:
        response = http.post(
            "/api/v1/team-recruitments",
            headers=headers,
            json={
                "competition_id": competition_id,
                "team_name": name,
                "contact_value": "expiry-contact",
                "existing_members": 1,
                "recruitment_deadline": (
                    datetime.now(timezone.utc) + timedelta(days=days)
                ).isoformat(),
                "self_intro": name,
                "roles": [{"name": "测试", "required_count": 1}],
            },
        )
        assert response.status_code == 201, response.text
        return response.json()["id"]

    open_id = create(f"{prefix}-open", 5)
    expired_id = create(f"{prefix}-expired", 5)
    with psycopg.connect(TEST_DSN) as conn:
        conn.execute(
            "UPDATE team_recruitments SET recruitment_deadline = %s WHERE id = %s",
            (datetime.now(timezone.utc) - timedelta(days=1), expired_id),
        )
        conn.commit()

    result = http.get(
        "/api/v1/team-recruitments",
        headers=headers,
        params={"q": prefix},
    )
    assert result.status_code == 200
    items = result.json()["items"]
    assert [item["id"] for item in items] == [open_id, expired_id]
    assert items[0]["status"] == "open"
    assert items[1]["status"] == "closed"


def test_experience_review_and_like_flow(client) -> None:
    http, _ = client
    author = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "experience-author@example.com", "secret": "test-secret"},
    ).json()
    author_headers = {"Authorization": f"Bearer {author['access_token']}"}
    viewer = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "experience-viewer@example.com", "secret": "test-secret"},
    ).json()
    viewer_headers = {"Authorization": f"Bearer {viewer['access_token']}"}
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}

    created = http.post(
        "/api/v1/experiences",
        headers=author_headers,
        json={
            "title": "第一次参加创新创业比赛的经验",
            "content": "从选题、组队到完成原型，记录我踩过的坑和最后形成的协作方式。",
            "tags": ["杂谈", "创新创业"],
            "save_as_draft": False,
        },
    )
    assert created.status_code == 201, created.text
    post_id = created.json()["id"]
    assert created.json()["status"] == "pending"
    assert created.json()["tags"] == ["杂谈", "创新创业"]
    assert all(item["id"] != post_id for item in http.get(
        "/api/v1/experiences",
        headers=viewer_headers,
    ).json()["items"])

    pending = http.get(
        "/api/v1/admin/experiences",
        headers=admin_headers,
        params={"status": "pending"},
    )
    assert pending.status_code == 200
    assert any(item["id"] == post_id for item in pending.json()["items"])

    reviewed = http.patch(
        f"/api/v1/admin/experiences/{post_id}/review",
        headers=admin_headers,
        json={"status": "published", "review_note": "内容完整，可以通过"},
    )
    assert reviewed.status_code == 200, reviewed.text
    assert reviewed.json()["status"] == "published"
    assert reviewed.json()["review_note"] == "内容完整，可以通过"

    visible = http.get("/api/v1/experiences", headers=viewer_headers).json()
    visible_post = next(item for item in visible["items"] if item["id"] == post_id)
    assert visible_post["review_note"] is None
    own_post = next(
        item
        for item in http.get("/api/v1/experiences/mine", headers=author_headers).json()["items"]
        if item["id"] == post_id
    )
    assert own_post["review_note"] == "内容完整，可以通过"
    liked = http.post(f"/api/v1/experiences/{post_id}/like", headers=viewer_headers)
    assert liked.status_code == 200
    assert liked.json() == {"liked": True, "like_count": 1}
    unliked = http.post(f"/api/v1/experiences/{post_id}/like", headers=viewer_headers)
    assert unliked.json() == {"liked": False, "like_count": 0}


def test_admin_announcement_lifecycle(client) -> None:
    http, _ = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    student = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "announcement-reader@example.com", "secret": "test-secret"},
    ).json()
    student_headers = {"Authorization": f"Bearer {student['access_token']}"}
    initial = http.get("/api/v1/announcements", headers=student_headers)
    assert initial.status_code == 200
    assert any(item["title"] == "欢迎来到 Hustomorrow" for item in initial.json())

    title = f"测试公告-{uuid4().hex[:8]}"
    created = http.post(
        "/api/v1/admin/announcements",
        headers=admin_headers,
        json={"title": title, "content": "这是一条测试公告内容。", "published": True},
    )
    assert created.status_code == 201, created.text
    announcement_id = created.json()["id"]
    assert any(item["id"] == announcement_id for item in http.get(
        "/api/v1/announcements",
        headers=student_headers,
    ).json())
    updated = http.patch(
        f"/api/v1/admin/announcements/{announcement_id}",
        headers=admin_headers,
        json={"published": False},
    )
    assert updated.status_code == 200
    assert all(item["id"] != announcement_id for item in http.get(
        "/api/v1/announcements",
        headers=student_headers,
    ).json())
    assert http.delete(
        f"/api/v1/admin/announcements/{announcement_id}",
        headers=admin_headers,
    ).status_code == 204


def test_admin_can_list_and_delete_all_teams_and_resumes(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin-content-owner@example.com", "secret": "test-secret"},
    ).json()
    owner_headers = {"Authorization": f"Bearer {owner['access_token']}"}

    team = http.post(
        "/api/v1/team-recruitments",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "team_name": "管理端删除测试队",
            "contact_type": "qq",
            "contact_value": "admin-team-contact",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=7)
            ).isoformat(),
            "self_intro": "用于验证管理员可以查看和删除任意组队",
            "roles": [{"name": "后端", "required_count": 1}],
        },
    )
    assert team.status_code == 201, team.text
    team_id = team.json()["id"]

    resume = http.post(
        "/api/v1/player-resumes",
        headers=owner_headers,
        json={
            "competition_id": competition_id,
            "personal_info": "管理端简历查看测试",
            "contact_type": "wechat",
            "contact_value": "admin-resume-contact",
            "self_intro": "用于验证管理员可以查看和删除任意简历",
            "available_time": "每周 8 小时",
            "skills": ["FastAPI"],
        },
    )
    assert resume.status_code == 201, resume.text
    resume_id = resume.json()["id"]

    assert http.get("/api/v1/admin/team-recruitments").status_code == 401
    assert http.get(
        "/api/v1/admin/team-recruitments",
        headers=owner_headers,
    ).status_code == 403
    assert http.get("/api/v1/admin/player-resumes").status_code == 401
    assert http.get(
        "/api/v1/admin/player-resumes",
        headers=owner_headers,
    ).status_code == 403

    teams = http.get(
        "/api/v1/admin/team-recruitments",
        headers=admin_headers,
        params={"query": "管理端删除测试队"},
    )
    assert teams.status_code == 200, teams.text
    assert teams.json()["total"] == 1
    assert teams.json()["items"][0]["contact_value"] == "admin-team-contact"

    resumes = http.get(
        "/api/v1/admin/player-resumes",
        headers=admin_headers,
        params={"query": "管理端简历查看测试"},
    )
    assert resumes.status_code == 200, resumes.text
    assert resumes.json()["total"] == 1
    assert resumes.json()["items"][0]["contact_value"] == "admin-resume-contact"

    deleted_team = http.delete(
        f"/api/v1/admin/team-recruitments/{team_id}",
        headers=admin_headers,
    )
    assert deleted_team.status_code == 204, deleted_team.text
    assert http.delete(
        f"/api/v1/admin/team-recruitments/{team_id}",
        headers=admin_headers,
    ).status_code == 404
    assert http.get(
        f"/api/v1/team-recruitments/{team_id}",
        headers=owner_headers,
    ).status_code == 404

    deleted_resume = http.delete(
        f"/api/v1/admin/player-resumes/{resume_id}",
        headers=admin_headers,
    )
    assert deleted_resume.status_code == 204, deleted_resume.text
    assert http.delete(
        f"/api/v1/admin/player-resumes/{resume_id}",
        headers=admin_headers,
    ).status_code == 404
    assert http.get(
        f"/api/v1/player-resumes/{resume_id}",
        headers=owner_headers,
    ).status_code == 404

    with psycopg.connect(TEST_DSN) as conn:
        actions = {
            row[0]
            for row in conn.execute(
                "SELECT action FROM admin_logs "
                "WHERE (target_type = 'team' AND target_id = %s) "
                "OR (target_type = 'resume' AND target_id = %s)",
                (team_id, resume_id),
            ).fetchall()
        }
    assert {"team.delete", "resume.delete"} <= actions


def test_admin_user_stats_and_college_options(client) -> None:
    http, _ = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}

    stats = http.get("/api/v1/admin/users/stats?days=14", headers=admin_headers)
    assert stats.status_code == 200, stats.text
    assert stats.json()["total_users"] >= 1
    assert len(stats.json()["daily_signups"]) == 14

    college_name = f"测试新学院-{uuid4().hex[:8]}"
    created = http.post(
        "/api/v1/admin/college-options",
        headers=admin_headers,
        json={"name": college_name, "sort_order": 999, "active": True},
    )
    assert created.status_code == 201, created.text
    option_id = created.json()["id"]
    options = http.get("/api/v1/options").json()
    assert college_name in options["colleges"]
    assert set(options["club_colleges"]) == {*options["colleges"], "启明学院", "校级组织"}

    student = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "college-option@example.com", "secret": "test-secret"},
    ).json()
    student_headers = {"Authorization": f"Bearer {student['access_token']}"}
    updated = http.patch(
        "/api/v1/users/me",
        headers=student_headers,
        json={"college": college_name},
    )
    assert updated.status_code == 200, updated.text

    disabled = http.patch(
        f"/api/v1/admin/college-options/{option_id}",
        headers=admin_headers,
        json={"active": False},
    )
    assert disabled.status_code == 200
    assert college_name not in http.get("/api/v1/options").json()["colleges"]


def test_team_custom_role_counts_and_deadline(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "role-count-owner@example.com", "secret": "test-secret"},
    ).json()
    headers = {"Authorization": f"Bearer {owner['access_token']}"}
    created = http.post(
        "/api/v1/team-recruitments",
        headers=headers,
        json={
            "competition_id": competition_id,
            "team_name": "自定义岗位测试队",
            "contact_type": "qq",
            "contact_value": "40004",
            "existing_members": 2,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=10)
            ).isoformat(),
            "self_intro": "需要两名前端和一名美术",
            "roles": [
                {"name": "前端", "required_count": 2},
                {"name": "美术", "required_count": 1},
            ],
            "commitment_hours": None,
            "collaboration_mode": None,
        },
    )
    assert created.status_code == 201, created.text
    team = created.json()
    assert team["expected_recruits"] == 3
    assert team["team_size"] == 5
    assert [(role["name"], role["required_count"]) for role in team["roles"]] == [
        ("前端", 2),
        ("美术", 1),
    ]

    expired = http.post(
        "/api/v1/team-recruitments",
        headers=headers,
        json={
            "competition_id": competition_id,
            "team_name": "过期邀请测试队",
            "contact_value": "40004",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) - timedelta(days=1)
            ).isoformat(),
            "self_intro": "过期邀请不应创建",
            "roles": [{"name": "测试", "required_count": 1}],
        },
    )
    assert expired.status_code == 422
    assert expired.json()["detail"]["code"] == "DEADLINE_PASSED"


def test_resume_invitation_join_flow(client) -> None:
    http, competition_id = client
    admin = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "admin@example.com", "secret": "test-secret"},
    ).json()
    admin_headers = {"Authorization": f"Bearer {admin['access_token']}"}
    http.post(
        f"/api/v1/admin/competitions/{competition_id}/publish",
        headers=admin_headers,
    )
    team_owner = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "resume-team-owner@example.com", "secret": "test-secret"},
    ).json()
    team_headers = {"Authorization": f"Bearer {team_owner['access_token']}"}
    player = http.post(
        "/api/v1/auth/dev-login",
        json={"email": "resume-player@example.com", "secret": "test-secret"},
    ).json()
    player_headers = {"Authorization": f"Bearer {player['access_token']}"}

    team = http.post(
        "/api/v1/team-recruitments",
        headers=team_headers,
        json={
            "competition_id": competition_id,
            "team_name": "简历邀请测试队",
            "contact_value": "50005",
            "existing_members": 1,
            "recruitment_deadline": (
                datetime.now(timezone.utc) + timedelta(days=8)
            ).isoformat(),
            "self_intro": "队伍正在邀请有后端经验的同学",
            "roles": [{"name": "后端", "required_count": 1}],
        },
    ).json()
    resume = http.post(
        "/api/v1/player-resumes",
        headers=player_headers,
        json={
            "competition_id": competition_id,
            "personal_info": "计算机学院学生，有 FastAPI 项目经验",
            "contact_type": "qq",
            "contact_value": "60006",
            "self_intro": "希望加入一支认真完成比赛原型的队伍",
            "available_time": "每周 10 小时，周末可线下",
            "skills": ["Python", "FastAPI", "PostgreSQL"],
        },
    )
    assert resume.status_code == 201, resume.text
    resume_id = resume.json()["id"]

    mine = http.get("/api/v1/player-resumes/mine", headers=player_headers)
    assert mine.status_code == 200
    assert mine.json()["total"] == 1

    invitation = http.post(
        f"/api/v1/player-resumes/{resume_id}/invitations",
        headers=team_headers,
        json={
            "team_id": team["id"],
            "role_key": team["roles"][0]["key"],
            "message": "想邀请你负责后端并一起跑通原型",
        },
    )
    assert invitation.status_code == 201, invitation.text
    invitation_id = invitation.json()["id"]
    invited_resume = http.get(
        f"/api/v1/player-resumes/{resume_id}",
        headers=team_headers,
    )
    assert invited_resume.status_code == 200
    assert invited_resume.json()["sent_invitation_status"] == "pending"
    incoming = http.get("/api/v1/resume-invitations/mine", headers=player_headers)
    assert incoming.status_code == 200
    assert incoming.json()["total"] == 1

    accepted = http.post(
        f"/api/v1/resume-invitations/{invitation_id}/accept",
        headers=player_headers,
    )
    assert accepted.status_code == 200, accepted.text
    assert accepted.json()["status"] == "accepted"
    accepted_retry = http.post(
        f"/api/v1/resume-invitations/{invitation_id}/accept",
        headers=player_headers,
    )
    assert accepted_retry.status_code == 200
    assert accepted_retry.json()["status"] == "accepted"
    answered_resume = http.get(
        f"/api/v1/player-resumes/{resume_id}",
        headers=team_headers,
    )
    assert answered_resume.status_code == 200
    assert answered_resume.json()["sent_invitation_status"] == "accepted"

    joined = http.get(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=player_headers,
    )
    assert joined.status_code == 200
    assert joined.json()["accepted_count"] == 1
    assert joined.json()["roles"][0]["accepted_count"] == 1
    assert joined.json()["is_full"] is True
    assert {member["id"] for member in joined.json()["members"]} == {
        team_owner["user"]["id"],
        player["user"]["id"],
    }
    leave = http.delete(
        f"/api/v1/teams/{team['team_id']}/membership",
        headers=player_headers,
    )
    assert leave.status_code == 204
    after_leave = http.get(
        f"/api/v1/team-recruitments/{team['id']}",
        headers=team_headers,
    )
    assert after_leave.status_code == 200
    assert after_leave.json()["occupied_count"] == 1
    assert after_leave.json()["accepted_count"] == 0
    assert after_leave.json()["is_full"] is False
    assert {member["id"] for member in after_leave.json()["members"]} == {
        team_owner["user"]["id"]
    }
    assert http.delete(
        f"/api/v1/player-resumes/{resume_id}",
        headers=team_headers,
    ).status_code == 403
    assert http.delete(
        f"/api/v1/player-resumes/{resume_id}",
        headers=player_headers,
    ).status_code == 204
    assert http.get(
        f"/api/v1/player-resumes/{resume_id}",
        headers=player_headers,
    ).status_code == 404
