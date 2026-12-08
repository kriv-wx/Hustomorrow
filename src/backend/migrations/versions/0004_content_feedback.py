"""mentors, clubs, feedback and admin logs

Revision ID: 0004_content_feedback
Revises: 0003_users_auth
Create Date: 2026-12-07
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0004_content_feedback"
down_revision: Union[str, Sequence[str], None] = "0003_users_auth"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "mentors",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column("name", sa.Text(), nullable=False),
        sa.Column("college", sa.Text(), nullable=False),
        sa.Column("research_direction", sa.Text(), nullable=True),
        sa.Column("profile_url", sa.Text(), nullable=False),
        sa.Column("source", sa.Text(), nullable=False),
        sa.Column("fetched_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("extraction_mode", sa.Text(), nullable=False),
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
            "char_length(btrim(name)) BETWEEN 1 AND 50",
            name="ck_mentors_name_length",
        ),
        sa.CheckConstraint(
            "research_direction IS NULL OR char_length(research_direction) <= 80",
            name="ck_mentors_research_direction_length",
        ),
        sa.UniqueConstraint("profile_url", name="uq_mentors_profile_url"),
    )
    op.create_index("ix_mentors_college", "mentors", ["college"])

    op.create_table(
        "clubs",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column("slug", sa.Text(), nullable=False),
        sa.Column("name", sa.Text(), nullable=False),
        sa.Column("category", sa.Text(), nullable=False),
        sa.Column("college", sa.Text(), nullable=False),
        sa.Column("summary", sa.Text(), nullable=False),
        sa.Column("description", sa.Text(), nullable=True),
        sa.Column("official_url", sa.Text(), nullable=False),
        sa.Column("logo_url", sa.Text(), nullable=True),
        sa.Column("status", sa.Text(), nullable=False, server_default=sa.text("'draft'")),
        sa.Column("sort_order", sa.Integer(), nullable=False, server_default=sa.text("0")),
        sa.Column("updated_by", sa.Text(), nullable=True),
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
            "category IN ('学术科技', '文艺', '体育', '公益', '创新创业', '其他')",
            name="ck_clubs_category",
        ),
        sa.CheckConstraint(
            "status IN ('draft', 'published', 'hidden')",
            name="ck_clubs_status",
        ),
        sa.CheckConstraint("char_length(name) <= 50", name="ck_clubs_name_length"),
        sa.CheckConstraint("char_length(summary) <= 100", name="ck_clubs_summary_length"),
        sa.CheckConstraint(
            "description IS NULL OR char_length(description) <= 2000",
            name="ck_clubs_description_length",
        ),
        sa.CheckConstraint("official_url LIKE 'https://%'", name="ck_clubs_official_url"),
        sa.UniqueConstraint("slug", name="uq_clubs_slug"),
    )
    op.create_index("ix_clubs_public", "clubs", ["status", "sort_order", "id"])

    op.create_table(
        "competition_feedback",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "competition_id",
            sa.BigInteger(),
            sa.ForeignKey("competitions.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "user_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="RESTRICT"),
            nullable=False,
        ),
        sa.Column("reason", sa.Text(), nullable=False),
        sa.Column("detail", sa.Text(), nullable=True),
        sa.Column("status", sa.Text(), nullable=False, server_default=sa.text("'open'")),
        sa.Column("resolution", sa.Text(), nullable=True),
        sa.Column(
            "resolved_by",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="SET NULL"),
            nullable=True,
        ),
        sa.Column("resolved_at", sa.DateTime(timezone=True), nullable=True),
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
            "reason IN ('deadline_incorrect', 'info_incorrect', 'source_invalid', 'other')",
            name="ck_feedback_reason",
        ),
        sa.CheckConstraint(
            "status IN ('open', 'in_review', 'resolved', 'closed')",
            name="ck_feedback_status",
        ),
        sa.CheckConstraint(
            "detail IS NULL OR char_length(detail) <= 1000",
            name="ck_feedback_detail_length",
        ),
        sa.CheckConstraint(
            "resolution IS NULL OR char_length(resolution) <= 1000",
            name="ck_feedback_resolution_length",
        ),
    )
    op.create_index("ix_feedback_status_created", "competition_feedback", ["status", "created_at"])
    op.create_index("ix_feedback_competition", "competition_feedback", ["competition_id"])
    op.create_index("ix_feedback_user", "competition_feedback", ["user_id"])

    op.create_table(
        "admin_logs",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "admin_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="RESTRICT"),
            nullable=False,
        ),
        sa.Column("action", sa.Text(), nullable=False),
        sa.Column("target_type", sa.Text(), nullable=False),
        sa.Column("target_id", sa.BigInteger(), nullable=True),
        sa.Column("detail", sa.Text(), nullable=True),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
    )
    op.create_index("ix_admin_logs_admin", "admin_logs", ["admin_id", "created_at"])
    op.create_index("ix_admin_logs_target", "admin_logs", ["target_type", "target_id"])


def downgrade() -> None:
    op.drop_table("admin_logs")
    op.drop_table("competition_feedback")
    op.drop_index("ix_clubs_public", table_name="clubs")
    op.drop_table("clubs")
    op.drop_index("ix_mentors_college", table_name="mentors")
    op.drop_table("mentors")
