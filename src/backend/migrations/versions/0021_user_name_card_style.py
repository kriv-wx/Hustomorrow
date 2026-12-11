"""add selected name card style to users

Revision ID: 0021_user_name_card_style
Revises: 0020_resume_contacts
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0021_user_name_card_style"
down_revision: Union[str, Sequence[str], None] = "0020_resume_contacts"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "users",
        sa.Column(
            "name_card_style",
            sa.Text(),
            nullable=False,
            server_default="dot_ripple",
        ),
    )


def downgrade() -> None:
    op.drop_column("users", "name_card_style")
