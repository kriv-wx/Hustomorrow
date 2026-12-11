from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models import Announcement
from app.schemas.community import AnnouncementCreate, AnnouncementUpdate


def list_published(db: Session) -> list[Announcement]:
    return list(
        db.scalars(
            select(Announcement)
            .where(Announcement.published.is_(True))
            .order_by(Announcement.created_at.desc(), Announcement.id.desc())
        ).all()
    )


def list_all(db: Session) -> list[Announcement]:
    return list(
        db.scalars(
            select(Announcement).order_by(
                Announcement.created_at.desc(), Announcement.id.desc()
            )
        ).all()
    )


def create(db: Session, body: AnnouncementCreate) -> Announcement:
    row = Announcement(
        title=body.title.strip(),
        content=body.content.strip(),
        published=body.published,
    )
    db.add(row)
    db.commit()
    db.refresh(row)
    return row


def update(db: Session, row: Announcement, body: AnnouncementUpdate) -> Announcement:
    fields = body.model_fields_set
    if "title" in fields and body.title is not None:
        row.title = body.title.strip()
    if "content" in fields and body.content is not None:
        row.content = body.content.strip()
    if "published" in fields and body.published is not None:
        row.published = body.published
    db.commit()
    db.refresh(row)
    return row
