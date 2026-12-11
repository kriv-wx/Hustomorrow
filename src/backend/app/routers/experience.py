from typing import Literal

from fastapi import APIRouter, Depends, Query, Response
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, require_admin
from app.models import ExperiencePost, User
from app.schemas.common import Page
from app.schemas.community import (
    ExperienceCreate,
    ExperienceLikeOut,
    ExperienceOut,
    ExperienceReview,
    ExperienceUpdate,
)
from app.services.experience import (
    create_experience,
    delete_experience,
    experience_out,
    list_admin_experiences,
    list_experiences,
    list_my_experiences,
    review_experience,
    toggle_like,
    update_experience,
)


router = APIRouter(tags=["experience"])


@router.get("/experiences", response_model=Page[ExperienceOut])
def experiences(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    q: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Page[ExperienceOut]:
    return list_experiences(
        db,
        user,
        page=page,
        page_size=page_size,
        query=q,
    )


@router.post("/experiences", response_model=ExperienceOut, status_code=201)
def create_experience_post(
    body: ExperienceCreate,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ExperienceOut:
    return experience_out(db, create_experience(db, user, body), user)


@router.get("/experiences/mine", response_model=Page[ExperienceOut])
def my_experiences(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Page[ExperienceOut]:
    return list_my_experiences(
        db,
        user,
        page=page,
        page_size=page_size,
    )


@router.patch("/experiences/{post_id}", response_model=ExperienceOut)
def update_experience_post(
    post_id: int,
    body: ExperienceUpdate,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ExperienceOut:
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    post = db.get(ExperiencePost, post_id)
    if post is None:
        raise error(404, "NOT_FOUND", "经验分享不存在")
    try:
        post = update_experience(db, post, user, body)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只能编辑自己的经验分享") from None
    return experience_out(db, post, user)


@router.delete("/experiences/{post_id}", status_code=204, response_class=Response)
def delete_experience_post(
    post_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    post = db.get(ExperiencePost, post_id)
    if post is None:
        raise error(404, "NOT_FOUND", "经验分享不存在")
    try:
        delete_experience(db, post, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只能删除自己的经验分享") from None
    return Response(status_code=204)


@router.post("/experiences/{post_id}/like", response_model=ExperienceLikeOut)
def like_experience(
    post_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ExperienceLikeOut:
    post = db.get(ExperiencePost, post_id)
    if post is None:
        raise error(404, "NOT_FOUND", "经验分享不存在")
    try:
        return toggle_like(db, post, user)
    except ValueError:
        raise error(409, "NOT_PUBLISHED", "只有已发布的经验可以点赞") from None


@router.get("/admin/experiences", response_model=Page[ExperienceOut])
def admin_experiences(
    status: Literal["draft", "pending", "published", "rejected"] | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Page[ExperienceOut]:
    del admin
    return list_admin_experiences(
        db,
        status=status,
        page=page,
        page_size=page_size,
    )


@router.patch("/admin/experiences/{post_id}/review", response_model=ExperienceOut)
def admin_review_experience(
    post_id: int,
    body: ExperienceReview,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> ExperienceOut:
    post = db.get(ExperiencePost, post_id)
    if post is None:
        raise error(404, "NOT_FOUND", "经验分享不存在")
    try:
        post = review_experience(db, post, body.status, body.review_note)
    except ValueError:
        raise error(422, "INVALID_REVIEW_STATUS", "审核状态不合法") from None
    return experience_out(db, post, admin)
