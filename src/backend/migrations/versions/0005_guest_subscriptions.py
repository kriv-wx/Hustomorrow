"""guest subscriptions and drop users.interests

Revision ID: 0005_guest_subscriptions
Revises: 0004_content_feedback
Create Date: 2026-12-08
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0005_guest_subscriptions"
down_revision: Union[str, Sequence[str], None] = "0004_content_feedback"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "competition_subscriptions",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "user_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "competition_id",
            sa.BigInteger(),
            sa.ForeignKey("competitions.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.UniqueConstraint(
            "user_id",
            "competition_id",
            name="uq_subscriptions_user_competition",
        ),
    )
    op.create_index("ix_subscriptions_user", "competition_subscriptions", ["user_id"])
    op.create_index(
        "ix_subscriptions_competition",
        "competition_subscriptions",
        ["competition_id"],
    )
    op.drop_column("users", "interests")


def downgrade() -> None:
    op.add_column(
        "users",
        sa.Column(
            "interests",
            sa.dialects.postgresql.ARRAY(sa.Text()),
            nullable=False,
            server_default=sa.text("'{}'::text[]"),
        ),
    )
    op.drop_index("ix_subscriptions_competition", table_name="competition_subscriptions")
    op.drop_index("ix_subscriptions_user", table_name="competition_subscriptions")
    op.drop_table("competition_subscriptions")
