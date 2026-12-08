from datetime import datetime

from sqlalchemy import (
    BigInteger,
    DateTime,
    ForeignKey,
    Identity,
    Index,
    UniqueConstraint,
    func,
)
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class CompetitionSubscription(Base):
    """学生订阅的赛事（引导页勾选，首页「我的赛事」按此展示）。"""

    __tablename__ = "competition_subscriptions"
    __table_args__ = (
        UniqueConstraint(
            "user_id",
            "competition_id",
            name="uq_subscriptions_user_competition",
        ),
        Index("ix_subscriptions_user", "user_id"),
        Index("ix_subscriptions_competition", "competition_id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    user_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    competition_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("competitions.id", ondelete="CASCADE"), nullable=False
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
