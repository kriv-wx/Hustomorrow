from fastapi import APIRouter, Depends, Response
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, require_admin
from app.models import Announcement, User
from app.schemas.community import (
    AnnouncementCreate,
    AnnouncementOut,
    AnnouncementUpdate,
)
from app.services.announcement import create, list_all, list_published, update


router = APIRouter(tags=["announcements"])


@router.get("/announcements", response_model=list[AnnouncementOut])
def announcements(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> list[AnnouncementOut]:
    del user
    return [AnnouncementOut.model_validate(row) for row in list_published(db)]


@router.get("/admin/announcements", response_model=list[AnnouncementOut])
def admin_announcements(
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> list[AnnouncementOut]:
    del admin
    return [AnnouncementOut.model_validate(row) for row in list_all(db)]


@router.post("/admin/announcements", response_model=AnnouncementOut, status_code=201)
def admin_create_announcement(
    body: AnnouncementCreate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AnnouncementOut:
    del admin
    return AnnouncementOut.model_validate(create(db, body))


@router.patch("/admin/announcements/{announcement_id}", response_model=AnnouncementOut)
def admin_update_announcement(
    announcement_id: int,
    body: AnnouncementUpdate,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> AnnouncementOut:
    del admin
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    row = db.get(Announcement, announcement_id)
    if row is None:
        raise error(404, "NOT_FOUND", "公告不存在")
    return AnnouncementOut.model_validate(update(db, row, body))


@router.delete(
    "/admin/announcements/{announcement_id}",
    status_code=204,
    response_class=Response,
)
def admin_delete_announcement(
    announcement_id: int,
    admin: User = Depends(require_admin),
    db: Session = Depends(get_db),
) -> Response:
    del admin
    row = db.get(Announcement, announcement_id)
    if row is None:
        raise error(404, "NOT_FOUND", "公告不存在")
    db.delete(row)
    db.commit()
    return Response(status_code=204)
