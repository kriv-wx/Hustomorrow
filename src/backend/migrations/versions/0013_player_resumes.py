"""add player resumes and team invitations

Revision ID: 0013_player_resumes
Revises: 0012_team_sync
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0013_resumes"
down_revision: Union[str, Sequence[str], None] = "0012_team_sync"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "player_resumes",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "owner_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "competition_id",
            sa.BigInteger(),
            sa.ForeignKey("competitions.id", ondelete="RESTRICT"),
            nullable=False,
        ),
        sa.Column("personal_info", sa.Text(), nullable=False),
        sa.Column("contact_type", sa.Text(), nullable=False, server_default="qq"),
        sa.Column("contact_value", sa.Text(), nullable=False),
        sa.Column("self_intro", sa.Text(), nullable=False),
        sa.Column("available_time", sa.Text(), nullable=False),
        sa.Column(
            "skills",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
        sa.Column("status", sa.Text(), nullable=False, server_default="open"),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.CheckConstraint(
            "status IN ('open', 'closed')",
            name="ck_player_resumes_status",
        ),
    )
    op.create_index(
        "ix_player_resumes_competition_status",
        "player_resumes",
        ["competition_id", "status"],
    )
    op.create_index(
        "ix_player_resumes_owner",
        "player_resumes",
        ["owner_id", "created_at"],
    )

    op.create_table(
        "resume_invitations",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "resume_id",
            sa.BigInteger(),
            sa.ForeignKey("player_resumes.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "team_id",
            sa.BigInteger(),
            sa.ForeignKey("team_recruitments.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "inviter_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("role_key", sa.Text(), nullable=False),
        sa.Column("message", sa.Text(), nullable=True),
        sa.Column("status", sa.Text(), nullable=False, server_default="pending"),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.CheckConstraint(
            "status IN ('pending', 'accepted', 'rejected', 'withdrawn')",
            name="ck_resume_invitations_status",
        ),
        sa.UniqueConstraint(
            "resume_id",
            "team_id",
            name="uq_resume_invitations_resume_team",
        ),
    )
    op.create_index(
        "ix_resume_invitations_resume_status",
        "resume_invitations",
        ["resume_id", "status"],
    )
    op.create_index(
        "ix_resume_invitations_team_status",
        "resume_invitations",
        ["team_id", "status"],
    )


def downgrade() -> None:
    op.drop_index(
        "ix_resume_invitations_team_status",
        table_name="resume_invitations",
    )
    op.drop_index(
        "ix_resume_invitations_resume_status",
        table_name="resume_invitations",
    )
    op.drop_table("resume_invitations")
    op.drop_index("ix_player_resumes_owner", table_name="player_resumes")
    op.drop_index(
        "ix_player_resumes_competition_status",
        table_name="player_resumes",
    )
    op.drop_table("player_resumes")
