from datetime import datetime

from pydantic import BaseModel, Field, field_serializer

from app.schemas.common import ORMModel, to_beijing


class GuestLoginRequest(BaseModel):
    device_id: str | None = Field(default=None, min_length=8, max_length=128)


class RefreshRequest(BaseModel):
    refresh_token: str = Field(min_length=1)


class DevLoginRequest(BaseModel):
    email: str = Field(min_length=3, max_length=200)
    secret: str = Field(min_length=1)


class UserOut(ORMModel):
    id: int
    email: str | None = None
    nickname: str | None = None
    student_id: str | None = None
    college: str | None = None
    role: str
    status: str
    created_at: datetime
    updated_at: datetime
    last_login_at: datetime | None = None

    @field_serializer("created_at", "updated_at", "last_login_at")
    def serialize_datetime(self, value: datetime | None) -> str | None:
        return to_beijing(value)


class TokenResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"
    expires_in: int
    is_new_user: bool
    device_id: str | None = None
    user: UserOut


class UserUpdate(BaseModel):
    nickname: str | None = Field(default=None, max_length=50)
    student_id: str | None = Field(default=None, max_length=50)
    college: str | None = Field(default=None, max_length=100)


class SubscriptionsPayload(BaseModel):
    competition_ids: list[int] = Field(default_factory=list)
