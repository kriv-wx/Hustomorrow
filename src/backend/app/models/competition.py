from datetime import datetime

from sqlalchemy import (
    BigInteger,
    CheckConstraint,
    DateTime,
    Identity,
    Index,
    Text,
    UniqueConstraint,
    func,
    text,
)
from sqlalchemy.dialects.postgresql import ARRAY, JSONB
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class Competition(Base):
    """B 的 data_pipeline 写入的赛事/考试表。

    字段与 src/backend/ingestion.preview.sql 保持一致；这里只额外提供
    `updated_at`，给后台读取/修改使用，B 的 raw INSERT 不包含它。
    """

    __tablename__ = "competitions"
    __table_args__ = (
        CheckConstraint(
            "event_type IN ('competition', 'exam')",
            name="ck_competitions_event_type",
        ),
        CheckConstraint(
            "deadline_precision IS NULL OR deadline_precision IN ('datetime', 'date')",
            name="ck_competitions_deadline_precision",
        ),
        CheckConstraint(
            "visibility_status IN ('published', 'unpublished')",
            name="ck_competitions_visibility_status",
        ),
        CheckConstraint(
            "extraction_mode IN ('model', 'fixture')",
            name="ck_competitions_extraction_mode",
        ),
        CheckConstraint(
            "(deadline IS NULL) = (deadline_evidence IS NULL)",
            name="ck_competitions_deadline_evidence_pair",
        ),
        CheckConstraint(
            "(deadline IS NULL) = (deadline_precision IS NULL)",
            name="ck_competitions_deadline_precision_pair",
        ),
        UniqueConstraint("url_hash", name="uq_competitions_url_hash"),
        Index(
            "ix_competitions_public_deadline",
            "deadline",
            postgresql_where=text("visibility_status = 'published'"),
        ),
        Index("ix_competitions_event_type", "event_type", "visibility_status"),
        Index("ix_competitions_category", "category"),
        Index(
            "ix_competitions_target_colleges",
            "target_colleges",
            postgresql_using="gin",
        ),
        Index("ix_competitions_tags", "tags", postgresql_using="gin"),
        Index("ix_competitions_created_at", text("created_at DESC")),
    )

    id: Mapped[int] = mapped_column(
        BigInteger,
        Identity(always=True),
        primary_key=True,
    )
    event_type: Mapped[str] = mapped_column(
        Text,
        nullable=False,
        server_default="competition",
    )
    title: Mapped[str] = mapped_column(Text, nullable=False)
    deadline: Mapped[datetime | None] = mapped_column(
        DateTime(timezone=True),
        nullable=True,
    )
    deadline_precision: Mapped[str | None] = mapped_column(Text, nullable=True)
    deadline_evidence: Mapped[str | None] = mapped_column(Text, nullable=True)
    target_colleges: Mapped[list[str]] = mapped_column(ARRAY(Text), nullable=False)
    category: Mapped[str] = mapped_column(Text, nullable=False)
    tags: Mapped[list[str]] = mapped_column(ARRAY(Text), nullable=False)
    summary: Mapped[str] = mapped_column(Text, nullable=False)
    source_url: Mapped[str] = mapped_column(Text, nullable=False)
    source_title: Mapped[str] = mapped_column(Text, nullable=False)
    attachment_url: Mapped[str | None] = mapped_column(Text, nullable=True)
    url_hash: Mapped[str] = mapped_column(Text, nullable=False)
    content_hash: Mapped[str] = mapped_column(Text, nullable=False)
    visibility_status: Mapped[str] = mapped_column(
        Text,
        nullable=False,
        server_default="published",
    )
    extraction_mode: Mapped[str] = mapped_column(Text, nullable=False)
    manual_fields: Mapped[list[str]] = mapped_column(ARRAY(Text), nullable=False, server_default=text("'{}'::text[]"))
    deadline_review: Mapped[dict[str, str | None] | None] = mapped_column(JSONB(none_as_null=True), nullable=True)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
        onupdate=func.now(),
    )


class CompetitionCrawlState(Base):
    """B 的 worker 使用的每来源去重/排序状态表。"""

    __tablename__ = "competition_crawl_state"

    source_id: Mapped[str] = mapped_column(Text, primary_key=True)
    rank_basis: Mapped[str] = mapped_column(Text, nullable=False)
    notice_rank: Mapped[int] = mapped_column(BigInteger, nullable=False)
    source_url: Mapped[str] = mapped_column(Text, nullable=False)
    fingerprint: Mapped[str] = mapped_column(Text, nullable=False)
