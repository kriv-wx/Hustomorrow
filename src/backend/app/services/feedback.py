from datetime import datetime, timezone
import json

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.deps import error
from app.models import AdminLog, Competition, CompetitionFeedback, User
from app.schemas.competition import (
    AdminFeedbackOut,
    FeedbackOut,
    ReporterOut,
)
from app.schemas.common import Page
from app.services.competition import public_competition


TRANSITIONS = {
    "open": {"in_review", "resolved", "closed"},
    "in_review": {"open", "resolved", "closed"},
    "resolved": {"closed"},
    "closed": set(),
}


def submit_feedback(
    db: Session,
    competition: Competition,
    user: User,
    reason: str,
    detail: str | None,
) -> CompetitionFeedback:
    feedback = CompetitionFeedback(
        competition_id=competition.id,
        user_id=user.id,
        reason=reason,
        detail=detail,
        status="open",
    )
    db.add(feedback)
    db.commit()
    db.refresh(feedback)
    return feedback


def feedback_out(feedback: CompetitionFeedback) -> FeedbackOut:
    return FeedbackOut.model_validate(feedback)


def _admin_feedback_out(db: Session, feedback: CompetitionFeedback) -> AdminFeedbackOut:
    competition = db.get(Competition, feedback.competition_id)
    reporter = db.get(User, feedback.user_id)
    payload = AdminFeedbackOut.model_validate(feedback)
    payload.competition = public_competition(competition) if competition else None
    payload.reporter = ReporterOut.model_validate(reporter) if reporter else None
    return payload


admin_feedback_out = _admin_feedback_out


def list_admin_feedback(
    db: Session,
    *,
    status: str | None,
    page: int,
    page_size: int,
) -> Page[AdminFeedbackOut]:
    conditions = []
    if status:
        conditions.append(CompetitionFeedback.status == status)
    total = db.scalar(
        select(func.count()).select_from(CompetitionFeedback).where(*conditions)
    ) or 0
    rows = db.scalars(
        select(CompetitionFeedback)
        .where(*conditions)
        .order_by(CompetitionFeedback.created_at.asc(), CompetitionFeedback.id.asc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[_admin_feedback_out(db, row) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def update_feedback(
    db: Session,
    feedback: CompetitionFeedback,
    *,
    status: str | None,
    resolution: str | None,
    admin: User,
) -> CompetitionFeedback:
    if status and status != feedback.status:
        allowed = TRANSITIONS.get(feedback.status, set())
        if status not in allowed:
            raise error(409, "INVALID_STATUS_TRANSITION", "反馈状态不能这样变更")
        feedback.status = status
    if resolution is not None:
        feedback.resolution = resolution
    if status in {"resolved", "closed"}:
        feedback.resolved_by = admin.id
        feedback.resolved_at = datetime.now(timezone.utc)
    log_admin_action(
        db,
        admin,
        "feedback.update",
        "feedback",
        feedback.id,
        detail=json.dumps(
            {"status": status, "resolution": resolution},
            ensure_ascii=False,
        ),
    )
    db.commit()
    db.refresh(feedback)
    return feedback


def log_admin_action(
    db: Session,
    admin: User,
    action: str,
    target_type: str,
    target_id: int | None,
    detail: str | None = None,
) -> None:
    db.add(
        AdminLog(
            admin_id=admin.id,
            action=action,
            target_type=target_type,
            target_id=target_id,
            detail=detail,
        )
    )
