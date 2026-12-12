from datetime import datetime

from pydantic import BaseModel, Field

from app.constants import CLUB_CATEGORIES, COMPETITION_CATEGORIES, FEEDBACK_REASONS
from app.schemas.common import ORMModel


class OptionsResponse(BaseModel):
    colleges: list[str]
    competition_categories: list[str]
    club_categories: list[str]
    club_colleges: list[str]
    feedback_reasons: list[dict[str, str]]


class CollegeOptionOut(ORMModel):
    id: int
    name: str
    sort_order: int
    active: bool
    created_at: datetime
    updated_at: datetime


class CollegeOptionCreate(BaseModel):
    name: str = Field(min_length=2, max_length=100)
    sort_order: int = Field(default=0, ge=-10_000, le=10_000)
    active: bool = True


class CollegeOptionUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=2, max_length=100)
    sort_order: int | None = Field(default=None, ge=-10_000, le=10_000)
    active: bool | None = None


def build_options(colleges: list[str]) -> OptionsResponse:
    return OptionsResponse(
        colleges=colleges,
        competition_categories=COMPETITION_CATEGORIES,
        club_categories=CLUB_CATEGORIES,
        club_colleges=list(dict.fromkeys(["校级组织", *colleges, "启明学院"])),
        feedback_reasons=[
            {"code": code, "label": label}
            for code, label in FEEDBACK_REASONS.items()
        ],
    )
