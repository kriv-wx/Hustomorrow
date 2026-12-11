from datetime import datetime, timezone

from sqlalchemy import func, or_, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.models import (
    Competition,
    PlayerResume,
    ResumeInvitation,
    TeamMembership,
    TeamRecruitment,
    TeamResponse,
    User,
)
from app.schemas.common import Page
from app.schemas.resume import (
    PlayerResumeCreate,
    PlayerResumeOut,
    PlayerResumeUpdate,
    ResumeInvitationCreate,
    ResumeInvitationList,
    ResumeInvitationOut,
)
from app.schemas.team import TeamContact, TeamUserOut
from app.services.team import (
    _counts,
    _expected_recruits,
    _role_accepted_count,
    _role_name,
)


def _user_out(user: User) -> TeamUserOut:
    return TeamUserOut(
        id=user.id,
        nickname=user.nickname,
        college=user.college,
        student_id=user.student_id,
        avatar_data=user.avatar_data,
        name_card_style=user.name_card_style,
    )


def resume_out(
    db: Session,
    resume: PlayerResume,
    current_user: User,
) -> PlayerResumeOut:
    owner = db.get(User, resume.owner_id)
    competition = db.get(Competition, resume.competition_id)
    if owner is None or competition is None:
        raise RuntimeError("resume has missing owner or competition")
    sent_invitation_status = db.scalar(
        select(ResumeInvitation.status)
        .where(
            ResumeInvitation.resume_id == resume.id,
            ResumeInvitation.inviter_id == current_user.id,
        )
        .order_by(ResumeInvitation.updated_at.desc(), ResumeInvitation.id.desc())
        .limit(1)
    )
    return PlayerResumeOut(
        id=resume.id,
        competition_id=competition.id,
        competition_title=competition.title,
        competition_category=competition.category,
        owner=_user_out(owner),
        personal_info=resume.personal_info,
        contact_type=resume.contact_type,
        contact_value=resume.contact_value,
        contacts=[
            TeamContact.model_validate(item)
            for item in (resume.contacts or [])
        ] or [TeamContact(type=resume.contact_type, value=resume.contact_value)],
        self_intro=resume.self_intro,
        available_time=resume.available_time,
        skills=resume.skills,
        status=resume.status,
        is_owner=resume.owner_id == current_user.id,
        sent_invitation_status=sent_invitation_status,
        created_at=resume.created_at,
        updated_at=resume.updated_at,
    )


def list_resumes(
    db: Session,
    current_user: User,
    *,
    page: int,
    page_size: int,
    query: str | None,
    competition_id: int | None,
    mine: bool,
) -> Page[PlayerResumeOut]:
    conditions = []
    if mine:
        conditions.append(PlayerResume.owner_id == current_user.id)
    else:
        conditions.append(PlayerResume.status == "open")
    if competition_id is not None:
        conditions.append(PlayerResume.competition_id == competition_id)
    if query:
        pattern = f"%{query.strip()}%"
        conditions.append(
            or_(
                PlayerResume.personal_info.ilike(pattern),
                PlayerResume.self_intro.ilike(pattern),
                Competition.title.ilike(pattern),
            )
        )
    total = db.scalar(
        select(func.count())
        .select_from(PlayerResume)
        .join(Competition, Competition.id == PlayerResume.competition_id)
        .where(*conditions)
    ) or 0
    rows = db.scalars(
        select(PlayerResume)
        .join(Competition, Competition.id == PlayerResume.competition_id)
        .where(*conditions)
        .order_by(PlayerResume.created_at.desc(), PlayerResume.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[resume_out(db, row, current_user) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def list_admin_resumes(
    db: Session,
    admin: User,
    *,
    page: int,
    page_size: int,
    query: str | None,
    status: str | None,
) -> Page[PlayerResumeOut]:
    conditions = []
    if status:
        conditions.append(PlayerResume.status == status)
    if query:
        pattern = f"%{query.strip()}%"
        conditions.append(
            or_(
                PlayerResume.personal_info.ilike(pattern),
                PlayerResume.self_intro.ilike(pattern),
                PlayerResume.contact_value.ilike(pattern),
                Competition.title.ilike(pattern),
                User.nickname.ilike(pattern),
                User.college.ilike(pattern),
            )
        )
    base = (
        select(PlayerResume)
        .join(Competition, Competition.id == PlayerResume.competition_id)
        .join(User, User.id == PlayerResume.owner_id)
        .where(*conditions)
    )
    total = db.scalar(
        select(func.count())
        .select_from(PlayerResume)
        .join(Competition, Competition.id == PlayerResume.competition_id)
        .join(User, User.id == PlayerResume.owner_id)
        .where(*conditions)
    ) or 0
    rows = db.scalars(
        base.order_by(PlayerResume.created_at.desc(), PlayerResume.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[resume_out(db, row, admin) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def get_resume(db: Session, resume_id: int) -> PlayerResume | None:
    return db.get(PlayerResume, resume_id)


def _validate_competition(db: Session, competition_id: int) -> Competition:
    competition = db.get(Competition, competition_id)
    if (
        competition is None
        or competition.event_type != "competition"
        or competition.visibility_status != "published"
    ):
        raise ValueError("INVALID_COMPETITION")
    return competition


def create_resume(
    db: Session,
    owner: User,
    body: PlayerResumeCreate,
) -> PlayerResume:
    _validate_competition(db, body.competition_id)
    resume = PlayerResume(
        owner_id=owner.id,
        competition_id=body.competition_id,
        personal_info=body.personal_info.strip(),
        contact_type=body.contact_type,
        contact_value=body.contact_value.strip(),
        contacts=(
            [item.model_dump() for item in body.contacts]
            if body.contacts
            else [{"type": body.contact_type, "value": body.contact_value.strip()}]
        ),
        self_intro=body.self_intro.strip(),
        available_time=body.available_time.strip(),
        skills=[item.strip() for item in body.skills if item.strip()],
        status="draft" if body.save_as_draft else "open",
    )
    db.add(resume)
    db.commit()
    db.refresh(resume)
    return resume


def update_resume(
    db: Session,
    resume: PlayerResume,
    body: PlayerResumeUpdate,
) -> PlayerResume:
    fields = body.model_fields_set
    if "competition_id" in fields and body.competition_id is not None:
        _validate_competition(db, body.competition_id)
        resume.competition_id = body.competition_id
    for field in ("contact_type", "status"):
        if field in fields and getattr(body, field) is not None:
            setattr(resume, field, getattr(body, field))
    if body.save_as_draft is True:
        resume.status = "draft"
    elif body.save_as_draft is False:
        resume.status = "open"
    for field in ("personal_info", "contact_value", "self_intro", "available_time"):
        if field in fields and getattr(body, field) is not None:
            setattr(resume, field, getattr(body, field).strip())
    if "skills" in fields and body.skills is not None:
        resume.skills = [item.strip() for item in body.skills if item.strip()]
    if "contacts" in fields and body.contacts is not None:
        resume.contacts = [item.model_dump() for item in body.contacts]
        resume.contact_type = resume.contacts[0]["type"]
        resume.contact_value = resume.contacts[0]["value"]
    elif "contact_type" in fields or "contact_value" in fields:
        resume.contacts = [
            {"type": resume.contact_type, "value": resume.contact_value}
        ]
    db.commit()
    db.refresh(resume)
    return resume


def _invitation_out(
    db: Session,
    invitation: ResumeInvitation,
) -> ResumeInvitationOut:
    team = db.get(TeamRecruitment, invitation.team_id)
    competition = db.get(Competition, team.competition_id) if team else None
    inviter = db.get(User, invitation.inviter_id)
    if team is None or competition is None or inviter is None:
        raise RuntimeError("invitation has missing relations")
    return ResumeInvitationOut(
        id=invitation.id,
        resume_id=invitation.resume_id,
        team_id=team.id,
        competition_id=competition.id,
        competition_title=competition.title,
        role_key=invitation.role_key,
        role_name=_role_name(team, invitation.role_key) or "岗位已移除",
        inviter=_user_out(inviter),
        message=invitation.message,
        status=invitation.status,
        created_at=invitation.created_at,
        updated_at=invitation.updated_at,
    )


def invite_resume(
    db: Session,
    resume: PlayerResume,
    inviter: User,
    body: ResumeInvitationCreate,
) -> ResumeInvitation:
    team = db.get(TeamRecruitment, body.team_id, with_for_update=True)
    if team is None:
        raise LookupError("TEAM_NOT_FOUND")
    if team.owner_id != inviter.id:
        raise PermissionError("OWNER_REQUIRED")
    if team.competition_id != resume.competition_id:
        raise ValueError("COMPETITION_MISMATCH")
    if team.recruitment_deadline <= datetime.now(timezone.utc):
        raise ValueError("RECRUITMENT_CLOSED")
    expected = _expected_recruits(team)
    accepted, _ = _counts(db, team.id)
    if team.status != "open" or accepted >= expected:
        raise ValueError("TEAM_FULL")
    role = next(
        (item for item in team.roles or [] if str(item.get("key")) == body.role_key),
        None,
    )
    if role is None:
        raise ValueError("INVALID_ROLE")
    if _role_accepted_count(db, team.id, body.role_key) >= max(
        1, int(role.get("required_count", 1))
    ):
        raise ValueError("ROLE_FULL")
    if resume.status != "open":
        raise ValueError("RESUME_CLOSED")
    invitation = ResumeInvitation(
        resume_id=resume.id,
        team_id=team.id,
        inviter_id=inviter.id,
        role_key=body.role_key,
        message=body.message.strip() if body.message else None,
        status="pending",
    )
    db.add(invitation)
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise ValueError("ALREADY_INVITED") from None
    db.refresh(invitation)
    return invitation


def list_my_invitations(
    db: Session,
    user: User,
) -> ResumeInvitationList:
    rows = db.scalars(
        select(ResumeInvitation)
        .join(PlayerResume, PlayerResume.id == ResumeInvitation.resume_id)
        .where(PlayerResume.owner_id == user.id)
        .order_by(ResumeInvitation.created_at.desc(), ResumeInvitation.id.desc())
    ).all()
    items = [_invitation_out(db, row) for row in rows]
    return ResumeInvitationList(items=items, total=len(items))


def accept_invitation(
    db: Session,
    invitation: ResumeInvitation,
    user: User,
) -> ResumeInvitation:
    resume = db.get(PlayerResume, invitation.resume_id, with_for_update=True)
    if resume is None or resume.owner_id != user.id:
        raise PermissionError("RESUME_OWNER_REQUIRED")
    if invitation.status == "accepted":
        return invitation
    if invitation.status != "pending":
        raise ValueError("INVITATION_NOT_PENDING")
    team = db.get(TeamRecruitment, invitation.team_id, with_for_update=True)
    if team is None:
        raise LookupError("TEAM_NOT_FOUND")
    if team.recruitment_deadline <= datetime.now(timezone.utc):
        raise ValueError("RECRUITMENT_CLOSED")
    expected = _expected_recruits(team)
    accepted, _ = _counts(db, team.id)
    if team.status != "open" or accepted >= expected:
        raise ValueError("TEAM_FULL")
    role = next(
        (item for item in team.roles or [] if str(item.get("key")) == invitation.role_key),
        None,
    )
    if role is None:
        raise ValueError("INVALID_ROLE")
    if _role_accepted_count(db, team.id, invitation.role_key) >= max(
        1, int(role.get("required_count", 1))
    ):
        raise ValueError("ROLE_FULL")
    existing = db.scalar(
        select(TeamResponse).where(
            TeamResponse.recruitment_id == team.id,
            TeamResponse.applicant_id == user.id,
        )
    )
    if existing is not None:
        raise ValueError("ALREADY_RESPONDED")
    response = TeamResponse(
        recruitment_id=team.id,
        applicant_id=user.id,
        role_key=invitation.role_key,
        personal_info=resume.personal_info,
        contact_type=resume.contact_type,
        contact_value=resume.contact_value,
        status="accepted",
    )
    invitation.status = "accepted"
    db.add(response)
    db.add(
        TeamMembership(
            team_id=team.team_id,
            recruitment_id=team.id,
            user_id=user.id,
            role_key=invitation.role_key,
            role_name=str(role.get("name", "成员")),
        )
    )
    if accepted + 1 >= expected:
        team.status = "full"
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise ValueError("ALREADY_RESPONDED") from None
    db.refresh(invitation)
    return invitation


def reject_invitation(
    db: Session,
    invitation: ResumeInvitation,
    user: User,
) -> None:
    resume = db.get(PlayerResume, invitation.resume_id)
    if resume is None or resume.owner_id != user.id:
        raise PermissionError("RESUME_OWNER_REQUIRED")
    if invitation.status != "pending":
        raise ValueError("INVITATION_NOT_PENDING")
    invitation.status = "rejected"
    db.commit()


def delete_resume(
    db: Session,
    resume: PlayerResume,
    owner: User,
) -> None:
    if resume.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    db.delete(resume)
    db.commit()
