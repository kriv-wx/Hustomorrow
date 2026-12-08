from typing import Literal

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, get_optional_user
from app.models import User
from app.schemas.competition import CompetitionOut, FeedbackCreate, FeedbackOut
from app.schemas.common import Page
from app.services.competition import (
    get_published,
    list_competitions,
    public_competition,
    recommended_competitions,
)
from app.services.feedback import feedback_out, submit_feedback


router = APIRouter(prefix="/competitions", tags=["competitions"])


@router.get("", response_model=Page[CompetitionOut])
def competitions(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    event_type: Literal["competition", "exam"] | None = None,
    category: str | None = None,
    college: str | None = None,
    q: str | None = None,
    deadline_status: Literal["upcoming", "expired", "unknown"] | None = None,
    sort: Literal["deadline", "latest"] = "deadline",
    subscribed: bool = False,
    user: User | None = Depends(get_optional_user),
    db: Session = Depends(get_db),
) -> Page[CompetitionOut]:
    if subscribed and user is None:
        raise error(401, "AUTH_REQUIRED", "请先登录")
    return list_competitions(
        db,
        page=page,
        page_size=page_size,
        event_type=event_type,
        category=category,
        college=college,
        query=q,
        status=deadline_status,
        sort=sort,
        subscribed=subscribed,
        user_id=user.id if user else None,
    )


@router.get("/recommended", response_model=list[CompetitionOut])
def recommended(
    limit: int = Query(20, ge=1, le=50),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> list[CompetitionOut]:
    return recommended_competitions(db, user, limit)


@router.get("/{competition_id}", response_model=CompetitionOut)
def competition_detail(
    competition_id: int,
    db: Session = Depends(get_db),
) -> CompetitionOut:
    competition = get_published(db, competition_id)
    if competition is None:
        raise error(404, "NOT_FOUND", "赛事不存在或已下架")
    return public_competition(competition)


@router.post("/{competition_id}/feedback", response_model=FeedbackOut, status_code=201)
def create_feedback(
    competition_id: int,
    body: FeedbackCreate,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> FeedbackOut:
    competition = get_published(db, competition_id)
    if competition is None:
        raise error(404, "NOT_FOUND", "赛事不存在或已下架")
    feedback = submit_feedback(db, competition, user, body.reason, body.detail)
    return feedback_out(feedback)
