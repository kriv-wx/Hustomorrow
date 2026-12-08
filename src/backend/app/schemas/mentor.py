from datetime import datetime

from pydantic import Field, field_serializer

from app.schemas.common import ORMModel, to_beijing


class MentorOut(ORMModel):
    id: int
    name: str
    college: str
    research_direction: str | None = None
    profile_url: str
    source: str
    fetched_at: datetime

    @field_serializer("fetched_at")
    def serialize_datetime(self, value: datetime | None) -> str | None:
        return to_beijing(value)
