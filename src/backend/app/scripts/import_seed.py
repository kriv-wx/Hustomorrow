from pathlib import Path

from app.core.database import SessionLocal
from app.services.seed import import_clubs, import_competitions, import_mentors


def main() -> int:
    with SessionLocal() as db:
        mentor_created, mentor_updated = import_mentors(db)
        club_created, club_skipped = import_clubs(db)
        competition_created, competition_updated, competition_skipped = import_competitions(db)
    print(
        "mentors: "
        f"{mentor_created} created, {mentor_updated} updated; "
        f"clubs: {club_created} created, {club_skipped} skipped; "
        f"competitions: {competition_created} created, {competition_updated} updated, {competition_skipped} skipped"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
