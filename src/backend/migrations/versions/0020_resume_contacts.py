"""add multiple contacts to player resumes

Revision ID: 0020_resume_contacts
Revises: 0019_experience_tags
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0020_resume_contacts"
down_revision: Union[str, Sequence[str], None] = "0019_experience_tags"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "player_resumes",
        sa.Column(
            "contacts",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
    )
    op.execute(
        "UPDATE player_resumes SET contacts = "
        "jsonb_build_array(jsonb_build_object("
        "'type', contact_type, 'value', contact_value))"
    )


def downgrade() -> None:
    op.drop_column("player_resumes", "contacts")
