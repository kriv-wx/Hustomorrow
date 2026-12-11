from sqlalchemy import delete, func, or_, select
from sqlalchemy.orm import Session

from app.models import ExperienceLike, ExperiencePost, User
from app.schemas.common import Page
from app.schemas.community import ExperienceCreate, ExperienceLikeOut, ExperienceOut, ExperienceUpdate
from app.schemas.team import TeamUserOut


def _author_out(user: User) -> TeamUserOut:
    return TeamUserOut(
        id=user.id,
        nickname=user.nickname,
        college=user.college,
        student_id=None,
        avatar_data=user.avatar_data,
        name_card_style=user.name_card_style,
    )


def experience_out(
    db: Session,
    post: ExperiencePost,
    current_user: User,
) -> ExperienceOut:
    author = db.get(User, post.author_id)
    if author is None:
        raise RuntimeError("experience author missing")
    like_count = db.scalar(
        select(func.count())
        .select_from(ExperienceLike)
        .where(ExperienceLike.post_id == post.id)
    ) or 0
    liked = db.scalar(
        select(func.count())
        .select_from(ExperienceLike)
        .where(
            ExperienceLike.post_id == post.id,
            ExperienceLike.user_id == current_user.id,
        )
    ) == 1
    return ExperienceOut(
        id=post.id,
        title=post.title,
        content=post.content,
        tags=post.tags,
        author=_author_out(author),
        status=post.status,
        review_note=(
            post.review_note
            if current_user.id == post.author_id or current_user.role == "admin"
            else None
        ),
        like_count=like_count,
        liked=liked,
        is_owner=post.author_id == current_user.id,
        created_at=post.created_at,
        updated_at=post.updated_at,
    )


def list_experiences(
    db: Session,
    current_user: User,
    *,
    page: int,
    page_size: int,
    query: str | None,
) -> Page[ExperienceOut]:
    conditions = [ExperiencePost.status == "published"]
    if query:
        pattern = f"%{query.strip()}%"
        conditions.append(
            or_(
                ExperiencePost.title.ilike(pattern),
                ExperiencePost.content.ilike(pattern),
            )
        )
    total = db.scalar(
        select(func.count()).select_from(ExperiencePost).where(*conditions)
    ) or 0
    rows = db.scalars(
        select(ExperiencePost)
        .where(*conditions)
        .order_by(ExperiencePost.created_at.desc(), ExperiencePost.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[experience_out(db, row, current_user) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def list_my_experiences(
    db: Session,
    current_user: User,
    *,
    page: int,
    page_size: int,
) -> Page[ExperienceOut]:
    conditions = [ExperiencePost.author_id == current_user.id]
    total = db.scalar(
        select(func.count()).select_from(ExperiencePost).where(*conditions)
    ) or 0
    rows = db.scalars(
        select(ExperiencePost)
        .where(*conditions)
        .order_by(ExperiencePost.created_at.desc(), ExperiencePost.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[experience_out(db, row, current_user) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def create_experience(
    db: Session,
    author: User,
    body: ExperienceCreate,
) -> ExperiencePost:
    post = ExperiencePost(
        author_id=author.id,
        title=body.title.strip(),
        content=body.content.strip(),
        tags=list(dict.fromkeys(tag.strip() for tag in body.tags if tag.strip()))[:8],
        status="draft" if body.save_as_draft else "pending",
        review_note=None,
    )
    db.add(post)
    db.commit()
    db.refresh(post)
    return post


def update_experience(
    db: Session,
    post: ExperiencePost,
    author: User,
    body: ExperienceUpdate,
) -> ExperiencePost:
    if post.author_id != author.id:
        raise PermissionError("OWNER_REQUIRED")
    if body.title is not None:
        post.title = body.title.strip()
    if body.content is not None:
        post.content = body.content.strip()
    if body.tags is not None:
        post.tags = list(dict.fromkeys(tag.strip() for tag in body.tags if tag.strip()))[:8]
    if body.save_as_draft is True:
        post.status = "draft"
    elif body.save_as_draft is False:
        post.status = "pending"
        post.review_note = None
    db.commit()
    db.refresh(post)
    return post


def delete_experience(db: Session, post: ExperiencePost, author: User) -> None:
    if post.author_id != author.id:
        raise PermissionError("OWNER_REQUIRED")
    db.delete(post)
    db.commit()


def toggle_like(db: Session, post: ExperiencePost, user: User) -> ExperienceLikeOut:
    if post.status != "published":
        raise ValueError("NOT_PUBLISHED")
    existing = db.scalar(
        select(ExperienceLike).where(
            ExperienceLike.post_id == post.id,
            ExperienceLike.user_id == user.id,
        )
    )
    if existing is None:
        db.add(ExperienceLike(post_id=post.id, user_id=user.id))
        liked = True
    else:
        db.delete(existing)
        liked = False
    db.commit()
    count = db.scalar(
        select(func.count())
        .select_from(ExperienceLike)
        .where(ExperienceLike.post_id == post.id)
    ) or 0
    return ExperienceLikeOut(liked=liked, like_count=count)


def list_admin_experiences(
    db: Session,
    *,
    status: str | None,
    page: int,
    page_size: int,
) -> Page[ExperienceOut]:
    conditions = []
    if status:
        conditions.append(ExperiencePost.status == status)
    total = db.scalar(
        select(func.count()).select_from(ExperiencePost).where(*conditions)
    ) or 0
    rows = db.scalars(
        select(ExperiencePost)
        .where(*conditions)
        .order_by(ExperiencePost.created_at.desc(), ExperiencePost.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    admin = db.scalar(select(User).where(User.role == "admin").limit(1))
    if admin is None:
        raise RuntimeError("admin account missing")
    return Page(
        items=[experience_out(db, row, admin) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def review_experience(
    db: Session,
    post: ExperiencePost,
    status: str,
    review_note: str | None,
) -> ExperiencePost:
    if status not in {"published", "rejected"}:
        raise ValueError("INVALID_REVIEW_STATUS")
    post.status = status
    post.review_note = review_note.strip() if review_note else None
    db.commit()
    db.refresh(post)
    return post
