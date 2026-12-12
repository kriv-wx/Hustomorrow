"""Store team competition end dates and standardize Qiming club affiliation."""

from alembic import op
import sqlalchemy as sa


revision = "0027_team_end_date"
down_revision = "0026_hust_colleges"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("teams", sa.Column("competition_end_date", sa.Date(), nullable=True))
    op.execute("UPDATE clubs SET college = '启明学院' WHERE college = '启明学院创新团队'")


def downgrade() -> None:
    op.drop_column("teams", "competition_end_date")
