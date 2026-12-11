"""switch the default name card to solid and add hexagonal vault

Revision ID: 0022_name_cards
Revises: 0021_user_name_card_style
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0022_name_cards"
down_revision: Union[str, Sequence[str], None] = "0021_user_name_card_style"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        "UPDATE users SET name_card_style = 'solid' "
        "WHERE name_card_style = 'dot_ripple'"
    )
    op.alter_column(
        "users",
        "name_card_style",
        existing_type=sa.Text(),
        existing_nullable=False,
        server_default="solid",
    )


def downgrade() -> None:
    op.execute(
        "UPDATE users SET name_card_style = 'dot_ripple' "
        "WHERE name_card_style IN ('solid', 'hexagonal_vault')"
    )
    op.alter_column(
        "users",
        "name_card_style",
        existing_type=sa.Text(),
        existing_nullable=False,
        server_default="dot_ripple",
    )
