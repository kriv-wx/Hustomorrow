from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field, field_serializer

from app.schemas.common import to_beijing
from app.schemas.team import TeamUserOut


class ExperienceCreate(BaseModel):
    title: str = Field(min_length=2, max_length=100)
    content: str = Field(min_length=10, max_length=5000)
    tags: list[str] = Field(default_factory=list, max_length=8)
    save_as_draft: bool = False


class ExperienceUpdate(BaseModel):
    title: str | None = Field(default=None, min_length=2, max_length=100)
    content: str | None = Field(default=None, min_length=10, max_length=5000)
    tags: list[str] | None = Field(default=None, max_length=8)
    save_as_draft: bool | None = None


class ExperienceReview(BaseModel):
    status: str
    review_note: str | None = Field(default=None, max_length=500)


class ExperienceOut(BaseModel):
    id: int
    title: str
    content: str
    tags: list[str]
    author: TeamUserOut
    status: str
    review_note: str | None = None
    like_count: int
    liked: bool
    is_owner: bool
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime) -> str:
        return to_beijing(value) or ""


class ExperienceLikeOut(BaseModel):
    liked: bool
    like_count: int


class AnnouncementCreate(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    content: str = Field(min_length=2, max_length=8000)
    published: bool = True


class AnnouncementUpdate(BaseModel):
    title: str | None = Field(default=None, min_length=2, max_length=120)
    content: str | None = Field(default=None, min_length=2, max_length=8000)
    published: bool | None = None


class AnnouncementOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    title: str
    content: str
    published: bool
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime) -> str:
        return to_beijing(value) or ""
