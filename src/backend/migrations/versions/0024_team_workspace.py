"""separate teams from recruitment posts

Revision ID: 0024_team_workspace
Revises: 0023_user_avatar
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision: str = "0024_team_workspace"
down_revision: Union[str, Sequence[str], None] = "0023_user_avatar"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "teams",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "owner_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "competition_id",
            sa.BigInteger(),
            sa.ForeignKey("competitions.id", ondelete="RESTRICT"),
            nullable=False,
        ),
        sa.Column("name", sa.Text(), nullable=False),
        sa.Column("declaration", sa.Text(), nullable=False, server_default=""),
        sa.Column(
            "contacts",
            postgresql.JSONB(),
            nullable=False,
            server_default=sa.text("'[]'::jsonb"),
        ),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.func.now(),
        ),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.func.now(),
        ),
    )
    op.create_index("ix_teams_owner", "teams", ["owner_id", "created_at"])
    op.create_index("ix_teams_competition", "teams", ["competition_id"])

    op.create_table(
        "team_memberships",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "team_id",
            sa.BigInteger(),
            sa.ForeignKey("teams.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "user_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("role_key", sa.Text(), nullable=True),
        sa.Column("role_name", sa.Text(), nullable=False, server_default="成员"),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.func.now(),
        ),
        sa.UniqueConstraint("team_id", "user_id", name="uq_team_memberships_team_user"),
    )
    op.create_index(
        "ix_team_memberships_team_role",
        "team_memberships",
        ["team_id", "role_key"],
    )
    op.create_index("ix_team_memberships_user", "team_memberships", ["user_id"])

    op.add_column("team_recruitments", sa.Column("team_id", sa.BigInteger(), nullable=True))
    op.execute(
        """
        INSERT INTO teams (
            id, owner_id, competition_id, name, declaration, contacts, created_at, updated_at
        )
        OVERRIDING SYSTEM VALUE
        SELECT
            id, owner_id, competition_id, team_name, self_intro, contacts, created_at, updated_at
        FROM team_recruitments
        """
    )
    op.execute(
        """
        SELECT setval(
            pg_get_serial_sequence('teams', 'id'),
            COALESCE((SELECT MAX(id) FROM teams), 1),
            EXISTS(SELECT 1 FROM teams)
        )
        """
    )
    op.execute("UPDATE team_recruitments SET team_id = id")
    op.execute(
        """
        INSERT INTO team_memberships (team_id, user_id, role_key, role_name, created_at)
        SELECT
            tr.team_id,
            response.applicant_id,
            response.role_key,
            '成员',
            response.updated_at
        FROM team_responses response
        JOIN team_recruitments tr ON tr.id = response.recruitment_id
        WHERE response.status = 'accepted'
        """
    )
    op.alter_column("team_recruitments", "team_id", nullable=False)
    op.create_foreign_key(
        "fk_team_recruitments_team_id",
        "team_recruitments",
        "teams",
        ["team_id"],
        ["id"],
        ondelete="CASCADE",
    )
    op.create_unique_constraint(
        "uq_team_recruitments_team",
        "team_recruitments",
        ["team_id"],
    )


def downgrade() -> None:
    op.drop_constraint(
        "uq_team_recruitments_team",
        "team_recruitments",
        type_="unique",
    )
    op.drop_constraint(
        "fk_team_recruitments_team_id",
        "team_recruitments",
        type_="foreignkey",
    )
    op.drop_column("team_recruitments", "team_id")
    op.drop_table("team_memberships")
    op.drop_table("teams")
