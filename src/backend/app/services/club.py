from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session

from app.models import Club
from app.schemas.club import ClubOut
from app.schemas.common import Page


def list_clubs(
    db: Session,
    *,
    page: int,
    page_size: int,
    category: str | None = None,
    college: str | None = None,
    q: str | None = None,
) -> Page[ClubOut]:
    conditions = [Club.status == "published"]
    if category:
        conditions.append(Club.category == category)
    if college:
        conditions.append(Club.college == college)
    if q and (keyword := q.strip()):
        pattern = f"%{keyword}%"
        conditions.append(
            or_(
                Club.name.ilike(pattern),
                Club.summary.ilike(pattern),
                Club.description.ilike(pattern),
            )
        )
    total = db.scalar(select(func.count()).select_from(Club).where(*conditions)) or 0
    rows = db.scalars(
        select(Club)
        .where(*conditions)
        .order_by(Club.sort_order.asc(), Club.id.asc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[ClubOut.model_validate(row) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def list_admin_clubs(db: Session) -> list[Club]:
    return list(db.scalars(select(Club).order_by(Club.sort_order.asc(), Club.id.asc())).all())
