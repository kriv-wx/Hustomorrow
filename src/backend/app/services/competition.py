from datetime import datetime, timezone

from sqlalchemy import case, func, or_, select
from sqlalchemy.orm import Session

from app.models import Competition, CompetitionSubscription, User
from app.schemas.competition import AdminCompetitionOut, CompetitionOut
from app.schemas.common import Page


def deadline_status(deadline: datetime | None, now: datetime | None = None) -> str:
    if deadline is None:
        return "unknown"
    now = now or datetime.now(timezone.utc)
    if deadline.tzinfo is None:
        deadline = deadline.replace(tzinfo=timezone.utc)
    return "upcoming" if deadline >= now else "expired"


def public_competition(competition: Competition) -> CompetitionOut:
    payload = CompetitionOut.model_validate(competition)
    payload.deadline_status = deadline_status(competition.deadline)  # type: ignore[assignment]
    return payload


def admin_competition(competition: Competition) -> AdminCompetitionOut:
    payload = AdminCompetitionOut.model_validate(competition)
    payload.deadline_status = deadline_status(competition.deadline)  # type: ignore[assignment]
    return payload


def _escape_like(value: str) -> str:
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")


def list_competitions(
    db: Session,
    *,
    page: int,
    page_size: int,
    event_type: str | None = None,
    category: str | None = None,
    college: str | None = None,
    query: str | None = None,
    status: str | None = None,
    sort: str = "deadline",
    subscribed: bool = False,
    user_id: int | None = None,
) -> Page[CompetitionOut]:
    now = datetime.now(timezone.utc)
    conditions = [Competition.visibility_status == "published"]
    if event_type:
        conditions.append(Competition.event_type == event_type)
    if category:
        conditions.append(Competition.category == category)
    if college:
        conditions.append(
            or_(
                Competition.target_colleges.contains([college]),
                func.cardinality(Competition.target_colleges) == 0,
            )
        )
    if subscribed and user_id is not None:
        conditions.append(
            Competition.id.in_(
                select(CompetitionSubscription.competition_id).where(
                    CompetitionSubscription.user_id == user_id
                )
            )
        )
    if query:
        pattern = f"%{_escape_like(query)}%"
        conditions.append(
            or_(
                Competition.title.ilike(pattern, escape="\\"),
                Competition.summary.ilike(pattern, escape="\\"),
            )
        )
    if status == "unknown":
        conditions.append(Competition.deadline.is_(None))
    elif status == "upcoming":
        conditions.append(Competition.deadline.is_not(None))
        conditions.append(Competition.deadline >= now)
    elif status == "expired":
        conditions.append(Competition.deadline.is_not(None))
        conditions.append(Competition.deadline < now)

    total = db.scalar(select(func.count()).select_from(Competition).where(*conditions)) or 0
    statement = select(Competition).where(*conditions)
    if sort == "latest":
        statement = statement.order_by(Competition.created_at.desc(), Competition.id.desc())
    else:
        order = case(
            (Competition.deadline.is_(None), 1),
            (Competition.deadline < now, 2),
            else_=0,
        )
        statement = statement.order_by(
            order,
            Competition.deadline.asc().nulls_last(),
            Competition.created_at.desc(),
        )
    rows = db.scalars(
        statement.offset((page - 1) * page_size).limit(page_size)
    ).all()
    items = [public_competition(row) for row in rows]
    return Page(
        items=items,
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def get_published(db: Session, competition_id: int) -> Competition | None:
    return db.scalar(
        select(Competition).where(
            Competition.id == competition_id,
            Competition.visibility_status == "published",
        )
    )


def get_any(db: Session, competition_id: int) -> Competition | None:
    return db.get(Competition, competition_id)


def recommended_competitions(db: Session, user: User, limit: int = 20) -> list[CompetitionOut]:
    now = datetime.now(timezone.utc)
    rows = db.scalars(
        select(Competition).where(
            Competition.visibility_status == "published",
            or_(Competition.deadline.is_(None), Competition.deadline >= now),
        )
    ).all()
    if not rows:
        return []

    college = user.college or ""

    def score(competition: Competition) -> int:
        if college and (
            not competition.target_colleges
            or college in competition.target_colleges
        ):
            return 2
        return 0

    if college:
        rows = sorted(
            rows,
            key=lambda item: (
                -score(item),
                item.deadline is None,
                item.deadline or datetime.max.replace(tzinfo=timezone.utc),
                -item.id,
            ),
        )
    else:
        rows = sorted(rows, key=lambda item: (-item.id,))
    return [public_competition(row) for row in rows[:limit]]


def apply_admin_update(
    competition: Competition,
    updates: dict,
) -> None:
    for key, value in updates.items():
        setattr(competition, key, value)
