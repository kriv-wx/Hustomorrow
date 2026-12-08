"""Preserve manually corrected competition fields during ingestion."""

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql


revision = "0006_competition_manual_fields"
down_revision = "0005_guest_subscriptions"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("competitions", sa.Column(
        "manual_fields", postgresql.ARRAY(sa.Text()), nullable=False, server_default=sa.text("'{}'::text[]"),
    ))
    op.execute("""
        WITH edited_fields AS (
            SELECT target_id, jsonb_object_keys(detail::jsonb -> 'after') AS field
            FROM admin_logs
            WHERE target_type = 'competition' AND action = 'competition.update'
            UNION ALL
            SELECT target_id, 'visibility_status'
            FROM admin_logs
            WHERE target_type = 'competition' AND action IN ('competition.publish', 'competition.unpublish')
        ), manual AS (
            SELECT target_id, array_agg(DISTINCT field ORDER BY field) AS fields
            FROM edited_fields
            WHERE field IN ('event_type', 'title', 'deadline', 'target_colleges', 'category',
                            'tags', 'summary', 'attachment_url', 'visibility_status')
            GROUP BY target_id
        )
        UPDATE competitions SET manual_fields = manual.fields
        FROM manual WHERE competitions.id = manual.target_id
    """)


def downgrade() -> None:
    op.drop_column("competitions", "manual_fields")
