"""add multiple team contacts

Revision ID: 0018_team_contacts
Revises: 0017_experience_announcements
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0018_team_contacts"
down_revision: Union[str, Sequence[str], None] = "0017_experience_announcements"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "team_recruitments",
        sa.Column(
            "contacts",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
    )
    op.execute(
        "UPDATE team_recruitments SET contacts = "
        "jsonb_build_array(jsonb_build_object("
        "'type', contact_type, 'value', contact_value))"
    )


def downgrade() -> None:
    op.drop_column("team_recruitments", "contacts")
