"""attach player resumes to team applications

Revision ID: 0015_team_response_resume
Revises: 0014_team_name
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0015_team_response_resume"
down_revision: Union[str, Sequence[str], None] = "0014_team_name"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "team_responses",
        sa.Column("resume_id", sa.BigInteger(), nullable=True),
    )
    op.add_column(
        "team_responses",
        sa.Column(
            "resume_snapshot",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'{}'::jsonb"),
        ),
    )
    op.create_foreign_key(
        "fk_team_responses_resume_id",
        "team_responses",
        "player_resumes",
        ["resume_id"],
        ["id"],
        ondelete="SET NULL",
    )
    op.create_index(
        "ix_team_responses_resume",
        "team_responses",
        ["resume_id"],
    )


def downgrade() -> None:
    op.drop_index("ix_team_responses_resume", table_name="team_responses")
    op.drop_constraint(
        "fk_team_responses_resume_id",
        "team_responses",
        type_="foreignkey",
    )
    op.drop_column("team_responses", "resume_snapshot")
    op.drop_column("team_responses", "resume_id")
