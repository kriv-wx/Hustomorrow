from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.deps import error
from app.models import Club, Mentor, User, UserFollow


def _unique(ids: list[int]) -> list[int]:
    return list(dict.fromkeys(ids))


def get_follow_state(db: Session, user: User) -> dict:
    rows = list(
        db.scalars(
            select(UserFollow)
            .where(UserFollow.user_id == user.id)
            .order_by(UserFollow.created_at.desc(), UserFollow.id.desc())
        )
    )
    club_ids = [row.target_id for row in rows if row.target_type == "club"]
    mentor_ids = [row.target_id for row in rows if row.target_type == "mentor"]

    club_map = {}
    if club_ids:
        club_map = {
            item.id: item
            for item in db.scalars(
                select(Club).where(
                    Club.id.in_(club_ids),
                    Club.status == "published",
                )
            )
        }
    mentor_map = {}
    if mentor_ids:
        mentor_map = {
            item.id: item
            for item in db.scalars(select(Mentor).where(Mentor.id.in_(mentor_ids)))
        }

    clubs = [club_map[item_id] for item_id in club_ids if item_id in club_map]
    mentors = [mentor_map[item_id] for item_id in mentor_ids if item_id in mentor_map]
    return {
        "club_ids": [item.id for item in clubs],
        "mentor_ids": [item.id for item in mentors],
        "clubs": clubs,
        "mentors": mentors,
    }


def replace_follows(
    db: Session,
    user: User,
    club_ids: list[int],
    mentor_ids: list[int],
) -> dict:
    normalized_clubs = _unique(club_ids)
    normalized_mentors = _unique(mentor_ids)

    if normalized_clubs:
        existing_clubs = set(
            db.scalars(
                select(Club.id).where(
                    Club.id.in_(normalized_clubs),
                    Club.status == "published",
                )
            )
        )
        if any(item_id not in existing_clubs for item_id in normalized_clubs):
            raise error(404, "NOT_FOUND", "关注的团队不存在或未发布")

    if normalized_mentors:
        existing_mentors = set(
            db.scalars(
                select(Mentor.id).where(Mentor.id.in_(normalized_mentors))
            )
        )
        if any(item_id not in existing_mentors for item_id in normalized_mentors):
            raise error(404, "NOT_FOUND", "关注的导师不存在")

    db.execute(delete(UserFollow).where(UserFollow.user_id == user.id))
    db.add_all(
        [
            *[
                UserFollow(user_id=user.id, target_type="club", target_id=item_id)
                for item_id in normalized_clubs
            ],
            *[
                UserFollow(user_id=user.id, target_type="mentor", target_id=item_id)
                for item_id in normalized_mentors
            ],
        ]
    )
    db.commit()
    return get_follow_state(db, user)
