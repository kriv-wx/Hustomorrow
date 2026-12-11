from dataclasses import dataclass
from datetime import datetime

import httpx

from app.core.config import settings


class SupabaseAuthError(Exception):
    def __init__(self, code: str, message: str, status_code: int = 401) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code


@dataclass(frozen=True)
class SupabaseIdentity:
    subject: str
    email: str
    email_confirmed_at: datetime


def verify_supabase_token(access_token: str) -> SupabaseIdentity:
    base_url = settings.supabase_url.rstrip("/")
    if not base_url or not settings.supabase_publishable_key:
        raise SupabaseAuthError(
            "SUPABASE_NOT_CONFIGURED",
            "邮箱登录服务尚未配置",
            503,
        )
    try:
        response = httpx.get(
            f"{base_url}/auth/v1/user",
            headers={
                "apikey": settings.supabase_publishable_key,
                "Authorization": f"Bearer {access_token}",
                "Accept": "application/json",
            },
            timeout=10,
        )
    except httpx.HTTPError:
        raise SupabaseAuthError(
            "SUPABASE_UNAVAILABLE",
            "暂时无法验证邮箱登录状态",
            503,
        ) from None
    if response.status_code in {401, 403}:
        raise SupabaseAuthError("INVALID_SUPABASE_TOKEN", "邮箱登录凭证无效或已过期")
    if not response.is_success:
        raise SupabaseAuthError(
            "SUPABASE_UNAVAILABLE",
            "暂时无法验证邮箱登录状态",
            503,
        )
    try:
        payload = response.json()
        subject = str(payload["id"]).strip()
        email = str(payload["email"]).strip().lower()
        confirmed_at = payload.get("email_confirmed_at")
    except (KeyError, TypeError, ValueError):
        raise SupabaseAuthError("INVALID_SUPABASE_TOKEN", "邮箱登录凭证缺少必要信息") from None
    if not subject or not email or not confirmed_at:
        raise SupabaseAuthError("EMAIL_NOT_VERIFIED", "请先完成邮箱验证", 403)
    try:
        parsed_confirmed_at = datetime.fromisoformat(
            str(confirmed_at).replace("Z", "+00:00")
        )
    except ValueError:
        raise SupabaseAuthError("INVALID_SUPABASE_TOKEN", "邮箱验证时间无效") from None
    return SupabaseIdentity(subject, email, parsed_confirmed_at)
