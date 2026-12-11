from fastapi import APIRouter, Depends
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user
from app.models import User
from app.schemas.auth import SubscriptionsPayload, UserOut, UserUpdate
from app.schemas.follow import FollowOut, FollowPayload
from app.services.follow import get_follow_state, replace_follows
from app.services.college import college_name_is_active
from app.services.subscription import get_subscribed_ids, replace_subscriptions


router = APIRouter(prefix="/users", tags=["users"])


@router.get("/me", response_model=UserOut)
def get_me(user: User = Depends(get_current_user)) -> UserOut:
    return UserOut.model_validate(user)


@router.patch("/me", response_model=UserOut)
def update_me(
    body: UserUpdate,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> UserOut:
    fields = body.model_fields_set
    if "nickname" in fields:
        user.nickname = body.nickname
    if "student_id" in fields:
        user.student_id = body.student_id
    if "college" in fields:
        if body.college is not None and not college_name_is_active(db, body.college):
            raise error(422, "INVALID_COLLEGE", "学院不在可选项中")
        user.college = body.college
    if "avatar_data" in fields:
        user.avatar_data = body.avatar_data
    if "name_card_style" in fields and body.name_card_style is not None:
        if body.name_card_style not in {
            "solid",
            "golden_orbit",
            "sunburst",
            "ginkgo_wave",
            "hexagonal_vault",
        }:
            raise error(422, "INVALID_NAME_CARD_STYLE", "名片样式不合法")
        user.name_card_style = body.name_card_style
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise error(409, "CONFLICT", "学号或邮箱已被使用") from None
    db.refresh(user)
    return UserOut.model_validate(user)


@router.get("/me/subscriptions", response_model=SubscriptionsPayload)
def get_subscriptions(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> SubscriptionsPayload:
    return SubscriptionsPayload(competition_ids=get_subscribed_ids(db, user))


@router.put("/me/subscriptions", response_model=SubscriptionsPayload)
def put_subscriptions(
    body: SubscriptionsPayload,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> SubscriptionsPayload:
    return SubscriptionsPayload(
        competition_ids=replace_subscriptions(db, user, body.competition_ids)
    )


@router.get("/me/follows", response_model=FollowOut)
def get_follows(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> FollowOut:
    return FollowOut.model_validate(get_follow_state(db, user))


@router.put("/me/follows", response_model=FollowOut)
def put_follows(
    body: FollowPayload,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> FollowOut:
    return FollowOut.model_validate(
        replace_follows(db, user, body.club_ids, body.mentor_ids)
    )
