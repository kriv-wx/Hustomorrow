from datetime import date, datetime
from typing import Literal

from pydantic import BaseModel, Field, field_serializer, model_validator

from app.schemas.common import to_beijing


ContactType = Literal["qq", "wechat", "other"]
RecruitmentStatus = Literal["draft", "open", "full", "closed"]
ResponseStatus = Literal["pending", "accepted", "rejected", "withdrawn"]


class TeamContact(BaseModel):
    type: ContactType = "qq"
    value: str = Field(min_length=2, max_length=100)


class TeamCreate(BaseModel):
    competition_id: int
    name: str = Field(min_length=1, max_length=50)
    declaration: str = Field(default="", max_length=1000)
    contacts: list[TeamContact] = Field(default_factory=list, max_length=8)


class TeamUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=1, max_length=50)
    declaration: str | None = Field(default=None, max_length=1000)
    contacts: list[TeamContact] | None = Field(default=None, max_length=8)
    competition_end_date: date | None = None
    clear_competition_end_date: bool = False


class TeamRecruitmentCreate(BaseModel):
    competition_id: int
    team_id: int | None = None
    team_name: str = Field(min_length=1, max_length=50)
    contact_type: ContactType = "qq"
    contact_value: str = Field(min_length=2, max_length=100)
    contacts: list[TeamContact] | None = Field(default=None, min_length=1, max_length=8)
    team_size: int | None = Field(default=None, ge=2, le=20)
    expected_recruits: int | None = Field(default=None, ge=1, le=20)
    existing_members: int = Field(default=1, ge=1, le=20)
    recruitment_deadline: datetime
    self_intro: str = Field(min_length=2, max_length=1000)
    roles: list["TeamRoleInput"] | None = Field(default=None, min_length=1, max_length=12)
    missing_roles: list[str] = Field(default_factory=list, max_length=12)
    commitment_hours: int | None = Field(default=None, ge=2, le=30)
    collaboration_mode: str | None = Field(default=None, max_length=50)
    save_as_draft: bool = False

    @model_validator(mode="before")
    @classmethod
    def normalize_headcount(cls, value):
        if not isinstance(value, dict):
            return value
        payload = dict(value)
        raw_roles = payload.get("roles")
        if not raw_roles and payload.get("missing_roles"):
            raw_roles = [
                {"name": name, "required_count": 1}
                for name in payload["missing_roles"]
            ]
            payload["roles"] = raw_roles
        if raw_roles:
            expected = sum(int(item.get("required_count", 1)) for item in raw_roles)
            payload["expected_recruits"] = expected
            payload["missing_roles"] = [
                str(item.get("name", "")).strip()
                for item in raw_roles
                if str(item.get("name", "")).strip()
            ]
        expected = payload.get("expected_recruits")
        existing = payload.get("existing_members", 1)
        if expected is None:
            total = payload.get("team_size")
            if total is None:
                raise ValueError("expected_recruits is required")
            expected = max(1, int(total) - int(existing))
            payload["expected_recruits"] = expected
        if int(expected) + int(existing) > 20:
            raise ValueError("total team size cannot exceed 20")
        payload["team_size"] = int(expected) + int(existing)
        return payload


class TeamRecruitmentUpdate(BaseModel):
    competition_id: int | None = None
    team_name: str | None = Field(default=None, min_length=1, max_length=50)
    contact_type: ContactType | None = None
    contact_value: str | None = Field(default=None, min_length=2, max_length=100)
    contacts: list[TeamContact] | None = Field(default=None, min_length=1, max_length=8)
    team_size: int | None = Field(default=None, ge=2, le=20)
    expected_recruits: int | None = Field(default=None, ge=1, le=20)
    existing_members: int | None = Field(default=None, ge=1, le=20)
    recruitment_deadline: datetime | None = None
    self_intro: str | None = Field(default=None, min_length=2, max_length=1000)
    roles: list["TeamRoleInput"] | None = Field(default=None, min_length=1, max_length=12)
    missing_roles: list[str] | None = Field(default=None, max_length=12)
    commitment_hours: int | None = Field(default=None, ge=2, le=30)
    collaboration_mode: str | None = Field(default=None, max_length=50)
    save_as_draft: bool | None = None


class TeamApplicationResume(BaseModel):
    personal_info: str = Field(min_length=2, max_length=1000)
    contact_type: ContactType = "qq"
    contact_value: str = Field(min_length=2, max_length=100)
    contacts: list[TeamContact] = Field(default_factory=list, max_length=8)
    self_intro: str = Field(min_length=2, max_length=1000)
    available_time: str = Field(min_length=1, max_length=200)
    skills: list[str] = Field(default_factory=list, max_length=20)


class TeamResponseCreate(BaseModel):
    role_key: str = Field(min_length=1, max_length=80)
    resume_id: int | None = Field(default=None, ge=1)
    resume: TeamApplicationResume | None = None
    publish_resume: bool = False

    @model_validator(mode="after")
    def validate_resume_choice(self):
        if (self.resume_id is None) == (self.resume is None):
            raise ValueError("resume_id 与 resume 必须且只能提供一个")
        return self


class TeamUserOut(BaseModel):
    id: int
    nickname: str | None = None
    college: str | None = None
    student_id: str | None = None
    avatar_data: str | None = None
    name_card_style: str = "solid"


class TeamMemberOut(TeamUserOut):
    role_key: str | None = None
    role_name: str = "成员"
    is_leader: bool = False


class TeamOut(BaseModel):
    id: int
    competition_id: int
    competition_title: str
    competition_deadline: datetime | None = None
    competition_end_date: date | None = None
    name: str
    owner: TeamUserOut
    declaration: str
    contacts: list[TeamContact] = Field(default_factory=list)
    members: list[TeamMemberOut] = Field(default_factory=list)
    recruitment_id: int | None = None
    recruitment_status: RecruitmentStatus | None = None
    my_role_name: str | None = None
    is_owner: bool = False
    created_at: datetime
    updated_at: datetime

    @field_serializer("competition_deadline", "created_at", "updated_at")
    def serialize_datetime(self, value: datetime | None) -> str:
        return to_beijing(value) or ""


class TeamRoleInput(BaseModel):
    key: str | None = Field(default=None, max_length=80)
    name: str = Field(min_length=1, max_length=30)
    required_count: int = Field(ge=1, le=20)


class TeamRoleOut(BaseModel):
    key: str
    name: str
    required_count: int
    accepted_count: int
    is_full: bool


class TeamRecruitmentOut(BaseModel):
    id: int
    team_id: int
    competition_id: int
    competition_title: str
    competition_category: str
    team_name: str
    owner: TeamUserOut
    contact_type: ContactType
    contact_value: str
    contacts: list[TeamContact] = Field(default_factory=list)
    team_size: int
    expected_recruits: int
    existing_members: int
    recruitment_deadline: datetime
    competition_deadline: datetime | None = None
    members: list[TeamMemberOut] = Field(default_factory=list)
    accepted_count: int
    occupied_count: int
    pending_count: int
    is_full: bool
    is_expired: bool
    status: RecruitmentStatus
    self_intro: str
    roles: list[TeamRoleOut]
    missing_roles: list[str]
    commitment_hours: int | None
    collaboration_mode: str | None
    is_owner: bool
    my_response_id: int | None = None
    my_response_status: ResponseStatus | None = None
    my_response_role_key: str | None = None
    my_response_role_name: str | None = None
    my_response_resume: TeamApplicationResume | None = None
    my_response_resume_status: Literal["draft", "open", "closed"] | None = None
    created_at: datetime
    updated_at: datetime

    @field_serializer("recruitment_deadline", "competition_deadline", "created_at", "updated_at")
    def serialize_datetime(self, value: datetime | None) -> str:
        return to_beijing(value) or ""


class TeamResponseOut(BaseModel):
    id: int
    recruitment_id: int
    applicant: TeamUserOut
    role_key: str | None = None
    role_name: str | None = None
    resume_id: int | None = None
    resume: TeamApplicationResume | None = None
    personal_info: str
    contact_type: ContactType
    contact_value: str
    status: ResponseStatus
    created_at: datetime
    updated_at: datetime

    @field_serializer("created_at", "updated_at")
    def serialize_datetime(self, value: datetime) -> str:
        return to_beijing(value) or ""


class TeamResponseList(BaseModel):
    items: list[TeamResponseOut]
    total: int


class IncomingTeamApplicationOut(TeamResponseOut):
    team_name: str
    competition_title: str


class IncomingTeamApplicationList(BaseModel):
    items: list[IncomingTeamApplicationOut]
    total: int
