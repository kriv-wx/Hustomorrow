from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.schemas.club import ClubOut
from app.schemas.common import Page
from app.services.club import list_clubs


router = APIRouter(prefix="/clubs", tags=["clubs"])


@router.get("", response_model=Page[ClubOut])
def clubs(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    category: str | None = None,
    college: str | None = None,
    q: str | None = None,
    db: Session = Depends(get_db),
) -> Page[ClubOut]:
    return list_clubs(
        db,
        page=page,
        page_size=page_size,
        category=category,
        college=college,
        q=q,
    )
