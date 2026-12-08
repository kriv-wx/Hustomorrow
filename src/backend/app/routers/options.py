from fastapi import APIRouter

from app.schemas.options import OptionsResponse, build_options


router = APIRouter(prefix="/options", tags=["options"])


@router.get("", response_model=OptionsResponse)
def options() -> OptionsResponse:
    return build_options()
