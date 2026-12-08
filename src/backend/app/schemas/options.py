from pydantic import BaseModel

from app.constants import CLUB_CATEGORIES, COLLEGES, COMPETITION_CATEGORIES, FEEDBACK_REASONS


class OptionsResponse(BaseModel):
    colleges: list[str]
    competition_categories: list[str]
    club_categories: list[str]
    feedback_reasons: list[dict[str, str]]


def build_options() -> OptionsResponse:
    return OptionsResponse(
        colleges=COLLEGES,
        competition_categories=COMPETITION_CATEGORIES,
        club_categories=CLUB_CATEGORIES,
        feedback_reasons=[
            {"code": code, "label": label}
            for code, label in FEEDBACK_REASONS.items()
        ],
    )
