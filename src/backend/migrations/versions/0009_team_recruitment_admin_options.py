"""team recruitment, college options, and admin monitoring

Revision ID: 0009_team_admin
Revises: 0008_user_follows
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0009_team_admin"
down_revision: Union[str, Sequence[str], None] = "0008_user_follows"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


DEFAULT_COLLEGES = [
    "计算机科学与技术学院",
    "机械科学与工程学院",
    "光电与集成学院",
    "电气自动化学院",
    "人工智能与自动化学院",
    "能源与动力学院",
    "同济医学院",
    "生命科学与技术学院",
    "其他",
]


def upgrade() -> None:
    college_options = op.create_table(
        "college_options",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column("name", sa.Text(), nullable=False),
        sa.Column("sort_order", sa.BigInteger(), nullable=False, server_default="0"),
        sa.Column("active", sa.Boolean(), nullable=False, server_default=sa.true()),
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
    )
    op.execute(
        "CREATE UNIQUE INDEX ux_college_options_name_lower "
        "ON college_options (lower(name))"
    )
    op.bulk_insert(
        college_options,
        [
            {"name": name, "sort_order": index * 10, "active": True}
            for index, name in enumerate(DEFAULT_COLLEGES)
        ],
    )

    op.create_table(
        "team_recruitments",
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
        sa.Column("contact_type", sa.Text(), nullable=False, server_default="qq"),
        sa.Column("contact_value", sa.Text(), nullable=False),
        sa.Column("team_size", sa.BigInteger(), nullable=False),
        sa.Column("self_intro", sa.Text(), nullable=False),
        sa.Column(
            "missing_roles",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
        sa.Column("commitment_hours", sa.BigInteger(), nullable=True),
        sa.Column("collaboration_mode", sa.Text(), nullable=True),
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
            "team_size BETWEEN 2 AND 20",
            name="ck_team_recruitments_size",
        ),
        sa.CheckConstraint(
            "commitment_hours IS NULL OR commitment_hours BETWEEN 2 AND 30",
            name="ck_team_recruitments_commitment_hours",
        ),
        sa.CheckConstraint(
            "status IN ('open', 'full', 'closed')",
            name="ck_team_recruitments_status",
        ),
    )
    op.create_index(
        "ix_team_recruitments_competition_status",
        "team_recruitments",
        ["competition_id", "status"],
    )
    op.create_index(
        "ix_team_recruitments_owner",
        "team_recruitments",
        ["owner_id", "created_at"],
    )

    op.create_table(
        "team_responses",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "recruitment_id",
            sa.BigInteger(),
            sa.ForeignKey("team_recruitments.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "applicant_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("personal_info", sa.Text(), nullable=False),
        sa.Column("contact_type", sa.Text(), nullable=False, server_default="qq"),
        sa.Column("contact_value", sa.Text(), nullable=False),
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
            name="ck_team_responses_status",
        ),
        sa.UniqueConstraint(
            "recruitment_id",
            "applicant_id",
            name="uq_team_responses_recruitment_applicant",
        ),
    )
    op.create_index(
        "ix_team_responses_recruitment_status",
        "team_responses",
        ["recruitment_id", "status"],
    )
    op.create_index(
        "ix_team_responses_applicant",
        "team_responses",
        ["applicant_id", "created_at"],
    )


def downgrade() -> None:
    op.drop_index("ix_team_responses_applicant", table_name="team_responses")
    op.drop_index("ix_team_responses_recruitment_status", table_name="team_responses")
    op.drop_table("team_responses")
    op.drop_index("ix_team_recruitments_owner", table_name="team_recruitments")
    op.drop_index(
        "ix_team_recruitments_competition_status",
        table_name="team_recruitments",
    )
    op.drop_table("team_recruitments")
    op.drop_index("ux_college_options_name_lower", table_name="college_options")
    op.drop_table("college_options")
