from datetime import date, datetime

from sqlalchemy import (
    BigInteger,
    CheckConstraint,
    Date,
    DateTime,
    ForeignKey,
    Identity,
    Index,
    Text,
    UniqueConstraint,
    func,
    text,
)
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class Team(Base):
    __tablename__ = "teams"
    __table_args__ = (
        Index("ix_teams_owner", "owner_id", "created_at"),
        Index("ix_teams_competition", "competition_id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    owner_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    competition_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("competitions.id", ondelete="RESTRICT"), nullable=False
    )
    name: Mapped[str] = mapped_column(Text, nullable=False)
    declaration: Mapped[str] = mapped_column(Text, nullable=False, server_default="")
    competition_end_date: Mapped[date | None] = mapped_column(Date, nullable=True)
    contacts: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, nullable=False, server_default=text("'[]'::jsonb")
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
        onupdate=func.now(),
    )


class TeamMembership(Base):
    __tablename__ = "team_memberships"
    __table_args__ = (
        UniqueConstraint("team_id", "user_id", name="uq_team_memberships_team_user"),
        Index("ix_team_memberships_team_role", "team_id", "role_key"),
        Index("ix_team_memberships_user", "user_id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    team_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("teams.id", ondelete="CASCADE"), nullable=False
    )
    recruitment_id: Mapped[int | None] = mapped_column(
        BigInteger,
        ForeignKey("team_recruitments.id", ondelete="SET NULL"),
        nullable=True,
    )
    user_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    role_key: Mapped[str | None] = mapped_column(Text, nullable=True)
    role_name: Mapped[str] = mapped_column(Text, nullable=False, server_default="成员")
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )


class TeamRecruitment(Base):
    __tablename__ = "team_recruitments"
    __table_args__ = (
        CheckConstraint("team_size BETWEEN 2 AND 20", name="ck_team_recruitments_size"),
        CheckConstraint(
            "expected_recruits BETWEEN 1 AND 20",
            name="ck_team_recruitments_expected",
        ),
        CheckConstraint(
            "existing_members BETWEEN 1 AND 20",
            name="ck_team_recruitments_existing",
        ),
        CheckConstraint(
            "commitment_hours IS NULL OR commitment_hours BETWEEN 2 AND 30",
            name="ck_team_recruitments_commitment_hours",
        ),
        CheckConstraint(
            "status IN ('draft', 'open', 'full', 'closed')",
            name="ck_team_recruitments_status",
        ),
        UniqueConstraint("team_id", name="uq_team_recruitments_team"),
        Index("ix_team_recruitments_competition_status", "competition_id", "status"),
        Index("ix_team_recruitments_owner", "owner_id", "created_at"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    owner_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    competition_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("competitions.id", ondelete="RESTRICT"), nullable=False
    )
    team_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("teams.id", ondelete="CASCADE"), nullable=False
    )
    team_name: Mapped[str] = mapped_column(Text, nullable=False)
    contact_type: Mapped[str] = mapped_column(Text, nullable=False, server_default="qq")
    contact_value: Mapped[str] = mapped_column(Text, nullable=False)
    contacts: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, nullable=False, server_default=text("'[]'::jsonb")
    )
    team_size: Mapped[int] = mapped_column(BigInteger, nullable=False)
    expected_recruits: Mapped[int] = mapped_column(BigInteger, nullable=False)
    existing_members: Mapped[int] = mapped_column(BigInteger, nullable=False)
    self_intro: Mapped[str] = mapped_column(Text, nullable=False)
    missing_roles: Mapped[list[str]] = mapped_column(
        JSONB, nullable=False, server_default=text("'[]'::jsonb")
    )
    roles: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, nullable=False, server_default=text("'[]'::jsonb")
    )
    recruitment_deadline: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False
    )
    commitment_hours: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    collaboration_mode: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(Text, nullable=False, server_default="open")
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
        onupdate=func.now(),
    )


class TeamResponse(Base):
    __tablename__ = "team_responses"
    __table_args__ = (
        CheckConstraint(
            "status IN ('pending', 'accepted', 'rejected', 'withdrawn')",
            name="ck_team_responses_status",
        ),
        UniqueConstraint(
            "recruitment_id",
            "applicant_id",
            name="uq_team_responses_recruitment_applicant",
        ),
        Index("ix_team_responses_recruitment_status", "recruitment_id", "status"),
        Index("ix_team_responses_applicant", "applicant_id", "created_at"),
        Index("ix_team_responses_resume", "resume_id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    recruitment_id: Mapped[int] = mapped_column(
        BigInteger,
        ForeignKey("team_recruitments.id", ondelete="CASCADE"),
        nullable=False,
    )
    applicant_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    resume_id: Mapped[int | None] = mapped_column(
        BigInteger,
        ForeignKey("player_resumes.id", ondelete="SET NULL"),
        nullable=True,
    )
    resume_snapshot: Mapped[dict[str, object]] = mapped_column(
        JSONB, nullable=False, server_default=text("'{}'::jsonb")
    )
    personal_info: Mapped[str] = mapped_column(Text, nullable=False)
    contact_type: Mapped[str] = mapped_column(Text, nullable=False, server_default="qq")
    contact_value: Mapped[str] = mapped_column(Text, nullable=False)
    role_key: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(Text, nullable=False, server_default="pending")
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
        onupdate=func.now(),
    )
