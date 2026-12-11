"""restore team name on recruitment posts

Revision ID: 0014_team_name
Revises: 0013_resumes
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0014_team_name"
down_revision: Union[str, Sequence[str], None] = "0013_resumes"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column("team_recruitments", sa.Column("team_name", sa.Text(), nullable=True))
    op.execute(
        "UPDATE team_recruitments SET team_name = "
        "LEFT(NULLIF(TRIM(self_intro), ''), 40)"
    )
    op.execute(
        "UPDATE team_recruitments SET team_name = '组队招募' WHERE team_name IS NULL"
    )
    op.alter_column("team_recruitments", "team_name", nullable=False)


def downgrade() -> None:
    op.drop_column("team_recruitments", "team_name")
