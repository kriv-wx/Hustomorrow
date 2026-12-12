import re
import uuid

from fastapi import APIRouter, Depends, Response
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.database import get_db
from app.deps import error, get_current_user
from app.deps import get_optional_user
from app.models import User
from app.schemas.auth import (
    DevLoginRequest,
    ExchangeRequest,
    GuestLoginRequest,
    RefreshRequest,
    TokenResponse,
    UserOut,
)
from app.services.auth import (
    AuthError,
    decode_token,
    issue_tokens,
    login_with_dev,
    login_with_guest,
    login_with_supabase,
    session_auth_method,
)
from app.services.supabase_auth import SupabaseAuthError, verify_supabase_token


router = APIRouter(prefix="/auth", tags=["auth"])

EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


def token_response(user: User, is_new_user: bool, auth_method: str) -> TokenResponse:
    access, refresh, expires_in = issue_tokens(user, auth_method)
    return TokenResponse(
        access_token=access,
        refresh_token=refresh,
        expires_in=expires_in,
        is_new_user=is_new_user,
        user=UserOut.model_validate(user),
    )


@router.post("/guest", response_model=TokenResponse)
def guest_login(
    body: GuestLoginRequest | None = None,
    db: Session = Depends(get_db),
) -> TokenResponse:
    device_id = body.device_id if body else None
    device_id = device_id or uuid.uuid4().hex
    user, is_new = login_with_guest(db, device_id)
    response = token_response(user, is_new, "guest")
    response.device_id = device_id
    return response


@router.post("/refresh", response_model=TokenResponse)
def refresh(body: RefreshRequest, db: Session = Depends(get_db)) -> TokenResponse:
    try:
        payload = decode_token(body.refresh_token, "refresh")
    except AuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    try:
        user = db.get(User, int(payload["sub"]))
    except (KeyError, TypeError, ValueError):
        user = None
    if user is None:
        raise error(401, "INVALID_SESSION", "登录状态无效")
    if user.status != "active":
        raise error(403, "ACCOUNT_DISABLED", "账号已被禁用")
    try:
        method = session_auth_method(user, payload)
    except AuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    return token_response(user, False, method)


@router.post("/logout", status_code=204)
def logout(user: User = Depends(get_current_user)) -> Response:
    return Response(status_code=204)


@router.post("/dev-login", response_model=TokenResponse)
def dev_login(body: DevLoginRequest, db: Session = Depends(get_db)) -> TokenResponse:
    if not settings.dev_login_secret:
        raise error(404, "DEV_LOGIN_DISABLED", "开发登录未启用")
    if body.secret != settings.dev_login_secret:
        raise error(403, "DEV_LOGIN_FORBIDDEN", "开发登录密钥错误")
    if not EMAIL_PATTERN.match(body.email):
        raise error(422, "INVALID_EMAIL", "邮箱格式不正确")
    user, is_new = login_with_dev(db, body.email)
    return token_response(user, is_new, "dev")


@router.post("/exchange", response_model=TokenResponse)
def exchange_supabase_token(
    body: ExchangeRequest,
    current_user: User | None = Depends(get_optional_user),
    db: Session = Depends(get_db),
) -> TokenResponse:
    try:
        identity = verify_supabase_token(body.supabase_access_token)
    except SupabaseAuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    try:
        user, is_new = login_with_supabase(db, identity, current_user)
    except AuthError as exc:
        raise error(exc.status_code, exc.code, exc.message) from None
    return token_response(user, is_new, "supabase")
