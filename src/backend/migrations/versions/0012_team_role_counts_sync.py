"""sync legacy team totals with role requirements

Revision ID: 0012_team_sync
Revises: 0011_team_roles
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op


revision: str = "0012_team_sync"
down_revision: Union[str, Sequence[str], None] = "0011_team_roles"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        UPDATE team_recruitments AS recruitment
        SET expected_recruits = role_totals.total,
            team_size = recruitment.existing_members + role_totals.total
        FROM (
            SELECT
                recruitment_id,
                SUM(GREATEST((role->>'required_count')::int, 1)) AS total
            FROM (
                SELECT id AS recruitment_id, jsonb_array_elements(roles) AS role
                FROM team_recruitments
            ) expanded
            GROUP BY recruitment_id
        ) AS role_totals
        WHERE recruitment.id = role_totals.recruitment_id
        """
    )


def downgrade() -> None:
    pass
