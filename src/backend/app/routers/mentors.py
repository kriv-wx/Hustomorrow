from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error
from app.schemas.common import Page
from app.schemas.mentor import MentorOut
from app.services.mentor import get_mentor, list_mentors


router = APIRouter(prefix="/mentors", tags=["mentors"])


@router.get("", response_model=Page[MentorOut])
def mentors(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    college: str | None = None,
    q: str | None = None,
    db: Session = Depends(get_db),
) -> Page[MentorOut]:
    return list_mentors(
        db,
        page=page,
        page_size=page_size,
        college=college,
        query=q,
    )


@router.get("/{mentor_id}", response_model=MentorOut)
def mentor_detail(mentor_id: int, db: Session = Depends(get_db)) -> MentorOut:
    mentor = get_mentor(db, mentor_id)
    if mentor is None:
        raise error(404, "NOT_FOUND", "导师不存在")
    return MentorOut.model_validate(mentor)
