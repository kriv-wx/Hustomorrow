"""Separate guest login from email accounts and classify known Qiming clubs."""

from alembic import op


revision = "0028_email_guest_identity"
down_revision = "0027_team_end_date"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.execute("""
        DELETE FROM external_identities AS identity USING users
        WHERE identity.user_id = users.id AND identity.provider = 'guest'
          AND users.email IS NOT NULL
    """)
    # qiming.hust.edu.cn/rcpy/cxtd.htm
    op.execute("""
        UPDATE clubs SET college = '启明学院'
        WHERE college = '其他'
          AND lower(slug) IN ('uniquestudio', 'unique-studio', 'bingyan studio', 'bingyan-studio')
    """)


def downgrade() -> None:
    pass
