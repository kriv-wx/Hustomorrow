from datetime import datetime
import hashlib
import json
from pathlib import Path

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models import Club, Competition, Mentor


BACKEND_DIR = Path(__file__).resolve().parents[2]
SEED_DIR = BACKEND_DIR / "data_pipeline" / "seed"


def import_mentors(db: Session, path: Path | None = None) -> tuple[int, int]:
    records = json.loads((path or SEED_DIR / "mentors.json").read_text(encoding="utf-8"))
    created = updated = 0
    for record in records:
        profile_url = record.get("profile_url")
        if not profile_url:
            continue
        mentor = db.scalar(select(Mentor).where(Mentor.profile_url == profile_url))
        values = {
            "name": record.get("name", ""),
            "college": record.get("college", ""),
            "research_direction": record.get("research_direction"),
            "profile_url": profile_url,
            "source": record.get("source", ""),
            "fetched_at": datetime.fromisoformat(record["fetched_at"]),
            "extraction_mode": record.get("extraction_mode", "unknown"),
        }
        if mentor is None:
            db.add(Mentor(**values))
            created += 1
        else:
            for key, value in values.items():
                setattr(mentor, key, value)
            updated += 1
    db.commit()
    return created, updated


def import_clubs(db: Session, path: Path | None = None) -> tuple[int, int]:
    records = json.loads((path or SEED_DIR / "clubs.json").read_text(encoding="utf-8"))
    created = skipped = 0
    for record in records:
        slug = record.get("slug")
        if not slug:
            continue
        existing = db.scalar(select(Club).where(Club.slug == slug))
        if existing is not None:
            skipped += 1
            continue
        db.add(
            Club(
                slug=slug,
                name=record["name"],
                category=record["category"],
                college=record["college"],
                summary=record["summary"],
                description=record.get("description"),
                official_url=record["official_url"],
                logo_url=record.get("logo_url"),
                status=record.get("status", "draft"),
                sort_order=record.get("sort_order", 0),
            )
        )
        created += 1
    db.commit()
    return created, skipped


def import_competitions(db: Session, path: Path | None = None) -> tuple[int, int]:
    """导入赛事种子（fixture）。

    - url_hash 与采集流水线一致：sha256(source_url)；已存在则跳过（不覆盖流水线/管理员数据）。
    - 种子默认 published，方便 App 开发同学 clone 后立即可测。
    """
    records = json.loads((path or SEED_DIR / "competitions.json").read_text(encoding="utf-8"))
    created = skipped = 0
    for record in records:
        source_url = record.get("source_url")
        if not source_url:
            continue
        url_hash = hashlib.sha256(source_url.encode("utf-8")).hexdigest()
        existing = db.scalar(select(Competition).where(Competition.url_hash == url_hash))
        if existing is not None:
            skipped += 1
            continue
        db.add(
            Competition(
                event_type=record.get("event_type", "competition"),
                title=record["title"],
                deadline=record.get("deadline"),
                deadline_precision=record.get("deadline_precision"),
                deadline_evidence=record.get("deadline_evidence"),
                target_colleges=record.get("target_colleges", []),
                category=record["category"],
                tags=record.get("tags", []),
                summary=record["summary"],
                source_url=source_url,
                source_title=record.get("source_title", ""),
                attachment_url=record.get("attachment_url"),
                url_hash=url_hash,
                content_hash=hashlib.sha256(
                    ("seed:" + source_url).encode("utf-8")
                ).hexdigest(),
                visibility_status=record.get("visibility_status", "published"),
                extraction_mode=record.get("extraction_mode", "fixture"),
            )
        )
        created += 1
    db.commit()
    return created, skipped
