from datetime import datetime
from typing import Literal

from pydantic import AwareDatetime, Field, field_serializer

from app.schemas.common import ORMModel, to_beijing


DeadlineStatus = Literal["upcoming", "expired", "unknown"]


class CompetitionOut(ORMModel):
    id: int
    event_type: str
    title: str
    deadline: datetime | None = None
    deadline_status: DeadlineStatus = "unknown"
    target_colleges: list[str] = Field(default_factory=list)
    category: str
    tags: list[str] = Field(default_factory=list)
    summary: str
    source_url: str
    source_title: str
    attachment_url: str | None = None
    created_at: datetime
    updated_at: datetime

    @field_serializer("deadline", "created_at", "updated_at")
    def serialize_datetime(self, value: datetime | None) -> str | None:
        return to_beijing(value)


class AdminCompetitionOut(CompetitionOut):
    deadline_precision: str | None = None
    deadline_evidence: str | None = None
    visibility_status: str
    extraction_mode: str
    manual_fields: list[str]


class AdminCompetitionUpdate(ORMModel):
    expected_updated_at: AwareDatetime | None = None
    event_type: Literal["competition", "exam"] | None = None
    title: str | None = Field(default=None, max_length=200)
    deadline: datetime | None = None
    deadline_precision: Literal["datetime", "date"] | None = None
    deadline_evidence: str | None = Field(default=None, max_length=400)
    target_colleges: list[str] | None = None
    category: str | None = Field(default=None, max_length=120)
    tags: list[str] | None = None
    summary: str | None = Field(default=None, max_length=100)
    attachment_url: str | None = Field(default=None, max_length=2000)
    visibility_status: Literal["published", "unpublished"] | None = None


class FeedbackCreate(ORMModel):
    reason: Literal["deadline_incorrect", "info_incorrect", "source_invalid", "other"]
    detail: str | None = Field(default=None, max_length=1000)


class FeedbackOut(ORMModel):
    id: int
    competition_id: int
    user_id: int
    reason: str
    detail: str | None = None
    status: str
    resolution: str | None = None
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime | None) -> str | None:
        return to_beijing(value)


class ReporterOut(ORMModel):
    id: int
    nickname: str | None = None


class AdminFeedbackOut(FeedbackOut):
    competition: CompetitionOut | None = None
    reporter: ReporterOut | None = None


class FeedbackUpdate(ORMModel):
    status: Literal["open", "in_review", "resolved", "closed"] | None = None
    resolution: str | None = Field(default=None, max_length=1000)
    expected_updated_at: AwareDatetime | None = None
    competition_patch: AdminCompetitionUpdate | None = None
