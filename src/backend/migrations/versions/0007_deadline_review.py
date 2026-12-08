"""Record the announcement baseline for deadlines pending confirmation."""

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision = "0007_deadline_review"
down_revision = "0006_competition_manual_fields"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("competitions", sa.Column("deadline_review", postgresql.JSONB(), nullable=True))
    op.execute("""
        UPDATE competitions AS event
        SET deadline_review = jsonb_build_object(
            'content_hash', event.content_hash,
            'rejected_evidence', (
                SELECT detail::jsonb -> 'before' ->> 'deadline_evidence'
                FROM admin_logs
                WHERE target_type = 'competition' AND action = 'competition.update'
                  AND target_id = event.id AND detail::jsonb -> 'after' -> 'deadline' = 'null'::jsonb
                  AND detail::jsonb -> 'before' ->> 'deadline_evidence' IS NOT NULL
                ORDER BY id DESC LIMIT 1
            )
        )
        WHERE event.deadline IS NULL AND 'deadline' = ANY(event.manual_fields)
    """)


def downgrade() -> None:
    op.drop_column("competitions", "deadline_review")
