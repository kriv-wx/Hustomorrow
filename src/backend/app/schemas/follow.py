from pydantic import BaseModel, Field

from app.schemas.club import ClubOut
from app.schemas.mentor import MentorOut


class FollowPayload(BaseModel):
    club_ids: list[int] = Field(default_factory=list)
    mentor_ids: list[int] = Field(default_factory=list)


class FollowOut(FollowPayload):
    clubs: list[ClubOut] = Field(default_factory=list)
    mentors: list[MentorOut] = Field(default_factory=list)
