from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.schemas.options import OptionsResponse, build_options
from app.services.college import active_college_names


router = APIRouter(prefix="/options", tags=["options"])


@router.get("", response_model=OptionsResponse)
def options(db: Session = Depends(get_db)) -> OptionsResponse:
    return build_options(active_college_names(db))
