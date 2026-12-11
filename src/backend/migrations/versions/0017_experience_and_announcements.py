"""add experience posts, likes, and announcements

Revision ID: 0017_experience_announcements
Revises: 0016_content_drafts
Create Date: 2026-12-11
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0017_experience_announcements"
down_revision: Union[str, Sequence[str], None] = "0016_content_drafts"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    experience_posts = op.create_table(
        "experience_posts",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "author_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("title", sa.Text(), nullable=False),
        sa.Column("content", sa.Text(), nullable=False),
        sa.Column("status", sa.Text(), nullable=False, server_default="draft"),
        sa.Column("review_note", sa.Text(), nullable=True),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.CheckConstraint(
            "status IN ('draft', 'pending', 'published', 'rejected')",
            name="ck_experience_posts_status",
        ),
    )
    op.create_index(
        "ix_experience_posts_status_created",
        "experience_posts",
        ["status", "created_at"],
    )
    op.create_index(
        "ix_experience_posts_author",
        "experience_posts",
        ["author_id", "created_at"],
    )
    op.create_table(
        "experience_likes",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column(
            "post_id",
            sa.BigInteger(),
            sa.ForeignKey("experience_posts.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "user_id",
            sa.BigInteger(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.UniqueConstraint(
            "post_id",
            "user_id",
            name="uq_experience_likes_post_user",
        ),
    )
    op.create_index(
        "ix_experience_likes_user",
        "experience_likes",
        ["user_id", "created_at"],
    )
    announcements = op.create_table(
        "announcements",
        sa.Column("id", sa.BigInteger(), sa.Identity(always=True), primary_key=True),
        sa.Column("title", sa.Text(), nullable=False),
        sa.Column("content", sa.Text(), nullable=False),
        sa.Column("published", sa.Boolean(), nullable=False, server_default=sa.true()),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.text("now()"),
        ),
    )
    op.create_index(
        "ix_announcements_published_created",
        "announcements",
        ["published", "created_at"],
    )
    op.bulk_insert(
        announcements,
        [
            {
                "title": "欢迎来到 Hustomorrow",
                "content": (
                    "欢迎使用 Hustomorrow！\n\n"
                    "1. 在“赛事”中订阅感兴趣的比赛，截止前会收到提醒。\n"
                    "2. 在“发现”中浏览队伍招募，也可以发布自己的简历。\n"
                    "3. 申请队伍时需要附带个人简历，也可以在申请时新建。\n"
                    "4. 首页会集中显示待处理申请、队伍邀请和即将截止的赛事。\n"
                    "5. 在“经验分享”中阅读同学的真实参赛经验，也可以投稿。\n\n"
                    "愿你在这里找到并肩作战的队友，也找到下一个值得投入的机会。"
                ),
                "published": True,
            }
        ],
    )


def downgrade() -> None:
    op.drop_index("ix_announcements_published_created", table_name="announcements")
    op.drop_table("announcements")
    op.drop_index("ix_experience_likes_user", table_name="experience_likes")
    op.drop_table("experience_likes")
    op.drop_index("ix_experience_posts_author", table_name="experience_posts")
    op.drop_index("ix_experience_posts_status_created", table_name="experience_posts")
    op.drop_table("experience_posts")
