import json
from datetime import date, datetime, timedelta, timezone
from typing import Literal

from fastapi import APIRouter, Depends, Query, Response
from sqlalchemy import Date, cast, delete, func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.constants import CLUB_CATEGORIES
from app.core.database import get_db
from app.deps import error, require_admin
from app.models import (
    Club,
    CollegeOption,
    Competition,
    CompetitionFeedback,
    ExternalIdentity,
    PlayerResume,
    TeamRecruitment,
    User,
)
from app.schemas.admin import SignupPoint, UserStatsOut
from app.schemas.club import AdminClubCreate, AdminClubOut, AdminClubUpdate
from app.schemas.common import BEIJING, Page
from app.schemas.competition import (
    AdminCompetitionOut,
    AdminCompetitionUpdate,
    AdminFeedbackOut,
    FeedbackUpdate,
)
from app.schemas.options import (
    CollegeOptionCreate,
    CollegeOptionOut,
    CollegeOptionUpdate,
)
from app.schemas.resume import PlayerResumeOut
from app.schemas.team import TeamRecruitmentOut
from app.services.club import list_admin_clubs
from app.services.competition import admin_competition, get_any
from app.services.college import (
    create_college_option,
    list_college_options,
    update_college_option,
)
from app.services.feedback import (
    admin_feedback_out,
    list_admin_feedback,
    log_admin_action,
    update_feedback,
)
from app.services.resume import list_admin_resumes
from app.services.team import list_admin_recruitments


router = APIRouter(prefix="/admin", tags=["admin"])

DEADLINE_FIELDS = {"deadline", "deadline_precision", "deadline_evidence"}
EDITABLE_COMPETITION_FIELDS = {
    "event_type",
    "title",
    "deadline",
    "deadline_precision",
    "deadline_evidence",
    "target_colleges",
    "category",
    "tags",
    "summary",
    "attachment_url",
    "visibility_status",
}


@router.get("/users/stats", response_model=UserStatsOut)
def admin_user_stats(
    days: int = Query(14, ge=7, le=90),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> UserStatsOut:
    del admin
    now_local = datetime.now(BEIJING)
    start_day = now_local.date() - timedelta(days=days - 1)
    start_utc = datetime.combine(start_day, datetime.min.time(), tzinfo=BEIJING).astimezone(
        timezone.utc
    )
    total = db.scalar(select(func.count()).select_from(User)) or 0
    registered = db.scalar(
        select(func.count()).select_from(User).where(User.email.is_not(None))
    ) or 0
    email_registered = db.scalar(
        select(func.count(func.distinct(ExternalIdentity.user_id))).where(
            ExternalIdentity.provider == "supabase", ExternalIdentity.email.is_not(None),
        )
    ) or 0
    active_30d = db.scalar(
        select(func.count())
        .select_from(User)
        .where(User.last_login_at >= now_local.astimezone(timezone.utc) - timedelta(days=30))
    ) or 0
    local_day = cast(func.timezone("Asia/Shanghai", User.created_at), Date)
    rows = db.execute(
        select(local_day.label("day"), func.count())
        .where(User.created_at >= start_utc)
        .group_by(local_day)
        .order_by(local_day)
    ).all()
    counts = {str(day): int(count) for day, count in rows}
    series = [
        SignupPoint(
            date=(start_day + timedelta(days=offset)).isoformat(),
            count=counts.get((start_day + timedelta(days=offset)).isoformat(), 0),
        )
        for offset in range(days)
    ]
    today = now_local.date().isoformat()
    return UserStatsOut(
        total_users=total,
        registered_users=registered,
        email_registered_users=email_registered,
        guest_users=total - registered,
        active_users_30d=active_30d,
        new_today=counts.get(today, 0),
        new_last_7_days=sum(point.count for point in series[-7:]),
        daily_signups=series,
    )


@router.get("/college-options", response_model=list[CollegeOptionOut])
def admin_college_options(
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> list[CollegeOptionOut]:
    del admin
    return [CollegeOptionOut.model_validate(row) for row in list_college_options(db)]


@router.post("/college-options", response_model=CollegeOptionOut, status_code=201)
def admin_create_college_option(
    body: CollegeOptionCreate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> CollegeOptionOut:
    del admin
    try:
        option = create_college_option(db, body)
    except IntegrityError:
        db.rollback()
        raise error(409, "COLLEGE_EXISTS", "该学院已经存在") from None
    return CollegeOptionOut.model_validate(option)


@router.patch("/college-options/{option_id}", response_model=CollegeOptionOut)
def admin_update_college_option(
    option_id: int,
    body: CollegeOptionUpdate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> CollegeOptionOut:
    del admin
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    option = db.get(CollegeOption, option_id)
    if option is None:
        raise error(404, "NOT_FOUND", "学院选项不存在")
    try:
        option = update_college_option(db, option, body)
    except IntegrityError:
        db.rollback()
        raise error(409, "COLLEGE_EXISTS", "该学院已经存在") from None
    return CollegeOptionOut.model_validate(option)


@router.get("/feedback", response_model=Page[AdminFeedbackOut])
def admin_feedback(
    status: Literal["open", "in_review", "resolved", "closed"] | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Page[AdminFeedbackOut]:
    return list_admin_feedback(db, status=status, page=page, page_size=page_size)


@router.get("/team-recruitments", response_model=Page[TeamRecruitmentOut])
def admin_team_recruitments(
    query: str | None = Query(None, max_length=100),
    status: Literal["draft", "open", "full", "closed"] | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Page[TeamRecruitmentOut]:
    return list_admin_recruitments(
        db,
        admin,
        page=page,
        page_size=page_size,
        query=query,
        status=status,
    )


@router.delete("/team-recruitments/{recruitment_id}", status_code=204, response_class=Response)
def admin_delete_team_recruitment(
    recruitment_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Response:
    team = db.get(TeamRecruitment, recruitment_id, with_for_update=True)
    if team is None:
        raise error(404, "NOT_FOUND", "组队信息不存在")
    detail = {
        "team_name": team.team_name,
        "owner_id": team.owner_id,
        "competition_id": team.competition_id,
        "status": team.status,
    }
    log_admin_action(
        db,
        admin,
        "team.delete",
        "team",
        team.id,
        detail=json.dumps(detail, ensure_ascii=False),
    )
    db.delete(team)
    db.commit()
    return Response(status_code=204)


@router.get("/player-resumes", response_model=Page[PlayerResumeOut])
def admin_player_resumes(
    query: str | None = Query(None, max_length=100),
    status: Literal["open", "closed"] | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Page[PlayerResumeOut]:
    return list_admin_resumes(
        db,
        admin,
        page=page,
        page_size=page_size,
        query=query,
        status=status,
    )


@router.delete("/player-resumes/{resume_id}", status_code=204, response_class=Response)
def admin_delete_player_resume(
    resume_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Response:
    resume = db.get(PlayerResume, resume_id, with_for_update=True)
    if resume is None:
        raise error(404, "NOT_FOUND", "个人简历不存在")
    detail = {
        "owner_id": resume.owner_id,
        "competition_id": resume.competition_id,
        "status": resume.status,
        "skills": resume.skills,
    }
    log_admin_action(
        db,
        admin,
        "resume.delete",
        "resume",
        resume.id,
        detail=json.dumps(detail, ensure_ascii=False),
    )
    db.delete(resume)
    db.commit()
    return Response(status_code=204)


@router.patch("/feedback/{feedback_id}", response_model=AdminFeedbackOut)
def admin_update_feedback(
    feedback_id: int,
    body: FeedbackUpdate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminFeedbackOut:
    changes_feedback = body.status is not None or body.resolution is not None
    if not changes_feedback and body.competition_patch is None:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    feedback = db.get(CompetitionFeedback, feedback_id, with_for_update=True)
    if feedback is None:
        raise error(404, "NOT_FOUND", "反馈不存在")
    if body.expected_updated_at is not None and body.expected_updated_at != feedback.updated_at:
        raise error(409, "FEEDBACK_CHANGED", "反馈已更新，请重新打开详情")
    if body.competition_patch is not None:
        if body.competition_patch.expected_updated_at is None:
            raise error(422, "MISSING_COMPETITION_VERSION", "请先读取赛事最新信息")
        _apply_competition_patch(db, feedback.competition_id, body.competition_patch, admin, feedback_id=feedback.id)
    if changes_feedback:
        update_feedback(db, feedback, status=body.status, resolution=body.resolution, admin=admin)
    else:
        db.commit()
    return admin_feedback_out(db, feedback)


@router.get("/competitions", response_model=Page[AdminCompetitionOut])
def admin_competitions(
    status: Literal["published", "unpublished"] | None = None,
    event_type: Literal["competition", "exam"] | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Page[AdminCompetitionOut]:
    conditions = []
    if status:
        conditions.append(Competition.visibility_status == status)
    if event_type:
        conditions.append(Competition.event_type == event_type)
    total = db.scalar(select(func.count()).select_from(Competition).where(*conditions)) or 0
    rows = db.scalars(
        select(Competition)
        .where(*conditions)
        .order_by(Competition.created_at.desc(), Competition.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[admin_competition(row) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


@router.get("/competitions/{competition_id}", response_model=AdminCompetitionOut)
def admin_competition_detail(
    competition_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminCompetitionOut:
    competition = get_any(db, competition_id)
    if competition is None:
        raise error(404, "NOT_FOUND", "赛事不存在")
    return admin_competition(competition)


@router.patch("/competitions/{competition_id}", response_model=AdminCompetitionOut)
def admin_update_competition(
    competition_id: int,
    body: AdminCompetitionUpdate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminCompetitionOut:
    competition = _apply_competition_patch(db, competition_id, body, admin)
    db.commit()
    db.refresh(competition)
    return admin_competition(competition)


def _apply_competition_patch(
    db: Session,
    competition_id: int,
    body: AdminCompetitionUpdate,
    admin: User,
    *,
    feedback_id: int | None = None,
) -> Competition:
    competition = db.get(Competition, competition_id, with_for_update=True)
    if competition is None:
        raise error(404, "NOT_FOUND", "赛事不存在")
    if body.expected_updated_at is not None and body.expected_updated_at != competition.updated_at:
        raise error(409, "COMPETITION_CHANGED", "赛事已有更新，请重新核对后再保存")
    fields = set(body.model_fields_set)
    updates: dict[str, object] = {}

    if fields & DEADLINE_FIELDS:
        if not DEADLINE_FIELDS <= fields:
            raise error(
                422,
                "INVALID_DEADLINE",
                "deadline、deadline_precision、deadline_evidence 必须一起修改",
            )
        deadline = body.deadline
        precision = body.deadline_precision
        evidence = body.deadline_evidence
        if deadline is None:
            if precision is not None or evidence is not None:
                raise error(422, "INVALID_DEADLINE", "截止时间为空时精度和证据也必须为空")
        else:
            if deadline.tzinfo is None:
                raise error(422, "INVALID_DEADLINE", "截止时间必须包含时区")
            if precision not in {"datetime", "date"}:
                raise error(422, "INVALID_DEADLINE", "截止时间精度不合法")
            if not evidence or not evidence.strip():
                raise error(422, "INVALID_DEADLINE", "截止时间必须有原文证据")
            if precision == "date":
                local = deadline.astimezone(BEIJING)
                if (local.hour, local.minute) != (23, 59):
                    raise error(422, "INVALID_DEADLINE", "日期精度的截止时间应为当天 23:59")
        updates.update(
            deadline=deadline,
            deadline_precision=precision,
            deadline_evidence=evidence,
        )

    for key in fields - DEADLINE_FIELDS:
        if key not in EDITABLE_COMPETITION_FIELDS:
            continue
        value = getattr(body, key)
        if key in {
            "event_type",
            "title",
            "target_colleges",
            "category",
            "tags",
            "summary",
            "visibility_status",
        } and value is None:
            raise error(422, "INVALID_FIELD", f"{key} 不能为空")
        updates[key] = value
    if not updates:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")

    before = {key: getattr(competition, key) for key in updates}
    if "deadline" in updates:
        if updates["deadline"] is not None:
            competition.deadline_review = None
        elif competition.deadline_review is None:
            competition.deadline_review = {
                "content_hash": competition.content_hash,
                "rejected_evidence": competition.deadline_evidence,
            }
    for key, value in updates.items():
        setattr(competition, key, value)
    manual_fields = set(updates) - {"deadline_precision", "deadline_evidence"}
    competition.manual_fields = sorted(set(competition.manual_fields) | manual_fields)
    competition.updated_at = func.clock_timestamp()
    audit = {"before": before, "after": updates}
    if feedback_id is not None:
        audit["feedback_id"] = feedback_id
    log_admin_action(
        db,
        admin,
        "competition.update",
        "competition",
        competition.id,
        detail=json.dumps(
            audit,
            ensure_ascii=False,
            default=str,
        ),
    )
    return competition


@router.post("/competitions/{competition_id}/publish", response_model=AdminCompetitionOut)
def publish_competition(
    competition_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminCompetitionOut:
    return _change_competition_visibility(db, competition_id, "published", admin)


@router.post("/competitions/{competition_id}/unpublish", response_model=AdminCompetitionOut)
def unpublish_competition(
    competition_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminCompetitionOut:
    return _change_competition_visibility(db, competition_id, "unpublished", admin)


def _change_competition_visibility(db: Session, competition_id: int, status: str, admin: User) -> AdminCompetitionOut:
    competition = db.get(Competition, competition_id, with_for_update=True)
    if competition is None:
        raise error(404, "NOT_FOUND", "赛事不存在")
    competition.visibility_status = status
    competition.manual_fields = sorted(set(competition.manual_fields) | {"visibility_status"})
    competition.updated_at = func.clock_timestamp()
    action = "competition.publish" if status == "published" else "competition.unpublish"
    log_admin_action(db, admin, action, "competition", competition.id)
    db.commit()
    db.refresh(competition)
    return admin_competition(competition)


@router.get("/clubs", response_model=list[AdminClubOut])
def admin_clubs(
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> list[AdminClubOut]:
    return [AdminClubOut.model_validate(club) for club in list_admin_clubs(db)]


def _validate_club_values(values: dict) -> None:
    category = values.get("category")
    if category is not None and category not in CLUB_CATEGORIES:
        raise error(422, "INVALID_CATEGORY", "社团类别不合法")
    status = values.get("status")
    if status is not None and status not in {"draft", "published", "hidden"}:
        raise error(422, "INVALID_STATUS", "社团状态不合法")
    official_url = values.get("official_url")
    if official_url is not None and not official_url.startswith("https://"):
        raise error(422, "INVALID_URL", "官网链接必须使用 https")


@router.post("/clubs", response_model=AdminClubOut, status_code=201)
def admin_create_club(
    body: AdminClubCreate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminClubOut:
    values = body.model_dump()
    _validate_club_values(values)
    club = Club(**values)
    db.add(club)
    try:
        db.flush()
    except IntegrityError:
        db.rollback()
        raise error(409, "SLUG_EXISTS", "社团 slug 已存在") from None
    log_admin_action(
        db,
        admin,
        "club.create",
        "club",
        club.id,
        detail=json.dumps({"slug": club.slug, "status": club.status}, ensure_ascii=False),
    )
    db.commit()
    db.refresh(club)
    return AdminClubOut.model_validate(club)


@router.patch("/clubs/{club_id}", response_model=AdminClubOut)
def admin_update_club(
    club_id: int,
    body: AdminClubUpdate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AdminClubOut:
    club = db.get(Club, club_id, with_for_update=True)
    if club is None:
        raise error(404, "NOT_FOUND", "社团不存在")
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    updates = {
        key: getattr(body, key)
        for key in body.model_fields_set
        if key in {
            "name",
            "category",
            "college",
            "summary",
            "description",
            "official_url",
            "logo_url",
            "status",
            "sort_order",
        }
    }
    for key in {"name", "category", "college", "summary", "official_url", "status", "sort_order"}:
        if key in updates and updates[key] is None:
            raise error(422, "INVALID_FIELD", f"{key} 不能为空")
    _validate_club_values(updates)
    if not updates:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    before = {key: getattr(club, key) for key in updates}
    for key, value in updates.items():
        setattr(club, key, value)
    log_admin_action(
        db,
        admin,
        "club.update",
        "club",
        club.id,
        detail=json.dumps({"before": before, "after": updates}, ensure_ascii=False, default=str),
    )
    db.commit()
    db.refresh(club)
    return AdminClubOut.model_validate(club)


@router.delete("/clubs/{club_id}", status_code=204, response_class=Response)
def admin_delete_club(
    club_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Response:
    club = db.execute(
        delete(Club)
        .where(Club.id == club_id)
        .returning(Club.id, Club.slug, Club.name, Club.status)
    ).one_or_none()
    if club is None:
        raise error(404, "NOT_FOUND", "社团不存在")
    log_admin_action(
        db,
        admin,
        "club.delete",
        "club",
        club.id,
        detail=json.dumps({"slug": club.slug, "name": club.name, "status": club.status}, ensure_ascii=False),
    )
    db.commit()
    return Response(status_code=204)
