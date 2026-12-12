from datetime import datetime, timedelta, timezone
from typing import Any

import jwt
from sqlalchemy import delete, func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.config import settings
from app.models import ExternalIdentity, User
from app.services.supabase_auth import SupabaseIdentity


ACCESS_TYPE = "access"
REFRESH_TYPE = "refresh"


class AuthError(Exception):
    def __init__(self, code: str, message: str, status_code: int = 401) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code


def create_token(user_id: int, token_type: str, expires_delta: timedelta, auth_method: str) -> str:
    now = datetime.now(timezone.utc)
    payload = {
        "sub": str(user_id),
        "type": token_type,
        "auth_method": auth_method,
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


def session_auth_method(user: User, payload: dict[str, Any]) -> str:
    method = payload.get("auth_method")
    if method is None:
        method = "dev" if user.role == "admin" else "guest"
    if method == "guest" and user.email:
        raise AuthError("INVALID_SESSION", "请重新使用邮箱登录", 401)
    return method


def issue_tokens(user: User, auth_method: str = "dev") -> tuple[str, str, int]:
    access_seconds = settings.access_token_expire_minutes * 60
    access = create_token(user.id, ACCESS_TYPE, timedelta(seconds=access_seconds), auth_method)
    refresh = create_token(
        user.id,
        REFRESH_TYPE,
        timedelta(days=settings.refresh_token_expire_days),
        auth_method,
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


def login_with_supabase(
    db: Session,
    identity: SupabaseIdentity,
    current_user: User | None,
) -> tuple[User, bool]:
    provider = "supabase"
    linked = db.scalar(
        select(ExternalIdentity).where(
            ExternalIdentity.provider == provider,
            ExternalIdentity.provider_subject == identity.subject,
        )
    )
    now = datetime.now(timezone.utc)
    if linked is not None:
        user = db.get(User, linked.user_id)
        if user is None:
            raise AuthError("INVALID_SESSION", "关联账号不存在", 401)
        if user.role != "student":
            raise AuthError(
                "ADMIN_EMAIL_RESERVED",
                "管理员邮箱请使用开发登录",
                403,
            )
        if current_user is not None and current_user.email and current_user.id != user.id:
            raise AuthError(
                "EMAIL_ALREADY_LINKED",
                "该邮箱已经绑定其他账号",
                409,
            )
        linked.email = identity.email
        linked.last_login_at = now
        user.email = identity.email
        user.last_login_at = now
        db.commit()
        db.refresh(user)
        return user, False

    email_owner = db.scalar(
        select(User).where(func.lower(User.email) == identity.email)
    )
    created = False
    if current_user is not None:
        if current_user.role != "student":
            raise AuthError(
                "ADMIN_EMAIL_RESERVED",
                "管理员邮箱请使用开发登录",
                403,
            )
        if email_owner is not None and email_owner.id != current_user.id:
            raise AuthError(
                "EMAIL_ALREADY_LINKED",
                "该邮箱已经绑定其他账号",
                409,
            )
        if current_user.email and current_user.email.lower() != identity.email:
            raise AuthError(
                "ACCOUNT_EMAIL_CONFLICT",
                "当前账号已经绑定其他邮箱",
                409,
            )
        user = current_user
        user.email = identity.email
    elif email_owner is not None:
        if email_owner.role != "student":
            raise AuthError(
                "ADMIN_EMAIL_RESERVED",
                "管理员邮箱请使用开发登录",
                403,
            )
        user = email_owner
    else:
        user = User(
            email=identity.email,
            role="student",
            status="active",
        )
        db.add(user)
        db.flush()
        created = True

    db.add(
        ExternalIdentity(
            user_id=user.id,
            provider=provider,
            provider_subject=identity.subject,
            email=identity.email,
            last_login_at=now,
        )
    )
    user.last_login_at = now
    try:
        db.execute(delete(ExternalIdentity).where(
            ExternalIdentity.user_id == user.id, ExternalIdentity.provider == "guest",
        ))
        db.commit()
    except IntegrityError:
        db.rollback()
        existing = db.scalar(
            select(ExternalIdentity).where(
                ExternalIdentity.provider == provider,
                ExternalIdentity.provider_subject == identity.subject,
            )
        )
        if existing is None:
            raise AuthError(
                "EMAIL_ALREADY_LINKED",
                "该邮箱已经绑定其他账号",
                409,
            ) from None
        user = db.get(User, existing.user_id)
        if user is None:
            raise AuthError("INVALID_SESSION", "关联账号不存在", 401) from None
        if user.role != "student":
            raise AuthError(
                "ADMIN_EMAIL_RESERVED",
                "管理员邮箱请使用开发登录",
                403,
            ) from None
        db.refresh(user)
        return user, False
    db.refresh(user)
    return user, created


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
