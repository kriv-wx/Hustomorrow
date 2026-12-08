from pydantic import BaseModel, Field

from app.schemas.common import ORMModel


class ClubOut(ORMModel):
    id: int
    slug: str
    name: str
    category: str
    college: str
    summary: str
    description: str | None = None
    official_url: str
    logo_url: str | None = None
    sort_order: int


class AdminClubOut(ClubOut):
    status: str


class AdminClubCreate(BaseModel):
    slug: str = Field(min_length=1, max_length=80)
    name: str = Field(min_length=1, max_length=50)
    category: str
    college: str = Field(min_length=1, max_length=100)
    summary: str = Field(min_length=1, max_length=100)
    description: str | None = Field(default=None, max_length=2000)
    official_url: str = Field(min_length=1, max_length=2000)
    logo_url: str | None = Field(default=None, max_length=2000)
    status: str = "draft"
    sort_order: int = 0


class AdminClubUpdate(BaseModel):
    name: str | None = Field(default=None, max_length=50)
    category: str | None = None
    college: str | None = Field(default=None, max_length=100)
    summary: str | None = Field(default=None, max_length=100)
    description: str | None = Field(default=None, max_length=2000)
    official_url: str | None = Field(default=None, max_length=2000)
    logo_url: str | None = Field(default=None, max_length=2000)
    status: str | None = None
    sort_order: int | None = None
