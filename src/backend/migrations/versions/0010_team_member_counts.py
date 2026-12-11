"""split team headcount into existing members and expected recruits

Revision ID: 0010_team_counts
Revises: 0009_team_admin
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0010_team_counts"
down_revision: Union[str, Sequence[str], None] = "0009_team_admin"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "team_recruitments",
        sa.Column("expected_recruits", sa.BigInteger(), nullable=True),
    )
    op.add_column(
        "team_recruitments",
        sa.Column("existing_members", sa.BigInteger(), nullable=True),
    )
    op.execute(
        "UPDATE team_recruitments SET existing_members = 1, "
        "expected_recruits = GREATEST(team_size - 1, 1)"
    )
    op.alter_column("team_recruitments", "expected_recruits", nullable=False)
    op.alter_column("team_recruitments", "existing_members", nullable=False)
    op.create_check_constraint(
        "ck_team_recruitments_expected",
        "team_recruitments",
        "expected_recruits BETWEEN 1 AND 20",
    )
    op.create_check_constraint(
        "ck_team_recruitments_existing",
        "team_recruitments",
        "existing_members BETWEEN 1 AND 20",
    )


def downgrade() -> None:
    op.drop_constraint(
        "ck_team_recruitments_existing",
        "team_recruitments",
        type_="check",
    )
    op.drop_constraint(
        "ck_team_recruitments_expected",
        "team_recruitments",
        type_="check",
    )
    op.drop_column("team_recruitments", "existing_members")
    op.drop_column("team_recruitments", "expected_recruits")
