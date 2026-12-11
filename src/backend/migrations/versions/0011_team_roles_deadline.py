"""add custom team roles and recruitment deadline

Revision ID: 0011_team_roles
Revises: 0010_team_counts
Create Date: 2026-12-10
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0011_team_roles"
down_revision: Union[str, Sequence[str], None] = "0010_team_counts"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "team_recruitments",
        sa.Column(
            "roles",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
    )
    op.add_column(
        "team_recruitments",
        sa.Column("recruitment_deadline", sa.DateTime(timezone=True), nullable=True),
    )
    op.execute(
        """
        UPDATE team_recruitments
        SET recruitment_deadline = created_at + interval '30 days',
            roles = COALESCE(
                (
                    SELECT jsonb_agg(
                        jsonb_build_object(
                            'key', 'legacy-' || item.ordinality::text,
                            'name', item.value,
                            'required_count', 1
                        )
                        ORDER BY item.ordinality
                    )
                    FROM jsonb_array_elements_text(team_recruitments.missing_roles)
                        WITH ORDINALITY AS item(value, ordinality)
                ),
                '[]'::jsonb
            )
        """
    )
    op.alter_column(
        "team_recruitments",
        "recruitment_deadline",
        nullable=False,
    )
    op.add_column(
        "team_responses",
        sa.Column("role_key", sa.Text(), nullable=True),
    )


def downgrade() -> None:
    op.drop_column("team_responses", "role_key")
    op.drop_column("team_recruitments", "recruitment_deadline")
    op.drop_column("team_recruitments", "roles")
