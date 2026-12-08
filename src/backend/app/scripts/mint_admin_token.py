import argparse
import json

from app.core.database import SessionLocal
from app.models import User
from app.schemas.auth import UserOut
from app.services.auth import ensure_admin, issue_tokens


def main() -> int:
    parser = argparse.ArgumentParser(description="Create/promote an admin and print access tokens")
    parser.add_argument("email")
    args = parser.parse_args()
    with SessionLocal() as db:
        user: User = ensure_admin(db, args.email)
        access, refresh, expires_in = issue_tokens(user)
        print(
            json.dumps(
                {
                    "access_token": access,
                    "refresh_token": refresh,
                    "expires_in": expires_in,
                    "user": UserOut.model_validate(user).model_dump(mode="json"),
                },
                ensure_ascii=False,
                indent=2,
            )
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
