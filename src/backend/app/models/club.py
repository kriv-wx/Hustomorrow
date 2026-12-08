from datetime import datetime

from sqlalchemy import BigInteger, CheckConstraint, DateTime, Identity, Index, Integer, Text, func
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class Club(Base):
    __tablename__ = "clubs"
    __table_args__ = (
        CheckConstraint(
            "category IN ('学术科技', '文艺', '体育', '公益', '创新创业', '其他')",
            name="ck_clubs_category",
        ),
        CheckConstraint(
            "status IN ('draft', 'published', 'hidden')",
            name="ck_clubs_status",
        ),
        CheckConstraint("char_length(name) <= 50", name="ck_clubs_name_length"),
        CheckConstraint("char_length(summary) <= 100", name="ck_clubs_summary_length"),
        CheckConstraint(
            "description IS NULL OR char_length(description) <= 2000",
            name="ck_clubs_description_length",
        ),
        CheckConstraint("official_url LIKE 'https://%'", name="ck_clubs_official_url"),
        Index("ix_clubs_public", "status", "sort_order", "id"),
    )

    id: Mapped[int] = mapped_column(BigInteger, Identity(always=True), primary_key=True)
    slug: Mapped[str] = mapped_column(Text, nullable=False, unique=True)
    name: Mapped[str] = mapped_column(Text, nullable=False)
    category: Mapped[str] = mapped_column(Text, nullable=False)
    college: Mapped[str] = mapped_column(Text, nullable=False)
    summary: Mapped[str] = mapped_column(Text, nullable=False)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    official_url: Mapped[str] = mapped_column(Text, nullable=False)
    logo_url: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(Text, nullable=False, server_default="draft")
    sort_order: Mapped[int] = mapped_column(Integer, nullable=False, server_default="0")
    updated_by: Mapped[str | None] = mapped_column(Text, nullable=True)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now()
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now(), onupdate=func.now()
    )
