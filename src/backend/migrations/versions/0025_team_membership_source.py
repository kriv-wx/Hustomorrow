"""bind team memberships to their source recruitment

Revision ID: 0025_member_source
Revises: 0024_team_workspace
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0025_member_source"
down_revision: Union[str, Sequence[str], None] = "0024_team_workspace"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "team_memberships",
        sa.Column("recruitment_id", sa.BigInteger(), nullable=True),
    )
    op.execute(
        """
        UPDATE team_memberships membership
        SET recruitment_id = recruitment.id
        FROM team_recruitments recruitment
        WHERE recruitment.team_id = membership.team_id
        """
    )
    op.create_foreign_key(
        "fk_team_memberships_recruitment_id",
        "team_memberships",
        "team_recruitments",
        ["recruitment_id"],
        ["id"],
        ondelete="SET NULL",
    )
    op.create_index(
        "ix_team_memberships_recruitment",
        "team_memberships",
        ["recruitment_id"],
    )


def downgrade() -> None:
    op.drop_index("ix_team_memberships_recruitment", table_name="team_memberships")
    op.drop_constraint(
        "fk_team_memberships_recruitment_id",
        "team_memberships",
        type_="foreignkey",
    )
    op.drop_column("team_memberships", "recruitment_id")
