from datetime import datetime

from sqlalchemy import BigInteger, CheckConstraint, DateTime, ForeignKey, Identity, Index, Text, func
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class CompetitionFeedback(Base):
    __tablename__ = "competition_feedback"
    __table_args__ = (
        CheckConstraint(
            "reason IN ('deadline_incorrect', 'info_incorrect', 'source_invalid', 'other')",
            name="ck_feedback_reason",
        ),
        CheckConstraint(
            "status IN ('open', 'in_review', 'resolved', 'closed')",
            name="ck_feedback_status",
        ),
        CheckConstraint(
            "detail IS NULL OR char_length(detail) <= 1000",
            name="ck_feedback_detail_length",
        ),
        CheckConstraint(
            "resolution IS NULL OR char_length(resolution) <= 1000",
            name="ck_feedback_resolution_length",
        ),
        Index("ix_feedback_status_created", "status", "created_at"),
        Index("ix_feedback_competition", "competition_id"),
        Index("ix_feedback_user", "user_id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    competition_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("competitions.id", ondelete="CASCADE"), nullable=False
    )
    user_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    reason: Mapped[str] = mapped_column(Text, nullable=False)
    detail: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(Text, nullable=False, server_default="open")
    resolution: Mapped[str | None] = mapped_column(Text, nullable=True)
    resolved_by: Mapped[int | None] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="SET NULL"), nullable=True
    )
    resolved_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now(), onupdate=func.now()
    )
