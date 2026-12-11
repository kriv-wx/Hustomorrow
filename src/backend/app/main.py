from fastapi import FastAPI
from fastapi.responses import JSONResponse
from redis import Redis
from sqlalchemy import text

from app.core.config import settings
from app.core.database import SessionLocal
from app.routers import (
    admin,
    announcements,
    auth,
    clubs,
    competitions,
    experience,
    mentors,
    options,
    resumes,
    team_workspaces,
    teams,
    users,
)


app = FastAPI(
    title=settings.app_name,
    version="0.2.0",
    description="Hustomorrow 校园赛事与导师信息平台 API",
)

for router in (
    auth.router,
    users.router,
    options.router,
    competitions.router,
    mentors.router,
    clubs.router,
    teams.router,
    team_workspaces.router,
    resumes.router,
    experience.router,
    announcements.router,
    admin.router,
):
    app.include_router(router, prefix=settings.api_v1_prefix)


@app.get("/", include_in_schema=False)
def root() -> dict[str, str]:
    return {
        "name": settings.app_name,
        "docs": "/docs",
        "health": f"{settings.api_v1_prefix}/health",
    }


@app.get("/health", include_in_schema=False)
@app.get(f"{settings.api_v1_prefix}/health", tags=["system"])
def health() -> dict[str, str]:
    return {
        "status": "ok",
        "service": settings.app_name,
        "environment": settings.app_env,
    }


@app.get(f"{settings.api_v1_prefix}/health/ready", tags=["system"])
def readiness() -> JSONResponse:
    checks: dict[str, str] = {}
    ready = True

    try:
        with SessionLocal() as db:
            db.execute(text("SELECT 1"))
        checks["postgres"] = "ok"
    except Exception:
        checks["postgres"] = "unavailable"
        ready = False

    try:
        redis_client = Redis.from_url(settings.redis_url, socket_timeout=2)
        if redis_client.ping():
            checks["redis"] = "ok"
        else:
            checks["redis"] = "unavailable"
            ready = False
    except Exception:
        checks["redis"] = "unavailable"
        ready = False

    return JSONResponse(
        status_code=200 if ready else 503,
        content={"status": "ready" if ready else "not_ready", "checks": checks},
    )
