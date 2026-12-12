from fastapi import APIRouter, Depends, Response
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, require_email_account
from app.models import Team, User
from app.schemas.team import TeamCreate, TeamOut, TeamUpdate
from app.services.team_workspace import (
    create_team,
    dissolve_team,
    get_team_for_user,
    leave_team,
    list_my_teams,
    remove_member,
    team_out,
    update_team,
)


router = APIRouter(prefix="/teams", tags=["teams"])


@router.get("/mine", response_model=list[TeamOut])
def my_teams(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> list[TeamOut]:
    return list_my_teams(db, user)


@router.post("", response_model=TeamOut, status_code=201)
def create_team_workspace(
    body: TeamCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamOut:
    try:
        team = create_team(db, user, body)
    except ValueError:
        raise error(422, "INVALID_COMPETITION", "只能选择已发布的赛事") from None
    return team_out(db, team, user)


@router.get("/{team_id}", response_model=TeamOut)
def team_detail(
    team_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TeamOut:
    team = get_team_for_user(db, team_id, user)
    if team is None:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    return team_out(db, team, user)


@router.patch("/{team_id}", response_model=TeamOut)
def update_team_workspace(
    team_id: int,
    body: TeamUpdate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamOut:
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    team = db.get(Team, team_id)
    if team is None:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    try:
        team = update_team(db, team, user, body)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有队长可以编辑队伍") from None
    return team_out(db, team, user)


@router.delete("/{team_id}", status_code=204)
def dissolve_team_workspace(
    team_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    team = db.get(Team, team_id)
    if team is None:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    try:
        dissolve_team(db, team, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有队长可以解散队伍") from None
    return Response(status_code=204)


@router.delete("/{team_id}/members/{member_user_id}", response_model=TeamOut)
def remove_team_member(
    team_id: int,
    member_user_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TeamOut:
    team = db.get(Team, team_id)
    if team is None:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    try:
        team = remove_member(db, team, member_user_id, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有队长可以移除队员") from None
    except ValueError:
        raise error(422, "CANNOT_REMOVE_OWNER", "不能移除队长") from None
    return team_out(db, team, user)


@router.delete("/{team_id}/membership", status_code=204)
def leave_team_workspace(
    team_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    team = db.get(Team, team_id)
    if team is None:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    try:
        leave_team(db, team, user)
    except ValueError:
        raise error(422, "OWNER_CANNOT_LEAVE", "队长不能直接退出，请解散队伍") from None
    return Response(status_code=204)
