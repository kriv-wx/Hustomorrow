from datetime import datetime, timedelta, timezone
from typing import Any

import jwt
from sqlalchemy import func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.config import settings
from app.models import ExternalIdentity, User


ACCESS_TYPE = "access"
REFRESH_TYPE = "refresh"


class AuthError(Exception):
    def __init__(self, code: str, message: str, status_code: int = 401) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code


def create_token(user_id: int, token_type: str, expires_delta: timedelta) -> str:
    now = datetime.now(timezone.utc)
    payload = {
        "sub": str(user_id),
        "type": token_type,
        "iat": now,
        "exp": now + expires_delta,
    }
    return jwt.encode(payload, settings.jwt_secret, algorithm=settings.jwt_algorithm)


def decode_token(token: str, expected_type: str) -> dict[str, Any]:
    try:
        payload = jwt.decode(
            token,
            settings.jwt_secret,
            algorithms=[settings.jwt_algorithm],
            options={"require": ["exp", "sub", "type"]},
        )
    except jwt.ExpiredSignatureError:
        raise AuthError("INVALID_SESSION", "登录已过期", 401) from None
    except jwt.InvalidTokenError:
        raise AuthError("INVALID_SESSION", "登录状态无效", 401) from None
    if payload.get("type") != expected_type:
        raise AuthError("INVALID_SESSION", "登录状态无效", 401)
    return payload


def issue_tokens(user: User) -> tuple[str, str, int]:
    access_seconds = settings.access_token_expire_minutes * 60
    access = create_token(user.id, ACCESS_TYPE, timedelta(seconds=access_seconds))
    refresh = create_token(
        user.id,
        REFRESH_TYPE,
        timedelta(days=settings.refresh_token_expire_days),
    )
    return access, refresh, access_seconds


def _find_or_create_user(
    db: Session,
    provider: str,
    provider_subject: str,
    email: str | None,
) -> tuple[User, bool]:
    identity = db.scalar(
        select(ExternalIdentity).where(
            ExternalIdentity.provider == provider,
            ExternalIdentity.provider_subject == provider_subject,
        )
    )
    now = datetime.now(timezone.utc)
    if identity is not None:
        user = db.get(User, identity.user_id)
        if user is None:
            raise AuthError("INVALID_SESSION", "关联账号不存在", 401)
        identity.last_login_at = now
        user.last_login_at = now
        db.commit()
        db.refresh(user)
        return user, False

    normalized_email = email.strip().lower() if email else None
    user = None
    if normalized_email:
        user = db.scalar(
            select(User).where(func.lower(User.email) == normalized_email)
        )
    created = user is None
    if user is None:
        user = User(
            email=normalized_email,
            role="admin" if normalized_email in settings.admin_email_set else "student",
            status="active",
        )
        db.add(user)
        db.flush()
    identity = ExternalIdentity(
        user_id=user.id,
        provider=provider,
        provider_subject=provider_subject,
        email=normalized_email,
        last_login_at=now,
    )
    db.add(identity)
    user.last_login_at = now
    if (
        normalized_email
        and normalized_email in settings.admin_email_set
        and user.role != "admin"
    ):
        user.role = "admin"
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        existing = db.scalar(
            select(ExternalIdentity).where(
                ExternalIdentity.provider == provider,
                ExternalIdentity.provider_subject == provider_subject,
            )
        )
        if existing is None:
            raise
        user = db.get(User, existing.user_id)
        if user is None:
            raise AuthError("INVALID_SESSION", "关联账号不存在", 401) from None
        db.refresh(user)
        return user, False
    db.refresh(user)
    return user, created


def login_with_guest(db: Session, device_id: str) -> tuple[User, bool]:
    return _find_or_create_user(db, "guest", device_id, None)


def login_with_dev(db: Session, email: str) -> tuple[User, bool]:
    return _find_or_create_user(db, "dev", email.strip().lower(), email)


def ensure_admin(db: Session, email: str) -> User:
    normalized = email.strip().lower()
    user = db.scalar(select(User).where(func.lower(User.email) == normalized))
    if user is None:
        user = User(email=normalized, role="admin", status="active")
        db.add(user)
    else:
        user.role = "admin"
        user.status = "active"
    db.commit()
    db.refresh(user)
    return user
