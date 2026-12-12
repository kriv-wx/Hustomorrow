from datetime import datetime
import hashlib
import json
from pathlib import Path
from urllib.parse import urlsplit

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models import AdminLog, Club, Competition, Mentor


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
    deleted_slugs: set[str] = set()
    if path is None:
        details = db.scalars(select(AdminLog.detail).where(
            AdminLog.target_type == "club", AdminLog.action == "club.delete", AdminLog.detail.is_not(None),
        ))
        for detail in details:
            if detail is None:
                continue
            try:
                entry = json.loads(detail)
            except json.JSONDecodeError:
                continue
            if isinstance(entry, dict) and isinstance(entry.get("slug"), str):
                deleted_slugs.add(entry["slug"])
    created = skipped = 0
    for record in records:
        slug = record.get("slug")
        if not slug:
            continue
        if slug in deleted_slugs:
            skipped += 1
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


def import_competitions(db: Session, path: Path | None = None) -> tuple[int, int, int]:
    """导入赛事种子，或用已核实的届次公告补全旧种子。"""
    records = json.loads((path or SEED_DIR / "competitions.json").read_text(encoding="utf-8"))
    created = updated = skipped = 0
    for record in records:
        source_url = record.get("source_url")
        if not source_url:
            continue
        url_hash = hashlib.sha256(source_url.encode("utf-8")).hexdigest()
        visibility = record.get("visibility_status", "unpublished")
        existing = db.scalar(
            select(Competition).where(Competition.url_hash == url_hash).with_for_update()
        )
        if existing is not None:
            if (
                visibility == "unpublished"
                and existing.visibility_status == "published"
                and _is_unmodified_fixture(db, existing, source_url)
            ):
                existing.visibility_status = "unpublished"
                updated += 1
            else:
                skipped += 1
            continue
        deadline = record.get("deadline")
        values = {
            "event_type": record.get("event_type", "competition"),
            "title": record["title"],
            "deadline": datetime.fromisoformat(deadline) if deadline else None,
            "deadline_precision": record.get("deadline_precision"),
            "deadline_evidence": record.get("deadline_evidence"),
            "target_colleges": record.get("target_colleges", []),
            "category": record["category"],
            "tags": record.get("tags", []),
            "summary": record["summary"],
            "source_url": source_url,
            "source_title": record.get("source_title", ""),
            "attachment_url": record.get("attachment_url"),
            "url_hash": url_hash,
            "content_hash": _seed_hash(source_url),
        }
        previous_url = record.get("replaces_seed_url")
        previous = None
        if previous_url:
            previous_hash = hashlib.sha256(previous_url.encode("utf-8")).hexdigest()
            previous = db.scalar(
                select(Competition).where(Competition.url_hash == previous_hash).with_for_update()
            )
        if previous is None:
            db.add(Competition(
                **values,
                visibility_status=visibility,
                extraction_mode=record.get("extraction_mode", "fixture"),
            ))
            created += 1
        elif _is_unmodified_fixture(db, previous, previous_url) and (
            deadline or urlsplit(source_url).path == urlsplit(previous_url).path
        ):
            # 保留 ID，已有订阅和反馈继续关联到此条赛事。
            for field, value in values.items():
                setattr(previous, field, value)
            updated += 1
        else:
            skipped += 1
    db.commit()
    return created, updated, skipped


def _seed_hash(url: str) -> str:
    return hashlib.sha256(("seed:" + url).encode("utf-8")).hexdigest()


def _is_unmodified_fixture(db: Session, event: Competition, url: str) -> bool:
    if (
        event.extraction_mode != "fixture"
        or event.manual_fields
        or event.deadline is not None
        or event.content_hash != _seed_hash(url)
    ):
        return False
    return db.scalar(select(AdminLog.id).where(
        AdminLog.target_type == "competition", AdminLog.target_id == event.id,
    ).limit(1)) is None
