from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


BACKEND_DIR = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=BACKEND_DIR / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    app_name: str = "Hustomorrow API"
    app_env: str = "development"
    api_v1_prefix: str = "/api/v1"

    database_url: str = (
        "postgresql+psycopg://hustomorrow:hustomorrow_dev"
        "@localhost:5432/hustomorrow"
    )
    redis_url: str = "redis://localhost:6379/0"

    jwt_secret: str = "replace-this-value-in-local-env"
    jwt_algorithm: str = "HS256"
    access_token_expire_minutes: int = 30
    refresh_token_expire_days: int = 7

    supabase_url: str = ""
    supabase_publishable_key: str = ""


@lru_cache
def get_settings() -> Settings:
    return Settings()


settings = get_settings()
