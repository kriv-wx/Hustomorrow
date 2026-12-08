from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.deps import error
from app.models import Competition, CompetitionSubscription, User


def get_subscribed_ids(db: Session, user: User) -> list[int]:
    return list(
        db.scalars(
            select(CompetitionSubscription.competition_id).where(
                CompetitionSubscription.user_id == user.id
            )
        )
    )


def replace_subscriptions(db: Session, user: User, competition_ids: list[int]) -> list[int]:
    unique_ids = list(dict.fromkeys(competition_ids))
    if unique_ids:
        existing = set(
            db.scalars(
                select(Competition.id).where(Competition.id.in_(unique_ids))
            )
        )
        missing = [cid for cid in unique_ids if cid not in existing]
        if missing:
            raise error(404, "NOT_FOUND", "赛事不存在")

    db.execute(
        delete(CompetitionSubscription).where(
            CompetitionSubscription.user_id == user.id
        )
    )
    db.add_all(
        [
            CompetitionSubscription(user_id=user.id, competition_id=cid)
            for cid in unique_ids
        ]
    )
    db.commit()
    return unique_ids
