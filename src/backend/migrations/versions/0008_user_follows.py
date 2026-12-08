"""add user follows for teams and mentors

Revision ID: 0008_user_follows
Revises: 0007_deadline_review
Create Date: 2026-12-09
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0008_user_follows"
down_revision: Union[str, Sequence[str], None] = "0007_deadline_review"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "user_follows",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "user_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("target_type", sa.Text(), nullable=False),
        sa.Column("target_id", sa.BigInteger(), nullable=False),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.CheckConstraint(
            "target_type IN ('club', 'mentor')",
            name="ck_user_follows_target_type",
        ),
        sa.UniqueConstraint(
            "user_id",
            "target_type",
            "target_id",
            name="uq_user_follows_target",
        ),
    )
    op.create_index(
        "ix_user_follows_user",
        "user_follows",
        ["user_id", "target_type"],
    )


def downgrade() -> None:
    op.drop_index("ix_user_follows_user", table_name="user_follows")
    op.drop_table("user_follows")
