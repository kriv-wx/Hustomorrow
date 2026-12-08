"""core pipeline compatibility tables

Revision ID: 0002_core_pipeline_compat
Revises: f4867ce44f2e
Create Date: 2026-12-07
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0002_core_pipeline_compat"
down_revision: Union[str, Sequence[str], None] = "f4867ce44f2e"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    """Create the tables shared with src/backend/data_pipeline."""
    op.create_table(
        "competitions",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "event_type",
            sa.Text(),
            nullable=False,
            server_default=sa.text("'competition'"),
        ),
        sa.Column("title", sa.Text(), nullable=False),
        sa.Column("deadline", sa.DateTime(timezone=True), nullable=True),
        sa.Column("deadline_precision", sa.Text(), nullable=True),
        sa.Column("deadline_evidence", sa.Text(), nullable=True),
        sa.Column(
            "target_colleges",
            postgresql.ARRAY(sa.Text()),
            nullable=False,
        ),
        sa.Column("category", sa.Text(), nullable=False),
        sa.Column("tags", postgresql.ARRAY(sa.Text()), nullable=False),
        sa.Column("summary", sa.Text(), nullable=False),
        sa.Column("source_url", sa.Text(), nullable=False),
        sa.Column("source_title", sa.Text(), nullable=False),
        sa.Column("attachment_url", sa.Text(), nullable=True),
        sa.Column("url_hash", sa.Text(), nullable=False),
        sa.Column("content_hash", sa.Text(), nullable=False),
        sa.Column(
            "visibility_status",
            sa.Text(),
            nullable=False,
            server_default=sa.text("'published'"),
        ),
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
            "event_type IN ('competition', 'exam')",
            name="ck_competitions_event_type",
        ),
        sa.CheckConstraint(
            "deadline_precision IS NULL OR deadline_precision IN ('datetime', 'date')",
            name="ck_competitions_deadline_precision",
        ),
        sa.CheckConstraint(
            "visibility_status IN ('published', 'unpublished')",
            name="ck_competitions_visibility_status",
        ),
        sa.CheckConstraint(
            "extraction_mode IN ('model', 'fixture')",
            name="ck_competitions_extraction_mode",
        ),
        sa.CheckConstraint(
            "(deadline IS NULL) = (deadline_evidence IS NULL)",
            name="ck_competitions_deadline_evidence_pair",
        ),
        sa.CheckConstraint(
            "(deadline IS NULL) = (deadline_precision IS NULL)",
            name="ck_competitions_deadline_precision_pair",
        ),
        sa.UniqueConstraint("url_hash", name="uq_competitions_url_hash"),
    )

    op.create_index(
        "ix_competitions_public_deadline",
        "competitions",
        ["deadline"],
        postgresql_where=sa.text("visibility_status = 'published'"),
    )
    op.create_index(
        "ix_competitions_event_type",
        "competitions",
        ["event_type", "visibility_status"],
    )
    op.create_index("ix_competitions_category", "competitions", ["category"])
    op.create_index(
        "ix_competitions_target_colleges",
        "competitions",
        ["target_colleges"],
        postgresql_using="gin",
    )
    op.create_index(
        "ix_competitions_tags",
        "competitions",
        ["tags"],
        postgresql_using="gin",
    )
    op.create_index(
        "ix_competitions_created_at",
        "competitions",
        [sa.text("created_at DESC")],
    )

    op.create_table(
        "competition_crawl_state",
        sa.Column("source_id", sa.Text(), primary_key=True),
        sa.Column("rank_basis", sa.Text(), nullable=False),
        sa.Column("notice_rank", sa.BigInteger(), nullable=False),
        sa.Column("source_url", sa.Text(), nullable=False),
        sa.Column("fingerprint", sa.Text(), nullable=False),
    )


def downgrade() -> None:
    """Drop the tables shared with src/backend/data_pipeline."""
    op.drop_table("competition_crawl_state")
    for name in (
        "ix_competitions_created_at",
        "ix_competitions_tags",
        "ix_competitions_target_colleges",
        "ix_competitions_category",
        "ix_competitions_event_type",
        "ix_competitions_public_deadline",
    ):
        op.drop_index(name, table_name="competitions")
    op.drop_table("competitions")
