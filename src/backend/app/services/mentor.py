from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session

from app.models import Mentor
from app.schemas.common import Page
from app.schemas.mentor import MentorOut


def list_mentors(
    db: Session,
    *,
    page: int,
    page_size: int,
    college: str | None = None,
    query: str | None = None,
) -> Page[MentorOut]:
    conditions = []
    if college:
        conditions.append(Mentor.college == college)
    if query:
        pattern = f"%{query}%"
        conditions.append(
            or_(
                Mentor.name.ilike(pattern),
                Mentor.research_direction.ilike(pattern),
            )
        )
    total = db.scalar(select(func.count()).select_from(Mentor).where(*conditions)) or 0
    rows = db.scalars(
        select(Mentor)
        .where(*conditions)
        .order_by(Mentor.college.asc(), Mentor.name.asc(), Mentor.id.asc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[MentorOut.model_validate(row) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def get_mentor(db: Session, mentor_id: int) -> Mentor | None:
    return db.get(Mentor, mentor_id)
