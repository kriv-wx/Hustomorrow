from app.core.database import SessionLocal, get_db
from app.models import User
from app.services.auth import AuthError, decode_token, session_auth_method
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session


bearer_scheme = HTTPBearer(auto_error=False)


def error(status_code: int, code: str, message: str) -> HTTPException:
    return HTTPException(
        status_code=status_code,
        detail={"code": code, "message": message},
    )


def get_current_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User:
    if credentials is None:
        raise error(status.HTTP_401_UNAUTHORIZED, "AUTH_REQUIRED", "请先登录")
    try:
        payload = decode_token(credentials.credentials, "access")
    except AuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    try:
        user_id = int(payload["sub"])
    except (KeyError, TypeError, ValueError):
        raise error(status.HTTP_401_UNAUTHORIZED, "INVALID_SESSION", "登录状态无效") from None
    user = db.get(User, user_id)
    if user is None:
        raise error(status.HTTP_401_UNAUTHORIZED, "INVALID_SESSION", "登录状态无效")
    if user.status != "active":
        raise error(status.HTTP_403_FORBIDDEN, "ACCOUNT_DISABLED", "账号已被禁用")
    try:
        session_auth_method(user, payload)
    except AuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    return user


def require_admin(user: User = Depends(get_current_user)) -> User:
    if user.role != "admin":
        raise error(status.HTTP_403_FORBIDDEN, "ADMIN_REQUIRED", "需要管理员权限")
    return user


def require_email_account(user: User = Depends(get_current_user)) -> User:
    if not user.email:
        raise error(status.HTTP_403_FORBIDDEN, "EMAIL_REQUIRED", "请注册邮箱并完成验证后使用组队功能")
    return user


def get_optional_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User | None:
    if credentials is None:
        return None
    try:
        payload = decode_token(credentials.credentials, "access")
        user_id = int(payload["sub"])
    except (AuthError, KeyError, TypeError, ValueError):
        return None
    user = db.get(User, user_id)
    if user is None or user.status != "active":
        return None
    try:
        session_auth_method(user, payload)
    except AuthError:
        return None
    return user
