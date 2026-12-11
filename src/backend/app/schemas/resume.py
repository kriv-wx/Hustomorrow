from datetime import datetime
from typing import Literal

from pydantic import BaseModel, Field, field_serializer

from app.schemas.common import to_beijing
from app.schemas.team import ContactType, TeamContact, TeamUserOut


ResumeStatus = Literal["draft", "open", "closed"]
InvitationStatus = Literal["pending", "accepted", "rejected", "withdrawn"]


class PlayerResumeCreate(BaseModel):
    competition_id: int
    personal_info: str = Field(min_length=2, max_length=1000)
    contact_type: ContactType = "qq"
    contact_value: str = Field(min_length=2, max_length=100)
    contacts: list[TeamContact] | None = Field(default=None, min_length=1, max_length=8)
    self_intro: str = Field(min_length=2, max_length=1000)
    available_time: str = Field(min_length=1, max_length=200)
    skills: list[str] = Field(default_factory=list, max_length=20)
    save_as_draft: bool = False


class PlayerResumeUpdate(BaseModel):
    competition_id: int | None = None
    personal_info: str | None = Field(default=None, min_length=2, max_length=1000)
    contact_type: ContactType | None = None
    contact_value: str | None = Field(default=None, min_length=2, max_length=100)
    contacts: list[TeamContact] | None = Field(default=None, min_length=1, max_length=8)
    self_intro: str | None = Field(default=None, min_length=2, max_length=1000)
    available_time: str | None = Field(default=None, min_length=1, max_length=200)
    skills: list[str] | None = Field(default=None, max_length=20)
    status: ResumeStatus | None = None
    save_as_draft: bool | None = None


class PlayerResumeOut(BaseModel):
    id: int
    competition_id: int
    competition_title: str
    competition_category: str
    owner: TeamUserOut
    personal_info: str
    contact_type: ContactType
    contact_value: str
    contacts: list[TeamContact] = Field(default_factory=list)
    self_intro: str
    available_time: str
    skills: list[str]
    status: ResumeStatus
    is_owner: bool
    sent_invitation_status: InvitationStatus | None = None
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime) -> str:
        return to_beijing(value) or ""


class ResumeInvitationCreate(BaseModel):
    team_id: int
    role_key: str = Field(min_length=1, max_length=80)
    message: str | None = Field(default=None, max_length=500)


class ResumeInvitationOut(BaseModel):
    id: int
    resume_id: int
    team_id: int
    competition_id: int
    competition_title: str
    role_key: str
    role_name: str
    inviter: TeamUserOut
    message: str | None = None
    status: InvitationStatus
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime) -> str:
        return to_beijing(value) or ""


class ResumeInvitationList(BaseModel):
    items: list[ResumeInvitationOut]
    total: int
