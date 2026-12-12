from datetime import datetime, timezone

from sqlalchemy import or_, select
from sqlalchemy.orm import Session

from app.models import (
    Competition,
    Team,
    TeamMembership,
    TeamRecruitment,
    TeamResponse,
    User,
)
from app.schemas.team import (
    TeamContact,
    TeamCreate,
    TeamMemberOut,
    TeamOut,
    TeamUpdate,
)


def _user_data(user: User) -> dict[str, object]:
    return {
        "id": user.id,
        "nickname": user.nickname,
        "college": user.college,
        "student_id": user.student_id,
        "avatar_data": user.avatar_data,
        "name_card_style": user.name_card_style,
    }


def team_out(db: Session, team: Team, current_user: User) -> TeamOut:
    competition = db.get(Competition, team.competition_id)
    owner = db.get(User, team.owner_id)
    if competition is None or owner is None:
        raise RuntimeError("team has missing owner or competition")
    recruitment = db.scalar(
        select(TeamRecruitment).where(TeamRecruitment.team_id == team.id)
    )
    memberships = db.execute(
        select(TeamMembership, User)
        .join(User, User.id == TeamMembership.user_id)
        .where(TeamMembership.team_id == team.id)
        .order_by(TeamMembership.created_at.asc(), TeamMembership.id.asc())
    ).all()
    members = [
        TeamMemberOut(
            **_user_data(owner),
            role_name="队长",
            is_leader=True,
        )
    ]
    members.extend(
        TeamMemberOut(
            **_user_data(member),
            role_key=membership.role_key,
            role_name=membership.role_name or "成员",
        )
        for membership, member in memberships
    )
    my_role_name = (
        "队长"
        if team.owner_id == current_user.id
        else next(
            (
                membership.role_name
                for membership, member in memberships
                if member.id == current_user.id
            ),
            None,
        )
    )
    return TeamOut(
        id=team.id,
        competition_id=competition.id,
        competition_title=competition.title,
        competition_deadline=competition.deadline,
        competition_end_date=team.competition_end_date,
        name=team.name,
        owner=TeamMemberOut(**_user_data(owner), role_name="队长", is_leader=True),
        declaration=team.declaration,
        contacts=[TeamContact.model_validate(item) for item in (team.contacts or [])],
        members=members,
        recruitment_id=recruitment.id if recruitment else None,
        recruitment_status=recruitment.status if recruitment else None,
        my_role_name=my_role_name,
        is_owner=team.owner_id == current_user.id,
        created_at=team.created_at,
        updated_at=team.updated_at,
    )


def list_my_teams(db: Session, user: User) -> list[TeamOut]:
    joined_ids = select(TeamMembership.team_id).where(TeamMembership.user_id == user.id)
    teams = db.scalars(
        select(Team)
        .where(or_(Team.owner_id == user.id, Team.id.in_(joined_ids)))
        .order_by(Team.created_at.desc(), Team.id.desc())
    ).all()
    return [team_out(db, team, user) for team in teams]


def get_team_for_user(db: Session, team_id: int, user: User) -> Team | None:
    team = db.get(Team, team_id)
    if team is None:
        return None
    if team.owner_id == user.id:
        return team
    membership = db.scalar(
        select(TeamMembership).where(
            TeamMembership.team_id == team.id,
            TeamMembership.user_id == user.id,
        )
    )
    return team if membership is not None else None


def _validate_competition(db: Session, competition_id: int) -> Competition:
    competition = db.get(Competition, competition_id)
    if (
        competition is None
        or competition.event_type != "competition"
        or competition.visibility_status != "published"
    ):
        raise ValueError("INVALID_COMPETITION")
    return competition


def create_team(db: Session, owner: User, body: TeamCreate) -> Team:
    _validate_competition(db, body.competition_id)
    team = Team(
        owner_id=owner.id,
        competition_id=body.competition_id,
        name=body.name.strip(),
        declaration=body.declaration.strip(),
        contacts=[item.model_dump() for item in body.contacts],
    )
    db.add(team)
    db.commit()
    db.refresh(team)
    return team


def update_team(db: Session, team: Team, owner: User, body: TeamUpdate) -> Team:
    if team.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    fields = body.model_fields_set
    if "name" in fields and body.name is not None:
        team.name = body.name.strip()
        recruitment = db.scalar(
            select(TeamRecruitment).where(TeamRecruitment.team_id == team.id)
        )
        if recruitment is not None:
            recruitment.team_name = team.name
    if "declaration" in fields and body.declaration is not None:
        team.declaration = body.declaration.strip()
    if "contacts" in fields and body.contacts is not None:
        team.contacts = [item.model_dump() for item in body.contacts]
    if body.clear_competition_end_date:
        team.competition_end_date = None
    elif body.competition_end_date is not None:
        team.competition_end_date = body.competition_end_date
    db.commit()
    db.refresh(team)
    return team


def dissolve_team(db: Session, team: Team, owner: User) -> None:
    if team.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    db.delete(team)
    db.commit()


def remove_member(db: Session, team: Team, member_user_id: int, owner: User) -> Team:
    if team.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    if member_user_id == team.owner_id:
        raise ValueError("CANNOT_REMOVE_OWNER")
    membership = db.scalar(
        select(TeamMembership)
        .where(
            TeamMembership.team_id == team.id,
            TeamMembership.user_id == member_user_id,
        )
        .with_for_update()
    )
    if membership is None:
        return team
    db.delete(membership)
    recruitment = db.scalar(
        select(TeamRecruitment)
        .where(TeamRecruitment.team_id == team.id)
        .with_for_update()
    )
    if recruitment is not None:
        accepted_response = db.scalar(
            select(TeamResponse).where(
                TeamResponse.recruitment_id == recruitment.id,
                TeamResponse.applicant_id == member_user_id,
                TeamResponse.status == "accepted",
            )
        )
        if accepted_response is not None:
            db.delete(accepted_response)
        if recruitment.status == "full":
            deadline = recruitment.recruitment_deadline
            if deadline.tzinfo is None:
                deadline = deadline.replace(tzinfo=timezone.utc)
            recruitment.status = (
                "closed" if deadline <= datetime.now(timezone.utc) else "open"
            )
    db.commit()
    db.refresh(team)
    return team


def leave_team(db: Session, team: Team, user: User) -> None:
    if team.owner_id == user.id:
        raise ValueError("OWNER_CANNOT_LEAVE")
    owner = db.get(User, team.owner_id)
    if owner is None:
        raise RuntimeError("team owner missing")
    remove_member(db, team, user.id, owner)
