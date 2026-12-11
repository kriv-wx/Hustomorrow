"""add draft status for teams and resumes

Revision ID: 0016_content_drafts
Revises: 0015_team_response_resume
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op


revision: str = "0016_content_drafts"
down_revision: Union[str, Sequence[str], None] = "0015_team_response_resume"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.drop_constraint(
        "ck_team_recruitments_status",
        "team_recruitments",
        type_="check",
    )
    op.create_check_constraint(
        "ck_team_recruitments_status",
        "team_recruitments",
        "status IN ('draft', 'open', 'full', 'closed')",
    )
    op.drop_constraint(
        "ck_player_resumes_status",
        "player_resumes",
        type_="check",
    )
    op.create_check_constraint(
        "ck_player_resumes_status",
        "player_resumes",
        "status IN ('draft', 'open', 'closed')",
    )


def downgrade() -> None:
    op.drop_constraint(
        "ck_player_resumes_status",
        "player_resumes",
        type_="check",
    )
    op.create_check_constraint(
        "ck_player_resumes_status",
        "player_resumes",
        "status IN ('open', 'closed')",
    )
    op.drop_constraint(
        "ck_team_recruitments_status",
        "team_recruitments",
        type_="check",
    )
    op.create_check_constraint(
        "ck_team_recruitments_status",
        "team_recruitments",
        "status IN ('open', 'full', 'closed')",
    )
